package com.example.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.CameraEntity
import com.example.data.preferences.MonitorSettings
import com.example.model.AudioMode
import com.example.model.GridLayoutMode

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
) {
  // If a camera is opened in fullscreen inspection mode, show it in 1x1
  val fullscreenCamera = focusedCameraId?.let { id -> cameras.firstOrNull { it.id == id } }
  if (fullscreenCamera != null) {
    val slotNum = cameras.indexOfFirst { it.id == fullscreenCamera.id } + 1
    RtspStreamTile(
      camera = fullscreenCamera,
      slotNumber = slotNum,
      isAudioEnabled = settings.audioMode != AudioMode.MUTE_ALL,
      scaleMode = settings.scaleMode,
      autoReconnect = settings.autoReconnect,
      reconnectDelaySec = settings.reconnectDelaySec,
      showOsd = settings.showOsdOverlay,
      compactMode = false,
      isFullscreen = true,
      onClick = { onCameraClick(fullscreenCamera) },
      onFocusChanged = { focused -> onCameraFocusChanged(fullscreenCamera.id, focused) },
      modifier = modifier.fillMaxSize(),
    )
    return
  }

  val mode = settings.gridMode
  val slotsPerPage = mode.maxSlots
  val startIndex = pageIndex * slotsPerPage
  val pageCameras =
    (0 until slotsPerPage).map { offset -> cameras.getOrNull(startIndex + offset) }
  val isCompactTile = mode == GridLayoutMode.SIXTEEN || mode == GridLayoutMode.NINE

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
              GridSlotContent(
                camera = cam,
                slotNumber = globalSlotNumber,
                activeTileCameraId = activeTileCameraId,
                settings = settings,
                compactMode = isCompactTile,
                onCameraClick = onCameraClick,
                onCameraFocusChanged = onCameraFocusChanged,
                onEmptySlotClick = onEmptySlotClick,
                modifier = Modifier.weight(1f).fillMaxHeight(),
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
  onCameraClick: (CameraEntity) -> Unit,
  onCameraFocusChanged: (Long, Boolean) -> Unit,
  onEmptySlotClick: () -> Unit,
) {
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
          onCameraClick = onCameraClick,
          onCameraFocusChanged = onCameraFocusChanged,
          onEmptySlotClick = onEmptySlotClick,
          modifier = Modifier.weight(2f).fillMaxHeight(),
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
              onCameraClick = onCameraClick,
              onCameraFocusChanged = onCameraFocusChanged,
              onEmptySlotClick = onEmptySlotClick,
              modifier = Modifier.weight(1f).fillMaxWidth(),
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
            onCameraClick = onCameraClick,
            onCameraFocusChanged = onCameraFocusChanged,
            onEmptySlotClick = onEmptySlotClick,
            modifier = Modifier.weight(1f).fillMaxHeight(),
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
        onCameraClick = onCameraClick,
        onCameraFocusChanged = onCameraFocusChanged,
        onEmptySlotClick = onEmptySlotClick,
        modifier = Modifier.weight(1.6f).fillMaxWidth(),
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
            onCameraClick = onCameraClick,
            onCameraFocusChanged = onCameraFocusChanged,
            onEmptySlotClick = onEmptySlotClick,
            modifier = Modifier.weight(1f).fillMaxHeight(),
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
            onCameraClick = onCameraClick,
            onCameraFocusChanged = onCameraFocusChanged,
            onEmptySlotClick = onEmptySlotClick,
            modifier = Modifier.weight(1f).fillMaxHeight(),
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
  onCameraClick: (CameraEntity) -> Unit,
  onCameraFocusChanged: (Long, Boolean) -> Unit,
  onEmptySlotClick: () -> Unit,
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
    val isAudioEnabled =
      when (settings.audioMode) {
        AudioMode.MUTE_ALL -> false
        AudioMode.ALL_UNMUTED -> true
        AudioMode.FOCUSED_ONLY -> activeTileCameraId == camera.id
      }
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
    )
  }
}
