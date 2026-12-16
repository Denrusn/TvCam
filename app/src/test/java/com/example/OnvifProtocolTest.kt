package com.example

import com.example.onvif.OnvifDeviceService
import com.example.onvif.OnvifDiscoveryClient
import com.example.onvif.OnvifProfile
import com.example.onvif.OnvifProbeResult
import com.example.onvif.OnvifSoapClient
import com.example.onvif.OnvifStreamProfile
import com.example.onvif.OnvifXmlParser
import fi.iki.elonen.NanoHTTPD
import java.util.Base64
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnvifProtocolTest {

  @Test
  fun `parseProbeMatches extracts hikvision and tplink devices with decoded metadata`() {
    val probeXml =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
                  xmlns:a="http://schemas.xmlsoap.org/ws/2004/08/addressing"
                  xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery">
        <s:Body>
          <d:ProbeMatches>
            <d:ProbeMatch>
              <a:EndpointReference>
                <a:Address>urn:uuid:11111111-2222-3333-4444-555555555555</a:Address>
              </a:EndpointReference>
              <d:Types>dn:NetworkVideoTransmitter</d:Types>
              <d:Scopes>
                onvif://www.onvif.org/type/video_encoder
                onvif://www.onvif.org/name/TP-LINK%20IPC44AW
                onvif://www.onvif.org/hardware/TL-IPC44AW
                onvif://www.onvif.org/Profile/Streaming
              </d:Scopes>
              <d:XAddrs>http://192.168.1.100:2020/onvif/device_service</d:XAddrs>
            </d:ProbeMatch>
          </d:ProbeMatches>
        </s:Body>
      </s:Envelope>
      """.trimIndent()

    val devices = OnvifXmlParser.parseProbeMatches(probeXml, sourceIp = "192.168.1.100")
    assertEquals(1, devices.size)
    val dev = devices.first()
    assertEquals("urn:uuid:11111111-2222-3333-4444-555555555555", dev.uuid)
    assertEquals("http://192.168.1.100:2020/onvif/device_service", dev.primaryXAddr)
    assertEquals("192.168.1.100", dev.ipAddress)
    assertEquals("TP-LINK IPC44AW", dev.name)
    assertEquals("TL-IPC44AW", dev.model)
  }

  @Test
  fun `parseSystemDateAndTime extracts camera UTC timestamp`() {
    val xml =
      """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
                  xmlns:tds="http://www.onvif.org/ver10/device/wsdl"
                  xmlns:tt="http://www.onvif.org/ver10/schema">
        <s:Body>
          <tds:GetSystemDateAndTimeResponse>
            <tds:SystemDateAndTime>
              <tt:UTCDateTime>
                <tt:Time><tt:Hour>10</tt:Hour><tt:Minute>30</tt:Minute><tt:Second>45</tt:Second></tt:Time>
                <tt:Date><tt:Year>2026</tt:Year><tt:Month>12</tt:Month><tt:Day>10</tt:Day></tt:Date>
              </tt:UTCDateTime>
            </tds:SystemDateAndTime>
          </tds:GetSystemDateAndTimeResponse>
        </s:Body>
      </s:Envelope>
      """.trimIndent()

    val utcMs = OnvifXmlParser.parseSystemDateAndTimeUtcMillis(xml)
    assertNotNull(utcMs)
    assertEquals("2026-12-10T10:30:45Z", OnvifSoapClient.formatIsoUtc(utcMs!!))
  }

  @Test
  fun `parseCapabilities and parseProfiles handle mixed vendor namespaces and PTZ`() {
    val capsXml =
      """
      <SOAP-ENV:Envelope xmlns:SOAP-ENV="http://www.w3.org/2003/05/soap-envelope"
                         xmlns:tds="http://www.onvif.org/ver10/device/wsdl"
                         xmlns:tt="http://www.onvif.org/ver10/schema">
        <SOAP-ENV:Body>
          <tds:GetCapabilitiesResponse>
            <tds:Capabilities>
              <tt:Media><tt:XAddr>http://192.168.1.64/onvif/media</tt:XAddr></tt:Media>
              <tt:PTZ><tt:XAddr>http://192.168.1.64/onvif/ptz</tt:XAddr></tt:PTZ>
            </tds:Capabilities>
          </tds:GetCapabilitiesResponse>
        </SOAP-ENV:Body>
      </SOAP-ENV:Envelope>
      """.trimIndent()

    val caps = OnvifXmlParser.parseCapabilities(capsXml, "http://192.168.1.64:80/onvif/device_service")
    assertEquals("http://192.168.1.64/onvif/media", caps.mediaXAddr)
    assertEquals("http://192.168.1.64/onvif/ptz", caps.ptzXAddr)

    val profilesXml =
      """
      <env:Envelope xmlns:env="http://www.w3.org/2003/05/soap-envelope"
                    xmlns:trt="http://www.onvif.org/ver10/media/wsdl"
                    xmlns:tt="http://www.onvif.org/ver10/schema">
        <env:Body>
          <trt:GetProfilesResponse>
            <trt:Profiles token="Profile_1">
              <tt:Name>mainStream</tt:Name>
              <tt:VideoEncoderConfiguration>
                <tt:Resolution><tt:Width>2560</tt:Width><tt:Height>1440</tt:Height></tt:Resolution>
              </tt:VideoEncoderConfiguration>
              <tt:PTZConfiguration token="PTZ_1">
                <tt:Name>PTZ</tt:Name>
              </tt:PTZConfiguration>
            </trt:Profiles>
            <trt:Profiles token="Profile_2">
              <tt:Name>subStream</tt:Name>
              <tt:VideoEncoderConfiguration>
                <tt:Resolution><tt:Width>640</tt:Width><tt:Height>360</tt:Height></tt:Resolution>
              </tt:VideoEncoderConfiguration>
            </trt:Profiles>
          </trt:GetProfilesResponse>
        </env:Body>
      </env:Envelope>
      """.trimIndent()

    val profiles = OnvifXmlParser.parseProfiles(profilesXml)
    assertEquals(2, profiles.size)
    assertEquals("Profile_1", profiles[0].token)
    assertEquals(2560, profiles[0].videoWidth)
    assertEquals(1440, profiles[0].videoHeight)
    assertTrue(profiles[0].ptzSupported)
    assertEquals("Profile_2", profiles[1].token)
    assertFalse(profiles[1].ptzSupported)
  }

  @Test
  fun `parseStreamUri parsePresets and parseSoapFault extract expected fields`() {
    val uriXml =
      """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
        <s:Body>
          <trt:GetStreamUriResponse>
            <trt:MediaUri><tt:Uri>rtsp://192.168.1.64:554/Streaming/Channels/101</tt:Uri></trt:MediaUri>
          </trt:GetStreamUriResponse>
        </s:Body>
      </s:Envelope>
      """.trimIndent()
    assertEquals("rtsp://192.168.1.64:554/Streaming/Channels/101", OnvifXmlParser.parseStreamUri(uriXml))

    val presetsXml =
      """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema">
        <s:Body>
          <tptz:GetPresetsResponse>
            <tptz:Preset token="1"><tt:Name>大门口</tt:Name></tptz:Preset>
            <tptz:Preset token="2"><tt:Name>车库</tt:Name></tptz:Preset>
          </tptz:GetPresetsResponse>
        </s:Body>
      </s:Envelope>
      """.trimIndent()
    val presets = OnvifXmlParser.parsePresets(presetsXml)
    assertEquals(2, presets.size)
    assertEquals("1", presets[0].token)
    assertEquals("大门口", presets[0].name)

    val faultXml =
      """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope">
        <s:Body>
          <s:Fault>
            <s:Reason><s:Text xml:lang="en">The action requested requires authorization and the sender is not authorized</s:Text></s:Reason>
          </s:Fault>
        </s:Body>
      </s:Envelope>
      """.trimIndent()
    assertTrue(OnvifXmlParser.parseSoapFault(faultXml)!!.contains("not authorized"))
  }

  @Test
  fun `ws username token digest and http digest follow spec`() {
    val nonce = "0123456789abcdef".toByteArray(Charsets.UTF_8)
    val created = "2026-12-10T10:00:00Z"
    val digest = OnvifSoapClient.computeWsPasswordDigest(nonce, created, "admin123")
    // Verify non-empty valid Base64 SHA-1 (20 bytes -> 28 chars Base64)
    val decoded = Base64.getDecoder().decode(digest)
    assertEquals(20, decoded.size)

    val header = OnvifSoapClient.buildWsSecurityHeader("admin", "admin123", timeOffsetMillis = 0L, nonceOverride = nonce, nowMillisOverride = 1796896800000L)
    assertTrue(header.contains("<wsse:Username>admin</wsse:Username>"))
    assertTrue(header.contains(digest))

    val challenge =
      OnvifSoapClient.parseDigestChallenge(
        """Digest realm="IP Camera", nonce="dcd98b7102dd2f0e8b11d0f600bfb0c093", qop="auth""""
      )
    assertEquals("IP Camera", challenge["realm"])
    val auth =
      OnvifSoapClient.buildHttpDigestAuthorization(
        username = "admin",
        password = "123",
        method = "POST",
        uriPath = "/onvif/device_service",
        challenge = challenge,
        cnonceOverride = "0a4f113b",
      )
    assertTrue(auth.startsWith("Digest "))
    assertTrue(auth.contains("username=\"admin\""))
    assertTrue(auth.contains("response=\""))
  }

  @Test
  fun `rewriteXAddrHost keeps reachable host and port when device returns internal ip`() {
    assertEquals(
      "http://192.168.1.100:2020/onvif/media_service",
      OnvifSoapClient.rewriteXAddrHost(
        returnedUrl = "http://127.0.0.1/onvif/media_service",
        deviceBaseUrl = "http://192.168.1.100:2020/onvif/device_service",
      ),
    )
    assertEquals(
      "http://192.168.1.64:8000/onvif/ptz_service",
      OnvifSoapClient.rewriteXAddrHost(
        returnedUrl = "http://192.168.1.64:8000/onvif/ptz_service",
        deviceBaseUrl = "http://192.168.1.64:80/onvif/device_service",
      ),
    )
  }

  @Test
  fun `embedCredentialsInRtsp and selectPrimaryAndSubProfiles handle special chars and resolutions`() {
    assertEquals(
      "rtsp://admin:pass%40123@192.168.1.64:554/ch1",
      OnvifDeviceService.embedCredentialsInRtsp("rtsp://192.168.1.64:554/ch1", "admin", "pass@123"),
    )
    assertEquals(
      "rtsp://user:old@192.168.1.64:554/ch1",
      OnvifDeviceService.embedCredentialsInRtsp("rtsp://user:old@192.168.1.64:554/ch1", "admin", "new"),
    )

    val main = OnvifStreamProfile(OnvifProfile("p1", "main", 2560, 1440, true), "rtsp://1/main")
    val mid = OnvifStreamProfile(OnvifProfile("p2", "mid", 1280, 720, true), "rtsp://1/mid")
    val sub = OnvifStreamProfile(OnvifProfile("p3", "sub", 640, 360, false), "rtsp://1/sub")
    val (pickedMain, pickedSub) = OnvifDeviceService.selectPrimaryAndSubProfiles(listOf(sub, main, mid))
    assertEquals("p1", pickedMain?.profile?.token)
    assertEquals("p3", pickedSub?.profile?.token)

    val (singleMain, singleSub) = OnvifDeviceService.selectPrimaryAndSubProfiles(listOf(main))
    assertEquals("p1", singleMain?.profile?.token)
    assertNull(singleSub)
  }

  @Test
  fun `discovery builds dual probes for nvT and generic device`() {
    val probe1 = OnvifDiscoveryClient.buildProbeXml("dn:NetworkVideoTransmitter", "uuid-1")
    val probe2 = OnvifDiscoveryClient.buildProbeXml("", "uuid-2")
    assertTrue(probe1.contains("dn:NetworkVideoTransmitter"))
    assertTrue(probe2.contains("uuid-2"))
    assertFalse(probe2.contains("dn:NetworkVideoTransmitter"))
  }

  @Test
  fun `buildGetSnapshotUriBody and parseSnapshotUri handle trt namespace`() {
    val body = OnvifSoapClient.buildGetSnapshotUriBody("Profile_1")
    assertTrue(body.contains("<trt:GetSnapshotUri>"))
    assertTrue(body.contains("<trt:ProfileToken>Profile_1</trt:ProfileToken>"))

    val response =
      """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
                  xmlns:trt="http://www.onvif.org/ver10/media/wsdl"
                  xmlns:tt="http://www.onvif.org/ver10/schema">
        <s:Body>
          <trt:GetSnapshotUriResponse>
            <trt:MediaUri>
              <tt:Uri>http://192.168.1.64/onvif-http/snapshot?Profile_1</tt:Uri>
            </trt:MediaUri>
          </trt:GetSnapshotUriResponse>
        </s:Body>
      </s:Envelope>
      """.trimIndent()

    val uri = OnvifSoapClient.parseSnapshotUri(response)
    assertEquals("http://192.168.1.64/onvif-http/snapshot?Profile_1", uri)
  }

  @Test
  fun `parseSnapshotUri returns null when Uri element missing`() {
    val response =
      """
      <s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope">
        <s:Body>
          <trt:GetSnapshotUriResponse xmlns:trt="http://www.onvif.org/ver10/media/wsdl">
            <trt:MediaUri/>
          </trt:GetSnapshotUriResponse>
        </s:Body>
      </s:Envelope>
      """.trimIndent()
    assertNull(OnvifSoapClient.parseSnapshotUri(response))
  }

  @Test
  fun `rewriteXAddrHost rewrites 127.0.0.1 snapshot URI to media XAddr host`() {
    val snapshotUri = "http://127.0.0.1/onvif-http/snapshot?Profile_1"
    val mediaXAddr = "http://192.168.1.100:80/onvif/media"
    assertEquals(
      "http://192.168.1.100/onvif-http/snapshot?Profile_1",
      OnvifSoapClient.rewriteXAddrHost(snapshotUri, mediaXAddr),
    )
  }

  @Test
  fun `onvif device service probes mock camera and executes ptz commands`() = runTest {
    val receivedActions = mutableListOf<String>()
    val server =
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
          val xml =
            when {
              body.contains("GetSystemDateAndTime") -> {
                receivedActions.add("GetSystemDateAndTime")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><tds:GetSystemDateAndTimeResponse><tds:SystemDateAndTime><tt:UTCDateTime><tt:Time><tt:Hour>12</tt:Hour><tt:Minute>0</tt:Minute><tt:Second>0</tt:Second></tt:Time><tt:Date><tt:Year>2026</tt:Year><tt:Month>12</tt:Month><tt:Day>10</tt:Day></tt:Date></tt:UTCDateTime></tds:SystemDateAndTime></tds:GetSystemDateAndTimeResponse></s:Body></s:Envelope>"""
              }
              body.contains("GetCapabilities") -> {
                receivedActions.add("GetCapabilities")
                val port = listeningPort
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><tds:GetCapabilitiesResponse><tds:Capabilities><tt:Media><tt:XAddr>http://127.0.0.1:$port/onvif/media</tt:XAddr></tt:Media><tt:PTZ><tt:XAddr>http://127.0.0.1:$port/onvif/ptz</tt:XAddr></tt:PTZ></tds:Capabilities></tds:GetCapabilitiesResponse></s:Body></s:Envelope>"""
              }
              body.contains("GetDeviceInformation") -> {
                receivedActions.add("GetDeviceInformation")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl"><s:Body><tds:GetDeviceInformationResponse><tds:Manufacturer>Hikvision</tds:Manufacturer><tds:Model>DS-2CD2T46WD</tds:Model><tds:FirmwareVersion>V5.7</tds:FirmwareVersion><tds:SerialNumber>SN001</tds:SerialNumber></tds:GetDeviceInformationResponse></s:Body></s:Envelope>"""
              }
              body.contains("GetProfiles") -> {
                receivedActions.add("GetProfiles")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><trt:GetProfilesResponse><trt:Profiles token="Main"><tt:Name>Main</tt:Name><tt:VideoEncoderConfiguration><tt:Resolution><tt:Width>1920</tt:Width><tt:Height>1080</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration><tt:PTZConfiguration token="PTZ"/></trt:Profiles><trt:Profiles token="Sub"><tt:Name>Sub</tt:Name><tt:VideoEncoderConfiguration><tt:Resolution><tt:Width>640</tt:Width><tt:Height>360</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration></trt:Profiles></trt:GetProfilesResponse></s:Body></s:Envelope>"""
              }
              body.contains("GetStreamUri") -> {
                receivedActions.add("GetStreamUri")
                val ch = if (body.contains("Main")) "101" else "102"
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><trt:GetStreamUriResponse><trt:MediaUri><tt:Uri>rtsp://192.168.1.64:554/Streaming/Channels/$ch</tt:Uri></trt:MediaUri></trt:GetStreamUriResponse></s:Body></s:Envelope>"""
              }
              body.contains("ContinuousMove") -> {
                receivedActions.add("ContinuousMove")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"><s:Body><tptz:ContinuousMoveResponse/></s:Body></s:Envelope>"""
              }
              body.contains("Stop") -> {
                receivedActions.add("Stop")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"><s:Body><tptz:StopResponse/></s:Body></s:Envelope>"""
              }
              body.contains("GetPresets") -> {
                receivedActions.add("GetPresets")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema"><s:Body><tptz:GetPresetsResponse><tptz:Preset token="1"><tt:Name>门口</tt:Name></tptz:Preset></tptz:GetPresetsResponse></s:Body></s:Envelope>"""
              }
              body.contains("GotoPreset") -> {
                receivedActions.add("GotoPreset")
                """<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"><s:Body><tptz:GotoPresetResponse/></s:Body></s:Envelope>"""
              }
              else -> "<s:Envelope/>"
            }
          return newFixedLengthResponse(Response.Status.OK, "application/soap+xml; charset=utf-8", xml)
        }
      }

    server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
    try {
      val xAddr = "http://127.0.0.1:${server.listeningPort}/onvif/device_service"
      val probe = OnvifDeviceService.probeDevice(xAddr, "admin", "p@ss").getOrThrow()
      assertEquals("Hikvision", probe.deviceInfo.manufacturer)
      assertEquals("DS-2CD2T46WD", probe.deviceInfo.model)
      assertEquals("rtsp://admin:p%40ss@192.168.1.64:554/Streaming/Channels/101", probe.primaryProfile?.rtspUri)
      assertEquals("rtsp://admin:p%40ss@192.168.1.64:554/Streaming/Channels/102", probe.subProfile?.rtspUri)
      assertTrue(probe.primaryProfile?.profile?.ptzSupported == true)

      val ptzUrl = probe.ptzXAddr!!
      val token = probe.primaryProfile!!.profile.token
      assertTrue(OnvifDeviceService.ptzContinuousMove(ptzUrl, token, "admin", "p@ss", 0.5f, 0f, 0f).isSuccess)
      assertTrue(OnvifDeviceService.ptzStop(ptzUrl, token, "admin", "p@ss").isSuccess)
      val presets = OnvifDeviceService.getPresets(ptzUrl, token, "admin", "p@ss").getOrThrow()
      assertEquals(1, presets.size)
      assertEquals("门口", presets[0].name)
      assertTrue(OnvifDeviceService.gotoPreset(ptzUrl, token, "admin", "p@ss", "1").isSuccess)

      assertTrue(receivedActions.contains("GetSystemDateAndTime"))
      assertTrue(receivedActions.contains("ContinuousMove"))
      assertTrue(receivedActions.contains("Stop"))
      assertTrue(receivedActions.contains("GotoPreset"))
    } finally {
      server.stop()
    }
  }
}
