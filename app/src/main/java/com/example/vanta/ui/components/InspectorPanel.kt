package com.example.vanta.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.ui.viewmodel.InspectorTab
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlin.math.abs

@Composable
fun InspectorPanel(
  state: VantaStudioUiState,
  onSelectTab: (InspectorTab) -> Unit,
  onUpdateTransform: (
    positionX: Float?,
    positionY: Float?,
    scale: Float?,
    rotationDeg: Float?,
    opacity: Float?,
    blendMode: BlendMode?,
  ) -> Unit,
  onUpdateColor: ((com.example.vanta.core.model.ColorAdjustments) -> com.example.vanta.core.model.ColorAdjustments) -> Unit,
  onUpdateAudio: (
    volumeDb: Float?,
    pitch: Float?,
    fadeInMs: Long?,
    fadeOutMs: Long?,
    noiseGate: Float?,
    isMuted: Boolean?,
  ) -> Unit,
  onUpdateSpeed: (Float) -> Unit,
  onToggleKeyframe: (KeyframedProperty, Float) -> Unit,
  onResetClip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  val rate = state.project.activeSequence.frameRate

  Column(
    modifier = modifier.background(VantaColors.PanelSurface),
  ) {
    // Clean Studio Header & Tabs
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(40.dp)
        .background(VantaColors.PanelHeader)
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        InspectorTab.entries.forEach { tab ->
          val selected = state.inspectorTab == tab
          val tabBg by animateColorAsState(
            if (selected) VantaColors.SilverPrimary else VantaColors.ControlSurface,
            animationSpec = tween(150),
            label = "insp_tab_bg",
          )
          val tabFg by animateColorAsState(
            if (selected) VantaColors.DeepInk else VantaColors.SilverSecondary,
            animationSpec = tween(150),
            label = "insp_tab_fg",
          )
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(tabBg)
              .clickable { onSelectTab(tab) }
              .padding(horizontal = 10.dp, vertical = 5.dp)
              .testTag("inspector_tab_${tab.name.lowercase()}"),
          ) {
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelMedium,
              color = tabFg,
            )
          }
        }
      }

      if (clip != null) {
        IconButton(
          onClick = onResetClip,
          modifier = Modifier
            .size(26.dp)
            .testTag("inspector_reset_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = "Reset Clip Controls",
            tint = VantaColors.SilverSecondary,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }

    if (clip == null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(14.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            tint = VantaColors.SilverMuted,
            modifier = Modifier.size(24.dp),
          )
          Text(
            text = "Effect Controls",
            style = MaterialTheme.typography.titleSmall,
            color = VantaColors.SilverSecondary,
          )
          Text(
            text = "Select a clip on the timeline to adjust Transform, Color, Audio, Speed, and Keyframes.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
        }
      }
    } else {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        // Selected Clip Banner
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = clip.label,
            style = MaterialTheme.typography.titleSmall,
            color = VantaColors.SilverPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "${clip.keyframes.size} KF",
            style = VantaMonoSmallStyle,
            color = if (clip.keyframes.isNotEmpty()) VantaColors.KeyframeDiamond else VantaColors.SilverMuted,
          )
        }

        val frameTicks = Timebase.ticksPerFrame(rate)
        val relPlayhead = (state.playheadTicks - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)

        fun hasKeyframeHere(prop: KeyframedProperty): Boolean = clip.keyframes.any {
          it.property == prop && abs(it.relativeTick - relPlayhead) <= frameTicks / 2
        }

        when (state.inspectorTab) {
          InspectorTab.TRANSFORM -> {
            PropertySliderRow(
              label = "Position X",
              valueDisplay = "${clip.transform.positionX.toInt()} px",
              value = clip.transform.positionX,
              range = -400f..400f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.POSITION_X),
              onValueChange = { onUpdateTransform(it, null, null, null, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.POSITION_X, clip.transform.positionX) },
            )
            PropertySliderRow(
              label = "Position Y",
              valueDisplay = "${clip.transform.positionY.toInt()} px",
              value = clip.transform.positionY,
              range = -400f..400f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.POSITION_Y),
              onValueChange = { onUpdateTransform(null, it, null, null, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.POSITION_Y, clip.transform.positionY) },
            )
            PropertySliderRow(
              label = "Scale",
              valueDisplay = "${(clip.transform.scale * 100).toInt()}%",
              value = clip.transform.scale,
              range = 0.1f..3.0f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.SCALE),
              onValueChange = { onUpdateTransform(null, null, it, null, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.SCALE, clip.transform.scale) },
            )
            PropertySliderRow(
              label = "Rotation",
              valueDisplay = "%.1f°".format(clip.transform.rotationDeg),
              value = clip.transform.rotationDeg,
              range = -180f..180f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.ROTATION),
              onValueChange = { onUpdateTransform(null, null, null, it, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.ROTATION, clip.transform.rotationDeg) },
            )
            PropertySliderRow(
              label = "Opacity",
              valueDisplay = "${(clip.transform.opacity * 100).toInt()}%",
              value = clip.transform.opacity,
              range = 0f..1f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.OPACITY),
              onValueChange = { onUpdateTransform(null, null, null, null, it, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.OPACITY, clip.transform.opacity) },
            )
            BlendModeRow(
              selected = clip.transform.blendMode,
              onSelect = { onUpdateTransform(null, null, null, null, null, it) },
            )
          }

          InspectorTab.COLOR -> {
            PropertySliderRow(
              label = "Exposure",
              valueDisplay = "%+.2f EV".format(clip.color.exposure),
              value = clip.color.exposure,
              range = -2f..2f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.EXPOSURE),
              onValueChange = { v -> onUpdateColor { it.copy(exposure = v) } },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.EXPOSURE, clip.color.exposure) },
            )
            PropertySliderRow(
              label = "Contrast",
              valueDisplay = "${(clip.color.contrast * 100).toInt()}%",
              value = clip.color.contrast,
              range = 0.2f..2f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.CONTRAST),
              onValueChange = { v -> onUpdateColor { it.copy(contrast = v) } },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.CONTRAST, clip.color.contrast) },
            )
            PropertySliderRow(
              label = "Saturation",
              valueDisplay = "${(clip.color.saturation * 100).toInt()}%",
              value = clip.color.saturation,
              range = 0f..2f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.SATURATION),
              onValueChange = { v -> onUpdateColor { it.copy(saturation = v) } },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.SATURATION, clip.color.saturation) },
            )
            PropertySliderRow(
              label = "Temperature",
              valueDisplay = "%+.0f".format(clip.color.temperature * 100f),
              value = clip.color.temperature,
              range = -1f..1f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { v -> onUpdateColor { it.copy(temperature = v) } },
              onToggleKeyframe = null,
            )
            PropertySliderRow(
              label = "Tint",
              valueDisplay = "%+.0f".format(clip.color.tint * 100f),
              value = clip.color.tint,
              range = -1f..1f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { v -> onUpdateColor { it.copy(tint = v) } },
              onToggleKeyframe = null,
            )
          }

          InspectorTab.AUDIO -> {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Mute Clip Audio",
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverSecondary,
              )
              Switch(
                checked = clip.audio.isMuted,
                onCheckedChange = { onUpdateAudio(null, null, null, null, null, it) },
                colors = SwitchDefaults.colors(
                  checkedThumbColor = VantaColors.SilverPrimary,
                  checkedTrackColor = VantaColors.WarningRed,
                ),
              )
            }
            PropertySliderRow(
              label = "Gain",
              valueDisplay = "%+.1f dB".format(clip.audio.volumeDb),
              value = clip.audio.volumeDb,
              range = -36f..12f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { onUpdateAudio(it, null, null, null, null, null) },
              onToggleKeyframe = null,
            )
            PropertySliderRow(
              label = "Pitch",
              valueDisplay = "%.2fx".format(clip.audio.pitch),
              value = clip.audio.pitch,
              range = 0.5f..2.0f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { onUpdateAudio(null, it, null, null, null, null) },
              onToggleKeyframe = null,
            )
            PropertySliderRow(
              label = "Fade In",
              valueDisplay = "${Timebase.ticksToMillis(clip.audio.fadeInTicks)} ms",
              value = Timebase.ticksToMillis(clip.audio.fadeInTicks).toFloat(),
              range = 0f..3000f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { onUpdateAudio(null, null, it.toLong(), null, null, null) },
              onToggleKeyframe = null,
            )
            PropertySliderRow(
              label = "Fade Out",
              valueDisplay = "${Timebase.ticksToMillis(clip.audio.fadeOutTicks)} ms",
              value = Timebase.ticksToMillis(clip.audio.fadeOutTicks).toFloat(),
              range = 0f..3000f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { onUpdateAudio(null, null, null, it.toLong(), null, null) },
              onToggleKeyframe = null,
            )
            PropertySliderRow(
              label = "Noise Gate",
              valueDisplay = "${(clip.audio.noiseGate * 100).toInt()}%",
              value = clip.audio.noiseGate,
              range = 0f..1f,
              hasKeyframeAtPlayhead = null,
              onValueChange = { onUpdateAudio(null, null, null, null, it, null) },
              onToggleKeyframe = null,
            )
          }

          InspectorTab.CLIP -> {
            PropertySliderRow(
              label = "Playback Speed",
              valueDisplay = "%.2fx".format(clip.speed),
              value = clip.speed,
              range = 0.25f..4.0f,
              hasKeyframeAtPlayhead = null,
              onValueChange = onUpdateSpeed,
              onToggleKeyframe = null,
            )
            ClipMetaRow("Track Type", clip.trackType.name)
            ClipMetaRow("Timeline Start", Timebase.formatTimecode(clip.timelineStartTicks, rate))
            ClipMetaRow("Duration", Timebase.formatTimecode(clip.timelineDurationTicks, rate))
            ClipMetaRow("Source In", Timebase.formatTimecode(clip.sourceInTicks, rate))
            ClipMetaRow("Source Out", Timebase.formatTimecode(clip.sourceOutTicks, rate))
            ClipMetaRow("Camera Rig", clip.camera.preset.label)
            ClipMetaRow("Velocity", clip.velocity.preset.label)
            ClipMetaRow("Ripple", if (clip.ripple.enabled) clip.ripple.style.label else "Off")
            ClipMetaRow("FX Stack", "${clip.effects.size} active")
            ClipMetaRow("Group", clip.groupId?.take(8) ?: "None")
            ClipMetaRow("Nested Seq", clip.nestedSequenceId?.take(8) ?: "None")
          }
        }
      }
    }
  }
}

