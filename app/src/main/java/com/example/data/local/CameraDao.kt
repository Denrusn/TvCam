package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CameraDao {

  @Query("SELECT * FROM cameras ORDER BY sortOrder ASC, id ASC")
  fun observeAllCameras(): Flow<List<CameraEntity>>

  @Query("SELECT * FROM cameras WHERE enabled = 1 ORDER BY sortOrder ASC, id ASC")
  fun observeEnabledCameras(): Flow<List<CameraEntity>>

  @Query("SELECT * FROM cameras ORDER BY sortOrder ASC, id ASC")
  suspend fun getAllCamerasOnce(): List<CameraEntity>

  @Query("SELECT * FROM cameras WHERE id = :id LIMIT 1")
  suspend fun getCameraById(id: Long): CameraEntity?

  @Query("SELECT MAX(sortOrder) FROM cameras")
  suspend fun getMaxSortOrder(): Int?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCamera(camera: CameraEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCameras(cameras: List<CameraEntity>)

  @Update
  suspend fun updateCamera(camera: CameraEntity)

  @Update
  suspend fun updateCameras(cameras: List<CameraEntity>)

  @Query("DELETE FROM cameras WHERE id = :id")
  suspend fun deleteCameraById(id: Long)

  @Query("DELETE FROM cameras")
  suspend fun clearAll()

  @Transaction
  suspend fun reorderByIds(orderedIds: List<Long>) {
    val existing = getAllCamerasOnce()
    if (existing.isEmpty()) return

    val byId = existing.associateBy { it.id }
    val updated = mutableListOf<CameraEntity>()
    var orderIndex = 0

    for (id in orderedIds) {
      val cam = byId[id] ?: continue
      if (cam.sortOrder != orderIndex) {
        updated.add(cam.copy(sortOrder = orderIndex))
      }
      orderIndex++
    }

    val seen = orderedIds.toSet()
    for (cam in existing) {
      if (cam.id !in seen) {
        if (cam.sortOrder != orderIndex) {
          updated.add(cam.copy(sortOrder = orderIndex))
        }
        orderIndex++
      }
    }

    if (updated.isNotEmpty()) {
      updateCameras(updated)
    }
  }
}
