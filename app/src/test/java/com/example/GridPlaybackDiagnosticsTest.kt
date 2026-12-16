package com.example

import androidx.media3.common.PlaybackException
import com.example.data.preferences.MonitorSettings
import com.example.model.AudioMode
import com.example.ui.player.adaptiveBudget
import com.example.ui.player.effectiveRotationIntervalSec
import com.example.ui.player.gridTileAudioEnabled
import com.example.ui.player.playbackErrorLabel
import com.example.ui.player.reconnectBackoffMs
import com.example.ui.player.softwareFirst
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
  fun gridRenderStaysOptInButSoftwareDecodeIsDefaultForLargeGrids() {
    val defaults = MonitorSettings()
    assertFalse("TextureView must stay the default grid renderer", defaults.gridUseSurfaceView)
    assertTrue(
      "software decode must default on: TV HW decoder concurrency (2-4) starves 15-camera grids",
      defaults.preferSoftwareDecodingInGrid,
    )
    assertEquals(
      "decode budget must default to the HW-safe 4 tiles",
      4,
      defaults.gridLiveBudget,
    )
  }

  @Test
  fun tinycamAlignedDefaultsAreRotatingFifteenSecondsAndAutoMainUpgrade() {
    val defaults = MonitorSettings()
    assertEquals(15, defaults.gridRotateIntervalSec)
    assertTrue(defaults.fullscreenAutoMainStream)
    assertEquals(10, defaults.connectTimeoutSec)
  }

  @Test
  fun effectiveRotationIntervalFloorsAtConnectTimeoutPlusTwoSeconds() {
    assertEquals(0, effectiveRotationIntervalSec(0, 10))
    assertEquals(15, effectiveRotationIntervalSec(15, 10))
    assertEquals(12, effectiveRotationIntervalSec(5, 10))
    assertEquals(7, effectiveRotationIntervalSec(5, 5))
    assertEquals(3, effectiveRotationIntervalSec(3, 1))
  }

  @Test
  fun reconnectBackoffGrowsExponentiallyAndCapsAtOneMinute() {
    assertEquals(5_000L, reconnectBackoffMs(baseDelaySec = 5, attempts = 1))
    assertEquals(10_000L, reconnectBackoffMs(baseDelaySec = 5, attempts = 2))
    assertEquals(20_000L, reconnectBackoffMs(baseDelaySec = 5, attempts = 3))
    assertEquals(40_000L, reconnectBackoffMs(baseDelaySec = 5, attempts = 4))
    assertEquals(40_000L, reconnectBackoffMs(baseDelaySec = 5, attempts = 10))
    assertEquals(60_000L, reconnectBackoffMs(baseDelaySec = 10, attempts = 4))
  }

  @Test
  fun gridTilesOnlyOutputAudioOnFocusedTile() {
    assertFalse(gridTileAudioEnabled(AudioMode.MUTE_ALL, isFocused = true))
    assertFalse(gridTileAudioEnabled(AudioMode.FOCUSED_ONLY, isFocused = false))
    assertTrue(gridTileAudioEnabled(AudioMode.FOCUSED_ONLY, isFocused = true))
    assertFalse(
      "unfocused tiles must not decode audio even in ALL mode",
      gridTileAudioEnabled(AudioMode.ALL_UNMUTED, isFocused = false),
    )
    assertTrue(gridTileAudioEnabled(AudioMode.ALL_UNMUTED, isFocused = true))
  }

  @Test
  fun `adaptive budget degrades on decoder starvation`() {
    assertEquals(6, adaptiveBudget(6, 0))
    assertEquals(4, adaptiveBudget(6, 1))
    assertEquals(4, adaptiveBudget(8, 1))
    assertEquals(2, adaptiveBudget(6, 2))
    assertEquals(2, adaptiveBudget(0, 2))
    assertEquals(4, adaptiveBudget(0, 1))
    assertEquals(0, adaptiveBudget(0, 0))
  }
}
