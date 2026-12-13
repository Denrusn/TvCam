package com.example

import androidx.media3.common.PlaybackException
import com.example.data.preferences.MonitorSettings
import com.example.ui.player.playbackErrorLabel
import com.example.ui.player.softwareFirst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GridPlaybackDiagnosticsTest {
  @Test
  fun movesSoftwareDecodersAheadWithoutDiscardingHardwareFallbacks() {
    val codecs = listOf("hw1", "sw1", "hw2", "sw2")
    assertEquals(listOf("sw1", "sw2", "hw1", "hw2"), softwareFirst(codecs) { it.startsWith("sw") })
  }

  @Test
  fun preservesOriginalOrderWhenThereIsNoSoftwareDecoder() {
    val codecs = listOf("hw1", "hw2")
    assertEquals(codecs, softwareFirst(codecs) { false })
  }

  @Test
  fun distinguishesDecoderInitializationFromNetworkTimeout() {
    assertEquals("解码器启动失败", playbackErrorLabel(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
    assertEquals("连接超时", playbackErrorLabel(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
  }

  @Test
  fun includesNumericCodeForUnclassifiedErrors() {
    assertEquals("视频流加载失败 (1000)", playbackErrorLabel(1000))
  }

  @Test
  fun gridRenderAndSoftwareDecodeExperimentsAreOptIn() {
    val defaults = MonitorSettings()
    assertFalse("TextureView must stay the default grid renderer", defaults.gridUseSurfaceView)
    assertFalse(defaults.preferSoftwareDecodingInGrid)
  }
}
