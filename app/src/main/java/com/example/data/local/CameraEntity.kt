package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cameras")
data class CameraEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val rtspUrl: String,
  val sortOrder: Int = 0,
  val enabled: Boolean = true,
  val useTcp: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
)
