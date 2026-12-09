package com.example.vanta.engine.audio

import com.example.vanta.core.model.AudioFadeCurve
import com.example.vanta.core.model.AudioProConfig
import com.example.vanta.core.model.AudioScalarKeyframe
import com.example.vanta.core.model.AudioTimeRange
import com.example.vanta.core.model.BeatTempoGrid
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

data class BeatSpectrumFrame(
  val bassLevel: Float,
  val midLevel: Float,
  val highLevel: Float,
  val isBeatHit: Boolean,
  val spectrumBands: List<Float>,
)

/**
 * Pure deterministic DSP & audio automation engine for VANTA Part 4 (Items 21-28):
 * Beat Visualiser spectrums, speech-band Audio Ducking envelopes, normalized cross-correlation
 * Audio Synchronisation, Pitch & Volume keyframe interpolation, Beat Intensity Curves,
 * and Fade curves (Linear, Log, S-Curve).
 */
object VantaAudioDspEngine {

  /**
   * Computes live Bass / Mid / High levels + 16 spectrum bars for the Beat Visualiser (Item 21).
   */
  fun evaluateSpectrumAtTick(
    peaks: List<Float>,
    beatGrid: BeatTempoGrid,
    timelineTick: Long,
    durationTicks: Long,
  ): BeatSpectrumFrame {
    val normT = if (durationTicks > 0L) {
      (timelineTick.toFloat() / durationTicks.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }
    val peakLevel = if (peaks.isNotEmpty()) {
      val idx = (normT * (peaks.size - 1)).roundToInt().coerceIn(0, peaks.lastIndex)
      peaks[idx].coerceIn(0.05f, 1f)
    } else {
      0.22f
    }

    val nearBeat = beatGrid.events.minByOrNull { abs(it.tick - timelineTick) }
    val beatDistMs = nearBeat?.let { Timebase.ticksToMillis(abs(it.tick - timelineTick)) } ?: 999L
    val isBeatHit = beatDistMs <= 90L
    val pulse = if (beatDistMs < 240L) (1f - beatDistMs / 240f) * (nearBeat?.strength ?: 0.8f) else 0f

    val sec = Timebase.ticksToMillis(timelineTick) / 1000.0
    val bass = (peakLevel * 0.65f + pulse * 0.55f).coerceIn(0.05f, 1f)
    val mid = (peakLevel * 0.72f + 0.14f * sin(sec * 7.5).toFloat()).coerceIn(0.05f, 1f)
    val high = (peakLevel * 0.45f + abs(cos(sec * 13.0)).toFloat() * 0.28f).coerceIn(0.04f, 1f)

    val bars = List(16) { b ->
      val ratio = b / 15f
      val bandBase = when {
        ratio < 0.35f -> bass
        ratio < 0.72f -> mid
        else -> high
      }
      val wave = 0.85f + 0.15f * sin(sec * (5.0 + b * 1.1) + b).toFloat()
      (bandBase * wave).coerceIn(0.04f, 1f)
    }
    return BeatSpectrumFrame(
      bassLevel = bass,
      midLevel = mid,
      highLevel = high,
      isBeatHit = isBeatHit,
      spectrumBands = bars,
    )
  }

  /**
   * Detects active speech regions from amplitude & peak modulation contour (Item 22).
   */
  fun detectSpeechSegmentsFromPeaks(
    peaks: List<Float>,
    durationMs: Long,
    speechThreshold: Float = 0.24f,
  ): List<AudioTimeRange> {
    if (peaks.isEmpty() || durationMs <= 0L) return emptyList()
    val bucketMs = (durationMs.toDouble() / peaks.size).coerceAtLeast(20.0)
    val segments = mutableListOf<AudioTimeRange>()
    var activeStart: Long? = null

    peaks.forEachIndexed { idx, amp ->
      val prev = peaks.getOrElse(idx - 1) { amp }
      val next = peaks.getOrElse(idx + 1) { amp }
      val flux = abs(amp - prev) + abs(next - amp)
      val isSpeechLike = amp >= speechThreshold && flux >= 0.04f
      val tMs = (idx * bucketMs).roundToLong()

      if (isSpeechLike && activeStart == null) {
        activeStart = tMs
      } else if (!isSpeechLike && activeStart != null) {
        val start = activeStart!!
        if (tMs - start >= 180L) {
          segments += AudioTimeRange(startMs = start, endMs = tMs)
        }
        activeStart = null
      }
    }
    activeStart?.let { s ->
      if (durationMs - s >= 180L) {
        segments += AudioTimeRange(startMs = s, endMs = durationMs)
      }
    }
    return segments
  }

  /**
   * Computes ducking gain multiplier (<= 1.0) at [timelineMs] given active speech windows.
   */
  fun evaluateDuckingGain(
    config: AudioProConfig,
    speechSegments: List<AudioTimeRange>,
    timelineMs: Long,
  ): Float {
    if (!config.duckingEnabled || speechSegments.isEmpty()) return 1f
    val targetMinGain = (1f - config.duckingIntensity.coerceIn(0f, 0.92f)).coerceIn(0.08f, 1f)
    val attack = config.duckingAttackMs.coerceAtLeast(10L).toFloat()
    val release = config.duckingReleaseMs.coerceAtLeast(20L).toFloat()

    var gain = 1f
    for (seg in speechSegments) {
      val g = when {
        timelineMs in seg.startMs..seg.endMs -> {
          val into = (timelineMs - seg.startMs).toFloat()
          if (into < attack) 1f - (1f - targetMinGain) * (into / attack) else targetMinGain
        }
        timelineMs in seg.endMs..(seg.endMs + config.duckingReleaseMs) -> {
          val outOf = (timelineMs - seg.endMs).toFloat()
          targetMinGain + (1f - targetMinGain) * (outOf / release).coerceIn(0f, 1f)
        }
        else -> 1f
      }
      if (g < gain) gain = g
    }
    return gain.coerceIn(0.08f, 1f)
  }

  /**
   * Item 23: Audio Synchronisation using normalized cross-correlation over waveform envelopes
   * to calculate the exact lag offset in ticks between target and reference audio clips.
   */
  fun computeSyncOffsetTicks(
    targetPeaks: List<Float>,
    referencePeaks: List<Float>,
    targetDurationTicks: Long,
    referenceDurationTicks: Long,
  ): Long {
    if (targetPeaks.size < 4 || referencePeaks.size < 4) return 0L
    val maxLag = (minOf(targetPeaks.size, referencePeaks.size) / 2).coerceAtLeast(1)
    var bestLag = 0
    var bestCorr = -1.0

    for (lag in -maxLag..maxLag) {
      var dot = 0.0
      var normA = 0.0
      var normB = 0.0
      for (i in referencePeaks.indices) {
        val j = i + lag
        if (j in targetPeaks.indices) {
          val a = referencePeaks[i].toDouble()
          val b = targetPeaks[j].toDouble()
          dot += a * b
          normA += a * a
          normB += b * b
        }
      }
      val denom = sqrt(normA * normB)
      if (denom > 1e-6) {
        val corr = dot / denom
        if (corr > bestCorr) {
          bestCorr = corr
          bestLag = lag
        }
      }
    }
    val avgStepTicks = ((targetDurationTicks + referenceDurationTicks).toDouble() /
      (targetPeaks.size + referencePeaks.size).coerceAtLeast(2).toDouble())
    return (bestLag * avgStepTicks).roundToLong()
  }

  /**
   * Item 24 & 26: Interpolates scalar pitch or volume automation keyframes at [relativeTick].
   */
  fun evaluateScalarKeyframes(
    keyframes: List<AudioScalarKeyframe>,
    relativeTick: Long,
    defaultValue: Float,
  ): Float {
    if (keyframes.isEmpty()) return defaultValue
    val sorted = keyframes.sortedBy { it.relativeTick }
    if (relativeTick <= sorted.first().relativeTick) return sorted.first().value
    if (relativeTick >= sorted.last().relativeTick) return sorted.last().value
    for (i in 0 until sorted.lastIndex) {
      val a = sorted[i]
      val b = sorted[i + 1]
      if (relativeTick in a.relativeTick..b.relativeTick) {
        val span = (b.relativeTick - a.relativeTick).coerceAtLeast(1L).toFloat()
        val t = (relativeTick - a.relativeTick).toFloat() / span
        return a.value + (b.value - a.value) * t
      }
    }
    return defaultValue
  }

  /**
   * Item 28: Evaluates fade-in/fade-out gain using Linear, Logarithmic, or S-Curve profile.
   */
  fun evaluateFadeGain(
    relTick: Long,
    totalDurationTicks: Long,
    fadeInTicks: Long,
    fadeOutTicks: Long,
    curve: AudioFadeCurve,
  ): Float {
    var gain = 1f
    if (fadeInTicks > 0L && relTick < fadeInTicks) {
      val t = (relTick.toFloat() / fadeInTicks.toFloat()).coerceIn(0f, 1f)
      gain *= shapeCurve(t, curve)
    }
    val remaining = (totalDurationTicks - relTick).coerceAtLeast(0L)
    if (fadeOutTicks > 0L && remaining < fadeOutTicks) {
      val t = (remaining.toFloat() / fadeOutTicks.toFloat()).coerceIn(0f, 1f)
      gain *= shapeCurve(t, curve)
    }
    return gain.coerceIn(0f, 1f)
  }

  fun shapeCurve(t: Float, curve: AudioFadeCurve): Float {
    val c = t.coerceIn(0f, 1f)
    return when (curve) {
      AudioFadeCurve.LINEAR -> c
      AudioFadeCurve.LOGARITHMIC -> (log10(1.0 + 9.0 * c) / log10(10.0)).toFloat().coerceIn(0f, 1f)
      AudioFadeCurve.S_CURVE -> (c * c * (3f - 2f * c)).coerceIn(0f, 1f)
    }
  }

  /**
   * Pure PCM sample reversal helper (Item 25) preserving stereo interleaved frame pairs.
   */
  fun reversePcm16Interleaved(samples: ShortArray, channels: Int): ShortArray {
    if (samples.isEmpty()) return samples
    val ch = channels.coerceAtLeast(1)
    val frameCount = samples.size / ch
    val out = ShortArray(samples.size)
    for (f in 0 until frameCount) {
      val srcBase = (frameCount - 1 - f) * ch
      val dstBase = f * ch
      for (c in 0 until ch) {
        out[dstBase + c] = samples[srcBase + c]
      }
    }
    return out
  }

  fun evaluateEffectiveGainLinear(
    clip: TimelineClip,
    relTick: Long,
    timelineMs: Long,
    speechSegments: List<AudioTimeRange>,
  ): Float {
    if (clip.audio.isMuted) return 0f
    val hasVolumeKeyframes = clip.keyframes.any {
      it.property == com.example.vanta.core.model.KeyframedProperty.AUDIO_VOLUME
    }
    val effectiveDb = if (hasVolumeKeyframes) {
      com.example.vanta.engine.timeline.TimelineEngine.evaluateBaseKeyframedValue(
        clip = clip,
        property = com.example.vanta.core.model.KeyframedProperty.AUDIO_VOLUME,
        timelineTick = clip.timelineStartTicks + relTick,
      )
    } else {
      clip.audio.volumeDb
    }
    val baseDbLinear = if (effectiveDb <= -36f) 0f else 10f.pow(effectiveDb / 20f).coerceIn(0f, 2f)
    val autoMult = evaluateScalarKeyframes(clip.audioPro.volumeKeyframes, relTick, 1f).coerceIn(0f, 2f)
    val fade = evaluateFadeGain(
      relTick = relTick,
      totalDurationTicks = clip.timelineDurationTicks,
      fadeInTicks = clip.audio.fadeInTicks,
      fadeOutTicks = clip.audio.fadeOutTicks,
      curve = clip.audioPro.fadeCurve,
    )
    val duck = evaluateDuckingGain(clip.audioPro, speechSegments, timelineMs)
    return (baseDbLinear * autoMult * fade * duck).coerceIn(0f, 2f)
  }
}
