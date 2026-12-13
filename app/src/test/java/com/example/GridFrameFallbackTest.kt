package com.example

import android.graphics.Bitmap
import com.example.model.StreamStatus
import com.example.network.StreamFrameHub
import com.example.network.StreamFrameSource
import com.example.network.StreamRuntimeInfo
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric round-trip: a SurfaceView grid tile (non-capturable) must make the hub fall back
 * to the headless TextureView source so web previews still receive JPEG frames.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GridFrameFallbackTest {

  @After
  fun tearDown() {
    StreamFrameHub.clearForTest()
  }

  @Test
  fun `surface-view grid tile falls back to headless source for web frames`() = runTest {
    val cameraId = 42L
    val headlessCalled = AtomicBoolean(false)
    StreamFrameHub.registerSource(
      cameraId,
      object : StreamFrameSource {
        override val sourceId: String = "fg_surface"
        override val isForeground: Boolean = true
        override val canCaptureBitmap: Boolean = false
        override fun captureBitmap(maxWidth: Int): Bitmap? = null
      },
    )
    StreamFrameHub.registerSource(
      cameraId,
      object : StreamFrameSource {
        override val sourceId: String = "headless_tex"
        override val isForeground: Boolean = false
        override val requiresMainThread: Boolean = false
        override fun captureBitmap(maxWidth: Int): Bitmap {
          headlessCalled.set(true)
          return Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        }
      },
    )
    StreamFrameHub.updateRuntimeInfo(
      cameraId = cameraId,
      sourceId = "fg_surface",
      info = StreamRuntimeInfo(status = StreamStatus.LIVE, videoWidth = 1280, videoHeight = 720),
    )

    val jpeg = StreamFrameHub.captureJpegFrame(cameraId, maxWidth = 320, quality = 70)
    assertTrue(
      "headless fallback not attempted (runtime=${StreamFrameHub.getRuntimeInfo(cameraId).status})",
      headlessCalled.get(),
    )
    assertTrue("fallback frame empty (len=${jpeg?.size})", jpeg != null && jpeg.size > 2)
    // JPEG SOI marker 0xFF 0xD8
    assertEquals(0xFF, jpeg!![0].toInt() and 0xFF)
    assertEquals(0xD8, jpeg[1].toInt() and 0xFF)
  }
}
