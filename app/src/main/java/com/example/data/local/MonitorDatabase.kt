package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [CameraEntity::class], version = 1, exportSchema = false)
abstract class MonitorDatabase : RoomDatabase() {

  abstract fun cameraDao(): CameraDao

  companion object {
    @Volatile private var instance: MonitorDatabase? = null

    fun getInstance(context: Context): MonitorDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                MonitorDatabase::class.java,
                "lan_camera_monitor.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
