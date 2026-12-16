package com.example.ui.player

import android.graphics.Bitmap
import android.net.Uri
import android.view.LayoutInflater
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.local.CameraEntity
import com.example.model.StreamStatus
import com.example.network.StreamFrameHub
import com.example.network.StreamFrameSource
import com.example.network.StreamRuntimeInfo
import kotlinx.coroutines.delay

private const val MAX_HEADLESS_STREAMS = 3

/**
 * Pure function for selecting headless cameras based on web requests.
 * Returns empty list under memory pressure; otherwise filters out capturable foreground
 * sources and takes up to maxStreams.
 */
fun selectHeadlessCameraIds(
  requestedIds: List<Long>,
  hasCapturableForeground: (Long) -> Boolean,
  maxStreams: Int = MAX_HEADLESS_STREAMS,
  memoryPressure: Boolean = false,
): List<Long> {
  if (memoryPressure) return emptyList()
  return requestedIds
    .asSequence()
    .filter { !hasCapturableForeground(it) }
    .take(maxStreams)
    .toList()
}

private class HeadlessPlayerViewRef {
  var view: PlayerView? = null
}

/**
 * Renders offscreen (underneath the opaque app background) ExoPlayer instances on-demand
 * only for cameras actively requested by LAN Web UI clients that are not currently visible
 * in the TV foreground grid. Automatically releases streams after inactivity.
 */
@Composable
fun HeadlessStreamHost(
  enabledCameras: List<CameraEntity>,
  visibleForegroundCameraIds: Set<Long>,
  preferSubStream: Boolean,
  autoReconnect: Boolean,
  reconnectDelaySec: Int,
  memoryPressure: Boolean = false,
  modifier: Modifier = Modifier,
) {
  var headlessCameras by remember { mutableStateOf<List<CameraEntity>>(emptyList()) }

  LaunchedEffect(enabledCameras, visibleForegroundCameraIds, memoryPressure) {
    while (true) {
      val requestedIds = StreamFrameHub.getActiveWebRequestedIds(windowMs = 12_000L)
      val camById = enabledCameras.associateBy { it.id }
      val selectedIds = selectHeadlessCameraIds(
        requestedIds,
        { StreamFrameHub.hasCapturableForegroundSource(it) },
        MAX_HEADLESS_STREAMS,
        memoryPressure,
      )
      val next = selectedIds.mapNotNull { camById[it] }
      if (next != headlessCameras) {
        headlessCameras = next
      }
      delay(1000L)
    }
  }

  Box(modifier = modifier.focusProperties { canFocus = false }) {
    headlessCameras.forEach { cam ->
      androidx.compose.runtime.key(cam.id) {
        HeadlessRtspPlayer(
          camera = cam,
          streamUrl = cam.effectiveStreamUrl(preferSubStream = preferSubStream),
          autoReconnect = autoReconnect,
          reconnectDelaySec = reconnectDelaySec,
        )
      }
    }
  }
}

