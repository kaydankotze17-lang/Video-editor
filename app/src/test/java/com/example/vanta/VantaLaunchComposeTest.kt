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
