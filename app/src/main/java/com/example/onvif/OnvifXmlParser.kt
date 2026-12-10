package com.example.onvif

import android.util.Xml
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.util.Calendar
import java.util.TimeZone
import org.xmlpull.v1.XmlPullParser

object OnvifXmlParser {

  private fun newParser(xml: String): XmlPullParser {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
    parser.setInput(StringReader(xml.trim()))
    return parser
  }

  private fun localName(parser: XmlPullParser): String {
    val raw = parser.name ?: return ""
    return raw.substringAfter(':')
  }

  fun parseProbeMatches(xml: String, sourceIp: String = ""): List<OnvifDiscoveredDevice> {
    val results = mutableListOf<OnvifDiscoveredDevice>()
    runCatching {
      val parser = newParser(xml)
      var inMatch = false
      var inEndpointRef = false
      var uuid = ""
      var xAddrsRaw = ""
      var scopesRaw = ""

      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            when (localName(parser)) {
              "ProbeMatch" -> {
                inMatch = true
                inEndpointRef = false
                uuid = ""
                xAddrsRaw = ""
                scopesRaw = ""
              }
              "EndpointReference" -> if (inMatch) inEndpointRef = true
              "Address" -> if (inMatch && inEndpointRef) uuid = readText(parser)
              "XAddrs" -> if (inMatch) xAddrsRaw = readText(parser)
              "Scopes" -> if (inMatch) scopesRaw = readText(parser)
            }
          }
          XmlPullParser.END_TAG -> {
            when (localName(parser)) {
              "EndpointReference" -> inEndpointRef = false
              "ProbeMatch" -> {
                if (inMatch) {
                  val xAddrs =
                    xAddrsRaw
                      .trim()
                      .split(Regex("\\s+"))
                      .map { it.trim() }
                      .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
                  if (xAddrs.isNotEmpty()) {
                    val primary = pickPreferredXAddr(xAddrs, sourceIp)
                    val ip =
                      extractHost(primary).ifBlank { sourceIp }
                    val scopes =
                      scopesRaw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                    val (scopeName, scopeMfr, scopeModel) = parseScopesMetadata(scopes)
                    val displayName =
                      scopeName.ifBlank {
                        listOf(scopeMfr, scopeModel).filter { it.isNotBlank() }.joinToString(" ")
                      }.ifBlank { "ONVIF 摄像头 ($ip)" }

                    results.add(
                      OnvifDiscoveredDevice(
                        uuid = uuid.ifBlank { ip },
                        xAddrs = xAddrs,
                        primaryXAddr = primary,
                        ipAddress = ip,
                        name = displayName,
                        manufacturer = scopeMfr,
                        model = scopeModel,
                        scopes = scopes,
                      )
                    )
                  }
                }
                inMatch = false
              }
            }
          }
        }
        event = parser.next()
      }
    }
    return results
  }

  fun parseScopesMetadata(scopes: List<String>): Triple<String, String, String> {
    var name = ""
    var manufacturer = ""
    var model = ""
    for (scope in scopes) {
      val lower = scope.lowercase()
      when {
        lower.contains("/name/") && name.isBlank() -> {
          name = decodeScopeValue(scope.substringAfterLast("/name/"))
        }
        lower.contains("/hardware/") && model.isBlank() -> {
          model = decodeScopeValue(scope.substringAfterLast("/hardware/"))
        }
        lower.contains("/manufacturer/") && manufacturer.isBlank() -> {
          manufacturer = decodeScopeValue(scope.substringAfterLast("/manufacturer/"))
        }
      }
    }
    if (manufacturer.isBlank()) {
      val hint = "$name $model".lowercase()
      manufacturer =
        when {
          hint.contains("hikvision") || hint.contains("ds-") -> "Hikvision"
          hint.contains("tp-link") || hint.contains("tplink") || hint.contains("tl-ipc") || hint.contains("ipc") ->
            "TP-Link"
          hint.contains("dahua") || hint.contains("dh-") -> "Dahua"
          hint.contains("xiaomi") || hint.contains("mijia") || hint.contains("chuangmi") -> "Xiaomi"
          else -> ""
        }
    }
    return Triple(name, manufacturer, model)
  }

  private fun decodeScopeValue(raw: String): String {
    return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw).trim()
  }

  private fun pickPreferredXAddr(xAddrs: List<String>, sourceIp: String): String {
    if (sourceIp.isNotBlank()) {
      xAddrs.firstOrNull { extractHost(it) == sourceIp }?.let { return it }
    }
    xAddrs.firstOrNull { addr ->
      val host = extractHost(addr)
      !host.contains(":") // prefer IPv4 over IPv6
    }?.let { return it }
    return xAddrs.first()
  }

  private fun extractHost(url: String): String {
    return runCatching { URI(url).host ?: "" }.getOrDefault("")
  }

  fun parseSystemDateAndTimeUtcMillis(xml: String): Long? {
    return runCatching {
      val parser = newParser(xml)
      var inUtc = false
      var inDate = false
      var inTime = false
      var year = -1
      var month = -1
      var day = -1
      var hour = -1
      var minute = -1
      var second = 0

      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            when (localName(parser)) {
              "UTCDateTime" -> inUtc = true
              "Date" -> if (inUtc) inDate = true
              "Time" -> if (inUtc) inTime = true
              "Year" -> if (inUtc && inDate) year = readText(parser).toIntOrNull() ?: -1
              "Month" -> if (inUtc && inDate) month = readText(parser).toIntOrNull() ?: -1
              "Day" -> if (inUtc && inDate) day = readText(parser).toIntOrNull() ?: -1
              "Hour" -> if (inUtc && inTime) hour = readText(parser).toIntOrNull() ?: -1
              "Minute" -> if (inUtc && inTime) minute = readText(parser).toIntOrNull() ?: -1
              "Second" -> if (inUtc && inTime) second = readText(parser).toIntOrNull() ?: 0
            }
          }
          XmlPullParser.END_TAG -> {
            when (localName(parser)) {
              "UTCDateTime" -> inUtc = false
              "Date" -> inDate = false
              "Time" -> inTime = false
            }
          }
        }
        event = parser.next()
      }

      if (year > 1970 && month in 1..12 && day in 1..31 && hour in 0..23 && minute in 0..59) {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, second.coerceIn(0, 59))
        cal.timeInMillis
      } else {
        null
      }
    }.getOrNull()
  }

  fun parseCapabilities(xml: String, baseXAddr: String): OnvifCapabilities {
    var mediaXAddr: String? = null
    var ptzXAddr: String? = null
    runCatching {
      val parser = newParser(xml)
      var currentSection = ""
      var inService = false
      var serviceNs = ""
      var serviceXAddr = ""

      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            when (val tag = localName(parser)) {
              "Media" -> currentSection = "Media"
              "PTZ" -> currentSection = "PTZ"
              "Device", "Analytics", "Events", "Imaging" -> currentSection = tag
              "Service" -> {
                inService = true
                serviceNs = ""
                serviceXAddr = ""
              }
              "Namespace" -> if (inService) serviceNs = readText(parser)
              "XAddr" -> {
                val url = readText(parser).trim()
                if (url.isNotEmpty()) {
                  if (inService) {
                    serviceXAddr = url
                  } else if (currentSection == "Media" && mediaXAddr == null) {
                    mediaXAddr = OnvifSoapClient.rewriteXAddrHost(url, baseXAddr)
                  } else if (currentSection == "PTZ" && ptzXAddr == null) {
                    ptzXAddr = OnvifSoapClient.rewriteXAddrHost(url, baseXAddr)
                  }
                }
              }
            }
          }
          XmlPullParser.END_TAG -> {
            when (localName(parser)) {
              "Media", "PTZ" -> currentSection = ""
              "Service" -> {
                if (inService && serviceXAddr.isNotEmpty()) {
                  val rewritten = OnvifSoapClient.rewriteXAddrHost(serviceXAddr, baseXAddr)
                  if (serviceNs.contains("/media/", ignoreCase = true) && mediaXAddr == null) {
                    mediaXAddr = rewritten
                  } else if (serviceNs.contains("/ptz/", ignoreCase = true) && ptzXAddr == null) {
                    ptzXAddr = rewritten
                  }
                }
                inService = false
              }
            }
          }
        }
        event = parser.next()
      }
    }
    return OnvifCapabilities(mediaXAddr = mediaXAddr, ptzXAddr = ptzXAddr)
  }

  fun parseDeviceInformation(xml: String): OnvifDeviceInfo {
    var manufacturer = ""
    var model = ""
    var firmware = ""
    var serial = ""
    runCatching {
      val parser = newParser(xml)
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG) {
          when (localName(parser)) {
            "Manufacturer" -> manufacturer = readText(parser)
            "Model" -> model = readText(parser)
            "FirmwareVersion" -> firmware = readText(parser)
            "SerialNumber" -> serial = readText(parser)
          }
        }
        event = parser.next()
      }
    }
    return OnvifDeviceInfo(manufacturer, model, firmware, serial)
  }

  fun parseProfiles(xml: String): List<OnvifProfile> {
    val profiles = mutableListOf<OnvifProfile>()
    runCatching {
      val parser = newParser(xml)
      var inProfile = false
      var profileDepth = 0
      var inVideoEncoder = false
      var inResolution = false
      var inVideoSource = false
      var token = ""
      var name = ""
      var width = 0
      var height = 0
      var boundsWidth = 0
      var boundsHeight = 0
      var ptzSupported = false

      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            when (localName(parser)) {
              "Profiles" -> {
                inProfile = true
                profileDepth = parser.depth
                token = parser.getAttributeValue(null, "token")?.trim().orEmpty()
                name = ""
                width = 0
                height = 0
                boundsWidth = 0
                boundsHeight = 0
                ptzSupported = false
              }
              "VideoEncoderConfiguration" -> if (inProfile) inVideoEncoder = true
              "VideoSourceConfiguration" -> if (inProfile) inVideoSource = true
              "Resolution" -> if (inProfile && inVideoEncoder) inResolution = true
              "Bounds" -> {
                if (inProfile && inVideoSource) {
                  boundsWidth = parser.getAttributeValue(null, "width")?.toIntOrNull() ?: 0
                  boundsHeight = parser.getAttributeValue(null, "height")?.toIntOrNull() ?: 0
                }
              }
              "Name" -> {
                if (inProfile && parser.depth == profileDepth + 1 && name.isBlank()) {
                  name = readText(parser)
                }
              }
              "Width" -> if (inProfile && inVideoEncoder && inResolution) width = readText(parser).toIntOrNull() ?: 0
              "Height" -> if (inProfile && inVideoEncoder && inResolution) height = readText(parser).toIntOrNull() ?: 0
              "PTZConfiguration" -> if (inProfile) ptzSupported = true
            }
          }
          XmlPullParser.END_TAG -> {
            when (localName(parser)) {
              "Resolution" -> inResolution = false
              "VideoEncoderConfiguration" -> inVideoEncoder = false
              "VideoSourceConfiguration" -> inVideoSource = false
              "Profiles" -> {
                if (inProfile && token.isNotBlank()) {
                  profiles.add(
                    OnvifProfile(
                      token = token,
                      name = name.ifBlank { token },
                      videoWidth = if (width > 0) width else boundsWidth,
                      videoHeight = if (height > 0) height else boundsHeight,
                      ptzSupported = ptzSupported,
                    )
                  )
                }
                inProfile = false
              }
            }
          }
        }
        event = parser.next()
      }
    }
    return profiles
  }

  fun parseStreamUri(xml: String): String? {
    var uri: String? = null
    runCatching {
      val parser = newParser(xml)
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        if (event == XmlPullParser.START_TAG && localName(parser) == "Uri") {
          val text = readText(parser).trim()
          if (text.isNotEmpty()) {
            uri = text
            break
          }
        }
        event = parser.next()
      }
    }
    return uri
  }

  fun parsePresets(xml: String): List<OnvifPreset> {
    val presets = mutableListOf<OnvifPreset>()
    runCatching {
      val parser = newParser(xml)
      var inPreset = false
      var token = ""
      var name = ""
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            when (localName(parser)) {
              "Preset" -> {
                inPreset = true
                token = parser.getAttributeValue(null, "token")?.trim().orEmpty()
                name = ""
              }
              "Name" -> if (inPreset) name = readText(parser)
            }
          }
          XmlPullParser.END_TAG -> {
            if (localName(parser) == "Preset") {
              if (inPreset && token.isNotEmpty()) {
                presets.add(OnvifPreset(token = token, name = name.ifBlank { "预置位 $token" }))
              }
              inPreset = false
            }
          }
        }
        event = parser.next()
      }
    }
    return presets
  }

  fun parseSoapFault(xml: String): String? {
    if (!xml.contains("Fault", ignoreCase = true)) return null
    var faultText: String? = null
    runCatching {
      val parser = newParser(xml)
      var inFault = false
      var event = parser.eventType
      while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
          XmlPullParser.START_TAG -> {
            when (localName(parser)) {
              "Fault" -> inFault = true
              "Text", "faultstring" -> {
                if (inFault && faultText.isNullOrBlank()) {
                  faultText = readText(parser).trim().takeIf { it.isNotEmpty() }
                }
              }
            }
          }
          XmlPullParser.END_TAG -> {
            if (localName(parser) == "Fault") inFault = false
          }
        }
        event = parser.next()
      }
    }
    return faultText
  }

  private fun readText(parser: XmlPullParser): String {
    return runCatching { parser.nextText() }.getOrDefault("").trim()
  }
}
