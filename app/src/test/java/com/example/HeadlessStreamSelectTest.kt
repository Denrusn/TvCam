package com.example

import com.example.ui.player.selectHeadlessCameraIds
import org.junit.Assert.assertEquals
import org.junit.Test

class HeadlessStreamSelectTest {

  @Test
  fun `headless selection caps streams and yields nothing under memory pressure`() {
    val req = listOf(1L, 2L, 3L, 4L)
    assertEquals(listOf(1L, 2L, 3L), selectHeadlessCameraIds(req, { false }, 3, memoryPressure = false))
    assertEquals(emptyList<Long>(), selectHeadlessCameraIds(req, { false }, 3, memoryPressure = true))
    assertEquals(listOf(1L, 3L, 4L), selectHeadlessCameraIds(req, { it == 2L }, 3, false)) // capturable foreground source skipped
  }
}
