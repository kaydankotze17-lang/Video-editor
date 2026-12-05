package com.example.vanta

import com.example.vanta.core.model.AnimeAuraColor
import com.example.vanta.core.model.AnimeCaptionStyle
import com.example.vanta.core.model.AnimeParticleTheme
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.timeline.TimelineEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokAnimeEngineTest {

  private fun sampleProjectWithClip(): Pair<VantaProject, TimelineClip> {
    val asset = MediaAsset(
      id = "anime_asset_1",
      displayName = "GojoClip.mp4",
      uriString = "content://media/external/video/1",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
      width = 1920,
      height = 1080,
      frameRate = RationalRate.FPS_60,
    )
    val base = VantaProject.createNew("Anime Edit").copy(mediaPool = listOf(asset))
    val (proj, clip) = TimelineEngine.addAssetToTimeline(base, asset)
    return proj to clip!!
  }

  @Test
  fun all32PresetsAreValidAndEvaluateCleanly() {
    val catalogIds = VantaFxCatalog.allEffects.map { it.fxId }.toSet()
    val presets = TikTokAnimeEngine.stylePresets
    assertEquals(32, presets.size)
    assertEquals(32, presets.map { it.id }.toSet().size)

    val (_, clip) = sampleProjectWithClip()
    presets.forEach { p ->
      p.effectIds.forEach { fxId ->
        assertTrue("Unknown fxId $fxId in preset ${p.id}", fxId in catalogIds)
      }
      val styledClip = clip.copy(
        color = p.color,
        camera = p.camera,
        velocity = p.velocity,
        ripple = p.ripple,
        quality = p.quality,
        animeFx = p.animeFx,
      )
      listOf(0f, 0.25f, 0.75f, 1f).forEach { normT ->
        val frame = TikTokAnimeEngine.evaluateAnimeFrame(styledClip, normT)
        assertFalse(frame.scaleMult.isNaN())
        assertFalse(frame.rotationDeltaDeg.isNaN())
        assertFalse(frame.flashBoost.isNaN())
        assertFalse(frame.beatPulse.isNaN())
        assertTrue(frame.scaleMult in 0.5f..3.0f)
      }
    }
  }

  @Test
  fun introTransitionsBeatMarkersAndImpactFrameEvaluate() {
    val (_, baseClip) = sampleProjectWithClip()
    val whipClip = baseClip.copy(
      animeFx = AnimeStyleConfig(
        introTransition = AnimeTransitionStyle.WHIP_SPIN,
        impactInvert = 0.9f,
        beatPulseStrength = 0.85f,
        mirrorEdges = true,
        captionText = "DOMAIN EXPANSION",
        captionStyle = AnimeCaptionStyle.NEON_GLOW,
        captionBounce = true,
      ),
    )
    val beatTick = whipClip.timelineStartTicks + whipClip.timelineDurationTicks / 2L
    val markers = listOf(TimelineMarker(tick = beatTick, label = "Drop 1"))

    val startEval = TikTokAnimeEngine.evaluateAnimeFrame(whipClip, 0.02f, markers)
    assertTrue(startEval.rotationDeltaDeg > 50f)
    assertTrue(startEval.invertPulse > 0.5f)
    assertTrue(startEval.scaleMult >= 1.12f)

    val midEval = TikTokAnimeEngine.evaluateAnimeFrame(whipClip, 0.5f, markers)
    assertTrue(midEval.beatPulse > 0.5f)
    assertTrue(midEval.flashBoost > 0.1f)
  }

  @Test
  fun beatSyncImpactFrameAndTikTok9x16WorkEndToEnd() {
    val (proj, clip) = sampleProjectWithClip()

    val syncedProj = TikTokAnimeEngine.applyBeatSyncEdit(proj, clip.id, bpm = 140)
    assertTrue(syncedProj.activeSequence.markers.isNotEmpty())
    val syncedClip = syncedProj.activeSequence.tracks.flatMap { it.clips }.first { it.id == clip.id }
    assertEquals(VelocityPreset.PHONK_VELOCITY, syncedClip.velocity.preset)
    assertTrue(syncedClip.animeFx.beatPulseStrength >= 0.8f)

    val midTick = syncedClip.timelineStartTicks + syncedClip.timelineDurationTicks / 2L
    val impactProj = TikTokAnimeEngine.triggerImpactFrameAtTick(syncedProj, syncedClip.id, midTick)
    val videoClips = impactProj.activeSequence.tracks
      .filter { it.type == TrackType.VIDEO }
      .flatMap { it.clips }
      .sortedBy { it.timelineStartTicks }
    assertEquals(2, videoClips.size)
    assertTrue(videoClips[1].animeFx.impactInvert > 0.8f)
    assertTrue(videoClips[1].effects.any { it.fxId == "lit_white_flash" })

    val verticalProj = TikTokAnimeEngine.convertToTikTokVertical9x16(impactProj)
    assertEquals(1080, verticalProj.activeSequence.width)
    assertEquals(1920, verticalProj.activeSequence.height)
    assertEquals(60, verticalProj.activeSequence.frameRate.numerator)
  }

  @Test
  fun timelineEngineFoldsAnimeFrameIntoEvaluatedClipState() {
    val (proj, clip) = sampleProjectWithClip()
    val styled = TimelineEngine.updateClip(proj, clip.id) { c ->
      c.copy(
        animeFx = AnimeStyleConfig(
          activePresetId = "anm_berserk_manga",
          speedLines = 0.77f,
          letterboxRatio = 0.45f,
          vhsRetro = 0.35f,
          mangaInk = 0.8f,
          impactInvert = 0.88f,
          mirrorEdges = true,
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.82f,
          particleTheme = AnimeParticleTheme.SAKURA,
          particleDensity = 0.7f,
          introTransition = AnimeTransitionStyle.SHUTTER_SLICE,
          captionText = "THROUGHOUT HEAVEN & EARTH",
          captionStyle = AnimeCaptionStyle.MANGA_BOLD,
          captionPositionY = 0.16f,
          captionBounce = true,
          beatPulseStrength = 0.9f,
        ),
      )
    }

    val evaluated = TimelineEngine.evaluateActiveVisualClip(styled, clip.timelineStartTicks + 100_000L)
    assertNotNull(evaluated)
    val state = evaluated!!
    assertTrue(state.animeFrame.shutterSplit > 0f)
    assertTrue(state.transform.scale > 1.0f)
    assertTrue(state.color.contrast > 1.0f)
    assertTrue(state.color.saturation < 1.0f)
  }

  @Test
  fun githubUpdateCheckerParsesRepoUrlsAndBuildNumbers() {
    assertEquals(
      "octocat/vanta-editor",
      com.example.vanta.data.update.GitHubUpdateChecker.normalizeRepoSlug("https://github.com/octocat/vanta-editor.git"),
    )
    assertEquals(
      "user/vanta",
      com.example.vanta.data.update.GitHubUpdateChecker.normalizeRepoSlug("user/vanta/"),
    )
    assertEquals(
      42,
      com.example.vanta.data.update.GitHubUpdateChecker.parseBuildNumber("VANTA Build #42 (abc1234)", ""),
    )
    assertEquals(
      108,
      com.example.vanta.data.update.GitHubUpdateChecker.parseBuildNumber("Latest", "Automatic APK build #108 from main"),
    )
  }

  @Test
  fun githubUpdateCheckerParsesChangelogBulletsAndDefaults() {
    val parsed = com.example.vanta.data.update.GitHubUpdateChecker.parseReleaseNotesBullets(
      """
      # VANTA #45
      - Unified 1-Engine Studio
      * 60fps smooth playback
      • Fixed loading screen
      Built from commit abcdef1
      """.trimIndent(),
    )
    assertEquals(
      listOf("Unified 1-Engine Studio", "60fps smooth playback", "Fixed loading screen"),
      parsed,
    )
    assertTrue(com.example.vanta.data.update.GitHubUpdateChecker.defaultChangelogBullets().size >= 3)
  }
}
