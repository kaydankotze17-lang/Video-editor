package com.example.vanta

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.VantaTheme
import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.BeatSuggestionType
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.CharacterImpactTransitionConfig
import com.example.vanta.core.model.MaskKeyframe
import com.example.vanta.core.model.MaskPoint2D
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MaskShapeMode
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.media.ClipsStudioCategory
import com.example.vanta.data.media.VantaClipsStudioCatalog
import com.example.vanta.data.project.VantaProjectSerializer
import com.example.vanta.engine.audio.AudioStudioFilter
import com.example.vanta.engine.audio.VantaAudioStudioEngine
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.MaskEvaluator
import com.example.vanta.engine.fx.OverlayLibraryCategory
import com.example.vanta.engine.fx.VantaFxStackEvaluator
import com.example.vanta.engine.fx.VantaOverlayLibraryCatalog
import com.example.vanta.engine.timeline.VantaAudioBeatAnalyzer
import com.example.vanta.ui.components.CameraRigPanel
import com.example.vanta.ui.components.CharacterImpactTransitionCard
import com.example.vanta.ui.components.ClipsStudioBrowserPanel
import com.example.vanta.ui.components.MaskAndBgInspectorPanel
import com.example.vanta.ui.components.OverlayLibrarySheetPanel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

class Phase5EnginesUnitTest {

  @Test
  fun `mask evaluator supports 5 shape modes, keyframes, expansion, tracking, and character impact`() {
    MaskShapeMode.entries.forEach { mode ->
      val pts = MaskEvaluator.defaultPointsForShape(mode)
      assertTrue("Mode $mode should produce >= 4 points", pts.size >= 4)
    }

    val kf0 = MaskKeyframe(
      relativeTick = 0L,
      points = listOf(MaskPoint2D(0.2f, 0.2f), MaskPoint2D(0.4f, 0.2f), MaskPoint2D(0.4f, 0.4f), MaskPoint2D(0.2f, 0.4f)),
      expansion = 0f,
      feather = 0.05f,
    )
    val kf1 = MaskKeyframe(
      relativeTick = 1_000_000L,
      points = listOf(MaskPoint2D(0.4f, 0.4f), MaskPoint2D(0.6f, 0.4f), MaskPoint2D(0.6f, 0.6f), MaskPoint2D(0.4f, 0.6f)),
      expansion = 0.2f,
      feather = 0.15f,
    )
    val cfg = MaskPolygonConfig(
      enabled = true,
      shapeMode = MaskShapeMode.PEN_BEZIER,
      keyframes = listOf(kf0, kf1),
      backgroundRemovalEnabled = true,
      backgroundSoftness = 0.4f,
    )
    val mid = MaskEvaluator.evaluateMask(cfg, 500_000L)
    assertTrue(mid.enabled)
    assertTrue(mid.centerX in 0.35f..0.45f)
    assertEquals(0.10f, mid.expansion, 0.01f)
    assertTrue(mid.feather >= 0.2f)

    val tracked = MaskEvaluator.generateOfflineMotionTrackedKeyframes(cfg, 2_000_000L, sampleCount = 5)
    assertEquals(5, tracked.size)
    assertNotEquals(tracked.first().points, tracked[2].points)

    val impact = CharacterImpactTransitionConfig(
      enabled = true,
      presetName = "Anime Hero Slam",
      durationMs = 500L,
      strength = 0.9f,
      scaleBoost = 0.4f,
      shockwave = 0.7f,
      flash = 0.8f,
    )
    val tEarly = MaskEvaluator.evaluateCharacterImpact(impact, 50_000L, 2_000_000L)
    val tLate = MaskEvaluator.evaluateCharacterImpact(impact, 600_000L, 2_000_000L)
    assertTrue(tEarly.isActive)
    assertTrue(tEarly.scaleMult > 1.0f)
    assertTrue(tEarly.shockwave > 0f || tEarly.flash > 0f)
    assertFalse(tLate.isActive)
  }

  @Test
  fun `overlay library covers all 14 categories and feeds fx stack evaluation`() {
    assertEquals(14, OverlayLibraryCategory.entries.size)
    OverlayLibraryCategory.entries.forEach { cat ->
      val hits = VantaOverlayLibraryCatalog.search("", cat)
      assertTrue("Overlay category ${cat.label} should have presets", hits.isNotEmpty())
    }
    assertTrue(VantaOverlayLibraryCatalog.search("smoke").any { it.category == OverlayLibraryCategory.SMOKE })
    assertTrue(VantaOverlayLibraryCatalog.search("lightning").any { it.category == OverlayLibraryCategory.LIGHTNING })

    val overlayClip = TimelineClip(
      mediaAssetId = "ov_smoke_plume",
      label = "Atmospheric Smoke Plume",
      trackType = TrackType.VIDEO,
      timelineStartTicks = 0L,
      sourceInTicks = 0L,
      sourceOutTicks = 2_000_000L,
      overlayPresetId = "ov_smoke_plume",
      overlayTintArgb = 0xFFD6E0EBL,
    )
    val eval = VantaFxStackEvaluator.evaluate(overlayClip, 0.5f)
    assertTrue(eval.smokeFog > 0f)
  }