@OptIn(UnstableApi::class)
@Composable
private fun HeadlessRtspPlayer(
  camera: CameraEntity,
  streamUrl: String,
  autoReconnect: Boolean,
  reconnectDelaySec: Int,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var status by remember(camera.id, streamUrl, camera.useTcp) {
    mutableStateOf(StreamStatus.CONNECTING)
  }
  var errorText by remember(camera.id, streamUrl, camera.useTcp) {
    mutableStateOf<String?>(null)
  }
  var resolutionLabel by remember(camera.id, streamUrl, camera.useTcp) {
    mutableStateOf<String?>(null)
  }
  var videoWidth by remember(camera.id, streamUrl, camera.useTcp) {
    mutableIntStateOf(0)
  }
  var videoHeight by remember(camera.id, streamUrl, camera.useTcp) {
    mutableIntStateOf(0)
  }
  var retryNonce by remember(camera.id, streamUrl, camera.useTcp) {
    mutableIntStateOf(0)
  }
  val viewRef = remember(camera.id, streamUrl, camera.useTcp) { HeadlessPlayerViewRef() }

  val player =
    remember(camera.id, streamUrl, camera.useTcp) {
      val loadControl =
        DefaultLoadControl.Builder()
          .setBufferDurationsMs(500, 2200, 250, 500)
          .build()

      ExoPlayer.Builder(context)
        .setLoadControl(loadControl)
        .build()
        .apply {
          playWhenReady = true
          volume = 0f
        }
    }

  LaunchedEffect(player, streamUrl, camera.useTcp, retryNonce) {
    status = StreamStatus.CONNECTING
    errorText = null
    val cleanUrl = streamUrl.trim()
    val uri = runCatching { Uri.parse(cleanUrl) }.getOrNull()
    if (uri == null || cleanUrl.isBlank()) {
      status = StreamStatus.ERROR
      errorText = "流地址格式无效"
      return@LaunchedEffect
    }
    val mediaItem = MediaItem.fromUri(uri)
    val lower = cleanUrl.lowercase()
    if (lower.startsWith("rtsp://") || lower.startsWith("rtsps://")) {
      val source =
        RtspMediaSource.Factory()
          .setForceUseRtpTcp(camera.useTcp)
          .setTimeoutMs(8000L)
          .createMediaSource(mediaItem)
      player.setMediaSource(source)
    } else {
      player.setMediaItem(mediaItem)
    }
    player.prepare()
    player.playWhenReady = true
  }

  LaunchedEffect(status, autoReconnect, reconnectDelaySec) {
    if (status == StreamStatus.ERROR && autoReconnect) {
      delay(reconnectDelaySec * 1000L)
      retryNonce++
    }
  }

  DisposableEffect(player) {
    val listener =
      object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
          when (playbackState) {
            Player.STATE_BUFFERING -> {
              if (status != StreamStatus.LIVE) status = StreamStatus.CONNECTING
            }
            Player.STATE_READY -> {
              status = StreamStatus.LIVE
              errorText = null
            }
            Player.STATE_ENDED -> {
              status = StreamStatus.ERROR
              errorText = "连接已断开"
            }
            Player.STATE_IDLE -> Unit
          }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
          if (videoSize.width > 0 && videoSize.height > 0) {
            videoWidth = videoSize.width
            videoHeight = videoSize.height
            resolutionLabel = "${videoSize.width}×${videoSize.height}"
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          status = StreamStatus.ERROR
          errorText = playbackErrorLabel(error.errorCode)
        }
      }
    player.addListener(listener)

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> player.playWhenReady = true
        Lifecycle.Event.ON_STOP -> player.playWhenReady = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    val sourceId = "bg_${camera.id}_${System.identityHashCode(player)}"
    StreamFrameHub.registerSource(
      camera.id,
      object : StreamFrameSource {
        override val sourceId: String = sourceId
        override val isForeground: Boolean = false

        override fun captureBitmap(maxWidth: Int): Bitmap? {
          val pv = viewRef.view ?: return null
          val tv = pv.videoSurfaceView as? TextureView ?: return null
          if (!tv.isAttachedToWindow || !tv.isAvailable || tv.width <= 0 || tv.height <= 0) {
            return null
          }
          val srcW = if (videoWidth > 0) videoWidth else tv.width
          val srcH = if (videoHeight > 0) videoHeight else tv.height
          val targetW = maxWidth.coerceIn(160, 1280)
          val targetH = ((targetW.toFloat() * srcH) / srcW).toInt().coerceIn(90, 720)
          return runCatching { tv.getBitmap(targetW, targetH) }.getOrNull()
        }
      },
    )

    onDispose {
      StreamFrameHub.unregisterSource(camera.id, sourceId)
      viewRef.view = null
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      player.removeListener(listener)
      player.release()
    }
  }

  LaunchedEffect(player, camera.id, status, errorText, resolutionLabel, videoWidth, videoHeight) {
    val sourceId = "bg_${camera.id}_${System.identityHashCode(player)}"
    StreamFrameHub.updateRuntimeInfo(
      cameraId = camera.id,
      sourceId = sourceId,
      info =
        StreamRuntimeInfo(
          status = status,
          errorText = errorText,
          resolutionLabel = resolutionLabel,
          videoWidth = videoWidth,
          videoHeight = videoHeight,
        ),
    )
  }

  AndroidView(
    factory = { ctx ->
      val view =
        LayoutInflater.from(ctx).inflate(R.layout.rtsp_player_view, null, false) as PlayerView
      view.player = player
      view.isFocusable = false
      view.isFocusableInTouchMode = false
      view.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
      view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
      viewRef.view = view
      view
    },
    update = { view ->
      viewRef.view = view
      if (view.player !== player) view.player = player
    },
    modifier = Modifier.size(240.dp, 135.dp).focusProperties { canFocus = false },
  )
}
