package com.example.vanta.engine.fx

import android.graphics.Bitmap
import android.graphics.Color
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.ColorFinishingExtConfig
import com.example.vanta.core.model.FilmStockPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class ColorScopesData(
  val lumaHistogram: List<Float> = List(48) { 0.1f },
  val redHistogram: List<Float> = List(48) { 0.1f },
  val greenHistogram: List<Float> = List(48) { 0.1f },
  val blueHistogram: List<Float> = List(48) { 0.1f },
  val waveformColumns: List<List<Float>> = List(48) { List(16) { 0f } },
  val vectorPoints: List<Pair<Float, Float>> = emptyList(), // (-0.5..+0.5 Cb, Cr)
  val skinLineAlignmentScore: Int = 85, // 0..100 alignment with Rec.709 I-line
  val clippedHighlightPercent: Float = 0f,
  val crushedShadowPercent: Float = 0f,
  val rec709OutOfGamutPercent: Float = 0f,
  val hslQualifiedPercent: Float = 0f,
)

/**
 * Real pixel-sampling Color Scopes & Finishing Engine (Features 51..60).
 * Always bounds analysis buffers to <= 160x90 pixels for OOM safety on 32-bit Android devices.
 */
object ColorScopesEngine {

  private const val MAX_SAMPLE_W = 128
  private const val MAX_SAMPLE_H = 72

