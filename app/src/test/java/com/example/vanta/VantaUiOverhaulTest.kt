package com.example.vanta

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.VantaTheme
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.ExportFormat
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.StudioDifficultyMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.export.VantaGifExporter
import com.example.vanta.ui.components.ExportStudioPanel
import com.example.vanta.ui.components.TimelinePanel
import com.example.vanta.ui.screens.VantaHomeScreen
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class VantaGifExportUnitTest {

  @Test
  fun `estimated file size varies realistically between Video and GIF configs`() {
    val durationTicks = Timebase.secondsToTicks(12.0)
    val videoMb = VantaGifExporter.estimateOutputSizeMb(
      durationTicks,
      ExportConfig(format = ExportFormat.VIDEO, bitrateMbps = 10, fps = 60),
    )
    val highBitrateMb = VantaGifExporter.estimateOutputSizeMb(
      durationTicks,
      ExportConfig(format = ExportFormat.VIDEO, bitrateMbps = 50, fps = 60),
    )
    val gifMb = VantaGifExporter.estimateOutputSizeMb(
      durationTicks,
      ExportConfig(format = ExportFormat.GIF, fps = 15, width = 720, height = 1280),
    )
    assertTrue("High bitrate estimate should exceed 10 Mbps estimate", highBitrateMb > videoMb * 2.0)
    assertTrue("GIF estimate should be positive", gifMb > 0.4)
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaUiOverhaulComposeTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `gif89a exporter produces valid looping animated GIF bytes from bitmap frames`() {
    val frame1 = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
    val frame2 = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
    try {
      val bytes = VantaGifExporter.encodeBitmapsToGifBytes(listOf(frame1, frame2), delayCs = 8)
      assertTrue("GIF output must be non-empty", bytes.size > 800)
      val header = String(bytes.copyOfRange(0, 6), Charsets.US_ASCII)
      assertEquals("GIF89a", header)
      assertEquals(0x3B.toByte(), bytes.last())
    } finally {
      frame1.recycle()
      frame2.recycle()
    }
  }

  @Test
  fun `five-tab home screen navigates across Edit Templates AI Lab Library Me and switches difficulty modes`() {
    var selectedDifficulty by mutableStateOf(StudioDifficultyMode.NORMAL)
    var currentTheme by mutableStateOf(AppThemeMode.LIGHT)
    val snackbar = SnackbarHostState()

    composeTestRule.setContent {
      val state = VantaStudioUiState(
        isLoading = false,
        themeMode = currentTheme,
        difficultyMode = selectedDifficulty,
      )
      VantaTheme(themeMode = state.themeMode) {
        VantaHomeScreen(
          state = state,
          snackbarHostState = snackbar,
          onContinueActiveProject = {},
          onNewProject = {},
          onQuickImportMedia = {},
          onOpenProject = {},
          onDuplicateProject = {},
          onDeleteProject = {},
          onLaunchTool = {},
          onOpenRoadmap = {},
          onSelectThemeMode = { currentTheme = it },
          onSelectDifficultyMode = { selectedDifficulty = it },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_nav_edit").assertExists()
    composeTestRule.onNodeWithTag("home_nav_templates").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_nav_ai_lab").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_nav_library").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_nav_me").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("difficulty_mode_advanced").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(StudioDifficultyMode.ADVANCED, selectedDifficulty)

    composeTestRule.onNodeWithTag("me_theme_option_dark").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(AppThemeMode.DARK, currentTheme)
  }

  @Test
  fun `center-playhead timeline renders fixed center needle cover card transition badge and floating ai orb`() {
    val asset = MediaAsset(
      displayName = "clip.mp4",
      uriString = "file:///clip.mp4",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(5.0),
    )
    val clip1 = TimelineClip(
      mediaAssetId = asset.id,
      label = "Main Clip 1",
      trackType = TrackType.VIDEO,
      timelineStartTicks = 0L,
      sourceInTicks = 0L,
      sourceOutTicks = Timebase.secondsToTicks(2.5),
    )
    val clip2 = TimelineClip(
      mediaAssetId = asset.id,
      label = "Main Clip 2",
      trackType = TrackType.VIDEO,
      timelineStartTicks = Timebase.secondsToTicks(2.5),
      sourceInTicks = 0L,
      sourceOutTicks = Timebase.secondsToTicks(2.5),
    )
    val base = VantaProject.createNew("Center Playhead Test").copy(mediaPool = listOf(asset))
    val proj = base.copy(
      sequences = base.sequences.map { seq ->
        seq.copy(tracks = seq.tracks.map { t -> if (t.id == "v1") t.copy(clips = listOf(clip1, clip2)) else t })
      },
    )
    val state = VantaStudioUiState(
      isLoading = false,
      project = proj,
      selectedClipIds = setOf(clip1.id),
    )
    val liveFlow = MutableStateFlow(Timebase.secondsToTicks(1.5))

    composeTestRule.setContent {
      VantaTheme(themeMode = AppThemeMode.DARK) {
        Box(modifier = Modifier.fillMaxSize()) {
          TimelinePanel(
            state = state,
            livePlayheadFlow = liveFlow,
            onImportVisualMedia = {},
            onSeekTicks = {},
            onSelectClip = { _, _ -> },
            onMoveClip = { _, _, _ -> },
            onTrimClipIn = { _, _ -> },
            onTrimClipOut = { _, _ -> },
            onSplitAtPlayhead = {},
            onDeleteSelected = {},
            onDuplicateSelected = {},
            onToggleGroup = {},
            onNestSelected = {},
            onAddMarker = {},
            onToggleSnap = {},
            onZoom = {},
            onFitSequence = {},
            onAddTrack = {},
            onToggleTrackMute = {},
            onToggleTrackSolo = {},
            onToggleTrackLock = {},
            onToggleTrackVisibility = {},
            onAdjustTrackHeight = { _, _ -> },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("timeline_center_playhead").assertExists()
    composeTestRule.onNodeWithTag("timeline_add_text_lane").assertExists()
    composeTestRule.onNodeWithTag("timeline_ai_orb_button").assertExists()
    composeTestRule.onNodeWithTag("timeline_cover_button").assertExists()
    composeTestRule.onNodeWithTag("timeline_cut_transition_${clip2.id}").assertExists()
    composeTestRule.onNodeWithTag("timeline_inspector_pill").assertExists()
  }

  @Test
  fun `stepped export studio toggles video and gif formats and updates config state`() {
    var config by mutableStateOf(ExportConfig())
    composeTestRule.setContent {
      VantaTheme(themeMode = AppThemeMode.DARK) {
        ExportStudioPanel(
          state = VantaStudioUiState(isLoading = false, exportConfig = config),
          onUpdateConfig = { fn -> config = fn(config) },
          onStartExport = {},
          onCancelExport = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("export_tab_video").assertExists()
    composeTestRule.onNodeWithTag("export_estimated_size_text").performScrollTo().assertExists()

    composeTestRule.onNodeWithTag("export_tab_gif").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(ExportFormat.GIF, config.format)

    composeTestRule.onNodeWithTag("export_watermark_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(config.includeWatermark)
  }
}
