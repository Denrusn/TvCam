package com.example.network

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.local.CameraEntity
import com.example.data.preferences.MonitorSettings
import com.example.data.repository.CameraImportEntry
import com.example.data.repository.CameraRepository
import com.example.model.AudioMode
import com.example.model.FloatingCorner
import com.example.model.FloatingWindowSize
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import com.example.onvif.OnvifDeviceService
import com.example.onvif.OnvifDiscoveryClient
import fi.iki.elonen.NanoHTTPD
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

interface LanServerDelegate {
  fun getAppContext(): Context? = null

  fun getCurrentSettings(): MonitorSettings

  fun getCurrentPage(): Int = 0

  fun getFocusedCameraId(): Long? = null

  suspend fun updateGridMode(mode: GridLayoutMode)

  suspend fun updateAudioMode(mode: AudioMode)

  suspend fun updateScaleMode(mode: ScaleMode)

  suspend fun updatePreferSubStream(prefer: Boolean) {}

  suspend fun updateAutoReconnect(enabled: Boolean)

  suspend fun updateReconnectDelaySec(sec: Int) {}

  suspend fun updateCarouselIntervalSec(sec: Int) {}

  suspend fun updateKeepScreenOn(enabled: Boolean) {}

  suspend fun updateShowOsd(show: Boolean)

  suspend fun updateShowClockHud(show: Boolean) {}

  suspend fun updateFloatingSettings(
    corner: FloatingCorner? = null,
    windowSize: FloatingWindowSize? = null,
    opacityPercent: Int? = null,
    muted: Boolean? = null,
    showOsd: Boolean? = null,
    useSubStream: Boolean? = null,
  ) {}

  suspend fun updateUpdateSettings(
    autoCheckUpdate: Boolean?,
    mirrorPrefix: String?,
    authToken: String?,
  ) {}

  fun onRemoteCheckUpdate() {}

  fun onRemotePageDelta(delta: Int)

  fun onRemoteFocusCamera(cameraId: Long?)
}

