package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [CameraEntity::class], version = 2, exportSchema = false)
abstract class MonitorDatabase : RoomDatabase() {

  abstract fun cameraDao(): CameraDao

  companion object {
    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE cameras ADD COLUMN subRtspUrl TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN onvifXAddr TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN onvifMediaXAddr TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN onvifPtzXAddr TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN onvifUsername TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN onvifPassword TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN onvifProfileToken TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE cameras ADD COLUMN ptzSupported INTEGER NOT NULL DEFAULT 0")
        }
      }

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
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { instance = it }
        }
    }
  }
}
