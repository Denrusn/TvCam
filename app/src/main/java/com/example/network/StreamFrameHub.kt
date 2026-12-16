package com.example.network

import android.graphics.Bitmap
import com.example.model.StreamStatus
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class StreamRuntimeInfo(
  val status: StreamStatus = StreamStatus.CONNECTING,
  val errorText: String? = null,
  val resolutionLabel: String? = null,
  val videoWidth: Int = 0,
  val videoHeight: Int = 0,
)

interface StreamFrameSource {
  val sourceId: String
  val isForeground: Boolean
  val requiresMainThread: Boolean
    get() = true

  /**
   * False when the tile renders to a SurfaceView (direct GPU surface), whose pixels cannot be
   * read back for JPEG snapshots; web preview then falls back to a headless source.
   */
  val canCaptureBitmap: Boolean
    get() = true

  fun captureBitmap(maxWidth: Int): Bitmap?
}

private data class RegisteredSource(
  val source: StreamFrameSource,
  val registeredAtMs: Long,
)

private data class CachedFrame(
  val jpegBytes: ByteArray,
  val maxWidth: Int,
  val quality: Int,
  val capturedAtMs: Long,
)

/**
 * Central hub bridging active TV RTSP players (foreground UI or headless on-demand pool)
 * with the embedded LAN HTTP server so web clients can view live multi-grid video feeds.
 */
object StreamFrameHub {

  private const val CACHE_TTL_MS = 250L
  private const val HEADER_MAGIC = "TVCM"

  private val foregroundSources = ConcurrentHashMap<Long, RegisteredSource>()
  private val headlessSources = ConcurrentHashMap<Long, RegisteredSource>()
  private val runtimeStates = ConcurrentHashMap<Long, StreamRuntimeInfo>()
  private val stateOwners = ConcurrentHashMap<Long, String>()
  private val frameCache = ConcurrentHashMap<Long, CachedFrame>()
  private val captureLocks = ConcurrentHashMap<Long, Mutex>()
  private val webLastRequestedAt = ConcurrentHashMap<Long, Long>()

  fun registerSource(cameraId: Long, source: StreamFrameSource) {
    val entry = RegisteredSource(source, System.currentTimeMillis())
    if (source.isForeground) {
      foregroundSources[cameraId] = entry
    } else {
      headlessSources[cameraId] = entry
    }
  }

  fun unregisterSource(cameraId: Long, sourceId: String) {
    foregroundSources.computeIfPresent(cameraId) { _, existing ->
      if (existing.source.sourceId == sourceId) null else existing
    }
    headlessSources.computeIfPresent(cameraId) { _, existing ->
      if (existing.source.sourceId == sourceId) null else existing
    }
    if (stateOwners[cameraId] == sourceId) {
      stateOwners.remove(cameraId, sourceId)
      if (!foregroundSources.containsKey(cameraId) && !headlessSources.containsKey(cameraId)) {
        runtimeStates.remove(cameraId)
        frameCache.remove(cameraId)
      }
    }
  }

  fun updateRuntimeInfo(cameraId: Long, sourceId: String, info: StreamRuntimeInfo) {
    val fg = foregroundSources[cameraId]
    // Foreground player status always takes precedence over headless status if present
    if (fg != null && fg.source.sourceId != sourceId && headlessSources[cameraId]?.source?.sourceId == sourceId) {
      return
    }
    stateOwners[cameraId] = sourceId
    runtimeStates[cameraId] = info
    if (info.status != StreamStatus.LIVE) {
      frameCache.remove(cameraId)
    }
  }

  fun hasForegroundSource(cameraId: Long): Boolean = foregroundSources.containsKey(cameraId)

  fun hasCapturableForegroundSource(cameraId: Long): Boolean =
    foregroundSources[cameraId]?.source?.canCaptureBitmap == true

  fun getRuntimeInfo(cameraId: Long): StreamRuntimeInfo =
    runtimeStates[cameraId] ?: StreamRuntimeInfo(status = StreamStatus.CONNECTING)

  fun markWebRequested(cameraIds: Collection<Long>) {
    val now = System.currentTimeMillis()
    cameraIds.forEach { id ->
      if (id > 0L) webLastRequestedAt[id] = now
    }
  }

  fun getActiveWebRequestedIds(windowMs: Long = 12_000L): List<Long> {
    val now = System.currentTimeMillis()
    val expired = mutableListOf<Long>()
    val active = mutableListOf<Pair<Long, Long>>()
    webLastRequestedAt.forEach { (id, ts) ->
      if (now - ts <= windowMs) {
        active.add(id to ts)
      } else {
        expired.add(id)
      }
    }
    expired.forEach { webLastRequestedAt.remove(it) }
    return active.sortedByDescending { it.second }.map { it.first }
  }

