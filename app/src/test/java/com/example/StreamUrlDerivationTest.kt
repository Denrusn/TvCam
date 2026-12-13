package com.example

import com.example.data.local.CameraEntity
import com.example.model.deriveMainStreamUrl
import com.example.model.deriveSubStreamUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamUrlDerivationTest {

  private fun cam(rtspUrl: String, subRtspUrl: String = "") =
    CameraEntity(
      name = "c",
      rtspUrl = rtspUrl,
      sortOrder = 0,
      enabled = true,
      useTcp = true,
      subRtspUrl = subRtspUrl,
    )

  @Test
  fun `tp-link stream1 derives stream2 sub`() {
    assertEquals(
      "rtsp://admin:123@192.168.1.64:554/stream2",
      deriveSubStreamUrl("rtsp://admin:123@192.168.1.64:554/stream1"),
    )
  }

  @Test
  fun `tp-link stream2 derives stream1 main`() {
    assertEquals(
      "rtsp://admin:123@192.168.1.64:554/stream1",
      deriveMainStreamUrl("rtsp://admin:123@192.168.1.64:554/stream2"),
    )
  }

  @Test
  fun `dahua subtype parameter derives both directions`() {
    assertEquals(
      "rtsp://192.168.1.10:554/cam/realmonitor?channel=1&subtype=1",
      deriveSubStreamUrl("rtsp://192.168.1.10:554/cam/realmonitor?channel=1&subtype=0"),
    )
    assertEquals(
      "rtsp://192.168.1.10:554/cam/realmonitor?channel=1&subtype=0",
      deriveMainStreamUrl("rtsp://192.168.1.10:554/cam/realmonitor?channel=1&subtype=1"),
    )
  }

  @Test
  fun `hikvision channel 101 derives 102`() {
    assertEquals(
      "rtsp://192.168.1.64:554/Streaming/Channels/102",
      deriveSubStreamUrl("rtsp://192.168.1.64:554/Streaming/Channels/101"),
    )
    assertEquals(
      "rtsp://192.168.1.64:554/Streaming/Channels/101",
      deriveMainStreamUrl("rtsp://192.168.1.64:554/Streaming/Channels/102"),
    )
  }

  @Test
  fun `ip octet 101 is not mistaken for channel number`() {
    assertNull(deriveSubStreamUrl("rtsp://admin:pw@192.168.1.101:554/live"))
  }

  @Test
  fun `unknown url form returns null`() {
    assertNull(deriveSubStreamUrl("rtsp://192.168.1.9:554/ch1/main"))
    assertNull(deriveMainStreamUrl("rtsp://192.168.1.9:554/ch1/main"))
  }

  @Test
  fun `grid falls back to derived sub when subRtspUrl is blank`() {
    assertEquals(
      "rtsp://192.168.1.64:554/stream2",
      cam("rtsp://192.168.1.64:554/stream1").effectiveStreamUrl(preferSubStream = true),
    )
  }

  @Test
  fun `explicit sub url wins over derivation`() {
    assertEquals(
      "rtsp://custom/sub",
      cam("rtsp://192.168.1.64:554/stream1", subRtspUrl = "rtsp://custom/sub").effectiveStreamUrl(preferSubStream = true),
    )
  }

  @Test
  fun `already-sub imported url stays unchanged for grid`() {
    assertEquals(
      "rtsp://192.168.1.64:554/stream2",
      cam("rtsp://192.168.1.64:554/stream2").effectiveStreamUrl(preferSubStream = true),
    )
    assertEquals(
      "rtsp://192.168.1.64:554/stream2",
      cam("rtsp://192.168.1.64:554/stream2").effectiveStreamUrl(preferSubStream = false),
    )
  }

  @Test
  fun `fullscreen auto upgrades sub import to derived main stream`() {
    assertEquals(
      "rtsp://192.168.1.64:554/stream1",
      cam("rtsp://192.168.1.64:554/stream2").fullscreenStreamUrl(autoUpgradeMain = true),
    )
  }

  @Test
  fun `fullscreen keeps imported url when auto upgrade is off`() {
    assertEquals(
      "rtsp://192.168.1.64:554/stream2",
      cam("rtsp://192.168.1.64:554/stream2").fullscreenStreamUrl(autoUpgradeMain = false),
    )
  }

  @Test
  fun `fullscreen upgrade is a no-op for main or unmatchable urls`() {
    val main = cam("rtsp://192.168.1.64:554/stream1")
    assertEquals(main.rtspUrl, main.fullscreenStreamUrl(autoUpgradeMain = true))
    val odd = cam("rtsp://192.168.1.9:554/ch1/main")
    assertEquals(odd.rtspUrl, odd.fullscreenStreamUrl(autoUpgradeMain = true))
  }
}
