package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.deriveMainStreamUrl
import com.example.model.deriveSubStreamUrl

@Entity(tableName = "cameras")
data class CameraEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val rtspUrl: String,
  val sortOrder: Int = 0,
  val enabled: Boolean = true,
  val useTcp: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val subRtspUrl: String = "",
  val onvifXAddr: String = "",
  val onvifMediaXAddr: String = "",
  val onvifPtzXAddr: String = "",
  val onvifUsername: String = "",
  val onvifPassword: String = "",
  val onvifProfileToken: String = "",
  val ptzSupported: Boolean = false,
) {
  val isOnvif: Boolean
    get() = onvifXAddr.isNotBlank()

  fun effectiveStreamUrl(preferSubStream: Boolean): String {
    if (!preferSubStream) return rtspUrl
    return subRtspUrl.ifBlank { deriveSubStreamUrl(rtspUrl) ?: rtspUrl }
  }

  /**
   * tinyCam-style Auto stream profile: fullscreen/single-camera playback upgrades a
   * sub-stream import to its derived main stream; multi-grid keeps the sub stream.
   * Falls back to the imported URL when no vendor rule matches.
   */
  fun fullscreenStreamUrl(autoUpgradeMain: Boolean): String {
    if (!autoUpgradeMain) return rtspUrl
    return deriveMainStreamUrl(rtspUrl) ?: rtspUrl
  }
}
