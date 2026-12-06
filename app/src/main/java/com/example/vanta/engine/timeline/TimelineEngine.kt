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
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.camera.CameraEngine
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
      (fixedEnd - clampedStart).coerceAtLeast(frameTicks)
    } else {
      clip.sourceOutTicks
    }

    val shiftedKeyframes = clip.keyframes.mapNotNull { kf ->
      val shifted = kf.relativeTick - deltaTimeline
      if (shifted >= 0L && shifted <= (fixedEnd - clampedStart)) kf.copy(relativeTick = shifted) else null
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
      newTimelineDuration
    } else {
      (clip.sourceInTicks + newSourceDuration).coerceIn(
        clip.sourceInTicks + frameTicks,
        asset?.durationTicks ?: Long.MAX_VALUE,
      )
    }

    val trimmedKeyframes = clip.keyframes.filter { it.relativeTick <= newTimelineDuration }
    val updatedClip = clip.copy(
      sourceOutTicks = newSourceOut,
      keyframes = trimmedKeyframes,
    )
    return replaceClipInTrack(project, track.id, updatedClip)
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

  fun toggleKeyframe(
    project: VantaProject,
    clipId: String,
    property: KeyframedProperty,
    timelineTick: Long,
    currentValue: Float,
    interpolation: InterpolationMode = InterpolationMode.LINEAR,
  ): VantaProject {
    val frameTicks = Timebase.ticksPerFrame(project.activeSequence.frameRate)
    return updateClip(project, clipId) { clip ->
      val relTick = (timelineTick - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
      val existing = clip.keyframes.firstOrNull {
        it.property == property && abs(it.relativeTick - relTick) <= frameTicks / 2
      }
      val newKeyframes = if (existing != null) {
        clip.keyframes.filterNot { it.id == existing.id }
      } else {
        (clip.keyframes + PropertyKeyframe(
          property = property,
          relativeTick = relTick,
          value = currentValue,
          interpolation = interpolation,
        )).sortedBy { it.relativeTick }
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
   * Evaluates active visual clip(s) at the playhead, applying keyframe interpolation.
   */
  fun evaluateActiveVisualClip(project: VantaProject, tick: Long): EvaluatedClipState? {
    val seq = project.activeSequence
    val videoTracks = seq.tracks
      .filter { it.type == TrackType.VIDEO && it.isVisible }
      .sortedByDescending { it.index }

    val activeAudioPeaks = seq.tracks
      .filter { it.type == TrackType.AUDIO && !it.isMuted }
      .flatMap { it.clips }
      .firstOrNull { it.isEnabled && tick >= it.timelineStartTicks && tick < it.timelineEndTicks }
      ?.let { audioClip -> project.mediaPool.firstOrNull { it.id == audioClip.mediaAssetId }?.waveformPeaks }
      ?: emptyList()

    // Collect adjustment layers active above base footage
    val activeAdjustments = mutableListOf<TimelineClip>()
    var baseClipAndTrack: Pair<TimelineTrack, TimelineClip>? = null

    for (track in videoTracks) {
      val clip = track.clips.firstOrNull {
        it.isEnabled && tick >= it.timelineStartTicks && tick < it.timelineEndTicks
      } ?: continue
      if (clip.clipRole == com.example.vanta.core.model.ClipRole.ADJUSTMENT_LAYER) {
        activeAdjustments += clip
        continue
      }
      baseClipAndTrack = track to clip
      break
    }

    val (track, rawClip) = baseClipAndTrack ?: return null
    val clip = if (activeAdjustments.isEmpty()) {
      rawClip
    } else {
      val topAdj = activeAdjustments.first()
      rawClip.copy(
        color = topAdj.color,
        effects = rawClip.effects + topAdj.effects,
      )
    }

    // Resolve nested compound sequence if clip references one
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
          val evaluatedInner = evaluateClip(innerClip, innerAsset, innerTrack, localTick, activeAudioPeaks, seq.markers)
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
    return evaluateClip(clip, asset, track, tick, peaks, seq.markers)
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

    val camFrame = CameraEngine.evaluate(clip.camera, normT, clip.speed)

    fun eval(prop: KeyframedProperty, base: Float): Float {
      val kfs = clip.keyframes.filter { it.property == prop }.sortedBy { it.relativeTick }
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
          }
          return a.value + (b.value - a.value) * t
        }
      }
      return base
    }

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

    val evaluatedTransform = ClipTransform(
      positionX = eval(KeyframedProperty.POSITION_X, clip.transform.positionX) +
        camFrame.translateX + nodeFrame.translateX + animeFrame.translateX,
      positionY = eval(KeyframedProperty.POSITION_Y, clip.transform.positionY) +
        camFrame.translateY + nodeFrame.translateY + animeFrame.translateY,
      scale = (eval(KeyframedProperty.SCALE, clip.transform.scale) * camFrame.scale *
        ((nodeFrame.scaleX + nodeFrame.scaleY) * 0.5f) * nodeFrame.perspectiveScale * animeFrame.scaleMult)
        .coerceIn(0.1f, 5.0f),
      rotationDeg = eval(KeyframedProperty.ROTATION, clip.transform.rotationDeg) +
        camFrame.rollDeg + nodeFrame.rollZDeg + animeFrame.rotationDeltaDeg,
      opacity = (eval(KeyframedProperty.OPACITY, clip.transform.opacity) * nodeFrame.opacity).coerceIn(0f, 1f),
      blendMode = clip.transform.blendMode,
    )

    val evaluatedColor = ColorAdjustments(
      exposure = (eval(KeyframedProperty.EXPOSURE, clip.color.exposure) +
        nodeFrame.exposureDelta + animeFrame.flashBoost * 0.65f).coerceIn(-2f, 2f),
      contrast = (eval(KeyframedProperty.CONTRAST, clip.color.contrast) *
        nodeFrame.contrastMult * (1f + clip.animeFx.mangaInk * 0.25f)).coerceIn(0.2f, 2.2f),
      saturation = (eval(KeyframedProperty.SATURATION, clip.color.saturation) *
        nodeFrame.saturationMult * (1f - clip.animeFx.mangaInk * 0.35f)).coerceIn(0f, 2.2f),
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

    return EvaluatedClipState(
      clip = clip,
      asset = asset,
      track = track,
      transform = evaluatedTransform,
      color = evaluatedColor,
      audio = clip.audio,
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
