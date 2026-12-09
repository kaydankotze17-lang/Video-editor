package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.ReferenceViewMode
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.timeline.SearchResultKind
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Combines Part 1 Systems (Automatic Beat Cutting, Freeze Frame Studio, Reverse Editing,
 * Compound Clips) + Part 6 Search & Reference Video Panel (Items 2, 3, 4, 5, 38, 39).
 */
@Composable
fun BeatFreezeReverseSearchPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  onPickReferenceVideo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val pro = state.pro
  val seq = state.project.activeSequence
  val clip = state.primarySelectedClip

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 2. Automatic Beat Cutting
    ProSectionCard(
      title = "Automatic Beat Cutting",
      subtitle = "BPM ${seq.beatGrid.estimatedBpm} · ${seq.beatGrid.events.size} beat events · ${pro.beatSuggestions.count { it.isAccepted }} cut(s) armed",
      trailing = {
        ProActionChip(
          label = "Analyze Beats",
          active = true,
          onClick = { proCtrl.analyzeSequenceBeatGrid() },
          tag = "pro_analyze_beats",
        )
      },
    ) {
      ProChoiceStrip(
        items = BeatCutCadence.entries,
        selected = pro.beatCadence,
        labelOf = { it.label },
        onSelect = { proCtrl.setBeatCadence(it) },
      )
      if (pro.beatCadence == BeatCutCadence.CUSTOM_INTENSITY) {
        ProSliderRow(
          label = "Beat Intensity Threshold",
          value = pro.beatIntensityThreshold,
          valueRange = 0.35f..0.95f,
          valueText = "${(pro.beatIntensityThreshold * 100).toInt()}%",
          onValueChange = { proCtrl.setBeatCadence(BeatCutCadence.CUSTOM_INTENSITY, it) },
        )
      }
      if (pro.beatSuggestions.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          pro.beatSuggestions.take(8).forEach { s ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(VantaColors.StudioCanvas)
                .clickable { proCtrl.toggleBeatSuggestion(s.id) }
                .padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Checkbox(
                checked = s.isAccepted,
                onCheckedChange = { proCtrl.toggleBeatSuggestion(s.id) },
                colors = CheckboxDefaults.colors(checkedColor = VantaColors.AccentBlue),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "[${s.type.label}] ${s.label}",
                  style = MaterialTheme.typography.labelSmall,
                  color = VantaColors.SilverPrimary,
                )
                Text(
                  text = Timebase.formatCompactDuration(s.tick),
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                )
              }
              ProActionChip(
                label = "Apply",
                enabled = clip != null,
                onClick = { proCtrl.applyBeatSuggestionAction(s) },
                tag = "pro_apply_beat_${s.type.name.lowercase()}",
              )
            }
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProActionChip(
          label = "Split @ Accepted Beats",
          enabled = clip != null && pro.beatSuggestions.any { it.isAccepted },
          active = true,
          onClick = { proCtrl.applyAcceptedBeatCutsToSelected() },
          tag = "pro_apply_beat_cuts",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Arrange to Beats",
          enabled = clip != null,
          onClick = { proCtrl.arrangeSelectedClipsToBeats() },
          tag = "pro_arrange_to_beats",
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 3. Freeze Frame Studio
    ProSectionCard(
      title = "Freeze Frame Studio",
      subtitle = if (clip?.isFreezeFrame == true) "Editing Freeze Frame (${Timebase.ticksToMillis(clip.timelineDurationTicks)}ms)" else "Hold frame at playhead with animated zoom",
    ) {
      ProSliderRow(
        label = "Freeze Duration",
        value = pro.freezeDurationMs.toFloat(),
        valueRange = 300f..6000f,
        valueText = "${pro.freezeDurationMs} ms",
        onValueChange = { proCtrl.setFreezeDurationMs(it.toLong()) },
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProActionChip(
          label = "Freeze @ Playhead",
          enabled = clip != null,
          active = true,
          onClick = { proCtrl.createFreezeFrameAtPlayhead() },
          tag = "pro_freeze_at_playhead",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Apply Length",
          enabled = clip?.isFreezeFrame == true,
          onClick = { proCtrl.resizeSelectedFreezeFrame(pro.freezeDurationMs) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 4. Reverse Editing
    ProSectionCard(
      title = "Independent Reverse Editing",
      subtitle = "Video and audio reverse independently with cached PCM WAV reverse playback",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProActionChip(
          label = if (clip?.velocity?.isReversed == true) "Video: Reversed" else "Reverse Video",
          enabled = clip != null,
          active = clip?.velocity?.isReversed == true,
          onClick = { proCtrl.toggleVideoReverseIndependent() },
          tag = "pro_reverse_video_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = when {
            pro.isBuildingReversedAudio -> "Caching WAV..."
            clip?.audioPro?.isAudioReversed == true -> "Audio: Reversed"
            else -> "Reverse Audio"
          },
          enabled = clip != null && !pro.isBuildingReversedAudio,
          active = clip?.audioPro?.isAudioReversed == true,
          onClick = { proCtrl.toggleAudioReverseIndependent() },
          tag = "pro_reverse_audio_btn",
          modifier = Modifier.weight(1f),
        )
      }
      ProActionChip(
        label = "Reverse 1s Sub-Section @ Playhead",
        enabled = clip != null,
        onClick = { proCtrl.createReversedSubSectionAroundPlayhead(500L) },
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // 5. Advanced Compound Clips
    val compoundSequences = state.project.sequences.filter { it.id != "main_seq" }
    ProSectionCard(
      title = "Compound Clips (Nested Comps)",
      subtitle = "Depth ${state.project.sequenceStack.size} · ${compoundSequences.size} nested sequence(s)",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Make Compound",
          enabled = state.selectedClipIds.isNotEmpty() || clip != null,
          onClick = { proCtrl.createCompoundClipFromSelection() },
          tag = "pro_create_compound",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Open Tracks",
          enabled = clip?.nestedSequenceId != null,
          active = clip?.nestedSequenceId != null,
          onClick = { proCtrl.openSelectedCompoundClip() },
          tag = "pro_open_compound",
          modifier = Modifier.weight(1f),
        )
        if (state.project.sequenceStack.size > 1) {
          ProActionChip(
            label = "Exit Comp",
            active = true,
            accent = VantaColors.MarkerAmber,
            onClick = { proCtrl.exitCompoundClip() },
            tag = "pro_exit_compound",
          )
        }
      }
      if (compoundSequences.isNotEmpty()) {
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          compoundSequences.forEach { ns ->
            ProActionChip(
              label = "+ Reuse ${ns.name}",
              onClick = { proCtrl.reuseCompoundSequence(ns.id) },
            )
          }
        }
      }
    }

    // 38. Timeline Search
    ProSectionCard(
      title = "Timeline Search",
      subtitle = "Find clips, audio, effects, markers, keyframes, or nodes and jump",
    ) {
      OutlinedTextField(
        value = pro.timelineSearchQuery,
        onValueChange = { proCtrl.updateTimelineSearch(it) },
        placeholder = { Text("Search timeline...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.AccentBlue,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedTextColor = VantaColors.SilverPrimary,
          unfocusedTextColor = VantaColors.SilverPrimary,
        ),
        modifier = Modifier.fillMaxWidth().testTag("pro_timeline_search_input"),
      )
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ProActionChip(
          label = "All",
          active = pro.timelineSearchFilter == null,
          onClick = { proCtrl.updateTimelineSearch(pro.timelineSearchQuery, null) },
        )
        SearchResultKind.entries.forEach { kind ->
          ProActionChip(
            label = kind.label,
            active = pro.timelineSearchFilter == kind,
            onClick = { proCtrl.updateTimelineSearch(pro.timelineSearchQuery, kind) },
          )
        }
      }
      pro.timelineSearchResults.take(6).forEach { res ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.StudioCanvas)
            .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(6.dp))
            .clickable { proCtrl.jumpToSearchResult(res.id) }
            .padding(horizontal = 10.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${res.kind.label}: ${res.title}", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text(res.subtitle, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          }
          Text(Timebase.formatCompactDuration(res.jumpTick), style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        }
      }
    }

    // 39. Reference Video Panel
    val ref = state.project.referenceMedia
    ProSectionCard(
      title = "Reference Video Panel",
      subtitle = if (ref.uriString.isNullOrBlank()) "Compare pacing against an AMV/edit reference" else "${ref.displayName} (${ref.markers.size} markers)",
      trailing = {
        ProActionChip(
          label = if (ref.uriString.isNullOrBlank()) "Pick Ref" else "Replace Ref",
          active = true,
          onClick = onPickReferenceVideo,
          tag = "pro_pick_reference_btn",
        )
      },
    ) {
      if (!ref.uriString.isNullOrBlank()) {
        ProChoiceStrip(
          items = ReferenceViewMode.entries,
          selected = ref.viewMode,
          labelOf = { it.label },
          onSelect = { mode -> proCtrl.updateReferenceMedia { it.copy(viewMode = mode) } },
        )
        ProSliderRow(
          label = "Overlay Opacity",
          value = ref.overlayOpacity,
          valueRange = 0.1f..0.95f,
          valueText = "${(ref.overlayOpacity * 100).toInt()}%",
          onValueChange = { op -> proCtrl.updateReferenceMedia { it.copy(overlayOpacity = op) } },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ProActionChip(
            label = "+ Ref Marker @ Playhead",
            onClick = { proCtrl.addReferenceMarker("Sync Cue") },
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "Offset +100ms",
            onClick = { proCtrl.updateReferenceMedia { it.copy(syncOffsetTicks = it.syncOffsetTicks + Timebase.millisToTicks(100L)) } },
          )
        }
      }
    }
  }
}
