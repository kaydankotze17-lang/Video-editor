package com.example.vanta.engine.timeline

import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.BeatCutSuggestion
import com.example.vanta.core.model.BeatEventMarker
import com.example.vanta.core.model.BeatTempoGrid
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Part 1 Item 2 & Part 4 Item 27: VANTA Beat Engine.
 * Detects beats, downbeats, bars/measures, tempo shifts, and generates
 * rhythm-aware cut suggestions (never blindly cutting every single beat).
 */
object VantaBeatEngine {

  fun buildGridFromPeaks(
    rawBeatTicks: List<Long>,
    estimatedBpm: Int,
    energyCurve: List<Float> = emptyList(),
    timeSignature: Int = 4,
    startTick: Long = 0L,
  ): BeatTempoGrid {
    val safeBpm = estimatedBpm.coerceIn(55, 210)
    val sorted = rawBeatTicks.distinct().sorted()
    val tempoChanges = mutableListOf<Pair<Long, Int>>()
    val events = mutableListOf<BeatEventMarker>()

    val maxEnergy = energyCurve.maxOrNull()?.coerceAtLeast(0.1f) ?: 1f
    val dropThreshold = maxEnergy * 0.82f

    var prevBpm = safeBpm
    sorted.forEachIndexed { idx, tick ->
      val localBpm = if (idx > 0) {
        val deltaMs = Timebase.ticksToMillis(tick - sorted[idx - 1]).coerceIn(220L, 1500L)
        (60_000.0 / deltaMs).roundToInt().coerceIn(55, 210)
      } else {
        safeBpm
      }
      if (idx > 0 && abs(localBpm - prevBpm) >= 12) {
        tempoChanges += tick to localBpm
      }
      prevBpm = localBpm

      val measureIdx = idx / timeSignature.coerceAtLeast(1)
      val beatInMeasure = (idx % timeSignature.coerceAtLeast(1)) + 1
      val isDownbeat = beatInMeasure == 1
      val curveIdx = if (energyCurve.isNotEmpty() && sorted.size > 1) {
        ((idx.toFloat() / sorted.lastIndex.coerceAtLeast(1)) * energyCurve.lastIndex).roundToInt()
          .coerceIn(0, energyCurve.lastIndex)
      } else {
        0
      }
      val strength = if (energyCurve.isNotEmpty()) {
        (energyCurve[curveIdx] / maxEnergy).coerceIn(0.25f, 1f)
      } else {
        if (isDownbeat) 0.95f else 0.65f
      }
      events += BeatEventMarker(
        id = "beat_${idx}_$tick",
        tick = tick,
        strength = strength,
        isDownbeat = isDownbeat,
        isDropAccent = strength >= (dropThreshold / maxEnergy),
        measureIndex = measureIdx,
        beatInMeasure = beatInMeasure,
        bpmAtEvent = localBpm,
      )
    }

    // Fallback synthesized bar grid if audio has sparse transients
    val finalEvents = if (events.size < 4 && safeBpm > 0) {
      val beatInterval = Timebase.millisToTicks((60_000.0 / safeBpm).roundToLong())
      List(16) { idx ->
        val t = startTick + idx * beatInterval
        val beatInBar = (idx % timeSignature) + 1
        BeatEventMarker(
          id = "synth_$idx",
          tick = t,
          strength = if (beatInBar == 1) 0.92f else 0.62f,
          isDownbeat = beatInBar == 1,
          isDropAccent = idx % (timeSignature * 2) == 0,
          measureIndex = idx / timeSignature,
          beatInMeasure = beatInBar,
          bpmAtEvent = safeBpm,
        )
      }
    } else {
      events
    }

    return BeatTempoGrid(
      estimatedBpm = safeBpm,
      timeSignatureNumerator = timeSignature,
      tempoChanges = tempoChanges,
      events = finalEvents,
      energyCurve = energyCurve,
    )
  }