class LanConfigServer(
  port: Int,
  private val cameraRepository: CameraRepository,
  private val delegate: LanServerDelegate,
) : NanoHTTPD(port) {

  override fun serve(session: IHTTPSession): Response {
    val uri = session.uri ?: "/"
    val method = session.method

    if (method == Method.OPTIONS) {
      return addCors(newFixedLengthResponse(Response.Status.OK, "text/plain", ""))
    }

    if (uri == "/" || uri == "/index.html") {
      return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", LanWebUiHtml.HTML_CONTENT)
    }

    if (uri.startsWith("/api/")) {
      val requiredPin = delegate.getCurrentSettings().accessPin
      if (requiredPin.isNotEmpty()) {
        val queryParams = parseQueryParams(session.queryParameterString)
        val providedPin =
          session.headers["x-access-pin"]?.trim()
            ?: queryParams["pin"]?.trim()
            ?: ""
        if (providedPin != requiredPin) {
          return jsonError(Response.Status.UNAUTHORIZED, "访问密码错误或未提供")
        }
      }
      return handleApi(session, uri, method)
    }

    return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain; charset=utf-8", "Not Found")
  }

  private fun handleApi(session: IHTTPSession, uri: String, method: Method): Response {
    return try {
      when {
        uri == "/api/state" && method == Method.GET -> handleGetState()
        uri == "/api/live/frames" && method == Method.GET -> handleGetLiveFrames(session)
        uri == "/api/live/snapshot" && method == Method.GET -> handleGetLiveSnapshot(session)
        uri == "/api/cameras" && method == Method.POST -> handleAddCamera(readJsonBody(session))
        uri == "/api/cameras/update" && method == Method.POST -> handleUpdateCamera(readJsonBody(session))
        uri.startsWith("/api/cameras/") && method == Method.PUT -> {
          val id = uri.removePrefix("/api/cameras/").toLongOrNull()
          val json = readJsonBody(session)
          if (id != null && !json.has("id")) json.put("id", id)
          handleUpdateCamera(json)
        }
        uri == "/api/cameras/delete" && method == Method.POST -> handleDeleteCamera(readJsonBody(session))
        uri.startsWith("/api/cameras/") && method == Method.DELETE -> {
          val id = uri.removePrefix("/api/cameras/").toLongOrNull()
            ?: return jsonError(Response.Status.BAD_REQUEST, "无效摄像头 ID")
          runBlocking { cameraRepository.deleteCamera(id) }
          jsonOk(JSONObject().put("deleted", true))
        }
        uri == "/api/cameras/reorder" && method == Method.POST -> handleReorder(readJsonBody(session))
        uri == "/api/cameras/batch" && method == Method.POST -> handleBatchImport(readJsonBody(session))
        uri == "/api/settings" && method == Method.POST -> handleUpdateSettings(readJsonBody(session))
        uri == "/api/control" && method == Method.POST -> handleRemoteControl(readJsonBody(session))
        uri == "/api/update/check" && method == Method.POST -> {
          delegate.onRemoteCheckUpdate()
          jsonOk(JSONObject().put("checking", true))
        }
        uri == "/api/onvif/discover" && method == Method.POST -> handleOnvifDiscover()
        uri == "/api/onvif/probe" && method == Method.POST -> handleOnvifProbe(readJsonBody(session))
        uri == "/api/onvif/ptz/move" && method == Method.POST -> handleOnvifPtzMove(readJsonBody(session))
        uri == "/api/onvif/ptz/stop" && method == Method.POST -> handleOnvifPtzStop(readJsonBody(session))
        uri == "/api/onvif/ptz/presets" && method == Method.GET -> handleOnvifGetPresets(session)
        uri == "/api/onvif/ptz/goto" && method == Method.POST -> handleOnvifGotoPreset(readJsonBody(session))
        else -> jsonError(Response.Status.NOT_FOUND, "未知接口: $uri")
      }
    } catch (e: Exception) {
      jsonError(Response.Status.BAD_REQUEST, e.message ?: "请求处理异常")
    }
  }

  private fun handleGetState(): Response {
    val cameras = runBlocking { cameraRepository.getAllOnce() }
    val settings = delegate.getCurrentSettings()

    val camArray = JSONArray()
    cameras.forEach { cam ->
      val live = StreamFrameHub.getRuntimeInfo(cam.id)
      camArray.put(
        JSONObject()
          .put("id", cam.id)
          .put("name", cam.name)
          .put("rtspUrl", cam.rtspUrl)
          .put("subRtspUrl", cam.subRtspUrl)
          .put("sortOrder", cam.sortOrder)
          .put("enabled", cam.enabled)
          .put("useTcp", cam.useTcp)
          .put("isOnvif", cam.isOnvif)
          .put("ptzSupported", cam.ptzSupported)
          .put("liveStatus", live.status.code)
          .put("liveError", live.errorText ?: "")
          .put("resolutionLabel", live.resolutionLabel ?: "")
      )
    }

    val settingsJson =
      JSONObject()
        .put("gridMode", settings.gridMode.code)
        .put("audioMode", settings.audioMode.code)
        .put("scaleMode", settings.scaleMode.code)
        .put("preferSubStreamInGrid", settings.preferSubStreamInGrid)
        .put("autoReconnect", settings.autoReconnect)
        .put("reconnectDelaySec", settings.reconnectDelaySec)
        .put("carouselIntervalSec", settings.carouselIntervalSec)
        .put("keepScreenOn", settings.keepScreenOn)
        .put("showOsdOverlay", settings.showOsdOverlay)
        .put("showClockHud", settings.showClockHud)
        .put("floatingCorner", settings.floatingCorner.code)
        .put("floatingWindowSize", settings.floatingWindowSize.code)
        .put("floatingOpacityPercent", settings.floatingOpacityPercent)
        .put("floatingMuted", settings.floatingMuted)
        .put("floatingShowOsd", settings.floatingShowOsd)
        .put("floatingUseSubStream", settings.floatingUseSubStream)
        .put("autoCheckUpdate", settings.autoCheckUpdate)
        .put("updateMirrorPrefix", settings.updateMirrorPrefix)
        .put("hasUpdateAuthToken", settings.updateAuthToken.isNotEmpty())

    val serverInfo =
      JSONObject()
        .put("deviceName", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
        .put("port", listeningPort)
        .put("currentPage", delegate.getCurrentPage())
        .put("focusedCameraId", delegate.getFocusedCameraId() ?: -1L)
        .put("versionName", BuildConfig.VERSION_NAME)
        .put("versionCode", BuildConfig.VERSION_CODE)

    return jsonOk(
      JSONObject()
        .put("cameras", camArray)
        .put("settings", settingsJson)
        .put("serverInfo", serverInfo)
    )
  }

  private fun handleAddCamera(json: JSONObject): Response {
    val name = json.optString("name", "")
    val rtspUrl = json.optString("rtspUrl", "")
    val subRtspUrl = json.optString("subRtspUrl", "")
    val useTcp = json.optBoolean("useTcp", true)
    val enabled = json.optBoolean("enabled", true)
    val result = runBlocking { cameraRepository.addCamera(name, rtspUrl, enabled, useTcp, subRtspUrl) }
    return result.fold(
      onSuccess = { id -> jsonOk(JSONObject().put("id", id)) },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "添加失败") },
    )
  }

  private fun handleUpdateCamera(json: JSONObject): Response {
    val id = json.optLong("id", -1L)
    if (id <= 0L) return jsonError(Response.Status.BAD_REQUEST, "无效摄像头 ID")
    val name = json.optString("name", "")
    val rtspUrl = json.optString("rtspUrl", "")
    val subRtspUrl = if (json.has("subRtspUrl")) json.optString("subRtspUrl", "") else null
    val useTcp = json.optBoolean("useTcp", true)
    val enabled = json.optBoolean("enabled", true)
    val result = runBlocking { cameraRepository.updateCamera(id, name, rtspUrl, enabled, useTcp, subRtspUrl) }
    return result.fold(
      onSuccess = { jsonOk(JSONObject().put("updated", true)) },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "更新失败") },
    )
  }

  private fun handleDeleteCamera(json: JSONObject): Response {
    val id = json.optLong("id", -1L)
    if (id <= 0L) return jsonError(Response.Status.BAD_REQUEST, "无效摄像头 ID")
    runBlocking { cameraRepository.deleteCamera(id) }
    return jsonOk(JSONObject().put("deleted", true))
  }

  private fun handleReorder(json: JSONObject): Response {
    val idsArray = json.optJSONArray("ids") ?: return jsonError(Response.Status.BAD_REQUEST, "缺少 ids")
    val ids = mutableListOf<Long>()
    for (i in 0 until idsArray.length()) {
      ids.add(idsArray.optLong(i))
    }
    runBlocking { cameraRepository.reorderByIds(ids) }
    return jsonOk(JSONObject().put("reordered", true))
  }

  private fun handleBatchImport(json: JSONObject): Response {
    val arr = json.optJSONArray("cameras") ?: return jsonError(Response.Status.BAD_REQUEST, "缺少 cameras 数组")
    val replaceExisting = json.optBoolean("replaceExisting", false)
    val entries = mutableListOf<CameraImportEntry>()
    for (i in 0 until arr.length()) {
      val item = arr.optJSONObject(i) ?: continue
      entries.add(
        CameraImportEntry(
          name = item.optString("name", ""),
          rtspUrl = item.optString("rtspUrl", ""),
          enabled = item.optBoolean("enabled", true),
          useTcp = item.optBoolean("useTcp", true),
        )
      )
    }
    val res = runBlocking { cameraRepository.batchImport(entries, replaceExisting) }
    return res.fold(
      onSuccess = { count -> jsonOk(JSONObject().put("imported", count)) },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "导入失败") },
    )
  }

  private fun handleUpdateSettings(json: JSONObject): Response {
    runBlocking {
      if (json.has("gridMode")) {
        delegate.updateGridMode(GridLayoutMode.fromCode(json.optString("gridMode")))
      }
      if (json.has("audioMode")) {
        delegate.updateAudioMode(AudioMode.fromCode(json.optString("audioMode")))
      }
      if (json.has("scaleMode")) {
        delegate.updateScaleMode(ScaleMode.fromCode(json.optString("scaleMode")))
      }
      if (json.has("preferSubStreamInGrid")) {
        delegate.updatePreferSubStream(json.optBoolean("preferSubStreamInGrid"))
      }
      if (json.has("autoReconnect")) {
        delegate.updateAutoReconnect(json.optBoolean("autoReconnect"))
      }
      if (json.has("reconnectDelaySec")) {
        delegate.updateReconnectDelaySec(json.optInt("reconnectDelaySec", 5))
      }
      if (json.has("carouselIntervalSec")) {
        delegate.updateCarouselIntervalSec(json.optInt("carouselIntervalSec", 0))
      }
      if (json.has("keepScreenOn")) {
        delegate.updateKeepScreenOn(json.optBoolean("keepScreenOn"))
      }
      if (json.has("showOsdOverlay")) {
        delegate.updateShowOsd(json.optBoolean("showOsdOverlay"))
      }
      if (json.has("showClockHud")) {
        delegate.updateShowClockHud(json.optBoolean("showClockHud"))
      }
      if (
        json.has("floatingCorner") ||
          json.has("floatingWindowSize") ||
          json.has("floatingOpacityPercent") ||
          json.has("floatingMuted") ||
          json.has("floatingShowOsd") ||
          json.has("floatingUseSubStream")
      ) {
        delegate.updateFloatingSettings(
          corner = if (json.has("floatingCorner")) FloatingCorner.fromCode(json.optString("floatingCorner")) else null,
          windowSize = if (json.has("floatingWindowSize")) FloatingWindowSize.fromCode(json.optString("floatingWindowSize")) else null,
          opacityPercent = if (json.has("floatingOpacityPercent")) json.optInt("floatingOpacityPercent", 100) else null,
          muted = if (json.has("floatingMuted")) json.optBoolean("floatingMuted") else null,
          showOsd = if (json.has("floatingShowOsd")) json.optBoolean("floatingShowOsd") else null,
          useSubStream = if (json.has("floatingUseSubStream")) json.optBoolean("floatingUseSubStream") else null,
        )
      }
      if (
        json.has("autoCheckUpdate") ||
          json.has("updateMirrorPrefix") ||
          json.has("updateAuthToken")
      ) {
        delegate.updateUpdateSettings(
          autoCheckUpdate = if (json.has("autoCheckUpdate")) json.optBoolean("autoCheckUpdate") else null,
          mirrorPrefix = if (json.has("updateMirrorPrefix")) json.optString("updateMirrorPrefix") else null,
          authToken = if (json.has("updateAuthToken")) json.optString("updateAuthToken") else null,
        )
      }
    }
    return jsonOk(JSONObject().put("updated", true))
  }

  private fun handleRemoteControl(json: JSONObject): Response {
    if (json.has("pageDelta")) {
      delegate.onRemotePageDelta(json.optInt("pageDelta", 0))
    }
    if (json.has("focusedCameraId")) {
      val camId = json.optLong("focusedCameraId", -1L)
      delegate.onRemoteFocusCamera(if (camId > 0L) camId else null)
    }
    return jsonOk(JSONObject().put("ok", true))
  }

  private fun handleOnvifDiscover(): Response {
    val devices = runBlocking { OnvifDiscoveryClient.discover(delegate.getAppContext(), timeoutMs = 2_600L) }
    val arr = JSONArray()
    devices.forEach { d ->
      arr.put(
        JSONObject()
          .put("uuid", d.uuid)
          .put("primaryXAddr", d.primaryXAddr)
          .put("ipAddress", d.ipAddress)
          .put("name", d.name)
          .put("manufacturer", d.manufacturer)
          .put("model", d.model)
      )
    }
    return jsonOk(JSONObject().put("devices", arr))
  }

  private fun handleOnvifProbe(json: JSONObject): Response {
    val xAddr = json.optString("xAddr", "").trim()
    val customName = json.optString("name", "").trim()
    val username = json.optString("username", "")
    val password = json.optString("password", "")
    val useTcp = json.optBoolean("useTcp", true)
    val save = json.optBoolean("save", false)
    if (xAddr.isEmpty()) return jsonError(Response.Status.BAD_REQUEST, "请提供 ONVIF 设备地址 xAddr")

    val probe = runBlocking { OnvifDeviceService.probeDevice(xAddr, username, password) }
    return probe.fold(
      onSuccess = { res ->
        val mainUrl = res.primaryProfile?.rtspUri.orEmpty()
        val subUrl = res.subProfile?.rtspUri.orEmpty()
        val token = res.primaryProfile?.profile?.token.orEmpty()
        val autoName =
          listOf(res.deviceInfo.manufacturer, res.deviceInfo.model)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "ONVIF 摄像头" }
        val finalName = customName.ifBlank { autoName }

        var savedId = -1L
        if (save) {
          val saveRes =
            runBlocking {
              cameraRepository.upsertOnvifCamera(
                name = finalName,
                rtspUrl = mainUrl,
                subRtspUrl = subUrl,
                onvifXAddr = res.xAddr,
                mediaXAddr = res.mediaXAddr,
                ptzXAddr = res.ptzXAddr.orEmpty(),
                username = username,
                password = password,
                profileToken = token,
                ptzSupported = res.ptzSupported,
                useTcp = useTcp,
                enabled = true,
              )
            }
          if (saveRes.isFailure) {
            return jsonError(Response.Status.BAD_REQUEST, saveRes.exceptionOrNull()?.message ?: "保存失败")
          }
          savedId = saveRes.getOrThrow()
        }

        jsonOk(
          JSONObject()
            .put("savedId", savedId)
            .put("name", finalName)
            .put("manufacturer", res.deviceInfo.manufacturer)
            .put("model", res.deviceInfo.model)
            .put("rtspUrl", mainUrl)
            .put("subRtspUrl", subUrl)
            .put("ptzSupported", res.ptzSupported)
            .put("profileToken", token)
        )
      },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "探测 ONVIF 设备失败") },
    )
  }

  private fun requirePtzCamera(camId: Long): CameraEntity {
    if (camId <= 0L) throw IllegalArgumentException("无效摄像头 ID")
    val cam =
      runBlocking { cameraRepository.getAllOnce().firstOrNull { it.id == camId } }
        ?: throw IllegalArgumentException("未找到摄像头")
    if (!cam.ptzSupported || cam.onvifPtzXAddr.isBlank() || cam.onvifProfileToken.isBlank()) {
      throw IllegalArgumentException("该摄像头未配置 ONVIF 云台控制")
    }
    return cam
  }

  private fun handleOnvifPtzMove(json: JSONObject): Response {
    val cam = requirePtzCamera(json.optLong("cameraId", -1L))
    val panX = json.optDouble("panX", 0.0).toFloat()
    val tiltY = json.optDouble("tiltY", 0.0).toFloat()
    val zoomX = json.optDouble("zoomX", 0.0).toFloat()
    val res =
      runBlocking {
        OnvifDeviceService.ptzContinuousMove(
          ptzXAddr = cam.onvifPtzXAddr,
          profileToken = cam.onvifProfileToken,
          username = cam.onvifUsername,
          password = cam.onvifPassword,
          panX = panX,
          tiltY = tiltY,
          zoomX = zoomX,
        )
      }
    return res.fold(
      onSuccess = { jsonOk(JSONObject().put("ok", true)) },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "云台转动失败") },
    )
  }

  private fun handleOnvifPtzStop(json: JSONObject): Response {
    val cam = requirePtzCamera(json.optLong("cameraId", -1L))
    val res =
      runBlocking {
        OnvifDeviceService.ptzStop(
          ptzXAddr = cam.onvifPtzXAddr,
          profileToken = cam.onvifProfileToken,
          username = cam.onvifUsername,
          password = cam.onvifPassword,
        )
      }
    return res.fold(
      onSuccess = { jsonOk(JSONObject().put("ok", true)) },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "停止云台失败") },
    )
  }

  private fun handleOnvifGetPresets(session: IHTTPSession): Response {
    val params = parseQueryParams(session.queryParameterString)
    val cam = requirePtzCamera(params["cameraId"]?.toLongOrNull() ?: -1L)
    val res =
      runBlocking {
        OnvifDeviceService.getPresets(
          ptzXAddr = cam.onvifPtzXAddr,
          profileToken = cam.onvifProfileToken,
          username = cam.onvifUsername,
          password = cam.onvifPassword,
        )
      }
    return res.fold(
      onSuccess = { list ->
        val arr = JSONArray()
        list.forEach { p -> arr.put(JSONObject().put("token", p.token).put("name", p.name)) }
        jsonOk(JSONObject().put("presets", arr))
      },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "读取预置位失败") },
    )
  }

  private fun handleOnvifGotoPreset(json: JSONObject): Response {
    val cam = requirePtzCamera(json.optLong("cameraId", -1L))
    val token = json.optString("presetToken", "").trim()
    if (token.isEmpty()) return jsonError(Response.Status.BAD_REQUEST, "缺少 presetToken")
    val res =
      runBlocking {
        OnvifDeviceService.gotoPreset(
          ptzXAddr = cam.onvifPtzXAddr,
          profileToken = cam.onvifProfileToken,
          username = cam.onvifUsername,
          password = cam.onvifPassword,
          presetToken = token,
        )
      }
    return res.fold(
      onSuccess = { jsonOk(JSONObject().put("ok", true)) },
      onFailure = { err -> jsonError(Response.Status.BAD_REQUEST, err.message ?: "调用预置位失败") },
    )
  }

  private fun handleGetLiveFrames(session: IHTTPSession): Response {
    val params = parseQueryParams(session.queryParameterString)
    val rawIds = params["ids"] ?: ""
    val ids =
      rawIds
        .split(",")
        .mapNotNull { it.trim().toLongOrNull() }
        .filter { it > 0L }
        .distinct()
        .take(16)
    val maxWidth = (params["w"]?.toIntOrNull() ?: 480).coerceIn(160, 1280)
    val quality = (params["q"]?.toIntOrNull() ?: 68).coerceIn(35, 92)

    val payload = runBlocking { StreamFrameHub.buildLiveFramesPayload(ids, maxWidth, quality) }
    return addCors(
      newFixedLengthResponse(
        Response.Status.OK,
        "application/octet-stream",
        ByteArrayInputStream(payload),
        payload.size.toLong(),
      )
    )
  }

  private fun handleGetLiveSnapshot(session: IHTTPSession): Response {
    val params = parseQueryParams(session.queryParameterString)
    val camId =
      params["id"]?.toLongOrNull()
        ?: return jsonError(Response.Status.BAD_REQUEST, "缺少有效的摄像头 id")
    val maxWidth = (params["w"]?.toIntOrNull() ?: 960).coerceIn(160, 1280)
    val quality = (params["q"]?.toIntOrNull() ?: 78).coerceIn(35, 92)

    StreamFrameHub.markWebRequested(listOf(camId))
    val jpeg = runBlocking { StreamFrameHub.captureJpegFrame(camId, maxWidth, quality) }
    if (jpeg == null || jpeg.isEmpty()) {
      return jsonError(Response.Status.NOT_FOUND, "摄像头画面暂未就绪")
    }
    return addCors(
      newFixedLengthResponse(
        Response.Status.OK,
        "image/jpeg",
        ByteArrayInputStream(jpeg),
        jpeg.size.toLong(),
      )
    )
  }

  private fun parseQueryParams(queryString: String?): Map<String, String> {
    if (queryString.isNullOrBlank()) return emptyMap()
    val result = LinkedHashMap<String, String>()
    queryString.split("&").forEach { pair ->
      if (pair.isBlank()) return@forEach
      val idx = pair.indexOf('=')
      val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
      val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
      val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
      val value = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
      if (key.isNotEmpty()) result[key] = value
    }
    return result
  }

  private fun readJsonBody(session: IHTTPSession): JSONObject {
    val contentLength = session.headers["content-length"]?.toIntOrNull() ?: 0
    val raw =
      if (contentLength > 0) {
        val buffer = ByteArray(contentLength)
        var totalRead = 0
        val stream = session.inputStream
        while (totalRead < contentLength) {
          val read = stream.read(buffer, totalRead, contentLength - totalRead)
          if (read <= 0) break
          totalRead += read
        }
        String(buffer, 0, totalRead, Charsets.UTF_8)
      } else {
        val files = HashMap<String, String>()
        session.parseBody(files)
        files["postData"]
          ?: files["content"]?.let { path ->
            val file = File(path)
            if (file.exists()) file.readText(Charsets.UTF_8) else path
          }
          ?: "{}"
      }
    return JSONObject(if (raw.isBlank()) "{}" else raw)
  }

  private fun jsonOk(json: JSONObject): Response {
    return addCors(newFixedLengthResponse(Response.Status.OK, "application/json; charset=utf-8", json.toString()))
  }

  private fun jsonError(status: Response.Status, message: String): Response {
    val payload = JSONObject().put("error", message).toString()
    return addCors(newFixedLengthResponse(status, "application/json; charset=utf-8", payload))
  }

  private fun addCors(response: Response): Response {
    response.addHeader("Access-Control-Allow-Origin", "*")
    response.addHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS")
    response.addHeader("Access-Control-Allow-Headers", "Content-Type, X-Access-Pin")
    response.addHeader("Cache-Control", "no-store")
    return response
  }
}
