package com.example.ui.player

import androidx.media3.common.PlaybackException
import com.example.model.AudioMode

internal fun <T> softwareFirst(codecs: List<T>, isSoftware: (T) -> Boolean): List<T> {
  val (software, other) = codecs.partition(isSoftware)
  return if (software.isEmpty()) codecs else software + other
}

internal fun playbackErrorLabel(code: Int): String =
  when (code) {
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "解码器启动失败"
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> "无法查询解码器"
    PlaybackException.ERROR_CODE_DECODING_FAILED -> "视频解码失败"
    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES -> "解码器不支持此格式"
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "连接超时"
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "网络无法连接"
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "认证失败或拒绝访问"
    else -> "视频流加载失败 ($code)"
  }

private const val GRID_STAGGER_STEP_MS = 220L
private const val GRID_STAGGER_FREE_SLOTS = 2
private const val GRID_STAGGER_MAX_MS = 3_000L

/**
 * Rotation windows shorter than the RTSP connect timeout evict tiles before they ever reach
 * STATE_READY (reconnect storm). Keep user-chosen intervals, but never below timeout + 2s;
 * rotateSec <= 0 keeps rotation disabled.
 */
fun effectiveRotationIntervalSec(rotateSec: Int, connectTimeoutSec: Int): Int {
  if (rotateSec <= 0) return 0
  return maxOf(rotateSec, connectTimeoutSec.coerceIn(1, 60) + 2)
}

/** Connection start offset for grid tiles so large layouts don't open every RTSP session at once. */
fun gridConnectDelayMs(slotIndex: Int): Long {
  val steps = (slotIndex - GRID_STAGGER_FREE_SLOTS + 1).coerceAtLeast(0)
  return (steps * GRID_STAGGER_STEP_MS).coerceAtMost(GRID_STAGGER_MAX_MS)
}

private const val RECONNECT_MAX_BACKOFF_MS = 60_000L

/**
 * Exponential retry backoff: base * 2^(attempts-1) capped at 60s, so failing tiles
 * stop hammering the camera and stop flickering between error and connecting states.
 */
fun reconnectBackoffMs(baseDelaySec: Int, attempts: Int): Long {
  val baseMs = baseDelaySec.coerceIn(1, 3600) * 1_000L
  val shift = (attempts - 1).coerceIn(0, 3)
  return (baseMs shl shift).coerceAtMost(RECONNECT_MAX_BACKOFF_MS)
}

/**
 * Grid tiles only output (and decode) audio for the focused tile; muted/unfocused tiles
 * have their audio track disabled entirely to save CPU and bandwidth.
 */
fun gridTileAudioEnabled(mode: AudioMode, isFocused: Boolean): Boolean =
  mode != AudioMode.MUTE_ALL && isFocused

/**
 * Reduces the decode budget when decoder initialization repeatedly fails (starvation).
 * - 0 events: keep configured budget
 * - 1 event: cap at 4 (HW decoder safe limit) or configured if lower
 * - >=2 events: force budget to 2 (last resort)
 * - configured == 0 (unlimited) treated as 4 for degradation purposes.
 */
fun adaptiveBudget(configuredBudget: Int, decoderStarveEvents: Int): Int {
  if (decoderStarveEvents <= 0) return configuredBudget
  val safeCap = if (configuredBudget == 0) 4 else configuredBudget.coerceAtMost(4)
  return when {
    decoderStarveEvents == 1 -> safeCap
    else -> 2.coerceAtMost(safeCap)
  }
}

/**
 * Warm-pool cap under decoder pressure. The healthy state keeps the pool uncapped so rotation
 * resumes instantly without reconnect churn; decoder-init starvation progressively drains it so
 * [adaptiveBudget] actually relieves decoder/session pressure instead of being undermined by
 * players that stay held (decoders + RTSP sessions) in the warm pool.
 * - memory pressure: drain fully (0)
 * - >=2 starvation events: drain fully (0)
 * - 1 starvation event: cap at 2
 * - 0 events: uncapped (Int.MAX_VALUE)
 */
fun warmCapFor(decoderStarveEvents: Int, memoryPressure: Boolean): Int = when {
  memoryPressure -> 0
  decoderStarveEvents >= 2 -> 0
  decoderStarveEvents == 1 -> 2
  else -> Int.MAX_VALUE
}
