package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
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
}
