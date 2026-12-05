package com.example.vanta.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import kotlin.math.abs

private val SlowMoSpeedOptions = listOf(0.20f, 0.25f, 0.40f, 0.50f, 0.75f, 1.0f, 1.5f, 2.0f)

private val HighlightedRampPresets = listOf(
  VelocityPreset.TWIXTOR_OPTICAL_SLOW to "AE / Twixtor ultra smooth 0.25x flow",
  VelocityPreset.REVERSE_OPTICAL_SLOW to "Optical-flow smooth -0.5x backward ramp",
  VelocityPreset.REVERSE_WHIP to "Fast reverse whip entry into slow settle",
  VelocityPreset.CAPCUT_HERO to "CapCut Hero fast-slow-fast beat punch",
  VelocityPreset.CAPCUT_MONTAGE to "CapCut rhythm montage multi-pulse",
  VelocityPreset.AE_TIMEWARP to "After Effects bezier Timewarp feather",
  VelocityPreset.ALIGHT_ELASTIC to "Alight Motion elastic spring speed graph",
  VelocityPreset.PHONK_VELOCITY to "Hard beat-drop phonk speed curve",
  VelocityPreset.CINEMATIC_RAMP to "Smooth filmic 1.0x -> 0.35x -> 1.4x",
  VelocityPreset.BOOMERANG to "Forward + reverse seamless ping-pong",
  VelocityPreset.TIME_FREEZE to "Instant mid-clip frame hold lock",
)

@Composable
fun SlowMoReversePanel(
  clip: TimelineClip,
  onToggleSmoothReverse: () -> Unit,
  onApplyOpticalSlowMo: (Float) -> Unit,
  onApplyVelocityPreset: (VelocityPreset) -> Unit,
  onUpdateVelocity: ((VelocityProfile) -> VelocityProfile) -> Unit,
  onOpenBezierGraph: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val vel = clip.velocity
  val revCardBg by animateColorAsState(
    targetValue = if (vel.isReversed) VantaColors.PlayheadNeedle.copy(alpha = 0.16f) else VantaColors.StudioCanvas,
    animationSpec = tween(160),
    label = "rev_card_bg",
  )
  val revCardBorder by animateColorAsState(
    targetValue = if (vel.isReversed) VantaColors.PlayheadNeedle else VantaColors.HairlineBorder,
    animationSpec = tween(160),
    label = "rev_card_border",
  )

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 1. Big 1-Tap Smooth Optical Reverse Card
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(revCardBg)
        .border(1.dp, revCardBorder, RoundedCornerShape(12.dp))
        .clickable(onClick = onToggleSmoothReverse)
        .padding(12.dp)
        .testTag("slowmo_smooth_reverse_card"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(if (vel.isReversed) VantaColors.PlayheadNeedle else VantaColors.ControlSurface),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.Replay,
          contentDescription = "Smooth Reverse",
          tint = if (vel.isReversed) VantaColors.DeepInk else VantaColors.SilverPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (vel.isReversed) "Smooth Reverse Active" else "Smooth Reverse",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "32-bit tuned optical-flow backward playback with motion blur",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(if (vel.isReversed) VantaColors.PlayheadNeedle else VantaColors.ControlSurface)
          .padding(horizontal = 10.dp, vertical = 5.dp),
      ) {
        Text(
          text = if (vel.isReversed) "ON" else "ENABLE",
          style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
          color = if (vel.isReversed) VantaColors.DeepInk else VantaColors.AccentBlue,
        )
      }
    }

    // 2. Twixtor / Optical Slow-Mo Quick Speeds
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .background(VantaColors.StudioCanvas)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.SlowMotionVideo, contentDescription = null, tint = VantaColors.AccentBlue, modifier = Modifier.size(16.dp))
          Text("OPTICAL FLOW SLOW-MO (TWIXTOR)", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        }
        Text("%.2fx".format(clip.speed), style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        SlowMoSpeedOptions.forEach { spd ->
          val active = abs(clip.speed - spd) < 0.04f && vel.interpolationMode == FrameInterpolationMode.OPTICAL_FLOW
          StudioChoiceChip(
            label = if (spd < 1f) "${spd}x Flow" else "${spd}x",
            selected = active,
            modifier = Modifier.testTag("slowmo_speed_${(spd * 100).toInt()}"),
          ) {
            onApplyOpticalSlowMo(spd)
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("BLEND", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
        FrameInterpolationMode.entries.forEach { mode ->
          StudioChoiceChip(mode.label, vel.interpolationMode == mode) {
            onUpdateVelocity { it.copy(interpolationMode = mode) }
          }
        }
      }

      CompactSlider(
        label = "Optical Motion Blur",
        valueDisplay = "${(vel.motionBlurAmount * 100).toInt()}%",
        value = vel.motionBlurAmount,
        range = 0f..1f,
      ) { v ->
        onUpdateVelocity { it.copy(motionBlurAmount = v) }
      }
    }

    // 3. CapCut · Alight Motion · AE Speed & Reverse Curve Presets
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("PRO SPEED & REVERSE CURVES", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .clickable(onClick = onOpenBezierGraph)
          .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Default.Tune, contentDescription = null, tint = VantaColors.AccentBlue, modifier = Modifier.size(12.dp))
        Text("Curve Editor", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }
    }

    HighlightedRampPresets.forEach { (preset, summary) ->
      val active = vel.preset == preset
      val rowBg by animateColorAsState(
        targetValue = if (active) VantaColors.AccentBlueMuted.copy(alpha = 0.6f) else VantaColors.StudioCanvas,
        animationSpec = tween(140),
        label = "ramp_bg_${preset.name}",
      )
      val rowBorder by animateColorAsState(
        targetValue = if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder,
        animationSpec = tween(140),
        label = "ramp_border_${preset.name}",
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(rowBg)
          .border(1.dp, rowBorder, RoundedCornerShape(10.dp))
          .clickable { onApplyVelocityPreset(preset) }
          .padding(horizontal = 10.dp, vertical = 8.dp)
          .testTag("slowmo_preset_${preset.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(preset.label, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
          Text(summary, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) VantaColors.SavedGreen.copy(alpha = 0.2f) else VantaColors.ControlSurface)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
          Text(
            text = if (active) "ACTIVE" else "APPLY",
            style = VantaMonoSmallStyle,
            color = if (active) VantaColors.SavedGreen else VantaColors.AccentBlue,
          )
        }
      }
    }
    Spacer(Modifier.height(6.dp))
  }
}
