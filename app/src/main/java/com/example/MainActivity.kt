package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.VantaTheme
import com.example.vanta.data.firebase.configureAppCheck
import com.example.vanta.ui.screens.VantaWorkspaceScreen
import com.example.vanta.ui.viewmodel.VantaStudioViewModel

class MainActivity : ComponentActivity() {

  private val studioViewModel: VantaStudioViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    runCatching { configureAppCheck(this, intent) }
    setContent {
      val uiState by studioViewModel.uiState.collectAsStateWithLifecycle()
      val isDark = when (uiState.themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
      }
      LaunchedEffect(isDark) {
        runCatching {
          enableEdgeToEdge(
            statusBarStyle = if (isDark) {
              SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
              SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
            navigationBarStyle = if (isDark) {
              SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
              SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            },
          )
        }
      }
      VantaTheme(themeMode = uiState.themeMode) {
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
