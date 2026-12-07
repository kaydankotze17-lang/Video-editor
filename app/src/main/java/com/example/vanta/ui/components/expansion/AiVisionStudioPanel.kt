package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.time.Timebase
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.io.File

/**
 * Part 2 Advanced AI Editing (Items 6..10) + Part 6 Item 46 (VANTA Edit Intelligence via Gemini).
 */
@Composable
fun AiVisionStudioPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  val pro = state.pro

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 46. Nerd Motion Intelligence (Firebase AI Logic Gemini)
    ProSectionCard(
      title = "46. Nerd Motion Intelligence (Gemini AI)",
      subtitle = pro.editIntelligence?.let { "${it.sourceLabel} · ${it.summary}" }
        ?: "Analyzes timeline pacing, beats & FX to propose 1-tap edits",
      trailing = {
        if (pro.isAnalyzingEditIntelligence) {
          CircularProgressIndicator(modifier = Modifier.height(20.dp), strokeWidth = 2.dp, color = VantaColors.AccentBlue)
        } else {
          ProActionChip(
            label = "Analyze",
            active = true,
            onClick = { proCtrl.runEditIntelligence() },
            tag = "pro_edit_intelligence_run",
          )
        }
      },
    ) {
      pro.editIntelligence?.suggestions?.forEach { sug ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.StudioCanvas)
            .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("${sug.category} · ${sug.title}", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text(sug.rationale, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          }
          ProActionChip(
            label = if (sug.isApplied) "Applied" else "Apply",
            active = sug.isApplied,
            enabled = !sug.isApplied,
            onClick = { proCtrl.applyEditIntelligenceSuggestion(sug) },
          )
        }
      }
    }

    // 6. Smart Subject Detection
    ProSectionCard(
      title = "6. Smart Subject & Anime Masking",
      subtitle = if (pro.detectedSubjects.isEmpty()) "Detects characters/subjects and isolates contours" else "${pro.detectedSubjects.size} subject(s) tracked",
      trailing = {
        ProActionChip(
          label = "Detect",
          active = true,
          enabled = clip != null && !state.isRunningAiTask,
          onClick = { proCtrl.detectSubjectsOnSelected() },
          tag = "pro_detect_subjects_btn",
        )
      },
    ) {
      if (pro.detectedSubjects.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          pro.detectedSubjects.forEach { sub ->
            ProActionChip(
              label = "${sub.label} ${(sub.confidence * 100).toInt()}%",
              active = clip?.maskPolygon?.subjectTrackId == sub.id,
              onClick = { proCtrl.selectTrackedSubjectMask(sub.id) },
            )
          }
        }
      }
      if (clip != null) {
        ProToggleRow("Show Subject Mask Contour", clip.maskPolygon.enabled) { on ->
          proCtrl.updateSelectedMaskPolygon { it.copy(enabled = on) }
        }
        ProToggleRow("Invert Subject Mask", clip.maskPolygon.inverted) { inv ->
          proCtrl.updateSelectedMaskPolygon { it.copy(inverted = inv) }
        }
        ProSliderRow("Mask Feather", clip.maskPolygon.feather, 0f..0.25f, "${(clip.maskPolygon.feather * 100).toInt()}%") { f ->
          proCtrl.updateSelectedMaskPolygon { it.copy(feather = f) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ProActionChip(label = "← Nudge", onClick = { proCtrl.nudgeSelectedMask(-0.04f, 0f) }, modifier = Modifier.weight(1f))
          ProActionChip(label = "→ Nudge", onClick = { proCtrl.nudgeSelectedMask(0.04f, 0f) }, modifier = Modifier.weight(1f))
          ProActionChip(label = "+ Expand", onClick = { proCtrl.nudgeSelectedMask(0f, 0f, 1.08f) }, modifier = Modifier.weight(1f))
          ProActionChip(label = "- Shrink", onClick = { proCtrl.nudgeSelectedMask(0f, 0f, 0.92f) }, modifier = Modifier.weight(1f))
        }
      }
    }

    // 7. Scene Detection
    ProSectionCard(
      title = "7. AI Scene Change Detection",
      subtitle = "Review detected visual cuts before committing to timeline",
      trailing = {
        ProActionChip(
          label = "Scan Cuts",
          active = true,
          enabled = clip != null && !state.isRunningAiTask,
          onClick = { proCtrl.detectSceneCandidatesOnSelected() },
          tag = "pro_scan_scenes_btn",
        )
      },
    ) {
      pro.sceneCandidates.take(5).forEach { cand ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.StudioCanvas)
            .clickable { proCtrl.toggleSceneCandidate(cand.id) }
            .padding(horizontal = 8.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = cand.isAccepted,
              onCheckedChange = { proCtrl.toggleSceneCandidate(cand.id) },
              colors = CheckboxDefaults.colors(checkedColor = VantaColors.AccentBlue),
            )
            Text(cand.suggestedTransition, style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary)
          }
          Text(Timebase.formatCompactDuration(cand.tick), style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
        }
      }
      if (pro.sceneCandidates.any { it.isAccepted }) {
        ProActionChip(
          label = "Accept & Split Selected Scenes",
          active = true,
          onClick = { proCtrl.applyAcceptedSceneCuts() },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 8. AI Frame Interpolation
    ProSectionCard(
      title = "8. AI Frame Interpolation",
      subtitle = "Motion-compensated slow-mo frame synthesis with comparison",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProActionChip(
          label = "Process 60fps",
          enabled = clip != null && !state.isRunningAiTask,
          active = pro.frameInterpTargetFps == 60 && pro.frameInterpResult != null,
          onClick = { proCtrl.runAiFrameInterpolation(60) },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "Process 120fps",
          enabled = clip != null && !state.isRunningAiTask,
          active = pro.frameInterpTargetFps == 120 && pro.frameInterpResult != null,
          onClick = { proCtrl.runAiFrameInterpolation(120) },
          modifier = Modifier.weight(1f),
        )
      }
      pro.frameInterpResult?.let { res ->
        Text("${res.qualityLabel} · ${res.framesSynthesized} frames", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        res.hardwareLimitationNote?.let { note ->
          Text(note, style = MaterialTheme.typography.labelSmall, color = VantaColors.MarkerAmber)
        }
        if (res.previewOriginalPath != null && res.previewInterpolatedPath != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Original", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              AsyncImage(
                model = File(res.previewOriginalPath),
                contentDescription = "Original frame preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(6.dp)),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("Interpolated", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
              AsyncImage(
                model = File(res.previewInterpolatedPath),
                contentDescription = "Interpolated frame preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(6.dp)),
              )
            }
          }
        }
      }
    }

    // 9. AI Relighting
    ProSectionCard(
      title = "9. AI Subject-Aware Relighting",
      subtitle = "Calibrate key light, shadow lift & background contrast",
      trailing = {
        ProActionChip(
          label = "Auto Relight",
          active = clip?.relighting?.enabled == true,
          enabled = clip != null && !state.isRunningAiTask,
          onClick = { proCtrl.analyzeAndApplyRelighting() },
          tag = "pro_auto_relight_btn",
        )
      },
    ) {
      if (clip != null && clip.relighting.enabled) {
        ProSliderRow("Key Light Intensity", clip.relighting.keyLightIntensity, 0f..1f, "${(clip.relighting.keyLightIntensity * 100).toInt()}%") { v ->
          proCtrl.updateSelectedRelighting { it.copy(keyLightIntensity = v) }
        }
        ProSliderRow("Light Direction", clip.relighting.lightDirectionDeg, 0f..360f, "${clip.relighting.lightDirectionDeg.toInt()}°") { deg ->
          proCtrl.updateSelectedRelighting { it.copy(lightDirectionDeg = deg) }
        }
        ProSliderRow("Shadow Recovery", clip.relighting.shadowRecovery, 0f..1f, "${(clip.relighting.shadowRecovery * 100).toInt()}%") { v ->
          proCtrl.updateSelectedRelighting { it.copy(shadowRecovery = v) }
        }
        ProSliderRow("Foreground Subject Boost", clip.relighting.foregroundLightBoost, -0.4f..0.9f, "${(clip.relighting.foregroundLightBoost * 100).toInt()}%") { v ->
          proCtrl.updateSelectedRelighting { it.copy(foregroundLightBoost = v) }
        }
        ProSliderRow("Background Dim", clip.relighting.backgroundDim, -0.6f..0.4f, "${(clip.relighting.backgroundDim * 100).toInt()}%") { v ->
          proCtrl.updateSelectedRelighting { it.copy(backgroundDim = v) }
        }
        ProActionChip(
          label = "Refresh Before / After Preview",
          onClick = { proCtrl.refreshRelightingPreview() },
          modifier = Modifier.fillMaxWidth(),
        )
        if (pro.relightPreviewOrigPath != null && pro.relightPreviewAfterPath != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Before", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              AsyncImage(
                model = File(pro.relightPreviewOrigPath),
                contentDescription = "Original lighting preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(6.dp)),
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("Subject Relit", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
              AsyncImage(
                model = File(pro.relightPreviewAfterPath),
                contentDescription = "Relit lighting preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(6.dp)),
              )
            }
          }
        }
      }
    }

    // 10. Intelligent Object Removal
    ProSectionCard(
      title = "10. Intelligent Object Removal",
      subtitle = pro.objectRemovalNotice ?: clip?.objectRemoval?.limitationNotice ?: "Reconstructs masked region using surrounding texture patches",
      trailing = {
        ProActionChip(
          label = "Preview Fix",
          active = clip?.objectRemoval?.enabled == true,
          enabled = clip != null && !state.isRunningAiTask,
          onClick = { proCtrl.previewObjectRemovalOnSelected() },
        )
      },
    ) {
      if (clip != null) {
        ProSliderRow("Mask X", clip.objectRemoval.roiCenterX, 0.1f..0.9f, "${(clip.objectRemoval.roiCenterX * 100).toInt()}%") { x ->
          proCtrl.updateSelectedObjectRemoval { it.copy(roiCenterX = x) }
        }
        ProSliderRow("Mask Y", clip.objectRemoval.roiCenterY, 0.1f..0.9f, "${(clip.objectRemoval.roiCenterY * 100).toInt()}%") { y ->
          proCtrl.updateSelectedObjectRemoval { it.copy(roiCenterY = y) }
        }
        ProSliderRow("Region Width", clip.objectRemoval.roiWidth, 0.05f..0.55f, "${(clip.objectRemoval.roiWidth * 100).toInt()}%") { w ->
          proCtrl.updateSelectedObjectRemoval { it.copy(roiWidth = w) }
        }
        ProSliderRow("Region Height", clip.objectRemoval.roiHeight, 0.05f..0.55f, "${(clip.objectRemoval.roiHeight * 100).toInt()}%") { h ->
          proCtrl.updateSelectedObjectRemoval { it.copy(roiHeight = h) }
        }
        ProSliderRow("Temporal Smoothing", clip.objectRemoval.temporalSmoothing, 0f..1f, "${(clip.objectRemoval.temporalSmoothing * 100).toInt()}%") { sm ->
          proCtrl.updateSelectedObjectRemoval { it.copy(temporalSmoothing = sm) }
        }
        pro.objectRemovalPreviewPath?.let { p ->
          AsyncImage(
            model = File(p),
            contentDescription = "Object removal preview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(6.dp)),
          )
        }
      }
    }

    // 71-80. Nerd Motion AI Suite Audit
    val aiSuite = pro.aiSuiteState
    ProSectionCard(
      title = "71-80. Nerd Motion AI Edit Suite",
      subtitle = "Style ${aiSuite.styleConsistencyScore}% · Comp ${aiSuite.compositionScore}% · Gemini + Local CV Telemetry",
      trailing = {
        ProActionChip(
          label = if (aiSuite.isBusy) "Auditing..." else "Run AI Audit",
          enabled = !aiSuite.isBusy,
          active = true,
          onClick = { proCtrl.suite.runFullAiSuiteAudit() },
          tag = "nm_ai_suite_audit_btn",
        )
      },
    ) {
      if (!aiSuite.errorMessage.isNullOrBlank()) {
        Text(aiSuite.errorMessage, style = MaterialTheme.typography.labelSmall, color = VantaColors.MarkerAmber)
      }
      if (aiSuite.referenceBreakdown.isNotBlank()) {
        Text("71. Reference Breakdown: ${aiSuite.referenceBreakdown}", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary)
      }
      if (aiSuite.styleConsistencyNotes.isNotBlank()) {
        Text("72. Style Consistency (${aiSuite.styleConsistencyScore}/100): ${aiSuite.styleConsistencyNotes}", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      }
      if (aiSuite.compositionNotes.isNotBlank()) {
        Text("74. Composition (${aiSuite.compositionScore}/100): ${aiSuite.compositionNotes}", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      }
      if (aiSuite.detectedTechniques.isNotEmpty()) {
        Text("80. Techniques: ${aiSuite.detectedTechniques.joinToString(", ")}", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
      }
      if (aiSuite.suggestedTransitions.isNotEmpty()) {
        Text("75. Suggested Transitions: ${aiSuite.suggestedTransitions.joinToString(" · ")}", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      }
      aiSuite.shotClassifications.take(4).forEach { shot ->
        Text("73. $shot", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      }
      aiSuite.continuityWarnings.forEach { warn ->
        Text("79. Continuity Warning: $warn", style = MaterialTheme.typography.labelSmall, color = VantaColors.MarkerAmber)
      }
      aiSuite.audioCleanupRecommendations.forEach { rec ->
        Text("78. Audio Assist: $rec", style = MaterialTheme.typography.labelSmall, color = VantaColors.AudioClipBorder)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "76. AI Object Mask",
          enabled = clip != null && !state.isRunningAiTask,
          onClick = { proCtrl.detectSubjectsOnSelected() },
          tag = "nm_ai_object_mask_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = if (pro.isTranslatingSubtitles) "Translating..." else "77. Translate JA",
          enabled = clip != null && !pro.isTranslatingSubtitles,
          onClick = { proCtrl.suite.translateSelectedClipSubtitles("JA") },
          tag = "nm_ai_translate_sub_btn",
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}