  /** Compute Histogram, Waveform, Vectorscope, Skin-Tone I-Line, HSL Matte & Broadcast Safe telemetry from RGB pixels. */
  fun analyzeRgbPixels(
    pixels: IntArray,
    width: Int,
    height: Int,
    colorExt: ColorFinishingExtConfig = ColorFinishingExtConfig(),
  ): ColorScopesData {
    if (pixels.isEmpty() || width <= 0 || height <= 0) {
      return ColorScopesData()
    }
    val total = min(pixels.size, width * height).coerceAtLeast(1)
    val lBins = IntArray(48)
    val rBins = IntArray(48)
    val gBins = IntArray(48)
    val bBins = IntArray(48)
    val wave = Array(48) { IntArray(16) }
    val vectorPts = ArrayList<Pair<Float, Float>>(240)

    var clipped = 0
    var crushed = 0
    var outOfRec709 = 0
    var hslMatch = 0
    var skinDistSum = 0f
    var skinSamples = 0

    val step = max(1, total / 1800)
    var i = 0
    var sampled = 0
    while (i < total) {
      val argb = pixels[i]
      val r = (argb ushr 16) and 0xFF
      val g = (argb ushr 8) and 0xFF
      val b = argb and 0xFF

      val rf = r / 255f
      val gf = g / 255f
      val bf = b / 255f

      // Rec.709 luminance Y in 0..1
      val y = (0.2126f * rf + 0.7152f * gf + 0.0722f * bf).coerceIn(0f, 1f)
      val cb = (-0.1146f * rf - 0.3854f * gf + 0.5f * bf).coerceIn(-0.5f, 0.5f)
      val cr = (0.5f * rf - 0.4542f * gf - 0.0458f * bf).coerceIn(-0.5f, 0.5f)

      val lIdx = (y * 47f).roundToInt().coerceIn(0, 47)
      val rIdx = (rf * 47f).roundToInt().coerceIn(0, 47)
      val gIdx = (gf * 47f).roundToInt().coerceIn(0, 47)
      val bIdx = (bf * 47f).roundToInt().coerceIn(0, 47)
      lBins[lIdx]++
      rBins[rIdx]++
      gBins[gIdx]++
      bBins[bIdx]++

      val px = i % width
      val colIdx = ((px.toFloat() / width.toFloat()) * 47f).roundToInt().coerceIn(0, 47)
      val rowBin = (y * 15f).roundToInt().coerceIn(0, 15)
      wave[colIdx][rowBin]++

      if (vectorPts.size < 220 && sampled % 5 == 0) {
        vectorPts.add(cb to cr)
      }

      if (y > 0.94f) clipped++
      if (y < 0.05f) crushed++
      if (r < 16 || g < 16 || b < 16 || r > 235 || g > 235 || b > 235) {
        outOfRec709++
      }

      // Hue / Sat / Luma check for HSL qualifier & Rec.709 Skin Tone Line (~123 deg in Cb/Cr space -> Cr > 0, Cb < 0)
      val cMax = max(rf, max(gf, bf))
      val cMin = min(rf, min(gf, bf))
      val delta = cMax - cMin
      val sat = if (cMax <= 1e-4f) 0f else delta / cMax
      val hueDeg = computeHueDeg(rf, gf, bf, cMax, delta)

      if (hueDeg in 8f..45f && sat in 0.14f..0.72f && y in 0.18f..0.85f) {
        // Angle distance from standard I-line (33 deg in Cr/Cb ~ 123 deg polar)
        val angleDeg = Math.toDegrees(atan2(cr.toDouble(), cb.toDouble())).toFloat()
        skinDistSum += abs(angleDeg - 123f).coerceAtMost(45f)
        skinSamples++
      }

      if (hueInRange(hueDeg, colorExt.hslMinHueDeg, colorExt.hslMaxHueDeg) &&
        sat >= colorExt.hslMinSat && y >= colorExt.hslMinLuma
      ) {
        hslMatch++
      }

      i += step
      sampled++
    }

    val safeSampled = sampled.coerceAtLeast(1).toFloat()
    val maxHist = max(1, lBins.maxOrNull() ?: 1).toFloat()
    val maxWave = max(1, wave.maxOf { col -> col.maxOrNull() ?: 0 }).toFloat()
    val skinScore = if (skinSamples == 0) 86 else {
      val avgDev = skinDistSum / skinSamples.toFloat()
      (100f - avgDev * 2.1f).roundToInt().coerceIn(30, 100)
    }

    return ColorScopesData(
      lumaHistogram = lBins.map { (it / maxHist).coerceIn(0f, 1f) },
      redHistogram = rBins.map { (it / maxHist).coerceIn(0f, 1f) },
      greenHistogram = gBins.map { (it / maxHist).coerceIn(0f, 1f) },
      blueHistogram = bBins.map { (it / maxHist).coerceIn(0f, 1f) },
      waveformColumns = wave.map { col -> col.map { (it / maxWave).coerceIn(0f, 1f) } },
      vectorPoints = vectorPts,
      skinLineAlignmentScore = skinScore,
      clippedHighlightPercent = (clipped / safeSampled) * 100f,
      crushedShadowPercent = (crushed / safeSampled) * 100f,
      rec709OutOfGamutPercent = (outOfRec709 / safeSampled) * 100f,
      hslQualifiedPercent = (hslMatch / safeSampled) * 100f,
    )
  }

  /** Sample an Android Bitmap safely at <= 128x72 for real Scopes telemetry. */
  fun analyzeBitmap(bitmap: Bitmap, colorExt: ColorFinishingExtConfig): ColorScopesData {
    val scaled = if (bitmap.width > MAX_SAMPLE_W || bitmap.height > MAX_SAMPLE_H) {
      Bitmap.createScaledBitmap(bitmap, MAX_SAMPLE_W, MAX_SAMPLE_H, false)
    } else bitmap
    val pixels = IntArray(scaled.width * scaled.height)
    scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
    val result = analyzeRgbPixels(pixels, scaled.width, scaled.height, colorExt)
    if (scaled !== bitmap) scaled.recycle()
    return result
  }

  /** Feature #51: Map Rec.709 normalized luminance (0..1) into IRE False Color ARGB tint. */
  fun ireToFalseColorArgb(lumaNorm: Float): Int {
    val ire = (lumaNorm.coerceIn(0f, 1f) * 100f)
    return when {
      ire < 7f -> 0xFF7C3AED.toInt()   // Crushed purple
      ire < 20f -> 0xFF2563EB.toInt()  // Deep shadow blue
      ire < 38f -> 0xFF06B6D4.toInt()  // Shadow cyan
      ire < 56f -> 0xFF16A34A.toInt()  // Exposed midtone / skin green
      ire < 72f -> 0xFFF472B6.toInt()  // Bright skin / highlights pink
      ire < 92f -> 0xFFFACC15.toInt()  // Hot highlights yellow
      else -> 0xFFEF4444.toInt()       // Clipped red
    }
  }