  @Test
  fun `audio studio offline DSP filters and WAV header roundtrip modify signal deterministically`() {
    val sr = 44_100
    val signal = FloatArray(sr / 2) { i ->
      (sin(2.0 * Math.PI * 440.0 * i / sr) * 0.45).toFloat()
    }
    AudioStudioFilter.entries.filter { it != AudioStudioFilter.NONE }.forEach { filter ->
      val out = VantaAudioStudioEngine.applyDspFilter(signal, sr, filter, strength = 0.8f)
      assertEquals(signal.size, out.size)
      val diff = signal.indices.maxOf { idx -> abs(signal[idx] - out[idx]) }
      assertTrue("DSP filter ${filter.label} should alter PCM samples", diff > 0.01f)
    }

    val tmp = File.createTempFile("nm_dsp_test", ".wav")
    try {
      VantaAudioStudioEngine.writeMonoWavFile(tmp, sr, signal)
      assertTrue(tmp.length() > 44L)
      assertEquals(sr, VantaAudioStudioEngine.readWavSampleRate(tmp))
      val decoded = VantaAudioStudioEngine.readWavMonoSamples(tmp)
      assertEquals(signal.size, decoded.size)
      assertEquals(signal[100], decoded[100], 0.002f)
    } finally {
      tmp.delete()
    }
  }

  @Test
  fun `beat analyzer detects transients into non-destructive optional typed suggestions`() {
    val envelope = List(64) { idx -> if (idx % 8 == 0) 0.96f else 0.14f }
    val (grid, suggestions) = VantaAudioBeatAnalyzer.analyzeEnvelopeToBeats(
      peaks = envelope,
      durationTicks = Timebase.secondsToTicks(8.0),
      cadence = BeatCutCadence.QUARTER_BEAT,
      intensityThreshold = 0.45f,
    )
    assertTrue(grid.events.isNotEmpty())
    assertTrue(suggestions.isNotEmpty())
    assertTrue("Beat suggestions must be optional (unchecked) by default", suggestions.none { it.isAccepted })
    assertEquals(5, BeatSuggestionType.entries.size)
  }

