package com.example.vanta.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.CharacterImpactTransitionConfig
import com.example.vanta.core.model.ClipRole
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.StudioDifficultyMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.timeline.TimelineEngine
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
  onSetImageClipDuration: (String, Long) -> Unit = { _, _ -> },
  onStepImageClipDuration: (String, Double) -> Unit = { _, _ -> },
  onSetClipParent: (String, String?) -> Unit = { _, _ -> },
  onToggleAdjustmentLayer: (String, Boolean) -> Unit = { _, _ -> },
  onSelectKeyframe: (String?) -> Unit = {},
  onToggleKeyframeAtTick: (KeyframedProperty, Long, Float) -> Unit = { _, _, _ -> },
  onMoveKeyframe: (String, String, Long, Float?) -> Unit = { _, _, _, _ -> },
  onUpdateKeyframeCurve: (String, String, InterpolationMode?, Float?, Float?, Float?, Float?) -> Unit = { _, _, _, _, _, _, _ -> },
  onDuplicateKeyframe: (String, String) -> Unit = { _, _ -> },
  onDeleteKeyframe: (String, String) -> Unit = { _, _ -> },
  onCopyOrMoveKeyframeToProperty: (String, String, KeyframedProperty, Boolean) -> Unit = { _, _, _, _ -> },
  onUpdateMask: ((MaskPolygonConfig) -> MaskPolygonConfig) -> Unit = {},
  onAddMaskKeyframe: () -> Unit = {},
  onClearMaskKeyframes: () -> Unit = {},
  onTrackMaskMotion: () -> Unit = {},
  onStepFrames: (Int) -> Unit = {},
  onApplyCharacterImpactPreset: (String) -> Unit = {},
  onUpdateCharacterImpact: ((CharacterImpactTransitionConfig) -> CharacterImpactTransitionConfig) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  val rate = state.project.activeSequence.frameRate
  val visibleTabs = remember(state.difficultyMode) {
    if (state.difficultyMode == StudioDifficultyMode.EASY) {
      listOf(InspectorTab.TRANSFORM, InspectorTab.COLOR, InspectorTab.AUDIO, InspectorTab.CLIP)
    } else {
      InspectorTab.entries
    }
  }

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
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        visibleTabs.forEach { tab ->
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
            val evalPosX = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.POSITION_X, state.playheadTicks)
            val evalPosY = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.POSITION_Y, state.playheadTicks)
            val evalScale = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.SCALE, state.playheadTicks)
            val evalRot = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.ROTATION, state.playheadTicks)
            val evalOpacity = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.OPACITY, state.playheadTicks)

            PropertySliderRow(
              label = "Position X",
              valueDisplay = "${evalPosX.toInt()} px",
              value = evalPosX,
              range = -400f..400f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.POSITION_X),
              onValueChange = { onUpdateTransform(it, null, null, null, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.POSITION_X, evalPosX) },
            )
            PropertySliderRow(
              label = "Position Y",
              valueDisplay = "${evalPosY.toInt()} px",
              value = evalPosY,
              range = -400f..400f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.POSITION_Y),
              onValueChange = { onUpdateTransform(null, it, null, null, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.POSITION_Y, evalPosY) },
            )
            PropertySliderRow(
              label = "Scale",
              valueDisplay = "${(evalScale * 100).toInt()}%",
              value = evalScale,
              range = 0.1f..3.0f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.SCALE),
              onValueChange = { onUpdateTransform(null, null, it, null, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.SCALE, evalScale) },
            )
            PropertySliderRow(
              label = "Rotation",
              valueDisplay = "%.1f°".format(evalRot),
              value = evalRot,
              range = -180f..180f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.ROTATION),
              onValueChange = { onUpdateTransform(null, null, null, it, null, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.ROTATION, evalRot) },
            )
            PropertySliderRow(
              label = "Opacity",
              valueDisplay = "${(evalOpacity * 100).toInt()}%",
              value = evalOpacity,
              range = 0f..1f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.OPACITY),
              onValueChange = { onUpdateTransform(null, null, null, null, it, null) },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.OPACITY, evalOpacity) },
            )
            BlendModeRow(
              selected = clip.transform.blendMode,
              onSelect = { onUpdateTransform(null, null, null, null, null, it) },
            )
          }

          InspectorTab.COLOR -> {
            val evalExp = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.EXPOSURE, state.playheadTicks)
            val evalCon = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CONTRAST, state.playheadTicks)
            val evalSat = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.SATURATION, state.playheadTicks)

            PropertySliderRow(
              label = "Exposure",
              valueDisplay = "%+.2f EV".format(evalExp),
              value = evalExp,
              range = -2f..2f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.EXPOSURE),
              onValueChange = { v -> onUpdateColor { it.copy(exposure = v) } },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.EXPOSURE, evalExp) },
            )
            PropertySliderRow(
              label = "Contrast",
              valueDisplay = "${(evalCon * 100).toInt()}%",
              value = evalCon,
              range = 0.2f..2f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.CONTRAST),
              onValueChange = { v -> onUpdateColor { it.copy(contrast = v) } },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.CONTRAST, evalCon) },
            )
            PropertySliderRow(
              label = "Saturation",
              valueDisplay = "${(evalSat * 100).toInt()}%",
              value = evalSat,
              range = 0f..2f,
              hasKeyframeAtPlayhead = hasKeyframeHere(KeyframedProperty.SATURATION),
              onValueChange = { v -> onUpdateColor { it.copy(saturation = v) } },
              onToggleKeyframe = { onToggleKeyframe(KeyframedProperty.SATURATION, evalSat) },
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

          InspectorTab.MASK -> {
            MaskAndBgInspectorPanel(
              clip = clip,
              onUpdateMask = onUpdateMask,
              onAddMaskKeyframe = onAddMaskKeyframe,
              onClearMaskKeyframes = onClearMaskKeyframes,
              onTrackMaskMotion = onTrackMaskMotion,
              onStepFrames = onStepFrames,
            )
            CharacterImpactTransitionCard(
              clip = clip,
              onApplyPreset = onApplyCharacterImpactPreset,
              onUpdateImpact = onUpdateCharacterImpact,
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

          InspectorTab.CURVES -> CurveGraphEditorPanel(
            clip = clip,
            playheadTicks = state.playheadTicks,
            selectedKeyframeId = state.selectedKeyframeId,
            onSelectKeyframe = onSelectKeyframe,
            onToggleOrAddKeyframeAt = onToggleKeyframeAtTick,
            onMoveKeyframe = { kfId, newTick, newVal -> onMoveKeyframe(clip.id, kfId, newTick, newVal) },
            onUpdateKeyframeCurve = { kfId, mode, inX, inY, outX, outY ->
              onUpdateKeyframeCurve(clip.id, kfId, mode, inX, inY, outX, outY)
            },
            onDuplicateKeyframe = { kfId -> onDuplicateKeyframe(clip.id, kfId) },
            onDeleteKeyframe = { kfId -> onDeleteKeyframe(clip.id, kfId) },
            onCopyOrMoveKeyframeToProperty = { kfId, targetProp, keep ->
              onCopyOrMoveKeyframeToProperty(clip.id, kfId, targetProp, keep)
            },
            modifier = Modifier.height(420.dp),
          )

          InspectorTab.CLIP -> {
            val asset = state.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
            if (asset?.type == MediaType.IMAGE) {
              ImageDurationControlsCard(
                clip = clip,
                onSetDurationTicks = { ticks -> onSetImageClipDuration(clip.id, ticks) },
                onStepSeconds = { delta -> onStepImageClipDuration(clip.id, delta) },
              )
            }
            if (clip.trackType == TrackType.VIDEO) {
              val allSequenceClips = state.project.activeSequence.tracks
                .flatMap { it.clips }
                .filter { it.id != clip.id && it.trackType == TrackType.VIDEO }
              LayerParentAndRoleCard(
                clip = clip,
                candidateParents = allSequenceClips,
                onSetClipParent = { parentId -> onSetClipParent(clip.id, parentId) },
                onToggleAdjustmentLayer = { enabled -> onToggleAdjustmentLayer(clip.id, enabled) },
              )
            }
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
            if (clip.overlayPresetId != null) {
              ClipMetaRow("Overlay Preset", clip.overlayPresetId)
            }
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
              .size(34.dp)
              .clickable(onClick = onToggleKeyframe)
              .testTag("kf_toggle_${label.lowercase().replace(' ', '_')}"),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .size(10.dp)
                .scale(kfScale)
                .rotate(45f)
                .background(kfBg)
                .border(1.2.dp, kfBorder),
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
private fun ImageDurationControlsCard(
  clip: TimelineClip,
  onSetDurationTicks: (Long) -> Unit,
  onStepSeconds: (Double) -> Unit,
) {
  val currentSec = Timebase.ticksToSeconds(clip.timelineDurationTicks)
  var secInput by remember(clip.id, clip.timelineDurationTicks) {
    mutableStateOf("%.2f".format(currentSec))
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "IMAGE DURATION",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = VantaColors.AccentBlue,
      )
      Text(
        text = "%.2fs".format(currentSec),
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverPrimary,
        modifier = Modifier.testTag("image_duration_readout"),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .height(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .clickable { onStepSeconds(-0.5) }
          .padding(horizontal = 10.dp)
          .testTag("image_duration_minus_05"),
        contentAlignment = Alignment.Center,
      ) {
        Text("-0.5s", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }

      OutlinedTextField(
        value = secInput,
        onValueChange = { secInput = it },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = VantaMonoSmallStyle.copy(color = VantaColors.SilverPrimary),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.AccentBlue,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedContainerColor = VantaColors.PanelSurface,
          unfocusedContainerColor = VantaColors.PanelSurface,
        ),
        modifier = Modifier
          .weight(1f)
          .height(44.dp)
          .testTag("image_duration_input"),
      )

      Box(
        modifier = Modifier
          .height(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .clickable { onStepSeconds(0.5) }
          .padding(horizontal = 10.dp)
          .testTag("image_duration_plus_05"),
        contentAlignment = Alignment.Center,
      ) {
        Text("+0.5s", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }

      Box(
        modifier = Modifier
          .height(34.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.AccentBlue)
          .clickable {
            val parsed = secInput.trim().toDoubleOrNull()
            if (parsed != null && parsed > 0.0) {
              onSetDurationTicks(Timebase.secondsToTicks(parsed))
            }
          }
          .padding(horizontal = 10.dp)
          .testTag("image_duration_apply"),
        contentAlignment = Alignment.Center,
      ) {
        Text("Set", style = MaterialTheme.typography.labelSmall, color = VantaColors.DeepInk, fontWeight = FontWeight.Bold)
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      listOf(1.0, 2.0, 3.0, 5.0, 8.0).forEach { presetSec ->
        val active = abs(currentSec - presetSec) < 0.05
        Box(
          modifier = Modifier
            .weight(1f)
            .height(28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) VantaColors.AccentBlue.copy(alpha = 0.22f) else VantaColors.PanelHeader)
            .border(
              1.dp,
              if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder,
              RoundedCornerShape(7.dp),
            )
            .clickable { onSetDurationTicks(Timebase.secondsToTicks(presetSec)) },
          contentAlignment = Alignment.Center,
        ) {
          Text("${presetSec.toInt()}s", style = VantaMonoSmallStyle, color = if (active) VantaColors.AccentBlue else VantaColors.SilverSecondary)
        }
      }
    }
  }
}

@Composable
private fun LayerParentAndRoleCard(
  clip: TimelineClip,
  candidateParents: List<TimelineClip>,
  onSetClipParent: (String?) -> Unit,
  onToggleAdjustmentLayer: (Boolean) -> Unit,
) {
  var parentMenuOpen by remember { mutableStateOf(false) }
  val activeParent = candidateParents.firstOrNull { it.id == clip.parentClipId }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = "LAYER & PARENTING",
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = VantaColors.AccentBlue,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "Adjustment Layer",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "Cascade effects & color to lower tracks",
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.SilverMuted,
        )
      }
      Switch(
        checked = clip.clipRole == ClipRole.ADJUSTMENT_LAYER,
        onCheckedChange = onToggleAdjustmentLayer,
        modifier = Modifier.testTag("clip_adjustment_layer_switch"),
        colors = SwitchDefaults.colors(
          checkedThumbColor = VantaColors.SilverPrimary,
          checkedTrackColor = VantaColors.AccentBlue,
        ),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Parent Layer",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverSecondary,
      )
      Box {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.ControlSurface)
            .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
            .clickable { parentMenuOpen = true }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("clip_parent_selector"),
        ) {
          Text(
            text = activeParent?.label ?: "Unlinked (None)",
            style = MaterialTheme.typography.bodySmall,
            color = if (activeParent != null) VantaColors.AccentBlue else VantaColors.SilverPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        DropdownMenu(
          expanded = parentMenuOpen,
          onDismissRequest = { parentMenuOpen = false },
          modifier = Modifier
            .background(VantaColors.PanelHeader)
            .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
        ) {
          DropdownMenuItem(
            text = { Text("Unlinked (None)", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary) },
            onClick = {
              parentMenuOpen = false
              onSetClipParent(null)
            },
          )
          candidateParents.forEach { candidate ->
            DropdownMenuItem(
              text = {
                Text(
                  text = "${candidate.label} (${if (candidate.id == clip.parentClipId) "Linked" else "Layer"})",
                  style = MaterialTheme.typography.bodySmall,
                  color = if (candidate.id == clip.parentClipId) VantaColors.AccentBlue else VantaColors.SilverPrimary,
                )
              },
              onClick = {
                parentMenuOpen = false
                onSetClipParent(candidate.id)
              },
            )
          }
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
