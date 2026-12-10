package com.example.onvif

import android.content.Context
import android.net.wifi.WifiManager
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object OnvifDiscoveryClient {

  private const val MULTICAST_ADDR = "239.255.255.250"
  private const val MULTICAST_PORT = 3702

  fun buildProbeXml(typeFilter: String, messageUuid: String = UUID.randomUUID().toString()): String {
    val typesTag =
      if (typeFilter.isNotBlank()) "<d:Types>$typeFilter</d:Types>" else ""
    return """<?xml version="1.0" encoding="UTF-8"?>
<e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope"
            xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing"
            xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery"
            xmlns:dn="http://www.onvif.org/ver10/network/wsdl"
            xmlns:tds="http://www.onvif.org/ver10/device/wsdl">
  <e:Header>
    <w:MessageID>uuid:$messageUuid</w:MessageID>
    <w:To e:mustUnderstand="true">urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To>
    <w:Action e:mustUnderstand="true">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action>
  </e:Header>
  <e:Body>
    <d:Probe>
      $typesTag
    </d:Probe>
  </e:Body>
</e:Envelope>"""
  }

  suspend fun discover(
    context: Context? = null,
    timeoutMs: Long = 2_600L,
  ): List<OnvifDiscoveredDevice> =
    withContext(Dispatchers.IO) {
      val multicastLock =
        runCatching {
          val wifi =
            context?.applicationContext?.getSystemService(Context.WIFI_SERVICE) as? WifiManager
          wifi?.createMulticastLock("tvcam_onvif_discovery")?.apply {
            setReferenceCounted(false)
            acquire()
          }
        }.getOrNull()

      val byKey = LinkedHashMap<String, OnvifDiscoveredDevice>()
      var socket: DatagramSocket? = null
      try {
        socket =
          DatagramSocket().apply {
            broadcast = true
            soTimeout = 450
          }
        val groupAddr = InetAddress.getByName(MULTICAST_ADDR)

        // Send dual probes: standard NVT + generic Probe (covers Hikvision, TP-Link, Xiaomi)
        val probePayloads =
          listOf(
            buildProbeXml("dn:NetworkVideoTransmitter"),
            buildProbeXml(""),
          )
        for (payload in probePayloads) {
          val bytes = payload.toByteArray(Charsets.UTF_8)
          val pkt = DatagramPacket(bytes, bytes.size, groupAddr, MULTICAST_PORT)
          runCatching { socket.send(pkt) }
        }

        val buf = ByteArray(16 * 1024)
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
          val packet = DatagramPacket(buf, buf.size)
          try {
            socket.receive(packet)
            val xml = String(packet.data, 0, packet.length, Charsets.UTF_8)
            val senderIp = packet.address?.hostAddress.orEmpty()
            val parsed = OnvifXmlParser.parseProbeMatches(xml, sourceIp = senderIp)
            for (dev in parsed) {
              val dedupeKey = dev.ipAddress.ifBlank { dev.uuid }
              val existing = byKey[dedupeKey]
              if (existing == null || (existing.manufacturer.isBlank() && dev.manufacturer.isNotBlank())) {
                byKey[dedupeKey] = dev
              }
            }
          } catch (_: SocketTimeoutException) {
            // Continue until overall deadline
          }
        }
      } catch (_: Exception) {
        // Return whatever was discovered before any network error
      } finally {
        runCatching { socket?.close() }
        runCatching {
          if (multicastLock?.isHeld == true) {
            multicastLock.release()
          }
        }
      }

      byKey.values.sortedBy { it.ipAddress }
    }
}
