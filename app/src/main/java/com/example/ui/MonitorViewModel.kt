package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CameraEntity
import com.example.data.local.MonitorDatabase
import com.example.data.preferences.MonitorSettings
import com.example.data.preferences.MonitorSettingsRepository
import com.example.data.repository.CameraRepository
import com.example.floating.FloatingWindowHelper
import com.example.floating.FloatingWindowRuntimeState
import com.example.floating.FloatingWindowStatus
import com.example.model.AudioMode
import com.example.model.FloatingCorner
import com.example.model.FloatingWindowSize
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import com.example.network.LanServerDelegate
import com.example.network.LanServerManager
import com.example.network.LanServerUiState
import com.example.onvif.OnvifDeviceService
import com.example.onvif.OnvifDiscoveredDevice
import com.example.onvif.OnvifDiscoveryClient
import com.example.onvif.OnvifPreset
import com.example.onvif.OnvifProbeResult
import com.example.update.AppUpdateManager
import com.example.update.ReleaseInfo
import com.example.update.UpdateCheckResult
import com.example.update.UpdateUiState
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.ceil
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MonitorOverlay {
  NONE,
  QR_PAIRING,
  CAMERA_MANAGER,
  SETTINGS,
  ONVIF_DISCOVERY,
}

data class OnvifUiState(
  val isDiscovering: Boolean = false,
  val discoveredDevices: List<OnvifDiscoveredDevice> = emptyList(),
  val isProbing: Boolean = false,
  val probeError: String? = null,
  val lastProbeResult: OnvifProbeResult? = null,
  val presets: List<OnvifPreset> = emptyList(),
  val isLoadingPresets: Boolean = false,
)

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
  val memoryPressure: Boolean = false,
)

private data class TransientMonitorState(
  val currentPage: Int = 0,
  val focusedCameraId: Long? = null,
  val activeTileCameraId: Long? = null,
  val activeOverlay: MonitorOverlay = MonitorOverlay.NONE,
  val isHudVisible: Boolean = true,
  val snackbarMessage: String? = null,
  val memoryPressure: Boolean = false,
)

class MonitorViewModel(application: Application) : AndroidViewModel(application) {

  private val database = MonitorDatabase.getInstance(application)
  private val cameraRepository = CameraRepository(database.cameraDao())
  private val settingsRepository = MonitorSettingsRepository(application)

  private val transientState = MutableStateFlow(TransientMonitorState())

  private val latestSettings = MutableStateFlow(MonitorSettings())

  private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
  val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

  private val _onvifState = MutableStateFlow(OnvifUiState())
  val onvifState: StateFlow<OnvifUiState> = _onvifState.asStateFlow()

  val floatingWindowState: StateFlow<FloatingWindowRuntimeState> = FloatingWindowStatus.state

  private var ignoredUpdateTag: String? = null
  private var downloadJob: Job? = null
  private var downloadCancelled = AtomicBoolean(false)
  private var ptzStopJob: Job? = null

  private val lanDelegate =
    object : LanServerDelegate {
      override fun getAppContext(): android.content.Context = getApplication()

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

      override suspend fun updatePreferSubStream(prefer: Boolean) {
        settingsRepository.setPreferSubStreamInGrid(prefer)
      }

      override suspend fun updateAutoReconnect(enabled: Boolean) {
        settingsRepository.setAutoReconnect(enabled)
      }

      override suspend fun updateReconnectDelaySec(sec: Int) {
        settingsRepository.setReconnectDelaySec(sec)
      }

      override suspend fun updateCarouselIntervalSec(sec: Int) {
        settingsRepository.setCarouselIntervalSec(sec)
      }

      override suspend fun updateKeepScreenOn(enabled: Boolean) {
        settingsRepository.setKeepScreenOn(enabled)
      }

      override suspend fun updateShowOsd(show: Boolean) {
        settingsRepository.setShowOsdOverlay(show)
      }

      override suspend fun updateShowClockHud(show: Boolean) {
        settingsRepository.setShowClockHud(show)
      }

