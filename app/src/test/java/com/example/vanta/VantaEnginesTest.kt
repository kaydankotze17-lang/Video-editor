package com.example.vanta

import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.VantaFxCatalog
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
  fun `fx catalog provides 60 effects, 8 signature presets, 6 cc presets, and valid cube LUT IO`() {
    assertEquals(60, VantaFxCatalog.allEffects.size)
    FxCategory.entries.forEach { cat ->
      assertEquals(10, VantaFxCatalog.allEffects.count { it.category == cat })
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
}
