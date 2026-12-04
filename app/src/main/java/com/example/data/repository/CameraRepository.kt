package com.example.data.repository

import com.example.data.local.CameraDao
import com.example.data.local.CameraEntity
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
  ): Result<Long> {
    val cleanName = name.trim()
    val cleanUrl = rtspUrl.trim()
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("摄像头名称不能为空"))
    }
    if (!isValidStreamUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("请输入有效的 RTSP 或流媒体地址 (如 rtsp://...)"))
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
  ): Result<Unit> {
    val cleanName = name.trim()
    val cleanUrl = rtspUrl.trim()
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("摄像头名称不能为空"))
    }
    if (!isValidStreamUrl(cleanUrl)) {
      return Result.failure(IllegalArgumentException("请输入有效的 RTSP 或流媒体地址 (如 rtsp://...)"))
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
      )
    )
    return Result.success(Unit)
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