  suspend fun captureJpegFrame(
    cameraId: Long,
    maxWidth: Int,
    quality: Int,
  ): ByteArray? {
    val safeWidth = maxWidth.coerceIn(160, 1280)
    val safeQuality = quality.coerceIn(35, 92)
    val state = getRuntimeInfo(cameraId)
    if (state.status != StreamStatus.LIVE) {
      return null
    }

    val now = System.currentTimeMillis()
    frameCache[cameraId]?.let { cached ->
      if (
        now - cached.capturedAtMs <= CACHE_TTL_MS &&
          cached.maxWidth >= safeWidth * 0.85f &&
          cached.quality >= safeQuality - 8
      ) {
        return cached.jpegBytes
      }
    }

    val mutex = captureLocks.computeIfAbsent(cameraId) { Mutex() }
    return mutex.withLock {
      val afterLockNow = System.currentTimeMillis()
      frameCache[cameraId]?.let { cached ->
        if (
          afterLockNow - cached.capturedAtMs <= CACHE_TTL_MS &&
            cached.maxWidth >= safeWidth * 0.85f &&
            cached.quality >= safeQuality - 8
        ) {
          return@withLock cached.jpegBytes
        }
      }

      // SurfaceView-based foreground tiles can't provide pixels; fall back to the headless player.
      val source =
        if (foregroundSources[cameraId]?.source?.canCaptureBitmap == true) {
          foregroundSources[cameraId]?.source
        } else {
          null
        } ?: headlessSources[cameraId]?.source
          ?: return@withLock null

      val bitmap =
        if (source.requiresMainThread) {
          withTimeoutOrNull(350L) {
            withContext(Dispatchers.Main.immediate) {
              runCatching { source.captureBitmap(safeWidth) }.getOrNull()
            }
          } ?: return@withLock frameCache[cameraId]?.jpegBytes
        } else {
          runCatching { source.captureBitmap(safeWidth) }.getOrNull()
        } ?: return@withLock frameCache[cameraId]?.jpegBytes

      val jpeg =
        withContext(Dispatchers.Default) {
          try {
            val out = ByteArrayOutputStream(24 * 1024)
            bitmap.compress(Bitmap.CompressFormat.JPEG, safeQuality, out)
            out.toByteArray()
          } finally {
            if (!bitmap.isRecycled) {
              bitmap.recycle()
            }
          }
        }

      frameCache[cameraId] =
        CachedFrame(
          jpegBytes = jpeg,
          maxWidth = safeWidth,
          quality = safeQuality,
          capturedAtMs = System.currentTimeMillis(),
        )
      jpeg
    }
  }

  /**
   * Packs live runtime status + JPEG frames for multiple cameras into a single compact binary
   * payload to avoid browser HTTP/1.1 6-connection-per-origin exhaustion:
   *
   * Header:
   *   4 bytes ASCII "TVCM"
   *   2 bytes uint16 count
   * Per entry:
   *   8 bytes int64 cameraId
   *   1 byte  uint8 statusCode (0=CONNECTING, 1=LIVE, 2=ERROR)
   *   2 bytes uint16 videoWidth
   *   2 bytes uint16 videoHeight
   *   2 bytes uint16 errorLen
   *   N bytes UTF-8 errorText
   *   4 bytes int32 frameLen
   *   M bytes JPEG bytes
   */
  suspend fun buildLiveFramesPayload(
    cameraIds: List<Long>,
    maxWidth: Int,
    quality: Int,
  ): ByteArray {
    markWebRequested(cameraIds)

    data class FrameEntry(
      val id: Long,
      val info: StreamRuntimeInfo,
      val errorBytes: ByteArray,
      val frameBytes: ByteArray,
    )

    val entries =
      cameraIds.take(16).map { camId ->
        val info = getRuntimeInfo(camId)
        val frame = captureJpegFrame(camId, maxWidth, quality) ?: ByteArray(0)
        val errBytes = (info.errorText ?: "").toByteArray(Charsets.UTF_8)
        val clampedErr = if (errBytes.size > 512) errBytes.copyOf(512) else errBytes
        FrameEntry(camId, info, clampedErr, frame)
      }

    val totalSize =
      6 +
        entries.sumOf { e ->
          8 + 1 + 2 + 2 + 2 + e.errorBytes.size + 4 + e.frameBytes.size
        }

    val buffer = ByteBuffer.allocate(totalSize).order(ByteOrder.BIG_ENDIAN)
    buffer.put(HEADER_MAGIC.toByteArray(Charsets.US_ASCII))
    buffer.putShort(entries.size.toShort())

    entries.forEach { e ->
      buffer.putLong(e.id)
      buffer.put(e.info.status.code.toByte())
      buffer.putShort(e.info.videoWidth.coerceIn(0, 65535).toShort())
      buffer.putShort(e.info.videoHeight.coerceIn(0, 65535).toShort())
      buffer.putShort(e.errorBytes.size.toShort())
      if (e.errorBytes.isNotEmpty()) {
        buffer.put(e.errorBytes)
      }
      buffer.putInt(e.frameBytes.size)
      if (e.frameBytes.isNotEmpty()) {
        buffer.put(e.frameBytes)
      }
    }

    return buffer.array()
  }

  fun clearForTest() {
    foregroundSources.clear()
    headlessSources.clear()
    runtimeStates.clear()
    stateOwners.clear()
    frameCache.clear()
    captureLocks.clear()
    webLastRequestedAt.clear()
  }
}
