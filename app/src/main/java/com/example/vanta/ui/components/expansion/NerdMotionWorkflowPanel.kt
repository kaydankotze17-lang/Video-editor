package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BatchClipEditSpec
import com.example.vanta.core.model.BeforeAfterMode
import com.example.vanta.core.model.CutOverhangMode
import com.example.vanta.core.model.SceneAssemblyMode
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.workflow.WorkflowProEngine
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Nerd Motion Workflow Pro Panel (Features 1..10).
 */
@Composable
fun NerdMotionWorkflowPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val suite = proCtrl.suite
  val clip = state.primarySelectedClip
  val pro = state.pro
  val project = state.project
  val assets = project.mediaPool

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 1. Multi-Cam Editing & Cross-Correlation Sync
    ProSectionCard(
      title = "1. Multi-Cam Sync & Angle Bank",
      subtitle = "Select 2+ clips to align by waveform cross-correlation and switch camera angles",
      trailing = {
        ProActionChip(
          label = "Sync Multi-Cam",
          enabled = state.selectedClipIds.size >= 2,
          onClick = { suite.syncSelectedMultiCam() },
          tag = "nm_multicam_sync_btn",
        )
      },
    ) {
      if (project.multiCamGroups.isEmpty()) {
        Text("No multi-cam banks yet. Select 2+ clips and tap Sync Multi-Cam.", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
      } else {
        project.multiCamGroups.takeLast(2).forEach { grp ->
          Text(
            text = "${grp.name} · ${(grp.syncConfidence * 100).toInt()}% sync match",
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverSecondary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            grp.clipIds.forEachIndexed { idx, cid ->
              ProActionChip(
                label = "Cam ${idx + 1}",
                active = grp.activeClipId == cid,
                onClick = { suite.switchMultiCamAngle(grp.id, cid) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }
    }

    // 2 & 9. J-Cut / L-Cut & Dual Rolling Trim
    ProSectionCard(
      title = "2 & 9. J/L-Cut Overhangs & Dual Rolling Trim",
      subtitle = if (clip != null) "Active: ${clip.label} (${clip.jlCut.mode.label})" else "Select a clip for audio overhang or rolling trim",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CutOverhangMode.entries.forEach { mode ->
          ProActionChip(
            label = mode.label,
            active = clip?.jlCut?.mode == mode,
            enabled = clip != null,
            onClick = { suite.applyJlCut(mode, leadMs = 550L, trailMs = 550L) },
            modifier = Modifier.weight(1f),
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Roll Trim -100ms",
          enabled = clip != null,
          onClick = { suite.applyDualRollingTrim(-100L) },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Roll Trim +100ms",
          enabled = clip != null,
          onClick = { suite.applyDualRollingTrim(100L) },
          modifier = Modifier.weight(1f),
        )
      }
      Text("6. Nested & Compound Sequences", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Nest Selected",
          enabled = clip != null || state.selectedClipIds.isNotEmpty(),
          onClick = { proCtrl.createCompoundClipFromSelection() },
          tag = "nm_nest_selected_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Open Nested",
          enabled = clip?.nestedSequenceId != null,
          onClick = { proCtrl.openSelectedCompoundClip() },
          tag = "nm_open_nested_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Flatten Nested",
          enabled = clip?.nestedSequenceId != null,
          onClick = { suite.flattenSelectedNestedClip() },
          tag = "nm_flatten_nested_btn",
          modifier = Modifier.weight(1f),
        )
      }
      if (project.sequenceStack.size > 1) {
        ProActionChip(
          label = "Exit Nested Sequence (Parent)",
          active = true,
          onClick = { proCtrl.exitCompoundClip() },
          tag = "nm_exit_nested_btn",
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 3 & 4. Scene Assembly & Dual Preview Comparison
    ProSectionCard(
      title = "3 & 4. Scene Assembly & Dual Preview Compare",
      subtitle = "Assemble clips from media pool or toggle A/B comparison in monitor",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SceneAssemblyMode.entries.forEach { mode ->
          ProActionChip(
            label = mode.label,
            enabled = assets.isNotEmpty(),
            onClick = { suite.runSceneAssembly(mode) },
            modifier = Modifier.weight(1f),
          )
        }
      }
      ProChoiceStrip(BeforeAfterMode.entries, pro.compareMode, { it.label }) { mode ->
        proCtrl.setCompareMode(mode)
      }
    }

    // 5. Source Monitor Pre-Trim & Insert/Overwrite
    val selectedSourceAsset = assets.firstOrNull { it.id == pro.sourceMonitor.assetId } ?: assets.firstOrNull()
    val maxMs = selectedSourceAsset?.let { Timebase.ticksToMillis(it.durationTicks).coerceAtLeast(300L) } ?: 3000L
    val inMs = Timebase.ticksToMillis(pro.sourceMonitor.sourceInTicks).coerceIn(0L, maxMs - 100L)
    val outMs = Timebase.ticksToMillis(pro.sourceMonitor.sourceOutTicks.takeIf { it > pro.sourceMonitor.sourceInTicks } ?: selectedSourceAsset?.durationTicks ?: 2_000_000L)
      .coerceIn(inMs + 100L, maxMs)

    ProSectionCard(
      title = "5. Source Monitor Pre-Trim",
      subtitle = selectedSourceAsset?.displayName ?: "Import media to preview In/Out range before committing",
      trailing = {
        ProActionChip(
          label = if (pro.sourceMonitor.insertOverwrite) "Mode: Overwrite" else "Mode: Insert",
          active = pro.sourceMonitor.insertOverwrite,
          onClick = { suite.updateSourceMonitor { it.copy(insertOverwrite = !it.insertOverwrite) } },
        )
      },
    ) {
      if (selectedSourceAsset != null) {
        ProChoiceStrip(assets, selectedSourceAsset, { it.displayName.take(14) }) { picked ->
          suite.updateSourceMonitor {
            it.copy(assetId = picked.id, sourceInTicks = 0L, sourceOutTicks = picked.durationTicks)
          }
        }
        ProSliderRow("Source In", inMs.toFloat(), 0f..(maxMs - 100L).toFloat(), "${inMs}ms") { v ->
          suite.updateSourceMonitor { it.copy(assetId = selectedSourceAsset.id, sourceInTicks = Timebase.millisToTicks(v.toLong()), sourceOutTicks = Timebase.millisToTicks(outMs)) }
        }
        ProSliderRow("Source Out", outMs.toFloat(), (inMs + 100L).toFloat()..maxMs.toFloat(), "${outMs}ms") { v ->
          suite.updateSourceMonitor { it.copy(assetId = selectedSourceAsset.id, sourceInTicks = Timebase.millisToTicks(inMs), sourceOutTicks = Timebase.millisToTicks(v.toLong())) }
        }
        ProActionChip(
          label = if (pro.sourceMonitor.insertOverwrite) "Overwrite onto Playhead" else "Ripple Insert at Playhead",
          onClick = {
            suite.updateSourceMonitor {
              it.copy(assetId = selectedSourceAsset.id, sourceInTicks = Timebase.millisToTicks(inMs), sourceOutTicks = Timebase.millisToTicks(outMs))
            }
            suite.commitSourceMonitorToTimeline()
          },
          tag = "nm_source_commit_btn",
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 7 & 8. Property-Preserving Clip Replacement & Batch Multi-Clip Edit
    ProSectionCard(
      title = "7 & 8. Clip Replace & Batch Multi-Clip Edit",
      subtitle = "Swap source footage preserving all FX/keyframes, or batch-adjust selected clips",
    ) {
      if (clip != null && assets.size >= 2) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          assets.filter { it.id != clip.mediaAssetId }.take(3).forEach { alt ->
            ProActionChip(
              label = "Replace -> ${alt.displayName.take(11)}",
              onClick = { suite.replaceSelectedClipMedia(alt) },
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Batch 1.15x Speed",
          onClick = { suite.applyBatchEdit(BatchClipEditSpec(speedMultiplier = 1.15f)) },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Batch +0.15 Exp",
          onClick = { suite.applyBatchEdit(BatchClipEditSpec(exposureDelta = 0.15f)) },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Batch 1.12x Con",
          onClick = { suite.applyBatchEdit(BatchClipEditSpec(contrastMultiplier = 1.12f)) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 10. Searchable Edit History
    var historyFilter by remember(pro.historySearchQuery) { mutableStateOf(pro.historySearchQuery) }
    val matchingHistory = WorkflowProEngine.searchHistory(project.historyCheckpoints, historyFilter)
    ProSectionCard(
      title = "10. Searchable Edit History",
      subtitle = "${matchingHistory.size} matching checkpoint(s) of ${project.historyCheckpoints.size}",
    ) {
      OutlinedTextField(
        value = historyFilter,
        onValueChange = {
          historyFilter = it
          suite.setHistorySearchQuery(it)
        },
        label = { Text("Filter checkpoints by action or diff") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("nm_history_search_input"),
      )
      matchingHistory.take(5).forEach { cp ->
        ProActionChip(
          label = "Restore: ${cp.label} (${cp.diffSummary})",
          onClick = { proCtrl.restoreHistoryCheckpoint(cp.id) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}
