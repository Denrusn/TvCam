package com.example

import android.graphics.Bitmap
import com.example.model.StreamStatus
import com.example.network.StreamFrameHub
import com.example.network.StreamFrameSource
import com.example.network.StreamRuntimeInfo
import com.example.ui.player.gridConnectDelayMs
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GridRenderStaggerTest {

  @After
  fun tearDown() {
    StreamFrameHub.clearForTest()
  }

  @Test
  fun `first grid tile connects immediately and later tiles are staggered`() {
    assertEquals(0L, gridConnectDelayMs(0))
    assertEquals(0L, gridConnectDelayMs(1))
    assertTrue(gridConnectDelayMs(2) > 0L)
    assertTrue(gridConnectDelayMs(3) > gridConnectDelayMs(2))
  }

  @Test
  fun `stagger delay is capped so the last tile starts within a few seconds`() {
    val last = gridConnectDelayMs(15)
    assertTrue(last >= 1500L)
    assertTrue(last <= 5000L)
    // All later indexes are clamped to the same cap
    assertEquals(last, gridConnectDelayMs(63))
  }

  private fun surfaceForegroundSource() =
    object : StreamFrameSource {
      override val sourceId: String = "fg_surface"
      override val isForeground: Boolean = true
      override val canCaptureBitmap: Boolean = false
      override fun captureBitmap(maxWidth: Int): Bitmap? = null
    }

  @Test
  fun `surface-view grid tile reports itself as non-capturable`() {
    val cameraId = 42L
    StreamFrameHub.registerSource(cameraId, surfaceForegroundSource())
    assertFalse(
      "surface-view foreground tile must not count as capturable",
      StreamFrameHub.hasCapturableForegroundSource(cameraId),
    )
  }

  /**
   * Plain JVM test: android.jar Bitmap stubs throw "not mocked", so this test verifies only
   * that the hub attempts the headless fallback source. The full JPEG round-trip is covered
   * by [GridFrameFallbackTest] under Robolectric where real Bitmaps work.
   */
  @Test
  fun `surface-view grid tile attempts headless fallback for web frames`() = runBlocking {
    val cameraId = 42L
    val headlessCalled = AtomicBoolean(false)
    StreamFrameHub.registerSource(cameraId, surfaceForegroundSource())
    StreamFrameHub.registerSource(
      cameraId,
      object : StreamFrameSource {
        override val sourceId: String = "headless_tex"
        override val isForeground: Boolean = false
        override val requiresMainThread: Boolean = false
        override fun captureBitmap(maxWidth: Int): Bitmap? {
          headlessCalled.set(true)
          return null
        }
      },
    )
    StreamFrameHub.updateRuntimeInfo(
      cameraId = cameraId,
      sourceId = "fg_surface",
      info = StreamRuntimeInfo(status = StreamStatus.LIVE, videoWidth = 1280, videoHeight = 720),
    )

    StreamFrameHub.captureJpegFrame(cameraId, maxWidth = 320, quality = 70)
    assertTrue(
      "headless fallback not attempted (runtime=${StreamFrameHub.getRuntimeInfo(cameraId).status})",
      headlessCalled.get(),
    )
  }

  @Test
  fun `texture-view grid tile still counts as capturable foreground`() {
    val cameraId = 43L
    StreamFrameHub.registerSource(
      cameraId,
      object : StreamFrameSource {
        override val sourceId: String = "fg_texture"
        override val isForeground: Boolean = true
        override fun captureBitmap(maxWidth: Int): Bitmap {
          return Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        }
      },
    )
    assertTrue(StreamFrameHub.hasCapturableForegroundSource(cameraId))
  }
}