  fun suggestCuts(
    grid: BeatTempoGrid,
    cadence: BeatCutCadence,
    intensityThreshold: Float = 0.72f,
    minGapMs: Long = 380L,
  ): List<BeatCutSuggestion> {
    if (grid.events.isEmpty()) return emptyList()
    val minGapTicks = Timebase.millisToTicks(minGapMs.coerceAtLeast(180L))
    var lastAcceptedTick = -minGapTicks * 2L
    val out = mutableListOf<BeatCutSuggestion>()

    grid.events.forEachIndexed { idx, ev ->
      val matchesCadence = when (cadence) {
        BeatCutCadence.DOWNBEAT_ONLY -> ev.isDownbeat
        BeatCutCadence.EVERY_TWO_BEATS -> idx % 2 == 0
        BeatCutCadence.QUARTER_BEAT -> true
        BeatCutCadence.DROP_ACCENT -> ev.isDropAccent || (ev.isDownbeat && ev.strength >= 0.78f)
        BeatCutCadence.CUSTOM_INTENSITY -> ev.strength >= intensityThreshold.coerceIn(0.3f, 0.98f)
      }
      if (matchesCadence && (ev.tick - lastAcceptedTick) >= minGapTicks) {
        val label = when {
          ev.isDropAccent -> "Drop Bar ${ev.measureIndex + 1}"
          ev.isDownbeat -> "Bar ${ev.measureIndex + 1} · Downbeat"
          else -> "Bar ${ev.measureIndex + 1}.${ev.beatInMeasure}"
        }
        out += BeatCutSuggestion(
          id = UUID.randomUUID().toString(),
          tick = ev.tick,
          label = label,
          intensity = ev.strength,
          isDownbeat = ev.isDownbeat,
          isAccepted = true,
        )
        lastAcceptedTick = ev.tick
      }
    }
    return out
  }

  /**
   * Splits a target clip non-destructively at accepted beat cut suggestions,
   * preserving clip continuity and sourceIn/sourceOut timing.
   */
  fun applyBeatCutsToClip(
    project: VantaProject,
    clipId: String,
    suggestions: List<BeatCutSuggestion>,
  ): VantaProject {
    val cutTicks = suggestions.filter { it.isAccepted }.map { it.tick }.distinct().sorted()
    if (cutTicks.isEmpty()) return project

    var current = project
    val trackId = current.activeSequence.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } }?.id
      ?: return project
    var activeClipId = clipId

    for (tick in cutTicks) {
      val activeClip = current.activeSequence.tracks
        .firstOrNull { it.id == trackId }
        ?.clips
        ?.firstOrNull { tick > it.timelineStartTicks && tick < it.timelineEndTicks }
        ?: continue
      if (activeClip.isLocked) continue
      val (nextProj, right) = TimelineEngine.splitClipAtTick(current, activeClip.id, tick)
      current = nextProj
      if (right != null) {
        activeClipId = right.id
      }
    }

    // Add editable beat markers to sequence
    val markerSet = current.activeSequence.markers.map { it.tick }.toSet()
    val addedMarkers = suggestions.filter { it.isAccepted && it.tick !in markerSet }.map {
      TimelineMarker(tick = it.tick, label = it.label, note = "Beat Cut")
    }
    return current.updateActiveSequence { seq ->
      seq.copy(markers = (seq.markers + addedMarkers).sortedBy { it.tick })
    }
  }

  /**
   * Automatically arranges selected clips sequentially to align with beat grid intervals
   * while preserving each clip's source timing and audio/video continuity.
   */
  fun arrangeClipsToBeatGrid(
    project: VantaProject,
    clipIds: Set<String>,
    beatTicks: List<Long>,
  ): VantaProject {
    if (clipIds.isEmpty() || beatTicks.size < 2) return project
    val seq = project.activeSequence
    val orderedBeats = beatTicks.distinct().sorted()

    return project.updateActiveSequence { sequence ->
      sequence.copy(
        tracks = sequence.tracks.map { track ->
          if (track.isLocked) {
            track
          } else {
            val selected = track.clips.filter { it.id in clipIds && !it.isLocked }.sortedBy { it.timelineStartTicks }
            if (selected.isEmpty()) {
              track
            } else {
              val others = track.clips.filterNot { it.id in clipIds && !it.isLocked }
              val rearranged = selected.mapIndexed { index, clip ->
                val startBeat = orderedBeats[index.coerceAtMost(orderedBeats.lastIndex)]
                val nextBeat = orderedBeats.getOrNull(index + 1)
                val targetDur = if (nextBeat != null && nextBeat > startBeat) {
                  (nextBeat - startBeat).coerceAtLeast(Timebase.ticksPerFrame(seq.frameRate))
                } else {
                  clip.timelineDurationTicks
                }
                val newSourceDuration = (targetDur.toDouble() * clip.speed.toDouble()).roundToLong()
                  .coerceAtMost(clip.sourceDurationTicks)
                clip.copy(
                  timelineStartTicks = Timebase.snapTicksToFrame(startBeat, seq.frameRate),
                  sourceOutTicks = (clip.sourceInTicks + newSourceDuration).coerceAtLeast(clip.sourceInTicks + 1L),
                )
              }
              track.copy(clips = (others + rearranged).sortedBy { it.timelineStartTicks })
            }
          }
        },
      )
    }
  }
}
