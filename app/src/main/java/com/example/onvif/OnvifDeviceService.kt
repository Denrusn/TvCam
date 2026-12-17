package com.example.onvif

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.data.local.CameraEntity
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object OnvifDeviceService {

  suspend fun probeDevice(
    xAddr: String,
    username: String,
    password: String,
  ): Result<OnvifProbeResult> =
    runCatching {
      val cleanXAddr = xAddr.trim()
      require(cleanXAddr.startsWith("http://", true) || cleanXAddr.startsWith("https://", true)) {
        "请输入有效的 ONVIF 服务地址 (http://...)"
      }

      // 1. Sync clock first to avoid Hikvision/TP-Link WS-UsernameToken clock skew rejection
      val timeOffset = fetchTimeOffsetMillis(cleanXAddr)

      // 2. Discover Media & PTZ service URLs
      val caps = fetchCapabilities(cleanXAddr, username, password, timeOffset)
      val mediaUrl = caps.mediaXAddr ?: cleanXAddr
      val ptzUrl = caps.ptzXAddr

      // 3. Best-effort device info (some low-end cameras omit or restrict GetDeviceInformation)
      val deviceInfo =
        runCatching {
          val infoXml =
            OnvifSoapClient.executeSoap(
              url = cleanXAddr,
              soapAction = "http://www.onvif.org/ver10/device/wsdl/GetDeviceInformation",
              bodyXml = "<tds:GetDeviceInformation/>",
              username = username,
              password = password,
              timeOffsetMillis = timeOffset,
            ).getOrThrow()
          OnvifXmlParser.parseDeviceInformation(infoXml)
        }.getOrDefault(OnvifDeviceInfo())

      // 4. Fetch Media Profiles
      val profilesXml =
        OnvifSoapClient.executeSoap(
          url = mediaUrl,
          soapAction = "http://www.onvif.org/ver10/media/wsdl/GetProfiles",
          bodyXml = "<trt:GetProfiles/>",
          username = username,
          password = password,
          timeOffsetMillis = timeOffset,
        ).getOrThrow()

      val rawProfiles = OnvifXmlParser.parseProfiles(profilesXml)
      require(rawProfiles.isNotEmpty()) { "未获取到任何摄像头视频通道 Profile" }

      // 5. Resolve RTSP StreamUri for up to first 4 profiles
      val streamProfiles = mutableListOf<OnvifStreamProfile>()
      for (profile in rawProfiles.take(4)) {
        val uriBody =
          """
          <trt:GetStreamUri>
            <trt:StreamSetup>
              <tt:Stream>RTP-Unicast</tt:Stream>
              <tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport>
            </trt:StreamSetup>
            <trt:ProfileToken>${OnvifSoapClient.escapeXml(profile.token)}</trt:ProfileToken>
          </trt:GetStreamUri>
          """.trimIndent()
        val uriResp =
          OnvifSoapClient.executeSoap(
            url = mediaUrl,
            soapAction = "http://www.onvif.org/ver10/media/wsdl/GetStreamUri",
            bodyXml = uriBody,
            username = username,
            password = password,
            timeOffsetMillis = timeOffset,
          )
        val rawUri = uriResp.getOrNull()?.let { OnvifXmlParser.parseStreamUri(it) }
        if (!rawUri.isNullOrBlank()) {
          val authedUri = embedCredentialsInRtsp(rawUri, username, password)
          streamProfiles.add(OnvifStreamProfile(profile = profile, rtspUri = authedUri))
        }
      }

      require(streamProfiles.isNotEmpty()) { "未能从 ONVIF 通道提取到有效 RTSP 地址" }
      val (primary, sub) = selectPrimaryAndSubProfiles(streamProfiles)

      OnvifProbeResult(
        xAddr = cleanXAddr,
        deviceInfo = deviceInfo,
        mediaXAddr = mediaUrl,
        ptzXAddr = ptzUrl,
        profiles = streamProfiles,
        primaryProfile = primary,
        subProfile = sub,
      )
    }

  suspend fun ptzContinuousMove(
    ptzXAddr: String,
    profileToken: String,
    username: String,
    password: String,
    panX: Float,
    tiltY: Float,
    zoomX: Float = 0f,
  ): Result<Unit> =
    runCatching {
      val offset = fetchTimeOffsetMillis(ptzXAddr)
      val x = panX.coerceIn(-1f, 1f)
      val y = tiltY.coerceIn(-1f, 1f)
      val z = zoomX.coerceIn(-1f, 1f)
      val body =
        buildString {
          append("<tptz:ContinuousMove>")
          append("<tptz:ProfileToken>${OnvifSoapClient.escapeXml(profileToken)}</tptz:ProfileToken>")
          append("<tptz:Velocity>")
          if (x != 0f || y != 0f) {
            append(
              String.format(
                Locale.US,
                """<tt:PanTilt x="%.2f" y="%.2f"/>""",
                x,
                y,
              )
            )
          }
          if (z != 0f) {
            append(String.format(Locale.US, """<tt:Zoom x="%.2f"/>""", z))
          }
          append("</tptz:Velocity>")
          append("</tptz:ContinuousMove>")
        }
      OnvifSoapClient.executeSoap(
        url = ptzXAddr,
        soapAction = "http://www.onvif.org/ver20/ptz/wsdl/ContinuousMove",
        bodyXml = body,
        username = username,
        password = password,
        timeOffsetMillis = offset,
      ).getOrThrow()
      Unit
    }

  suspend fun ptzStop(
    ptzXAddr: String,
    profileToken: String,
    username: String,
    password: String,
  ): Result<Unit> =
    runCatching {
      val offset = fetchTimeOffsetMillis(ptzXAddr)
      val body =
        """
        <tptz:Stop>
          <tptz:ProfileToken>${OnvifSoapClient.escapeXml(profileToken)}</tptz:ProfileToken>
          <tptz:PanTilt>true</tptz:PanTilt>
          <tptz:Zoom>true</tptz:Zoom>
        </tptz:Stop>
        """.trimIndent()
      OnvifSoapClient.executeSoap(
        url = ptzXAddr,
        soapAction = "http://www.onvif.org/ver20/ptz/wsdl/Stop",
        bodyXml = body,
        username = username,
        password = password,
        timeOffsetMillis = offset,
      ).getOrThrow()
      Unit
    }

  suspend fun getPresets(
    ptzXAddr: String,
    profileToken: String,
    username: String,
    password: String,
  ): Result<List<OnvifPreset>> =
    runCatching {
      val offset = fetchTimeOffsetMillis(ptzXAddr)
      val body =
        """
        <tptz:GetPresets>
          <tptz:ProfileToken>${OnvifSoapClient.escapeXml(profileToken)}</tptz:ProfileToken>
        </tptz:GetPresets>
        """.trimIndent()
      val xml =
        OnvifSoapClient.executeSoap(
          url = ptzXAddr,
          soapAction = "http://www.onvif.org/ver20/ptz/wsdl/GetPresets",
          bodyXml = body,
          username = username,
          password = password,
          timeOffsetMillis = offset,
        ).getOrThrow()
      OnvifXmlParser.parsePresets(xml)
    }

  suspend fun gotoPreset(
    ptzXAddr: String,
    profileToken: String,
    username: String,
    password: String,
    presetToken: String,
  ): Result<Unit> =
    runCatching {
      val offset = fetchTimeOffsetMillis(ptzXAddr)
      val body =
        """
        <tptz:GotoPreset>
          <tptz:ProfileToken>${OnvifSoapClient.escapeXml(profileToken)}</tptz:ProfileToken>
          <tptz:PresetToken>${OnvifSoapClient.escapeXml(presetToken)}</tptz:PresetToken>
        </tptz:GotoPreset>
        """.trimIndent()
      OnvifSoapClient.executeSoap(
        url = ptzXAddr,
        soapAction = "http://www.onvif.org/ver20/ptz/wsdl/GotoPreset",
        bodyXml = body,
        username = username,
        password = password,
        timeOffsetMillis = offset,
      ).getOrThrow()
      Unit
    }

  fun embedCredentialsInRtsp(rtspUri: String, username: String, password: String): String {
    if (username.isBlank()) return rtspUri
    return runCatching {
      val uri = URI(rtspUri.trim())
      if (!uri.rawUserInfo.isNullOrBlank()) {
        return rtspUri.trim()
      }
      val encUser = URLEncoder.encode(username, "UTF-8").replace("+", "%20")
      val encPass = URLEncoder.encode(password, "UTF-8").replace("+", "%20")
      val userInfo = if (password.isNotEmpty()) "$encUser:$encPass" else encUser
      val portPart = if (uri.port > 0) ":${uri.port}" else ""
      val pathPart = uri.rawPath.orEmpty()
      val queryPart = uri.rawQuery?.let { "?$it" }.orEmpty()
      val fragPart = uri.rawFragment?.let { "#$it" }.orEmpty()
      "${uri.scheme}://$userInfo@${uri.host}$portPart$pathPart$queryPart$fragPart"
    }.getOrDefault(rtspUri)
  }

  fun selectPrimaryAndSubProfiles(
    profiles: List<OnvifStreamProfile>
  ): Pair<OnvifStreamProfile?, OnvifStreamProfile?> {
    if (profiles.isEmpty()) return null to null
    if (profiles.size == 1) return profiles.first() to null

    val sorted =
      profiles.sortedByDescending { item ->
        item.profile.videoWidth.toLong() * item.profile.videoHeight.toLong()
      }
    val primary = sorted.first()
    val sub = sorted.last().takeIf { it.profile.token != primary.profile.token }
    return primary to sub
  }

  private suspend fun fetchTimeOffsetMillis(deviceUrl: String): Long {
    return runCatching {
      val xml =
        OnvifSoapClient.executeSoap(
          url = deviceUrl,
          soapAction = "http://www.onvif.org/ver10/device/wsdl/GetSystemDateAndTime",
          bodyXml = "<tds:GetSystemDateAndTime/>",
        ).getOrNull() ?: return 0L
      val deviceUtc = OnvifXmlParser.parseSystemDateAndTimeUtcMillis(xml) ?: return 0L
      deviceUtc - System.currentTimeMillis()
    }.getOrDefault(0L)
  }

  private suspend fun fetchCapabilities(
    xAddr: String,
    username: String,
    password: String,
    timeOffset: Long,
  ): OnvifCapabilities {
    val capsResp =
      OnvifSoapClient.executeSoap(
        url = xAddr,
        soapAction = "http://www.onvif.org/ver10/device/wsdl/GetCapabilities",
        bodyXml = "<tds:GetCapabilities><tds:Category>All</tds:Category></tds:GetCapabilities>",
        username = username,
        password = password,
        timeOffsetMillis = timeOffset,
      )
    val parsedCaps =
      capsResp.getOrNull()?.let { OnvifXmlParser.parseCapabilities(it, xAddr) }
    if (parsedCaps?.mediaXAddr != null) {
      return parsedCaps
    }
    // Fallback to GetServices for newer ONVIF / Hikvision / Xiaomi firmwares
    val svcResp =
      OnvifSoapClient.executeSoap(
        url = xAddr,
        soapAction = "http://www.onvif.org/ver10/device/wsdl/GetServices",
        bodyXml = "<tds:GetServices><tds:IncludeCapability>false</tds:IncludeCapability></tds:GetServices>",
        username = username,
        password = password,
        timeOffsetMillis = timeOffset,
      )
    val parsedSvc =
      svcResp.getOrNull()?.let { OnvifXmlParser.parseCapabilities(it, xAddr) }
    return OnvifCapabilities(
      mediaXAddr = parsedSvc?.mediaXAddr ?: parsedCaps?.mediaXAddr,
      ptzXAddr = parsedSvc?.ptzXAddr ?: parsedCaps?.ptzXAddr,
    )
  }

  /**
   * Fetches a JPEG snapshot via ONVIF GetSnapshotUri.
   * Returns decoded Bitmap or null if any step fails.
   * Uses media XAddr (ONVIF media service endpoint) for the SOAP call,
   * then rewrites the returned URI host to the device's actual IP if needed.
   * Falls back to HTTP Digest auth for the JPEG GET request.
   */
  suspend fun fetchSnapshot(
    camera: CameraEntity,
    timeoutMs: Int = 5_000,
  ): Bitmap? = withContext(Dispatchers.IO) {
    val profileToken = camera.onvifProfileToken
    val mediaXAddr = camera.onvifMediaXAddr
    val username = camera.onvifUsername
    val password = camera.onvifPassword
    if (profileToken.isBlank() || mediaXAddr.isBlank()) {
      return@withContext null
    }

    // 1. GetSnapshotUri SOAP call (WS-UsernameToken + HTTP Digest handled by executeSoap)
    val body = OnvifSoapClient.buildGetSnapshotUriBody(profileToken)
    val snapshotResp = OnvifSoapClient.executeSoap(
      url = mediaXAddr,
      soapAction = "http://www.onvif.org/ver10/media/wsdl/GetSnapshotUri",
      bodyXml = body,
      username = username,
      password = password,
      timeOffsetMillis = 0, // timeOffset not needed for media service
    ).getOrNull() ?: return@withContext null

    val uri = OnvifSoapClient.parseSnapshotUri(snapshotResp) ?: return@withContext null

    // 2. Rewrite URI host if camera returned localhost/internal IP
    val rewrittenUri = OnvifSoapClient.rewriteXAddrHost(uri, mediaXAddr)

    // 3. HTTP GET for JPEG with Digest auth fallback
    val url = java.net.URL(rewrittenUri)
    val conn = url.openConnection() as HttpURLConnection
    try {
      conn.connectTimeout = timeoutMs
      conn.readTimeout = timeoutMs
      conn.doInput = true

      // First attempt without auth
      val responseCode = conn.responseCode
      if (responseCode == HttpURLConnection.HTTP_OK) {
        return@withContext BitmapFactory.decodeStream(conn.inputStream)
      }
      if (responseCode != HttpURLConnection.HTTP_UNAUTHORIZED) {
        return@withContext null
      }
      // Extract Digest challenge and retry with auth
      val wwwAuth = conn.getHeaderField("WWW-Authenticate").orEmpty()
      if (!wwwAuth.contains("Digest", ignoreCase = true)) {
        return@withContext null
      }
      val challenge = OnvifSoapClient.parseDigestChallenge(wwwAuth)
      val uriPath = java.net.URI(rewrittenUri).rawPath.ifBlank { "/" }
      val digestAuth = OnvifSoapClient.buildHttpDigestAuthorization(
        username = username,
        password = password,
        method = "GET",
        uriPath = uriPath,
        challenge = challenge,
      )
      conn.disconnect()
      val conn2 = java.net.URL(rewrittenUri).openConnection() as HttpURLConnection
      try {
        conn2.connectTimeout = timeoutMs
        conn2.readTimeout = timeoutMs
        conn2.doInput = true
        conn2.setRequestProperty("Authorization", digestAuth)
        if (conn2.responseCode == HttpURLConnection.HTTP_OK) {
          BitmapFactory.decodeStream(conn2.inputStream)
        } else {
          null
        }
      } finally {
        conn2.disconnect()
      }
    } finally {
      conn.disconnect()
    }
  }
}
