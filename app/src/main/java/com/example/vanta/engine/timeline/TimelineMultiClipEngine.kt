package com.example.vanta.engine.timeline

import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ClipTransform
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import java.util.UUID

enum class ClipAlignMode(val label: String) {
  LEFT_EDGE("Align Start"),
  CENTER("Align Center"),
  RIGHT_EDGE("Align End"),
}

data class ClipSelectionClipboard(
  val anchorStartTick: Long,
  val items: List<Pair<String, TimelineClip>>, // (trackId, clipSnapshot)
)

/**
 * Part 1 Item 1: Comprehensive multi-clip editing across tracks while
 * preserving individual clip timing offsets, source bounds, and unique traits.
 */
object TimelineMultiClipEngine {

  fun toggleLockSelected(project: VantaProject, clipIds: Set<String>): VantaProject {
    if (clipIds.isEmpty()) return project
    val selected = findSelectedClips(project, clipIds)
    if (selected.isEmpty()) return project
    val lockTarget = selected.any { !it.isLocked }
    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { t ->
          t.copy(
            clips = t.clips.map { c ->
              if (c.id in clipIds) c.copy(isLocked = lockTarget) else c
            },
          )
        },
      )
    }
  }

  fun selectClipsOnTrack(project: VantaProject, trackId: String): Set<String> {
    return project.activeSequence.tracks
      .firstOrNull { it.id == trackId }
      ?.clips
      ?.map { it.id }
      ?.toSet()
      ?: emptySet()
  }

  fun moveSelectedClipsByDelta(
    project: VantaProject,
    clipIds: Set<String>,
    deltaTicks: Long,
  ): VantaProject {
    if (clipIds.isEmpty() || deltaTicks == 0L) return project
    val seq = project.activeSequence
    val movableClips = seq.tracks
      .filter { !it.isLocked }
      .flatMap { it.clips }
      .filter { it.id in clipIds && !it.isLocked }
    if (movableClips.isEmpty()) return project

    val minStart = movableClips.minOf { it.timelineStartTicks }
    val safeDelta = if (minStart + deltaTicks < 0L) -minStart else deltaTicks
    val snappedDelta = Timebase.snapTicksToFrame(safeDelta, seq.frameRate)

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { track ->
          if (track.isLocked) {
            track
          } else {
            val moving = track.clips.filter { it.id in clipIds && !it.isLocked }
            if (moving.isEmpty()) {
              track
            } else {
              val stationary = track.clips.filterNot { it.id in clipIds && !it.isLocked }
              val moved = moving.map { c ->
                c.copy(timelineStartTicks = (c.timelineStartTicks + snappedDelta).coerceAtLeast(0L))
              }
              track.copy(clips = (stationary + moved).sortedBy { it.timelineStartTicks })
            }
          }
        },
      )
    }
  }

  fun duplicateSelectedClips(
    project: VantaProject,
    clipIds: Set<String>,
  ): Pair<VantaProject, Set<String>> {
    if (clipIds.isEmpty()) return project to emptySet()
    val seq = project.activeSequence
    val targets = seq.tracks.filter { !it.isLocked }.flatMap { it.clips }.filter { it.id in clipIds }
    if (targets.isEmpty()) return project to emptySet()

    val spanOffset = (targets.maxOf { it.timelineEndTicks } - targets.minOf { it.timelineStartTicks })
      .coerceAtLeast(Timebase.ticksPerFrame(seq.frameRate))
    val newIds = mutableSetOf<String>()

    val updated = project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { track ->
          if (track.isLocked) {
            track
          } else {
            val toDup = track.clips.filter { it.id in clipIds }
            if (toDup.isEmpty()) {
              track
            } else {
              val clones = toDup.map { src ->
                val newId = UUID.randomUUID().toString()
                newIds += newId
                src.copy(
                  id = newId,
                  timelineStartTicks = src.timelineStartTicks + spanOffset,
                  groupId = null,
                  isLocked = false,
                  keyframes = src.keyframes.map { it.copy(id = UUID.randomUUID().toString()) },
                )
              }
              track.copy(clips = (track.clips + clones).sortedBy { it.timelineStartTicks })
            }
          }
        },
      )
    }
    return updated to newIds
  }

  fun copySelection(project: VantaProject, clipIds: Set<String>): ClipSelectionClipboard? {
    if (clipIds.isEmpty()) return null
    val pairs = project.activeSequence.tracks.flatMap { t ->
      t.clips.filter { it.id in clipIds }.map { t.id to it }
    }
    if (pairs.isEmpty()) return null
    val anchor = pairs.minOf { it.second.timelineStartTicks }
    return ClipSelectionClipboard(anchorStartTick = anchor, items = pairs)
  }

  fun pasteSelection(
    project: VantaProject,
    clipboard: ClipSelectionClipboard,
    atTick: Long,
  ): Pair<VantaProject, Set<String>> {
    if (clipboard.items.isEmpty()) return project to emptySet()
    val frameSnappedAt = Timebase.snapTicksToFrame(atTick.coerceAtLeast(0L), project.activeSequence.frameRate)
    val delta = frameSnappedAt - clipboard.anchorStartTick
    val pastedIds = mutableSetOf<String>()

    val updated = project.updateActiveSequence { seq ->
      val groupedByTrack = clipboard.items.groupBy { it.first }
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) {
            track
          } else {
            val incoming = groupedByTrack[track.id] ?: emptyList()
            if (incoming.isEmpty()) {
              track
            } else {
              val clones = incoming.map { (_, clip) ->
                val id = UUID.randomUUID().toString()
                pastedIds += id
                clip.copy(
                  id = id,
                  timelineStartTicks = (clip.timelineStartTicks + delta).coerceAtLeast(0L),
                  groupId = null,
                  isLocked = false,
                  keyframes = clip.keyframes.map { it.copy(id = UUID.randomUUID().toString()) },
                )
              }
              track.copy(clips = (track.clips + clones).sortedBy { it.timelineStartTicks })
            }
          }
        },
      )
    }
    return updated to pastedIds
  }

  fun deleteSelectedClips(
    project: VantaProject,
    clipIds: Set<String>,
    ripple: Boolean,
  ): VantaProject {
    if (clipIds.isEmpty()) return project
    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) {
            track
          } else {
            val removable = track.clips.filter { it.id in clipIds && !it.isLocked }
            if (removable.isEmpty()) {
              track
            } else if (!ripple) {
              track.copy(clips = track.clips.filterNot { it.id in clipIds && !it.isLocked })
            } else {
              var currentClips = track.clips
              // Ripple delete highest-start first to keep earlier offsets exact
              removable.sortedByDescending { it.timelineStartTicks }.forEach { target ->
                val dur = target.timelineDurationTicks
                val end = target.timelineEndTicks
                currentClips = currentClips.filterNot { it.id == target.id }.map { c ->
                  if (c.timelineStartTicks >= end) {
                    c.copy(timelineStartTicks = (c.timelineStartTicks - dur).coerceAtLeast(0L))
                  } else {
                    c
                  }
                }
              }
              track.copy(clips = currentClips.sortedBy { it.timelineStartTicks })
            }
          }
        },
      )
    }
  }

  fun applyEffectToSelected(
    project: VantaProject,
    clipIds: Set<String>,
    effectTemplate: ClipEffectItem,
  ): VantaProject {
    if (clipIds.isEmpty()) return project
    return updateUnlockedSelected(project, clipIds) { clip ->
      val item = effectTemplate.copy(id = UUID.randomUUID().toString())
      clip.copy(effects = clip.effects + item)
    }
  }

  fun applySharedTransformToSelected(
    project: VantaProject,
    clipIds: Set<String>,
    transformDelta: (ClipTransform) -> ClipTransform,
  ): VantaProject = updateUnlockedSelected(project, clipIds) { clip ->
    clip.copy(transform = transformDelta(clip.transform))
  }

  fun applySharedColorToSelected(
    project: VantaProject,
    clipIds: Set<String>,
    color: ColorAdjustments,
  ): VantaProject = updateUnlockedSelected(project, clipIds) { clip ->
    clip.copy(color = color)
  }

  fun alignSelectedClips(
    project: VantaProject,
    clipIds: Set<String>,
    mode: ClipAlignMode,
  ): VantaProject {
    if (clipIds.size < 2) return project
    val seq = project.activeSequence
    val selected = seq.tracks.filter { !it.isLocked }.flatMap { it.clips }.filter { it.id in clipIds && !it.isLocked }
    if (selected.size < 2) return project

    val anchorTick = when (mode) {
      ClipAlignMode.LEFT_EDGE -> selected.minOf { it.timelineStartTicks }
      ClipAlignMode.CENTER -> (selected.minOf { it.timelineStartTicks } + selected.maxOf { it.timelineEndTicks }) / 2L
      ClipAlignMode.RIGHT_EDGE -> selected.maxOf { it.timelineEndTicks }
    }

    return updateUnlockedSelected(project, clipIds) { clip ->
      val newStart = when (mode) {
        ClipAlignMode.LEFT_EDGE -> anchorTick
        ClipAlignMode.CENTER -> (anchorTick - clip.timelineDurationTicks / 2L).coerceAtLeast(0L)
        ClipAlignMode.RIGHT_EDGE -> (anchorTick - clip.timelineDurationTicks).coerceAtLeast(0L)
      }
      clip.copy(timelineStartTicks = Timebase.snapTicksToFrame(newStart, seq.frameRate))
    }
  }

  fun distributeSelectedClipsEvenly(
    project: VantaProject,
    clipIds: Set<String>,
  ): VantaProject {
    if (clipIds.size < 3) return project
    val seq = project.activeSequence
    val selected = seq.tracks
      .filter { !it.isLocked }
      .flatMap { it.clips }
      .filter { it.id in clipIds && !it.isLocked }
      .sortedBy { it.timelineStartTicks }
    if (selected.size < 3) return project

    val firstStart = selected.first().timelineStartTicks
    val lastEnd = selected.last().timelineEndTicks
    val totalClipDuration = selected.sumOf { it.timelineDurationTicks }
    val span = (lastEnd - firstStart).coerceAtLeast(totalClipDuration)
    val gap = ((span - totalClipDuration).toDouble() / (selected.size - 1).toDouble()).toLong().coerceAtLeast(0L)

    val newStarts = mutableMapOf<String, Long>()
    var cursor = firstStart
    selected.forEach { clip ->
      newStarts[clip.id] = Timebase.snapTicksToFrame(cursor, seq.frameRate)
      cursor += clip.timelineDurationTicks + gap
    }

    return updateUnlockedSelected(project, clipIds) { clip ->
      val s = newStarts[clip.id] ?: clip.timelineStartTicks
      clip.copy(timelineStartTicks = s)
    }
  }

  private fun findSelectedClips(project: VantaProject, clipIds: Set<String>): List<TimelineClip> =
    project.activeSequence.tracks.flatMap { it.clips }.filter { it.id in clipIds }

  private fun updateUnlockedSelected(
    project: VantaProject,
    clipIds: Set<String>,
    transform: (TimelineClip) -> TimelineClip,
  ): VantaProject {
    return project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) {
            track
          } else {
            track.copy(
              clips = track.clips.map { clip ->
                if (clip.id in clipIds && !clip.isLocked) transform(clip) else clip
              }.sortedBy { it.timelineStartTicks },
            )
          }
        },
      )
    }
  }
}
