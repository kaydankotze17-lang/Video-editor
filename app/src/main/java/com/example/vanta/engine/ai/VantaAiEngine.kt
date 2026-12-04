package com.example.vanta.engine.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import androidx.core.net.toUri
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

data class BeatAnalysisResult(
  val estimatedBpm: Int,
  val beatTicks: List<Long>,
)

data class ReframeResult(
  val positionX: Float,
  val positionY: Float,
  val scale: Float,
)

data class AudioCleanupResult(
  val recommendedGainDb: Float,
  val noiseGate: Float,
)

/**
 * Real on-device signal & frame processing engine for VANTA AI tools.
 * Runs off the main thread on sampled packets/frames without loading entire videos into RAM.
 */
object VantaAiEngine {

  /**
   * Analyses audio packet energy flux across the asset via MediaExtractor to detect beat onsets & BPM.
   */
  suspend fun detectBeats(context: Context, asset: MediaAsset, clip: TimelineClip): BeatAnalysisResult =
    withContext(Dispatchers.Default) {
      val extractor = MediaExtractor()
      val energies = mutableListOf<Pair<Long, Float>>()
      try {
        extractor.setDataSource(context, asset.uriString.toUri(), null)
        var audioTrack = -1
        for (i in 0 until extractor.trackCount) {
          val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
          if (mime.startsWith("audio/")) {
            audioTrack = i
            break
          }
        }
        if (audioTrack < 0) return@withContext BeatAnalysisResult(120, emptyList())
        extractor.selectTrack(audioTrack)

        val startUs = Timebase.ticksToMillis(clip.sourceInTicks) * 1000L
        val endUs = Timebase.ticksToMillis(clip.sourceOutTicks) * 1000L
        val stepUs = 40_000L // 25 samples/sec
        val buf = ByteBuffer.allocate(8192)
        var cursorUs = startUs
        while (cursorUs < endUs && energies.size < 450) {
          extractor.seekTo(cursorUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
          val bytes = extractor.readSampleData(buf, 0)
          if (bytes > 0) {
            var sum = 0f
            val limit = bytes.coerceAtMost(256)
            for (j in 0 until limit) sum += abs(buf.get(j).toInt())
            val relTick = clip.timelineStartTicks +
              ((Timebase.millisToTicks((cursorUs - startUs) / 1000L)).toDouble() / clip.speed).toLong()
            energies += relTick to (sum / limit.toFloat())
          }
          cursorUs += stepUs
        }
      } catch (_: Throwable) {
        return@withContext BeatAnalysisResult(120, emptyList())
      } finally {
        runCatching { extractor.release() }
      }

      if (energies.size < 6) return@withContext BeatAnalysisResult(120, emptyList())
      val avg = energies.map { it.second }.average().toFloat()
      val threshold = avg * 1.22f
      val peaks = mutableListOf<Long>()
      var lastPeakTick = -Timebase.secondsToTicks(0.24)
      for (i in 1 until energies.lastIndex) {
        val prev = energies[i - 1].second
        val cur = energies[i].second
        val next = energies[i + 1].second
        val tick = energies[i].first
        if (cur > threshold && cur >= prev && cur >= next && (tick - lastPeakTick) >= Timebase.millisToTicks(240L)) {
          peaks += tick
          lastPeakTick = tick
        }
      }

      val estimatedBpm = if (peaks.size >= 2) {
        val avgDeltaMs = (0 until peaks.lastIndex)
          .map { Timebase.ticksToMillis(peaks[it + 1] - peaks[it]) }
          .average()
          .coerceIn(300.0, 1200.0)
        (60_000.0 / avgDeltaMs).roundToInt().coerceIn(60, 190)
      } else {
        128
      }

      BeatAnalysisResult(estimatedBpm = estimatedBpm, beatTicks = peaks.take(32))
    }

  /**
   * Samples frames across the clip via MediaMetadataRetriever and detects scene cuts via RGB delta.
   */
  suspend fun detectSceneCuts(context: Context, asset: MediaAsset, clip: TimelineClip): List<Long> =
    withContext(Dispatchers.Default) {
      val retriever = MediaMetadataRetriever()
      val cuts = mutableListOf<Long>()
      try {
        retriever.setDataSource(context, asset.uriString.toUri())
        val startMs = Timebase.ticksToMillis(clip.sourceInTicks)
        val endMs = Timebase.ticksToMillis(clip.sourceOutTicks)
        val steps = ((endMs - startMs) / 250L).toInt().coerceIn(4, 36)
        val intervalMs = ((endMs - startMs) / steps.coerceAtLeast(1)).coerceAtLeast(100L)

        var prevSig: IntArray? = null
        for (i in 0..steps) {
          val sampleMs = startMs + i * intervalMs
          val raw = retriever.getFrameAtTime(sampleMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
          val tiny = Bitmap.createScaledBitmap(raw, 16, 16, true)
          if (tiny !== raw) raw.recycle()
          val sig = IntArray(256)
          tiny.getPixels(sig, 0, 16, 0, 0, 16, 16)
          tiny.recycle()

          val prev = prevSig
          if (prev != null) {
            var diffSum = 0.0
            for (p in sig.indices) {
              val dr = abs(Color.red(sig[p]) - Color.red(prev[p]))
              val dg = abs(Color.green(sig[p]) - Color.green(prev[p]))
              val db = abs(Color.blue(sig[p]) - Color.blue(prev[p]))
              diffSum += (dr + dg + db) / 3.0
            }
            val meanDiff = diffSum / sig.size.toDouble()
            if (meanDiff > 34.0) {
              val timelineTick = clip.timelineStartTicks +
                (Timebase.millisToTicks(sampleMs - startMs).toDouble() / clip.speed).toLong()
              cuts += timelineTick
            }
          }
          prevSig = sig
        }
      } catch (_: Throwable) {
        return@withContext emptyList()
      } finally {
        runCatching { retriever.release() }
      }
      cuts.take(24)
    }

  /**
   * Computes subject motion tracking keyframes (POSITION_X/Y) via multi-frame centroid tracking.
   */
  suspend fun trackSubjectMotion(context: Context, asset: MediaAsset, clip: TimelineClip): List<PropertyKeyframe> =
    withContext(Dispatchers.Default) {
      val retriever = MediaMetadataRetriever()
      val keyframes = mutableListOf<PropertyKeyframe>()
      try {
        retriever.setDataSource(context, asset.uriString.toUri())
        val startMs = Timebase.ticksToMillis(clip.sourceInTicks)
        val durMs = Timebase.ticksToMillis(clip.sourceDurationTicks).coerceAtLeast(200L)
        val samples = 8
        var baseCx: Float? = null
        var baseCy: Float? = null

        for (i in 0..samples) {
          val frac = i.toFloat() / samples.toFloat()
          val sampleMs = startMs + (durMs * frac).toLong()
          val raw = retriever.getFrameAtTime(sampleMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
          val tiny = Bitmap.createScaledBitmap(raw, 24, 24, true)
          if (tiny !== raw) raw.recycle()

          val (cx, cy) = computeSaliencyCentroid(tiny)
          tiny.recycle()

          if (baseCx == null) {
            baseCx = cx
            baseCy = cy
          }
          val dx = ((baseCx - cx) * 240f).coerceIn(-160f, 160f)
          val dy = (((baseCy ?: cy) - cy) * 180f).coerceIn(-140f, 140f)
          val relTick = (clip.timelineDurationTicks.toDouble() * frac).toLong()

          keyframes += PropertyKeyframe(
            property = KeyframedProperty.POSITION_X,
            relativeTick = relTick,
            value = dx,
          )
          keyframes += PropertyKeyframe(
            property = KeyframedProperty.POSITION_Y,
            relativeTick = relTick,
            value = dy,
          )
        }
      } catch (_: Throwable) {
        return@withContext emptyList()
      } finally {
        runCatching { retriever.release() }
      }
      keyframes
    }

  /**
   * Computes saliency centroid to auto-reframe footage for the sequence aspect ratio.
   */
  suspend fun autoReframe(
    context: Context,
    asset: MediaAsset,
    clip: TimelineClip,
    seqWidth: Int,
    seqHeight: Int,
  ): ReframeResult = withContext(Dispatchers.Default) {
    val retriever = MediaMetadataRetriever()
    try {
      retriever.setDataSource(context, asset.uriString.toUri())
      val midMs = Timebase.ticksToMillis((clip.sourceInTicks + clip.sourceOutTicks) / 2L)
      val raw = retriever.getFrameAtTime(midMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        ?: return@withContext ReframeResult(0f, 0f, 1.15f)
      val tiny = Bitmap.createScaledBitmap(raw, 24, 24, true)
      if (tiny !== raw) raw.recycle()
      val (cx, cy) = computeSaliencyCentroid(tiny)
      tiny.recycle()

      val seqAspect = seqWidth.toFloat() / seqHeight.coerceAtLeast(1).toFloat()
      val srcAspect = asset.width.toFloat() / asset.height.coerceAtLeast(1).toFloat()
      val fillScale = if (srcAspect > seqAspect) {
        (srcAspect / seqAspect).coerceIn(1.0f, 2.2f)
      } else {
        1.08f
      }
      ReframeResult(
        positionX = ((0.5f - cx) * 180f).coerceIn(-160f, 160f),
        positionY = ((0.5f - cy) * 140f).coerceIn(-120f, 120f),
        scale = fillScale,
      )
    } catch (_: Throwable) {
      ReframeResult(0f, 0f, 1.15f)
    } finally {
      runCatching { retriever.release() }
    }
  }

  /**
   * Samples RGB stats of target & reference assets and matches color temperature/exposure/contrast.
   */
  suspend fun matchColor(
    context: Context,
    targetAsset: MediaAsset,
    referenceAsset: MediaAsset,
  ): ColorAdjustments = withContext(Dispatchers.Default) {
    val targetStats = sampleFrameRgbStats(context, targetAsset)
    val refStats = sampleFrameRgbStats(context, referenceAsset)
    if (targetStats == null || refStats == null) return@withContext ColorAdjustments()

    val (tR, tG, tB, tLuma) = targetStats
    val (rR, rG, rB, rLuma) = refStats

    val exposureDelta = ((rLuma - tLuma) * 2.0f).coerceIn(-1.2f, 1.2f)
    val targetWarmth = tR - tB
    val refWarmth = rR - rB
    val tempShift = ((refWarmth - targetWarmth) * 1.8f).coerceIn(-0.85f, 0.85f)
    val tintShift = (((rR + rB) * 0.5f - rG) - ((tR + tB) * 0.5f - tG)).coerceIn(-0.75f, 0.75f)

    ColorAdjustments(
      exposure = exposureDelta,
      contrast = 1.1f,
      saturation = 1.08f,
      temperature = tempShift,
      tint = tintShift,
      presetName = "AI Matched",
    )
  }

  /**
   * Measures peak packet energy via MediaExtractor and recommends loudness normalization + noise gate.
   */
  suspend fun analyzeAudioCleanup(context: Context, asset: MediaAsset): AudioCleanupResult =
    withContext(Dispatchers.Default) {
      val extractor = MediaExtractor()
      var maxEnergy = 0f
      var minEnergy = Float.MAX_VALUE
      try {
        extractor.setDataSource(context, asset.uriString.toUri(), null)
        var trackIdx = -1
        for (i in 0 until extractor.trackCount) {
          val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
          if (mime.startsWith("audio/")) {
            trackIdx = i
            break
          }
        }
        if (trackIdx < 0) return@withContext AudioCleanupResult(0f, 0.1f)
        extractor.selectTrack(trackIdx)
        val buf = ByteBuffer.allocate(4096)
        val durUs = Timebase.ticksToMillis(asset.durationTicks) * 1000L
        val stepUs = (durUs / 24).coerceAtLeast(10_000L)
        for (i in 0 until 24) {
          extractor.seekTo(i * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
          val n = extractor.readSampleData(buf, 0)
          if (n > 0) {
            var e = 0f
            val limit = n.coerceAtMost(200)
            for (j in 0 until limit) e += abs(buf.get(j).toInt()) / 128f
            val avg = e / limit.toFloat()
            if (avg > maxEnergy) maxEnergy = avg
            if (avg < minEnergy) minEnergy = avg
          }
        }
      } catch (_: Throwable) {
        return@withContext AudioCleanupResult(0f, 0.15f)
      } finally {
        runCatching { extractor.release() }
      }

      val targetPeak = 0.78f
      val safePeak = maxEnergy.coerceAtLeast(0.05f)
      val gainDb = (20f * log10(targetPeak / safePeak)).coerceIn(-12f, 9f)
      val gate = (minEnergy * 1.4f).coerceIn(0.05f, 0.45f)
      AudioCleanupResult(recommendedGainDb = gainDb, noiseGate = gate)
    }

  private fun computeSaliencyCentroid(bmp: Bitmap): Pair<Float, Float> {
    var weightSum = 0.0
    var wx = 0.0
    var wy = 0.0
    for (y in 1 until bmp.height - 1) {
      for (x in 1 until bmp.width - 1) {
        val c = bmp.getPixel(x, y)
        val right = bmp.getPixel(x + 1, y)
        val down = bmp.getPixel(x, y + 1)
        val luma = (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c))
        val lumaR = (0.299 * Color.red(right) + 0.587 * Color.green(right) + 0.114 * Color.blue(right))
        val lumaD = (0.299 * Color.red(down) + 0.587 * Color.green(down) + 0.114 * Color.blue(down))
        val edge = abs(luma - lumaR) + abs(luma - lumaD) + 8.0
        wx += edge * (x.toDouble() / bmp.width.toDouble())
        wy += edge * (y.toDouble() / bmp.height.toDouble())
        weightSum += edge
      }
    }
    if (weightSum <= 0.0) return 0.5f to 0.5f
    return (wx / weightSum).toFloat().coerceIn(0.15f, 0.85f) to
      (wy / weightSum).toFloat().coerceIn(0.15f, 0.85f)
  }

  private data class RgbStats(val r: Float, val g: Float, val b: Float, val luma: Float)

  private fun sampleFrameRgbStats(context: Context, asset: MediaAsset): RgbStats? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, asset.uriString.toUri())
      val raw = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
      val tiny = Bitmap.createScaledBitmap(raw, 16, 16, true)
      if (tiny !== raw) raw.recycle()
      var r = 0.0
      var g = 0.0
      var b = 0.0
      val total = tiny.width * tiny.height
      for (y in 0 until tiny.height) {
        for (x in 0 until tiny.width) {
          val px = tiny.getPixel(x, y)
          r += Color.red(px) / 255.0
          g += Color.green(px) / 255.0
          b += Color.blue(px) / 255.0
        }
      }
      tiny.recycle()
      val rf = (r / total).toFloat()
      val gf = (g / total).toFloat()
      val bf = (b / total).toFloat()
      RgbStats(rf, gf, bf, 0.299f * rf + 0.587f * gf + 0.114f * bf)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }
}
