package com.example.vanta.engine.workflow

import com.example.vanta.core.model.BatchClipEditSpec
import com.example.vanta.core.model.ClipRole
import com.example.vanta.core.model.CutOverhangMode
import com.example.vanta.core.model.EditHistoryCheckpoint
import com.example.vanta.core.model.JLCutConfig
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.MultiCamSyncGroup
import com.example.vanta.core.model.SceneAssemblyMode
import com.example.vanta.core.model.SourceMonitorState
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineTrack
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * Nerd Motion Workflow Pro Engine (Features 1..10):
 * 1. Multi-Cam Cross-Correlation Audio Sync & Angle Switching
 * 2. J-Cut / L-Cut Independent Audio Overhang Trimming
 * 3. Scene Assembly Builder (Chronological / Beat-Paced / Storyboard Order)
 * 4. Dual Preview Comparison (delegated to compare state + ProgramMonitor)
 * 5. Source Monitor Pre-Trim Insert / Overwrite
 * 6. Nested Sequence Drill-Down / Flatten Improvements
 * 7. Property-Preserving Clip Replacement
 * 8. Batch Multi-Clip Editing
 * 9. Synchronised Dual-Track Rolling Trim
 * 10. Searchable Edit History
 */
object WorkflowProEngine {

  /** Feature #1: Synchronise selected video clips using waveform peak cross-correlation. */
  fun syncMultiCamClips(
    project: VantaProject,
    selectedClipIds: Set<String>,
    groupName: String = "Multi-Cam Bank",
  ): Pair<VantaProject, MultiCamSyncGroup?> {
    val seq = project.activeSequence
    val candidateClips = seq.tracks
      .filter { it.type == TrackType.VIDEO }
      .flatMap { it.clips }
      .filter { it.id in selectedClipIds && it.isEnabled }
      .sortedBy { it.timelineStartTicks }

    if (candidateClips.size < 2) return project to null
    val anchor = candidateClips.first()
    val anchorAsset = project.mediaPool.firstOrNull { it.id == anchor.mediaAssetId }
    val anchorPeaks = anchorAsset?.waveformPeaks.orEmpty()

    val offsets = linkedMapOf<String, Long>()
    offsets[anchor.id] = 0L
    var totalConf = 0f

    candidateClips.drop(1).forEach { clip ->
      val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
      val peaks = asset?.waveformPeaks.orEmpty()
      val (lagFrames, corr) = computeNormalizedCrossCorrelationLag(anchorPeaks, peaks)
      // Each waveform peak bin spans roughly ~50ms on typical assets
      val lagTicks = Timebase.millisToTicks(lagFrames * 50L)
      offsets[clip.id] = lagTicks
      totalConf += corr.coerceIn(0f, 1f)
    }

    val updatedProject = project.updateActiveSequence { sequence ->
      val newTracks = sequence.tracks.map { track ->
        if (track.isLocked) {
          track
        } else {
          track.copy(
            clips = track.clips.map { clip ->
              val lag = offsets[clip.id] ?: return@map clip
              if (clip.id == anchor.id) clip
              else {
                val targetStart = (anchor.timelineStartTicks + lag).coerceAtLeast(0L)
                clip.copy(timelineStartTicks = Timebase.snapTicksToFrame(targetStart, sequence.frameRate))
              }
            }.sortedBy { it.timelineStartTicks },
          )
        }
      }
      sequence.copy(tracks = newTracks)
    }

    val group = MultiCamSyncGroup(
      name = groupName,
      clipIds = candidateClips.map { it.id },
      activeClipId = anchor.id,
      offsetByClipId = offsets,
      syncConfidence = (totalConf / (candidateClips.size - 1).coerceAtLeast(1)).coerceIn(0.15f, 1f),
    )

    val withGroup = updatedProject.copy(
      multiCamGroups = (updatedProject.multiCamGroups + group).takeLast(12),
    )
    return withGroup to group
  }

