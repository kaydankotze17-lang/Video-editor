package com.example.vanta.engine.timeline

import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.BeatCutSuggestion
import com.example.vanta.core.model.BeatSuggestionType
import com.example.vanta.core.model.BeatTempoGrid
import com.example.vanta.core.time.Timebase
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure spectral-energy flux & transient onset detector over decoded audio envelopes / PCM frames.
 * Produces non-destructive optional timeline suggestions across Cut, Transition, Zoom, Flash, and Speed types.
 */
object VantaAudioBeatAnalyzer {

  fun analyzeEnvelopeToBeats(
    peaks: List<Float>,
    durationTicks: Long,
    cadence: BeatCutCadence = BeatCutCadence.DOWNBEAT_ONLY,
    intensityThreshold: Float = 0.65f,
    selectedType: BeatSuggestionType = BeatSuggestionType.CUT,
  ): Pair<BeatTempoGrid, List<BeatCutSuggestion>> {
    val safePeaks = if (peaks.size >= 8) peaks else List(32) { i ->
      if (i % 4 == 0) 0.9f else 0.35f
    }
    val safeDur = durationTicks.coerceAtLeast(Timebase.secondsToTicks(2.0))
    val bucketTicks = (safeDur.toDouble() / safePeaks.size.toDouble()).toLong().coerceAtLeast(1L)

    // Compute local positive energy flux (onset curve)
    val flux = FloatArray(safePeaks.size)
    var avgFlux = 0f
    for (i in 1 until safePeaks.size) {
      val diff = (safePeaks[i] - safePeaks[i - 1]).coerceAtLeast(0f)
      flux[i] = diff * 0.7f + safePeaks[i] * 0.3f
      avgFlux += flux[i]
    }
    avgFlux /= safePeaks.size.coerceAtLeast(1)

    val rawBeatTicks = mutableListOf<Long>()
    val minSpacingTicks = Timebase.millisToTicks(260L)
    var lastTick = -minSpacingTicks

    for (i in 1 until safePeaks.lastIndex) {
      val isLocalPeak = flux[i] >= flux[i - 1] && flux[i] >= flux[i + 1]
      val aboveThreshold = flux[i] >= max(avgFlux * 1.15f, intensityThreshold * 0.35f)
      val t = i * bucketTicks
      if (isLocalPeak && aboveThreshold && (t - lastTick) >= minSpacingTicks) {
        rawBeatTicks += t
        lastTick = t
      }
    }

    // Estimate BPM from median inter-onset interval
    val intervalsMs = rawBeatTicks.zipWithNext { a, b -> Timebase.ticksToMillis(b - a) }
      .filter { it in 240L..1200L }
      .sorted()
    val medianMs = if (intervalsMs.isNotEmpty()) intervalsMs[intervalsMs.size / 2] else 468L
    val estimatedBpm = (60_000.0 / medianMs.toDouble()).roundToInt().coerceIn(70, 190)

    val grid = VantaBeatEngine.buildGridFromPeaks(
      rawBeatTicks = rawBeatTicks,
      estimatedBpm = estimatedBpm,
      energyCurve = safePeaks,
    )
    val baseSuggestions = VantaBeatEngine.suggestCuts(
      grid = grid,
      cadence = cadence,
      intensityThreshold = intensityThreshold,
    )

    // Enrich suggestions with smart optional type assignment (user can toggle or ignore any)
    val typedSuggestions = baseSuggestions.mapIndexed { idx, s ->
      val assignedType = when {
        selectedType != BeatSuggestionType.CUT -> selectedType
        s.intensity >= 0.88f && idx % 3 == 0 -> BeatSuggestionType.FLASH
        s.isDownbeat && idx % 2 == 1 -> BeatSuggestionType.ZOOM
        else -> BeatSuggestionType.CUT
      }
      s.copy(
        id = UUID.randomUUID().toString(),
        type = assignedType,
        label = "${assignedType.label} · ${s.label}",
        isAccepted = false, // Strictly optional until creator opts in
      )
    }

    return grid to typedSuggestions
  }
}
