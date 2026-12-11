package com.example.floating

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Rational
import com.example.data.local.CameraEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FloatingWindowRuntimeState(
  val isRunning: Boolean = false,
  val cameraId: Long? = null,
  val cameraName: String = "",
)

object FloatingWindowStatus {
  private val _state = MutableStateFlow(FloatingWindowRuntimeState())
  val state: StateFlow<FloatingWindowRuntimeState> = _state.asStateFlow()

  fun update(isRunning: Boolean, cameraId: Long? = null, cameraName: String = "") {
    _state.value =
      FloatingWindowRuntimeState(
        isRunning = isRunning,
        cameraId = if (isRunning) cameraId else null,
        cameraName = if (isRunning) cameraName else "",
      )
  }
}

object FloatingWindowHelper {
  const val EXTRA_FOCUS_CAMERA_ID = "extra_focus_camera_id"

  fun canDrawOverlays(context: Context): Boolean {
    return Settings.canDrawOverlays(context)
  }

  fun createOverlayPermissionIntent(context: Context): Intent {
    val overlayIntent =
      Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:${context.packageName}"),
        )
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    return if (overlayIntent.resolveActivity(context.packageManager) != null) {
      overlayIntent
    } else {
      Intent(
          Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
          Uri.parse("package:${context.packageName}"),
        )
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }

  fun startFloatingCamera(context: Context, camera: CameraEntity) {
    val intent =
      Intent(context, FloatingCameraService::class.java).apply {
        action = FloatingCameraService.ACTION_START
        putExtra(FloatingCameraService.EXTRA_CAMERA_ID, camera.id)
      }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      context.startForegroundService(intent)
    } else {
      context.startService(intent)
    }
  }

  fun stopFloatingCamera(context: Context) {
    val intent =
      Intent(context, FloatingCameraService::class.java).apply {
        action = FloatingCameraService.ACTION_STOP
      }
    runCatching { context.stopService(intent) }
    FloatingWindowStatus.update(isRunning = false)
  }

  fun isPictureInPictureSupported(context: Context): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
  }

  fun enterPictureInPicture(activity: Activity): Boolean {
    if (!isPictureInPictureSupported(activity)) return false
    return runCatching {
        val params = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
        activity.enterPictureInPictureMode(params)
      }
      .getOrDefault(false)
  }
}