  /** Switch active camera angle in a MultiCamSyncGroup at the playhead or whole clip visibility. */
  fun switchMultiCamAngle(
    project: VantaProject,
    groupId: String,
    activeClipId: String,
  ): VantaProject {
    val group = project.multiCamGroups.firstOrNull { it.id == groupId } ?: return project
    if (activeClipId !in group.clipIds) return project
    val updatedGroups = project.multiCamGroups.map {
      if (it.id == groupId) it.copy(activeClipId = activeClipId) else it
    }
    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) track
          else track.copy(
            clips = track.clips.map { clip ->
              if (clip.id in group.clipIds) {
                clip.copy(isEnabled = clip.id == activeClipId)
              } else {
                clip
              }
            },
          )
        },
      )
    }.copy(multiCamGroups = updatedGroups)
  }

  /** Feature #2: Apply real J-Cut or L-Cut audio overhang by splitting/adjusting linked or sibling audio clips. */
  fun applyJlCut(
    project: VantaProject,
    clipId: String,
    mode: CutOverhangMode,
    leadMs: Long = 500L,
    trailMs: Long = 500L,
  ): VantaProject {
    val leadTicks = Timebase.millisToTicks(leadMs.coerceIn(0L, 4000L))
    val trailTicks = Timebase.millisToTicks(trailMs.coerceIn(0L, 4000L))

    val seq = project.activeSequence
    val targetClip = seq.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } ?: return project
    val asset = project.mediaPool.firstOrNull { it.id == targetClip.mediaAssetId }

    val updated = project.updateActiveSequence { sequence ->
      // Ensure a linked audio clip exists on A1/A2 if editing a video clip
      val existingLinkedAudio = sequence.tracks
        .filter { it.type == TrackType.AUDIO }
        .flatMap { it.clips }
        .firstOrNull {
          (targetClip.groupId != null && it.groupId == targetClip.groupId) ||
            (it.mediaAssetId == targetClip.mediaAssetId && abs(it.timelineStartTicks - targetClip.timelineStartTicks) < Timebase.millisToTicks(250L))
        }

      val audioTrackId = sequence.tracks.firstOrNull { it.type == TrackType.AUDIO && !it.isLocked }?.id
      val newGroupId = targetClip.groupId ?: UUID.randomUUID().toString()

      val effectiveLead = if (mode == CutOverhangMode.J_CUT || mode == CutOverhangMode.SPLIT_DUAL) leadTicks else 0L
      val effectiveTrail = if (mode == CutOverhangMode.L_CUT || mode == CutOverhangMode.SPLIT_DUAL) trailTicks else 0L
      val maxSrcOut = (asset?.durationTicks ?: (targetClip.sourceOutTicks + trailTicks)).coerceAtLeast(targetClip.sourceOutTicks)

      val newAudioIn = (targetClip.sourceInTicks - effectiveLead).coerceAtLeast(0L)
      val actualLeadApplied = targetClip.sourceInTicks - newAudioIn
      val newAudioStart = (targetClip.timelineStartTicks - actualLeadApplied).coerceAtLeast(0L)
      val newAudioOut = (targetClip.sourceOutTicks + effectiveTrail).coerceAtMost(maxSrcOut)

      val nextTracks = sequence.tracks.map { track ->
        if (track.isLocked) return@map track
        var nextClips = track.clips.map { c ->
          if (c.id == targetClip.id) {
            c.copy(
              groupId = newGroupId,
              jlCut = JLCutConfig(mode = mode, audioLeadTicks = effectiveLead, audioTrailTicks = effectiveTrail),
            )
          } else if (existingLinkedAudio != null && c.id == existingLinkedAudio.id) {
            c.copy(
              groupId = newGroupId,
              timelineStartTicks = newAudioStart,
              sourceInTicks = newAudioIn,
              sourceOutTicks = newAudioOut.coerceAtLeast(newAudioIn + 10_000L),
              jlCut = JLCutConfig(mode = mode, audioLeadTicks = effectiveLead, audioTrailTicks = effectiveTrail),
            )
          } else {
            c
          }
        }
        if (existingLinkedAudio == null && track.id == audioTrackId && targetClip.trackType == TrackType.VIDEO) {
          val spawnedAudio = TimelineClip(
            mediaAssetId = targetClip.mediaAssetId,
            label = "${targetClip.label} [J/L Audio]",
            trackType = TrackType.AUDIO,
            timelineStartTicks = newAudioStart,
            sourceInTicks = newAudioIn,
            sourceOutTicks = newAudioOut.coerceAtLeast(newAudioIn + 10_000L),
            speed = targetClip.speed,
            groupId = newGroupId,
            jlCut = JLCutConfig(mode = mode, audioLeadTicks = effectiveLead, audioTrailTicks = effectiveTrail),
          )
          nextClips = nextClips + spawnedAudio
        }
        track.copy(clips = nextClips.sortedBy { it.timelineStartTicks })
      }
      sequence.copy(tracks = nextTracks)
    }
    return updated
  }

  /** Feature #3: Scene Assembly (Chronological / Beat-Paced / Storyboard Order). */
  fun assembleScene(
    project: VantaProject,
    mode: SceneAssemblyMode,
    gapMs: Long = 0L,
  ): Pair<VantaProject, Int> {
    val gapTicks = Timebase.millisToTicks(gapMs.coerceAtLeast(0L))
    val seq = project.activeSequence
    val primaryTrack = seq.tracks.firstOrNull { it.type == TrackType.VIDEO && !it.isLocked } ?: return project to 0
    val visualAssets = project.mediaPool.filter { it.type == MediaType.VIDEO || it.type == MediaType.IMAGE }
    if (visualAssets.isEmpty() && primaryTrack.clips.isEmpty()) return project to 0

    val baseFrameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val beatIntervals = seq.beatGrid.events.map { it.tick }.sorted()
    var cursorTick = 0L
    val assembledClips = mutableListOf<TimelineClip>()

    val orderedAssets: List<MediaAsset> = when (mode) {
      SceneAssemblyMode.CHRONOLOGICAL -> visualAssets.sortedBy { it.importedAtEpochMs }
      SceneAssemblyMode.BEAT_PACED -> visualAssets
      SceneAssemblyMode.STORYBOARD_ORDER -> {
        val sbIds = project.creatorMeta.storyboard.mapNotNull { card ->
          primaryTrack.clips.firstOrNull { it.id == card.clipId }?.mediaAssetId
        }
        val byId = visualAssets.associateBy { it.id }
        (sbIds.mapNotNull { byId[it] } + visualAssets.filter { it.id !in sbIds }).distinctBy { it.id }
      }
    }

    orderedAssets.forEachIndexed { idx, asset ->
      val naturalDur = if (asset.type == MediaType.IMAGE) VantaProject.DefaultImageDurationTicks
      else asset.durationTicks.coerceAtLeast(baseFrameTicks * 12)

      val targetDur = if (mode == SceneAssemblyMode.BEAT_PACED && beatIntervals.size > idx + 1) {
        val span = (beatIntervals[idx + 1] - beatIntervals[idx]).coerceAtLeast(baseFrameTicks * 8)
        span.coerceAtMost(naturalDur)
      } else {
        naturalDur.coerceAtMost(Timebase.secondsToTicks(4.0))
      }

      assembledClips += TimelineClip(
        mediaAssetId = asset.id,
        label = asset.displayName,
        trackType = TrackType.VIDEO,
        timelineStartTicks = Timebase.snapTicksToFrame(cursorTick, seq.frameRate),
        sourceInTicks = 0L,
        sourceOutTicks = targetDur,
      )
      cursorTick += targetDur + gapTicks
    }

    val updated = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id == primaryTrack.id) t.copy(clips = assembledClips) else t
        },
      )
    }
    return updated to assembledClips.size
  }

  /** Feature #5: Source Monitor In/Out Insert or Overwrite onto Timeline. */
  fun commitSourceMonitorRange(
    project: VantaProject,
    sourceState: SourceMonitorState,
    playheadTicks: Long,
  ): Pair<VantaProject, TimelineClip?> {
    val asset = project.mediaPool.firstOrNull { it.id == sourceState.assetId } ?: return project to null
    val seq = project.activeSequence
    val targetTrackType = if (asset.type == MediaType.AUDIO) TrackType.AUDIO else TrackType.VIDEO
    val targetTrack = seq.tracks.firstOrNull { it.id == sourceState.targetTrackId && !it.isLocked }
      ?: seq.tracks.firstOrNull { it.type == targetTrackType && !it.isLocked }
      ?: return project to null

    val maxDur = if (asset.type == MediaType.IMAGE) VantaProject.DefaultImageDurationTicks else asset.durationTicks.coerceAtLeast(100_000L)
    val inTick = sourceState.sourceInTicks.coerceIn(0L, maxDur - 10_000L)
    val outTick = sourceState.sourceOutTicks.coerceIn(inTick + 10_000L, maxDur)
    val snappedStart = Timebase.snapTicksToFrame(playheadTicks.coerceAtLeast(0L), seq.frameRate)

    val newClip = TimelineClip(
      mediaAssetId = asset.id,
      label = "${asset.displayName} [Src]",
      trackType = targetTrack.type,
      timelineStartTicks = snappedStart,
      sourceInTicks = inTick,
      sourceOutTicks = outTick,
    )

    val newDur = newClip.timelineDurationTicks
    val updated = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { track ->
          if (track.id != targetTrack.id) track
          else {
            val adjusted = if (sourceState.insertOverwrite) {
              // Overwrite: trim/remove overlapping ranges
              track.clips.filterNot {
                it.timelineStartTicks >= snappedStart && it.timelineEndTicks <= snappedStart + newDur
              }
            } else {
              // Ripple Insert: shift downstream clips
              track.clips.map { existing ->
                if (existing.timelineStartTicks >= snappedStart) {
                  existing.copy(timelineStartTicks = existing.timelineStartTicks + newDur)
                } else {
                  existing
                }
              }
            }
            track.copy(clips = (adjusted + newClip).sortedBy { it.timelineStartTicks })
          }
        },
      )
    }
    return updated to newClip
  }

  /** Feature #6: Flatten a compound/nested sequence clip back into editable tracks. */
  fun flattenNestedClip(project: VantaProject, clipId: String): VantaProject {
    val seq = project.activeSequence
    val holder = seq.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } ?: return project
    val subSeqId = holder.nestedSequenceId ?: return project
    val subSeq = project.sequences.firstOrNull { it.id == subSeqId } ?: return project
    val subClips = subSeq.tracks.flatMap { t ->
      t.clips.map { sc ->
        sc.copy(
          id = UUID.randomUUID().toString(),
          timelineStartTicks = holder.timelineStartTicks + sc.timelineStartTicks,
        )
      }
    }
    if (subClips.isEmpty()) return project

    return project.updateActiveSequence { sequence ->
      val updatedTracks = sequence.tracks.map { track ->
        if (track.isLocked) track
        else {
          val withoutHolder = track.clips.filterNot { it.id == holder.id }
          val matchingSub = subClips.filter { it.trackType == track.type }
          track.copy(clips = (withoutHolder + matchingSub).sortedBy { it.timelineStartTicks })
        }
      }
      sequence.copy(tracks = updatedTracks)
    }
  }

  /** Feature #7: Replace clip source media while preserving FX, keyframes, transform, speed, color & node graph. */
  fun replaceClipMediaPreservingProperties(
    project: VantaProject,
    clipId: String,
    replacementAsset: MediaAsset,
  ): VantaProject {
    val maxDur = if (replacementAsset.type == MediaType.IMAGE) VantaProject.DefaultImageDurationTicks
    else replacementAsset.durationTicks.coerceAtLeast(100_000L)

    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) track
          else track.copy(
            clips = track.clips.map { clip ->
              if (clip.id != clipId) clip
              else {
                val origDur = clip.sourceDurationTicks.coerceAtLeast(10_000L)
                val newIn = clip.sourceInTicks.coerceIn(0L, (maxDur - 10_000L).coerceAtLeast(0L))
                val newOut = (newIn + origDur).coerceAtMost(maxDur).coerceAtLeast(newIn + 10_000L)
                clip.copy(
                  mediaAssetId = replacementAsset.id,
                  label = replacementAsset.displayName,
                  sourceInTicks = newIn,
                  sourceOutTicks = newOut,
                )
              }
            },
          )
        },
      )
    }
  }

  /** Feature #8: Batch edit shared properties across multiple selected clips preserving per-clip uniqueness. */
  fun applyBatchEdit(
    project: VantaProject,
    clipIds: Set<String>,
    spec: BatchClipEditSpec,
  ): Pair<VantaProject, Int> {
    if (clipIds.isEmpty()) return project to 0
    var touched = 0
    val updated = project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) track
          else track.copy(
            clips = track.clips.map { clip ->
              if (clip.id !in clipIds || clip.isLocked) clip
              else {
                touched++
                clip.copy(
                  speed = spec.speedMultiplier?.let { (clip.speed * it).coerceIn(0.15f, 8f) } ?: clip.speed,
                  transform = clip.transform.copy(
                    opacity = spec.opacityDelta?.let { (clip.transform.opacity + it).coerceIn(0.05f, 1f) }
                      ?: clip.transform.opacity,
                    blendMode = spec.blendMode ?: clip.transform.blendMode,
                  ),
                  color = clip.color.copy(
                    exposure = spec.exposureDelta?.let { (clip.color.exposure + it).coerceIn(-2f, 2f) }
                      ?: clip.color.exposure,
                    contrast = spec.contrastMultiplier?.let { (clip.color.contrast * it).coerceIn(0.2f, 2f) }
                      ?: clip.color.contrast,
                    saturation = spec.saturationMultiplier?.let { (clip.color.saturation * it).coerceIn(0f, 2f) }
                      ?: clip.color.saturation,
                  ),
                )
              }
            },
          )
        },
      )
    }
    return updated to touched
  }

  /** Feature #9: Synchronised dual-track rolling trim at edit boundary between outgoing & incoming clip. */
  fun applyDualRollingTrim(
    project: VantaProject,
    outgoingClipId: String,
    deltaMs: Long,
  ): VantaProject {
    val seq = project.activeSequence
    val deltaTicks = Timebase.snapTicksToFrame(Timebase.millisToTicks(deltaMs), seq.frameRate)
    if (deltaTicks == 0L) return project

    val minDurTicks = Timebase.millisToTicks(150L)
    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { track ->
          if (track.isLocked) return@map track
          val sorted = track.clips.sortedBy { it.timelineStartTicks }.toMutableList()
          val idx = sorted.indexOfFirst { it.id == outgoingClipId }
          if (idx < 0 || idx + 1 >= sorted.size) return@map track
          val outClip = sorted[idx]
          val inClip = sorted[idx + 1]
          val gap = abs(inClip.timelineStartTicks - outClip.timelineEndTicks)
          if (gap > Timebase.millisToTicks(120L)) return@map track

          val outNewSourceOut = (outClip.sourceOutTicks + (deltaTicks * outClip.speed).roundToLong())
            .coerceAtLeast(outClip.sourceInTicks + minDurTicks)
          val actualDelta = ((outNewSourceOut - outClip.sourceOutTicks) / outClip.speed.toDouble()).roundToLong()
          val inNewSourceIn = (inClip.sourceInTicks + (actualDelta * inClip.speed).roundToLong())
            .coerceIn(0L, inClip.sourceOutTicks - minDurTicks)
          val inStartShift = ((inNewSourceIn - inClip.sourceInTicks) / inClip.speed.toDouble()).roundToLong()

          sorted[idx] = outClip.copy(sourceOutTicks = outNewSourceOut)
          sorted[idx + 1] = inClip.copy(
            timelineStartTicks = (inClip.timelineStartTicks + inStartShift).coerceAtLeast(0L),
            sourceInTicks = inNewSourceIn,
          )
          track.copy(clips = sorted)
        },
      )
    }
  }

  /** Feature #10: Searchable edit history checkpoints. */
  fun searchHistory(
    checkpoints: List<EditHistoryCheckpoint>,
    query: String,
  ): List<EditHistoryCheckpoint> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return checkpoints.reversed()
    return checkpoints.filter {
      it.label.lowercase().contains(q) || it.diffSummary.lowercase().contains(q)
    }.reversed()
  }

  private fun computeNormalizedCrossCorrelationLag(a: List<Float>, b: List<Float>): Pair<Int, Float> {
    if (a.size < 4 || b.size < 4) return 0 to 0.5f
    val n = min(a.size, b.size).coerceAtMost(96)
    val maxLag = (n / 3).coerceIn(1, 24)
    var bestLag = 0
    var bestScore = -1f

    for (lag in -maxLag..maxLag) {
      var dot = 0f
      var normA = 0f
      var normB = 0f
      for (i in 0 until n) {
        val j = i + lag
        if (j in 0 until n) {
          val va = a[i]
          val vb = b[j]
          dot += va * vb
          normA += va * va
          normB += vb * vb
        }
      }
      val denom = sqrt(max(1e-6f, normA * normB))
      val score = dot / denom
      if (score > bestScore) {
        bestScore = score
        bestLag = lag
      }
    }
    return bestLag to bestScore.coerceIn(0f, 1f)
  }
}
