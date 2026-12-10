package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CameraEntity
import com.example.data.local.MonitorDatabase
import com.example.data.preferences.MonitorSettings
import com.example.data.preferences.MonitorSettingsRepository
import com.example.data.repository.CameraRepository
import com.example.model.AudioMode
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import com.example.network.LanServerDelegate
import com.example.network.LanServerManager
import com.example.network.LanServerUiState
import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MonitorOverlay {
  NONE,
  QR_PAIRING,
  CAMERA_MANAGER,
  SETTINGS,
}

data class MonitorUiState(
  val allCameras: List<CameraEntity> = emptyList(),
  val enabledCameras: List<CameraEntity> = emptyList(),
  val settings: MonitorSettings = MonitorSettings(),
  val lanServer: LanServerUiState = LanServerUiState(),
  val currentPage: Int = 0,
  val totalPages: Int = 1,
  val focusedCameraId: Long? = null,
  val activeTileCameraId: Long? = null,
  val activeOverlay: MonitorOverlay = MonitorOverlay.NONE,
  val isHudVisible: Boolean = true,
  val snackbarMessage: String? = null,
)

private data class TransientMonitorState(
  val currentPage: Int = 0,
  val focusedCameraId: Long? = null,
  val activeTileCameraId: Long? = null,
  val activeOverlay: MonitorOverlay = MonitorOverlay.NONE,
  val isHudVisible: Boolean = true,
  val snackbarMessage: String? = null,
)

class MonitorViewModel(application: Application) : AndroidViewModel(application) {

  private val database = MonitorDatabase.getInstance(application)
  private val cameraRepository = CameraRepository(database.cameraDao())
  private val settingsRepository = MonitorSettingsRepository(application)

  private val transientState = MutableStateFlow(TransientMonitorState())

  private val latestSettings = MutableStateFlow(MonitorSettings())

  private val lanDelegate =
    object : LanServerDelegate {
      override fun getCurrentSettings(): MonitorSettings = latestSettings.value

      override fun getCurrentPage(): Int = uiState.value.currentPage

      override fun getFocusedCameraId(): Long? = uiState.value.focusedCameraId

      override suspend fun updateGridMode(mode: GridLayoutMode) {
        setGridMode(mode)
      }

      override suspend fun updateAudioMode(mode: AudioMode) {
        settingsRepository.setAudioMode(mode)
      }

      override suspend fun updateScaleMode(mode: ScaleMode) {
        settingsRepository.setScaleMode(mode)
      }

      override suspend fun updateAutoReconnect(enabled: Boolean) {
        settingsRepository.setAutoReconnect(enabled)
      }

      override suspend fun updateShowOsd(show: Boolean) {
        settingsRepository.setShowOsdOverlay(show)
      }

      override fun onRemotePageDelta(delta: Int) {
        stepPage(delta)
      }

      override fun onRemoteFocusCamera(cameraId: Long?) {
        setFocusedCamera(cameraId)
      }
    }

  private val lanServerManager = LanServerManager(cameraRepository, lanDelegate, viewModelScope)

  val uiState: StateFlow<MonitorUiState> =
    combine(
        cameraRepository.allCameras,
        settingsRepository.settingsFlow,
        lanServerManager.state,
        transientState,
      ) { allCams, settings, serverState, local ->
        val enabled = allCams.filter { it.enabled }
        val slots = settings.gridMode.maxSlots.coerceAtLeast(1)
        val totalPages = if (enabled.isEmpty()) 1 else ceil(enabled.size / slots.toDouble()).toInt()
        val safePage = local.currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        val safeFocused =
          local.focusedCameraId?.takeIf { fid -> enabled.any { it.id == fid } }

        MonitorUiState(
          allCameras = allCams,
          enabledCameras = enabled,
          settings = settings,
          lanServer = serverState,
          currentPage = safePage,
          totalPages = totalPages,
          focusedCameraId = safeFocused,
          activeTileCameraId = local.activeTileCameraId,
          activeOverlay = local.activeOverlay,
          isHudVisible = local.isHudVisible,
          snackbarMessage = local.snackbarMessage,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MonitorUiState(),
      )

  init {
    viewModelScope.launch {
      settingsRepository.settingsFlow.collectLatest { settings ->
        latestSettings.value = settings
      }
    }

    // Start or stop LAN server reactively based on settings
    viewModelScope.launch {
      settingsRepository.settingsFlow
        .map { it.serverEnabled to it.serverPort }
        .distinctUntilChanged()
        .collectLatest { (enabled, port) ->
          if (enabled) {
            lanServerManager.start(port)
          } else {
            lanServerManager.stop()
          }
        }
    }

    // Carousel auto-paging loop
    viewModelScope.launch {
      while (true) {
        val state = uiState.value
        val intervalSec = state.settings.carouselIntervalSec
        if (
          intervalSec > 0 &&
            state.totalPages > 1 &&
            state.focusedCameraId == null &&
            state.activeOverlay == MonitorOverlay.NONE
        ) {
          delay(intervalSec * 1000L)
          val latest = uiState.value
          if (
            latest.settings.carouselIntervalSec > 0 &&
              latest.totalPages > 1 &&
              latest.focusedCameraId == null &&
              latest.activeOverlay == MonitorOverlay.NONE
          ) {
            transientState.update { cur ->
              cur.copy(currentPage = (cur.currentPage + 1) % latest.totalPages)
            }
          }
        } else {
          delay(1000L)
        }
      }
    }
  }

  fun setGridMode(mode: GridLayoutMode) {
    viewModelScope.launch {
      settingsRepository.setGridMode(mode)
      transientState.update { it.copy(currentPage = 0, focusedCameraId = null) }
    }
  }

  fun stepPage(delta: Int) {
    val total = uiState.value.totalPages.coerceAtLeast(1)
    if (total <= 1) return
    transientState.update { cur ->
      val next = ((cur.currentPage + delta) % total + total) % total
      cur.copy(currentPage = next)
    }
  }

  fun setPage(page: Int) {
    val total = uiState.value.totalPages.coerceAtLeast(1)
    transientState.update { it.copy(currentPage = page.coerceIn(0, total - 1)) }
  }

  fun setFocusedCamera(cameraId: Long?) {
    transientState.update { it.copy(focusedCameraId = cameraId) }
  }

  fun stepFocusedCamera(delta: Int) {
    val list = uiState.value.enabledCameras
    if (list.isEmpty()) return
    val currentId = uiState.value.focusedCameraId ?: return
    val idx = list.indexOfFirst { it.id == currentId }
    if (idx == -1) return
    val nextIdx = ((idx + delta) % list.size + list.size) % list.size
    transientState.update { it.copy(focusedCameraId = list[nextIdx].id) }
  }

  fun onTileFocusChanged(cameraId: Long, focused: Boolean) {
    if (focused) {
      transientState.update { it.copy(activeTileCameraId = cameraId) }
    }
  }

  fun openOverlay(overlay: MonitorOverlay) {
    if (overlay == MonitorOverlay.QR_PAIRING) {
      lanServerManager.refreshInterfaces()
    }
    transientState.update { it.copy(activeOverlay = overlay) }
  }

  fun closeOverlay() {
    transientState.update { it.copy(activeOverlay = MonitorOverlay.NONE) }
  }

  fun toggleHudVisibility() {
    transientState.update { it.copy(isHudVisible = !it.isHudVisible) }
  }

  fun setHudVisible(visible: Boolean) {
    transientState.update { it.copy(isHudVisible = visible) }
  }

  fun selectLanInterface(index: Int) {
    lanServerManager.selectInterface(index)
  }

  fun refreshLanInterfaces() {
    lanServerManager.refreshInterfaces()
  }

  fun setServerEnabled(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setServerEnabled(enabled) }
  }

