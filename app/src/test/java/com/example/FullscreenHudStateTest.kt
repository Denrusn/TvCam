package com.example

import com.example.ui.player.FullscreenBackAction
import com.example.ui.player.FullscreenHudState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullscreenHudStateTest {

  @Test
  fun `entering fullscreen starts completely hidden`() {
    val state = FullscreenHudState.initial()
    assertFalse(state.isControlsVisible)
    assertFalse(state.isTopInfoVisible)
    assertFalse(state.isPtzOpen)
  }

  @Test
  fun `pressing ok on video toggles top info and bottom controls and auto hides after 3 seconds`() {
    var state = FullscreenHudState.initial()

    // First OK shows both top info and bottom controls
    state = state.onVideoOkPressed(nowMs = 1_000L)
    assertTrue(state.isControlsVisible)
    assertTrue(state.isTopInfoVisible)

    // Still visible at 2.9s
    state = state.tick(nowMs = 3_999L)
    assertTrue(state.isControlsVisible)
    assertTrue(state.isTopInfoVisible)

    // Auto-hidden at 3.0s
    state = state.tick(nowMs = 4_000L)
    assertFalse(state.isControlsVisible)
    assertFalse(state.isTopInfoVisible)
  }

  @Test
  fun `pressing ok again while controls are visible hides immediately`() {
    var state = FullscreenHudState.initial().onVideoOkPressed(nowMs = 1_000L)
    assertTrue(state.isControlsVisible)

    state = state.onVideoOkPressed(nowMs = 1_500L)
    assertFalse(state.isControlsVisible)
    assertFalse(state.isTopInfoVisible)
    assertFalse(state.isPtzOpen)
  }

  @Test
  fun `focusing controls or opening ptz pauses auto hide until focus leaves`() {
    var state = FullscreenHudState.initial().onVideoOkPressed(nowMs = 1_000L)

    // User presses D-Pad Down into bottom menu at 2_000ms
    state = state.onControlsFocusChanged(hasFocus = true, nowMs = 2_000L)
    // Even after 10 seconds, menu remains visible while focused
    state = state.tick(nowMs = 12_000L)
    assertTrue(state.isControlsVisible)
    assertTrue(state.isTopInfoVisible)

    // User opens PTZ panel and moves focus out briefly
    state = state.onTogglePtz(nowMs = 12_500L)
    assertTrue(state.isPtzOpen)
    state = state.tick(nowMs = 20_000L)
    assertTrue(state.isControlsVisible)
    assertTrue(state.isPtzOpen)

    // Close PTZ and move focus back to video at 21_000ms
    state = state.onClosePtz(nowMs = 21_000L)
    state = state.onControlsFocusChanged(hasFocus = false, nowMs = 21_000L)
    assertTrue(state.isControlsVisible)

    // Still visible at 23_999ms, hides at 24_000ms
    state = state.tick(nowMs = 23_999L)
    assertTrue(state.isControlsVisible)
    state = state.tick(nowMs = 24_000L)
    assertFalse(state.isControlsVisible)
    assertFalse(state.isTopInfoVisible)
  }

  @Test
  fun `switching channels while hidden shows top info briefly without bottom menu`() {
    var state = FullscreenHudState.initial()

    state = state.onChannelSwitched(nowMs = 5_000L)
    assertFalse(state.isControlsVisible)
    assertTrue(state.isTopInfoVisible)

    // Still visible before 2.5s
    state = state.tick(nowMs = 7_499L)
    assertTrue(state.isTopInfoVisible)
    assertFalse(state.isControlsVisible)

    // Hides at 2.5s
    state = state.tick(nowMs = 7_500L)
    assertFalse(state.isTopInfoVisible)
    assertFalse(state.isControlsVisible)
  }

  @Test
  fun `switching channels while controls visible refreshes 3s timer`() {
    var state = FullscreenHudState.initial().onVideoOkPressed(nowMs = 1_000L)
    state = state.onChannelSwitched(nowMs = 3_000L)

    // At 4_500ms (past original 4_000ms), still visible because refreshed at 3_000ms
    state = state.tick(nowMs = 4_500L)
    assertTrue(state.isControlsVisible)
    assertTrue(state.isTopInfoVisible)

    // Hides at 6_000ms
    state = state.tick(nowMs = 6_000L)
    assertFalse(state.isControlsVisible)
    assertFalse(state.isTopInfoVisible)
  }

  @Test
  fun `back press closes ptz first when open otherwise exits fullscreen`() {
    var state = FullscreenHudState.initial().onVideoOkPressed(nowMs = 1_000L)

    // Without PTZ open, Back exits fullscreen immediately even if controls are shown
    val (_, action1) = state.onBackPressed(nowMs = 1_500L)
    assertEquals(FullscreenBackAction.EXIT_FULLSCREEN, action1)

    // With PTZ open, Back closes PTZ first
    state = state.onTogglePtz(nowMs = 2_000L)
    val (afterBack, action2) = state.onBackPressed(nowMs = 2_500L)
    assertEquals(FullscreenBackAction.CLOSE_PTZ, action2)
    assertFalse(afterBack.isPtzOpen)
    assertTrue(afterBack.isControlsVisible)
  }

  @Test
  fun `floating panel holds hud open, is mutually exclusive with ptz, and closes on back`() {
    var state = FullscreenHudState.initial().onVideoOkPressed(nowMs = 1_000L)

    // Open PTZ first, then open Floating Panel -> PTZ closes automatically
    state = state.onTogglePtz(nowMs = 1_500L)
    assertTrue(state.isPtzOpen)

    state = state.onToggleFloatingPanel(nowMs = 2_000L)
    assertTrue(state.isFloatingPanelOpen)
    assertFalse(state.isPtzOpen)

    // Auto-hide pauses while floating panel is open
    state = state.tick(nowMs = 12_000L)
    assertTrue(state.isControlsVisible)
    assertTrue(state.isFloatingPanelOpen)

    // Back closes floating panel before exiting fullscreen
    val (afterBack, action) = state.onBackPressed(nowMs = 12_500L)
    assertEquals(FullscreenBackAction.CLOSE_FLOATING_PANEL, action)
    assertFalse(afterBack.isFloatingPanelOpen)
    assertTrue(afterBack.isControlsVisible)

    // Closing floating panel allows auto-hide after 3s
    val hidden = afterBack.tick(nowMs = 15_500L)
    assertFalse(hidden.isControlsVisible)
    assertFalse(hidden.isTopInfoVisible)
  }
}
