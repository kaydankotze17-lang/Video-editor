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
import com.example.vanta.core.model.ShortcutProfile
import com.example.vanta.engine.exclusives.CreatorHealthSandboxEngine
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Nerd Motion Creator Workflow (81..90) & Exclusives Lab (91..100).
 */
@Composable
fun NerdMotionCreatorLabPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val suite = proCtrl.suite
  val project = state.project
  val clip = state.primarySelectedClip
  val meta = project.creatorMeta
  val pro = state.pro

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 81 & 82. Project Notes & Clip Notes
    var projectNotesDraft by remember(project.id, meta.projectNotes) { mutableStateOf(meta.projectNotes) }
    var clipNoteDraft by remember(clip?.id, clip?.clipNote) { mutableStateOf(clip?.clipNote.orEmpty()) }
    ProSectionCard(
      title = "81 & 82. Project & Clip Notes",
      subtitle = "Saved non-destructively inside .vanta.json project metadata",
    ) {
      OutlinedTextField(
        value = projectNotesDraft,
        onValueChange = { projectNotesDraft = it },
        label = { Text("Project Production Notes") },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("nm_project_notes_input"),
      )
      ProActionChip(
        label = "Save Project Notes",
        onClick = { suite.updateProjectNotes(projectNotesDraft) },
        modifier = Modifier.fillMaxWidth(),
      )
      if (clip != null) {
        OutlinedTextField(
          value = clipNoteDraft,
          onValueChange = { clipNoteDraft = it },
          label = { Text("Note for Clip: ${clip.label}") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        ProActionChip(
          label = "Save Clip Note",
          onClick = { suite.updateSelectedClipNote(clipNoteDraft) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 83 & 84. Integrated Storyboard & Shot List Manager
    var sbTitle by remember { mutableStateOf("") }
    var shotDesc by remember { mutableStateOf("") }
    ProSectionCard(
      title = "83 & 84. Storyboard & Shot List Manager",
      subtitle = "${meta.storyboard.size} storyboard card(s) · ${meta.shotList.count { it.completed }}/${meta.shotList.size} shots completed",
      trailing = {
        ProActionChip(
          label = "Sync Timeline",
          onClick = { suite.syncStoryboardFromTimeline() },
          tag = "nm_sync_storyboard_btn",
        )
      },
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = sbTitle,
          onValueChange = { sbTitle = it },
          label = { Text("New Storyboard Card") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "+ Card",
          onClick = {
            suite.addStoryboardCard(sbTitle, "Beat beat cut")
            sbTitle = ""
          },
        )
      }
      meta.storyboard.take(4).forEach { card ->
        Text("• ${card.title} (${card.durationMs}ms) ${card.sceneNote}", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = shotDesc,
          onValueChange = { shotDesc = it },
          label = { Text("Add Shot List Item") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "+ Shot",
          onClick = {
            suite.addShotListItem("", shotDesc, "MS")
            shotDesc = ""
          },
        )
      }
      meta.shotList.take(5).forEach { item ->
        ProActionChip(
          label = "${if (item.completed) "✓" else "○"} ${item.shotCode} [${item.shotType}]: ${item.description}",
          active = item.completed,
          onClick = { suite.toggleShotCompleted(item.id) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 85, 86, 87, 88, 98. Dependency Graph, Unused/Duplicate Media, Size & Project Health Report
    val health = pro.healthReport ?: CreatorHealthSandboxEngine.analyzeProjectHealth(project)
    val deps = CreatorHealthSandboxEngine.buildDependencyGraph(project)
    ProSectionCard(
      title = "85-88 & 98. Health Report, Size & Dependency Graph",
      subtitle = "Score ${health.overallScore}/100 · Media ${"%.2f".format(health.estimatedMediaMb)} MB · Project JSON ${"%.1f".format(health.estimatedProjectJsonKb)} KB",
      trailing = {
        ProActionChip(
          label = "Scan Health",
          onClick = { suite.refreshHealthReport() },
          tag = "nm_health_scan_btn",
        )
      },
    ) {
      Text(
        text = "Unused Media: ${health.unusedMediaIds.size} · Duplicate Groups: ${health.duplicateMediaGroups.size} · Dependency Links: ${deps.size}",
        style = VantaMonoSmallStyle,
        color = VantaColors.MarkerAmber,
      )
      health.recommendations.forEach { rec ->
        Text("• $rec", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      }
      if (health.unusedMediaIds.isNotEmpty()) {
        ProActionChip(
          label = "Purge ${health.unusedMediaIds.size} Unused Media Item(s)",
          onClick = { suite.purgeUnusedMedia() },
          accent = VantaColors.WarningRed,
          modifier = Modifier.fillMaxWidth(),
        )
      }
      deps.take(4).forEach { edge ->
        Text("${edge.assetName} -> ${edge.sequenceName} (${edge.roleLabel})", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      }
    }

    // 89, 90, 91. Asset Metadata, Shortcut Profiles & Session Restore
    val targetAsset = project.mediaPool.firstOrNull()
    var reelDraft by remember(targetAsset?.id) {
      mutableStateOf(targetAsset?.let { meta.assetMetaOverrides[it.id]?.reelName }.orEmpty())
    }
    var tagsDraft by remember(targetAsset?.id) {
      mutableStateOf(targetAsset?.let { meta.assetMetaOverrides[it.id]?.tags?.joinToString(", ") }.orEmpty())
    }
    ProSectionCard(
      title = "89-91. Metadata, Shortcut Profile & Session",
      subtitle = "Profile: ${meta.shortcutProfile.label}",
      trailing = {
        ProActionChip(
          label = "Save Session",
          onClick = { suite.saveSessionSnapshot() },
        )
      },
    ) {
      ProChoiceStrip(ShortcutProfile.entries, meta.shortcutProfile, { it.label }) { profile ->
        suite.selectShortcutProfile(profile)
      }
      if (targetAsset != null) {
        Text("Editing Metadata for: ${targetAsset.displayName}", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedTextField(
            value = reelDraft,
            onValueChange = { reelDraft = it },
            label = { Text("Reel") },
            singleLine = true,
            modifier = Modifier.weight(0.45f),
          )
          OutlinedTextField(
            value = tagsDraft,
            onValueChange = { tagsDraft = it },
            label = { Text("Tags (csv)") },
            singleLine = true,
            modifier = Modifier.weight(0.55f),
          )
        }
        ProActionChip(
          label = "Save Asset Metadata",
          onClick = { suite.setAssetMetadataOverride(targetAsset.id, reelDraft, tagsDraft, "") },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 92, 93, 94 & 96. Nerd Motion Exclusives: Reference Comparison, Style DNA, Smart Scene Builder & Extraction Lab
    ProSectionCard(
      title = "92-94 & 96. Reference Lab, Style DNA & Asset Extraction",
      subtitle = "Compare A/B · Fingerprint Style DNA · Smart Build · Extract PNG",
    ) {
      // 92. Reference Comparison Lab
      Text(
        text = "92. Compare Mode (${pro.compareMode.label}) · Beat Grid ${project.activeSequence.beatGrid.estimatedBpm} BPM",
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverSecondary,
      )
      ProChoiceStrip(
        com.example.vanta.core.model.BeforeAfterMode.entries,
        pro.compareMode,
        { it.label },
      ) { mode ->
        proCtrl.setCompareMode(mode)
      }
      if (pro.compareMode == com.example.vanta.core.model.BeforeAfterMode.SPLIT_SCREEN) {
        ProSliderRow("Split Ratio", pro.compareSplitRatio, 0.1f..0.9f, "${(pro.compareSplitRatio * 100).toInt()}%") { r ->
          proCtrl.setCompareMode(pro.compareMode, r)
        }
      }

      // 93. Extended Style DNA Fingerprinting
      val dna = project.motionDna
      Text(
        text = dna?.let {
          "93. DNA '${it.name}': ${it.bpm} BPM · ${it.averageCutDurationMs}ms avg · Con ${"%.2f".format(it.contrastBias)}"
        } ?: "93. Style DNA: Not extracted yet",
        style = VantaMonoSmallStyle,
        color = VantaColors.AccentBlue,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Extract Style DNA",
          onClick = { proCtrl.extractMotionDnaFromProject("${project.name} DNA") },
          tag = "nm_extract_dna_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Apply DNA All",
          onClick = { suite.applyStyleDnaToTimeline() },
          tag = "nm_apply_dna_all_btn",
          modifier = Modifier.weight(1f),
        )
      }

      // 94 & 96. Smart Scene Builder + Asset Extraction Lab
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "94. Smart Scene Build",
          enabled = project.mediaPool.isNotEmpty(),
          onClick = { suite.smartBuildSceneFromShots() },
          tag = "nm_smart_scene_build_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "96. Extract PNG Frame",
          enabled = clip != null,
          onClick = { suite.extractSelectedClipStillFrame() },
          tag = "nm_extract_png_btn",
          modifier = Modifier.weight(1f),
        )
      }
      pro.extractedAssetMessage?.let { msg ->
        Text("Extraction: $msg", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      }
    }

    // 95 & 97. Render Pass Inspector & Workflow Macros
    val passes = CreatorHealthSandboxEngine.inspectRenderPasses(clip)
    ProSectionCard(
      title = "95 & 97. Render Pass Inspector & Macro Automation",
      subtitle = "Inspect real frame pipeline stages & execute 1-tap multi-step macros",
    ) {
      passes.forEach { row ->
        Text(
          text = "${row.stageIndex}. ${row.passName} [${row.status}] — ${row.summary}",
          style = VantaMonoSmallStyle,
          color = if (row.active) VantaColors.SilverPrimary else VantaColors.SilverMuted,
        )
      }
      Text("Workflow Macros (Runs on selected clips)", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      CreatorHealthSandboxEngine.builtInMacros.forEach { macro ->
        ProActionChip(
          label = "Run Macro: ${macro.name} (${macro.description})",
          onClick = { suite.runWorkflowMacro(macro) },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 99 & 100. Interactive Learning Mode & Creative Sandbox Mode
    var branchDraft by remember { mutableStateOf("Experiment ${project.sandboxBranches.size + 1}") }
    ProSectionCard(
      title = "99 & 100. Interactive Learning & Sandbox Branches",
      subtitle = "${project.sandboxBranches.size} sandbox branch(es) stored",
      trailing = {
        ProActionChip(
          label = if (pro.learningModeEnabled) "Learning: ON" else "Learning Guide",
          active = pro.learningModeEnabled,
          onClick = { suite.toggleLearningMode() },
        )
      },
    ) {
      if (pro.learningModeEnabled) {
        CreatorHealthSandboxEngine.learningChallenges.forEach { ch ->
          val done = ch.isCompleted(project)
          Text(
            text = "${if (done) "✓" else "○"} ${ch.title}: ${ch.instruction}",
            style = MaterialTheme.typography.labelSmall,
            color = if (done) VantaColors.AudioClipBorder else VantaColors.SilverSecondary,
          )
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = branchDraft,
          onValueChange = { branchDraft = it },
          label = { Text("100. Sandbox Branch Name") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Fork Sandbox",
          onClick = { suite.createSandboxBranch(branchDraft) },
          tag = "nm_sandbox_fork_btn",
        )
      }
      project.sandboxBranches.forEach { branch ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ProActionChip(
            label = "Load: ${branch.name} (${branch.clipCount} clips)",
            onClick = { suite.switchToSandboxBranch(branch) },
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "Drop",
            accent = VantaColors.WarningRed,
            onClick = { suite.deleteSandboxBranch(branch.id) },
          )
        }
      }
    }
  }
}
