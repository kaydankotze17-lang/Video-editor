package com.example.vanta.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.velocity.VelocityEngine
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun EmptyClipToolPrompt(title: String) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverSecondary)
      Text(
        "Import media and select a clip on the timeline to edit.",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }
  }
}

@Composable
fun CameraRigPanel(
  clip: TimelineClip?,
  onApplyPreset: (CameraMovementPreset) -> Unit,
  onUpdateRig: ((CameraRigSettings) -> CameraRigSettings) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (clip == null) {
    EmptyClipToolPrompt("Nerd Motion Camera Engine")
    return
  }
  val rig = clip.camera

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text("CAMERA PRESETS (2D + 3D)", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      CameraMovementPreset.entries.forEach { preset ->
        StudioChoiceChip(
          label = preset.label,
          selected = rig.preset == preset,
          onClick = { onApplyPreset(preset) },
        )
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("2D CAMERA", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        CompactSlider("Pan X", "${rig.panX.toInt()} px", rig.panX, -320f..320f) { v ->
          onUpdateRig { it.copy(panX = v) }
        }
        CompactSlider("Pan Y", "${rig.panY.toInt()} px", rig.panY, -320f..320f) { v ->
          onUpdateRig { it.copy(panY = v) }
        }
        CompactSlider("Zoom", "%.2fx".format(rig.zoom), rig.zoom, 0.4f..3.0f) { v ->
          onUpdateRig { it.copy(zoom = v) }
        }
        CompactSlider("Roll", "%.1f°".format(rig.rollDeg), rig.rollDeg, -45f..45f) { v ->
          onUpdateRig { it.copy(rollDeg = v) }
        }
        CompactSlider("Shake", "${(rig.shakeIntensity * 100).toInt()}%", rig.shakeIntensity, 0f..1f) { v ->
          onUpdateRig { it.copy(shakeIntensity = v) }
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("3D OPTICS & PERSPECTIVE", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        CompactSlider("Depth Z", "%+.2f".format(rig.posZ), rig.posZ, -1f..1f) { v ->
          onUpdateRig { it.copy(posZ = v) }
        }
        CompactSlider("Pitch X", "%.1f°".format(rig.pitchXDeg), rig.pitchXDeg, -35f..35f) { v ->
          onUpdateRig { it.copy(pitchXDeg = v) }
        }
        CompactSlider("Yaw Y", "%.1f°".format(rig.yawYDeg), rig.yawYDeg, -35f..35f) { v ->
          onUpdateRig { it.copy(yawYDeg = v) }
        }
        CompactSlider("Focal", "${rig.focalLengthMm.toInt()} mm", rig.focalLengthMm, 14f..135f) { v ->
          onUpdateRig { it.copy(focalLengthMm = v) }
        }
        CompactSlider("DOF Blur", "${(rig.dofBlur * 100).toInt()}%", rig.dofBlur, 0f..1f) { v ->
          onUpdateRig { it.copy(dofBlur = v) }
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      // Explicit 2.5D Depth Parallax Section
      Column(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.StudioCanvas)
          .border(1.dp, if (rig.depthParallaxEnabled) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
          .padding(8.dp)
          .testTag("camera_25d_parallax_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("2.5D DEPTH PARALLAX", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          Switch(
            checked = rig.depthParallaxEnabled,
            onCheckedChange = { on -> onUpdateRig { it.copy(depthParallaxEnabled = on) } },
            colors = SwitchDefaults.colors(checkedTrackColor = VantaColors.AccentBlue),
          )
        }
        Text(
          text = "Offsets foreground & backdrop depth planes",
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.SilverMuted,
        )
        CompactSlider("Parallax", "${(rig.depthParallaxStrength * 100).toInt()}%", rig.depthParallaxStrength, 0f..1.5f) { v ->
          onUpdateRig { it.copy(depthParallaxEnabled = true, depthParallaxStrength = v) }
        }
        StudioChoiceChip(
          label = if (rig.depthForegroundLayer) "Foreground Plane" else "Background Plane",
          selected = rig.depthForegroundLayer,
        ) {
          onUpdateRig { it.copy(depthParallaxEnabled = true, depthForegroundLayer = !it.depthForegroundLayer) }
        }
      }

      // Explicit 3D Geometry & Reflections Section
      Column(
        modifier = Modifier
          .weight(1f)
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.StudioCanvas)
          .border(1.dp, if (rig.geometry3dEnabled) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
          .padding(8.dp)
          .testTag("camera_3d_geometry_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("3D GEOMETRY & SHADOWS", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          Switch(
            checked = rig.geometry3dEnabled,
            onCheckedChange = { on -> onUpdateRig { it.copy(geometry3dEnabled = on) } },
            colors = SwitchDefaults.colors(checkedTrackColor = VantaColors.AccentBlue),
          )
        }
        Text(
          text = "Full 3D rotation, shadows, reflections & extrude",
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.SilverMuted,
        )
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          StudioChoiceChip("3D Shadow", rig.shadowEnabled3d) {
            onUpdateRig { it.copy(geometry3dEnabled = true, shadowEnabled3d = !it.shadowEnabled3d) }
          }
          StudioChoiceChip("Floor Reflect", rig.reflectionEnabled3d) {
            onUpdateRig { it.copy(geometry3dEnabled = true, reflectionEnabled3d = !it.reflectionEnabled3d) }
          }
        }
        if (rig.reflectionEnabled3d) {
          CompactSlider("Reflect Opacity", "${(rig.reflectionOpacity3d * 100).toInt()}%", rig.reflectionOpacity3d, 0.05f..0.9f) { v ->
            onUpdateRig { it.copy(reflectionOpacity3d = v) }
          }
        }
        CompactSlider("3D Text Extrude", "%.1fx".format(rig.text3dExtrude), rig.text3dExtrude, 0f..1f) { v ->
          onUpdateRig { it.copy(geometry3dEnabled = true, text3dExtrude = v) }
        }
      }
    }
  }
}

@Composable
fun VelocityGraphPanel(
  clip: TimelineClip?,
  onApplyPreset: (VelocityPreset) -> Unit,
  onUpdateVelocity: ((VelocityProfile) -> VelocityProfile) -> Unit,
  onAddPoint: (Float, Float) -> Unit,
  onCopyGraph: () -> Unit,
  onPasteGraph: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (clip == null) {
    EmptyClipToolPrompt("Nerd Motion Velocity Engine")
    return
  }
  val vel = clip.velocity
  var showFrameTimeGraph by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "VELOCITY CURVE (${if (showFrameTimeGraph) "FRAME-TIME" else "SPEED"})",
        style = VantaMonoSmallStyle,
        color = VantaColors.AccentBlue,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StudioChoiceChip(if (showFrameTimeGraph) "Speed Graph" else "Time Graph", false) {
          showFrameTimeGraph = !showFrameTimeGraph
        }
        StudioChoiceChip("Copy", false, onClick = onCopyGraph)
        StudioChoiceChip("Paste", false, onClick = onPasteGraph)
      }
    }

    // Presets Row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      VelocityPreset.entries.forEach { preset ->
        StudioChoiceChip(
          label = preset.label,
          selected = vel.preset == preset,
          onClick = { onApplyPreset(preset) },
        )
      }
    }

    // Interactive Bezier Graph Canvas (tap to add keyframe node)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(110.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.AppBackground)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
        .pointerInput(clip.id) {
          detectTapGestures { offset ->
            val normT = (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
            val speed = (4.5f - (offset.y / size.height.toFloat()) * 4.2f).coerceIn(0.2f, 4.5f)
            onAddPoint(normT, speed)
          }
        }
        .testTag("velocity_graph_canvas"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
        val w = size.width
        val h = size.height
        // Reference 1.0x line
        val y1x = h - ((1.0f / 4.5f) * h)
        drawLine(
          color = VantaColors.HairlineBorder,
          start = Offset(0f, y1x),
          end = Offset(w, y1x),
          strokeWidth = 1.dp.toPx(),
        )

        val path = Path()
        val steps = 48
        for (i in 0..steps) {
          val t = i.toFloat() / steps.toFloat()
          val yVal = if (showFrameTimeGraph) {
            val srcT = VelocityEngine.mapTimelineProgressToSourceTick(vel, t, 0L, 1000L) / 1000f
            h - (srcT.coerceIn(0f, 1f) * h)
          } else {
            val s = VelocityEngine.evaluateSpeedAt(vel, t)
            h - ((s / 4.5f).coerceIn(0.04f, 0.98f) * h)
          }
          val x = t * w
          if (i == 0) path.moveTo(x, yVal) else path.lineTo(x, yVal)
        }
        drawPath(
          path = path,
          color = if (vel.isReversed) VantaColors.PlayheadNeedle else VantaColors.AccentBlue,
          style = Stroke(width = 2.dp.toPx()),
        )

        if (!showFrameTimeGraph) {
          vel.points.forEach { pt ->
            val px = pt.normalizedTime * w
            val py = h - ((pt.speedMultiplier / 4.5f).coerceIn(0.04f, 0.98f) * h)
            // Bezier tangent handles
            val hx = (px + pt.handleOutX * w).coerceIn(0f, w)
            val hy = (py - pt.handleOutY * 30f).coerceIn(0f, h)
            drawLine(VantaColors.SilverMuted, Offset(px, py), Offset(hx, hy), strokeWidth = 1.dp.toPx())
            drawCircle(VantaColors.KeyframeDiamond, radius = 4.dp.toPx(), center = Offset(px, py))
          }
        }
      }
      Text(
        text = "Tap graph to add speed keyframe",
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
      )
    }

    // Reverse, Time Freeze, Optical Flow, Motion Blur
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      StudioChoiceChip("Reverse", vel.isReversed) {
        onUpdateVelocity { it.copy(isReversed = !it.isReversed) }
      }
      StudioChoiceChip("Freeze", vel.isTimeFreeze) {
        onUpdateVelocity { it.copy(isTimeFreeze = !it.isTimeFreeze) }
      }
      FrameInterpolationMode.entries.forEach { mode ->
        StudioChoiceChip(mode.label, vel.interpolationMode == mode) {
          onUpdateVelocity { it.copy(interpolationMode = mode) }
        }
      }
    }

    CompactSlider(
      label = "Motion Blur",
      valueDisplay = "${(vel.motionBlurAmount * 100).toInt()}%",
      value = vel.motionBlurAmount,
      range = 0f..1f,
    ) { v ->
      onUpdateVelocity { it.copy(motionBlurAmount = v) }
    }
  }
}