  @Test
  fun `camera engine isolates 2_5d depth parallax from full 3d geometry controls`() {
    val depthOnly = CameraRigSettings(depthParallaxEnabled = true, depthParallaxStrength = 0.8f, geometry3dEnabled = false)
    val geomOnly = CameraRigSettings(depthParallaxEnabled = false, geometry3dEnabled = true, yawYDeg = 22f, posZ = 0.4f)
    val base = CameraRigSettings(depthParallaxEnabled = false, geometry3dEnabled = false)

    val evalDepth = CameraEngine.evaluate(depthOnly, 0.5f)
    val evalGeom = CameraEngine.evaluate(geomOnly, 0.5f)
    val evalBase = CameraEngine.evaluate(base, 0.5f)

    assertTrue(abs(evalDepth.translateX - evalBase.translateX) > 1f)
    assertTrue(abs(evalGeom.yawYDeg - evalBase.yawYDeg) > 5f)
  }

}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5StudioComposeRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `project serializer roundtrips masks keyframes, character impact, overlay fields, and 2_5d vs 3d camera`() {
    val asset = MediaAsset(
      displayName = "sample.mp4",
      uriString = "file:///sample.mp4",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
    )
    val clip = TimelineClip(
      mediaAssetId = asset.id,
      label = "Hero Edit",
      trackType = TrackType.VIDEO,
      timelineStartTicks = 0L,
      sourceInTicks = 0L,
      sourceOutTicks = Timebase.secondsToTicks(3.0),
      maskPolygon = MaskPolygonConfig(
        enabled = true,
        shapeMode = MaskShapeMode.FREEHAND,
        backgroundRemovalEnabled = true,
        keyframes = listOf(MaskKeyframe(relativeTick = 100_000L, points = MaskEvaluator.defaultPointsForShape(MaskShapeMode.FREEHAND))),
      ),
      characterImpact = CharacterImpactTransitionConfig(enabled = true, presetName = "Phonk Zoom Snap", shockwave = 0.85f),
      overlayPresetId = "ov_sparks_shower",
      overlayTintArgb = 0xFFFACC15L,
      camera = CameraRigSettings(depthParallaxEnabled = true, depthParallaxStrength = 0.65f, geometry3dEnabled = true),
    )
    val baseProj = VantaProject.createNew("Phase5 Roundtrip").copy(mediaPool = listOf(asset))
    val proj = baseProj.copy(
      sequences = baseProj.sequences.map { seq ->
        seq.copy(
          tracks = seq.tracks.mapIndexed { idx, t -> if (idx == 0) t.copy(clips = listOf(clip)) else t },
        )
      },
    )

    val json = VantaProjectSerializer.toJsonString(proj)
    val restored = VantaProjectSerializer.fromJsonString(json)
    val restoredClip = restored.activeSequence.tracks.first().clips.first()

    assertTrue(restoredClip.maskPolygon.enabled)
    assertEquals(MaskShapeMode.FREEHAND, restoredClip.maskPolygon.shapeMode)
    assertEquals(1, restoredClip.maskPolygon.keyframes.size)
    assertTrue(restoredClip.maskPolygon.backgroundRemovalEnabled)
    assertTrue(restoredClip.characterImpact.enabled)
    assertEquals("Phonk Zoom Snap", restoredClip.characterImpact.presetName)
    assertEquals("ov_sparks_shower", restoredClip.overlayPresetId)
    assertEquals(0xFFFACC15L, restoredClip.overlayTintArgb)
    assertTrue(restoredClip.camera.depthParallaxEnabled)
    assertTrue(restoredClip.camera.geometry3dEnabled)
  }

  @Test
  fun `clips studio browser filters categories, favorites, and materializes CC0 PNG plate`() {
    runBlocking {
      val context = ApplicationProvider.getApplicationContext<Context>()
      val first = VantaClipsStudioCatalog.items.first()
      val filtered = VantaClipsStudioCatalog.search("tokyo", ClipsStudioCategory.CYBERPUNK, favoritesOnly = true, favorites = setOf(first.id))
      assertEquals(1, filtered.size)

      val materialized = VantaClipsStudioCatalog.materializeStockAsset(context, first)
      assertEquals(MediaType.IMAGE, materialized.type)
      val file = File(android.net.Uri.parse(materialized.uriString).path!!)
      assertTrue(file.exists() && file.length() > 100L)
      file.delete()
    }
  }

  @Test
  fun `masking, character impact, overlays, clips browser, and separated 2_5d 3d panels render across themes`() {
    val clip = TimelineClip(
      mediaAssetId = "clip_1",
      label = "Hero Layer",
      trackType = TrackType.VIDEO,
      timelineStartTicks = 0L,
      sourceInTicks = 0L,
      sourceOutTicks = 1_000_000L,
    )
    composeTestRule.setContent {
      VantaTheme(themeMode = AppThemeMode.LIGHT) {
        Column(modifier = Modifier.fillMaxSize()) {
          MaskAndBgInspectorPanel(
            clip = clip,
            onUpdateMask = {},
            onAddMaskKeyframe = {},
            onClearMaskKeyframes = {},
            onTrackMaskMotion = {},
          )
          CharacterImpactTransitionCard(
            clip = clip,
            onApplyPreset = {},
            onUpdateImpact = {},
          )
          CameraRigPanel(
            clip = clip,
            onApplyPreset = {},
            onUpdateRig = {},
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mask_enable_switch").assertExists()
    composeTestRule.onNodeWithTag("bg_removal_switch").assertExists()
    composeTestRule.onNodeWithTag("character_impact_switch").assertExists()
    composeTestRule.onNodeWithTag("camera_25d_parallax_card").assertExists()
    composeTestRule.onNodeWithTag("camera_3d_geometry_card").assertExists()
  }

  @Test
  fun `overlay library and clips studio panels render interactively in dark theme`() {
    composeTestRule.setContent {
      VantaTheme(themeMode = AppThemeMode.DARK) {
        Column(modifier = Modifier.fillMaxSize()) {
          OverlayLibrarySheetPanel(
            selectedClip = null,
            onAddOverlayClip = {},
            onUpdateOverlayStyle = { _, _ -> },
            modifier = Modifier.weight(1f),
          )
          ClipsStudioBrowserPanel(
            favoriteStockIds = emptySet(),
            onToggleFavoriteStock = {},
            onAddStockClip = {},
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("overlay_search_input").assertExists()
    composeTestRule.onNodeWithTag("clips_studio_search_input").assertExists()
    composeTestRule.onNodeWithTag("clips_studio_fav_filter").assertExists()
  }
}