  /** Features #58 & #60: Apply Film Stock preset & Broadcast-Safe Rec.709 clamp onto ColorAdjustments. */
  fun applyFilmStockPreset(
    base: ColorAdjustments,
    stock: FilmStockPreset,
    broadcastSafe: Boolean,
  ): ColorAdjustments {
    val graded = when (stock) {
      FilmStockPreset.NONE -> base
      FilmStockPreset.KODAK_2383 -> base.copy(
        contrast = 1.24f,
        saturation = 1.12f,
        temperature = 0.08f,
        highlights = -0.1f,
        shadows = -0.06f,
        presetName = stock.label,
      )
      FilmStockPreset.FUJI_ETERNA -> base.copy(
        contrast = 0.94f,
        saturation = 0.9f,
        tint = -0.06f,
        shadows = 0.14f,
        presetName = stock.label,
      )
      FilmStockPreset.CINESTILL_800T -> base.copy(
        contrast = 1.15f,
        temperature = -0.22f,
        tint = 0.08f,
        vibrance = 0.18f,
        presetName = stock.label,
      )
      FilmStockPreset.PORTRA_400 -> base.copy(
        contrast = 1.06f,
        saturation = 1.08f,
        temperature = 0.12f,
        highlights = -0.08f,
        shadows = 0.08f,
        presetName = stock.label,
      )
    }
    return if (broadcastSafe) {
      graded.copy(
        exposure = graded.exposure.coerceIn(-1.2f, 1.1f),
        contrast = graded.contrast.coerceIn(0.6f, 1.35f),
        saturation = graded.saturation.coerceIn(0f, 1.22f),
      )
    } else graded
  }

  /** Synthesize representative ColorScopesData from clip adjustments + timeline state when bitmap capture is unavailable. */
  fun synthesizeFromClipColor(
    color: ColorAdjustments,
    colorExt: ColorFinishingExtConfig,
  ): ColorScopesData {
    val w = 48
    val h = 24
    val pixels = IntArray(w * h)
    val expShift = color.exposure * 0.22f
    val con = color.contrast
    val sat = color.saturation
    val tempShift = color.temperature * 0.16f
    for (y in 0 until h) {
      for (x in 0 until w) {
        val baseL = ((x.toFloat() / (w - 1)) - 0.5f) * con + 0.5f + expShift
        val warmBoost = sin(y * 0.35f) * 0.12f * sat
        val r = (baseL + tempShift + warmBoost).coerceIn(0f, 1f)
        val g = (baseL + color.tint * -0.08f).coerceIn(0f, 1f)
        val b = (baseL - tempShift - warmBoost * 0.5f).coerceIn(0f, 1f)
        pixels[y * w + x] = Color.rgb(
          (r * 255f).roundToInt().coerceIn(0, 255),
          (g * 255f).roundToInt().coerceIn(0, 255),
          (b * 255f).roundToInt().coerceIn(0, 255),
        )
      }
    }
    return analyzeRgbPixels(pixels, w, h, colorExt)
  }

  private fun computeHueDeg(r: Float, g: Float, b: Float, maxC: Float, delta: Float): Float {
    if (delta <= 1e-4f) return 0f
    val raw = when (maxC) {
      r -> ((g - b) / delta) % 6f
      g -> ((b - r) / delta) + 2f
      else -> ((r - g) / delta) + 4f
    }
    var deg = raw * 60f
    if (deg < 0f) deg += 360f
    return deg
  }

  private fun hueInRange(h: Float, minH: Float, maxH: Float): Boolean {
    return if (minH <= maxH) h in minH..maxH else (h >= minH || h <= maxH)
  }
}