@Composable
fun RippleEnginePanel(
  clip: TimelineClip?,
  onUpdateRipple: ((RippleSettings) -> RippleSettings) -> Unit,
  onApplyImpactCombo: (RippleStyle) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (clip == null) {
    EmptyClipToolPrompt("Nerd Motion Ripple Engine")
    return
  }
  val rip = clip.ripple

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("RIPPLE DISTORTION", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        Switch(
          checked = rip.enabled,
          onCheckedChange = { enabled -> onUpdateRipple { it.copy(enabled = enabled) } },
          colors = SwitchDefaults.colors(checkedTrackColor = VantaColors.AccentBlue),
        )
      }
      StudioChoiceChip("Combo: +Shake +Flash", false) {
        onApplyImpactCombo(rip.style)
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      RippleStyle.entries.forEach { style ->
        StudioChoiceChip(style.label, rip.style == style && rip.enabled) {
          onUpdateRipple { it.copy(enabled = true, style = style) }
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      // Tap-to-place ripple center pad
      Box(
        modifier = Modifier
          .size(86.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.AppBackground)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
          .pointerInput(clip.id) {
            detectTapGestures { offset ->
              val cx = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
              val cy = (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
              onUpdateRipple { it.copy(enabled = true, centerX = cx, centerY = cy) }
            }
          },
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = rip.centerX * size.width
          val cy = rip.centerY * size.height
          drawCircle(VantaColors.AccentBlue.copy(alpha = 0.35f), radius = 20.dp.toPx(), center = Offset(cx, cy), style = Stroke(1.5f))
          drawCircle(VantaColors.PlayheadNeedle, radius = 4.dp.toPx(), center = Offset(cx, cy))
        }
        Text(
          "Origin",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
          modifier = Modifier.align(Alignment.BottomCenter).padding(2.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSlider("Strength", "${(rip.strength * 100).toInt()}%", rip.strength, 0f..1f) { v ->
          onUpdateRipple { it.copy(enabled = true, strength = v) }
        }
        CompactSlider("Radius", "%.2f".format(rip.radius), rip.radius, 0.05f..1.5f) { v ->
          onUpdateRipple { it.copy(radius = v) }
        }
        CompactSlider("Frequency", "${rip.frequency.toInt()} Hz", rip.frequency, 1f..40f) { v ->
          onUpdateRipple { it.copy(frequency = v) }
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSlider("Speed", "%.1fx".format(rip.speed), rip.speed, 0.2f..15f) { v ->
          onUpdateRipple { it.copy(speed = v) }
        }
        CompactSlider("Damping", "${(rip.damping * 100).toInt()}%", rip.damping, 0f..1f) { v ->
          onUpdateRipple { it.copy(damping = v) }
        }
        CompactSlider("RGB Shift", "${(rip.chromaticShift * 100).toInt()}%", rip.chromaticShift, 0f..1f) { v ->
          onUpdateRipple { it.copy(chromaticShift = v) }
        }
      }
    }
  }
}

@Composable
fun CcStudioPanel(
  clip: TimelineClip?,
  onApplyCcPreset: (String) -> Unit,
  onUpdateColor: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
  onImportLut: () -> Unit,
  onExportLut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  if (clip == null) {
    EmptyClipToolPrompt("Nerd Motion Color Studio")
    return
  }
  val col = clip.color

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "CC STUDIO ${col.lutName?.let { "· LUT: $it" } ?: col.presetName?.let { "· $it" } ?: ""}",
        style = VantaMonoSmallStyle,
        color = VantaColors.AccentBlue,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StudioChoiceChip("Import .cube", false, onClick = onImportLut)
        StudioChoiceChip("Export .cube", false, onClick = onExportLut)
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      VantaFxCatalog.ccPresets.forEach { preset ->
        StudioChoiceChip(preset.name, col.presetName == preset.name) {
          onApplyCcPreset(preset.name)
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      // Interactive Color Wheel + RGB Curves Preview
      Column(
        modifier = Modifier.width(104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Box(
          modifier = Modifier
            .size(84.dp)
            .clip(CircleShape)
            .background(
              Brush.sweepGradient(
                listOf(
                  Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red,
                ),
              ),
            )
            .border(1.dp, VantaColors.ActiveBorder, CircleShape)
            .pointerInput(clip.id) {
              detectTapGestures { offset ->
                val nx = ((offset.x / size.width.toFloat()) - 0.5f) * 2f
                val ny = ((offset.y / size.height.toFloat()) - 0.5f) * 2f
                onUpdateColor { it.copy(temperature = nx.coerceIn(-1f, 1f), tint = ny.coerceIn(-1f, 1f)) }
              }
            },
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(Color.Black.copy(alpha = 0.45f))
            val px = (0.5f + col.temperature * 0.4f) * size.width
            val py = (0.5f + col.tint * 0.4f) * size.height
            drawCircle(Color.White, radius = 4.dp.toPx(), center = Offset(px, py))
          }
        }
        Text("Temp/Tint Wheel", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSlider("Exposure", "%+.2f".format(col.exposure), col.exposure, -2f..2f) { v ->
          onUpdateColor { it.copy(exposure = v) }
        }
        CompactSlider("Contrast", "${(col.contrast * 100).toInt()}%", col.contrast, 0.2f..2f) { v ->
          onUpdateColor { it.copy(contrast = v) }
        }
        CompactSlider("Saturation", "${(col.saturation * 100).toInt()}%", col.saturation, 0f..2f) { v ->
          onUpdateColor { it.copy(saturation = v) }
        }
        CompactSlider("Vibrance", "%+.0f".format(col.vibrance * 100), col.vibrance, -1f..1f) { v ->
          onUpdateColor { it.copy(vibrance = v) }
        }
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSlider("Highlights", "%+.0f".format(col.highlights * 100), col.highlights, -1f..1f) { v ->
          onUpdateColor { it.copy(highlights = v) }
        }
        CompactSlider("Shadows", "%+.0f".format(col.shadows * 100), col.shadows, -1f..1f) { v ->
          onUpdateColor { it.copy(shadows = v) }
        }
        CompactSlider("Hue Shift", "${col.hueShift.toInt()}°", col.hueShift, -180f..180f) { v ->
          onUpdateColor { it.copy(hueShift = v) }
        }
        CompactSlider("Gamma", "%.2f".format(col.gammaGain), col.gammaGain, 0.5f..1.8f) { v ->
          onUpdateColor { it.copy(gammaGain = v) }
        }
      }
    }
  }
}

@Composable
fun StudioChoiceChip(
  label: String,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val bg by animateColorAsState(
    targetValue = if (selected) VantaColors.AccentBlueMuted else VantaColors.ControlSurface,
    animationSpec = tween(140),
    label = "chip_bg",
  )
  val border by animateColorAsState(
    targetValue = if (selected) VantaColors.AccentBlue.copy(alpha = 0.78f) else VantaColors.HairlineBorder,
    animationSpec = tween(140),
    label = "chip_border",
  )
  val textColor by animateColorAsState(
    targetValue = if (selected) VantaColors.SilverPrimary else VantaColors.SilverSecondary,
    animationSpec = tween(140),
    label = "chip_text",
  )
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .border(1.dp, border, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 9.dp, vertical = 5.dp),
  ) {
    Text(
      text = label,
      style = VantaMonoSmallStyle,
      color = textColor,
    )
  }
}

@Composable
fun CompactSlider(
  label: String,
  valueDisplay: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
      Text(valueDisplay, style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.height(22.dp),
      colors = SliderDefaults.colors(
        thumbColor = VantaColors.SilverPrimary,
        activeTrackColor = VantaColors.AccentBlue,
        inactiveTrackColor = VantaColors.ControlSurface,
      ),
    )
  }
}
