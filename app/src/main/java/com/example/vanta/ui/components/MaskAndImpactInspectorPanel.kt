package com.example.vanta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.CharacterImpactTransitionConfig
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MaskShapeMode
import com.example.vanta.core.model.TimelineClip

@Composable
fun MaskAndBgInspectorPanel(
  clip: TimelineClip,
  onUpdateMask: ((MaskPolygonConfig) -> MaskPolygonConfig) -> Unit,
  onAddMaskKeyframe: () -> Unit,
  onClearMaskKeyframes: () -> Unit,
  onTrackMaskMotion: () -> Unit,
  onStepFrames: (Int) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val mask = clip.maskPolygon

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.StudioCanvas)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("MASK & BACKGROUND REMOVAL", style = VantaMonoSmallStyle, fontWeight = FontWeight.SemiBold, color = VantaColors.AccentBlue)
          Text(
            text = "Drag handles directly on the monitor above to reshape or sketch",
            style = MaterialTheme.typography.labelSmall,
            color = VantaColors.SilverMuted,
          )
        }
        Switch(
          checked = mask.enabled,
          onCheckedChange = { on -> onUpdateMask { it.copy(enabled = on) } },
          modifier = Modifier.testTag("mask_enable_switch"),
          colors = SwitchDefaults.colors(checkedTrackColor = VantaColors.AccentBlue),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("AI / Matte Background Removal", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
        Switch(
          checked = mask.backgroundRemovalEnabled,
          onCheckedChange = { bgOn ->
            onUpdateMask { it.copy(backgroundRemovalEnabled = bgOn, enabled = if (bgOn) true else it.enabled) }
          },
          modifier = Modifier.testTag("bg_removal_switch"),
          colors = SwitchDefaults.colors(checkedTrackColor = VantaColors.SavedGreen),
        )
      }

      Text("SHAPE TOOL", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        MaskShapeMode.entries.forEach { mode ->
          StudioChoiceChip(
            label = mode.label,
            selected = mask.shapeMode == mode,
            modifier = Modifier.testTag("mask_shape_${mode.name.lowercase()}"),
          ) {
            onUpdateMask { cur ->
              val nextPts = com.example.vanta.engine.fx.MaskEvaluator.defaultPointsForShape(mode)
              cur.copy(enabled = true, shapeMode = mode, points = nextPts)
            }
          }
        }
      }

      CompactSlider(
        label = "Feather",
        valueDisplay = "${(mask.feather * 100).toInt()}%",
        value = mask.feather,
        range = 0f..0.35f,
      ) { f -> onUpdateMask { it.copy(feather = f) } }

      CompactSlider(
        label = "Expansion",
        valueDisplay = "%+d%%".format((mask.expansion * 100).toInt()),
        value = mask.expansion,
        range = -0.25f..0.25f,
      ) { exp -> onUpdateMask { it.copy(expansion = exp) } }

      if (mask.backgroundRemovalEnabled) {
        CompactSlider(
          label = "BG Edge Softness",
          valueDisplay = "${(mask.backgroundSoftness * 100).toInt()}%",
          value = mask.backgroundSoftness,
          range = 0f..1f,
        ) { s -> onUpdateMask { it.copy(backgroundSoftness = s) } }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StudioChoiceChip(
          label = if (mask.inverted) "Inverted ✓" else "Invert Mask",
          selected = mask.inverted,
          modifier = Modifier.testTag("mask_invert_chip"),
        ) { onUpdateMask { it.copy(inverted = !it.inverted) } }

        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.ControlSurface)
            .border(1.dp, VantaColors.KeyframeDiamond.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .clickable(onClick = onAddMaskKeyframe)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag("mask_add_keyframe_btn"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.Diamond, contentDescription = "Keyframe Mask", tint = VantaColors.KeyframeDiamond, modifier = Modifier.size(13.dp))
          Text("Keyframe (${mask.keyframes.size})", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
        }

        if (mask.keyframes.isNotEmpty()) {
          IconButton(onClick = onClearMaskKeyframes, modifier = Modifier.size(28.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Clear Mask Keyframes", tint = VantaColors.WarningRed, modifier = Modifier.size(14.dp))
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CompactStudioAction(
          icon = Icons.Default.TrackChanges,
          label = "Track Motion",
          onClick = onTrackMaskMotion,
          modifier = Modifier.weight(1f).testTag("mask_track_motion_btn"),
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.ControlSurface)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
            .clickable { onStepFrames(-1) }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        ) {
          Text("-1F", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        }
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.ControlSurface)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
            .clickable { onStepFrames(1) }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        ) {
          Text("+1F", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        }
      }

      // Precision frame-by-frame nudge pad
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Nudge:", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
        IconButton(onClick = { nudgeMaskPoints(mask, -0.02f, 0f, onUpdateMask) }, modifier = Modifier.size(30.dp)) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Nudge Left", tint = VantaColors.SilverPrimary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { nudgeMaskPoints(mask, 0f, -0.02f, onUpdateMask) }, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Nudge Up", tint = VantaColors.SilverPrimary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { nudgeMaskPoints(mask, 0f, 0.02f, onUpdateMask) }, modifier = Modifier.size(30.dp)) {
          Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Nudge Down", tint = VantaColors.SilverPrimary, modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = { nudgeMaskPoints(mask, 0.02f, 0f, onUpdateMask) }, modifier = Modifier.size(30.dp)) {
          Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Nudge Right", tint = VantaColors.SilverPrimary, modifier = Modifier.size(16.dp))
        }
      }
    }
  }
}