  fun setServerPort(port: Int) {
    viewModelScope.launch { settingsRepository.setServerPort(port) }
  }

  fun setAccessPin(pin: String) {
    viewModelScope.launch {
      settingsRepository.setAccessPin(pin)
      showMessage(if (pin.isBlank()) "已关闭局域网密码保护" else "已更新局域网访问密码")
    }
  }

  fun setAudioMode(mode: AudioMode) {
    viewModelScope.launch { settingsRepository.setAudioMode(mode) }
  }

  fun setScaleMode(mode: ScaleMode) {
    viewModelScope.launch { settingsRepository.setScaleMode(mode) }
  }

  fun setAutoReconnect(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoReconnect(enabled) }
  }

  fun setReconnectDelaySec(sec: Int) {
    viewModelScope.launch { settingsRepository.setReconnectDelaySec(sec) }
  }

  fun setCarouselIntervalSec(sec: Int) {
    viewModelScope.launch { settingsRepository.setCarouselIntervalSec(sec) }
  }

  fun setKeepScreenOn(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setKeepScreenOn(enabled) }
  }

  fun setShowOsdOverlay(show: Boolean) {
    viewModelScope.launch { settingsRepository.setShowOsdOverlay(show) }
  }

  fun setShowClockHud(show: Boolean) {
    viewModelScope.launch { settingsRepository.setShowClockHud(show) }
  }

  fun addCamera(
    name: String,
    rtspUrl: String,
    enabled: Boolean,
    useTcp: Boolean,
    onResult: (Result<Long>) -> Unit,
  ) {
    viewModelScope.launch {
      val res = cameraRepository.addCamera(name, rtspUrl, enabled, useTcp)
      if (res.isSuccess) showMessage("已添加摄像头「${name.trim()}」")
      onResult(res)
    }
  }

  fun updateCamera(
    id: Long,
    name: String,
    rtspUrl: String,
    enabled: Boolean,
    useTcp: Boolean,
    onResult: (Result<Unit>) -> Unit,
  ) {
    viewModelScope.launch {
      val res = cameraRepository.updateCamera(id, name, rtspUrl, enabled, useTcp)
      if (res.isSuccess) showMessage("已更新摄像头「${name.trim()}」")
      onResult(res)
    }
  }

  fun toggleCameraEnabled(camera: CameraEntity) {
    viewModelScope.launch { cameraRepository.setCameraEnabled(camera.id, !camera.enabled) }
  }

  fun deleteCamera(id: Long) {
    viewModelScope.launch {
      cameraRepository.deleteCamera(id)
      showMessage("已删除摄像头")
    }
  }

  fun moveCamera(id: Long, direction: Int) {
    viewModelScope.launch { cameraRepository.moveCamera(id, direction) }
  }

  fun moveCameraToTop(id: Long) {
    viewModelScope.launch { cameraRepository.moveToTop(id) }
  }

  fun showMessage(msg: String) {
    transientState.update { it.copy(snackbarMessage = msg) }
  }

  fun clearMessage() {
    transientState.update { it.copy(snackbarMessage = null) }
  }

  override fun onCleared() {
    super.onCleared()
    lanServerManager.stop()
  }
}
