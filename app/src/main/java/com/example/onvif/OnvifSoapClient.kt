package com.example.onvif

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object OnvifSoapClient {

  private const val CONNECT_TIMEOUT_MS = 6_000
  private const val READ_TIMEOUT_MS = 8_000
  private val random = SecureRandom()

  fun formatIsoUtc(epochMillis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return fmt.format(Date(epochMillis))
  }

  fun computeWsPasswordDigest(
    nonceBytes: ByteArray,
    createdIsoUtc: String,
    password: String,
  ): String {
    val createdBytes = createdIsoUtc.toByteArray(Charsets.UTF_8)
    val pwdBytes = password.toByteArray(Charsets.UTF_8)
    val combined = ByteArray(nonceBytes.size + createdBytes.size + pwdBytes.size)
    System.arraycopy(nonceBytes, 0, combined, 0, nonceBytes.size)
    System.arraycopy(createdBytes, 0, combined, nonceBytes.size, createdBytes.size)
    System.arraycopy(pwdBytes, 0, combined, nonceBytes.size + createdBytes.size, pwdBytes.size)
    val sha1 = MessageDigest.getInstance("SHA-1").digest(combined)
    return Base64.encodeToString(sha1, Base64.NO_WRAP)
  }

  fun buildWsSecurityHeader(
    username: String,
    password: String,
    timeOffsetMillis: Long = 0L,
    nonceOverride: ByteArray? = null,
    nowMillisOverride: Long? = null,
  ): String {
    if (username.isBlank()) return ""
    val nonce =
      nonceOverride
        ?: ByteArray(16).also { random.nextBytes(it) }
    val created = formatIsoUtc((nowMillisOverride ?: System.currentTimeMillis()) + timeOffsetMillis)
    val nonceBase64 = Base64.encodeToString(nonce, Base64.NO_WRAP)
    val digestBase64 = computeWsPasswordDigest(nonce, created, password)
    return """
      <s:Header>
        <Security s:mustUnderstand="1" xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd">
          <wsse:UsernameToken xmlns:wsse="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd" xmlns:wsu="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">
            <wsse:Username>${escapeXml(username)}</wsse:Username>
            <wsse:Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">$digestBase64</wsse:Password>
            <wsse:Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary">$nonceBase64</wsse:Nonce>
            <wsu:Created>$created</wsu:Created>
          </wsse:UsernameToken>
        </Security>
      </s:Header>
    """.trimIndent()
  }

  fun parseDigestChallenge(header: String): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    val regex = Regex("""(\w+)\s*=\s*(?:"([^"]*)"|([^,\s]+))""")
    regex.findAll(header).forEach { match ->
      val key = match.groupValues[1].lowercase(Locale.US)
      val value = match.groupValues[2].ifEmpty { match.groupValues[3] }
      result[key] = value
    }
    return result
  }

  fun buildHttpDigestAuthorization(
    username: String,
    password: String,
    method: String,
    uriPath: String,
    challenge: Map<String, String>,
    cnonceOverride: String? = null,
  ): String {
    val realm = challenge["realm"].orEmpty()
    val nonce = challenge["nonce"].orEmpty()
    val qopRaw = challenge["qop"].orEmpty()
    val qop = qopRaw.split(",").map { it.trim() }.firstOrNull { it == "auth" } ?: ""
    val opaque = challenge["opaque"]

    val ha1 = md5Hex("$username:$realm:$password")
    val ha2 = md5Hex("$method:$uriPath")
    val nc = "00000001"
    val cnonce =
      cnonceOverride
        ?: ByteArray(8).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }

    val response =
      if (qop == "auth") {
        md5Hex("$ha1:$nonce:$nc:$cnonce:$qop:$ha2")
      } else {
        md5Hex("$ha1:$nonce:$ha2")
      }

    return buildString {
      append("""Digest username="${escapeQuoted(username)}", """)
      append("""realm="${escapeQuoted(realm)}", """)
      append("""nonce="${escapeQuoted(nonce)}", """)
      append("""uri="${escapeQuoted(uriPath)}", """)
      append("""response="$response"""")
      if (qop.isNotEmpty()) {
        append(""", qop=$qop, nc=$nc, cnonce="$cnonce"""")
      }
      if (!opaque.isNullOrEmpty()) {
        append(""", opaque="${escapeQuoted(opaque)}"""")
      }
    }
  }

  fun rewriteXAddrHost(returnedUrl: String, deviceBaseUrl: String): String {
    return runCatching {
      val ret = URI(returnedUrl.trim())
      val base = URI(deviceBaseUrl.trim())
      val baseHost = base.host ?: return returnedUrl
      val retHost = ret.host
      val needHostFix =
        retHost.isNullOrBlank() ||
          retHost == "127.0.0.1" ||
          retHost == "0.0.0.0" ||
          retHost.equals("localhost", ignoreCase = true) ||
          retHost != baseHost

      val targetHost = if (needHostFix) baseHost else retHost
      val scheme = base.scheme ?: ret.scheme ?: "http"
      val rawTargetPort =
        when {
          !needHostFix && ret.port > 0 -> ret.port
          needHostFix && base.port > 0 -> base.port
          ret.port > 0 -> ret.port
          else -> base.port
        }
      val targetPort =
        if ((scheme == "http" && rawTargetPort == 80) || (scheme == "https" && rawTargetPort == 443)) {
          -1
        } else {
          rawTargetPort
        }
      URI(scheme, null, targetHost, targetPort, ret.rawPath, ret.rawQuery, ret.rawFragment).toString()
    }.getOrDefault(returnedUrl)
  }

  suspend fun executeSoap(
    url: String,
    soapAction: String?,
    bodyXml: String,
    username: String = "",
    password: String = "",
    timeOffsetMillis: Long = 0L,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      runCatching {
        val securityHeader = buildWsSecurityHeader(username, password, timeOffsetMillis)
        val envelope =
          """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
            xmlns:tds="http://www.onvif.org/ver10/device/wsdl"
            xmlns:trt="http://www.onvif.org/ver10/media/wsdl"
            xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl"
            xmlns:tt="http://www.onvif.org/ver10/schema">
  $securityHeader
  <s:Body>
    $bodyXml
  </s:Body>
</s:Envelope>"""

        val firstResp = postSoap(url, soapAction, envelope, authorization = null)
        val finalResp =
          if (firstResp.code == 401 && username.isNotBlank()) {
            val wwwAuth = firstResp.wwwAuthenticate.orEmpty()
            if (wwwAuth.contains("Digest", ignoreCase = true)) {
              val uriPath = runCatching { URI(url).rawPath.ifBlank { "/" } }.getOrDefault("/")
              val challenge = parseDigestChallenge(wwwAuth)
              val digestAuth =
                buildHttpDigestAuthorization(username, password, "POST", uriPath, challenge)
              postSoap(url, soapAction, envelope, authorization = digestAuth)
            } else {
              firstResp
            }
          } else {
            firstResp
          }

        if (finalResp.code == 401) {
          throw IllegalStateException("设备认证失败 (401)，请检查 ONVIF 账号或密码")
        }
        val fault = OnvifXmlParser.parseSoapFault(finalResp.body)
        if (fault != null) {
          if (fault.contains("authorized", ignoreCase = true) || fault.contains("auth", ignoreCase = true)) {
            throw IllegalStateException("设备拒绝认证: $fault")
          }
          throw IllegalStateException("ONVIF 设备返回错误: $fault")
        }
        if (finalResp.code !in 200..299) {
          throw IllegalStateException("ONVIF 请求失败 (HTTP ${finalResp.code})")
        }
        finalResp.body
      }
    }

  private data class HttpSoapResponse(
    val code: Int,
    val body: String,
    val wwwAuthenticate: String?,
  )

  private fun postSoap(
    urlStr: String,
    soapAction: String?,
    envelopeXml: String,
    authorization: String?,
  ): HttpSoapResponse {
    val conn =
      (URL(urlStr).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = CONNECT_TIMEOUT_MS
        readTimeout = READ_TIMEOUT_MS
        val contentType =
          if (!soapAction.isNullOrBlank()) {
            """application/soap+xml; charset=utf-8; action="$soapAction""""
          } else {
            "application/soap+xml; charset=utf-8"
          }
        setRequestProperty("Content-Type", contentType)
        if (!authorization.isNullOrBlank()) {
          setRequestProperty("Authorization", authorization)
        }
      }

    return try {
      val payloadBytes = envelopeXml.toByteArray(Charsets.UTF_8)
      conn.outputStream.use { it.write(payloadBytes) }
      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
      HttpSoapResponse(
        code = code,
        body = body,
        wwwAuthenticate = conn.getHeaderField("WWW-Authenticate"),
      )
    } finally {
      conn.disconnect()
    }
  }

  private fun md5Hex(input: String): String {
    val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
  }

  fun escapeXml(value: String): String {
    return buildString(value.length) {
      value.forEach { ch ->
        when (ch) {
          '&' -> append("&amp;")
          '<' -> append("&lt;")
          '>' -> append("&gt;")
          '"' -> append("&quot;")
          '\'' -> append("&apos;")
          else -> append(ch)
        }
      }
    }
  }

  private fun escapeQuoted(value: String): String = value.replace("\\", "\\\\").replace("\"", "\\\"")

  /**
   * Builds GetSnapshotUri SOAP body for the given profile token.
   * Namespace: http://www.onvif.org/ver10/media/wsdl
   */
  fun buildGetSnapshotUriBody(profileToken: String): String =
    """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope"
            xmlns:trt="http://www.onvif.org/ver10/media/wsdl">
  <s:Body>
    <trt:GetSnapshotUri>
      <trt:ProfileToken>$profileToken</trt:ProfileToken>
    </trt:GetSnapshotUri>
  </s:Body>
</s:Envelope>""".trimIndent()

  /**
   * Parses GetSnapshotUri response and extracts the URI.
   * Expected path: trt:GetSnapshotUriResponse/trt:MediaUri/tt:Uri
   */
  fun parseSnapshotUri(responseXml: String): String? {
    val parsed = runCatching { OnvifXmlParser.parseXml(responseXml) }.getOrNull() ?: return null
    // Namespace-agnostic search for Uri element
    val uriText = parsed.descendants
      .firstOrNull { it.name.localName == "Uri" }
      ?.text
      ?.trim()
    return uriText?.takeIf { it.isNotBlank() }
  }
}
