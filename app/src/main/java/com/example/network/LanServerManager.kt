package com.example.network

import android.graphics.Bitmap
import com.example.data.repository.CameraRepository
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LanServerUiState(
  val isRunning: Boolean = false,
  val activePort: Int = 18680,
  val interfaces: List<LanInterfaceInfo> = emptyList(),
  val selectedInterfaceIndex: Int = 0,
  val qrBitmap: Bitmap? = null,
  val errorMessage: String? = null,
) {
  val activeUrl: String?
    get() {
      val ip = interfaces.getOrNull(selectedInterfaceIndex)?.ipAddress ?: return null
      return "http://$ip:$activePort"
    }
}

class LanServerManager(
  private val cameraRepository: CameraRepository,
  private val delegate: LanServerDelegate,
  private val scope: CoroutineScope,
) {
  private var server: LanConfigServer? = null

  private val _state = MutableStateFlow(LanServerUiState())
  val state: StateFlow<LanServerUiState> = _state.asStateFlow()

  @Synchronized
  fun start(preferredPort: Int = 18680) {
    stop()
    val candidates = (preferredPort..(preferredPort + 10)).toList()
    var startedServer: LanConfigServer? = null
    var lastError: Throwable? = null

    for (port in candidates) {
      val attempt = LanConfigServer(port, cameraRepository, delegate)
      val res = runCatching { attempt.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false) }
      if (res.isSuccess) {
        startedServer = attempt
        break
      } else {
        lastError = res.exceptionOrNull()
        runCatching { attempt.stop() }
      }
    }

    if (startedServer == null) {
      _state.value =
        _state.value.copy(
          isRunning = false,
          interfaces = NetworkUtils.getLanIpv4Interfaces(),
          qrBitmap = null,
          errorMessage = lastError?.message ?: "无法启动局域网服务",
        )
      return
    }

    server = startedServer
    val actualPort = startedServer.listeningPort
    val interfaces = NetworkUtils.getLanIpv4Interfaces()
    _state.value =
      LanServerUiState(
        isRunning = true,
        activePort = actualPort,
        interfaces = interfaces,
        selectedInterfaceIndex = 0,
        qrBitmap = null,
        errorMessage = null,
      )
    refreshQrCode()
  }

  @Synchronized
  fun stop() {
    runCatching { server?.stop() }
    server = null
    _state.value = _state.value.copy(isRunning = false, qrBitmap = null)
  }

  fun refreshInterfaces() {
    val interfaces = NetworkUtils.getLanIpv4Interfaces()
    val safeIndex =
      if (interfaces.isEmpty()) 0
      else _state.value.selectedInterfaceIndex.coerceIn(0, interfaces.lastIndex)
    _state.value = _state.value.copy(interfaces = interfaces, selectedInterfaceIndex = safeIndex)
    refreshQrCode()
  }

  fun selectInterface(index: Int) {
    val interfaces = _state.value.interfaces
    if (index in interfaces.indices) {
      _state.value = _state.value.copy(selectedInterfaceIndex = index)
      refreshQrCode()
    }
  }

  private fun refreshQrCode() {
    val url = _state.value.activeUrl
    if (url == null) {
      _state.value = _state.value.copy(qrBitmap = null)
      return
    }
    scope.launch(Dispatchers.Default) {
      val bmp = QrCodeGenerator.generateQrBitmap(url, 520)
      _state.value = _state.value.copy(qrBitmap = bmp)
    }
  }
}
