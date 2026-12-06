package com.example.vanta.engine.timeline

import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.ClipRole
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VantaSequence
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.camera.CameraEngine
import java.util.UUID
import kotlin.math.roundToLong

/**
 * Implements Part 1 Systems:
 * - Item 3: Freeze Frame Studio (insert hold section at playhead, extend/shorten, animate/FX/transitions)
 * - Item 4: Reverse Editing (independent video vs audio reverse, reverse sub-section, reverse keyframes)
 * - Item 5: Advanced Compound Clips (open/exit nested composition stack, reuse instance, recursive resolve)
 */
object VantaCompoundFreezeReverseEngine {

  // --- ITEM 3: FREEZE FRAME STUDIO ---

  fun createFreezeFrameAtPlayhead(
    project: VantaProject,
    clipId: String,
    playheadTicks: Long,
    freezeDurationMs: Long = 1500L,
    cameraPreset: CameraMovementPreset = CameraMovementPreset.SMOOTH_ZOOM,
    introTransition: AnimeTransitionStyle = AnimeTransitionStyle.NONE,
  ): Pair<VantaProject, TimelineClip?> {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project to null
    if (track.isLocked) return project to null
    val clip = track.clips.first { it.id == clipId }
    if (clip.isLocked) return project to null

    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val snappedPlayhead = Timebase.snapTicksToFrame(playheadTicks, seq.frameRate)
    if (snappedPlayhead < clip.timelineStartTicks || snappedPlayhead > clip.timelineEndTicks) {
      return project to null
    }

    val holdDurationTicks = Timebase.snapTicksToFrame(
      Timebase.millisToTicks(freezeDurationMs.coerceIn(200L, 20_000L)),
      seq.frameRate,
    ).coerceAtLeast(frameTicks * 2L)

    val relTimeline = (snappedPlayhead - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val holdSourceTick = (clip.sourceInTicks + (relTimeline.toDouble() * clip.speed).roundToLong())
      .coerceIn(clip.sourceInTicks, clip.sourceOutTicks)

    val freezeClip = TimelineClip(
      id = UUID.randomUUID().toString(),
      mediaAssetId = clip.mediaAssetId,
      label = "${clip.label} [Freeze]",
      trackType = clip.trackType,
      timelineStartTicks = snappedPlayhead,
      sourceInTicks = holdSourceTick,
      sourceOutTicks = holdSourceTick + holdDurationTicks,
      speed = 1.0f,
      clipRole = ClipRole.FREEZE_FRAME,
      isFreezeFrame = true,
      freezeHoldSourceTick = holdSourceTick,
      transform = clip.transform,
      color = clip.color,
      camera = if (cameraPreset != CameraMovementPreset.NONE) {
        CameraEngine.presetDefaults(cameraPreset)
      } else {
        clip.camera
      },
      velocity = clip.velocity.copy(isTimeFreeze = true, freezeNormalizedTime = 0f),
      effects = clip.effects.map { it.copy(id = UUID.randomUUID().toString()) },
      animeFx = clip.animeFx.copy(introTransition = introTransition),
      keyframes = listOf(
        PropertyKeyframe(
          property = KeyframedProperty.SCALE,
          relativeTick = 0L,
          value = clip.transform.scale,
          interpolation = InterpolationMode.EASE_OUT,
        ),
        PropertyKeyframe(
          property = KeyframedProperty.SCALE,
          relativeTick = holdDurationTicks,
          value = (clip.transform.scale * 1.12f).coerceAtMost(3f),
          interpolation = InterpolationMode.EASE_OUT,
        ),
      ),
    )

    // Split original clip if playhead is inside it, and ripple right-hand clips cleanly
    val updatedClips = mutableListOf<TimelineClip>()
    track.clips.forEach { current ->
      when {
        current.id != clip.id -> {
          if (current.timelineStartTicks >= snappedPlayhead) {
            updatedClips += current.copy(timelineStartTicks = current.timelineStartTicks + holdDurationTicks)
          } else {
            updatedClips += current
          }
        }
        snappedPlayhead <= clip.timelineStartTicks + frameTicks -> {
          updatedClips += freezeClip
          updatedClips += current.copy(timelineStartTicks = snappedPlayhead + holdDurationTicks)
        }
        snappedPlayhead >= clip.timelineEndTicks - frameTicks -> {
          updatedClips += current
          updatedClips += freezeClip.copy(timelineStartTicks = current.timelineEndTicks)
        }
        else -> {
          val leftPart = current.copy(
            sourceOutTicks = holdSourceTick.coerceAtLeast(current.sourceInTicks + 1L),
            keyframes = current.keyframes.filter { it.relativeTick <= relTimeline },
          )
          val rightPart = current.copy(
            id = UUID.randomUUID().toString(),
            timelineStartTicks = snappedPlayhead + holdDurationTicks,
            sourceInTicks = holdSourceTick.coerceAtMost(current.sourceOutTicks - 1L),
            keyframes = current.keyframes
              .filter { it.relativeTick >= relTimeline }
              .map { it.copy(id = UUID.randomUUID().toString(), relativeTick = it.relativeTick - relTimeline) },
          )
          updatedClips += leftPart
          updatedClips += freezeClip
          updatedClips += rightPart
        }
      }
    }

    val updatedProject = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id == track.id) t.copy(clips = updatedClips.sortedBy { it.timelineStartTicks }) else t
        },
      )
    }
    return updatedProject to freezeClip
  }

  fun resizeFreezeFrame(
    project: VantaProject,
    freezeClipId: String,
    newDurationMs: Long,
  ): VantaProject {
    val seq = project.activeSequence
    val track = seq.tracks.firstOrNull { t -> t.clips.any { it.id == freezeClipId } } ?: return project
    if (track.isLocked) return project
    val freeze = track.clips.first { it.id == freezeClipId }
    if (!freeze.isFreezeFrame || freeze.isLocked) return project

    val oldDuration = freeze.timelineDurationTicks
    val newDuration = Timebase.snapTicksToFrame(
      Timebase.millisToTicks(newDurationMs.coerceIn(150L, 30_000L)),
      seq.frameRate,
    ).coerceAtLeast(Timebase.ticksPerFrame(seq.frameRate))
    val delta = newDuration - oldDuration
    val holdTick = freeze.freezeHoldSourceTick ?: freeze.sourceInTicks

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { t ->
          if (t.id != track.id) {
            t
          } else {
            t.copy(
              clips = t.clips.map { c ->
                when {
                  c.id == freezeClipId -> c.copy(
                    sourceInTicks = holdTick,
                    sourceOutTicks = holdTick + newDuration,
                  )
                  c.timelineStartTicks >= freeze.timelineEndTicks -> {
                    c.copy(timelineStartTicks = (c.timelineStartTicks + delta).coerceAtLeast(0L))
                  }
                  else -> c
                }
              }.sortedBy { it.timelineStartTicks },
            )
          }
        },
      )
    }
  }

  // --- ITEM 4: REVERSE EDITING ---

  fun toggleVideoReverseIndependent(
    project: VantaProject,
    clipId: String,
    reverseKeyframesToo: Boolean = true,
  ): VantaProject {
    return TimelineEngine.updateClip(project, clipId) { clip ->
      if (clip.isLocked) {
        clip
      } else {
        val nextRev = !clip.velocity.isReversed
        val dur = clip.timelineDurationTicks
        val updatedKeyframes = if (reverseKeyframesToo) {
          clip.keyframes.map { kf -> kf.copy(relativeTick = (dur - kf.relativeTick).coerceIn(0L, dur)) }
            .sortedBy { it.relativeTick }
        } else {
          clip.keyframes
        }
        clip.copy(
          velocity = clip.velocity.copy(isReversed = nextRev),
          keyframes = updatedKeyframes,
        )
      }
    }
  }

  fun toggleAudioReverseIndependent(
    project: VantaProject,
    clipId: String,
    reversedWavUri: String? = null,
  ): VantaProject {
    return TimelineEngine.updateClip(project, clipId) { clip ->
      if (clip.isLocked) {
        clip
      } else {
        val nextRev = !clip.audioPro.isAudioReversed
        clip.copy(
          audioPro = clip.audioPro.copy(
            isAudioReversed = nextRev,
            reversedAudioUri = if (nextRev) (reversedWavUri ?: clip.audioPro.reversedAudioUri) else clip.audioPro.reversedAudioUri,
          ),
        )
      }
    }
  }

  /**
   * Reverses a sub-section inside a clip without reversing the rest of the clip.
   */
  fun createReversedSubSection(
    project: VantaProject,
    clipId: String,
    startTick: Long,
    endTick: Long,
    reverseVideo: Boolean = true,
    reverseAudio: Boolean = false,
  ): VantaProject {
    val seq = project.activeSequence
    val frameTicks = Timebase.ticksPerFrame(seq.frameRate)
    val a = Timebase.snapTicksToFrame(minOf(startTick, endTick), seq.frameRate)
    val b = Timebase.snapTicksToFrame(maxOf(startTick, endTick), seq.frameRate)
    if (b - a < frameTicks * 2L) return project

    var current = project
    var midClipId = clipId
    val clip = current.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } ?: return project
    if (clip.isLocked) return project

    if (a > clip.timelineStartTicks + frameTicks && a < clip.timelineEndTicks - frameTicks) {
      val (p1, right) = TimelineEngine.splitClipAtTick(current, midClipId, a)
      current = p1
      if (right != null) midClipId = right.id
    }
    val midClip = current.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == midClipId } ?: return current
    if (b > midClip.timelineStartTicks + frameTicks && b < midClip.timelineEndTicks - frameTicks) {
      val (p2, _) = TimelineEngine.splitClipAtTick(current, midClipId, b)
      current = p2
    }

    return TimelineEngine.updateClip(current, midClipId) { sub ->
      val dur = sub.timelineDurationTicks
      sub.copy(
        label = "${sub.label} [Rev]",
        velocity = if (reverseVideo) sub.velocity.copy(isReversed = true) else sub.velocity,
        audioPro = if (reverseAudio) sub.audioPro.copy(isAudioReversed = true) else sub.audioPro,
        keyframes = if (reverseVideo) {
          sub.keyframes.map { it.copy(relativeTick = (dur - it.relativeTick).coerceIn(0L, dur)) }
        } else {
          sub.keyframes
        },
      )
    }
  }

  // --- ITEM 5: ADVANCED COMPOUND CLIPS ---

  fun createCompoundClip(
    project: VantaProject,
    clipIds: Set<String>,
    name: String,
  ): Pair<VantaProject, TimelineClip?> {
    val nestedProject = TimelineEngine.createNestedSequenceFromClips(project, clipIds, name)
    if (nestedProject === project) return project to null

    val newestSeq = nestedProject.sequences.lastOrNull() ?: return project to null
    var createdClip: TimelineClip? = null
    val marked = nestedProject.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { t ->
          t.copy(
            clips = t.clips.map { c ->
              if (c.nestedSequenceId == newestSeq.id) {
                val upgraded = c.copy(clipRole = ClipRole.COMPOUND)
                createdClip = upgraded
                upgraded
              } else {
                c
              }
            },
          )
        },
      )
    }
    return marked to createdClip
  }

  fun openCompoundClip(project: VantaProject, clipId: String): VantaProject {
    val clip = project.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      ?: return project
    val nestedId = clip.nestedSequenceId ?: return project
    if (project.sequences.none { it.id == nestedId }) return project
    val newStack = if (project.sequenceStack.lastOrNull() == nestedId) {
      project.sequenceStack
    } else {
      project.sequenceStack + nestedId
    }
    return project.copy(
      activeSequenceId = nestedId,
      sequenceStack = newStack,
      playheadTicks = 0L,
    )
  }

  fun exitCompoundClip(project: VantaProject): VantaProject {
    if (project.sequenceStack.size <= 1) return project
    val popped = project.sequenceStack.dropLast(1)
    val parentId = popped.lastOrNull() ?: "main_seq"
    return project.copy(
      activeSequenceId = parentId,
      sequenceStack = popped,
      playheadTicks = 0L,
    )
  }

  fun reuseCompoundClip(
    project: VantaProject,
    nestedSequenceId: String,
    atTick: Long,
  ): Pair<VantaProject, TimelineClip?> {
    val nested = project.sequences.firstOrNull { it.id == nestedSequenceId } ?: return project to null
    val track = project.activeSequence.tracks.firstOrNull { it.type == TrackType.VIDEO && !it.isLocked }
      ?: return project to null
    val dur = nested.durationTicks.coerceAtLeast(Timebase.ticksPerFrame(project.activeSequence.frameRate))
    val newClip = TimelineClip(
      mediaAssetId = "nested:$nestedSequenceId",
      label = "${nested.name} (Instance)",
      trackType = TrackType.VIDEO,
      timelineStartTicks = Timebase.snapTicksToFrame(atTick.coerceAtLeast(0L), project.activeSequence.frameRate),
      sourceInTicks = 0L,
      sourceOutTicks = dur,
      nestedSequenceId = nestedSequenceId,
      clipRole = ClipRole.COMPOUND,
    )
    val updated = project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { t ->
          if (t.id == track.id) t.copy(clips = (t.clips + newClip).sortedBy { it.timelineStartTicks }) else t
        },
      )
    }
    return updated to newClip
  }

  /**
   * Flattens compound/nested sequences recursively for seamless export & multi-level evaluation.
   */
  fun flattenSequenceClips(
    project: VantaProject,
    sequence: VantaSequence,
    trackType: TrackType,
    offsetTicks: Long = 0L,
    depth: Int = 0,
  ): List<TimelineClip> {
    if (depth > 8) return emptyList()
    val out = mutableListOf<TimelineClip>()
    sequence.tracks
      .filter { it.type == trackType && (trackType == TrackType.AUDIO && !it.isMuted || trackType == TrackType.VIDEO && it.isVisible) }
      .sortedBy { it.index }
      .forEach { track ->
        track.clips.filter { it.isEnabled }.sortedBy { it.timelineStartTicks }.forEach { clip ->
          val nestedId = clip.nestedSequenceId
          if (nestedId != null) {
            val childSeq = project.sequences.firstOrNull { it.id == nestedId }
            if (childSeq != null) {
              val children = flattenSequenceClips(
                project = project,
                sequence = childSeq,
                trackType = trackType,
                offsetTicks = offsetTicks + clip.timelineStartTicks,
                depth = depth + 1,
              ).map { child ->
                // Compose independent parent compound transform & opacity
                child.copy(
                  transform = child.transform.copy(
                    positionX = child.transform.positionX + clip.transform.positionX,
                    positionY = child.transform.positionY + clip.transform.positionY,
                    scale = (child.transform.scale * clip.transform.scale).coerceIn(0.1f, 5f),
                    rotationDeg = child.transform.rotationDeg + clip.transform.rotationDeg,
                    opacity = (child.transform.opacity * clip.transform.opacity).coerceIn(0f, 1f),
                  ),
                )
              }
              out += children
            }
          } else {
            out += clip.copy(timelineStartTicks = clip.timelineStartTicks + offsetTicks)
          }
        }
      }
    return out.sortedBy { it.timelineStartTicks }
  }
}