private fun nudgeMaskPoints(
  current: MaskPolygonConfig,
  dx: Float,
  dy: Float,
  onUpdateMask: ((MaskPolygonConfig) -> MaskPolygonConfig) -> Unit,
) {
  onUpdateMask { cfg ->
    cfg.copy(
      enabled = true,
      points = cfg.points.map { p ->
        com.example.vanta.core.model.MaskPoint2D(
          x = (p.x + dx).coerceIn(0.02f, 0.98f),
          y = (p.y + dy).coerceIn(0.02f, 0.98f),
        )
      },
    )
  }
}

@Composable
fun CharacterImpactTransitionCard(
  clip: TimelineClip,
  onApplyPreset: (String) -> Unit,
  onUpdateImpact: ((CharacterImpactTransitionConfig) -> CharacterImpactTransitionConfig) -> Unit,
  modifier: Modifier = Modifier,
) {
  val impact = clip.characterImpact
  val presets = listOf("Anime Hero Slam", "Shonen Flash Cut", "Phonk Zoom Snap", "Dimension Warp Entry")

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, if (impact.enabled) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = VantaColors.AccentBlue, modifier = Modifier.size(15.dp))
        Column {
          Text("CHARACTER IMPACT TRANSITION", style = VantaMonoSmallStyle, fontWeight = FontWeight.SemiBold, color = VantaColors.AccentBlue)
          Text("Unified scale, rotation, slide, shockwave, ripple, flash & particles", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
        }
      }
      Switch(
        checked = impact.enabled,
        onCheckedChange = { on -> onUpdateImpact { it.copy(enabled = on) } },
        modifier = Modifier.testTag("character_impact_switch"),
        colors = SwitchDefaults.colors(checkedTrackColor = VantaColors.AccentBlue),
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      presets.forEach { preset ->
        StudioChoiceChip(
          label = preset,
          selected = impact.enabled && impact.presetName == preset,
          modifier = Modifier.testTag("impact_preset_${preset.lowercase().replace(' ', '_')}"),
        ) { onApplyPreset(preset) }
      }
    }

    CompactSlider("Overall Strength", "${(impact.strength * 100).toInt()}%", impact.strength, 0f..1f) { v ->
      onUpdateImpact { it.copy(enabled = true, strength = v) }
    }
    CompactSlider("Entrance Duration", "${impact.durationMs} ms", impact.durationMs.toFloat(), 150f..1200f) { v ->
      onUpdateImpact { it.copy(enabled = true, durationMs = v.toLong()) }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSlider("Scale Boost", "${(impact.scaleBoost * 100).toInt()}%", impact.scaleBoost, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, scaleBoost = v) }
        }
        CompactSlider("Rotation", "%.1f°".format(impact.rotationDeg), impact.rotationDeg, -45f..45f) { v ->
          onUpdateImpact { it.copy(enabled = true, rotationDeg = v) }
        }
        CompactSlider("Slide Angle", "${impact.slideAngleDeg.toInt()}°", impact.slideAngleDeg, 0f..360f) { v ->
          onUpdateImpact { it.copy(enabled = true, slideAngleDeg = v) }
        }
        CompactSlider("Slide Dist", "${(impact.slideDistance * 100).toInt()}%", impact.slideDistance, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, slideDistance = v) }
        }
        CompactSlider("Shockwave", "${(impact.shockwave * 100).toInt()}%", impact.shockwave, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, shockwave = v) }
        }
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompactSlider("Ripple", "${(impact.ripple * 100).toInt()}%", impact.ripple, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, ripple = v) }
        }
        CompactSlider("Flash", "${(impact.flash * 100).toInt()}%", impact.flash, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, flash = v) }
        }
        CompactSlider("Glow", "${(impact.glow * 100).toInt()}%", impact.glow, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, glow = v) }
        }
        CompactSlider("Particles", "${(impact.particles * 100).toInt()}%", impact.particles, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, particles = v) }
        }
        CompactSlider("Cam Shake", "${(impact.cameraShake * 100).toInt()}%", impact.cameraShake, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, cameraShake = v) }
        }
        CompactSlider("Motion Blur", "${(impact.motionBlur * 100).toInt()}%", impact.motionBlur, 0f..1f) { v ->
          onUpdateImpact { it.copy(enabled = true, motionBlur = v) }
        }
      }
    }
  }
}
