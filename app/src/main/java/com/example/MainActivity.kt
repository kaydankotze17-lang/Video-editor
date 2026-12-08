package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.theme.VantaTheme
import com.example.vanta.data.firebase.configureAppCheck
import com.example.vanta.ui.screens.VantaWorkspaceScreen
import com.example.vanta.ui.viewmodel.VantaStudioViewModel

class MainActivity : ComponentActivity() {

  private val studioViewModel: VantaStudioViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    runCatching { configureAppCheck(this, intent) }
    runCatching {
      enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      )
    }
    setContent {
      VantaTheme {
        VantaWorkspaceScreen(viewModel = studioViewModel)
      }
    }
  }

  override fun onPause() {
    runCatching {
      studioViewModel.pausePlayback()
      studioViewModel.flushAutosaveSync()
    }
    super.onPause()
  }
}
