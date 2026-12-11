package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MonitorDatabase
import com.example.data.preferences.MonitorSettings
import com.example.data.preferences.MonitorSettingsRepository
import com.example.data.repository.CameraRepository
import com.example.model.AudioMode
import com.example.model.FloatingCorner
import com.example.model.FloatingWindowSize
import com.example.model.GridLayoutMode
import com.example.model.ScaleMode
import com.example.model.StreamStatus
import com.example.network.LanConfigServer
import com.example.network.LanServerDelegate
import com.example.network.QrCodeGenerator
import com.example.network.StreamFrameHub
import com.example.network.StreamFrameSource
import com.example.network.StreamRuntimeInfo
import com.example.update.AppUpdateManager
import fi.iki.elonen.NanoHTTPD
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: MonitorDatabase
  private lateinit var repository: CameraRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, MonitorDatabase::class.java).allowMainThreadQueries().build()
    repository = CameraRepository(db.cameraDao())
  }

  @After
  fun tearDown() {
    StreamFrameHub.clearForTest()
    db.close()
  }

  @Test
  fun `app name matches localized title`() {
    val appName = context.getString(R.string.app_name)
    assertEquals("局域网监控", appName)
  }

  @Test
  fun `grid modes cover 1 4 9 16 and 1 plus 5 layouts`() {
    assertEquals(1, GridLayoutMode.fromCode("1").maxSlots)
    assertEquals(4, GridLayoutMode.fromCode("4").maxSlots)
    assertEquals(6, GridLayoutMode.fromCode("1+5").maxSlots)
    assertEquals(6, GridLayoutMode.fromCode("6").maxSlots)
    assertEquals(9, GridLayoutMode.fromCode("9").maxSlots)
    assertEquals(16, GridLayoutMode.fromCode("16").maxSlots)
  }

  @Test
  fun `repository validates rtsp urls and reorders cameras`() = runTest {
    val badResult = repository.addCamera("坏地址", "ftp://192.168.1.1/test")
    assertTrue(badResult.isFailure)

    val id1 = repository.addCamera("大门口", "rtsp://admin:123456@192.168.1.64:554/stream1").getOrThrow()
    val id2 = repository.addCamera("客厅", "rtsp://admin:123456@192.168.1.65:554/stream1").getOrThrow()
    val id3 = repository.addCamera("车库", "rtsp://admin:123456@192.168.1.66:554/stream1").getOrThrow()

    assertEquals(listOf("大门口", "客厅", "车库"), repository.getAllOnce().map { it.name })

    repository.moveToTop(id3)
    assertEquals(listOf("车库", "大门口", "客厅"), repository.getAllOnce().map { it.name })

    repository.reorderByIds(listOf(id2, id1, id3))
    assertEquals(listOf("客厅", "大门口", "车库"), repository.getAllOnce().map { it.name })
  }

  @Test
  fun `qr code generator builds bitmap for lan url`() = runTest {
    assertEquals(18680, MonitorSettings().serverPort)
    val bmp = QrCodeGenerator.generateQrBitmap("http://192.168.1.88:18680", 256)
    assertNotNull(bmp)
    assertEquals(256, bmp!!.width)
    assertEquals(256, bmp.height)
  }

  @Test
  fun `lan config server handles html and camera rest api`() = runTest {
    var activeSettings = MonitorSettings()
    val delegate =
      object : LanServerDelegate {
        override fun getCurrentSettings(): MonitorSettings = activeSettings
        override suspend fun updateGridMode(mode: GridLayoutMode) {
          activeSettings = activeSettings.copy(gridMode = mode)
        }
        override suspend fun updateAudioMode(mode: AudioMode) {
          activeSettings = activeSettings.copy(audioMode = mode)
        }
        override suspend fun updateScaleMode(mode: ScaleMode) {
          activeSettings = activeSettings.copy(scaleMode = mode)
        }
        override suspend fun updateAutoReconnect(enabled: Boolean) {
          activeSettings = activeSettings.copy(autoReconnect = enabled)
        }
        override suspend fun updateShowOsd(show: Boolean) {
          activeSettings = activeSettings.copy(showOsdOverlay = show)
        }
        override suspend fun updateFloatingSettings(
          corner: FloatingCorner?,
          windowSize: FloatingWindowSize?,
          opacityPercent: Int?,
          muted: Boolean?,
          showOsd: Boolean?,
          useSubStream: Boolean?,
        ) {
          activeSettings =
            activeSettings.copy(
              floatingCorner = corner ?: activeSettings.floatingCorner,
              floatingWindowSize = windowSize ?: activeSettings.floatingWindowSize,
              floatingOpacityPercent = opacityPercent ?: activeSettings.floatingOpacityPercent,
            )
        }
        override fun onRemotePageDelta(delta: Int) = Unit
        override fun onRemoteFocusCamera(cameraId: Long?) = Unit
      }

    val server = LanConfigServer(0, repository, delegate)
    server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
    try {
      val port = server.listeningPort
      val htmlConn = (URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection)
      assertEquals(200, htmlConn.responseCode)
      val html = htmlConn.inputStream.bufferedReader().readText()
      assertTrue(html.contains("局域网电视监控台"))
      assertTrue(html.contains("实时监控画面"))
      assertTrue(html.contains("摄像头列表与排序"))
      assertTrue(html.contains("添加 / 扫描接入"))
      assertTrue(html.contains("电视与系统设置"))
      htmlConn.disconnect()

      // POST add camera
      val postConn = (URL("http://127.0.0.1:$port/api/cameras").openConnection() as HttpURLConnection)
      postConn.requestMethod = "POST"
      postConn.doOutput = true
      postConn.setRequestProperty("Content-Type", "application/json")
      val payload =
        JSONObject()
          .put("name", "院子北门")
          .put("rtspUrl", "rtsp://admin:123456@192.168.1.90:554/ch1")
          .put("useTcp", true)
          .put("enabled", true)
          .toString()
      postConn.outputStream.use { it.write(payload.toByteArray()) }
      assertEquals(200, postConn.responseCode)
      postConn.disconnect()

      // POST settings -> 9 grid + floating corner
      val settingsConn = (URL("http://127.0.0.1:$port/api/settings").openConnection() as HttpURLConnection)
      settingsConn.requestMethod = "POST"
      settingsConn.doOutput = true
      settingsConn.setRequestProperty("Content-Type", "application/json")
      settingsConn.outputStream.use {
        it.write("""{"gridMode":"9","floatingCorner":"bottom_left","floatingOpacityPercent":85}""".toByteArray())
      }
      assertEquals(200, settingsConn.responseCode)
      settingsConn.disconnect()
      assertEquals(GridLayoutMode.NINE, activeSettings.gridMode)
      assertEquals(FloatingCorner.BOTTOM_LEFT, activeSettings.floatingCorner)
      assertEquals(85, activeSettings.floatingOpacityPercent)

      // GET state
      val stateConn = (URL("http://127.0.0.1:$port/api/state").openConnection() as HttpURLConnection)
      assertEquals(200, stateConn.responseCode)
      val stateJson = JSONObject(stateConn.inputStream.bufferedReader().readText())
      val cams: JSONArray = stateJson.getJSONArray("cameras")
      assertEquals(1, cams.length())
      assertEquals("院子北门", cams.getJSONObject(0).getString("name"))
      assertEquals("bottom_left", stateJson.getJSONObject("settings").getString("floatingCorner"))
      stateConn.disconnect()
    } finally {
      server.stop()
    }
  }

  @Test
  fun `live frames endpoint packs binary frames and snapshot returns jpeg`() = runTest {
    val activeSettings = MonitorSettings()
    val delegate =
      object : LanServerDelegate {
        override fun getCurrentSettings(): MonitorSettings = activeSettings
        override suspend fun updateGridMode(mode: GridLayoutMode) = Unit
        override suspend fun updateAudioMode(mode: AudioMode) = Unit
        override suspend fun updateScaleMode(mode: ScaleMode) = Unit
        override suspend fun updateAutoReconnect(enabled: Boolean) = Unit
        override suspend fun updateShowOsd(show: Boolean) = Unit
        override fun onRemotePageDelta(delta: Int) = Unit
        override fun onRemoteFocusCamera(cameraId: Long?) = Unit
      }

    val camId = repository.addCamera("前院", "rtsp://admin:123456@192.168.1.91:554/ch1").getOrThrow()
    StreamFrameHub.registerSource(
      camId,
      object : StreamFrameSource {
        override val sourceId: String = "test_src"
        override val isForeground: Boolean = true
        override val requiresMainThread: Boolean = false
        override fun captureBitmap(maxWidth: Int): Bitmap {
          return Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        }
      },
    )
    StreamFrameHub.updateRuntimeInfo(
      cameraId = camId,
      sourceId = "test_src",
      info =
        StreamRuntimeInfo(
          status = StreamStatus.LIVE,
          errorText = null,
          resolutionLabel = "1280×720",
          videoWidth = 1280,
          videoHeight = 720,
        ),
    )

    val server = LanConfigServer(0, repository, delegate)
    server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
    try {
      val port = server.listeningPort

      // Binary frames endpoint
      val framesConn =
        (URL("http://127.0.0.1:$port/api/live/frames?ids=$camId&w=320&q=70").openConnection() as HttpURLConnection)
      assertEquals(200, framesConn.responseCode)
      val payload = framesConn.inputStream.readBytes()
      framesConn.disconnect()

      val buf = ByteBuffer.wrap(payload).order(ByteOrder.BIG_ENDIAN)
      val magic = ByteArray(4)
      buf.get(magic)
      assertEquals("TVCM", String(magic, Charsets.US_ASCII))
      val count = buf.short.toInt() and 0xFFFF
      assertEquals(1, count)
      assertEquals(camId, buf.long)
      assertEquals(StreamStatus.LIVE.code, buf.get().toInt() and 0xFF)
      assertEquals(1280, buf.short.toInt() and 0xFFFF)
      assertEquals(720, buf.short.toInt() and 0xFFFF)
      val errLen = buf.short.toInt() and 0xFFFF
      assertEquals(0, errLen)
      val frameLen = buf.int
      assertTrue(frameLen > 0)

      // Single JPEG snapshot endpoint
      val snapConn =
        (URL("http://127.0.0.1:$port/api/live/snapshot?id=$camId&w=320&q=75").openConnection() as HttpURLConnection)
      assertEquals(200, snapConn.responseCode)
      assertTrue(snapConn.contentType.startsWith("image/jpeg"))
      val jpegBytes = snapConn.inputStream.readBytes()
      snapConn.disconnect()
      assertTrue(jpegBytes.size > 2)
      // JPEG SOI marker 0xFF 0xD8
      assertEquals(0xFF, jpegBytes[0].toInt() and 0xFF)
      assertEquals(0xD8, jpegBytes[1].toInt() and 0xFF)
    } finally {
      server.stop()
    }
  }

  @Test
  fun `app update manager parses github release and compares version codes and semver`() {
    val sampleJson =
      """
      {
        "tag_name": "v1.0.12",
        "name": "局域网监控 TV v1.0.12",
        "html_url": "https://github.com/Denrusn/TvCam/releases/tag/v1.0.12",
        "body": "<!-- versionCode:112 -->\n## 更新内容\n- 新增自动更新",
        "assets": [
          {
            "name": "LanCamTV-v1.0.12.apk",
            "size": 21101050,
            "url": "https://api.github.com/repos/Denrusn/TvCam/releases/assets/999",
            "browser_download_url": "https://github.com/Denrusn/TvCam/releases/download/v1.0.12/LanCamTV-v1.0.12.apk"
          }
        ]
      }
      """.trimIndent()

    val release = AppUpdateManager.parseReleaseJson(sampleJson)
    assertNotNull(release)
    assertEquals("v1.0.12", release!!.tagName)
    assertEquals("1.0.12", release.versionName)
    assertEquals(112, release.versionCode)
    assertEquals("LanCamTV-v1.0.12.apk", release.assetName)
    assertTrue(AppUpdateManager.isNewerVersion(release, currentVersionCode = 105, currentVersionName = "1.0.5"))
    assertTrue(!AppUpdateManager.isNewerVersion(release, currentVersionCode = 112, currentVersionName = "1.0.12"))

    val noCodeRelease = release.copy(versionCode = null, versionName = "1.2.0")
    assertTrue(AppUpdateManager.isNewerVersion(noCodeRelease, currentVersionCode = 999, currentVersionName = "1.0.12"))
    assertTrue(!AppUpdateManager.isNewerVersion(noCodeRelease, currentVersionCode = 999, currentVersionName = "1.2.0"))

    val manifestJson =
      """
      {
        "tagName": "v1.0.13",
        "versionName": "1.0.13",
        "versionCode": 113,
        "releaseName": "局域网监控 TV v1.0.13",
        "releaseNotes": "修复若干问题",
        "assetName": "LanCamTV-v1.0.13.apk",
        "assetSizeBytes": 22000000,
        "apkDownloadUrl": "https://github.com/Denrusn/TvCam/releases/download/v1.0.13/LanCamTV-v1.0.13.apk"
      }
      """.trimIndent()
    val parsedManifest = AppUpdateManager.parseUpdateManifestJson(manifestJson)
    assertNotNull(parsedManifest)
    assertEquals(113, parsedManifest!!.versionCode)
    assertTrue(AppUpdateManager.isNewerVersion(parsedManifest, 112, "1.0.12"))

    val defaultMirrors = AppUpdateManager.buildCandidateMirrors("")
    assertEquals(
      listOf("https://gh-proxy.org/", "https://ghfast.top/", "https://gh-proxy.com/", ""),
      defaultMirrors,
    )
    assertEquals(listOf(""), AppUpdateManager.buildCandidateMirrors(AppUpdateManager.MIRROR_MODE_DIRECT))
    assertEquals(
      listOf("https://custom.mirror/", "https://gh-proxy.org/", "https://ghfast.top/", "https://gh-proxy.com/", ""),
      AppUpdateManager.buildCandidateMirrors("https://custom.mirror"),
    )
  }

  @Test
  fun `upsertOnvifCamera persists sub stream and resolves grid vs fullscreen stream url`() = runTest {
    val id =
      repository.upsertOnvifCamera(
        name = "门口海康",
        rtspUrl = "rtsp://admin:123@192.168.1.64:554/main",
        subRtspUrl = "rtsp://admin:123@192.168.1.64:554/sub",
        onvifXAddr = "http://192.168.1.64/onvif/device_service",
        mediaXAddr = "http://192.168.1.64/onvif/media",
        ptzXAddr = "http://192.168.1.64/onvif/ptz",
        username = "admin",
        password = "123",
        profileToken = "Profile_1",
        ptzSupported = true,
      ).getOrThrow()

    val saved = repository.getAllOnce().first { it.id == id }
    assertTrue(saved.isOnvif)
    assertTrue(saved.ptzSupported)
    assertEquals("rtsp://admin:123@192.168.1.64:554/sub", saved.effectiveStreamUrl(preferSubStream = true))
    assertEquals("rtsp://admin:123@192.168.1.64:554/main", saved.effectiveStreamUrl(preferSubStream = false))

    // Upserting same onvifXAddr updates instead of duplicating
    val secondId =
      repository.upsertOnvifCamera(
        name = "门口海康更新",
        rtspUrl = "rtsp://admin:123@192.168.1.64:554/main2",
        subRtspUrl = "",
        onvifXAddr = "http://192.168.1.64/onvif/device_service",
        mediaXAddr = "http://192.168.1.64/onvif/media",
        ptzXAddr = "",
        username = "admin",
        password = "123",
        profileToken = "Profile_1",
        ptzSupported = false,
      ).getOrThrow()
    assertEquals(id, secondId)
    val all = repository.getAllOnce()
    assertEquals(1, all.size)
    assertEquals("门口海康更新", all[0].name)
    assertEquals("rtsp://admin:123@192.168.1.64:554/main2", all[0].effectiveStreamUrl(preferSubStream = true))
  }

  @Test
  fun `room migration 1 to 2 preserves existing v1 cameras`() {
    val dbName = "migration_test_v1_v2.db"
    context.deleteDatabase(dbName)
    val helper =
      object : android.database.sqlite.SQLiteOpenHelper(context, dbName, null, 1) {
        override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cameras (
              id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              name TEXT NOT NULL,
              rtspUrl TEXT NOT NULL,
              sortOrder INTEGER NOT NULL,
              enabled INTEGER NOT NULL,
              useTcp INTEGER NOT NULL,
              createdAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "INSERT INTO cameras (name, rtspUrl, sortOrder, enabled, useTcp, createdAt) VALUES ('老摄像头', 'rtsp://192.168.1.10/ch1', 0, 1, 1, 1000)"
          )
        }
        override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
      }
    helper.writableDatabase.close()

    val migratedDb =
      Room.databaseBuilder(context, MonitorDatabase::class.java, dbName)
        .addMigrations(MonitorDatabase.MIGRATION_1_2)
        .allowMainThreadQueries()
        .build()
    try {
      val cams = kotlinx.coroutines.runBlocking { migratedDb.cameraDao().getAllCamerasOnce() }
      assertEquals(1, cams.size)
      assertEquals("老摄像头", cams[0].name)
      assertEquals("", cams[0].subRtspUrl)
      assertEquals(false, cams[0].ptzSupported)
    } finally {
      migratedDb.close()
      context.deleteDatabase(dbName)
    }
  }

  @Test
  fun `lan config server handles onvif probe save and ptz api endpoints`() = runTest {
    val activeSettings = MonitorSettings()
    val delegate =
      object : LanServerDelegate {
        override fun getCurrentSettings(): MonitorSettings = activeSettings
        override suspend fun updateGridMode(mode: GridLayoutMode) = Unit
        override suspend fun updateAudioMode(mode: AudioMode) = Unit
        override suspend fun updateScaleMode(mode: ScaleMode) = Unit
        override suspend fun updateAutoReconnect(enabled: Boolean) = Unit
        override suspend fun updateShowOsd(show: Boolean) = Unit
        override fun onRemotePageDelta(delta: Int) = Unit
        override fun onRemoteFocusCamera(cameraId: Long?) = Unit
      }

    // Mock ONVIF camera HTTP endpoint
    val onvifActions = mutableListOf<String>()
    val mockCamera =
      object : NanoHTTPD("127.0.0.1", 0) {
        override fun serve(session: IHTTPSession): Response {
          val len = session.headers["content-length"]?.toIntOrNull() ?: 0
          val buf = ByteArray(len)
          var total = 0
          while (total < len) {
            val r = session.inputStream.read(buf, total, len - total)
            if (r <= 0) break
            total += r
          }
          val body = String(buf, 0, total, Charsets.UTF_8)
          val port = listeningPort
          val xml =
            when {
              body.contains("GetSystemDateAndTime") ->
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><tds:GetSystemDateAndTimeResponse><tds:SystemDateAndTime><tt:UTCDateTime><tt:Time><tt:Hour>12</tt:Hour><tt:Minute>0</tt:Minute><tt:Second>0</tt:Second></tt:Time><tt:Date><tt:Year>2026</tt:Year><tt:Month>12</tt:Month><tt:Day>10</tt:Day></tt:Date></tt:UTCDateTime></tds:SystemDateAndTime></tds:GetSystemDateAndTimeResponse></s:Body></s:Envelope>"""
              body.contains("GetCapabilities") ->
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><tds:GetCapabilitiesResponse><tds:Capabilities><tt:Media><tt:XAddr>http://127.0.0.1:$port/onvif/media</tt:XAddr></tt:Media><tt:PTZ><tt:XAddr>http://127.0.0.1:$port/onvif/ptz</tt:XAddr></tt:PTZ></tds:Capabilities></tds:GetCapabilitiesResponse></s:Body></s:Envelope>"""
              body.contains("GetDeviceInformation") ->
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl"><s:Body><tds:GetDeviceInformationResponse><tds:Manufacturer>TP-Link</tds:Manufacturer><tds:Model>IPC44AW</tds:Model></tds:GetDeviceInformationResponse></s:Body></s:Envelope>"""
              body.contains("GetProfiles") ->
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><trt:GetProfilesResponse><trt:Profiles token="Main"><tt:Name>Main</tt:Name><tt:VideoEncoderConfiguration><tt:Resolution><tt:Width>2560</tt:Width><tt:Height>1440</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration><tt:PTZConfiguration token="PTZ"/></trt:Profiles><trt:Profiles token="Sub"><tt:Name>Sub</tt:Name><tt:VideoEncoderConfiguration><tt:Resolution><tt:Width>640</tt:Width><tt:Height>360</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration></trt:Profiles></trt:GetProfilesResponse></s:Body></s:Envelope>"""
              body.contains("GetStreamUri") -> {
                val ch = if (body.contains("Main")) "stream1" else "stream2"
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><trt:GetStreamUriResponse><trt:MediaUri><tt:Uri>rtsp://192.168.1.100:554/$ch</tt:Uri></trt:MediaUri></trt:GetStreamUriResponse></s:Body></s:Envelope>"""
              }
              body.contains("ContinuousMove") -> {
                onvifActions.add("ContinuousMove")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"><s:Body><tptz:ContinuousMoveResponse/></s:Body></s:Envelope>"""
              }
              body.contains("Stop") -> {
                onvifActions.add("Stop")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"><s:Body><tptz:StopResponse/></s:Body></s:Envelope>"""
              }
              body.contains("GetPresets") ->
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><tptz:GetPresetsResponse><tptz:Preset token="P1"><tt:Name>客厅</tt:Name></tptz:Preset></tptz:GetPresetsResponse></s:Body></s:Envelope>"""
              body.contains("GotoPreset") -> {
                onvifActions.add("GotoPreset")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"><s:Body><tptz:GotoPresetResponse/></s:Body></s:Envelope>"""
              }
              else -> "<s:Envelope/>"
            }
          return newFixedLengthResponse(Response.Status.OK, "application/soap+xml; charset=utf-8", xml)
        }
      }

    mockCamera.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
    val server = LanConfigServer(0, repository, delegate)
    server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
    try {
      val port = server.listeningPort
      val camXAddr = "http://127.0.0.1:${mockCamera.listeningPort}/onvif/device_service"

      val probeConn = (URL("http://127.0.0.1:$port/api/onvif/probe").openConnection() as HttpURLConnection)
      probeConn.requestMethod = "POST"
      probeConn.doOutput = true
      probeConn.setRequestProperty("Content-Type", "application/json")
      val probeReq =
        JSONObject()
          .put("xAddr", camXAddr)
          .put("name", "测试TP")
          .put("username", "admin")
          .put("password", "123456")
          .put("save", true)
          .toString()
      probeConn.outputStream.use { it.write(probeReq.toByteArray()) }
      assertEquals(200, probeConn.responseCode)
      val probeJson = JSONObject(probeConn.inputStream.bufferedReader().readText())
      probeConn.disconnect()
      val savedId = probeJson.getLong("savedId")
      assertTrue(savedId > 0)
      assertTrue(probeJson.getBoolean("ptzSupported"))
      assertTrue(probeJson.getString("subRtspUrl").contains("stream2"))

      val moveConn = (URL("http://127.0.0.1:$port/api/onvif/ptz/move").openConnection() as HttpURLConnection)
      moveConn.requestMethod = "POST"
      moveConn.doOutput = true
      moveConn.setRequestProperty("Content-Type", "application/json")
      moveConn.outputStream.use { it.write("""{"cameraId":$savedId,"panX":0.5,"tiltY":0,"zoomX":0}""".toByteArray()) }
      assertEquals(200, moveConn.responseCode)
      moveConn.disconnect()

      val presetsConn = (URL("http://127.0.0.1:$port/api/onvif/ptz/presets?cameraId=$savedId").openConnection() as HttpURLConnection)
      assertEquals(200, presetsConn.responseCode)
      val presetsJson = JSONObject(presetsConn.inputStream.bufferedReader().readText())
      presetsConn.disconnect()
      assertEquals("客厅", presetsJson.getJSONArray("presets").getJSONObject(0).getString("name"))

      val gotoConn = (URL("http://127.0.0.1:$port/api/onvif/ptz/goto").openConnection() as HttpURLConnection)
      gotoConn.requestMethod = "POST"
      gotoConn.doOutput = true
      gotoConn.setRequestProperty("Content-Type", "application/json")
      gotoConn.outputStream.use { it.write("""{"cameraId":$savedId,"presetToken":"P1"}""".toByteArray()) }
      assertEquals(200, gotoConn.responseCode)
      gotoConn.disconnect()

      assertTrue(onvifActions.contains("ContinuousMove"))
      assertTrue(onvifActions.contains("GotoPreset"))
    } finally {
      server.stop()
      mockCamera.stop()
    }
  }

  @Test
  fun `floating window preferences persist corner size opacity audio and stream mode`() = runTest {
    assertEquals(FloatingCorner.BOTTOM_LEFT, FloatingCorner.fromCode("bottom_left"))
    assertEquals(FloatingCorner.TOP_RIGHT, FloatingCorner.fromCode("unknown"))
    assertEquals(FloatingWindowSize.LARGE, FloatingWindowSize.fromCode("large"))
    assertEquals(420, FloatingWindowSize.LARGE.widthDp)
    assertEquals(236, FloatingWindowSize.LARGE.heightDp)

    val repo = MonitorSettingsRepository(context)
    repo.setFloatingCorner(FloatingCorner.BOTTOM_RIGHT)
    repo.setFloatingWindowSize(FloatingWindowSize.SMALL)
    repo.setFloatingOpacityPercent(70)
    repo.setFloatingMuted(false)
    repo.setFloatingShowOsd(false)
    repo.setFloatingUseSubStream(true)

    val saved = repo.settingsFlow.first()
    assertEquals(FloatingCorner.BOTTOM_RIGHT, saved.floatingCorner)
    assertEquals(FloatingWindowSize.SMALL, saved.floatingWindowSize)
    assertEquals(70, saved.floatingOpacityPercent)
    assertEquals(false, saved.floatingMuted)
    assertEquals(false, saved.floatingShowOsd)
    assertEquals(true, saved.floatingUseSubStream)
  }
}
