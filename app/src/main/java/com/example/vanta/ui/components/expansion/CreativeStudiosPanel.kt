package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.vanta.core.model.AutoShakeStyle
import com.example.vanta.core.model.DynamicBorderStyle
import com.example.vanta.core.model.ImpactFrameStyle
import com.example.vanta.core.model.LiquidShape
import com.example.vanta.core.model.PerspectiveWarpConfig
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Part 3 Creative Effects & Animation Studios (Items 11..20):
 * 3D Zoom, Motion Trails, Auto Shake Designer, Light Leak Studio, Anime Impact Studio,
 * Glitch Designer, Liquid Transitions, Dynamic Borders, 4-Corner Perspective Warp, Auto Parallax.
 */
@Composable
fun CreativeStudiosPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  if (clip == null) {
    Column(modifier = modifier.padding(16.dp)) {
      Text("Select a video or image clip on the timeline to configure Creative FX Studios.", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    }
    return
  }

  val fx = clip.creativeFx
  val pw = clip.perspectiveWarp

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 11. Advanced 3D Zoom
    ProSectionCard(title = "11. Advanced 3D Zoom & DoF", subtitle = "Depth-aware zoom path with foreground separation") {
      ProToggleRow("Enable 3D Zoom", fx.zoom3d.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(zoom3d = it.zoom3d.copy(enabled = on)) }
      }
      if (fx.zoom3d.enabled) {
        ProSliderRow("End Zoom", fx.zoom3d.zoomEnd, 1.0f..2.2f, "%.2fx".format(fx.zoom3d.zoomEnd)) { v ->
          proCtrl.updateCreativeFx { it.copy(zoom3d = it.zoom3d.copy(zoomEnd = v)) }
        }
        ProSliderRow("Parallax Depth", fx.zoom3d.parallaxDepth, 0f..1f, "${(fx.zoom3d.parallaxDepth * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(zoom3d = it.zoom3d.copy(parallaxDepth = v)) }
        }
        ProSliderRow("DoF Blur", fx.zoom3d.dofBlur, 0f..1f, "${(fx.zoom3d.dofBlur * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(zoom3d = it.zoom3d.copy(dofBlur = v)) }
        }
      }
    }

    // 12. Motion Trails Studio
    ProSectionCard(title = "12. Motion Trails Studio", subtitle = "Beat-reactive directional ghost echoes") {
      ProToggleRow("Enable Motion Trails", fx.motionTrails.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(motionTrails = it.motionTrails.copy(enabled = on)) }
      }
      if (fx.motionTrails.enabled) {
        ProSliderRow("Trail Count", fx.motionTrails.trailLength.toFloat(), 2f..12f, "${fx.motionTrails.trailLength}") { v ->
          proCtrl.updateCreativeFx { it.copy(motionTrails = it.motionTrails.copy(trailLength = v.toInt())) }
        }
        ProSliderRow("Trail Opacity", fx.motionTrails.opacity, 0.1f..0.95f, "${(fx.motionTrails.opacity * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(motionTrails = it.motionTrails.copy(opacity = v)) }
        }
        ProSliderRow("Direction Angle", fx.motionTrails.directionDeg, 0f..360f, "${fx.motionTrails.directionDeg.toInt()}°") { v ->
          proCtrl.updateCreativeFx { it.copy(motionTrails = it.motionTrails.copy(directionDeg = v)) }
        }
      }
    }

    // 13. Auto Shake Designer
    ProSectionCard(title = "13. Auto Shake Designer", subtitle = "Impact, Directional, Smooth & Beat-Synced shake") {
      ProToggleRow("Enable Auto Shake", fx.autoShake.enabled, tag = "pro_auto_shake_toggle") { on ->
        proCtrl.updateCreativeFx { it.copy(autoShake = it.autoShake.copy(enabled = on)) }
      }
      if (fx.autoShake.enabled) {
        ProChoiceStrip(AutoShakeStyle.entries, fx.autoShake.style, { it.label }) { st ->
          proCtrl.updateCreativeFx { it.copy(autoShake = it.autoShake.copy(style = st)) }
        }
        ProSliderRow("Intensity", fx.autoShake.intensity, 0.05f..1.0f, "${(fx.autoShake.intensity * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(autoShake = it.autoShake.copy(intensity = v)) }
        }
        ProSliderRow("Frequency", fx.autoShake.frequencyHz, 4f..32f, "${fx.autoShake.frequencyHz.toInt()} Hz") { v ->
          proCtrl.updateCreativeFx { it.copy(autoShake = it.autoShake.copy(frequencyHz = v)) }
        }
        ProToggleRow("Sync to Beat Markers", fx.autoShake.beatSynced) { on ->
          proCtrl.updateCreativeFx { it.copy(autoShake = it.autoShake.copy(beatSynced = on)) }
        }
      }
    }

    // 14. Light Leak Studio
    ProSectionCard(title = "14. Light Leak Studio", subtitle = "Animated optical flares & warm edge bleeds") {
      ProToggleRow("Enable Light Leak", fx.lightLeak.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(lightLeak = it.lightLeak.copy(enabled = on)) }
      }
      if (fx.lightLeak.enabled) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("Amber" to 0xFFFF8A3DL, "Crimson" to 0xFFF43F5EL, "Cobalt" to 0xFF4C8EFFL, "Violet" to 0xFFA78BFAL).forEach { (label, argb) ->
            ProActionChip(
              label = label,
              active = fx.lightLeak.colorArgb == argb,
              onClick = { proCtrl.updateCreativeFx { it.copy(lightLeak = it.lightLeak.copy(colorArgb = argb, presetName = label)) } },
              modifier = Modifier.weight(1f),
            )
          }
        }
        ProSliderRow("Intensity", fx.lightLeak.intensity, 0.1f..1.0f, "${(fx.lightLeak.intensity * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(lightLeak = it.lightLeak.copy(intensity = v)) }
        }
      }
    }

    // 15. Anime Impact Frame Studio
    ProSectionCard(title = "15. Anime Impact Frame Studio", subtitle = "Sakuga B&W invert, flash, speed lines & beat sync") {
      ProToggleRow("Enable Impact Studio", fx.impactStudio.enabled, tag = "pro_impact_studio_toggle") { on ->
        proCtrl.updateCreativeFx { it.copy(impactStudio = it.impactStudio.copy(enabled = on)) }
      }
      if (fx.impactStudio.enabled) {
        ProChoiceStrip(ImpactFrameStyle.entries, fx.impactStudio.style, { it.label }) { st ->
          proCtrl.updateCreativeFx { it.copy(impactStudio = it.impactStudio.copy(style = st)) }
        }
        ProSliderRow("Speed Lines", fx.impactStudio.speedLinesIntensity, 0f..1f, "${(fx.impactStudio.speedLinesIntensity * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(impactStudio = it.impactStudio.copy(speedLinesIntensity = v)) }
        }
        ProSliderRow("Impact Shake", fx.impactStudio.shakeBoost, 0f..1f, "${(fx.impactStudio.shakeBoost * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(impactStudio = it.impactStudio.copy(shakeBoost = v)) }
        }
      }
    }

    // 16. Glitch Designer
    ProSectionCard(title = "16. Glitch Designer", subtitle = "RGB separation, horizontal tear & CRT scanlines") {
      ProToggleRow("Enable Glitch Designer", fx.glitchStudio.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(glitchStudio = it.glitchStudio.copy(enabled = on)) }
      }
      if (fx.glitchStudio.enabled) {
        ProSliderRow("RGB Split", fx.glitchStudio.rgbSeparation, 0f..1f, "${(fx.glitchStudio.rgbSeparation * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(glitchStudio = it.glitchStudio.copy(rgbSeparation = v)) }
        }
        ProSliderRow("Horizontal Tear", fx.glitchStudio.horizontalTear, 0f..1f, "${(fx.glitchStudio.horizontalTear * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(glitchStudio = it.glitchStudio.copy(horizontalTear = v)) }
        }
        ProSliderRow("Scanlines", fx.glitchStudio.scanlines, 0f..1f, "${(fx.glitchStudio.scanlines * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(glitchStudio = it.glitchStudio.copy(scanlines = v)) }
        }
      }
    }

    // 17. Liquid Transitions
    ProSectionCard(title = "17. Liquid Transitions", subtitle = "Organic wave/orb entry morph") {
      ProToggleRow("Enable Liquid Transition", fx.liquidTransition.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(liquidTransition = it.liquidTransition.copy(enabled = on)) }
      }
      if (fx.liquidTransition.enabled) {
        ProChoiceStrip(LiquidShape.entries, fx.liquidTransition.morphShape, { it.label }) { sh ->
          proCtrl.updateCreativeFx { it.copy(liquidTransition = it.liquidTransition.copy(morphShape = sh)) }
        }
        ProSliderRow("Duration", fx.liquidTransition.durationMs.toFloat(), 150f..1500f, "${fx.liquidTransition.durationMs} ms") { v ->
          proCtrl.updateCreativeFx { it.copy(liquidTransition = it.liquidTransition.copy(durationMs = v.toLong())) }
        }
        ProSliderRow("Distortion", fx.liquidTransition.distortionIntensity, 0f..1f, "${(fx.liquidTransition.distortionIntensity * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(liquidTransition = it.liquidTransition.copy(distortionIntensity = v)) }
        }
      }
    }

    // 18. Dynamic Borders
    ProSectionCard(title = "18. Dynamic Borders", subtitle = "Animated neon, gradient & mask-contour frames") {
      ProToggleRow("Enable Dynamic Border", fx.dynamicBorder.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(dynamicBorder = it.dynamicBorder.copy(enabled = on)) }
      }
      if (fx.dynamicBorder.enabled) {
        ProChoiceStrip(DynamicBorderStyle.entries, fx.dynamicBorder.style, { it.label }) { st ->
          proCtrl.updateCreativeFx { it.copy(dynamicBorder = it.dynamicBorder.copy(style = st)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            "Cobalt" to (0xFF4C8EFFL to 0xFF8B5CF6L),
            "Crimson" to (0xFFF43F5EL to 0xFFFF8A3DL),
            "Cyan" to (0xFF22D3EEL to 0xFF4C8EFFL),
          ).forEach { (label, pair) ->
            ProActionChip(
              label = label,
              active = fx.dynamicBorder.primaryColorArgb == pair.first,
              onClick = {
                proCtrl.updateCreativeFx {
                  it.copy(dynamicBorder = it.dynamicBorder.copy(primaryColorArgb = pair.first, secondaryColorArgb = pair.second))
                }
              },
              modifier = Modifier.weight(1f),
            )
          }
        }
        ProSliderRow("Thickness", fx.dynamicBorder.thicknessPx, 2f..24f, "${fx.dynamicBorder.thicknessPx.toInt()} px") { v ->
          proCtrl.updateCreativeFx { it.copy(dynamicBorder = it.dynamicBorder.copy(thicknessPx = v)) }
        }
        ProToggleRow("Follow Subject Mask Contour", fx.dynamicBorder.useMaskContour) { on ->
          proCtrl.updateCreativeFx { it.copy(dynamicBorder = it.dynamicBorder.copy(useMaskContour = on)) }
        }
      }
    }

    // 19. Perspective Warp
    ProSectionCard(title = "19. 4-Corner Perspective Warp", subtitle = "Freeform quad warp with monitor corner pins & keyframes") {
      ProToggleRow("Enable Perspective Warp", pw.enabled, tag = "pro_perspective_toggle") { on ->
        proCtrl.updatePerspectiveWarp { it.copy(enabled = on) }
        proCtrl.togglePerspectiveHandles(on)
      }
      if (pw.enabled) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ProActionChip(
            label = if (state.pro.showPerspectiveHandles) "Pins: Visible" else "Show Monitor Pins",
            active = state.pro.showPerspectiveHandles,
            onClick = { proCtrl.togglePerspectiveHandles() },
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "+ Warp Keyframe (${pw.animateKeyframes.size})",
            onClick = { proCtrl.addPerspectiveWarpKeyframe() },
            modifier = Modifier.weight(1f),
          )
        }
        ProActionChip(
          label = "Reset 4 Corners",
          onClick = { proCtrl.updatePerspectiveWarp { PerspectiveWarpConfig(enabled = true) } },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 20. Automatic Parallax
    ProSectionCard(title = "20. Automatic Parallax", subtitle = "Animated foreground/background camera travel") {
      ProToggleRow("Enable Auto Parallax", fx.autoParallax.enabled) { on ->
        proCtrl.updateCreativeFx { it.copy(autoParallax = it.autoParallax.copy(enabled = on)) }
      }
      if (fx.autoParallax.enabled) {
        ProSliderRow("Depth Separation", fx.autoParallax.depthSeparation, 0.1f..1f, "${(fx.autoParallax.depthSeparation * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(autoParallax = it.autoParallax.copy(depthSeparation = v)) }
        }
        ProSliderRow("Camera Travel X", fx.autoParallax.cameraTravelX, -0.35f..0.35f, "%.2f".format(fx.autoParallax.cameraTravelX)) { v ->
          proCtrl.updateCreativeFx { it.copy(autoParallax = it.autoParallax.copy(cameraTravelX = v)) }
        }
        ProSliderRow("Depth Bias", fx.autoParallax.depthBias, 0f..1f, "${(fx.autoParallax.depthBias * 100).toInt()}%") { v ->
          proCtrl.updateCreativeFx { it.copy(autoParallax = it.autoParallax.copy(depthBias = v)) }
        }
        ProToggleRow("Animate Camera Sweep", fx.autoParallax.animateCamera) { on ->
          proCtrl.updateCreativeFx { it.copy(autoParallax = it.autoParallax.copy(animateCamera = on)) }
        }
      }
    }
  }
}
