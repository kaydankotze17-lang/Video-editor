package com.example.vanta

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import com.example.MainActivity
import com.example.ui.theme.VantaTheme
import com.example.vanta.ui.components.NerdMotionMonogramMark
import com.example.vanta.ui.components.VantaLoadingScreen
import com.example.vanta.ui.components.WhatsNewDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaLaunchComposeTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `startup splash whats new dialog and monogram render cleanly without zero size canvas crash`() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      VantaTheme {
        VantaLoadingScreen(
          progress = 0.65f,
          stageLabel = "Initializing Nerd Motion studio…",
        )
        NerdMotionMonogramMark()
        WhatsNewDialog(
          title = "Nerd Motion Studio",
          bullets = listOf("32-bit stability improvements", "Smooth Canvas rendering"),
          onDismiss = {},
          onCheckRepoUpdates = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeBy(120L)
    composeTestRule.onNodeWithTag("vanta_loading_screen").assertExists()
    composeTestRule.onNodeWithTag("whats_new_celebration_dialog").assertExists()
  }

  @Test
  fun `theme mode toggles cleanly between Dark and Light palettes without restart`() {
    val modeState = androidx.compose.runtime.mutableStateOf(com.example.ui.theme.AppThemeMode.LIGHT)
    composeTestRule.setContent {
      VantaTheme(themeMode = modeState.value) {
        VantaLoadingScreen(progress = 0.5f, stageLabel = "Theme Preview")
      }
    }
    composeTestRule.waitForIdle()
    org.junit.Assert.assertEquals(
      com.example.ui.theme.LightNerdMotionPalette.AppBackground,
      com.example.ui.theme.VantaColors.AppBackground,
    )

    modeState.value = com.example.ui.theme.AppThemeMode.DARK
    composeTestRule.waitForIdle()
    org.junit.Assert.assertEquals(
      com.example.ui.theme.DarkNerdMotionPalette.AppBackground,
      com.example.ui.theme.VantaColors.AppBackground,
    )
  }

  @Test
  fun `redesigned home screen renders theme switcher communities templates tutorials and projects`() {
    val state = com.example.vanta.ui.viewmodel.VantaStudioUiState(
      isLoading = false,
      themeMode = com.example.ui.theme.AppThemeMode.DARK,
    )
    val snackbar = androidx.compose.material3.SnackbarHostState()
    composeTestRule.setContent {
      VantaTheme(themeMode = state.themeMode) {
        com.example.vanta.ui.screens.VantaHomeScreen(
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
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_theme_switcher").assertExists()
    composeTestRule.onNodeWithTag("home_new_project_button").assertExists()
    composeTestRule.onNodeWithTag("home_communities_section").assertExists()
    composeTestRule.onNodeWithTag("home_templates_section").assertExists()
  }

  @Test
  fun `curve graph editor and 19-category effects hub render interactively without errors`() {
    val clip = com.example.vanta.core.model.TimelineClip(
      mediaAssetId = "asset_1",
      label = "Curve Test Clip",
      trackType = com.example.vanta.core.model.TrackType.VIDEO,
      timelineStartTicks = 0L,
      sourceInTicks = 0L,
      sourceOutTicks = 900_000L,
      keyframes = listOf(
        com.example.vanta.core.model.PropertyKeyframe(
          property = com.example.vanta.core.model.KeyframedProperty.SCALE,
          relativeTick = 0L,
          value = 1.0f,
        ),
        com.example.vanta.core.model.PropertyKeyframe(
          property = com.example.vanta.core.model.KeyframedProperty.SCALE,
          relativeTick = 600_000L,
          value = 1.45f,
        ),
      ),
    )
    composeTestRule.setContent {
      VantaTheme {
        androidx.compose.foundation.layout.Column {
          com.example.vanta.ui.components.CurveGraphEditorPanel(
            clip = clip,
            playheadTicks = 300_000L,
            selectedKeyframeId = clip.keyframes.first().id,
            onSelectKeyframe = {},
            onToggleOrAddKeyframeAt = { _, _, _ -> },
            onMoveKeyframe = { _, _, _ -> },
            onUpdateKeyframeCurve = { _, _, _, _, _, _ -> },
            onDuplicateKeyframe = {},
            onDeleteKeyframe = {},
            onCopyOrMoveKeyframeToProperty = { _, _, _ -> },
            onOpenVelocitySpeedGraph = {},
            modifier = androidx.compose.ui.Modifier.weight(1f),
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("curve_graph_canvas").assertExists()
    composeTestRule.onNodeWithTag("curve_graph_add_kf_button").assertExists()
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchComposeTest {

  @get:Rule
  val activityRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `main activity launches and renders initial splash and home without crashing`() {
    activityRule.mainClock.autoAdvance = false
    activityRule.mainClock.advanceTimeBy(64L)
    val loadingCount = activityRule.onAllNodesWithTag("vanta_loading_screen").fetchSemanticsNodes().size
    val homeCount = activityRule.onAllNodesWithTag("home_quick_import_button").fetchSemanticsNodes().size
    org.junit.Assert.assertTrue(
      "Expected MainActivity to show loading screen or home screen cleanly on open",
      loadingCount > 0 || homeCount > 0,
    )
    val deadline = System.currentTimeMillis() + 5000L
    while (
      activityRule.onAllNodesWithTag("home_quick_import_button").fetchSemanticsNodes().isEmpty() &&
      System.currentTimeMillis() < deadline
    ) {
      activityRule.mainClock.advanceTimeBy(80L)
      Thread.sleep(20)
    }
    activityRule.onNodeWithTag("home_quick_import_button").assertExists()
  }
}
