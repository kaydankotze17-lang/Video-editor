package com.example.vanta

import android.graphics.Color
import com.example.vanta.core.model.AnimeStudioExtConfig
import com.example.vanta.core.model.AudioProExtConfig
import com.example.vanta.core.model.BatchClipEditSpec
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.ColorFinishingExtConfig
import com.example.vanta.core.model.ColorScopeMode
import com.example.vanta.core.model.CutOverhangMode
import com.example.vanta.core.model.FilmStockPreset
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.KineticTypographyTemplate
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.PhysicsPreset
import com.example.vanta.core.model.PhysicsSimConfig
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.TypographySuiteConfig
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VisualCompositionExtConfig
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.VantaProjectSerializer
import com.example.vanta.engine.ai.NerdMotionAiToolsService
import com.example.vanta.engine.audio.AudioProExtEngine
import com.example.vanta.engine.exclusives.CreatorHealthSandboxEngine
import com.example.vanta.engine.fx.ColorScopesEngine
import com.example.vanta.engine.fx.VisualCompositionEngine
import com.example.vanta.engine.workflow.WorkflowProEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NerdMotionExpansionTest {

  private fun sampleAsset(id: String, name: String, uri: String = "content://media/$id"): MediaAsset =
    MediaAsset(
      id = id,
      displayName = name,
      uriString = uri,
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
      width = 1920,
      height = 1080,
      hasAudio = true,
      fileSizeBytes = 2_500_000L,
      waveformPeaks = List(32) { i -> 0.2f + (i % 5) * 0.15f },
    )

  private fun sampleClip(id: String, assetId: String, label: String, startSec: Double = 0.0): TimelineClip =
    TimelineClip(
      id = id,
      mediaAssetId = assetId,
      label = label,
      trackType = TrackType.VIDEO,
      timelineStartTicks = Timebase.secondsToTicks(startSec),
      sourceInTicks = 0L,
      sourceOutTicks = Timebase.secondsToTicks(2.0),
    )

  private fun buildProjectWithClips(vararg clips: TimelineClip, assets: List<MediaAsset>): VantaProject {
    val base = VantaProject.createNew("Nerd Motion Suite Test")
    return base.copy(mediaPool = assets).updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { t ->
          if (t.id == "v1") t.copy(clips = clips.toList()) else t
        },
      )
    }
  }

  @Test
  fun `workflow multi-cam sync, J-L cut, clip replace and batch edit behave deterministically`() {
    val a1 = sampleAsset("a1", "CamA.mp4")
    val a2 = sampleAsset("a2", "CamB.mp4")
    val c1 = sampleClip("c1", "a1", "CamA", 0.0).copy(
      sourceInTicks = Timebase.secondsToTicks(1.0),
      sourceOutTicks = Timebase.secondsToTicks(3.0),
      keyframes = listOf(PropertyKeyframe(property = KeyframedProperty.SCALE, relativeTick = 0L, value = 1.15f)),
    )
    val c2 = sampleClip("c2", "a2", "CamB", 1.5)
    val proj = buildProjectWithClips(c1, c2, assets = listOf(a1, a2))

    // 1. Multi-cam sync
    val (synced, group) = WorkflowProEngine.syncMultiCamClips(proj, setOf("c1", "c2"))
    assertNotNull(group)
    assertEquals(2, group!!.clipIds.size)

    // 2. J-Cut overhang creates audio overhang on A1
    val withJl = WorkflowProEngine.applyJlCut(synced, "c1", CutOverhangMode.J_CUT, leadMs = 500L, trailMs = 0L)
    val audioClips = withJl.activeSequence.tracks.first { it.id == "a1" }.clips
    assertTrue(audioClips.isNotEmpty())
    assertEquals(CutOverhangMode.J_CUT, audioClips.first().jlCut.mode)

    // 7. Property-preserving replace preserves keyframes
    val replaced = WorkflowProEngine.replaceClipMediaPreservingProperties(withJl, "c1", a2)
    val updatedC1 = replaced.activeSequence.tracks.flatMap { it.clips }.first { it.id == "c1" }
    assertEquals("a2", updatedC1.mediaAssetId)
    assertEquals(1, updatedC1.keyframes.size)

    // 8. Batch edit updates both clips
    val (batched, count) = WorkflowProEngine.applyBatchEdit(
      replaced,
      setOf("c1", "c2"),
      BatchClipEditSpec(speedMultiplier = 1.25f, contrastMultiplier = 1.1f),
    )
    assertEquals(2, count)
    val batchedC2 = batched.activeSequence.tracks.flatMap { it.clips }.first { it.id == "c2" }
    assertEquals(1.25f, batchedC2.speed, 0.01f)
  }

  @Test
  fun `radix-2 FFT spectrum, phase correlation and LUFS loudness matching compute real DSP metrics`() {
    val samples = FloatArray(512) { i -> sin(2.0 * PI * 440.0 * i / 48000.0).toFloat() * 0.8f }
    val spectrum = AudioProExtEngine.compute24BandSpectrum(samples, AudioProExtConfig(eqMidDb = 3f))
    assertEquals(24, spectrum.size)
    assertTrue(spectrum.any { it > 0.1f })

    val mono = FloatArray(128) { 0.5f }
    val corr = AudioProExtEngine.computePhaseCorrelation(mono, mono, width = 1.0f)
    assertTrue(corr > 0.99f)

    val (lufs, delta) = AudioProExtEngine.estimateLufsAndMatchGain(listOf(0.25f, 0.3f, 0.2f), -14f)
    assertTrue(lufs < -5f)
    assertTrue(delta > -18f && delta < 12f)
  }

  @Test
  fun `color scopes engine computes bounded histogram, waveform, vectorscope and film stock`() {
    val w = 32
    val h = 16
    val pixels = IntArray(w * h) { idx ->
      val v = ((idx * 255) / (w * h)).coerceIn(20, 230)
      Color.rgb(v, (v * 0.8f).toInt(), (v * 0.6f).toInt())
    }
    val scopes = ColorScopesEngine.analyzeRgbPixels(
      pixels,
      w,
      h,
      ColorFinishingExtConfig(scopeMode = ColorScopeMode.VECTORSCOPE, skinToneLineEnabled = true),
    )
    assertEquals(48, scopes.lumaHistogram.size)
    assertEquals(48, scopes.waveformColumns.size)
    assertTrue(scopes.vectorPoints.isNotEmpty())
    assertTrue(scopes.skinLineAlignmentScore in 30..100)

    val graded = ColorScopesEngine.applyFilmStockPreset(
      com.example.vanta.core.model.ColorAdjustments(exposure = 2.0f),
      FilmStockPreset.KODAK_2383,
      broadcastSafe = true,
    )
    assertEquals("Kodak 2383 Print", graded.presetName)
    assertTrue(graded.exposure <= 1.1f)
  }

  @Test
  fun `physics simulation stays bounded and typography subtitle generator splits cues cleanly`() {
    val clip = sampleClip("c1", "a1", "Anime Scene").copy(
      physics = PhysicsSimConfig(
        preset = PhysicsPreset.ELASTIC_SNAP,
        rigidBodyEnabled = true,
        springEnabled = true,
        particleCollisionEnabled = true,
        particleCount = 99, // Verify engine caps <= 24
        fractureEnabled = true,
      ),
      typography = TypographySuiteConfig(
        enabled = true,
        template = KineticTypographyTemplate.PUNCH_BOUNCE,
        wordHighlightEnabled = true,
      ),
    )
    val cues = VisualCompositionEngine.generateAutoSubtitles(clip, "One two three four five six seven eight")
    assertEquals(2, cues.size)

    val evaluated = VisualCompositionEngine.evaluateFrame(clip.copy(typography = clip.typography.copy(cues = cues)), 400_000L)
    assertTrue(evaluated.physics.particles.size <= 24)
    assertTrue(evaluated.physics.scaleX in 0.4f..2.2f)
    assertTrue(evaluated.typography.words.isNotEmpty())
  }

  @Test
  fun `health report, unused purge, macro automation, sandbox branch and v2 JSON round-trip preserve all fields`() {
    val used = sampleAsset("used", "Used.mp4")
    val unused = sampleAsset("unused", "Unused.mp4")
    val dup = sampleAsset("dup", "Duplicate.mp4", uri = used.uriString)
    val clip = sampleClip("c1", "used", "Hero Shot").copy(
      clipNote = "Sakuga drop on kick",
      visualComp = VisualCompositionExtConfig(ssrEnabled = true, godRaysEnabled = true, filmGateWeaveEnabled = true),
      animeExt = AnimeStudioExtConfig(celShadingEnabled = true, characterOutlineEnabled = true),
      colorExt = ColorFinishingExtConfig(scopeMode = ColorScopeMode.WAVEFORM, broadcastSafeRec709 = true),
    )
    val proj = buildProjectWithClips(clip, assets = listOf(used, unused, dup))

    // Health report catches unused + duplicate
    val health = CreatorHealthSandboxEngine.analyzeProjectHealth(proj)
    assertTrue("unused" in health.unusedMediaIds)
    assertEquals(1, health.duplicateMediaGroups.size)

    // AI deterministic audit flags techniques
    val aiAudit = NerdMotionAiToolsService.computeDeterministicAudit(proj)
    assertTrue("Anime Sakuga / Impact" in aiAudit.detectedTechniques)

    // Sandbox branch roundtrip
    val branch = CreatorHealthSandboxEngine.createSandboxBranch(proj, "Test Alt Cut")
    val projWithBranch = proj.copy(sandboxBranches = listOf(branch))
    val json = VantaProjectSerializer.toJsonString(projWithBranch, pretty = false)
    val decoded = VantaProjectSerializer.fromJsonString(json)

    assertEquals(2, decoded.schemaVersion)
    val decodedClip = decoded.activeSequence.tracks.flatMap { it.clips }.first { it.id == "c1" }
    assertEquals("Sakuga drop on kick", decodedClip.clipNote)
    assertTrue(decodedClip.visualComp.ssrEnabled)
    assertTrue(decodedClip.animeExt.celShadingEnabled)
    assertEquals(ColorScopeMode.WAVEFORM, decodedClip.colorExt.scopeMode)
    assertEquals(1, decoded.sandboxBranches.size)
  }

  @Test
  fun `export pipeline detects nerd motion visual comp, anime, color and physics configs`() {
    val emptyGraph = com.example.vanta.core.model.NodeCompositorGraph(nodes = emptyList(), connections = emptyList())
    val base = sampleClip("c1", "a1", "Plain").copy(nodeGraph = emptyGraph)
    assertTrue(!com.example.vanta.engine.gl.VantaMedia3EffectPipeline.hasDynamicTransform(base))
    assertTrue(com.example.vanta.engine.gl.VantaGlFrameEffect(base).isNoOp(1920, 1080))

    val animated = base.copy(visualComp = VisualCompositionExtConfig(filmGateWeaveEnabled = true))
    assertTrue(com.example.vanta.engine.gl.VantaMedia3EffectPipeline.hasDynamicTransform(animated))

    val stylized = base.copy(
      animeExt = AnimeStudioExtConfig(celShadingEnabled = true),
      colorExt = ColorFinishingExtConfig(filmGrainIntensity = 0.25f, broadcastSafeRec709 = true),
    )
    assertTrue(!com.example.vanta.engine.gl.VantaGlFrameEffect(stylized).isNoOp(1920, 1080))
  }

  @Test
  fun `workspace session save and restore round-trip persists playhead, tab and zoom`() {
    val ctx = org.robolectric.RuntimeEnvironment.getApplication()
    CreatorHealthSandboxEngine.saveWorkspaceSession(
      context = ctx,
      projectId = "proj_roundtrip_1",
      playheadTicks = 1_250_000L,
      activeProTabName = "CREATOR_LAB",
      pixelsPerSecond = 142.5f,
    )
    val restored = CreatorHealthSandboxEngine.restoreWorkspaceSession(ctx, "proj_roundtrip_1")
    assertNotNull(restored)
    assertEquals(1_250_000L, restored!!.first)
    assertEquals("CREATOR_LAB", restored.second)
    assertEquals(142.5f, restored.third, 0.01f)
  }

  @Test
  fun `4x4 mesh warp lattice deformation propagates into composition frame evaluation`() {
    val grid = List(16) { 0.24f }
    val clip = sampleClip("c1", "a1", "Warp Shot").copy(
      physics = PhysicsSimConfig(meshWarpEnabled = true, meshWarpOffsetNorm = grid),
    )
    val eval = VisualCompositionEngine.evaluateFrame(clip, 250_000L)
    assertEquals(0.24f, eval.physics.meshWarpMeanDisp, 0.001f)
    assertTrue(eval.physics.offsetYNorm > 0.05f)
  }
}
