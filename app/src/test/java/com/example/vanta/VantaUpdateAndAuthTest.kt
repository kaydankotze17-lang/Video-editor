package com.example.vanta

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.vanta.data.firebase.VantaAuthManager
import com.example.vanta.data.update.AppUpdateInfo
import com.example.vanta.data.update.GitHubUpdateChecker
import com.example.vanta.data.update.WhatsNewCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaUpdateAndAuthTest {

  @Test
  fun `auth web client resolver returns cleanly without compile time R dependency`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val clientId = VantaAuthManager.resolveDefaultWebClientId(context)
    // Present if google-services.json provides client_type 3, null if omitted in CI
    assertTrue(clientId == null || clientId.isNotBlank())
  }

  @Test
  fun `minimum build and force update tags parse accurately`() {
    assertEquals(
      24,
      GitHubUpdateChecker.parseMinSupportedBuildNumber("VANTA #42", "Upgrade required [MIN_BUILD: 24]"),
    )
    assertEquals(
      30,
      GitHubUpdateChecker.parseMinSupportedBuildNumber("Release", "Minimum required build: #30"),
    )
    assertTrue(
      GitHubUpdateChecker.hasForceUpdateTag("VANTA #45", "Critical playback fix [FORCE_UPDATE]"),
    )
    assertFalse(
      GitHubUpdateChecker.hasForceUpdateTag("VANTA #45", "Regular feature release"),
    )
  }

  @Test
  fun `version requirement locks out builds below minimum or force updated`() {
    val belowMin = GitHubUpdateChecker.evaluateVersionRequirement(
      currentBuildNumber = 12,
      latestBuildNumber = 25,
      explicitMinBuild = 20,
    )
    assertTrue(belowMin.isVersionTooOutdated)
    assertEquals(20, belowMin.effectiveMinBuildNumber)

    val meetsMin = GitHubUpdateChecker.evaluateVersionRequirement(
      currentBuildNumber = 20,
      latestBuildNumber = 25,
      explicitMinBuild = 20,
    )
    assertFalse(meetsMin.isVersionTooOutdated)

    val forced = GitHubUpdateChecker.evaluateVersionRequirement(
      currentBuildNumber = 24,
      latestBuildNumber = 25,
      forceUpdateFlag = true,
    )
    assertTrue(forced.isVersionTooOutdated)
    assertEquals(25, forced.effectiveMinBuildNumber)

    val tooFarBehind = GitHubUpdateChecker.evaluateVersionRequirement(
      currentBuildNumber = 5,
      latestBuildNumber = 30,
    )
    assertTrue(tooFarBehind.isVersionTooOutdated)
  }

  @Test
  fun `remote manifest json parses min build force update and highlights`() {
    val json = """
      {
        "minSupportedVersionCode": 18,
        "forceUpdate": true,
        "lockoutMessage": "Please update VANTA to build #18+ for new project format.",
        "whatsNewHighlights": [
          {
            "title": "60fps Smooth Timeline",
            "description": "Audio & video scrub with zero frame drops.",
            "category": "PERFORMANCE"
          },
          {
            "title": "New Anime Aura Shader",
            "description": "Cleaner bloom and edge ink outlines.",
            "category": "FX"
          }
        ]
      }
    """.trimIndent()
    val meta = GitHubUpdateChecker.parseRemoteManifestJson(json)
    assertEquals(18, meta.minSupportedBuildNumber)
    assertTrue(meta.forceUpdate)
    assertEquals("Please update VANTA to build #18+ for new project format.", meta.lockoutReason)
    assertEquals(2, meta.highlights.size)
    assertEquals(WhatsNewCategory.PERFORMANCE, meta.highlights[0].category)
    assertEquals(WhatsNewCategory.FX, meta.highlights[1].category)
  }

  @Test
  fun `offline lockout cache blocks outdated build and clears once updated`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val checker = GitHubUpdateChecker(context)
    checker.clearCachedLockout()

    val blockedInfo = AppUpdateInfo(
      repoSlug = "octocat/vanta",
      currentBuildNumber = 1,
      latestBuildNumber = 50,
      minSupportedBuildNumber = 40,
      releaseTitle = "VANTA #50",
      releaseNotes = "Major upgrade",
      changelogBullets = listOf("Smooth 60fps audio & video timeline"),
      downloadUrl = "https://github.com/octocat/vanta/releases/latest",
      isUpdateAvailable = true,
      isVersionTooOutdated = true,
      lockoutReason = "Build #1 is below minimum #40",
    )
    checker.cacheLockoutIfNeeded(blockedInfo)

    // Still locked out when currentBuild is 1 (< 40)
    val cachedWhileOld = checker.getCachedLockoutInfoIfOutdated(currentBuild = 1)
    assertNotNull(cachedWhileOld)
    assertTrue(cachedWhileOld!!.isVersionTooOutdated)
    assertEquals(40, cachedWhileOld.minSupportedBuildNumber)

    // Automatically unlocks once installed build reaches 40+
    val clearedAfterUpgrade = checker.getCachedLockoutInfoIfOutdated(currentBuild = 40)
    assertNull(clearedAfterUpgrade)
  }

  @Test
  fun `update popup prompt dismissal respects build number`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val checker = GitHubUpdateChecker(context)
    val newerBuild = checker.currentVersionCode() + 5
    val evenNewerBuild = newerBuild + 1

    assertTrue(checker.shouldPromptForUpdateBuild(newerBuild))
    checker.dismissUpdatePromptForBuild(newerBuild)
    assertFalse(checker.shouldPromptForUpdateBuild(newerBuild))
    assertTrue(checker.shouldPromptForUpdateBuild(evenNewerBuild))
  }

  @Test
  fun `whats new highlights classify bullets cleanly`() {
    val highlights = GitHubUpdateChecker.parseWhatsNewHighlights(
      listOf(
        "60fps Smooth Playback: Decoupled audio & video render loop",
        "Anime FX Studio: 32 anime presets and cel-shading",
        "Auto Beat Engine: Snap cuts to musical downbeats",
      ),
    )
    assertEquals(3, highlights.size)
    assertEquals(WhatsNewCategory.PERFORMANCE, highlights[0].category)
    assertEquals(WhatsNewCategory.FX, highlights[1].category)
    assertEquals(WhatsNewCategory.ENGINE, highlights[2].category)
  }
}