      override suspend fun updateFloatingSettings(
        corner: FloatingCorner?,
        windowSize: FloatingWindowSize?,
        opacityPercent: Int?,
        muted: Boolean?,
        showOsd: Boolean?,
        useSubStream: Boolean?,
      ) {
        if (corner != null) settingsRepository.setFloatingCorner(corner)
        if (windowSize != null) settingsRepository.setFloatingWindowSize(windowSize)
        if (opacityPercent != null) settingsRepository.setFloatingOpacityPercent(opacityPercent)
        if (muted != null) settingsRepository.setFloatingMuted(muted)
        if (showOsd != null) settingsRepository.setFloatingShowOsd(showOsd)
        if (useSubStream != null) settingsRepository.setFloatingUseSubStream(useSubStream)
      }

      override suspend fun updateUpdateSettings(
        autoCheckUpdate: Boolean?,
        mirrorPrefix: String?,
        authToken: String?,
      ) {
        if (autoCheckUpdate != null) settingsRepository.setAutoCheckUpdate(autoCheckUpdate)
        if (mirrorPrefix != null) settingsRepository.setUpdateMirrorPrefix(mirrorPrefix)
        if (authToken != null) settingsRepository.setUpdateAuthToken(authToken)
      }

      override fun onRemoteCheckUpdate() {
        checkForUpdates(manual = true)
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
          memoryPressure = local.memoryPressure,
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

    // Auto-check for app updates shortly after startup
    viewModelScope.launch {
      val initialSettings = settingsRepository.settingsFlow.first()
      latestSettings.value = initialSettings
      if (initialSettings.autoCheckUpdate) {
        delay(2500L)
        checkForUpdates(manual = false)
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
    } else if (overlay == MonitorOverlay.ONVIF_DISCOVERY) {
      _onvifState.update { it.copy(probeError = null, lastProbeResult = null) }
      if (_onvifState.value.discoveredDevices.isEmpty() && !_onvifState.value.isDiscovering) {
        discoverOnvifDevices()
      }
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

  fun setAutoCheckUpdate(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setAutoCheckUpdate(enabled) }
  }

  fun setUpdateMirrorPrefix(prefix: String) {
    viewModelScope.launch { settingsRepository.setUpdateMirrorPrefix(prefix) }
  }

  fun setFloatingCorner(corner: FloatingCorner) {
    viewModelScope.launch { settingsRepository.setFloatingCorner(corner) }
  }

  fun setFloatingWindowSize(size: FloatingWindowSize) {
    viewModelScope.launch { settingsRepository.setFloatingWindowSize(size) }
  }

  fun setFloatingOpacityPercent(percent: Int) {
    viewModelScope.launch { settingsRepository.setFloatingOpacityPercent(percent) }
  }

  fun setFloatingMuted(muted: Boolean) {
    viewModelScope.launch { settingsRepository.setFloatingMuted(muted) }
  }

  fun setFloatingShowOsd(show: Boolean) {
    viewModelScope.launch { settingsRepository.setFloatingShowOsd(show) }
  }

  fun setFloatingUseSubStream(useSub: Boolean) {
    viewModelScope.launch { settingsRepository.setFloatingUseSubStream(useSub) }
  }

  fun startFloatingWindow(camera: CameraEntity): Boolean {
    val ctx = getApplication<Application>()
    if (!FloatingWindowHelper.canDrawOverlays(ctx)) {
      return false
    }
    FloatingWindowHelper.startFloatingCamera(ctx, camera)
    showMessage("已开启「${camera.name}」悬浮窗")
    return true
  }

  fun stopFloatingWindow() {
    val ctx = getApplication<Application>()
    FloatingWindowHelper.stopFloatingCamera(ctx)
    showMessage("已关闭悬浮窗")
  }

  fun checkForUpdates(manual: Boolean = true) {
    val cur = _updateState.value
    if (cur is UpdateUiState.Checking || cur is UpdateUiState.Downloading) return
    viewModelScope.launch {
      if (manual) {
        _updateState.value = UpdateUiState.Checking
      }
      val settings = settingsRepository.settingsFlow.first()
      val result =
        AppUpdateManager.checkForUpdate(
          mirrorPrefix = settings.updateMirrorPrefix,
          githubToken = settings.updateAuthToken,
        )
      when (result) {
        is UpdateCheckResult.UpdateAvailable -> {
          if (manual || result.release.tagName != ignoredUpdateTag) {
            _updateState.value = UpdateUiState.Available(result.release)
          }
        }
        is UpdateCheckResult.UpToDate -> {
          if (manual) {
            _updateState.value = UpdateUiState.UpToDate(result.currentVersionName, result.currentVersionCode)
          }
        }
        is UpdateCheckResult.Error -> {
          if (manual) {
            _updateState.value = UpdateUiState.Error(result.message)
          }
        }
      }
    }
  }

  fun startUpdateDownload(release: ReleaseInfo) {
    downloadJob?.cancel()
    val cancelFlag = AtomicBoolean(false)
    downloadCancelled = cancelFlag
    _updateState.value = UpdateUiState.Downloading(release, 0L, release.assetSizeBytes)

    downloadJob =
      viewModelScope.launch {
        val settings = settingsRepository.settingsFlow.first()
        val result =
          AppUpdateManager.downloadApk(
            context = getApplication(),
            release = release,
            mirrorPrefix = settings.updateMirrorPrefix,
            githubToken = settings.updateAuthToken,
            cancelled = cancelFlag,
            onProgress = { downloaded, total ->
              _updateState.value = UpdateUiState.Downloading(release, downloaded, total)
            },
          )
        result.fold(
          onSuccess = { apkFile ->
            val canInstall = AppUpdateManager.canInstallPackages(getApplication())
            _updateState.value =
              UpdateUiState.ReadyToInstall(
                release = release,
                apkFile = apkFile,
                needsPermission = !canInstall,
              )
            if (canInstall) {
              launchApkInstaller(apkFile)
            }
          },
          onFailure = { err ->
            if (cancelFlag.get()) {
              _updateState.value = UpdateUiState.Idle
            } else {
              _updateState.value =
                UpdateUiState.Error(
                  message = err.message ?: "下载安装包失败",
                  failedRelease = release,
                )
            }
          },
        )
      }
  }

  fun cancelUpdateDownload() {
    downloadCancelled.set(true)
    downloadJob?.cancel()
    downloadJob = null
    _updateState.value = UpdateUiState.Idle
  }

  fun dismissUpdateDialog(ignoreCurrentRelease: Boolean = false) {
    val cur = _updateState.value
    if (ignoreCurrentRelease && cur is UpdateUiState.Available) {
      ignoredUpdateTag = cur.release.tagName
    }
    if (cur !is UpdateUiState.Downloading) {
      _updateState.value = UpdateUiState.Idle
    }
  }

  fun installDownloadedApk(forceAttempt: Boolean = false) {
    val cur = _updateState.value as? UpdateUiState.ReadyToInstall ?: return
    val canInstall = AppUpdateManager.canInstallPackages(getApplication())
    if (!canInstall && !forceAttempt) {
      _updateState.value = cur.copy(needsPermission = true)
      openUnknownSourcesSettings()
      return
    }
    _updateState.value = cur.copy(needsPermission = false)
    launchApkInstaller(cur.apkFile)
  }

  fun openUnknownSourcesSettings() {
    val ctx = getApplication<Application>()
    runCatching {
      ctx.startActivity(AppUpdateManager.createUnknownSourcesIntent(ctx))
    }.onFailure {
      showMessage("无法打开未知来源授权页，请尝试直接安装或在系统设置中允许安装未知应用")
    }
  }

  private fun launchApkInstaller(apkFile: File) {
    val ctx = getApplication<Application>()
    runCatching {
      ctx.startActivity(AppUpdateManager.createInstallIntent(ctx, apkFile))
    }.onFailure { err ->
      showMessage("调起系统安装器失败: ${err.message ?: "未知错误"}")
    }
  }

  fun setPreferSubStreamInGrid(preferSub: Boolean) {
    viewModelScope.launch { settingsRepository.setPreferSubStreamInGrid(preferSub) }
  }

  fun setPreferSoftwareDecodingInGrid(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setPreferSoftwareDecodingInGrid(enabled) }
  }

  fun setGridUseSurfaceView(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setGridUseSurfaceView(enabled) }
  }

