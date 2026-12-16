package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ControlCamera
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.CameraEntity
import com.example.data.preferences.MonitorSettings
import com.example.floating.FloatingWindowHelper
import com.example.floating.FloatingWindowRuntimeState
import com.example.model.FloatingCorner
import com.example.model.FloatingWindowSize
import com.example.model.GridLayoutMode
import com.example.onvif.OnvifPreset
import com.example.ui.MonitorOverlay
import com.example.ui.MonitorUiState
import com.example.ui.MonitorViewModel
import com.example.ui.OnvifUiState
import com.example.ui.components.TvActionButton
import com.example.ui.player.CameraGridBoard
import com.example.ui.player.FullscreenBackAction
import com.example.ui.player.FullscreenHudState
import com.example.ui.player.HeadlessStreamHost
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldLive
import com.example.update.UpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun MonitorHomeScreen(
  viewModel: MonitorViewModel,
  isInPipMode: Boolean = false,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val updateState by viewModel.updateState.collectAsStateWithLifecycle()
  val onvifState by viewModel.onvifState.collectAsStateWithLifecycle()
  val floatingState by viewModel.floatingWindowState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }
  var showQuickAddDialog by remember { mutableStateOf(false) }
  var hudState by remember { mutableStateOf(FullscreenHudState.initial()) }
  var hasOverlayPermission by remember { mutableStateOf(FloatingWindowHelper.canDrawOverlays(context)) }
  var pendingFloatingCamera by remember { mutableStateOf<CameraEntity?>(null) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        val granted = FloatingWindowHelper.canDrawOverlays(context)
        hasOverlayPermission = granted
        val pending = pendingFloatingCamera
        if (granted && pending != null) {
          pendingFloatingCamera = null
          viewModel.startFloatingWindow(pending)
        }
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val hudPrimaryFocusRequester = remember { FocusRequester() }
  val showHudPillRequester = remember { FocusRequester() }
  val fullscreenTileRequester = remember { FocusRequester() }
  val backToGridRequester = remember { FocusRequester() }
  val ptzUpButtonRequester = remember { FocusRequester() }
  val floatingPanelPrimaryRequester = remember { FocusRequester() }

  var prevHudVisible by remember { mutableStateOf(state.isHudVisible) }
  var prevFocusedCameraId by remember { mutableStateOf<Long?>(null) }
  var pendingRestoreCameraId by remember { mutableStateOf<Long?>(null) }
  var prevOverlay by remember { mutableStateOf(MonitorOverlay.NONE) }
  var prevQuickAddOpen by remember { mutableStateOf(false) }

  // Enter fullscreen cleanly with hidden HUD & focus on video; restore grid focus when exiting
  // Auto-clear the memory-pressure flag after a cooldown so the grid budget recovers.
  LaunchedEffect(state.memoryPressure) {
    if (state.memoryPressure) {
      delay(60_000L)
      viewModel.onMemoryPressure(false)
    }
  }

  LaunchedEffect(state.focusedCameraId, state.activeOverlay) {
    val curFocused = state.focusedCameraId
    val now = System.currentTimeMillis()
    if (curFocused == null) {
      hudState = FullscreenHudState.initial()
    } else if (prevFocusedCameraId == null) {
      hudState = FullscreenHudState.initial()
      if (state.activeOverlay == MonitorOverlay.NONE) {
        delay(40)
        runCatching { fullscreenTileRequester.requestFocus() }
      }
    } else if (prevFocusedCameraId != curFocused) {
      val cam = state.enabledCameras.firstOrNull { it.id == curFocused }
      var nextHud = hudState.onChannelSwitched(now)
      if (cam?.ptzSupported != true && nextHud.isPtzOpen) {
        nextHud = nextHud.onClosePtz(now)
      }
      hudState = nextHud
      if (!nextHud.isControlsFocused && !nextHud.isPtzOpen && !nextHud.isFloatingPanelOpen && state.activeOverlay == MonitorOverlay.NONE) {
        delay(40)
        runCatching { fullscreenTileRequester.requestFocus() }
      }
    }
    if (prevFocusedCameraId != null && curFocused == null) {
      pendingRestoreCameraId = prevFocusedCameraId
    }
    prevFocusedCameraId = curFocused
  }

  // Auto-hide fullscreen HUD (top info + bottom menu) after 3s idle (or 2.5s after channel switch)
  LaunchedEffect(
    state.focusedCameraId != null,
    hudState.isControlsVisible,
    hudState.isTopInfoVisible,
    hudState.isControlsFocused,
    hudState.isPtzFocused,
    hudState.isPtzOpen,
    hudState.isFloatingPanelFocused,
    hudState.isFloatingPanelOpen,
  ) {
    if (
      state.focusedCameraId != null &&
        (hudState.isControlsVisible || hudState.isTopInfoVisible)
    ) {
      while (true) {
        delay(200L)
        val next = hudState.tick(System.currentTimeMillis())
        if (next != hudState) {
          hudState = next
        }
        if (!next.isControlsVisible && !next.isTopInfoVisible) break
      }
    }
  }

  // Ensure fullscreen video tile reclaims focus whenever controls hide
  LaunchedEffect(hudState.isControlsVisible, state.focusedCameraId, state.activeOverlay) {
    if (
      state.focusedCameraId != null &&
        !hudState.isControlsVisible &&
        state.activeOverlay == MonitorOverlay.NONE
    ) {
      runCatching { fullscreenTileRequester.requestFocus() }
    }
  }

  // Smoothly transfer focus when toggling top HUD bar visibility
  LaunchedEffect(state.isHudVisible, state.focusedCameraId, state.activeOverlay, state.enabledCameras.isEmpty()) {
    if (
      state.enabledCameras.isNotEmpty() &&
        state.focusedCameraId == null &&
        state.activeOverlay == MonitorOverlay.NONE &&
        !showQuickAddDialog
    ) {
      if (state.isHudVisible && !prevHudVisible) {
        delay(40)
        runCatching { hudPrimaryFocusRequester.requestFocus() }
      } else if (!state.isHudVisible && prevHudVisible) {
        delay(40)
        runCatching { showHudPillRequester.requestFocus() }
      }
    }
    prevHudVisible = state.isHudVisible
  }

  // Restore sensible focus when closing overlays / quick add dialog
  LaunchedEffect(state.activeOverlay, showQuickAddDialog) {
    val closedOverlay = prevOverlay != MonitorOverlay.NONE && state.activeOverlay == MonitorOverlay.NONE
    val closedQuickAdd = prevQuickAddOpen && !showQuickAddDialog
    if ((closedOverlay || closedQuickAdd) && state.activeOverlay == MonitorOverlay.NONE && !showQuickAddDialog) {
      delay(40)
      if (state.focusedCameraId != null) {
        if (hudState.isControlsVisible) {
          runCatching { backToGridRequester.requestFocus() }
        } else {
          runCatching { fullscreenTileRequester.requestFocus() }
        }
      } else if (state.enabledCameras.isNotEmpty()) {
        if (state.isHudVisible) {
          runCatching { hudPrimaryFocusRequester.requestFocus() }
        } else {
          runCatching { showHudPillRequester.requestFocus() }
        }
      }
    }
    prevOverlay = state.activeOverlay
    prevQuickAddOpen = showQuickAddDialog
  }

  // Keep screen on for surveillance TV monitoring
  DisposableEffect(state.settings.keepScreenOn) {
    val window = (context as? Activity)?.window
    if (state.settings.keepScreenOn) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  LaunchedEffect(state.snackbarMessage) {
    val msg = state.snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearMessage()
  }

  // Exit PTZ panel, exit fullscreen to grid on Back press, or reveal HUD if hidden on TV remote
  BackHandler(
    enabled =
      state.activeOverlay == MonitorOverlay.NONE &&
        (state.focusedCameraId != null || (!state.isHudVisible && state.enabledCameras.isNotEmpty()))
  ) {
    if (state.focusedCameraId != null) {
      val (nextHud, action) = hudState.onBackPressed(System.currentTimeMillis())
      hudState = nextHud
      when (action) {
        FullscreenBackAction.CLOSE_PTZ -> {
          runCatching { backToGridRequester.requestFocus() }
        }
        FullscreenBackAction.CLOSE_FLOATING_PANEL -> {
          runCatching { backToGridRequester.requestFocus() }
        }
        FullscreenBackAction.EXIT_FULLSCREEN -> {
          viewModel.setFocusedCamera(null)
        }
      }
    } else if (!state.isHudVisible) {
      viewModel.setHudVisible(true)
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    val visibleForegroundIds =
      remember(
        state.enabledCameras,
        state.currentPage,
        state.focusedCameraId,
        state.settings.gridMode,
      ) {
        when {
          state.enabledCameras.isEmpty() -> emptySet()
          state.focusedCameraId != null -> setOf(state.focusedCameraId!!)
          else -> {
            val slots = state.settings.gridMode.maxSlots
            val start = state.currentPage * slots
            state.enabledCameras.drop(start).take(slots).map { it.id }.toSet()
          }
        }
      }

    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      // Offscreen on-demand stream decoders for web clients viewing cameras not on the TV screen
      HeadlessStreamHost(
        enabledCameras = state.enabledCameras,
        visibleForegroundCameraIds = visibleForegroundIds,
        preferSubStream = state.settings.preferSubStreamInGrid,
        autoReconnect = state.settings.autoReconnect,
        reconnectDelaySec = state.settings.reconnectDelaySec,
        memoryPressure = state.memoryPressure,
        modifier = Modifier.align(Alignment.TopStart),
      )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
            if (event.type == KeyEventType.KeyDown) {
              when (event.key) {
                Key.Menu, Key.Info -> {
                  if (state.focusedCameraId == null) {
                    viewModel.toggleHudVisibility()
                  } else {
                    hudState = hudState.onVideoOkPressed(System.currentTimeMillis())
                  }
                  true
                }
                Key.ChannelUp, Key.MediaPrevious -> {
                  if (state.focusedCameraId != null) viewModel.stepFocusedCamera(-1)
                  else viewModel.stepPage(-1)
                  true
                }
                Key.ChannelDown, Key.MediaNext -> {
                  if (state.focusedCameraId != null) viewModel.stepFocusedCamera(1)
                  else viewModel.stepPage(1)
                  true
                }
                else -> false
              }
            } else {
              false
            }
          },
    ) {
      if (state.enabledCameras.isEmpty()) {
        EmptyMonitorOnboarding(
          state = state,
          onOpenQrPairing = { viewModel.openOverlay(MonitorOverlay.QR_PAIRING) },
          onOpenOnvifDiscovery = { viewModel.openOverlay(MonitorOverlay.ONVIF_DISCOVERY) },
          onOpenQuickAdd = { showQuickAddDialog = true },
          onOpenManager = { viewModel.openOverlay(MonitorOverlay.CAMERA_MANAGER) },
          onSelectGrid = viewModel::setGridMode,
          onOpenSettings = { viewModel.openOverlay(MonitorOverlay.SETTINGS) },
          modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
        )
      } else if (state.focusedCameraId != null) {
        val fullscreenCam = state.enabledCameras.firstOrNull { it.id == state.focusedCameraId }
        // Fullscreen single-camera view: HUD/controls hidden by default, toggled by OK and auto-hidden in 3s
        Box(modifier = Modifier.fillMaxSize()) {
          CameraGridBoard(
            cameras = state.enabledCameras,
            pageIndex = state.currentPage,
            focusedCameraId = state.focusedCameraId,
            activeTileCameraId = state.activeTileCameraId,
            settings = state.settings,
            onCameraClick = {
              hudState = hudState.onVideoOkPressed(System.currentTimeMillis())
            },
            onCameraFocusChanged = viewModel::onTileFocusChanged,
            onEmptySlotClick = { showQuickAddDialog = true },
            fullscreenTileFocusRequester = fullscreenTileRequester,
            fullscreenControlsFocusRequester = backToGridRequester,
            showFullscreenOsd = !isInPipMode && hudState.isTopInfoVisible,
            isFullscreenControlsVisible = !isInPipMode && hudState.isControlsVisible,
            onFullscreenStepCamera = { delta ->
              hudState = hudState.onChannelSwitched(System.currentTimeMillis())
              viewModel.stepFocusedCamera(delta)
            },
            modifier = Modifier.fillMaxSize(),
          )

          if (!isInPipMode && state.activeOverlay == MonitorOverlay.NONE) {
            AnimatedVisibility(
              visible = hudState.isPtzOpen && fullscreenCam != null && fullscreenCam.ptzSupported,
              enter = fadeIn(),
              exit = fadeOut(),
              modifier =
                Modifier.align(Alignment.CenterEnd)
                  .windowInsetsPadding(WindowInsets.safeDrawing)
                  .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp),
            ) {
              if (fullscreenCam != null) {
                LaunchedEffect(fullscreenCam.id, hudState.isPtzOpen) {
                  if (hudState.isPtzOpen) {
                    viewModel.loadPtzPresets(fullscreenCam)
                    delay(40)
                    runCatching { ptzUpButtonRequester.requestFocus() }
                  }
                }
                FullscreenPtzPanel(
                  camera = fullscreenCam,
                  onvifState = onvifState,
                  upButtonRequester = ptzUpButtonRequester,
                  onFocusChanged = { hasFocus ->
                    hudState = hudState.onPtzFocusChanged(hasFocus, System.currentTimeMillis())
                  },
                  onMove = { px, ty, zx ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.ptzStepMove(fullscreenCam, px, ty, zx)
                  },
                  onStop = {
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.ptzStopNow(fullscreenCam)
                  },
                  onGotoPreset = { preset ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.gotoPtzPreset(fullscreenCam, preset)
                  },
                  onClose = {
                    hudState = hudState.onClosePtz(System.currentTimeMillis())
                    runCatching { backToGridRequester.requestFocus() }
                  },
                )
              }
            }

            AnimatedVisibility(
              visible = hudState.isFloatingPanelOpen && fullscreenCam != null,
              enter = fadeIn(),
              exit = fadeOut(),
              modifier =
                Modifier.align(Alignment.CenterEnd)
                  .windowInsetsPadding(WindowInsets.safeDrawing)
                  .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 84.dp),
            ) {
              if (fullscreenCam != null) {
                LaunchedEffect(fullscreenCam.id, hudState.isFloatingPanelOpen) {
                  if (hudState.isFloatingPanelOpen) {
                    hasOverlayPermission = FloatingWindowHelper.canDrawOverlays(context)
                    delay(40)
                    runCatching { floatingPanelPrimaryRequester.requestFocus() }
                  }
                }
                FullscreenFloatingPanel(
                  camera = fullscreenCam,
                  settings = state.settings,
                  floatingState = floatingState,
                  hasOverlayPermission = hasOverlayPermission,
                  isPipSupported = FloatingWindowHelper.isPictureInPictureSupported(context),
                  primaryFocusRequester = floatingPanelPrimaryRequester,
                  onFocusChanged = { hasFocus ->
                    hudState = hudState.onFloatingPanelFocusChanged(hasFocus, System.currentTimeMillis())
                  },
                  onStartOrSwitchFloating = {
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    if (FloatingWindowHelper.canDrawOverlays(context)) {
                      viewModel.startFloatingWindow(fullscreenCam)
                    } else {
                      pendingFloatingCamera = fullscreenCam
                      runCatching {
                        context.startActivity(FloatingWindowHelper.createOverlayPermissionIntent(context))
                      }.onFailure {
                        pendingFloatingCamera = null
                        viewModel.showMessage("当前电视系统不支持系统悬浮窗授权，可尝试使用下方的系统画中画 (PiP)")
                      }
                    }
                  },
                  onStopFloating = {
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.stopFloatingWindow()
                  },
                  onEnterPip = {
                    val activity = context as? Activity
                    if (activity == null || !FloatingWindowHelper.enterPictureInPicture(activity)) {
                      viewModel.showMessage("当前设备暂不支持系统画中画模式")
                    }
                  },
                  onSelectCorner = { corner ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.setFloatingCorner(corner)
                  },
                  onSelectSize = { size ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.setFloatingWindowSize(size)
                  },
                  onSelectOpacity = { opacity ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.setFloatingOpacityPercent(opacity)
                  },
                  onToggleMuted = { muted ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.setFloatingMuted(muted)
                  },
                  onToggleOsd = { show ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.setFloatingShowOsd(show)
                  },
                  onToggleSubStream = { useSub ->
                    hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                    viewModel.setFloatingUseSubStream(useSub)
                  },
                  onClose = {
                    hudState = hudState.onCloseFloatingPanel(System.currentTimeMillis())
                    runCatching { backToGridRequester.requestFocus() }
                  },
                )
              }
            }

            AnimatedVisibility(
              visible = hudState.isControlsVisible,
              enter = fadeIn(),
              exit = fadeOut(),
              modifier =
                Modifier.align(Alignment.BottomCenter)
                  .windowInsetsPadding(WindowInsets.safeDrawing)
                  .padding(16.dp),
            ) {
              val isCurrentFloating =
                floatingState.isRunning && floatingState.cameraId == fullscreenCam?.id
              FullscreenCameraControls(
                ptzSupported = fullscreenCam?.ptzSupported == true,
                isPtzOpen = hudState.isPtzOpen,
                isFloatingPanelOpen = hudState.isFloatingPanelOpen,
                isCurrentCameraFloating = isCurrentFloating,
                onControlsFocusChanged = { hasFocus ->
                  hudState = hudState.onControlsFocusChanged(hasFocus, System.currentTimeMillis())
                },
                onTogglePtz = {
                  hudState = hudState.onTogglePtz(System.currentTimeMillis())
                },
                onToggleFloatingPanel = {
                  hudState = hudState.onToggleFloatingPanel(System.currentTimeMillis())
                },
                onBackToGrid = { viewModel.setFocusedCamera(null) },
                onPrevCamera = {
                  hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                  viewModel.stepFocusedCamera(-1)
                },
                onNextCamera = {
                  hudState = hudState.onControlsInteraction(System.currentTimeMillis())
                  viewModel.stepFocusedCamera(1)
                },
                backButtonRequester = backToGridRequester,
                upToVideoRequester = fullscreenTileRequester,
              )
            }
          }
        }
      } else {
        // Non-overlapping vertical split so D-pad Up from top row naturally reaches top HUD bar
        Column(modifier = Modifier.fillMaxSize()) {
          AnimatedVisibility(
            visible = state.isHudVisible,
            enter = fadeIn(),
            exit = fadeOut(),
          ) {
            MonitorTopHudBar(
              state = state,
              primaryFocusRequester = hudPrimaryFocusRequester,
              onSelectGrid = viewModel::setGridMode,
              onPrevPage = { viewModel.stepPage(-1) },
              onNextPage = { viewModel.stepPage(1) },
              onOpenQr = { viewModel.openOverlay(MonitorOverlay.QR_PAIRING) },
              onOpenManager = { viewModel.openOverlay(MonitorOverlay.CAMERA_MANAGER) },
              onOpenSettings = { viewModel.openOverlay(MonitorOverlay.SETTINGS) },
              onHideHud = { viewModel.setHudVisible(false) },
              modifier =
                Modifier.windowInsetsPadding(
                  WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                ),
            )
          }

          Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CameraGridBoard(
              cameras = state.enabledCameras,
              pageIndex = state.currentPage,
              focusedCameraId = null,
              activeTileCameraId = state.activeTileCameraId,
              settings = state.settings,
              memoryPressure = state.memoryPressure,
              onCameraClick = { cam -> viewModel.setFocusedCamera(cam.id) },
              onCameraFocusChanged = viewModel::onTileFocusChanged,
              onEmptySlotClick = { showQuickAddDialog = true },
              topRowUpFocusRequester = if (!state.isHudVisible) showHudPillRequester else null,
              restoreFocusCameraId = pendingRestoreCameraId,
              onRestoredFocus = { pendingRestoreCameraId = null },
              modifier = Modifier.fillMaxSize(),
            )

            if (!state.isHudVisible) {
              com.example.ui.components.TvFocusableSurface(
                onClick = { viewModel.setHudVisible(true) },
                shape = RoundedCornerShape(999.dp),
                containerColor = Color.Black.copy(alpha = 0.72f),
                focusedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp)
                    .focusRequester(showHudPillRequester)
                    .testTag("show_hud_pill"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    Icons.Filled.Menu,
                    contentDescription = "显示菜单栏",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "${state.settings.gridMode.shortLabel} · 菜单",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                  )
                }
              }
            }
          }
        }
      }

      // Modal Overlays wrapped in platform Dialog so TV D-pad focus stays trapped inside
      when (state.activeOverlay) {
        MonitorOverlay.QR_PAIRING -> {
          androidx.compose.ui.window.Dialog(
            onDismissRequest = viewModel::closeOverlay,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
          ) {
            QrPairingOverlay(
              lanServer = state.lanServer,
              serverEnabled = state.settings.serverEnabled,
              currentPin = state.settings.accessPin,
              onToggleServer = viewModel::setServerEnabled,
              onSelectInterface = viewModel::selectLanInterface,
              onRefreshNetwork = viewModel::refreshLanInterfaces,
              onSavePin = viewModel::setAccessPin,
              onClose = viewModel::closeOverlay,
            )
          }
        }
        MonitorOverlay.CAMERA_MANAGER -> {
          androidx.compose.ui.window.Dialog(
            onDismissRequest = viewModel::closeOverlay,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
          ) {
            CameraManagerOverlay(
              cameras = state.allCameras,
              onAddCamera = viewModel::addCamera,
              onUpdateCamera = viewModel::updateCamera,
              onToggleEnabled = viewModel::toggleCameraEnabled,
              onMoveCamera = viewModel::moveCamera,
              onMoveToTop = viewModel::moveCameraToTop,
              onDeleteCamera = viewModel::deleteCamera,
              onOpenQrPairing = { viewModel.openOverlay(MonitorOverlay.QR_PAIRING) },
              onOpenOnvifDiscovery = { viewModel.openOverlay(MonitorOverlay.ONVIF_DISCOVERY) },
              onClose = viewModel::closeOverlay,
            )
          }
        }
        MonitorOverlay.ONVIF_DISCOVERY -> {
          androidx.compose.ui.window.Dialog(
            onDismissRequest = viewModel::closeOverlay,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
          ) {
            OnvifDiscoveryOverlay(
              onvifState = onvifState,
              onRescan = viewModel::discoverOnvifDevices,
              onProbeAndSave = viewModel::probeAndSaveOnvifDevice,
              onClose = viewModel::closeOverlay,
            )
          }
        }
        MonitorOverlay.SETTINGS -> {
          androidx.compose.ui.window.Dialog(
            onDismissRequest = viewModel::closeOverlay,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
          ) {
            SettingsOverlay(
              settings = state.settings,
              onSelectGrid = viewModel::setGridMode,
              onSelectAudio = viewModel::setAudioMode,
              onSelectScale = viewModel::setScaleMode,
              onTogglePreferSubStream = viewModel::setPreferSubStreamInGrid,
              onTogglePreferSoftwareDecoding = viewModel::setPreferSoftwareDecodingInGrid,
              onToggleGridSurfaceView = viewModel::setGridUseSurfaceView,
              onSelectGridLiveBudget = viewModel::setGridLiveBudget,
              onSelectGridRotateInterval = viewModel::setGridRotateIntervalSec,
              onToggleFullscreenAutoMainStream = viewModel::setFullscreenAutoMainStream,
              onSelectConnectTimeout = viewModel::setConnectTimeoutSec,
              onToggleAutoReconnect = viewModel::setAutoReconnect,
              onSelectReconnectDelay = viewModel::setReconnectDelaySec,
              onSelectCarouselInterval = viewModel::setCarouselIntervalSec,
              onToggleKeepScreenOn = viewModel::setKeepScreenOn,
              onToggleOsd = viewModel::setShowOsdOverlay,
              onToggleClock = viewModel::setShowClockHud,
              onSelectServerPort = viewModel::setServerPort,
              onSelectFloatingCorner = viewModel::setFloatingCorner,
              onSelectFloatingSize = viewModel::setFloatingWindowSize,
              onSelectFloatingOpacity = viewModel::setFloatingOpacityPercent,
              onToggleFloatingMuted = viewModel::setFloatingMuted,
              onToggleFloatingOsd = viewModel::setFloatingShowOsd,
              onToggleFloatingSubStream = viewModel::setFloatingUseSubStream,
              onToggleAutoCheckUpdate = viewModel::setAutoCheckUpdate,
              onSelectUpdateMirror = viewModel::setUpdateMirrorPrefix,
              onCheckUpdateNow = { viewModel.checkForUpdates(manual = true) },
              onClose = viewModel::closeOverlay,
            )
          }
        }
        MonitorOverlay.NONE -> Unit
      }

      if (showQuickAddDialog) {
        androidx.compose.ui.window.Dialog(
          onDismissRequest = { showQuickAddDialog = false },
          properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
          AddEditCameraDialog(
            initialCamera = null,
            onDismiss = { showQuickAddDialog = false },
            onSave = { name, url, subUrl, enabled, useTcp, onError ->
              viewModel.addCamera(name, url, enabled, useTcp, subUrl) { res ->
                if (res.isSuccess) showQuickAddDialog = false
                else onError(res.exceptionOrNull()?.message ?: "添加失败")
              }
            },
          )
        }
      }

      if (updateState !is UpdateUiState.Idle) {
        androidx.compose.ui.window.Dialog(
          onDismissRequest = {
            if (updateState !is UpdateUiState.Downloading) {
              viewModel.dismissUpdateDialog(ignoreCurrentRelease = updateState is UpdateUiState.Available)
            }
          },
          properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
          UpdateDialog(
            state = updateState,
            onConfirmDownload = viewModel::startUpdateDownload,
            onCancelDownload = viewModel::cancelUpdateDownload,
            onInstallApk = viewModel::installDownloadedApk,
            onOpenPermissionSettings = viewModel::openUnknownSourcesSettings,
            onRetryCheck = { viewModel.checkForUpdates(manual = true) },
            onDismiss = viewModel::dismissUpdateDialog,
          )
        }
      }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitorTopHudBar(
  state: MonitorUiState,
  primaryFocusRequester: FocusRequester,
  onSelectGrid: (GridLayoutMode) -> Unit,
  onPrevPage: () -> Unit,
  onNextPage: () -> Unit,
  onOpenQr: () -> Unit,
  onOpenManager: () -> Unit,
  onOpenSettings: () -> Unit,
  onHideHud: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var clockText by remember { mutableStateOf("") }
  LaunchedEffect(state.settings.showClockHud) {
    if (state.settings.showClockHud) {
      val fmt = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault())
      while (true) {
        clockText = fmt.format(Date())
        delay(1000L)
      }
    }
  }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
    tonalElevation = 6.dp,
    modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    FlowRow(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Group 1: Brand + Live Count + Clock
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.align(Alignment.CenterVertically),
      ) {
        Icon(
          Icons.Filled.GridView,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column {
          Text(
            text = "局域网监控 (${state.enabledCameras.size}路)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          if (state.settings.showClockHud && clockText.isNotEmpty()) {
            Text(
              text = clockText,
              style = MaterialTheme.typography.labelMedium,
              fontFamily = FontFamily.Monospace,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Group 2: Layout Switcher Pill Container
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier.align(Alignment.CenterVertically),
      ) {
        FlowRow(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "布局",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterVertically).padding(horizontal = 4.dp),
          )
          GridLayoutMode.entries.forEach { mode ->
            TvActionButton(
              onClick = { onSelectGrid(mode) },
              selected = state.settings.gridMode == mode,
              contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
              modifier = Modifier.testTag("hud_grid_${mode.code}"),
            ) {
              Text(mode.shortLabel, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      // Group 3: Paging + App Menus
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.align(Alignment.CenterVertically),
      ) {
        if (state.totalPages > 1) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              TvActionButton(
                onClick = onPrevPage,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                modifier = Modifier.testTag("hud_prev_page"),
              ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一页")
              }
              Text(
                text = "第 ${state.currentPage + 1}/${state.totalPages} 页",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 4.dp),
              )
              TvActionButton(
                onClick = onNextPage,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                modifier = Modifier.testTag("hud_next_page"),
              ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一页")
              }
            }
          }
        }

        TvActionButton(
          onClick = onOpenManager,
          contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
          modifier = Modifier.testTag("hud_manager_button"),
        ) {
          Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(4.dp))
          Text("摄像头管理", style = MaterialTheme.typography.labelMedium)
        }

        TvActionButton(
          onClick = onOpenQr,
          selected = state.lanServer.isRunning,
          contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
          modifier = Modifier.focusRequester(primaryFocusRequester).testTag("hud_qr_button"),
        ) {
          Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(4.dp))
          Text("手机扫码", style = MaterialTheme.typography.labelMedium)
        }

        TvActionButton(
          onClick = onOpenSettings,
          contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
          modifier = Modifier.testTag("hud_settings_button"),
        ) {
          Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(17.dp))
          Spacer(Modifier.width(4.dp))
          Text("系统设置", style = MaterialTheme.typography.labelMedium)
        }

        TvActionButton(
          onClick = onHideHud,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.testTag("hud_hide_button"),
        ) {
          Icon(Icons.Filled.VisibilityOff, contentDescription = "隐藏菜单栏", modifier = Modifier.size(17.dp))
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullscreenPtzPanel(
  camera: CameraEntity,
  onvifState: OnvifUiState,
  upButtonRequester: FocusRequester,
  onFocusChanged: (Boolean) -> Unit,
  onMove: (panX: Float, tiltY: Float, zoomX: Float) -> Unit,
  onStop: () -> Unit,
  onGotoPreset: (OnvifPreset) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
    modifier = modifier.widthIn(max = 260.dp).onFocusChanged { onFocusChanged(it.hasFocus) },
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "云台与变倍 · ${camera.name}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )

      // 4-way directional pad + Stop
      Row(horizontalArrangement = Arrangement.Center) {
        TvActionButton(
          onClick = { onMove(0f, 0.5f, 0f) },
          modifier = Modifier.focusRequester(upButtonRequester),
        ) {
          Icon(Icons.Filled.ArrowUpward, contentDescription = "向上转动")
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TvActionButton(onClick = { onMove(-0.5f, 0f, 0f) }) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "向左转动")
        }
        TvActionButton(onClick = onStop) {
          Icon(Icons.Filled.Stop, contentDescription = "停止转动")
        }
        TvActionButton(onClick = { onMove(0.5f, 0f, 0f) }) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "向右转动")
        }
      }
      Row(horizontalArrangement = Arrangement.Center) {
        TvActionButton(onClick = { onMove(0f, -0.5f, 0f) }) {
          Icon(Icons.Filled.ArrowDownward, contentDescription = "向下转动")
        }
      }

      // Zoom
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TvActionButton(onClick = { onMove(0f, 0f, 0.5f) }) {
          Icon(Icons.Filled.ZoomIn, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("放大")
        }
        TvActionButton(onClick = { onMove(0f, 0f, -0.5f) }) {
          Icon(Icons.Filled.ZoomOut, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("缩小")
        }
      }

      if (onvifState.presets.isNotEmpty()) {
        Text(
          text = "预置位",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          onvifState.presets.take(6).forEach { preset ->
            TvActionButton(
              onClick = { onGotoPreset(preset) },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
              Text(preset.name, style = MaterialTheme.typography.labelMedium)
            }
          }
        }
      }

      TvActionButton(
        onClick = onClose,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
      ) {
        Text("收起云台", style = MaterialTheme.typography.labelMedium)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullscreenFloatingPanel(
  camera: CameraEntity,
  settings: MonitorSettings,
  floatingState: FloatingWindowRuntimeState,
  hasOverlayPermission: Boolean,
  isPipSupported: Boolean,
  primaryFocusRequester: FocusRequester,
  onFocusChanged: (Boolean) -> Unit,
  onStartOrSwitchFloating: () -> Unit,
  onStopFloating: () -> Unit,
  onEnterPip: () -> Unit,
  onSelectCorner: (FloatingCorner) -> Unit,
  onSelectSize: (FloatingWindowSize) -> Unit,
  onSelectOpacity: (Int) -> Unit,
  onToggleMuted: (Boolean) -> Unit,
  onToggleOsd: (Boolean) -> Unit,
  onToggleSubStream: (Boolean) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isThisCameraFloating = floatingState.isRunning && floatingState.cameraId == camera.id
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
    modifier = modifier.widthIn(max = 360.dp).onFocusChanged { onFocusChanged(it.hasFocus) },
  ) {
    Column(
      modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "悬浮窗监控设置",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Surface(
          shape = RoundedCornerShape(999.dp),
          color =
            if (isThisCameraFloating) EmeraldLive.copy(alpha = 0.2f)
            else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text =
              when {
                isThisCameraFloating -> "当前画面悬浮中"
                floatingState.isRunning -> "悬浮中: ${floatingState.cameraName}"
                else -> "未开启"
              },
            style = MaterialTheme.typography.labelMedium,
            color =
              if (isThisCameraFloating) EmeraldLive
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
      }

      if (!hasOverlayPermission) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = AmberWarn.copy(alpha = 0.14f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.Security,
              contentDescription = null,
              tint = AmberWarn,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "需先授予「显示在其他应用上层」权限，退出到电视桌面或其它应用时才能持续悬浮显示。",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }

      // Start / Switch / Stop buttons
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TvActionButton(
          onClick = if (isThisCameraFloating) onStopFloating else onStartOrSwitchFloating,
          selected = isThisCameraFloating,
          modifier =
            Modifier.focusRequester(primaryFocusRequester)
              .testTag("fullscreen_toggle_floating_button"),
        ) {
          Icon(
            Icons.Filled.PictureInPictureAlt,
            contentDescription = null,
            modifier = Modifier.size(17.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text =
              when {
                isThisCameraFloating -> "关闭悬浮窗"
                floatingState.isRunning -> "切换此画面悬浮"
                !hasOverlayPermission -> "授权并开启悬浮窗"
                else -> "开启悬浮窗"
              },
            style = MaterialTheme.typography.labelMedium,
          )
        }

        if (floatingState.isRunning && !isThisCameraFloating) {
          TvActionButton(
            onClick = onStopFloating,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text("关闭现有悬浮窗", style = MaterialTheme.typography.labelMedium)
          }
        }

        if (isPipSupported) {
          TvActionButton(
            onClick = onEnterPip,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("fullscreen_enter_pip_button"),
          ) {
            Text("系统画中画 (PiP)", style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Text(
        text = "悬浮位置（实时生效）",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FloatingCorner.entries.forEach { corner ->
          TvActionButton(
            onClick = { onSelectCorner(corner) },
            selected = settings.floatingCorner == corner,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("floating_corner_${corner.code}"),
          ) {
            Text(corner.label, style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Text(
        text = "窗口大小",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        FloatingWindowSize.entries.forEach { size ->
          TvActionButton(
            onClick = { onSelectSize(size) },
            selected = settings.floatingWindowSize == size,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("floating_size_${size.code}"),
          ) {
            Text(size.label, style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Text(
        text = "透明度",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        listOf(100 to "100% 不透", 85 to "85%", 70 to "70%").forEach { (pct, label) ->
          TvActionButton(
            onClick = { onSelectOpacity(pct) },
            selected = settings.floatingOpacityPercent == pct,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
          }
        }
      }

      Text(
        text = "声音、角标与码流",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        TvActionButton(
          onClick = { onToggleMuted(!settings.floatingMuted) },
          selected = !settings.floatingMuted,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            if (settings.floatingMuted) "声音：静音" else "声音：开启",
            style = MaterialTheme.typography.labelMedium,
          )
        }

        TvActionButton(
          onClick = { onToggleOsd(!settings.floatingShowOsd) },
          selected = settings.floatingShowOsd,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(
            if (settings.floatingShowOsd) "角标：显示名称" else "角标：隐藏",
            style = MaterialTheme.typography.labelMedium,
          )
        }

        if (camera.subRtspUrl.isNotBlank()) {
          TvActionButton(
            onClick = { onToggleSubStream(!settings.floatingUseSubStream) },
            selected = settings.floatingUseSubStream,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          ) {
            Text(
              if (settings.floatingUseSubStream) "码流：子码流(省流)" else "码流：主码流(高清)",
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TvActionButton(
          onClick = onClose,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          modifier = Modifier.testTag("close_floating_panel_button"),
        ) {
          Text("收起设置", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullscreenCameraControls(
  ptzSupported: Boolean,
  isPtzOpen: Boolean,
  isFloatingPanelOpen: Boolean,
  isCurrentCameraFloating: Boolean,
  onControlsFocusChanged: (Boolean) -> Unit,
  onTogglePtz: () -> Unit,
  onToggleFloatingPanel: () -> Unit,
  onBackToGrid: () -> Unit,
  onPrevCamera: () -> Unit,
  onNextCamera: () -> Unit,
  backButtonRequester: FocusRequester,
  upToVideoRequester: FocusRequester,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
    modifier = modifier.onFocusChanged { onControlsFocusChanged(it.hasFocus) },
  ) {
    FlowRow(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TvActionButton(
        onClick = onBackToGrid,
        selected = true,
        modifier =
          Modifier.focusRequester(backButtonRequester)
            .focusProperties { up = upToVideoRequester }
            .testTag("exit_fullscreen_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("返回多宫格")
      }
      TvActionButton(
        onClick = onPrevCamera,
        modifier = Modifier.focusProperties { up = upToVideoRequester }.testTag("fullscreen_prev_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一个摄像头")
        Text("上一路")
      }
      TvActionButton(
        onClick = onNextCamera,
        modifier = Modifier.focusProperties { up = upToVideoRequester }.testTag("fullscreen_next_button"),
      ) {
        Text("下一路")
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一个摄像头")
      }
      TvActionButton(
        onClick = onToggleFloatingPanel,
        selected = isFloatingPanelOpen || isCurrentCameraFloating,
        modifier = Modifier.focusProperties { up = upToVideoRequester }.testTag("fullscreen_floating_button"),
      ) {
        Icon(Icons.Filled.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(
          when {
            isFloatingPanelOpen -> "收起悬浮设置"
            isCurrentCameraFloating -> "悬浮中 · 设置"
            else -> "悬浮窗"
          }
        )
      }
      if (ptzSupported) {
        TvActionButton(
          onClick = onTogglePtz,
          selected = isPtzOpen,
          modifier = Modifier.focusProperties { up = upToVideoRequester }.testTag("fullscreen_ptz_button"),
        ) {
          Icon(Icons.Filled.ControlCamera, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text(if (isPtzOpen) "收起云台" else "云台控制")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyMonitorOnboarding(
  state: MonitorUiState,
  onOpenQrPairing: () -> Unit,
  onOpenOnvifDiscovery: () -> Unit,
  onOpenQuickAdd: () -> Unit,
  onOpenManager: () -> Unit,
  onSelectGrid: (GridLayoutMode) -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(
    modifier = modifier.padding(20.dp),
    contentAlignment = Alignment.Center,
  ) {
    val wide = maxWidth >= 680.dp
    Card(
      shape = RoundedCornerShape(22.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      modifier = Modifier.widthIn(max = 980.dp).fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        if (wide) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            OnboardingInfoColumn(
              state = state,
              onOpenQuickAdd = onOpenQuickAdd,
              onOpenOnvifDiscovery = onOpenOnvifDiscovery,
              onOpenManager = onOpenManager,
              onOpenQrPairing = onOpenQrPairing,
              onSelectGrid = onSelectGrid,
              onOpenSettings = onOpenSettings,
              modifier = Modifier.weight(1f),
            )
            QrCodeCardSection(
              lanServer = state.lanServer,
              modifier = Modifier.width(250.dp),
            )
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
          ) {
            OnboardingInfoColumn(
              state = state,
              onOpenQuickAdd = onOpenQuickAdd,
              onOpenOnvifDiscovery = onOpenOnvifDiscovery,
              onOpenManager = onOpenManager,
              onOpenQrPairing = onOpenQrPairing,
              onSelectGrid = onSelectGrid,
              onOpenSettings = onOpenSettings,
              modifier = Modifier.fillMaxWidth(),
            )
            QrCodeCardSection(
              lanServer = state.lanServer,
              modifier = Modifier.widthIn(max = 250.dp).fillMaxWidth(),
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingInfoColumn(
  state: MonitorUiState,
  onOpenQuickAdd: () -> Unit,
  onOpenOnvifDiscovery: () -> Unit,
  onOpenManager: () -> Unit,
  onOpenQrPairing: () -> Unit,
  onSelectGrid: (GridLayoutMode) -> Unit,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val addButtonFocusRequester = remember { FocusRequester() }
  LaunchedEffect(state.activeOverlay) {
    if (state.activeOverlay == MonitorOverlay.NONE) {
      delay(40)
      runCatching { addButtonFocusRequester.requestFocus() }
    }
  }

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.app_icon_foreground_1796376164966),
        contentDescription = "应用图标",
        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
      )
      Column {
        Text(
          text = "局域网多画面监控台",
          style = MaterialTheme.typography.headlineMedium,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier =
              Modifier.size(8.dp)
                .clip(CircleShape)
                .background(if (state.lanServer.isRunning) EmeraldLive else MaterialTheme.colorScheme.error)
          )
          Text(
            text =
              if (state.lanServer.isRunning) "局域网配置服务已就绪 · 扫码立即添加摄像头"
              else "局域网配置服务未启动",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Text(
      text = "用手机扫描二维码进入网页端，即可批量录入摄像头 RTSP 地址、自定义名称、拖拽调整排序，并遥控电视切换 1 / 4 / 6 / 9 / 16 宫格。",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TvActionButton(
        onClick = onOpenQuickAdd,
        selected = true,
        modifier =
          Modifier.focusRequester(addButtonFocusRequester)
            .testTag("onboarding_add_camera_button"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("本机添加摄像头")
      }

      TvActionButton(
        onClick = onOpenOnvifDiscovery,
        modifier = Modifier.testTag("onboarding_onvif_scan_button"),
      ) {
        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("扫描 ONVIF")
      }

      TvActionButton(
        onClick = onOpenQrPairing,
        modifier = Modifier.testTag("onboarding_qr_details_button"),
      ) {
        Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("网络与扫码详情")
      }

      if (state.allCameras.isNotEmpty()) {
        TvActionButton(onClick = onOpenManager) {
          Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("已隐藏 ${state.allCameras.size} 路摄像头")
        }
      }

      TvActionButton(onClick = onOpenSettings) {
        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("系统设置")
      }
    }

    Spacer(Modifier.height(2.dp))
    Text(
      text = "预设宫格布局：${state.settings.gridMode.label}",
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.primary,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      GridLayoutMode.entries.forEach { mode ->
        TvActionButton(
          onClick = { onSelectGrid(mode) },
          selected = state.settings.gridMode == mode,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Text(mode.shortLabel, style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}
