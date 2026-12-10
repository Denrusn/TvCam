package com.example.onvif

data class OnvifDiscoveredDevice(
  val uuid: String,
  val xAddrs: List<String>,
  val primaryXAddr: String,
  val ipAddress: String,
  val name: String,
  val manufacturer: String,
  val model: String,
  val scopes: List<String>,
)

data class OnvifCapabilities(
  val mediaXAddr: String? = null,
  val ptzXAddr: String? = null,
)

data class OnvifDeviceInfo(
  val manufacturer: String = "",
  val model: String = "",
  val firmwareVersion: String = "",
  val serialNumber: String = "",
)

data class OnvifProfile(
  val token: String,
  val name: String,
  val videoWidth: Int = 0,
  val videoHeight: Int = 0,
  val ptzSupported: Boolean = false,
)

data class OnvifStreamProfile(
  val profile: OnvifProfile,
  val rtspUri: String,
)

data class OnvifPreset(
  val token: String,
  val name: String,
)

data class OnvifProbeResult(
  val xAddr: String,
  val deviceInfo: OnvifDeviceInfo,
  val mediaXAddr: String,
  val ptzXAddr: String?,
  val profiles: List<OnvifStreamProfile>,
  val primaryProfile: OnvifStreamProfile?,
  val subProfile: OnvifStreamProfile?,
) {
  val ptzSupported: Boolean
    get() = !ptzXAddr.isNullOrBlank() && profiles.any { it.profile.ptzSupported }
}
