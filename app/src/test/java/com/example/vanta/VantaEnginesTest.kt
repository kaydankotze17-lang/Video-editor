package com.example.vanta

import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.FxLibraryCategory
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.FxSuite
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.fx.VantaFxStackEvaluator
import com.example.vanta.engine.fx.VantaSuiteCatalog
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.velocity.VelocityEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VantaEnginesTest {

  @Test
  fun `camera engine evaluates 2d and 3d presets with trauma shake`() {
    val impact = CameraEngine.presetDefaults(CameraMovementPreset.RGB_IMPACT_SHAKE)
    val startFrame = CameraEngine.evaluate(impact, normalizedTime = 0.05f, clipSpeed = 1.0f)
    val endFrame = CameraEngine.evaluate(impact, normalizedTime = 0.95f, clipSpeed = 1.0f)

    assertTrue(startFrame.rgbSplitAmount > endFrame.rgbSplitAmount)
    assertTrue(startFrame.scale >= 1.0f)

    val orbit = CameraEngine.presetDefaults(CameraMovementPreset.ORBIT)
    val midOrbit = CameraEngine.evaluate(orbit, normalizedTime = 0.25f)
    assertTrue(midOrbit.yawYDeg != 0f)
  }

  @Test
  fun `velocity engine handles presets, reverse, boomerang, freeze, and copy paste`() {
    val ramp = VelocityEngine.presetProfile(VelocityPreset.PHONK_VELOCITY)
    assertTrue(VelocityEngine.evaluateSpeedAt(ramp, 0.25f) > VelocityEngine.evaluateSpeedAt(ramp, 0.7f))

    val reverse = VelocityEngine.presetProfile(VelocityPreset.REVERSE_FLOW)
    val srcStart = VelocityEngine.mapTimelineProgressToSourceTick(reverse, 0f, 1000L, 5000L)
    val srcEnd = VelocityEngine.mapTimelineProgressToSourceTick(reverse, 1f, 1000L, 5000L)
    assertEquals(5000L, srcStart)
    assertEquals(1000L, srcEnd)

    val boomerang = VelocityEngine.presetProfile(VelocityPreset.BOOMERANG)
    val bMid = VelocityEngine.mapTimelineProgressToSourceTick(boomerang, 0.5f, 0L, 2000L)
    val bEnd = VelocityEngine.mapTimelineProgressToSourceTick(boomerang, 1.0f, 0L, 2000L)
    assertEquals(2000L, bMid)
    assertEquals(0L, bEnd)

    val freeze = VelocityEngine.presetProfile(VelocityPreset.TIME_FREEZE)
    val fBefore = VelocityEngine.mapTimelineProgressToSourceTick(freeze, 0.2f, 0L, 4000L)
    val fFreezeA = VelocityEngine.mapTimelineProgressToSourceTick(freeze, 0.6f, 0L, 4000L)
    val fFreezeB = VelocityEngine.mapTimelineProgressToSourceTick(freeze, 0.9f, 0L, 4000L)
    assertTrue(fBefore < fFreezeA)
    assertEquals(fFreezeA, fFreezeB)

    VelocityEngine.copyGraph(ramp)
    val pasted = VelocityEngine.pasteGraph()
    assertNotNull(pasted)
    assertEquals(ramp.points.size, pasted!!.points.size)
  }

  @Test
  fun `fx catalog covers all 19 library categories, legacy categories, signature presets, cc presets, and cube LUT IO`() {
    assertTrue(VantaFxCatalog.allEffects.size >= 60)
    FxCategory.entries.forEach { cat ->
      assertTrue(
        "Expected >= 10 effects in $cat",
        VantaFxCatalog.allEffects.count { it.category == cat } >= 10,
      )
    }
    assertEquals(19, FxLibraryCategory.entries.size)
    FxLibraryCategory.entries.forEach { libCat ->
      assertTrue(
        "Expected >= 1 effect in library category ${libCat.label}",
        VantaFxCatalog.allEffects.any { it.libraryCategory == libCat },
      )
    }
    assertEquals(8, VantaFxCatalog.signaturePresets.size)
    assertEquals(6, VantaFxCatalog.ccPresets.size)

    val original = ColorAdjustments(exposure = 0.45f, contrast = 1.25f, saturation = 1.3f, temperature = -0.2f)
    val cubeText = VantaFxCatalog.exportColorToCubeLut("TestGrade", original)
    assertTrue(cubeText.contains("LUT_3D_SIZE 8"))

    val parsed = VantaFxCatalog.parseCubeLutToColorAdjustments(cubeText, "TestGrade.cube")
    assertEquals("TestGrade.cube", parsed.lutName)
    assertTrue(parsed.contrast >= 1.0f)
  }

  @Test
  fun `fx stack evaluator evaluates 19-category effects and keyframed effect intensity`() {
    val asset = MediaAsset(
      displayName = "fx_test.mp4",
      uriString = "content://video/fx",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(2.0),
    )
    val (_, addedClip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val clipWithFx = addedClip!!.copy(
      effects = listOf(
        ClipEffectItem(fxId = "fx_smoke_drift", name = "Smoke Drift", category = FxCategory.LIGHTING_ENERGY, intensity = 0.8f),
        ClipEffectItem(fxId = "fx_fire_embers", name = "Fire Embers", category = FxCategory.LIGHTING_ENERGY, intensity = 0.9f),
        ClipEffectItem(fxId = "fx_lightning_arc", name = "Lightning", category = FxCategory.LIGHTING_ENERGY, intensity = 0.85f),
        ClipEffectItem(fxId = "fx_sakura_particles", name = "Particles", category = FxCategory.LIGHTING_ENERGY, intensity = 0.7f),
        ClipEffectItem(fxId = "fx_anime_speedlines", name = "Speed Lines", category = FxCategory.LIGHTING_ENERGY, intensity = 0.75f),
        ClipEffectItem(fxId = "fx_anamorphic_lens", name = "Lens Streak", category = FxCategory.LIGHTING_ENERGY, intensity = 0.8f),
      ),
      keyframes = listOf(
        PropertyKeyframe(property = KeyframedProperty.EFFECT_INTENSITY, relativeTick = 0L, value = 0.2f),
        PropertyKeyframe(property = KeyframedProperty.EFFECT_INTENSITY, relativeTick = addedClip.timelineDurationTicks, value = 1.4f),
      ),
    )
    val startEval = VantaFxStackEvaluator.evaluate(clipWithFx, normT = 0f)
    val endEval = VantaFxStackEvaluator.evaluate(clipWithFx, normT = 1f)

    assertTrue(startEval.smokeFog > 0f && endEval.smokeFog > startEval.smokeFog)
    assertTrue(endEval.fireSparks > 0f)
    assertTrue(endEval.lightningBolts > 0f)
    assertTrue(endEval.particles > 0f)
    assertTrue(endEval.speedLines > 0f)
    assertTrue(endEval.lensFlareRing > 0f)
  }

  @Test
  fun `node compositor splices and compiles active nodes into clip effects`() {
    val asset = MediaAsset(
      displayName = "fight.mp4",
      uriString = "content://video/1",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(3.0),
      frameRate = RationalRate.FPS_60,
    )
    val (_, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val baseClip = clip!!
    val withGlow = NodeCompositorEngine.addNode(baseClip.nodeGraph, CompositorNodeType.GLOW)
    assertEquals(4, withGlow.nodes.size)

    val glowNodeId = withGlow.nodes.first { it.type == CompositorNodeType.GLOW }.id
    val compiled = NodeCompositorEngine.compileGraphToEffects(baseClip.copy(nodeGraph = withGlow))
    assertTrue(compiled.any { it.sourceNodeId == glowNodeId && it.fxId == "lit_deep_glow" })

    val afterRemove = NodeCompositorEngine.removeNode(withGlow, glowNodeId)
    assertFalse(afterRemove.nodes.any { it.id == glowNodeId })
    assertEquals(3, afterRemove.nodes.size)
  }

  @Test
  fun `timeline engine updates and evaluates phase 4-13 camera, velocity, ripple, fx, and nodes`() {
    val asset = MediaAsset(
      displayName = "clip.mp4",
      uriString = "content://video/2",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
      frameRate = RationalRate.FPS_60,
    )
    val (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew("Phonk Edit").copy(mediaPool = listOf(asset)),
      asset,
    )
    val fxEntry = VantaFxCatalog.allEffects.first { it.fxId == "lit_deep_glow" }
    val updated = TimelineEngine.updateClip(proj, clip!!.id) { c ->
      c.copy(
        camera = CameraEngine.presetDefaults(CameraMovementPreset.PARALLAX_3D),
        velocity = VelocityEngine.presetProfile(VelocityPreset.PHONK_VELOCITY),
        ripple = RippleSettings(enabled = true, style = RippleStyle.ENERGY, strength = 0.7f),
        effects = listOf(VantaFxCatalog.instantiateEffect(fxEntry)),
        nodeGraph = NodeCompositorEngine.addNode(c.nodeGraph, CompositorNodeType.SHARPEN),
      )
    }

    val restoredClip = updated.activeSequence.tracks.first { it.id == "v1" }.clips.first()
    val evaluated = TimelineEngine.evaluateActiveVisualClip(updated, Timebase.secondsToTicks(1.0))

    assertNotNull(evaluated)
    assertEquals(CameraMovementPreset.PARALLAX_3D, restoredClip.camera.preset)
    assertEquals(VelocityPreset.PHONK_VELOCITY, restoredClip.velocity.preset)
    assertTrue(restoredClip.ripple.enabled)
    assertEquals(RippleStyle.ENERGY, restoredClip.ripple.style)
    assertEquals(1, restoredClip.effects.size)
    assertEquals(4, restoredClip.nodeGraph.nodes.size)
    assertTrue(evaluated!!.transform.scale >= 1.0f)
  }

  @Test
  fun `suite catalog provides 50 CapCut, 50 Alight Motion, and 50 After Effects valid offline features`() {
    assertEquals(50, VantaSuiteCatalog.capcutFeatures.size)
    assertEquals(50, VantaSuiteCatalog.alightMotionFeatures.size)
    assertEquals(50, VantaSuiteCatalog.afterEffectsFeatures.size)
    assertEquals(150, VantaSuiteCatalog.allFeatures.size)

    assertTrue(VantaSuiteCatalog.capcutFeatures.all { it.suite == FxSuite.CAPCUT })
    assertTrue(VantaSuiteCatalog.alightMotionFeatures.all { it.suite == FxSuite.ALIGHT_MOTION })
    assertTrue(VantaSuiteCatalog.afterEffectsFeatures.all { it.suite == FxSuite.AFTER_EFFECTS })

    val uniqueIds = VantaSuiteCatalog.allFeatures.map { it.id }.toSet()
    assertEquals(150, uniqueIds.size)

    val validFxIds = VantaFxCatalog.allEffects.map { it.fxId }.toSet()
    VantaSuiteCatalog.allFeatures.forEach { feature ->
      feature.effectIds.forEach { fxId ->
        assertTrue("Unknown fxId '$fxId' in suite feature '${feature.id}'", fxId in validFxIds)
      }
    }
    assertTrue(VantaSuiteCatalog.quickPicks.isNotEmpty())
  }

  @Test
  fun `optical flow slow-mo and smooth reverse presets evaluate monotonically`() {
    val twixtor = VelocityEngine.presetProfile(VelocityPreset.TWIXTOR_OPTICAL_SLOW)
    assertEquals(FrameInterpolationMode.OPTICAL_FLOW, twixtor.interpolationMode)
    assertTrue(VelocityEngine.evaluateSpeedAt(twixtor, 0.5f) < 0.35f)

    listOf(
      VelocityPreset.REVERSE_FLOW,
      VelocityPreset.REVERSE_OPTICAL_SLOW,
      VelocityPreset.REVERSE_WHIP,
    ).forEach { revPreset ->
      val prof = VelocityEngine.presetProfile(revPreset)
      assertTrue("${revPreset.name} should be reversed", prof.isReversed)
      assertEquals(FrameInterpolationMode.OPTICAL_FLOW, prof.interpolationMode)
      val t0 = VelocityEngine.mapTimelineProgressToSourceTick(prof, 0f, 1000L, 9000L)
      val tMid = VelocityEngine.mapTimelineProgressToSourceTick(prof, 0.5f, 1000L, 9000L)
      val t1 = VelocityEngine.mapTimelineProgressToSourceTick(prof, 1f, 1000L, 9000L)
      assertEquals(9000L, t0)
      assertEquals(1000L, t1)
      assertTrue(tMid in 1001L..8999L)
    }

    listOf(
      VelocityPreset.AE_TIMEWARP,
      VelocityPreset.CAPCUT_HERO,
      VelocityPreset.CAPCUT_MONTAGE,
      VelocityPreset.ALIGHT_ELASTIC,
    ).forEach { preset ->
      val prof = VelocityEngine.presetProfile(preset)
      assertEquals(FrameInterpolationMode.OPTICAL_FLOW, prof.interpolationMode)
      assertTrue(VelocityEngine.averageSpeed(prof) > 0f)
    }
  }

  @Test
  fun `timeline engine allocation-free lookup helpers resolve visual, audio, and sync needs`() {
    val videoAsset = MediaAsset(
      displayName = "v.mp4",
      uriString = "content://video/3",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
      frameRate = RationalRate.FPS_60,
    )
    val audioAsset = MediaAsset(
      displayName = "a.mp3",
      uriString = "content://audio/3",
      mimeType = "audio/mpeg",
      type = MediaType.AUDIO,
      durationTicks = Timebase.secondsToTicks(4.0),
    )
    val baseProj = VantaProject.createNew().copy(mediaPool = listOf(videoAsset, audioAsset))
    val (p1, vClip) = TimelineEngine.addAssetToTimeline(baseProj, videoAsset)
    val (p2, aClip) = TimelineEngine.addAssetToTimeline(p1, audioAsset)

    val foundVisual = TimelineEngine.findActiveVisualClip(p2, Timebase.secondsToTicks(1.0))
    val foundAudio = TimelineEngine.findActiveAudioClip(p2, Timebase.secondsToTicks(1.0))

    assertNotNull(foundVisual)
    assertNotNull(foundAudio)
    assertEquals(vClip!!.id, foundVisual!!.second.id)
    assertEquals(aClip!!.id, foundAudio!!.second.id)
    assertEquals(TrackType.VIDEO, foundVisual.first.type)
    assertEquals(TrackType.AUDIO, foundAudio.first.type)

    // Plain 1.0x clips require no continuous IPC sync during playback
    assertFalse(TimelineEngine.playbackRequiresContinuousSync(foundVisual.second, foundAudio.second))

    // Reversed or velocity-ramped clip requires continuous sync
    val reversedClip = foundVisual.second.copy(velocity = VelocityEngine.presetProfile(VelocityPreset.REVERSE_FLOW))
    assertTrue(TimelineEngine.playbackRequiresContinuousSync(reversedClip, foundAudio.second))
  }
}