  fun setGridLiveBudget(budget: Int) {
    viewModelScope.launch { settingsRepository.setGridLiveBudget(budget) }
  }

  fun setGridRotateIntervalSec(sec: Int) {
    viewModelScope.launch { settingsRepository.setGridRotateIntervalSec(sec) }
  }

  fun setFullscreenAutoMainStream(enabled: Boolean) {
    viewModelScope.launch { settingsRepository.setFullscreenAutoMainStream(enabled) }
  }

  fun setConnectTimeoutSec(sec: Int) {
    viewModelScope.launch { settingsRepository.setConnectTimeoutSec(sec) }
  }

  fun onMemoryPressure(active: Boolean) {
    transientState.update { it.copy(memoryPressure = active) }
  }

  fun discoverOnvifDevices() {
    if (_onvifState.value.isDiscovering) return
    viewModelScope.launch {
      _onvifState.update { it.copy(isDiscovering = true, probeError = null) }
      val devices = OnvifDiscoveryClient.discover(getApplication(), timeoutMs = 2_600L)
      _onvifState.update { it.copy(isDiscovering = false, discoveredDevices = devices) }
    }
  }

  fun probeAndSaveOnvifDevice(
    xAddr: String,
    customName: String,
    username: String,
    password: String,
    useTcp: Boolean,
    onSuccess: () -> Unit,
  ) {
    if (_onvifState.value.isProbing) return
    viewModelScope.launch {
      _onvifState.update { it.copy(isProbing = true, probeError = null) }
      val probeRes = OnvifDeviceService.probeDevice(xAddr, username, password)
      probeRes.fold(
        onSuccess = { result ->
          val primaryUrl = result.primaryProfile?.rtspUri.orEmpty()
          val subUrl = result.subProfile?.rtspUri.orEmpty()
          val token = result.primaryProfile?.profile?.token.orEmpty()
          val defaultName =
            listOf(result.deviceInfo.manufacturer, result.deviceInfo.model)
              .filter { it.isNotBlank() }
              .joinToString(" ")
              .ifBlank { "ONVIF 摄像头" }
          val finalName = customName.trim().ifBlank { defaultName }

          val saveRes =
            cameraRepository.upsertOnvifCamera(
              name = finalName,
              rtspUrl = primaryUrl,
              subRtspUrl = subUrl,
              onvifXAddr = result.xAddr,
              mediaXAddr = result.mediaXAddr,
              ptzXAddr = result.ptzXAddr.orEmpty(),
              username = username,
              password = password,
              profileToken = token,
              ptzSupported = result.ptzSupported,
              useTcp = useTcp,
              enabled = true,
            )
          saveRes.fold(
            onSuccess = {
              _onvifState.update { it.copy(isProbing = false, lastProbeResult = result) }
              val subTag = if (subUrl.isNotBlank()) "（含子码流）" else ""
              val ptzTag = if (result.ptzSupported) " · 支持云台" else ""
              showMessage("已添加「$finalName」$subTag$ptzTag")
              onSuccess()
            },
            onFailure = { err ->
              _onvifState.update {
                it.copy(isProbing = false, probeError = err.message ?: "保存摄像头失败")
              }
            },
          )
        },
        onFailure = { err ->
          _onvifState.update {
            it.copy(isProbing = false, probeError = err.message ?: "连接 ONVIF 设备失败")
          }
        },
      )
    }
  }