@Composable
private fun PropertySliderRow(
  label: String,
  valueDisplay: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  hasKeyframeAtPlayhead: Boolean?,
  onValueChange: (Float) -> Unit,
  onToggleKeyframe: (() -> Unit)?,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (onToggleKeyframe != null && hasKeyframeAtPlayhead != null) {
          val kfBg by animateColorAsState(
            if (hasKeyframeAtPlayhead) VantaColors.KeyframeDiamond else VantaColors.ControlSurface,
            animationSpec = tween(140),
            label = "kf_bg",
          )
          val kfBorder by animateColorAsState(
            if (hasKeyframeAtPlayhead) VantaColors.KeyframeDiamond else VantaColors.SilverMuted,
            animationSpec = tween(140),
            label = "kf_border",
          )
          val kfScale by animateFloatAsState(
            if (hasKeyframeAtPlayhead) 1.2f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "kf_scale",
          )
          Box(
            modifier = Modifier
              .size(20.dp)
              .clickable(onClick = onToggleKeyframe)
              .testTag("kf_toggle_${label.lowercase().replace(' ', '_')}"),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .scale(kfScale)
                .rotate(45f)
                .background(kfBg)
                .border(1.dp, kfBorder),
            )
          }
        }
        Text(
          text = label,
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverSecondary,
        )
      }
      Text(
        text = valueDisplay,
        style = VantaMonoSmallStyle,
        color = VantaColors.AccentBlue,
      )
    }

    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.height(26.dp),
      colors = SliderDefaults.colors(
        thumbColor = VantaColors.SilverPrimary,
        activeTrackColor = VantaColors.AccentBlue,
        inactiveTrackColor = VantaColors.ControlSurface,
      ),
    )
  }
}

@Composable
private fun BlendModeRow(
  selected: BlendMode,
  onSelect: (BlendMode) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = "Blend Mode",
      style = MaterialTheme.typography.bodySmall,
      color = VantaColors.SilverSecondary,
    )
    Box {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
          .clickable { expanded = true }
          .padding(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text(
          text = selected.label,
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverPrimary,
        )
      }
      DropdownMenu(
        expanded = expanded,
        onDismissRequest = { expanded = false },
        modifier = Modifier
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
      ) {
        BlendMode.entries.forEach { mode ->
          DropdownMenuItem(
            text = {
              Text(mode.label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
            },
            onClick = {
              expanded = false
              onSelect(mode)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun ClipMetaRow(label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    Text(text = value, style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
  }
}
