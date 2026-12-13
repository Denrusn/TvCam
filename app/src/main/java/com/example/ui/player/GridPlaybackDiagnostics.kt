package com.example.ui.player

import androidx.media3.common.PlaybackException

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

/** Connection start offset for grid tiles so large layouts don't open every RTSP session at once. */
fun gridConnectDelayMs(slotIndex: Int): Long {
  val steps = (slotIndex - GRID_STAGGER_FREE_SLOTS + 1).coerceAtLeast(0)
  return (steps * GRID_STAGGER_STEP_MS).coerceAtMost(GRID_STAGGER_MAX_MS)
}