  fun ptzStepMove(camera: CameraEntity, panX: Float, tiltY: Float, zoomX: Float = 0f) {
    if (!camera.ptzSupported || camera.onvifPtzXAddr.isBlank() || camera.onvifProfileToken.isBlank()) {
      showMessage("该摄像头未配置 ONVIF 云台控制")
      return
    }
    ptzStopJob?.cancel()
    viewModelScope.launch {
      val res =
        OnvifDeviceService.ptzContinuousMove(
          ptzXAddr = camera.onvifPtzXAddr,
          profileToken = camera.onvifProfileToken,
          username = camera.onvifUsername,
          password = camera.onvifPassword,
          panX = panX,
          tiltY = tiltY,
          zoomX = zoomX,
        )
      if (res.isFailure) {
        showMessage("云台控制失败: ${res.exceptionOrNull()?.message ?: "网络异常"}")
        return@launch
      }
      ptzStopJob =
        viewModelScope.launch {
          delay(650L)
          OnvifDeviceService.ptzStop(
            ptzXAddr = camera.onvifPtzXAddr,
            profileToken = camera.onvifProfileToken,
            username = camera.onvifUsername,
            password = camera.onvifPassword,
          )
        }
    }
  }

  fun ptzStopNow(camera: CameraEntity) {
    if (!camera.ptzSupported || camera.onvifPtzXAddr.isBlank() || camera.onvifProfileToken.isBlank()) {
      return
    }
    ptzStopJob?.cancel()
    viewModelScope.launch {
      OnvifDeviceService.ptzStop(
        ptzXAddr = camera.onvifPtzXAddr,
        profileToken = camera.onvifProfileToken,
        username = camera.onvifUsername,
        password = camera.onvifPassword,
      )
    }
  }

