package com.example.data.repository

import com.example.data.local.CameraDao
import com.example.data.local.CameraEntity
import com.example.model.deriveSubStreamUrl
import kotlinx.coroutines.flow.Flow

class CameraRepository(private val cameraDao: CameraDao) {

  val allCameras: Flow<List<CameraEntity>> = cameraDao.observeAllCameras()
  val enabledCameras: Flow<List<CameraEntity>> = cameraDao.observeEnabledCameras()

  suspend fun getAllOnce(): List<CameraEntity> = cameraDao.getAllCamerasOnce()

  suspend fun addCamera(
    name: String,
    rtspUrl: String,
    enabled: Boolean = true,
    useTcp: Boolean = true,
    subRtspUrl: String = "",
  ): Result<Long> {
    val cleanName = name.trim()
    val cleanUrl = rtspUrl.trim()
    val cleanSub = subRtspUrl.trim()
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("摄像头名称不能为空"))
    }
    if (!isValidStreamUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("请输入有效的 RTSP 或流媒体地址 (如 rtsp://...)"))
    }
    if (cleanSub.isNotEmpty() && !isValidStreamUrl(cleanSub)) {
      return Result.failure(IllegalArgumentException("子码流地址格式无效"))
    }
    val nextOrder = (cameraDao.getMaxSortOrder() ?: -1) + 1
    val id =
      cameraDao.insertCamera(
        CameraEntity(
          name = cleanName,
          rtspUrl = cleanUrl,
          sortOrder = nextOrder,
          enabled = enabled,
          useTcp = useTcp,
          subRtspUrl = cleanSub,
        )
      )
    return Result.success(id)
  }

  suspend fun updateCamera(
    id: Long,
    name: String,
    rtspUrl: String,
    enabled: Boolean,
    useTcp: Boolean,
    subRtspUrl: String? = null,
  ): Result<Unit> {
    val cleanName = name.trim()
    val cleanUrl = rtspUrl.trim()
    val cleanSub = subRtspUrl?.trim()
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("摄像头名称不能为空"))
    }
    if (!isValidStreamUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("请输入有效的 RTSP 或流媒体地址 (如 rtsp://...)"))
    }
    if (!cleanSub.isNullOrEmpty() && !isValidStreamUrl(cleanSub)) {
      return Result.failure(IllegalArgumentException("子码流地址格式无效"))
    }
    val existing =
      cameraDao.getCameraById(id)
        ?: return Result.failure(IllegalArgumentException("未找到该摄像头"))
    cameraDao.updateCamera(
      existing.copy(
        name = cleanName,
        rtspUrl = cleanUrl,
        enabled = enabled,
        useTcp = useTcp,
        subRtspUrl = cleanSub ?: existing.subRtspUrl,
      )
    )
    return Result.success(Unit)
  }

  suspend fun upsertOnvifCamera(
    name: String,
    rtspUrl: String,
    subRtspUrl: String,
    onvifXAddr: String,
    mediaXAddr: String,
    ptzXAddr: String,
    username: String,
    password: String,
    profileToken: String,
    ptzSupported: Boolean,
    useTcp: Boolean = true,
    enabled: Boolean = true,
  ): Result<Long> {
    val cleanName = name.trim().ifEmpty { "ONVIF 摄像头" }
    val cleanUrl = rtspUrl.trim()
    val cleanSub = subRtspUrl.trim()
    val cleanXAddr = onvifXAddr.trim()
    if (!isValidStreamUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("未能获取有效的 RTSP 主码流地址"))
    }
    val existing =
      if (cleanXAddr.isNotEmpty()) {
        cameraDao.getAllCamerasOnce().firstOrNull { it.onvifXAddr.equals(cleanXAddr, ignoreCase = true) }
      } else {
        null
      }

    if (existing != null) {
      cameraDao.updateCamera(
        existing.copy(
          name = cleanName,
          rtspUrl = cleanUrl,
          subRtspUrl = cleanSub,
          onvifXAddr = cleanXAddr,
          onvifMediaXAddr = mediaXAddr.trim(),
          onvifPtzXAddr = ptzXAddr.trim(),
          onvifUsername = username,
          onvifPassword = password,
          onvifProfileToken = profileToken.trim(),
          ptzSupported = ptzSupported,
          useTcp = useTcp,
          enabled = enabled,
        )
      )
      return Result.success(existing.id)
    }

    val nextOrder = (cameraDao.getMaxSortOrder() ?: -1) + 1
    val id =
      cameraDao.insertCamera(
        CameraEntity(
          name = cleanName,
          rtspUrl = cleanUrl,
          sortOrder = nextOrder,
          enabled = enabled,
          useTcp = useTcp,
          subRtspUrl = cleanSub,
          onvifXAddr = cleanXAddr,
          onvifMediaXAddr = mediaXAddr.trim(),
          onvifPtzXAddr = ptzXAddr.trim(),
          onvifUsername = username,
          onvifPassword = password,
          onvifProfileToken = profileToken.trim(),
          ptzSupported = ptzSupported,
        )
      )
    return Result.success(id)
  }

  suspend fun setCameraEnabled(id: Long, enabled: Boolean) {
    val existing = cameraDao.getCameraById(id) ?: return
    cameraDao.updateCamera(existing.copy(enabled = enabled))
  }

  suspend fun deleteCamera(id: Long) {
    cameraDao.deleteCameraById(id)
  }

  suspend fun reorderByIds(orderedIds: List<Long>) {
    cameraDao.reorderByIds(orderedIds)
  }

  suspend fun moveCamera(id: Long, direction: Int) {
    val list = cameraDao.getAllCamerasOnce()
    val index = list.indexOfFirst { it.id == id }
    if (index == -1) return
    val targetIndex = (index + direction).coerceIn(0, list.lastIndex)
    if (targetIndex == index) return

    val mutable = list.toMutableList()
    val item = mutable.removeAt(index)
    mutable.add(targetIndex, item)
    cameraDao.reorderByIds(mutable.map { it.id })
  }

  suspend fun moveToTop(id: Long) {
    val list = cameraDao.getAllCamerasOnce()
    val index = list.indexOfFirst { it.id == id }
    if (index <= 0) return
    val mutable = list.toMutableList()
    val item = mutable.removeAt(index)
    mutable.add(0, item)
    cameraDao.reorderByIds(mutable.map { it.id })
  }

  suspend fun batchImport(
    entries: List<CameraImportEntry>,
    replaceExisting: Boolean,
  ): Result<Int> {
    val valid =
      entries.filter { it.name.trim().isNotEmpty() && isValidStreamUrl(it.rtspUrl.trim()) }
    if (valid.isEmpty()) {
      return Result.failure(IllegalArgumentException("未检测到有效的摄像头配置"))
    }
    if (replaceExisting) {
      cameraDao.clearAll()
    }
    val baseOrder = if (replaceExisting) 0 else (cameraDao.getMaxSortOrder() ?: -1) + 1
    val entities =
      valid.mapIndexed { idx, entry ->
        CameraEntity(
          name = entry.name.trim(),
          rtspUrl = entry.rtspUrl.trim(),
          sortOrder = baseOrder + idx,
          enabled = entry.enabled,
          useTcp = entry.useTcp,
          subRtspUrl = deriveSubStreamUrl(entry.rtspUrl.trim()) ?: "",
        )
      }
    cameraDao.insertCameras(entities)
    return Result.success(entities.size)
  }

  companion object {
    fun isValidStreamUrl(url: String): Boolean {
      val lower = url.trim().lowercase()
      return lower.startsWith("rtsp://") ||
        lower.startsWith("rtsps://") ||
        lower.startsWith("http://") ||
        lower.startsWith("https://")
    }
  }
}

data class CameraImportEntry(
  val name: String,
  val rtspUrl: String,
  val enabled: Boolean = true,
  val useTcp: Boolean = true,
)
