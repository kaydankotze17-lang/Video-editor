package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.example.vanta.core.model.ExportJobStatus
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BeforeAfterMode
import com.example.vanta.core.model.DiagnosticSeverity
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Part 6 Workflow & VANTA Exclusive Tools (Items 37, 40..45, 47..54).
 */
@Composable
fun WorkflowExclusivesPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  val pro = state.pro
  val uiScope = rememberCoroutineScope()
  var chainName by remember { mutableStateOf("Sakuga Chain") }
  var checkpointLabel by remember { mutableStateOf("Pre-Impact Cut") }
  var blueprintTitle by remember { mutableStateOf("${state.project.name} Blueprint") }
  var showImportChainDialog by remember { mutableStateOf(false) }
  var importChainRaw by remember { mutableStateOf("") }

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 40 & 52. Comparison Mode & Smart Preview
    ProSectionCard(
      title = "40 & 52. Compare Mode & Smart Preview",
      subtitle = pro.smartPreviewStatus.statusLabel,
    ) {
      ProChoiceStrip(BeforeAfterMode.entries, pro.compareMode, { it.label }) { mode ->
        proCtrl.setCompareMode(mode)
      }
      ProActionChip(
        label = if (pro.smartPreviewStatus.enabled) "Smart Preview: ON (1/2 Proxy)" else "Enable Smart Preview",
        active = pro.smartPreviewStatus.enabled,
        onClick = { proCtrl.toggleSmartPreview() },
        tag = "pro_smart_preview_toggle",
        modifier = Modifier.fillMaxWidth(),
      )
    }

    // 37 & 45. Adjustment Layer Presets & Effect Chain Library
    ProSectionCard(
      title = "37 & 45. Adjustment Layers & Effect Chains",
      subtitle = "Apply track-wide look layers or save/share complete clip FX chains",
    ) {
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        pro.customAdjustmentPresets.forEach { adj ->
          ProActionChip(label = "+ Adj: ${adj.name}", onClick = { proCtrl.addAdjustmentLayerPreset(adj) })
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = chainName,
          onValueChange = { chainName = it },
          singleLine = true,
          label = { Text("Chain Name", style = MaterialTheme.typography.labelSmall) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Save Chain",
          enabled = clip != null,
          active = true,
          onClick = { proCtrl.saveSelectedAsEffectChain(chainName) },
        )
      }
      val allChains = (state.project.effectChains + pro.customEffectChains).distinctBy { it.id }
      if (allChains.isNotEmpty()) {
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          allChains.forEach { ch ->
            ProActionChip(label = "Apply: ${ch.name}", enabled = clip != null, onClick = { proCtrl.applyEffectChainPreset(ch) })
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Export Chain JSON",
          enabled = clip != null,
          onClick = { proCtrl.exportSelectedChainJson(chainName) },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Import Chain JSON",
          onClick = { showImportChainDialog = true },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 47, 48, 49, 51. Nerd Motion Exclusives: Impact Sequencer, Motion Match, Look Developer, Motion DNA
    ProSectionCard(
      title = "47-51. Nerd Motion Exclusives",
      subtitle = "Impact Sequencer · Motion Match · Look Developer · Motion DNA",
    ) {
      Text("Impact Sequencer", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        pro.impactPresets.forEach { imp ->
          ProActionChip(label = imp.name, enabled = clip != null, onClick = { proCtrl.applyImpactSequencePreset(imp) })
        }
      }

      Text("Look Developer", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        pro.lookProfiles.forEach { look ->
          ProActionChip(label = look.name, enabled = clip != null, onClick = { proCtrl.applyLookProfile(look) })
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Capture Motion",
          enabled = clip != null,
          onClick = { proCtrl.captureMotionMatchSource() },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Transfer Match",
          enabled = clip != null && pro.motionMatchSourceClipId != null,
          active = pro.motionMatchSourceClipId != null,
          onClick = { proCtrl.applyMotionMatchToSelected() },
          modifier = Modifier.weight(1f),
        )
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Extract Motion DNA",
          onClick = { proCtrl.extractMotionDnaFromProject("${state.project.name} DNA") },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Apply DNA",
          enabled = clip != null && state.project.motionDna != null,
          onClick = { proCtrl.applyProjectMotionDnaToSelected() },
          modifier = Modifier.weight(1f),
        )
      }
      state.project.motionDna?.let { dna ->
        Text(
          text = "${dna.name} · ${dna.bpm} BPM · Avg Cut ${dna.averageCutDurationMs}ms · Shake ${(dna.shakeIndex * 100).toInt()}%",
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
        )
      }
    }

    // 41 & 54. Diagnostics & Export Intelligence
    ProSectionCard(
      title = "41 & 54. Diagnostics & Export Intelligence",
      subtitle = "Verify asset integrity, hardware codecs, storage & RAM before render",
      trailing = {
        ProActionChip(
          label = "Scan All",
          active = true,
          onClick = {
            proCtrl.runDiagnostics()
            proCtrl.refreshExportIntelligence()
          },
          tag = "pro_run_diagnostics_btn",
        )
      },
    ) {
      pro.diagnosticIssues.forEach { issue ->
        val col = when (issue.severity) {
          DiagnosticSeverity.ERROR -> VantaColors.WarningRed
          DiagnosticSeverity.WARNING -> VantaColors.MarkerAmber
          DiagnosticSeverity.INFO -> VantaColors.SavedGreen
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.StudioCanvas)
            .padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(issue.title, style = MaterialTheme.typography.labelMedium, color = col)
            Text(issue.detail, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          }
          if (issue.fixActionId != null && issue.fixLabel != null) {
            ProActionChip(label = issue.fixLabel, onClick = { proCtrl.fixDiagnosticIssue(issue.fixActionId) })
          }
        }
      }
      pro.exportIntelligence?.let { rep ->
        Text("${rep.readinessLabel} · Est ~${rep.estimatedFileSizeMb}MB · ${rep.availableStorageMb}MB free", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        Text(rep.recommendedPresetLabel, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
        rep.warnings.forEach { w ->
          Text("• $w", style = MaterialTheme.typography.labelSmall, color = VantaColors.MarkerAmber)
        }
      }
    }

    // 43. Multi-Job Export Queue
    ProSectionCard(
      title = "43. Export Queue (${pro.exportQueueJobs.size})",
      subtitle = "Queue multiple presets sequentially without blocking edits",
      trailing = {
        ProActionChip(
          label = "+ Queue 1080p",
          active = true,
          onClick = { proCtrl.enqueueExportJob("1080p60 Master", state.exportConfig) },
        )
      },
    ) {
      pro.exportQueueJobs.forEach { job ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.StudioCanvas)
            .padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("${job.presetName} · ${job.status.label}", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text("${job.progressPercent}%", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (job.status == ExportJobStatus.RUNNING) {
              ProActionChip(label = "Pause", onClick = { proCtrl.exportQueueManager.pauseJob(job.id) })
            } else if (job.status == ExportJobStatus.PAUSED) {
              ProActionChip(label = "Resume", active = true, onClick = { proCtrl.exportQueueManager.resumeJob(job.id, uiScope) })
            }
            if (job.status == ExportJobStatus.QUEUED || job.status == ExportJobStatus.RUNNING || job.status == ExportJobStatus.PAUSED) {
              ProActionChip(label = "Cancel", onClick = { proCtrl.exportQueueManager.cancelJob(job.id, uiScope) })
            }
          }
        }
      }
    }

    // 42, 44, 50, 53. History Checkpoints, Blueprints, Layouts, Backups
    ProSectionCard(
      title = "42, 44, 50, 53. History, Blueprints, Layouts & Backups",
      subtitle = "${state.project.historyCheckpoints.size} checkpoints · ${pro.backups.size} backups",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = checkpointLabel,
          onValueChange = { checkpointLabel = it },
          singleLine = true,
          label = { Text("Checkpoint Label", style = MaterialTheme.typography.labelSmall) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.weight(1f),
        )
        ProActionChip(label = "Save CP", active = true, onClick = { proCtrl.createHistoryCheckpoint(checkpointLabel) })
      }
      state.project.historyCheckpoints.takeLast(3).reversed().forEach { cp ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.StudioCanvas)
            .padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(cp.label, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary)
            Text(cp.diffSummary, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
          }
          ProActionChip(label = "Restore", onClick = { proCtrl.restoreHistoryCheckpoint(cp.id) })
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Backup Now",
          onClick = { proCtrl.createBackupSnapshotNow() },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Create Blueprint",
          onClick = { proCtrl.createProjectBlueprint(blueprintTitle, includePrivateMedia = false) },
          modifier = Modifier.weight(1f),
        )
      }

      if (pro.backups.isNotEmpty()) {
        Text("Recent Project Backups", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
        pro.backups.take(3).forEach { bk ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(VantaColors.StudioCanvas)
              .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${bk.projectName} · ${bk.clipCount} clips", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary)
              Text(bk.id, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
            }
            ProActionChip(label = "Restore", onClick = { proCtrl.restoreBackupSnapshot(bk) })
          }
        }
      }

      if (pro.blueprints.isNotEmpty()) {
        Text("Saved Blueprints (${pro.blueprints.size})", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
        pro.blueprints.take(3).forEach { bp ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(VantaColors.StudioCanvas)
              .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(bp.title, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary)
              Text(bp.description, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
            }
            ProActionChip(label = "Load", active = true, onClick = { proCtrl.instantiateBlueprint(bp) })
          }
        }
      }

      ProChoiceStrip(pro.workspaceLayouts, pro.activeLayout, { it.name }) { lay ->
        proCtrl.applyWorkspaceLayout(lay)
      }
    }
  }

  if (showImportChainDialog) {
    AlertDialog(
      onDismissRequest = { showImportChainDialog = false },
      containerColor = VantaColors.PanelHeader,
      title = { Text("Import Effect Chain JSON", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary) },
      text = {
        OutlinedTextField(
          value = importChainRaw,
          onValueChange = { importChainRaw = it },
          minLines = 3,
          maxLines = 6,
          label = { Text("Paste Effect Chain JSON", style = MaterialTheme.typography.labelSmall) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(onClick = {
          if (proCtrl.importEffectChainFromJson(importChainRaw)) {
            importChainRaw = ""
            showImportChainDialog = false
          }
        }) {
          Text("Import & Apply", color = VantaColors.AccentBlue)
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportChainDialog = false }) {
          Text("Cancel", color = VantaColors.SilverSecondary)
        }
      },
    )
  }
}
