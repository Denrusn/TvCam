package com.example.ui.player

enum class FullscreenBackAction {
  CLOSE_PTZ,
  CLOSE_FLOATING_PANEL,
  EXIT_FULLSCREEN,
}

data class FullscreenHudState(
  val isControlsVisible: Boolean = false,
  val isTopInfoVisible: Boolean = false,
  val isPtzOpen: Boolean = false,
  val isFloatingPanelOpen: Boolean = false,
  val isControlsFocused: Boolean = false,
  val isPtzFocused: Boolean = false,
  val isFloatingPanelFocused: Boolean = false,
  val hideControlsDeadlineMs: Long = 0L,
  val hideTopInfoDeadlineMs: Long = 0L,
) {
  fun onVideoOkPressed(nowMs: Long): FullscreenHudState {
    return if (isControlsVisible) {
      copy(
        isControlsVisible = false,
        isTopInfoVisible = false,
        isPtzOpen = false,
        isFloatingPanelOpen = false,
        isControlsFocused = false,
        isPtzFocused = false,
        isFloatingPanelFocused = false,
      )
    } else {
      val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
      copy(
        isControlsVisible = true,
        isTopInfoVisible = true,
        hideControlsDeadlineMs = deadline,
        hideTopInfoDeadlineMs = deadline,
      )
    }
  }

  fun onChannelSwitched(nowMs: Long): FullscreenHudState {
    return if (isControlsVisible) {
      val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
      copy(
        isTopInfoVisible = true,
        hideControlsDeadlineMs = deadline,
        hideTopInfoDeadlineMs = deadline,
      )
    } else {
      copy(
        isTopInfoVisible = true,
        hideTopInfoDeadlineMs = nowMs + SWITCH_OSD_AUTO_HIDE_MS,
      )
    }
  }

  fun onControlsFocusChanged(hasFocus: Boolean, nowMs: Long): FullscreenHudState {
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isControlsFocused = hasFocus,
      hideControlsDeadlineMs = if (isControlsVisible) deadline else hideControlsDeadlineMs,
      hideTopInfoDeadlineMs = if (isControlsVisible) deadline else hideTopInfoDeadlineMs,
    )
  }

  fun onPtzFocusChanged(hasFocus: Boolean, nowMs: Long): FullscreenHudState {
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isPtzFocused = hasFocus,
      hideControlsDeadlineMs = if (isControlsVisible) deadline else hideControlsDeadlineMs,
      hideTopInfoDeadlineMs = if (isControlsVisible) deadline else hideTopInfoDeadlineMs,
    )
  }

  fun onFloatingPanelFocusChanged(hasFocus: Boolean, nowMs: Long): FullscreenHudState {
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isFloatingPanelFocused = hasFocus,
      hideControlsDeadlineMs = if (isControlsVisible) deadline else hideControlsDeadlineMs,
      hideTopInfoDeadlineMs = if (isControlsVisible) deadline else hideTopInfoDeadlineMs,
    )
  }

  fun onControlsInteraction(nowMs: Long): FullscreenHudState {
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      hideControlsDeadlineMs = if (isControlsVisible) deadline else hideControlsDeadlineMs,
      hideTopInfoDeadlineMs = if (isControlsVisible) deadline else hideTopInfoDeadlineMs,
    )
  }

  fun onTogglePtz(nowMs: Long): FullscreenHudState {
    val nextOpen = !isPtzOpen
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isPtzOpen = nextOpen,
      isPtzFocused = if (nextOpen) isPtzFocused else false,
      isFloatingPanelOpen = if (nextOpen) false else isFloatingPanelOpen,
      isFloatingPanelFocused = if (nextOpen) false else isFloatingPanelFocused,
      isControlsVisible = true,
      isTopInfoVisible = true,
      hideControlsDeadlineMs = deadline,
      hideTopInfoDeadlineMs = deadline,
    )
  }

  fun onClosePtz(nowMs: Long): FullscreenHudState {
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isPtzOpen = false,
      isPtzFocused = false,
      hideControlsDeadlineMs = if (isControlsVisible) deadline else hideControlsDeadlineMs,
      hideTopInfoDeadlineMs = if (isControlsVisible) deadline else hideTopInfoDeadlineMs,
    )
  }

  fun onToggleFloatingPanel(nowMs: Long): FullscreenHudState {
    val nextOpen = !isFloatingPanelOpen
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isFloatingPanelOpen = nextOpen,
      isFloatingPanelFocused = if (nextOpen) isFloatingPanelFocused else false,
      isPtzOpen = if (nextOpen) false else isPtzOpen,
      isPtzFocused = if (nextOpen) false else isPtzFocused,
      isControlsVisible = true,
      isTopInfoVisible = true,
      hideControlsDeadlineMs = deadline,
      hideTopInfoDeadlineMs = deadline,
    )
  }

  fun onCloseFloatingPanel(nowMs: Long): FullscreenHudState {
    val deadline = nowMs + CONTROLS_AUTO_HIDE_MS
    return copy(
      isFloatingPanelOpen = false,
      isFloatingPanelFocused = false,
      hideControlsDeadlineMs = if (isControlsVisible) deadline else hideControlsDeadlineMs,
      hideTopInfoDeadlineMs = if (isControlsVisible) deadline else hideTopInfoDeadlineMs,
    )
  }

  fun onBackPressed(nowMs: Long): Pair<FullscreenHudState, FullscreenBackAction> {
    return when {
      isPtzOpen -> onClosePtz(nowMs) to FullscreenBackAction.CLOSE_PTZ
      isFloatingPanelOpen -> onCloseFloatingPanel(nowMs) to FullscreenBackAction.CLOSE_FLOATING_PANEL
      else -> this to FullscreenBackAction.EXIT_FULLSCREEN
    }
  }

  fun tick(nowMs: Long): FullscreenHudState {
    val holdOpen =
      isControlsFocused || isPtzFocused || isPtzOpen || isFloatingPanelFocused || isFloatingPanelOpen
    var nextControls = isControlsVisible
    var nextTopInfo = isTopInfoVisible

    if (nextControls && !holdOpen && nowMs >= hideControlsDeadlineMs) {
      nextControls = false
      if (nowMs >= hideTopInfoDeadlineMs) {
        nextTopInfo = false
      }
    } else if (
      nextTopInfo && !nextControls && !isPtzOpen && !isFloatingPanelOpen && nowMs >= hideTopInfoDeadlineMs
    ) {
      nextTopInfo = false
    }

    return if (nextControls == isControlsVisible && nextTopInfo == isTopInfoVisible) {
      this
    } else {
      copy(
        isControlsVisible = nextControls,
        isTopInfoVisible = nextTopInfo,
      )
    }
  }

  companion object {
    const val CONTROLS_AUTO_HIDE_MS = 3_000L
    const val SWITCH_OSD_AUTO_HIDE_MS = 2_500L

    fun initial(): FullscreenHudState = FullscreenHudState()
  }
}
