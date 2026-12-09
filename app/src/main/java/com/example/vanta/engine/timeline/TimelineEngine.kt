package com.example.vanta.engine.timeline

import com.example.vanta.core.model.AudioAdjustments
import com.example.vanta.core.model.ClipTransform
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.EvaluatedClipState
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.TimelineTrack
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VantaSequence
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.VantaFxStackEvaluator
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.nodes.NodeMotionEvaluator
import com.example.vanta.engine.velocity.VelocityEngine
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Pure deterministic multi-track timeline editing engine.
 *
 * All operations are non-destructive: source MediaAssets remain immutable, and
 * clips reference sourceInTicks/sourceOutTicks with integer timeline ticks.
 */
object TimelineEngine {

  fun addAssetToTimeline(
    project: VantaProject,
    asset: MediaAsset,
    preferredTrackId: String? = null,
    atTick: Long? = null,
  ): Pair<VantaProject, TimelineClip?> {
    val seq = project.activeSequence
    val targetTrackType = when (asset.type) {
      MediaType.VIDEO, MediaType.IMAGE -> TrackType.VIDEO
      MediaType.AUDIO -> TrackType.AUDIO
    }
    val track = seq.tracks.firstOrNull {
      it.id == preferredTrackId && it.type == targetTrackType && !it.isLocked
    } ?: seq.tracks.firstOrNull {
      it.type == targetTrackType && !it.isLocked && it.index == 0
    } ?: seq.tracks.firstOrNull {
      it.type == targetTrackType && !it.isLocked
    } ?: return project to null

    val duration = if (asset.type == MediaType.IMAGE) {
      VantaProject.DefaultImageDurationTicks
    } else {
      asset.durationTicks.coerceAtLeast(Timebase.ticksPerFrame(seq.frameRate))
    }

    val rawStart = atTick ?: (track.clips.maxOfOrNull { it.timelineEndTicks } ?: 0L)
    val startTicks = findNonOverlappingStart(
      desiredStart = Timebase.snapTicksToFrame(rawStart, seq.frameRate),
      duration = duration,
      existingClips = track.clips,
      ignoreClipIds = emptySet(),
    )

    val newClip = TimelineClip(
      mediaAssetId = asset.id,
      label = asset.displayName,
      trackType = targetTrackType,
      timelineStartTicks = startTicks,
      sourceInTicks = 0L,
      sourceOutTicks = duration,
    )

    var updated = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id == track.id) {
            t.copy(clips = (t.clips + newClip).sortedBy { it.timelineStartTicks })
          } else {
            t
          }
        },
      )
    }

    // If a video asset also has audio and was added via standard append, link an audio clip on A1
    if (asset.type == MediaType.VIDEO && asset.hasAudio) {
      val audioTrack = updated.activeSequence.tracks.firstOrNull {
        it.type == TrackType.AUDIO && !it.isLocked && it.index == 0
      } ?: updated.activeSequence.tracks.firstOrNull {
        it.type == TrackType.AUDIO && !it.isLocked
      }
      if (audioTrack != null) {
        val groupId = UUID.randomUUID().toString()
        val linkedVideo = newClip.copy(groupId = groupId)
        val audioStart = findNonOverlappingStart(
          desiredStart = startTicks,
          duration = duration,
          existingClips = audioTrack.clips,
          ignoreClipIds = emptySet(),
        )
        val linkedAudio = TimelineClip(
          mediaAssetId = asset.id,
          label = "${asset.displayName} [Audio]",
          trackType = TrackType.AUDIO,
          timelineStartTicks = audioStart,
          sourceInTicks = 0L,
          sourceOutTicks = duration,
          groupId = groupId,
        )
        updated = updated.updateActiveSequence { sequence ->
          sequence.copy(
            tracks = sequence.tracks.map { t ->
              when (t.id) {
                track.id -> t.copy(clips = t.clips.map { if (it.id == newClip.id) linkedVideo else it })
                audioTrack.id -> t.copy(clips = (t.clips + linkedAudio).sortedBy { it.timelineStartTicks })
                else -> t
              }
            },
          )
        }
        return updated to linkedVideo
      }
    }

    return updated to newClip
  }

  fun moveClip(
    project: VantaProject,
    clipId: String,
    targetTrackId: String?,
    rawNewStartTicks: Long,
    snapEnabled: Boolean,
    snapThresholdTicks: Long,
  ): VantaProject {
    val seq = project.activeSequence
    val sourceTrack = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (sourceTrack.isLocked) return project
    val clip = sourceTrack.clips.first { it.id == clipId }
    if (clip.isLocked) return project

    val destTrack = if (targetTrackId != null) {
      seq.tracks.firstOrNull { it.id == targetTrackId && it.type == clip.trackType && !it.isLocked }
        ?: sourceTrack
    } else {
      sourceTrack
    }

    val clampedRaw = rawNewStartTicks.coerceAtLeast(0L)
    val snappedStart = if (snapEnabled) {
      val candidates = collectSnapCandidates(seq, project.playheadTicks, setOf(clipId))
      val clipLen = clip.timelineDurationTicks
      val snapStart = findSnap(clampedRaw, candidates, snapThresholdTicks)
      val snapEnd = findSnap(clampedRaw + clipLen, candidates, snapThresholdTicks)
      when {
        snapStart != null && snapEnd != null -> {
          if (abs(snapStart - clampedRaw) <= abs(snapEnd - (clampedRaw + clipLen))) {
            snapStart
          } else {
            (snapEnd - clipLen).coerceAtLeast(0L)
          }
        }
        snapStart != null -> snapStart
        snapEnd != null -> (snapEnd - clipLen).coerceAtLeast(0L)
        else -> Timebase.snapTicksToFrame(clampedRaw, seq.frameRate)
      }
    } else {
      Timebase.snapTicksToFrame(clampedRaw, seq.frameRate)
    }

    val finalStart = findNonOverlappingStart(
      desiredStart = snappedStart,
      duration = clip.timelineDurationTicks,
      existingClips = destTrack.clips,
      ignoreClipIds = setOf(clip.id),
    )

    val movedClip = clip.copy(timelineStartTicks = finalStart)

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          when {
            t.id == sourceTrack.id && t.id == destTrack.id -> {
              t.copy(
                clips = (t.clips.filterNot { it.id == clipId } + movedClip)
                  .sortedBy { it.timelineStartTicks },
              )
            }
            t.id == sourceTrack.id -> t.copy(clips = t.clips.filterNot { it.id == clipId })
            t.id == destTrack.id -> {
              t.copy(clips = (t.clips + movedClip).sortedBy { it.timelineStartTicks })
            }
            else -> t
          }
        },
      )
    }
  }

  fun trimClipIn(
    project: VantaProject,
    clipId: String,
    rawNewStartTicks: Long,
    snapEnabled: Boolean,
    snapThresholdTicks: Long,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.isLocked) return project
    val clip = track.clips.first { it.id == clipId }
    if (clip.isLocked) return project
    val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }

    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val snapped = if (snapEnabled) {
      findSnap(
        rawNewStartTicks,
        collectSnapCandidates(seq, project.playheadTicks, setOf(clipId)),
        snapThresholdTicks,
      ) ?: Timebase.snapTicksToFrame(rawNewStartTicks, seq.frameRate)
    } else {
      Timebase.snapTicksToFrame(rawNewStartTicks, seq.frameRate)
    }

    val minTimelineStartForPrevious = track.clips
      .filter { it.id != clip.id && it.timelineEndTicks <= clip.timelineStartTicks }
      .maxOfOrNull { it.timelineEndTicks } ?: 0L

    val fixedEnd = clip.timelineEndTicks
    val maxStart = fixedEnd - frameTicks

    // Compute earliest allowed start so sourceInTicks stays >= 0 (except images can extend freely)
    val minStartBySource = if (asset?.type == MediaType.IMAGE) {
      minTimelineStartForPrevious
    } else {
      val maxExtraLeftTimeline = (clip.sourceInTicks.toDouble() / clip.speed.toDouble()).roundToLong()
      maxOf(minTimelineStartForPrevious, clip.timelineStartTicks - maxExtraLeftTimeline)
    }

    val clampedStart = snapped.coerceIn(minStartBySource, maxStart.coerceAtLeast(minStartBySource))
    val deltaTimeline = clampedStart - clip.timelineStartTicks
    val deltaSource = (deltaTimeline.toDouble() * clip.speed.toDouble()).roundToLong()

    val newSourceIn = if (asset?.type == MediaType.IMAGE) {
      0L
    } else {
      (clip.sourceInTicks + deltaSource).coerceIn(0L, clip.sourceOutTicks - frameTicks)
    }
    val newSourceOut = if (asset?.type == MediaType.IMAGE) {
      ((fixedEnd - clampedStart).toDouble() * clip.speed.coerceIn(0.1f, 8.0f).toDouble())
        .roundToLong()
        .coerceAtLeast(frameTicks)
    } else {
      clip.sourceOutTicks
    }

    val newTimelineDur = (fixedEnd - clampedStart).coerceAtLeast(frameTicks)
    val shiftedKeyframes = clip.keyframes.mapNotNull { kf ->
      val shifted = kf.relativeTick - deltaTimeline
      if (shifted >= 0L && shifted <= newTimelineDur) kf.copy(relativeTick = shifted) else null
    }

    val updatedClip = clip.copy(
      timelineStartTicks = clampedStart,
      sourceInTicks = newSourceIn,
      sourceOutTicks = newSourceOut,
      keyframes = shiftedKeyframes,
    )

    return replaceClipInTrack(project, track.id, updatedClip)
  }

  fun trimClipOut(
    project: VantaProject,
    clipId: String,
    rawNewEndTicks: Long,
    snapEnabled: Boolean,
    snapThresholdTicks: Long,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.isLocked) return project
    val clip = track.clips.first { it.id == clipId }
    if (clip.isLocked) return project
    val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }

    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val snapped = if (snapEnabled) {
      findSnap(
        rawNewEndTicks,
        collectSnapCandidates(seq, project.playheadTicks, setOf(clipId)),
        snapThresholdTicks,
      ) ?: Timebase.snapTicksToFrame(rawNewEndTicks, seq.frameRate)
    } else {
      Timebase.snapTicksToFrame(rawNewEndTicks, seq.frameRate)
    }

    val nextClipStart = track.clips
      .filter { it.id != clip.id && it.timelineStartTicks >= clip.timelineEndTicks }
      .minOfOrNull { it.timelineStartTicks } ?: Long.MAX_VALUE

    val minEnd = clip.timelineStartTicks + frameTicks
    val maxEndByAsset = if (asset == null || asset.type == MediaType.IMAGE) {
      nextClipStart
    } else {
      val maxSourceRemaining = (asset.durationTicks - clip.sourceInTicks).coerceAtLeast(frameTicks)
      val maxTimelineDuration = (maxSourceRemaining.toDouble() / clip.speed.toDouble()).roundToLong()
      minOf(nextClipStart, clip.timelineStartTicks + maxTimelineDuration)
    }

    val clampedEnd = snapped.coerceIn(minEnd, maxEndByAsset.coerceAtLeast(minEnd))
    val newTimelineDuration = clampedEnd - clip.timelineStartTicks
    val newSourceDuration = (newTimelineDuration.toDouble() * clip.speed.toDouble()).roundToLong()
    val newSourceOut = if (asset?.type == MediaType.IMAGE) {
      newSourceDuration.coerceAtLeast(frameTicks)
    } else {
      (clip.sourceInTicks + newSourceDuration).coerceIn(
        clip.sourceInTicks + frameTicks,
        asset?.durationTicks ?: Long.MAX_VALUE,
      )
    }

    val trimmedKeyframes = clip.keyframes.filter { it.relativeTick <= newTimelineDuration }
    val updatedClip = clip.copy(
      sourceInTicks = if (asset?.type == MediaType.IMAGE) 0L else clip.sourceInTicks,
      sourceOutTicks = newSourceOut,
      keyframes = trimmedKeyframes,
    )
    return replaceClipInTrack(project, track.id, updatedClip)
  }

  /**
   * Resizes an image clip independently to an exact timeline duration while preserving
   * non-overlapping track bounds, keyframes, and speed normalization. No-op for video/audio.
   */
  fun setImageClipDuration(
    project: VantaProject,
    clipId: String,
    targetDurationTicks: Long,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.isLocked) return project
    val clip = track.clips.first { it.id == clipId }
    if (clip.isLocked) return project
    val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
    if (asset?.type != MediaType.IMAGE) return project

    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val nextClipStart = track.clips
      .filter { it.id != clip.id && it.timelineStartTicks >= clip.timelineEndTicks }
      .minOfOrNull { it.timelineStartTicks } ?: Long.MAX_VALUE
    val maxDuration = if (nextClipStart == Long.MAX_VALUE) {
      Timebase.secondsToTicks(600.0)
    } else {
      (nextClipStart - clip.timelineStartTicks).coerceAtLeast(frameTicks)
    }

    val snappedTarget = Timebase.snapTicksToFrame(targetDurationTicks, seq.frameRate)
      .coerceIn(frameTicks, maxDuration)
    val newSourceOut = (snappedTarget.toDouble() * clip.speed.coerceIn(0.1f, 8.0f).toDouble())
      .roundToLong()
      .coerceAtLeast(frameTicks)
    val adjustedKeyframes = clip.keyframes.map { kf ->
      if (kf.relativeTick > snappedTarget) kf.copy(relativeTick = snappedTarget) else kf
    }

    return replaceClipInTrack(
      project,
      track.id,
      clip.copy(
        sourceInTicks = 0L,
        sourceOutTicks = newSourceOut,
        keyframes = adjustedKeyframes,
      ),
    )
  }

  fun splitClipAtTick(
    project: VantaProject,
    clipId: String,
    splitTick: Long,
  ): Pair<VantaProject, TimelineClip?> {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project to null
    if (track.isLocked) return project to null
    val clip = track.clips.first { it.id == clipId }
    if (clip.isLocked) return project to null

    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val snappedSplit = Timebase.snapTicksToFrame(splitTick, seq.frameRate)
    if (snappedSplit <= clip.timelineStartTicks + frameTicks ||
      snappedSplit >= clip.timelineEndTicks - frameTicks
    ) {
      return project to null
    }

    val offsetTimeline = snappedSplit - clip.timelineStartTicks
    val offsetSource = (offsetTimeline.toDouble() * clip.speed.toDouble()).roundToLong()
    val splitSourceTick = (clip.sourceInTicks + offsetSource).coerceIn(
      clip.sourceInTicks + 1L,
      clip.sourceOutTicks - 1L,
    )

    val leftClip = clip.copy(
      sourceOutTicks = splitSourceTick,
      keyframes = clip.keyframes.filter { it.relativeTick <= offsetTimeline },
    )

    val rightClip = clip.copy(
      id = UUID.randomUUID().toString(),
      timelineStartTicks = snappedSplit,
      sourceInTicks = splitSourceTick,
      keyframes = clip.keyframes
        .filter { it.relativeTick >= offsetTimeline }
        .map { it.copy(id = UUID.randomUUID().toString(), relativeTick = it.relativeTick - offsetTimeline) },
    )

    val updated = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id == track.id) {
            t.copy(
              clips = (t.clips.filterNot { it.id == clipId } + leftClip + rightClip)
                .sortedBy { it.timelineStartTicks },
            )
          } else {
            t
          }
        },
      )
    }
    return updated to rightClip
  }

  fun deleteClip(
    project: VantaProject,
    clipId: String,
    ripple: Boolean,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.isLocked) return project
    val target = track.clips.first { it.id == clipId }
    if (target.isLocked) return project
    val removedDuration = target.timelineDurationTicks
    val removedEnd = target.timelineEndTicks

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id != track.id) {
            t
          } else {
            val remaining = t.clips.filterNot { it.id == clipId }
            val adjusted = if (ripple) {
              remaining.map { c ->
                if (c.timelineStartTicks >= removedEnd) {
                  c.copy(timelineStartTicks = (c.timelineStartTicks - removedDuration).coerceAtLeast(0L))
                } else {
                  c
                }
              }
            } else {
              remaining
            }
            t.copy(clips = adjusted.sortedBy { it.timelineStartTicks })
          }
        },
      )
    }
  }

  fun duplicateClip(
    project: VantaProject,
    clipId: String,
  ): Pair<VantaProject, TimelineClip?> {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project to null
    if (track.isLocked) return project to null
    val clip = track.clips.first { it.id == clipId }

    val start = findNonOverlappingStart(
      desiredStart = clip.timelineEndTicks,
      duration = clip.timelineDurationTicks,
      existingClips = track.clips,
      ignoreClipIds = emptySet(),
    )
    val copyClip = clip.copy(
      id = UUID.randomUUID().toString(),
      timelineStartTicks = start,
      groupId = null,
      keyframes = clip.keyframes.map { it.copy(id = UUID.randomUUID().toString()) },
    )
    val updated = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id == track.id) {
            t.copy(clips = (t.clips + copyClip).sortedBy { it.timelineStartTicks })
          } else {
            t
          }
        },
      )
    }
    return updated to copyClip
  }

  fun trimClipToTick(
    project: VantaProject,
    clipId: String,
    targetTick: Long,
    trimStart: Boolean,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
    if (track.isLocked) return project
    val clip = track.clips.first { it.id == clipId }
    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val snapped = Timebase.snapTicksToFrame(targetTick.coerceAtLeast(0L), seq.frameRate)
    return if (trimStart) {
      if (snapped >= clip.timelineEndTicks - frameTicks) return project
      trimClipIn(project, clipId, snapped, snapEnabled = false, snapThresholdTicks = 0L)
    } else {
      if (snapped <= clip.timelineStartTicks + frameTicks) return project
      trimClipOut(project, clipId, snapped, snapEnabled = false, snapThresholdTicks = 0L)
    }
  }

  fun closeGapsOnTrack(
    project: VantaProject,
    trackId: String,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { it.id == trackId } ?: return project
    if (track.isLocked || track.clips.isEmpty()) return project

    var cursor = 0L
    val packed = track.clips.sortedBy { it.timelineStartTicks }.map { clip ->
      val updated = if (clip.timelineStartTicks == cursor) clip else clip.copy(timelineStartTicks = cursor)
      cursor += updated.timelineDurationTicks
      updated
    }
    if (packed == track.clips) return project

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id == trackId) t.copy(clips = packed) else t
        },
      )
    }
  }

  fun applyStyleToTrackClips(
    project: VantaProject,
    sourceClipId: String,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == sourceClipId } } ?: return project
    if (track.isLocked || track.clips.size < 2) return project
    val source = track.clips.first { it.id == sourceClipId }

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id != track.id) {
            t
          } else {
            t.copy(
              clips = t.clips.map { target ->
                if (target.id == source.id) {
                  target
                } else {
                  target.copy(
                    color = source.color,
                    animeFx = source.animeFx.copy(
                      captionText = target.animeFx.captionText,
                      captionStyle = target.animeFx.captionStyle,
                      captionPositionY = target.animeFx.captionPositionY,
                    ),
                    effects = source.effects.map { it.copy(id = UUID.randomUUID().toString()) },
                    nodeGraph = source.nodeGraph.copy(),
                  )
                }
              },
            )
          }
        },
      )
    }
  }

  fun toggleGroupClips(
    project: VantaProject,
    clipIds: Set<String>,
  ): VantaProject {
    if (clipIds.size < 2) return project
    val seq = project.activeSequence
    val selectedClips = seq.tracks.flatMap { it.clips }.filter { it.id in clipIds }
    val existingGroups = selectedClips.mapNotNull { it.groupId }.distinct()
    val newGroupId = if (existingGroups.size == 1 && selectedClips.all { it.groupId == existingGroups.first() }) {
      null // Ungroup
    } else {
      UUID.randomUUID().toString()
    }
    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { track ->
          track.copy(
            clips = track.clips.map { clip ->
              if (clip.id in clipIds) clip.copy(groupId = newGroupId) else clip
            },
          )
        },
      )
    }
  }

  fun createNestedSequenceFromClips(
    project: VantaProject,
    clipIds: Set<String>,
    nestedName: String,
  ): VantaProject {
    if (clipIds.isEmpty()) return project
    val seq = project.activeSequence
    val selectedClips = seq.tracks.flatMap { t -> t.clips.map { t to it } }.filter { it.second.id in clipIds }
    if (selectedClips.isEmpty()) return project

    val minStart = selectedClips.minOf { it.second.timelineStartTicks }
    val maxEnd = selectedClips.maxOf { it.second.timelineEndTicks }
    val nestedDuration = (maxEnd - minStart).coerceAtLeast(Timebase.ticksPerFrame(seq.frameRate))

    val nestedTracks = seq.tracks.mapNotNull { track ->
      val matching = track.clips.filter { it.id in clipIds }
      if (matching.isEmpty()) null else {
        track.copy(
          id = UUID.randomUUID().toString(),
          clips = matching.map { it.copy(timelineStartTicks = it.timelineStartTicks - minStart) },
        )
      }
    }

    val nestedSeqId = UUID.randomUUID().toString()
    val nestedSeq = VantaSequence(
      id = nestedSeqId,
      name = nestedName,
      width = seq.width,
      height = seq.height,
      frameRate = seq.frameRate,
      tracks = nestedTracks,
    )

    val primaryVideoTrack = selectedClips
      .map { it.first }
      .filter { it.type == TrackType.VIDEO && !it.isLocked }
      .minByOrNull { it.index }
      ?: seq.tracks.filter { it.type == TrackType.VIDEO && !it.isLocked }.minByOrNull { it.index }
      ?: return project

    val nestedClip = TimelineClip(
      mediaAssetId = "nested:$nestedSeqId",
      label = nestedName,
      trackType = TrackType.VIDEO,
      timelineStartTicks = minStart,
      sourceInTicks = 0L,
      sourceOutTicks = nestedDuration,
      nestedSequenceId = nestedSeqId,
    )

    val updatedMain = project.updateActiveSequence { mainSeq ->
      mainSeq.copy(
        tracks = mainSeq.tracks.map { t ->
          val stripped = t.clips.filterNot { it.id in clipIds }
          if (t.id == primaryVideoTrack.id) {
            t.copy(clips = (stripped + nestedClip).sortedBy { it.timelineStartTicks })
          } else {
            t.copy(clips = stripped)
          }
        },
      )
    }

    return updatedMain.copy(sequences = updatedMain.sequences + nestedSeq)
  }

  fun addTrack(project: VantaProject, type: TrackType): VantaProject {
    return project.updateActiveSequence { seq ->
      val sameType = seq.tracks.filter { it.type == type }
      val nextIndex = (sameType.maxOfOrNull { it.index } ?: -1) + 1
      val prefix = if (type == TrackType.VIDEO) "V" else "A"
      val newTrack = TimelineTrack(
        name = "$prefix${nextIndex + 1}",
        type = type,
        index = nextIndex,
        heightDp = if (type == TrackType.VIDEO) 56f else 50f,
      )
      val videoTracks = seq.tracks.filter { it.type == TrackType.VIDEO }
      val audioTracks = seq.tracks.filter { it.type == TrackType.AUDIO }
      val ordered = if (type == TrackType.VIDEO) {
        (listOf(newTrack) + videoTracks).sortedByDescending { it.index } +
          audioTracks.sortedBy { it.index }
      } else {
        videoTracks.sortedByDescending { it.index } +
          (audioTracks + newTrack).sortedBy { it.index }
      }
      seq.copy(tracks = ordered)
    }
  }

  fun updateTrack(
    project: VantaProject,
    trackId: String,
    transform: (TimelineTrack) -> TimelineTrack,
  ): VantaProject {
    return project.updateActiveSequence { seq ->
      seq.copy(tracks = seq.tracks.map { if (it.id == trackId) transform(it) else it })
    }
  }

  private fun normalizeTrackOrder(tracks: List<TimelineTrack>): List<TimelineTrack> {
    val videoTracks = tracks.filter { it.type == TrackType.VIDEO }
      .sortedBy { it.index }
      .mapIndexed { idx, track -> track.copy(index = idx) }
      .sortedByDescending { it.index }
    val audioTracks = tracks.filter { it.type == TrackType.AUDIO }
      .sortedBy { it.index }
      .mapIndexed { idx, track -> track.copy(index = idx) }
    return videoTracks + audioTracks
  }

  fun moveTrackByDelta(project: VantaProject, trackId: String, delta: Int): VantaProject {
    return project.updateActiveSequence { seq ->
      val target = seq.tracks.firstOrNull { it.id == trackId } ?: return@updateActiveSequence seq
      val sameType = seq.tracks.filter { it.type == target.type }.sortedBy { it.index }.toMutableList()
      val curIdx = sameType.indexOfFirst { it.id == trackId }
      if (curIdx < 0) return@updateActiveSequence seq
      val nextIdx = (curIdx + delta).coerceIn(0, sameType.lastIndex)
      if (curIdx == nextIdx) return@updateActiveSequence seq
      val moved = sameType.removeAt(curIdx)
      sameType.add(nextIdx, moved)
      val reindexed = sameType.mapIndexed { i, t -> t.copy(index = i) }
      val others = seq.tracks.filter { it.type != target.type }
      seq.copy(tracks = normalizeTrackOrder(reindexed + others))
    }
  }

  fun bringTrackToFront(project: VantaProject, trackId: String): VantaProject {
    return project.updateActiveSequence { seq ->
      val target = seq.tracks.firstOrNull { it.id == trackId } ?: return@updateActiveSequence seq
      val sameType = seq.tracks.filter { it.type == target.type }.sortedBy { it.index }.toMutableList()
      val curIdx = sameType.indexOfFirst { it.id == trackId }
      if (curIdx < 0 || curIdx == sameType.lastIndex) return@updateActiveSequence seq
      val moved = sameType.removeAt(curIdx)
      sameType.add(moved)
      val reindexed = sameType.mapIndexed { i, t -> t.copy(index = i) }
      val others = seq.tracks.filter { it.type != target.type }
      seq.copy(tracks = normalizeTrackOrder(reindexed + others))
    }
  }

  fun sendTrackToBack(project: VantaProject, trackId: String): VantaProject {
    return project.updateActiveSequence { seq ->
      val target = seq.tracks.firstOrNull { it.id == trackId } ?: return@updateActiveSequence seq
      val sameType = seq.tracks.filter { it.type == target.type }.sortedBy { it.index }.toMutableList()
      val curIdx = sameType.indexOfFirst { it.id == trackId }
      if (curIdx <= 0) return@updateActiveSequence seq
      val moved = sameType.removeAt(curIdx)
      sameType.add(0, moved)
      val reindexed = sameType.mapIndexed { i, t -> t.copy(index = i) }
      val others = seq.tracks.filter { it.type != target.type }
      seq.copy(tracks = normalizeTrackOrder(reindexed + others))
    }
  }

  fun reorderTrack(project: VantaProject, trackId: String, targetOrderIndex: Int): VantaProject {
    return project.updateActiveSequence { seq ->
      val target = seq.tracks.firstOrNull { it.id == trackId } ?: return@updateActiveSequence seq
      val sameType = seq.tracks.filter { it.type == target.type }.sortedBy { it.index }.toMutableList()
      val curIdx = sameType.indexOfFirst { it.id == trackId }
      if (curIdx < 0) return@updateActiveSequence seq
      val clamped = targetOrderIndex.coerceIn(0, sameType.lastIndex)
      val moved = sameType.removeAt(curIdx)
      sameType.add(clamped, moved)
      val reindexed = sameType.mapIndexed { i, t -> t.copy(index = i) }
      val others = seq.tracks.filter { it.type != target.type }
      seq.copy(tracks = normalizeTrackOrder(reindexed + others))
    }
  }

  fun removeTrack(project: VantaProject, trackId: String): VantaProject {
    return project.updateActiveSequence { seq ->
      val target = seq.tracks.firstOrNull { it.id == trackId } ?: return@updateActiveSequence seq
      val sameTypeCount = seq.tracks.count { it.type == target.type }
      if (sameTypeCount <= 1) return@updateActiveSequence seq
      seq.copy(tracks = normalizeTrackOrder(seq.tracks.filterNot { it.id == trackId }))
    }
  }

  fun renameTrack(project: VantaProject, trackId: String, newName: String): VantaProject {
    val clean = newName.trim().ifEmpty { return project }
    return updateTrack(project, trackId) { it.copy(name = clean) }
  }

  fun setTrackFolder(project: VantaProject, trackId: String, folderName: String?): VantaProject {
    val clean = folderName?.trim()?.takeIf { it.isNotEmpty() }
    return updateTrack(project, trackId) { it.copy(folderName = clean) }
  }

  fun toggleTrackFolderCollapsed(project: VantaProject, trackId: String): VantaProject {
    return updateTrack(project, trackId) { it.copy(folderCollapsed = !it.folderCollapsed) }
  }

  fun setClipParent(project: VantaProject, clipId: String, parentClipId: String?): VantaProject {
    if (parentClipId == clipId) return project
    val seq = project.activeSequence
    val allClips = seq.tracks.flatMap { it.clips }.associateBy { it.id }
    if (parentClipId != null) {
      // Prevent parent-child cycles
      var cur: String? = parentClipId
      val visited = mutableSetOf(clipId)
      while (cur != null) {
        if (!visited.add(cur)) return project
        cur = allClips[cur]?.parentClipId
      }
    }
    return updateClip(project, clipId) { it.copy(parentClipId = parentClipId) }
  }

  fun copyClipPropertiesToTarget(
    project: VantaProject,
    sourceClipId: String,
    targetClipId: String,
  ): VantaProject {
    if (sourceClipId == targetClipId) return project
    val source = project.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == sourceClipId }
      ?: return project
    return updateClip(project, targetClipId) { target ->
      if (target.isLocked) target else target.copy(
        transform = source.transform,
        color = source.color,
        camera = source.camera,
        ripple = source.ripple,
        quality = source.quality,
        effects = source.effects.map { it.copy(id = java.util.UUID.randomUUID().toString()) },
        keyframes = source.keyframes.map {
          it.copy(
            id = java.util.UUID.randomUUID().toString(),
            relativeTick = it.relativeTick.coerceIn(0L, target.timelineDurationTicks),
          )
        },
      )
    }
  }

  fun addMarker(project: VantaProject, tick: Long, label: String): VantaProject {
    val snapped = Timebase.snapTicksToFrame(tick, project.activeSequence.frameRate)
    val marker = TimelineMarker(
      tick = snapped,
      label = label.ifBlank { "M${project.activeSequence.markers.size + 1}" },
    )
    return project.updateActiveSequence { seq ->
      seq.copy(markers = (seq.markers + marker).sortedBy { it.tick })
    }
  }

  fun removeMarker(project: VantaProject, markerId: String): VantaProject {
    return project.updateActiveSequence { seq ->
      seq.copy(markers = seq.markers.filterNot { it.id == markerId })
    }
  }

  fun updateClip(
    project: VantaProject,
    clipId: String,
    transform: (TimelineClip) -> TimelineClip,
  ): VantaProject {
    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.clips.none { it.id == clipId }) {
            track
          } else {
            track.copy(clips = track.clips.map { if (it.id == clipId) transform(it) else it })
          }
        },
      )
    }
  }

  fun basePropertyValue(clip: TimelineClip, property: KeyframedProperty): Float {
    return when (property) {
      KeyframedProperty.POSITION_X -> clip.transform.positionX
      KeyframedProperty.POSITION_Y -> clip.transform.positionY
      KeyframedProperty.SCALE -> clip.transform.scale
      KeyframedProperty.ROTATION -> clip.transform.rotationDeg
      KeyframedProperty.OPACITY -> clip.transform.opacity
      KeyframedProperty.EXPOSURE -> clip.color.exposure
      KeyframedProperty.CONTRAST -> clip.color.contrast
      KeyframedProperty.SATURATION -> clip.color.saturation
      KeyframedProperty.EFFECT_INTENSITY -> clip.effects.firstOrNull { it.isEnabled }?.intensity ?: 0.65f
      KeyframedProperty.CAMERA_PAN_X -> clip.camera.panX
      KeyframedProperty.CAMERA_PAN_Y -> clip.camera.panY
      KeyframedProperty.CAMERA_ZOOM -> clip.camera.zoom
      KeyframedProperty.CAMERA_ROLL -> clip.camera.rollDeg
      KeyframedProperty.CAMERA_PITCH -> clip.camera.pitchXDeg
      KeyframedProperty.CAMERA_YAW -> clip.camera.yawYDeg
      KeyframedProperty.AUDIO_VOLUME -> clip.audio.volumeDb
    }
  }

  fun evaluateBaseKeyframedValue(
    clip: TimelineClip,
    property: KeyframedProperty,
    timelineTick: Long,
    targetEffectId: String? = null,
  ): Float {
    val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val base = if (property == KeyframedProperty.EFFECT_INTENSITY && targetEffectId != null) {
      clip.effects.firstOrNull { it.id == targetEffectId }?.intensity ?: 0.65f
    } else {
      basePropertyValue(clip, property)
    }
    return evaluateKeyframesAtRelativeTick(clip, property, base, relTick, targetEffectId)
  }

  fun evaluateCubicBezierProgress(
    rawT: Float,
    handleOutX: Float,
    handleOutY: Float,
    handleInX: Float,
    handleInY: Float,
  ): Float {
    val xTarget = rawT.coerceIn(0f, 1f)
    if (xTarget <= 0f) return 0f
    if (xTarget >= 1f) return 1f
    val p1x = handleOutX.coerceIn(0.01f, 0.99f)
    val p1y = handleOutY
    val p2x = (1f + handleInX).coerceIn(0.01f, 0.99f)
    val p2y = 1f + handleInY

    fun sampleX(u: Float): Float {
      val inv = 1f - u
      return 3f * inv * inv * u * p1x + 3f * inv * u * u * p2x + u * u * u
    }

    fun sampleDX(u: Float): Float {
      val inv = 1f - u
      return 3f * inv * inv * p1x + 6f * inv * u * (p2x - p1x) + 3f * u * u * (1f - p2x)
    }

    fun sampleY(u: Float): Float {
      val inv = 1f - u
      return 3f * inv * inv * u * p1y + 3f * inv * u * u * p2y + u * u * u
    }

    var u = xTarget
    for (iter in 0 until 7) {
      val err = sampleX(u) - xTarget
      if (abs(err) < 1e-4f) return sampleY(u)
      val dx = sampleDX(u)
      if (abs(dx) < 1e-5f) break
      u = (u - err / dx).coerceIn(0f, 1f)
    }
    var lo = 0f
    var hi = 1f
    u = xTarget
    for (iter in 0 until 12) {
      val x = sampleX(u)
      if (abs(x - xTarget) < 1e-4f) break
      if (x < xTarget) lo = u else hi = u
      u = (lo + hi) * 0.5f
    }
    return sampleY(u)
  }

  private fun evaluateKeyframesAtRelativeTick(
    clip: TimelineClip,
    property: KeyframedProperty,
    base: Float,
    relTick: Long,
    targetEffectId: String? = null,
  ): Float {
    val kfs = clip.keyframes.filter {
      it.property == property &&
        (targetEffectId == null || it.targetEffectId == null || it.targetEffectId == targetEffectId)
    }.sortedBy { it.relativeTick }
    if (kfs.isEmpty()) return base
    if (relTick <= kfs.first().relativeTick) return kfs.first().value
    if (relTick >= kfs.last().relativeTick) return kfs.last().value
    for (i in 0 until kfs.lastIndex) {
      val a = kfs[i]
      val b = kfs[i + 1]
      if (relTick in a.relativeTick..b.relativeTick) {
        val span = (b.relativeTick - a.relativeTick).coerceAtLeast(1L)
        val rawT = (relTick - a.relativeTick).toFloat() / span.toFloat()
        val t = when (a.interpolation) {
          InterpolationMode.LINEAR -> rawT
          InterpolationMode.EASE_IN -> rawT.pow(2f)
          InterpolationMode.EASE_OUT -> 1f - (1f - rawT).pow(2f)
          InterpolationMode.EASE_IN_OUT ->
            if (rawT < 0.5f) 2f * rawT * rawT else 1f - (-2f * rawT + 2f).pow(2f) / 2f
          InterpolationMode.HOLD -> 0f
          InterpolationMode.BEZIER ->
            evaluateCubicBezierProgress(
              rawT = rawT,
              handleOutX = a.handleOutX,
              handleOutY = a.handleOutY,
              handleInX = b.handleInX,
              handleInY = b.handleInY,
            )
        }
        return a.value + (b.value - a.value) * t
      }
    }
    return base
  }

  fun hasKeyframeAtTick(
    clip: TimelineClip,
    property: KeyframedProperty,
    timelineTick: Long,
    frameRate: RationalRate,
  ): Boolean {
    if (timelineTick < clip.timelineStartTicks || timelineTick > clip.timelineEndTicks) return false
    val frameTicks = Timebase.ticksPerFrame(frameRate)
    val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    return clip.keyframes.any {
      it.property == property && abs(it.relativeTick - relTick) <= frameTicks / 2
    }
  }

  fun hasAnyKeyframeAtTick(
    clip: TimelineClip,
    timelineTick: Long,
    frameRate: RationalRate,
    properties: Collection<KeyframedProperty> = KeyframedProperty.entries,
  ): Boolean {
    if (timelineTick < clip.timelineStartTicks || timelineTick > clip.timelineEndTicks) return false
    val frameTicks = Timebase.ticksPerFrame(frameRate)
    val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    return clip.keyframes.any {
      it.property in properties && abs(it.relativeTick - relTick) <= frameTicks / 2
    }
  }

  fun findAdjacentKeyframeTick(
    clip: TimelineClip,
    timelineTick: Long,
    forward: Boolean,
    frameRate: RationalRate,
  ): Long? {
    if (clip.keyframes.isEmpty()) return null
    val tolerance = Timebase.ticksPerFrame(frameRate) / 2
    val distinctAbsoluteTicks = clip.keyframes
      .map { clip.timelineStartTicks + it.relativeTick }
      .distinct()
      .sorted()
    return if (forward) {
      distinctAbsoluteTicks.firstOrNull { it > timelineTick + tolerance }
    } else {
      distinctAbsoluteTicks.lastOrNull { it < timelineTick - tolerance }
    }
  }

  fun upsertKeyframe(
    project: VantaProject,
    clipId: String,
    property: KeyframedProperty,
    timelineTick: Long,
    value: Float,
    interpolation: InterpolationMode = InterpolationMode.LINEAR,
    targetEffectId: String? = null,
  ): VantaProject {
    val frameTicks = Timebase.ticksPerFrame(project.activeSequence.frameRate)
    return updateClip(project, clipId) { clip ->
      val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
      val existing = clip.keyframes.firstOrNull {
        it.property == property &&
          it.targetEffectId == targetEffectId &&
          abs(it.relativeTick - relTick) <= frameTicks / 2
      }
      val updatedList = if (existing != null) {
        clip.keyframes.map { if (it.id == existing.id) it.copy(value = value) else it }
      } else {
        (clip.keyframes + PropertyKeyframe(
          property = property,
          relativeTick = relTick,
          value = value,
          interpolation = interpolation,
          targetEffectId = targetEffectId,
        )).sortedBy { it.relativeTick }
      }
      clip.copy(keyframes = updatedList)
    }
  }

  fun deleteKeyframe(
    project: VantaProject,
    clipId: String,
    keyframeId: String,
  ): VantaProject {
    return updateClip(project, clipId) { clip ->
      clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId })
    }
  }

  fun duplicateKeyframe(
    project: VantaProject,
    clipId: String,
    keyframeId: String,
    offsetTicks: Long = Timebase.ticksPerFrame(project.activeSequence.frameRate) * 4L,
  ): VantaProject {
    val frameRate = project.activeSequence.frameRate
    return updateClip(project, clipId) { clip ->
      val src = clip.keyframes.firstOrNull { it.id == keyframeId } ?: return@updateClip clip
      val rawTarget = (src.relativeTick + offsetTicks).coerceIn(0L, clip.timelineDurationTicks)
      val snapped = Timebase.snapTicksToFrame(rawTarget, frameRate).coerceIn(0L, clip.timelineDurationTicks)
      val clone = src.copy(
        id = java.util.UUID.randomUUID().toString(),
        relativeTick = snapped,
      )
      clip.copy(keyframes = (clip.keyframes + clone).sortedBy { it.relativeTick })
    }
  }

  fun moveKeyframe(
    project: VantaProject,
    clipId: String,
    keyframeId: String,
    newRelativeTick: Long,
    newValue: Float? = null,
  ): VantaProject {
    val frameRate = project.activeSequence.frameRate
    return updateClip(project, clipId) { clip ->
      val snappedRel = Timebase.snapTicksToFrame(
        newRelativeTick.coerceIn(0L, clip.timelineDurationTicks),
        frameRate,
      ).coerceIn(0L, clip.timelineDurationTicks)
      val nextKfs = clip.keyframes.map { kf ->
        if (kf.id == keyframeId) {
          kf.copy(
            relativeTick = snappedRel,
            value = newValue ?: kf.value,
          )
        } else {
          kf
        }
      }.sortedBy { it.relativeTick }
      clip.copy(keyframes = nextKfs)
    }
  }

  fun updateKeyframeCurve(
    project: VantaProject,
    clipId: String,
    keyframeId: String,
    interpolation: InterpolationMode? = null,
    handleInX: Float? = null,
    handleInY: Float? = null,
    handleOutX: Float? = null,
    handleOutY: Float? = null,
  ): VantaProject {
    return updateClip(project, clipId) { clip ->
      clip.copy(
        keyframes = clip.keyframes.map { kf ->
          if (kf.id == keyframeId) {
            kf.copy(
              interpolation = interpolation ?: kf.interpolation,
              handleInX = (handleInX ?: kf.handleInX).coerceIn(-0.98f, -0.02f),
              handleInY = (handleInY ?: kf.handleInY).coerceIn(-2.0f, 2.0f),
              handleOutX = (handleOutX ?: kf.handleOutX).coerceIn(0.02f, 0.98f),
              handleOutY = (handleOutY ?: kf.handleOutY).coerceIn(-2.0f, 2.0f),
            )
          } else {
            kf
          }
        },
      )
    }
  }

  fun copyOrMoveKeyframeToProperty(
    project: VantaProject,
    clipId: String,
    keyframeId: String,
    targetProperty: KeyframedProperty,
    keepOriginal: Boolean,
  ): VantaProject {
    return updateClip(project, clipId) { clip ->
      val src = clip.keyframes.firstOrNull { it.id == keyframeId } ?: return@updateClip clip
      val migrated = src.copy(
        id = if (keepOriginal) java.util.UUID.randomUUID().toString() else src.id,
        property = targetProperty,
      )
      val baseList = if (keepOriginal) clip.keyframes else clip.keyframes.filterNot { it.id == keyframeId }
      val deduped = baseList.filterNot {
        it.property == targetProperty && abs(it.relativeTick - migrated.relativeTick) <= 10L
      }
      clip.copy(keyframes = (deduped + migrated).sortedBy { it.relativeTick })
    }
  }

  fun toggleKeyframe(
    project: VantaProject,
    clipId: String,
    property: KeyframedProperty,
    timelineTick: Long,
    currentValue: Float,
    interpolation: InterpolationMode = InterpolationMode.LINEAR,
    targetEffectId: String? = null,
  ): VantaProject {
    val frameTicks = Timebase.ticksPerFrame(project.activeSequence.frameRate)
    return updateClip(project, clipId) { clip ->
      val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
      val existing = clip.keyframes.firstOrNull {
        it.property == property &&
          (targetEffectId == null || it.targetEffectId == targetEffectId) &&
          abs(it.relativeTick - relTick) <= frameTicks / 2
      }
      val newKeyframes = if (existing != null) {
        clip.keyframes.filterNot { it.id == existing.id }
      } else {
        (clip.keyframes + PropertyKeyframe(
          property = property,
          relativeTick = relTick,
          value = currentValue,
          interpolation = interpolation,
          targetEffectId = targetEffectId,
        )).sortedBy { it.relativeTick }
      }
      clip.copy(keyframes = newKeyframes)
    }
  }

  fun toggleKeyframesGroup(
    project: VantaProject,
    clipId: String,
    properties: List<KeyframedProperty>,
    timelineTick: Long,
    valueProvider: (TimelineClip, KeyframedProperty) -> Float,
    interpolation: InterpolationMode = InterpolationMode.LINEAR,
  ): VantaProject {
    val frameTicks = Timebase.ticksPerFrame(project.activeSequence.frameRate)
    return updateClip(project, clipId) { clip ->
      val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
      val existingAtPlayhead = clip.keyframes.filter {
        it.property in properties && abs(it.relativeTick - relTick) <= frameTicks / 2
      }
      val newKeyframes = if (existingAtPlayhead.isNotEmpty()) {
        val removeIds = existingAtPlayhead.map { it.id }.toSet()
        clip.keyframes.filterNot { it.id in removeIds }
      } else {
        val added = properties.map { prop ->
          PropertyKeyframe(
            property = prop,
            relativeTick = relTick,
            value = valueProvider(clip, prop),
            interpolation = interpolation,
          )
        }
        (clip.keyframes + added).sortedBy { it.relativeTick }
      }
      clip.copy(keyframes = newKeyframes)
    }
  }

  /**
   * Fast, allocation-light lookup of the topmost active visual clip for 60fps playback loops.
   */
  fun findActiveVisualClip(project: VantaProject, tick: Long): Pair<TimelineTrack, TimelineClip>? {
    val tracks = project.activeSequence.tracks
    var bestTrack: TimelineTrack? = null
    var bestClip: TimelineClip? = null
    for (i in tracks.indices) {
      val track = tracks[i]
      if (track.type != TrackType.VIDEO || !track.isVisible) continue
      if (bestTrack != null && track.index <= bestTrack.index) continue
      val clips = track.clips
      for (cIdx in clips.indices) {
        val clip = clips[cIdx]
        if (clip.isEnabled && tick >= clip.timelineStartTicks && tick < clip.timelineEndTicks) {
          bestTrack = track
          bestClip = clip
          break
        }
      }
    }
    return if (bestTrack != null && bestClip != null) bestTrack to bestClip else null
  }

  /**
   * Zero-allocation lookup for the topmost enabled VIDEO asset clip at [tick],
   * skipping image overlays and adjustment layers so underlying video stays in sync.
   */
  fun findActiveVideoLayer(project: VantaProject, tick: Long): Pair<TimelineTrack, TimelineClip>? {
    val tracks = project.activeSequence.tracks
    val pool = project.mediaPool
    var bestTrack: TimelineTrack? = null
    var bestClip: TimelineClip? = null
    for (i in tracks.indices) {
      val track = tracks[i]
      if (track.type != TrackType.VIDEO || !track.isVisible) continue
      if (bestTrack != null && track.index <= bestTrack.index) continue
      val clips = track.clips
      for (cIdx in clips.indices) {
        val clip = clips[cIdx]
        if (!clip.isEnabled || tick < clip.timelineStartTicks || tick >= clip.timelineEndTicks) continue
        if (clip.clipRole == com.example.vanta.core.model.ClipRole.ADJUSTMENT_LAYER) continue
        val isVideoAsset = pool.any { it.id == clip.mediaAssetId && it.type == MediaType.VIDEO }
        if (isVideoAsset) {
          bestTrack = track
          bestClip = clip
          break
        }
      }
    }
    return if (bestTrack != null && bestClip != null) bestTrack to bestClip else null
  }

  /**
   * Fast, allocation-light lookup of the primary active audible clip for 60fps playback loops.
   */
  fun findActiveAudioClip(project: VantaProject, tick: Long): Pair<TimelineTrack, TimelineClip>? {
    val tracks = project.activeSequence.tracks
    var anySolo = false
    for (i in tracks.indices) {
      val t = tracks[i]
      if (t.type == TrackType.AUDIO && t.isSolo) {
        anySolo = true
        break
      }
    }
    for (i in tracks.indices) {
      val track = tracks[i]
      if (track.type != TrackType.AUDIO || track.isMuted || (anySolo && !track.isSolo)) continue
      val clips = track.clips
      for (cIdx in clips.indices) {
        val clip = clips[cIdx]
        if (clip.isEnabled && tick >= clip.timelineStartTicks && tick < clip.timelineEndTicks) {
          return track to clip
        }
      }
    }
    return null
  }

  fun playbackRequiresContinuousSync(visualClip: TimelineClip?, audioClip: TimelineClip?): Boolean {
    val needsVelocitySync = visualClip != null && (
      visualClip.velocity.preset != com.example.vanta.core.model.VelocityPreset.NORMAL ||
        visualClip.velocity.isReversed ||
        visualClip.velocity.isTimeFreeze ||
        visualClip.velocity.points.size > 2
      )
    val needsAudioFadeSync = audioClip != null &&
      (audioClip.audio.fadeInTicks > 0L || audioClip.audio.fadeOutTicks > 0L)
    return needsVelocitySync || needsAudioFadeSync
  }

  /**
   * Evaluates ALL visible overlapping visual layers sorted bottom-to-top by track.index
   * (Z-order), applying adjustment layers, EffectTargetScope sharing, and parent-child inheritance.
   */
  fun evaluateActiveVisualStack(project: VantaProject, tick: Long): List<EvaluatedClipState> {
    val seq = project.activeSequence
    val visibleTracksTopFirst = seq.tracks
      .filter { it.type == TrackType.VIDEO && it.isVisible }
      .sortedByDescending { it.index }

    val activeAudioPeaks = seq.tracks
      .filter { it.type == TrackType.AUDIO && !it.isMuted }
      .flatMap { it.clips }
      .firstOrNull { it.isEnabled && tick >= it.timelineStartTicks && tick < it.timelineEndTicks }
      ?.let { audioClip -> project.mediaPool.firstOrNull { it.id == audioClip.mediaAssetId }?.waveformPeaks }
      ?: emptyList()

    val activeClipsOnTracks = visibleTracksTopFirst.mapNotNull { track ->
      val clip = track.clips.firstOrNull {
        it.isEnabled && tick >= it.timelineStartTicks && tick < it.timelineEndTicks
      }
      if (clip != null) track to clip else null
    }
    if (activeClipsOnTracks.isEmpty()) return emptyList()

    val sharedCompositionEffects = activeClipsOnTracks
      .flatMap { (_, c) -> c.effects }
      .filter {
        it.isEnabled && (it.targetScope == com.example.vanta.core.model.EffectTargetScope.ENTIRE_COMPOSITION ||
          it.targetScope == com.example.vanta.core.model.EffectTargetScope.MULTI_SELECTED ||
          it.targetScope == com.example.vanta.core.model.EffectTargetScope.GROUP)
      }

    // Iterate top-to-bottom so adjustment layers cascade down only to underlying layers
    val adjustmentStack = mutableListOf<TimelineClip>()
    val evaluatedTopToBottom = mutableListOf<EvaluatedClipState>()
    val allActiveById = activeClipsOnTracks.associate { it.second.id to it }

    for ((track, rawClip) in activeClipsOnTracks) {
      if (rawClip.clipRole == com.example.vanta.core.model.ClipRole.ADJUSTMENT_LAYER) {
        adjustmentStack += rawClip
        continue
      }
      val targetedSharedFx = sharedCompositionEffects.filter { fx ->
        when (fx.targetScope) {
          com.example.vanta.core.model.EffectTargetScope.ENTIRE_COMPOSITION -> true
          com.example.vanta.core.model.EffectTargetScope.MULTI_SELECTED -> rawClip.id in fx.targetClipIds
          com.example.vanta.core.model.EffectTargetScope.GROUP ->
            fx.targetGroupId != null && rawClip.groupId == fx.targetGroupId
          else -> false
        }
      }
      val effectiveClip = if (adjustmentStack.isEmpty() && targetedSharedFx.isEmpty()) {
        rawClip
      } else {
        val topAdj = adjustmentStack.firstOrNull()
        val combinedFx = (rawClip.effects + adjustmentStack.flatMap { it.effects } + targetedSharedFx)
          .distinctBy { it.id }
        rawClip.copy(
          color = topAdj?.color ?: rawClip.color,
          effects = combinedFx,
        )
      }

      val resolved = resolveSingleOrNestedState(
        project = project,
        clip = effectiveClip,
        track = track,
        tick = tick,
        activeAudioPeaks = activeAudioPeaks,
        markers = seq.markers,
      )
      evaluatedTopToBottom += applyParentInheritance(
        state = resolved,
        allActiveById = allActiveById,
        tick = tick,
        activeAudioPeaks = activeAudioPeaks,
        markers = seq.markers,
        mediaPool = project.mediaPool,
      )
    }

    // Return back-to-front (lowest track index rendered first, topmost track last)
    return evaluatedTopToBottom.reversed()
  }

  private fun resolveSingleOrNestedState(
    project: VantaProject,
    clip: TimelineClip,
    track: TimelineTrack,
    tick: Long,
    activeAudioPeaks: List<Float>,
    markers: List<TimelineMarker>,
  ): EvaluatedClipState {
    val nestedId = clip.nestedSequenceId
    if (nestedId != null) {
      val nestedSeq = project.sequences.firstOrNull { it.id == nestedId }
      if (nestedSeq != null) {
        val localTick = (tick - clip.timelineStartTicks).coerceAtLeast(0L)
        val innerTracks = nestedSeq.tracks.filter { it.type == TrackType.VIDEO && it.isVisible }.sortedByDescending { it.index }
        for (innerTrack in innerTracks) {
          val innerClip = innerTrack.clips.firstOrNull {
            it.isEnabled && localTick >= it.timelineStartTicks && localTick < it.timelineEndTicks
          } ?: continue
          val innerAsset = project.mediaPool.firstOrNull { it.id == innerClip.mediaAssetId }
          val evaluatedInner = evaluateClip(innerClip, innerAsset, innerTrack, localTick, activeAudioPeaks, markers)
          return evaluatedInner.copy(
            transform = evaluatedInner.transform.copy(
              positionX = evaluatedInner.transform.positionX + clip.transform.positionX,
              positionY = evaluatedInner.transform.positionY + clip.transform.positionY,
              scale = (evaluatedInner.transform.scale * clip.transform.scale).coerceIn(0.1f, 5f),
              rotationDeg = evaluatedInner.transform.rotationDeg + clip.transform.rotationDeg,
              opacity = (evaluatedInner.transform.opacity * clip.transform.opacity).coerceIn(0f, 1f),
            ),
          )
        }
      }
    }
    val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
    val peaks = if (activeAudioPeaks.isNotEmpty()) activeAudioPeaks else (asset?.waveformPeaks ?: emptyList())
    return evaluateClip(clip, asset, track, tick, peaks, markers)
  }

  private fun applyParentInheritance(
    state: EvaluatedClipState,
    allActiveById: Map<String, Pair<TimelineTrack, TimelineClip>>,
    tick: Long,
    activeAudioPeaks: List<Float>,
    markers: List<TimelineMarker>,
    mediaPool: List<MediaAsset>,
  ): EvaluatedClipState {
    var parentId: String? = state.clip.parentClipId ?: return state
    val visited = mutableSetOf(state.clip.id)
    var accTransform = state.transform
    while (parentId != null && visited.add(parentId)) {
      val pair = allActiveById[parentId] ?: break
      val (pTrack, pClip) = pair
      val pAsset = mediaPool.firstOrNull { it.id == pClip.mediaAssetId }
      val pEval = evaluateClip(pClip, pAsset, pTrack, tick, activeAudioPeaks, markers)
      accTransform = accTransform.copy(
        positionX = accTransform.positionX + pEval.transform.positionX,
        positionY = accTransform.positionY + pEval.transform.positionY,
        scale = (accTransform.scale * pEval.transform.scale).coerceIn(0.1f, 5f),
        rotationDeg = accTransform.rotationDeg + pEval.transform.rotationDeg,
        opacity = (accTransform.opacity * pEval.transform.opacity).coerceIn(0f, 1f),
      )
      parentId = pClip.parentClipId
    }
    return state.copy(transform = accTransform)
  }

  /**
   * Evaluates the primary active visual clip at the playhead, applying keyframe interpolation.
   */
  fun evaluateActiveVisualClip(project: VantaProject, tick: Long): EvaluatedClipState? {
    return evaluateActiveVisualStack(project, tick).lastOrNull()
  }

  fun evaluateActiveAudioClips(project: VantaProject, tick: Long): List<EvaluatedClipState> {
    val seq = project.activeSequence
    val audioTracks = seq.tracks.filter { it.type == TrackType.AUDIO }
    val anySolo = audioTracks.any { it.isSolo }
    val result = mutableListOf<EvaluatedClipState>()
    for (track in audioTracks) {
      if (track.isMuted || (anySolo && !track.isSolo)) continue
      val clip = track.clips.firstOrNull {
        it.isEnabled && tick >= it.timelineStartTicks && tick < it.timelineEndTicks
      } ?: continue
      val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
      result += evaluateClip(clip, asset, track, tick)
    }
    return result
  }

  fun evaluateClip(
    clip: TimelineClip,
    asset: MediaAsset?,
    track: TimelineTrack,
    timelineTick: Long,
    waveformPeaks: List<Float> = emptyList(),
    markers: List<TimelineMarker> = emptyList(),
  ): EvaluatedClipState {
    val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val normT = (relTick.toFloat() / clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val sourcePos = when {
      clip.isFreezeFrame && clip.freezeHoldSourceTick != null -> clip.freezeHoldSourceTick
      clip.velocity.points.size > 2 || clip.velocity.isReversed || clip.velocity.isTimeFreeze ||
        clip.velocity.preset != com.example.vanta.core.model.VelocityPreset.NORMAL -> {
        VelocityEngine.mapTimelineProgressToSourceTick(
          clip.velocity,
          normT,
          clip.sourceInTicks,
          clip.sourceOutTicks,
        )
      }
      else -> {
        val sourceOffset = (relTick.toDouble() * clip.speed.toDouble()).roundToLong()
        (clip.sourceInTicks + sourceOffset).coerceIn(clip.sourceInTicks, clip.sourceOutTicks)
      }
    }

    fun eval(prop: KeyframedProperty, base: Float, fxId: String? = null): Float =
      evaluateKeyframesAtRelativeTick(clip, prop, base, relTick, fxId)

    val effectiveCamera = clip.camera.copy(
      panX = eval(KeyframedProperty.CAMERA_PAN_X, clip.camera.panX),
      panY = eval(KeyframedProperty.CAMERA_PAN_Y, clip.camera.panY),
      zoom = eval(KeyframedProperty.CAMERA_ZOOM, clip.camera.zoom),
      rollDeg = eval(KeyframedProperty.CAMERA_ROLL, clip.camera.rollDeg),
      pitchXDeg = eval(KeyframedProperty.CAMERA_PITCH, clip.camera.pitchXDeg),
      yawYDeg = eval(KeyframedProperty.CAMERA_YAW, clip.camera.yawYDeg),
    )
    val camFrame = CameraEngine.evaluate(effectiveCamera, normT, clip.speed)

    val nodeFrame = NodeMotionEvaluator.evaluateCached(
      clip = clip,
      normT = normT,
      waveformPeaks = waveformPeaks,
      markers = markers,
      previewScale = 1f,
    )
    val animeFrame = TikTokAnimeEngine.evaluateAnimeFrame(
      clip = clip,
      normT = normT,
      beatMarkers = markers,
    )
    val compiledEffects = NodeCompositorEngine.compileGraphToEffects(clip).map { fx ->
      val hasFxKf = clip.keyframes.any {
        it.property == KeyframedProperty.EFFECT_INTENSITY &&
          (it.targetEffectId == null || it.targetEffectId == fx.id)
      }
      if (hasFxKf) {
        fx.copy(intensity = eval(KeyframedProperty.EFFECT_INTENSITY, fx.intensity, fx.id).coerceIn(0f, 1.5f))
      } else {
        fx
      }
    }
    val fxStackFrame = VantaFxStackEvaluator.evaluate(clip, normT, compiledEffects)

    val evaluatedTransform = ClipTransform(
      positionX = eval(KeyframedProperty.POSITION_X, clip.transform.positionX) +
        camFrame.translateX + nodeFrame.translateX + animeFrame.translateX + fxStackFrame.translateX,
      positionY = eval(KeyframedProperty.POSITION_Y, clip.transform.positionY) +
        camFrame.translateY + nodeFrame.translateY + animeFrame.translateY + fxStackFrame.translateY,
      scale = (eval(KeyframedProperty.SCALE, clip.transform.scale) * camFrame.scale *
        ((nodeFrame.scaleX + nodeFrame.scaleY) * 0.5f) * nodeFrame.perspectiveScale *
        animeFrame.scaleMult * fxStackFrame.scaleMult)
        .coerceIn(0.1f, 5.0f),
      rotationDeg = eval(KeyframedProperty.ROTATION, clip.transform.rotationDeg) +
        camFrame.rollDeg + nodeFrame.rollZDeg + animeFrame.rotationDeltaDeg + fxStackFrame.rotationDeg,
      opacity = (eval(KeyframedProperty.OPACITY, clip.transform.opacity) *
        nodeFrame.opacity * fxStackFrame.opacityMult).coerceIn(0f, 1f),
      blendMode = clip.transform.blendMode,
    )

    val evaluatedColor = ColorAdjustments(
      exposure = (eval(KeyframedProperty.EXPOSURE, clip.color.exposure) +
        nodeFrame.exposureDelta + animeFrame.flashBoost * 0.65f + fxStackFrame.exposureDelta).coerceIn(-2f, 2f),
      contrast = (eval(KeyframedProperty.CONTRAST, clip.color.contrast) *
        nodeFrame.contrastMult * fxStackFrame.contrastMult * (1f + clip.animeFx.mangaInk * 0.25f)).coerceIn(0.2f, 2.2f),
      saturation = (eval(KeyframedProperty.SATURATION, clip.color.saturation) *
        nodeFrame.saturationMult * fxStackFrame.saturationMult * (1f - clip.animeFx.mangaInk * 0.35f)).coerceIn(0f, 2.2f),
      vibrance = clip.color.vibrance,
      temperature = clip.color.temperature,
      tint = clip.color.tint,
      highlights = clip.color.highlights,
      shadows = clip.color.shadows,
      whites = clip.color.whites,
      blacks = clip.color.blacks,
      hueShift = clip.color.hueShift,
      liftGain = clip.color.liftGain,
      gammaGain = clip.color.gammaGain,
      lutName = clip.color.lutName,
      presetName = clip.color.presetName,
    )

    val evaluatedAudio = clip.audio.copy(
      volumeDb = eval(KeyframedProperty.AUDIO_VOLUME, clip.audio.volumeDb).coerceIn(-48f, 18f),
    )

    return EvaluatedClipState(
      clip = clip,
      asset = asset,
      track = track,
      transform = evaluatedTransform,
      color = evaluatedColor,
      audio = evaluatedAudio,
      sourcePositionTicks = sourcePos,
      nodeFrame = nodeFrame,
      animeFrame = animeFrame,
    )
  }

  fun collectEditPoints(sequence: VantaSequence): List<Long> {
    val points = mutableSetOf(0L)
    sequence.tracks.forEach { track ->
      track.clips.forEach { clip ->
        points += clip.timelineStartTicks
        points += clip.timelineEndTicks
      }
    }
    sequence.markers.forEach { points += it.tick }
    return points.sorted()
  }

  private fun collectSnapCandidates(
    sequence: VantaSequence,
    playheadTicks: Long,
    ignoreClipIds: Set<String>,
  ): List<Long> {
    val candidates = mutableListOf(0L, playheadTicks)
    sequence.markers.forEach { candidates += it.tick }
    sequence.tracks.forEach { track ->
      track.clips.forEach { clip ->
        if (clip.id !in ignoreClipIds) {
          candidates += clip.timelineStartTicks
          candidates += clip.timelineEndTicks
        }
      }
    }
    return candidates
  }

  private fun findSnap(value: Long, candidates: List<Long>, threshold: Long): Long? {
    var best: Long? = null
    var bestDist = Long.MAX_VALUE
    for (c in candidates) {
      val dist = abs(c - value)
      if (dist <= threshold && dist < bestDist) {
        bestDist = dist
        best = c
      }
    }
    return best
  }

  private fun findNonOverlappingStart(
    desiredStart: Long,
    duration: Long,
    existingClips: List<TimelineClip>,
    ignoreClipIds: Set<String>,
  ): Long {
    val others = existingClips.filter { it.id !in ignoreClipIds }.sortedBy { it.timelineStartTicks }
    var candidate = desiredStart.coerceAtLeast(0L)
    for (other in others) {
      val candidateEnd = candidate + duration
      val overlaps = candidate < other.timelineEndTicks && candidateEnd > other.timelineStartTicks
      if (overlaps) {
        candidate = other.timelineEndTicks
      }
    }
    return candidate
  }

  private fun replaceClipInTrack(
    project: VantaProject,
    trackId: String,
    updatedClip: TimelineClip,
  ): VantaProject {
    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { t ->
          if (t.id == trackId) {
            t.copy(
              clips = t.clips
                .map { if (it.id == updatedClip.id) updatedClip else it }
                .sortedBy { it.timelineStartTicks },
            )
          } else {
            t
          }
        },
      )
    }
  }
}