  fun loadPtzPresets(camera: CameraEntity) {
    if (!camera.ptzSupported || camera.onvifPtzXAddr.isBlank() || camera.onvifProfileToken.isBlank()) {
      _onvifState.update { it.copy(presets = emptyList(), isLoadingPresets = false) }
      return
    }
    viewModelScope.launch {
      _onvifState.update { it.copy(isLoadingPresets = true) }
      val res =
        OnvifDeviceService.getPresets(
          ptzXAddr = camera.onvifPtzXAddr,
          profileToken = camera.onvifProfileToken,
          username = camera.onvifUsername,
          password = camera.onvifPassword,
        )
      _onvifState.update {
        it.copy(
          isLoadingPresets = false,
          presets = res.getOrDefault(emptyList()),
        )
      }
    }
  }

  fun gotoPtzPreset(camera: CameraEntity, preset: OnvifPreset) {
    if (!camera.ptzSupported || camera.onvifPtzXAddr.isBlank() || camera.onvifProfileToken.isBlank()) {
      return
    }
    viewModelScope.launch {
      val res =
        OnvifDeviceService.gotoPreset(
          ptzXAddr = camera.onvifPtzXAddr,
          profileToken = camera.onvifProfileToken,
          username = camera.onvifUsername,
          password = camera.onvifPassword,
          presetToken = preset.token,
        )
      if (res.isSuccess) {
        showMessage("已定位到预置位「${preset.name}」")
      } else {
        showMessage("调用预置位失败: ${res.exceptionOrNull()?.message ?: "请求失败"}")
      }
    }
  }

  fun addCamera(
    name: String,
    rtspUrl: String,
    enabled: Boolean,
    useTcp: Boolean,
    subRtspUrl: String = "",
    onResult: (Result<Long>) -> Unit,
  ) {
    viewModelScope.launch {
      val res = cameraRepository.addCamera(name, rtspUrl, enabled, useTcp, subRtspUrl)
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
    subRtspUrl: String? = null,
    onResult: (Result<Unit>) -> Unit,
  ) {
    viewModelScope.launch {
      val res = cameraRepository.updateCamera(id, name, rtspUrl, enabled, useTcp, subRtspUrl)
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
