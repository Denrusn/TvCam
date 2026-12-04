package com.example.network

import java.net.Inet4Address
import java.net.NetworkInterface

data class LanInterfaceInfo(
  val interfaceName: String,
  val ipAddress: String,
  val displayLabel: String,
  val priority: Int,
)

object NetworkUtils {

  fun getLanIpv4Interfaces(): List<LanInterfaceInfo> {
    val results = mutableListOf<LanInterfaceInfo>()
    runCatching {
      val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
      while (interfaces.hasMoreElements()) {
        val ni = interfaces.nextElement()
        if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
        val nameLower = ni.name.lowercase()
        // Skip cellular/tunnel interfaces when looking for local LAN
        if (nameLower.startsWith("rmnet") || nameLower.startsWith("tun") || nameLower.startsWith("ppp")) {
          continue
        }
        val addresses = ni.inetAddresses
        while (addresses.hasMoreElements()) {
          val addr = addresses.nextElement()
          if (addr is Inet4Address && !addr.isLoopbackAddress) {
            val ip = addr.hostAddress ?: continue
            val priority =
              when {
                nameLower.startsWith("eth") -> 0
                nameLower.startsWith("wlan") -> 1
                addr.isSiteLocalAddress -> 2
                else -> 3
              }
            val label =
              when {
                nameLower.startsWith("eth") -> "有线网络 (${ni.name})"
                nameLower.startsWith("wlan") -> "Wi-Fi (${ni.name})"
                else -> "局域网 (${ni.name})"
              }
            results.add(
              LanInterfaceInfo(
                interfaceName = ni.name,
                ipAddress = ip,
                displayLabel = label,
                priority = priority,
              )
            )
          }
        }
      }
    }
    return results.sortedWith(compareBy<LanInterfaceInfo> { it.priority }.thenBy { it.ipAddress })
  }
}
