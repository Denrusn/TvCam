package com.example

import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import com.example.floating.FloatingWindowHelper
import com.example.ui.MonitorViewModel
import com.example.ui.screens.MonitorHomeScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

  private var isInPipMode by mutableStateOf(false)
  private lateinit var monitorViewModel: MonitorViewModel

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    monitorViewModel = ViewModelProvider(this)[MonitorViewModel::class.java]
    handleFocusIntent(intent)

    setContent {
      MyApplicationTheme {
        MonitorHomeScreen(
          viewModel = monitorViewModel,
          isInPipMode = isInPipMode,
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleFocusIntent(intent)
  }

  override fun onPictureInPictureModeChanged(
    isInPictureInPictureMode: Boolean,
    newConfig: Configuration,
  ) {
    super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
    isInPipMode = isInPictureInPictureMode
  }

  private fun handleFocusIntent(intent: Intent?) {
    val focusId =
      intent?.getLongExtra(FloatingWindowHelper.EXTRA_FOCUS_CAMERA_ID, -1L)?.takeIf { it > 0L }
    if (focusId != null) {
      monitorViewModel.setFocusedCamera(focusId)
    }
  }
}
