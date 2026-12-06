package com.example.vanta.engine.history

import com.example.vanta.core.model.EditHistoryCheckpoint
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.VantaProjectSerializer
import java.util.UUID

data class ProjectDiffSummary(
  val clipsDelta: Int,
  val fxDelta: Int,
  val markersDelta: Int,
  val durationDeltaTicks: Long,
  val description: String,
)

/**
 * VANTA Edit History (Item 53): named checkpoints, chronological history diffs,
 * and non-destructive project restoration backed by the v2 serializer.
 */
object VantaEditHistoryManager {

  fun createCheckpoint(
    project: VantaProject,
    label: String,
    previousProject: VantaProject? = null,
    maxCheckpoints: Int = 30,
  ): VantaProject {
    val cleanLabel = label.trim().ifBlank { "Checkpoint ${project.historyCheckpoints.size + 1}" }
    val baseline = previousProject ?: project.historyCheckpoints.lastOrNull()?.let { restoreCheckpoint(project, it.id) }
    val diffText = if (baseline != null) computeDiff(baseline, project).description else "Manual snapshot"
    // Store checkpoint without nesting prior checkpoints inside snapshot JSON to keep size bounded
    val stripped = project.copy(historyCheckpoints = emptyList())
    val json = VantaProjectSerializer.toJsonString(stripped, pretty = false)
    val cp = EditHistoryCheckpoint(
      id = UUID.randomUUID().toString(),
      label = cleanLabel,
      diffSummary = diffText,
      createdAtEpochMs = System.currentTimeMillis(),
      snapshotJson = json,
    )
    val updatedList = (project.historyCheckpoints + cp).takeLast(maxCheckpoints)
    return project.copy(
      historyCheckpoints = updatedList,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }

  fun restoreCheckpoint(project: VantaProject, checkpointId: String): VantaProject? {
    val cp = project.historyCheckpoints.firstOrNull { it.id == checkpointId } ?: return null
    val parsed = runCatching { VantaProjectSerializer.fromJsonString(cp.snapshotJson) }.getOrNull() ?: return null
    return parsed.copy(
      historyCheckpoints = project.historyCheckpoints,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }

  fun computeDiff(before: VantaProject, after: VantaProject): ProjectDiffSummary {
    val beforeClips = before.activeSequence.tracks.sumOf { it.clips.size }
    val afterClips = after.activeSequence.tracks.sumOf { it.clips.size }
    val beforeFx = before.activeSequence.tracks.flatMap { it.clips }.sumOf { it.effects.size }
    val afterFx = after.activeSequence.tracks.flatMap { it.clips }.sumOf { it.effects.size }
    val beforeMarkers = before.activeSequence.markers.size
    val afterMarkers = after.activeSequence.markers.size
    val durDelta = after.activeSequence.durationTicks - before.activeSequence.durationTicks

    val parts = mutableListOf<String>()
    val cDelta = afterClips - beforeClips
    if (cDelta != 0) parts += "${if (cDelta > 0) "+" else ""}$cDelta clips"
    val fDelta = afterFx - beforeFx
    if (fDelta != 0) parts += "${if (fDelta > 0) "+" else ""}$fDelta FX"
    val mDelta = afterMarkers - beforeMarkers
    if (mDelta != 0) parts += "${if (mDelta > 0) "+" else ""}$mDelta markers"
    if (durDelta != 0L) {
      val ms = Timebase.ticksToMillis(durDelta)
      parts += "${if (ms > 0) "+" else ""}${ms}ms dur"
    }
    val summary = if (parts.isEmpty()) "Parameter update" else parts.joinToString(" · ")
    return ProjectDiffSummary(cDelta, fDelta, mDelta, durDelta, summary)
  }
}
