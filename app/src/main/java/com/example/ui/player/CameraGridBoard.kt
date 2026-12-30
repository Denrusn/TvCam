package com.example.ui.player

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.local.CameraEntity
import com.example.data.preferences.MonitorSettings
import com.example.model.AudioMode
import com.example.model.GridLayoutMode
import com.example.onvif.OnvifDeviceService
import com.example.ui.player.adaptiveBudget
import kotlinx.coroutines.delay

@Composable
fun CameraGridBoard(
  cameras: List<CameraEntity>,
  pageIndex: Int,
  focusedCameraId: Long?,
  activeTileCameraId: Long?,
  settings: MonitorSettings,
  onCameraClick: (CameraEntity) -> Unit,
  onCameraFocusChanged: (Long, Boolean) -> Unit,
  onEmptySlotClick: () -> Unit,
  modifier: Modifier = Modifier,
  fullscreenTileFocusRequester: FocusRequester? = null,
  fullscreenControlsFocusRequester: FocusRequester? = null,
  showFullscreenOsd: Boolean = false,
  isFullscreenControlsVisible: Boolean = false,
  onFullscreenStepCamera: ((Int) -> Unit)? = null,
  topRowUpFocusRequester: FocusRequester? = null,
  restoreFocusCameraId: Long? = null,
  onRestoredFocus: () -> Unit = {},
  memoryPressure: Boolean = false,
) {
  val mode = settings.gridMode
  val slotsPerPage = mode.maxSlots
  val startIndex = pageIndex * slotsPerPage
  val pageCameras =
    (0 until slotsPerPage).map { offset -> cameras.getOrNull(startIndex + offset) }

  // Owned at board level so live players survive grid re-layouts (D/K budget).
  val playerRegistry = remember { TilePlayerRegistry<ExoPlayer> { it.release() } }
  val frozenFrames = remember { mutableStateMapOf<Long, Bitmap>() }
  val recencyIds = remember { mutableStateListOf<Long>() }
  val rotateIntervalSec =
    effectiveRotationIntervalSec(settings.gridRotateIntervalSec, settings.connectTimeoutSec)
  val rotateEnabled = rotateIntervalSec > 0 && slotsPerPage > 2
  var rotateCycle by remember { mutableIntStateOf(0) }
  var decoderStarveCount by remember { mutableIntStateOf(0) }

  // Reset starvation counter when grid layout changes (new slot capacity / mode)
  LaunchedEffect(mode, slotsPerPage) {
    decoderStarveCount = 0
  }
  LaunchedEffect(rotateEnabled, rotateIntervalSec) {
    if (!rotateEnabled) {
      rotateCycle = 0
      return@LaunchedEffect
    }
    while (true) {
      delay(rotateIntervalSec * 1_000L)
      rotateCycle++
    }
  }

  // If a camera is opened in fullscreen inspection mode, show it in 1x1
  val fullscreenCamera = focusedCameraId?.let { id -> cameras.firstOrNull { it.id == id } }
  val visibleIds =
    if (fullscreenCamera != null) emptyList() else pageCameras.filterNotNull().map { it.id }
  val focusForBudget = activeTileCameraId ?: focusedCameraId
  // Effective budget with adaptive degradation on decoder starvation
  val effectiveBudget = if (memoryPressure) 1 else adaptiveBudget(settings.gridLiveBudget, decoderStarveCount)

  val gridLiveIds =
    if (fullscreenCamera != null) {
      emptySet()
    } else if (rotateEnabled) {
      rotatingLiveIds(
        visibleIds = visibleIds,
        focusedId = focusForBudget,
        recencyIds = recencyIds.toList(),
        budget = effectiveBudget,
        cycleIndex = rotateCycle,
      )
    } else {
      liveBudgetIds(
        visibleIds = visibleIds,
        focusedId = focusForBudget,
        recencyIds = recencyIds.toList(),
        budget = effectiveBudget,
      )
    }

  // Warm pool: players that were live on this page and are still visible stay paused
  // (not released) so rotation back to LIVE resumes instantly without an RTSP reconnect.
  // Memory pressure and decoder-init starvation drain/cap the pool so the adaptive budget
  // actually relieves decoder/session pressure; frozen tiles then show their last snapshot.
  val everLiveIds = remember { mutableStateListOf<Long>() }
  LaunchedEffect(gridLiveIds) {
    gridLiveIds.forEach { id -> if (id !in everLiveIds) everLiveIds.add(id) }
  }
  val warmCap = warmCapFor(decoderStarveCount, memoryPressure)
  val warmIds =
    if (memoryPressure || fullscreenCamera != null) {
      emptySet()
    } else {
      warmIdsCapped(everLiveIds, gridLiveIds, visibleIds.toSet(), warmCap)
    }

  // ONVIF snapshot refresh for frozen tiles that have ONVIF capability.
  // Refreshes every 10s per tile with 300ms stagger to avoid request storms.
  val frozenOnvifIds = visibleIds.filter { id ->
    (id !in gridLiveIds && id !in warmIds) && cameras.firstOrNull { it.id == id }?.isOnvif == true
  }
  LaunchedEffect(frozenOnvifIds, memoryPressure) {
    if (memoryPressure || frozenOnvifIds.isEmpty()) return@LaunchedEffect
    val camById = cameras.associateBy { it.id }
    while (true) {
      for ((index, id) in frozenOnvifIds.withIndex()) {
        val cam = camById[id] ?: continue
        val bitmap = runCatching { OnvifDeviceService.fetchSnapshot(cam, timeoutMs = 5_000) }.getOrNull()
        bitmap?.let { bmp ->
          frozenFrames[id]?.recycle()
          frozenFrames[id] = bmp
        }
        // Stagger 300ms between cameras to avoid overwhelming the network/cameras
        if (index < frozenOnvifIds.lastIndex) delay(300)
      }
      delay(10_000) // Refresh every 10s
    }
  }

  LaunchedEffect(focusForBudget) {
    val id = focusForBudget
    if (id != null && recencyIds.firstOrNull() != id) {
      recencyIds.remove(id)
      recencyIds.add(0, id)
    }
  }
  LaunchedEffect(visibleIds) {
    visibleIds.forEach { id -> if (id !in recencyIds) recencyIds.add(id) }
  }
  LaunchedEffect(gridLiveIds, warmIds) {
    playerRegistry.retainOnly(gridLiveIds + warmIds)
  }
  DisposableEffect(playerRegistry) {
    onDispose { playerRegistry.releaseAll() }
  }

  val decodeModeFor: (Long) -> TileDecodeMode = { id ->
    when {
      fullscreenCamera != null -> TileDecodeMode.LIVE
      id in gridLiveIds -> TileDecodeMode.LIVE
      id in warmIds -> TileDecodeMode.WARM
      else -> TileDecodeMode.FROZEN
    }
  }

  if (fullscreenCamera != null) {
    val slotNum = cameras.indexOfFirst { it.id == fullscreenCamera.id } + 1
    var tileModifier = modifier.fillMaxSize()
    if (fullscreenTileFocusRequester != null) {
      tileModifier = tileModifier.focusRequester(fullscreenTileFocusRequester)
    }
    if (isFullscreenControlsVisible && fullscreenControlsFocusRequester != null) {
      tileModifier =
        tileModifier.focusProperties {
          down = fullscreenControlsFocusRequester
        }
    }
    if (onFullscreenStepCamera != null) {
      tileModifier =
        tileModifier.onPreviewKeyEvent { event ->
          if (event.type == KeyEventType.KeyDown) {
            when (event.key) {
              Key.DirectionLeft -> {
                onFullscreenStepCamera(-1)
                true
              }
              Key.DirectionRight -> {
                onFullscreenStepCamera(1)
                true
              }
              else -> false
            }
          } else {
            false
          }
        }
    }

    RtspStreamTile(
      camera = fullscreenCamera,
      slotNumber = slotNum,
      isAudioEnabled = settings.audioMode != AudioMode.MUTE_ALL,
      scaleMode = settings.scaleMode,
      autoReconnect = settings.autoReconnect,
      reconnectDelaySec = settings.reconnectDelaySec,
      showOsd = showFullscreenOsd,
      compactMode = false,
      isFullscreen = true,
      onClick = { onCameraClick(fullscreenCamera) },
      onFocusChanged = { focused -> onCameraFocusChanged(fullscreenCamera.id, focused) },
      modifier = tileModifier,
      streamUrl = fullscreenCamera.fullscreenStreamUrl(autoUpgradeMain = settings.fullscreenAutoMainStream),
      connectTimeoutMs = settings.connectTimeoutSec * 1_000L,
      onDecoderStarved = { decoderStarveCount++ },
    )
    return
  }

  val isCompactTile = mode == GridLayoutMode.SIXTEEN || mode == GridLayoutMode.NINE
  // Grid tiles stagger their initial RTSP connects so large layouts
  // don't open every session at once; retries skip the stagger.
  val slotConnectDelayMs = { slot: Int -> gridConnectDelayMs(startIndex + slot) }
  val restoreFocusRequester = remember { FocusRequester() }
  val restoreTargetIndex =
    if (restoreFocusCameraId != null) {
      pageCameras.indexOfFirst { it?.id == restoreFocusCameraId }
    } else {
      -1
    }

  LaunchedEffect(restoreFocusCameraId, restoreTargetIndex, pageIndex) {
    if (restoreFocusCameraId != null && restoreTargetIndex >= 0) {
      runCatching { restoreFocusRequester.requestFocus() }
      onRestoredFocus()
    }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize().padding(4.dp)) {
    val isLandscape = maxWidth >= maxHeight
    val gap = if (mode == GridLayoutMode.SIXTEEN) 3.dp else 4.dp

    if (mode == GridLayoutMode.ONE_PLUS_FIVE) {
      OnePlusFiveGrid(
        slots = pageCameras,
        startIndex = startIndex,
        activeTileCameraId = activeTileCameraId,
        settings = settings,
        isLandscape = isLandscape,
        gap = gap,
        topRowUpFocusRequester = topRowUpFocusRequester,
        restoreTargetIndex = restoreTargetIndex,
        restoreFocusRequester = restoreFocusRequester,
        decodeModeFor = decodeModeFor,
        playerRegistry = playerRegistry,
        frozenFrames = frozenFrames,
        onCameraClick = onCameraClick,
        onCameraFocusChanged = onCameraFocusChanged,
        onEmptySlotClick = onEmptySlotClick,
      )
    } else {
      val (cols, rows) =
        when (mode) {
          GridLayoutMode.ONE -> 1 to 1
          GridLayoutMode.TWO -> if (isLandscape) 2 to 1 else 1 to 2
          GridLayoutMode.FOUR -> 2 to 2
          GridLayoutMode.SIX -> if (isLandscape) 3 to 2 else 2 to 3
          GridLayoutMode.NINE -> 3 to 3
          GridLayoutMode.SIXTEEN -> 4 to 4
          GridLayoutMode.ONE_PLUS_FIVE -> 3 to 3
        }

      Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(gap),
      ) {
        for (r in 0 until rows) {
          Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
          ) {
            for (c in 0 until cols) {
              val slotIdx = r * cols + c
              val cam = pageCameras.getOrNull(slotIdx)
              val globalSlotNumber = startIndex + slotIdx + 1
              var slotMod = Modifier.weight(1f).fillMaxHeight()
              if (r == 0 && topRowUpFocusRequester != null) {
                slotMod =
                  slotMod.focusProperties {
                    up = topRowUpFocusRequester
                  }
              }
              if (slotIdx == restoreTargetIndex) {
                slotMod = slotMod.focusRequester(restoreFocusRequester)
              }
              GridSlotContent(
                camera = cam,
                slotNumber = globalSlotNumber,
                activeTileCameraId = activeTileCameraId,
                settings = settings,
                compactMode = isCompactTile,
                connectDelayMs = slotConnectDelayMs(slotIdx),
                decodeMode = cam?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
                playerRegistry = playerRegistry,
                frozenFrames = frozenFrames,
                onCameraClick = onCameraClick,
                onCameraFocusChanged = onCameraFocusChanged,
                onEmptySlotClick = onEmptySlotClick,
                onDecoderStarved = { decoderStarveCount++ },
                modifier = slotMod,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OnePlusFiveGrid(
  slots: List<CameraEntity?>,
  startIndex: Int,
  activeTileCameraId: Long?,
  settings: MonitorSettings,
  isLandscape: Boolean,
  gap: androidx.compose.ui.unit.Dp,
  topRowUpFocusRequester: FocusRequester?,
  restoreTargetIndex: Int,
  restoreFocusRequester: FocusRequester,
  decodeModeFor: (Long) -> TileDecodeMode,
  playerRegistry: TilePlayerRegistry<ExoPlayer>,
  frozenFrames: MutableMap<Long, Bitmap>,
  onCameraClick: (CameraEntity) -> Unit,
  onCameraFocusChanged: (Long, Boolean) -> Unit,
  onEmptySlotClick: () -> Unit,
) {
  fun slotModifier(base: Modifier, idx: Int, isTopEdge: Boolean): Modifier {
    var mod = base
    if (isTopEdge && topRowUpFocusRequester != null) {
      mod = mod.focusProperties { up = topRowUpFocusRequester }
    }
    if (idx == restoreTargetIndex) {
      mod = mod.focusRequester(restoreFocusRequester)
    }
    return mod
  }

  if (isLandscape) {
    // 1 large 2x2 top-left + 2 right + 3 bottom
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
      Row(
        modifier = Modifier.weight(2f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
      ) {
        GridSlotContent(
          camera = slots.getOrNull(0),
          slotNumber = startIndex + 1,
          activeTileCameraId = activeTileCameraId,
          settings = settings,
          compactMode = false,
          connectDelayMs = gridConnectDelayMs(startIndex),
          decodeMode = slots.getOrNull(0)?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
          playerRegistry = playerRegistry,
          frozenFrames = frozenFrames,
          onCameraClick = onCameraClick,
          onCameraFocusChanged = onCameraFocusChanged,
          onEmptySlotClick = onEmptySlotClick,
          modifier = slotModifier(Modifier.weight(2f).fillMaxHeight(), 0, isTopEdge = true),
        )
        Column(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          verticalArrangement = Arrangement.spacedBy(gap),
        ) {
          for (i in 1..2) {
            GridSlotContent(
              camera = slots.getOrNull(i),
              slotNumber = startIndex + i + 1,
              activeTileCameraId = activeTileCameraId,
              settings = settings,
              compactMode = true,
          connectDelayMs = gridConnectDelayMs(startIndex + i),
          decodeMode = slots.getOrNull(i)?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
          playerRegistry = playerRegistry,
          frozenFrames = frozenFrames,
          onCameraClick = onCameraClick,
              onCameraFocusChanged = onCameraFocusChanged,
              onEmptySlotClick = onEmptySlotClick,
              modifier = slotModifier(Modifier.weight(1f).fillMaxWidth(), i, isTopEdge = i == 1),
            )
          }
        }
      }
      Row(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
      ) {
        for (i in 3..5) {
          GridSlotContent(
            camera = slots.getOrNull(i),
            slotNumber = startIndex + i + 1,
            activeTileCameraId = activeTileCameraId,
            settings = settings,
            compactMode = true,
            connectDelayMs = gridConnectDelayMs(startIndex + i),
            decodeMode = slots.getOrNull(i)?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
            playerRegistry = playerRegistry,
            frozenFrames = frozenFrames,
            onCameraClick = onCameraClick,
            onCameraFocusChanged = onCameraFocusChanged,
            onEmptySlotClick = onEmptySlotClick,
            modifier = slotModifier(Modifier.weight(1f).fillMaxHeight(), i, isTopEdge = false),
          )
        }
      }
    }
  } else {
    // Portrait fallback: 1 large hero on top + 2+3 grid below
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
      GridSlotContent(
        camera = slots.getOrNull(0),
        slotNumber = startIndex + 1,
        activeTileCameraId = activeTileCameraId,
        settings = settings,
        compactMode = false,
        connectDelayMs = gridConnectDelayMs(startIndex),
        decodeMode = slots.getOrNull(0)?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
        playerRegistry = playerRegistry,
        frozenFrames = frozenFrames,
        onCameraClick = onCameraClick,
        onCameraFocusChanged = onCameraFocusChanged,
        onEmptySlotClick = onEmptySlotClick,
        modifier = slotModifier(Modifier.weight(1.6f).fillMaxWidth(), 0, isTopEdge = true),
      )
      Row(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
      ) {
        for (i in 1..2) {
          GridSlotContent(
            camera = slots.getOrNull(i),
            slotNumber = startIndex + i + 1,
            activeTileCameraId = activeTileCameraId,
            settings = settings,
            compactMode = true,
            connectDelayMs = gridConnectDelayMs(startIndex + i),
            decodeMode = slots.getOrNull(i)?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
            playerRegistry = playerRegistry,
            frozenFrames = frozenFrames,
            onCameraClick = onCameraClick,
            onCameraFocusChanged = onCameraFocusChanged,
            onEmptySlotClick = onEmptySlotClick,
            modifier = slotModifier(Modifier.weight(1f).fillMaxHeight(), i, isTopEdge = false),
          )
        }
      }
      Row(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(gap),
      ) {
        for (i in 3..5) {
          GridSlotContent(
            camera = slots.getOrNull(i),
            slotNumber = startIndex + i + 1,
            activeTileCameraId = activeTileCameraId,
            settings = settings,
            compactMode = true,
            connectDelayMs = gridConnectDelayMs(startIndex + i),
            decodeMode = slots.getOrNull(i)?.let { decodeModeFor(it.id) } ?: TileDecodeMode.FROZEN,
            playerRegistry = playerRegistry,
            frozenFrames = frozenFrames,
            onCameraClick = onCameraClick,
            onCameraFocusChanged = onCameraFocusChanged,
            onEmptySlotClick = onEmptySlotClick,
            modifier = slotModifier(Modifier.weight(1f).fillMaxHeight(), i, isTopEdge = false),
          )
        }
      }
    }
  }
}

@Composable
private fun GridSlotContent(
  camera: CameraEntity?,
  slotNumber: Int,
  activeTileCameraId: Long?,
  settings: MonitorSettings,
  compactMode: Boolean,
  connectDelayMs: Long = 0L,
  decodeMode: TileDecodeMode = TileDecodeMode.LIVE,
  playerRegistry: TilePlayerRegistry<ExoPlayer>,
  frozenFrames: MutableMap<Long, Bitmap>,
  onCameraClick: (CameraEntity) -> Unit,
  onCameraFocusChanged: (Long, Boolean) -> Unit,
  onEmptySlotClick: () -> Unit,
  onDecoderStarved: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (camera == null) {
    EmptyChannelTile(
      slotNumber = slotNumber,
      compactMode = compactMode,
      onClick = onEmptySlotClick,
      modifier = modifier,
    )
  } else {
    val isAudioEnabled = gridTileAudioEnabled(settings.audioMode, isFocused = activeTileCameraId == camera.id)
    val preferSubStream =
      settings.preferSubStreamInGrid && settings.gridMode != GridLayoutMode.ONE
    RtspStreamTile(
      camera = camera,
      slotNumber = slotNumber,
      isAudioEnabled = isAudioEnabled,
      scaleMode = settings.scaleMode,
      autoReconnect = settings.autoReconnect,
      reconnectDelaySec = settings.reconnectDelaySec,
      showOsd = settings.showOsdOverlay,
      compactMode = compactMode,
      isFullscreen = false,
      onClick = { onCameraClick(camera) },
      onFocusChanged = { focused -> onCameraFocusChanged(camera.id, focused) },
      modifier = modifier,
      streamUrl = camera.effectiveStreamUrl(preferSubStream = preferSubStream),
      preferSoftwareDecoding = settings.preferSoftwareDecodingInGrid && settings.gridMode != GridLayoutMode.ONE,
      useSurfaceView = settings.gridUseSurfaceView,
      connectDelayMs = connectDelayMs,
      decodeMode = decodeMode,
      connectTimeoutMs = settings.connectTimeoutSec * 1_000L,
      playerRegistry = playerRegistry,
      frozenFrame = frozenFrames[camera.id],
      onFrameCaptured = { bmp ->
        frozenFrames[camera.id]?.recycle()
        frozenFrames[camera.id] = bmp
      },
      onDecoderStarved = onDecoderStarved,
    )
  }
}
