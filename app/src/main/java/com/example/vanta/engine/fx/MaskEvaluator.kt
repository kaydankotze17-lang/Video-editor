package com.example.vanta.engine.fx

import com.example.vanta.core.model.MaskKeyframe
import com.example.vanta.core.model.MaskPoint2D
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MaskShapeMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class EvaluatedMaskFrame(
  val enabled: Boolean,
  val shapeMode: MaskShapeMode,
  val points: List<MaskPoint2D>,
  val centerX: Float,
  val centerY: Float,
  val halfWidth: Float,
  val halfHeight: Float,
  val feather: Float,
  val expansion: Float,
  val inverted: Boolean,
  val backgroundRemovalEnabled: Boolean,
  val backgroundSoftness: Float,
)

/**
 * Evaluates MaskPolygonConfig shapes (Rectangle, Ellipse, Pen/Bezier, Freehand, Brush),
 * keyframe interpolation, expansion/contraction relative to polygon centroid,
 * and deterministic offline motion-tracking displacement steps.
 */
object MaskEvaluator {

  fun defaultPointsForShape(mode: MaskShapeMode): List<MaskPoint2D> = when (mode) {
    MaskShapeMode.RECTANGLE -> listOf(
      MaskPoint2D(0.22f, 0.18f),
      MaskPoint2D(0.78f, 0.18f),
      MaskPoint2D(0.78f, 0.82f),
      MaskPoint2D(0.22f, 0.82f),
    )
    MaskShapeMode.ELLIPSE -> List(12) { i ->
      val angle = (i.toFloat() / 12f) * Math.PI * 2.0
      MaskPoint2D(
        x = (0.5f + cos(angle).toFloat() * 0.28f).coerceIn(0.02f, 0.98f),
        y = (0.5f + sin(angle).toFloat() * 0.34f).coerceIn(0.02f, 0.98f),
      )
    }
    MaskShapeMode.PEN_BEZIER -> listOf(
      MaskPoint2D(0.50f, 0.16f),
      MaskPoint2D(0.74f, 0.38f),
      MaskPoint2D(0.68f, 0.82f),
      MaskPoint2D(0.32f, 0.82f),
      MaskPoint2D(0.26f, 0.38f),
    )
    MaskShapeMode.FREEHAND -> listOf(
      MaskPoint2D(0.35f, 0.25f),
      MaskPoint2D(0.62f, 0.22f),
      MaskPoint2D(0.72f, 0.48f),
      MaskPoint2D(0.60f, 0.78f),
      MaskPoint2D(0.36f, 0.76f),
      MaskPoint2D(0.28f, 0.46f),
    )
    MaskShapeMode.BRUSH -> listOf(
      MaskPoint2D(0.45f, 0.45f),
      MaskPoint2D(0.55f, 0.45f),
      MaskPoint2D(0.55f, 0.55f),
      MaskPoint2D(0.45f, 0.55f),
    )
  }

  fun evaluateMask(
    cfg: MaskPolygonConfig,
    relativeTick: Long,
  ): EvaluatedMaskFrame {
    val active = cfg.enabled || cfg.backgroundRemovalEnabled
    if (!active) {
      return EvaluatedMaskFrame(
        enabled = false,
        shapeMode = cfg.shapeMode,
        points = cfg.points,
        centerX = 0.5f,
        centerY = 0.5f,
        halfWidth = 0.5f,
        halfHeight = 0.5f,
        feather = 0f,
        expansion = 0f,
        inverted = false,
        backgroundRemovalEnabled = false,
        backgroundSoftness = cfg.backgroundSoftness,
      )
    }

    val kfs = cfg.keyframes.sortedBy { it.relativeTick }
    val (interpPts, interpExp, interpFeather) = if (kfs.isEmpty()) {
      Triple(cfg.points, cfg.expansion, cfg.feather)
    } else {
      interpolateKeyframes(kfs, relativeTick, cfg.points, cfg.expansion, cfg.feather)
    }

    val safePts = interpPts.ifEmpty { defaultPointsForShape(cfg.shapeMode) }
    val cx = safePts.map { it.x }.average().toFloat().coerceIn(0f, 1f)
    val cy = safePts.map { it.y }.average().toFloat().coerceIn(0f, 1f)
    val expScale = (1f + interpExp.coerceIn(-0.45f, 0.65f)).coerceIn(0.3f, 2.0f)

    val expandedPts = safePts.map { pt ->
      MaskPoint2D(
        x = (cx + (pt.x - cx) * expScale).coerceIn(0.0f, 1.0f),
        y = (cy + (pt.y - cy) * expScale).coerceIn(0.0f, 1.0f),
      )
    }

    val minX = expandedPts.minOf { it.x }
    val maxX = expandedPts.maxOf { it.x }
    val minY = expandedPts.minOf { it.y }
    val maxY = expandedPts.maxOf { it.y }
    val boxCx = ((minX + maxX) * 0.5f).coerceIn(0f, 1f)
    val boxCy = ((minY + maxY) * 0.5f).coerceIn(0f, 1f)
    val hw = ((maxX - minX) * 0.5f).coerceIn(0.04f, 0.5f)
    val hh = ((maxY - minY) * 0.5f).coerceIn(0.04f, 0.5f)

    val effectiveFeather = if (cfg.backgroundRemovalEnabled) {
      maxOf(interpFeather, cfg.backgroundSoftness * 0.55f)
    } else {
      interpFeather
    }

    return EvaluatedMaskFrame(
      enabled = true,
      shapeMode = cfg.shapeMode,
      points = expandedPts,
      centerX = boxCx,
      centerY = boxCy,
      halfWidth = hw,
      halfHeight = hh,
      feather = effectiveFeather.coerceIn(0f, 0.35f),
      expansion = interpExp,
      inverted = cfg.inverted,
      backgroundRemovalEnabled = cfg.backgroundRemovalEnabled,
      backgroundSoftness = cfg.backgroundSoftness,
    )
  }

  private fun interpolateKeyframes(
    sorted: List<MaskKeyframe>,
    relTick: Long,
    fallbackPts: List<MaskPoint2D>,
    fallbackExp: Float,
    fallbackFeather: Float,
  ): Triple<List<MaskPoint2D>, Float, Float> {
    if (sorted.isEmpty()) return Triple(fallbackPts, fallbackExp, fallbackFeather)
    if (relTick <= sorted.first().relativeTick) {
      val f = sorted.first()
      return Triple(f.points, f.expansion, f.feather)
    }
    if (relTick >= sorted.last().relativeTick) {
      val l = sorted.last()
      return Triple(l.points, l.expansion, l.feather)
    }
    for (i in 0 until sorted.lastIndex) {
      val a = sorted[i]
      val b = sorted[i + 1]
      if (relTick in a.relativeTick..b.relativeTick) {
        val span = (b.relativeTick - a.relativeTick).coerceAtLeast(1L).toFloat()
        val u = ((relTick - a.relativeTick).toFloat() / span).coerceIn(0f, 1f)
        val count = minOf(a.points.size, b.points.size)
        val pts = if (count >= 3 && a.points.size == b.points.size) {
          List(count) { idx ->
            MaskPoint2D(
              x = a.points[idx].x + (b.points[idx].x - a.points[idx].x) * u,
              y = a.points[idx].y + (b.points[idx].y - a.points[idx].y) * u,
            )
          }
        } else if (u < 0.5f) {
          a.points
        } else {
          b.points
        }
        return Triple(
          pts,
          a.expansion + (b.expansion - a.expansion) * u,
          a.feather + (b.feather - a.feather) * u,
        )
      }
    }
    return Triple(fallbackPts, fallbackExp, fallbackFeather)
  }

  /**
   * Generates offline keyframed mask path drift along a natural motion arc for character/subject tracking
   * when no ML segmentation mask is available frame-by-frame.
   */
  fun generateOfflineMotionTrackedKeyframes(
    cfg: MaskPolygonConfig,
    clipDurationTicks: Long,
    sampleCount: Int = 5,
    panDriftX: Float = 0.04f,
    panDriftY: Float = -0.02f,
  ): List<MaskKeyframe> {
    val safeSamples = sampleCount.coerceIn(2, 12)
    val basePts = cfg.points.ifEmpty { defaultPointsForShape(cfg.shapeMode) }
    return List(safeSamples) { i ->
      val u = i.toFloat() / (safeSamples - 1).coerceAtLeast(1)
      val wave = sin(u * Math.PI).toFloat()
      val dx = panDriftX * wave
      val dy = panDriftY * sin(u * Math.PI * 2.0).toFloat()
      MaskKeyframe(
        relativeTick = (clipDurationTicks * u).toLong(),
        points = basePts.map { p ->
          MaskPoint2D((p.x + dx).coerceIn(0.02f, 0.98f), (p.y + dy).coerceIn(0.02f, 0.98f))
        },
        expansion = cfg.expansion,
        feather = cfg.feather,
      )
    }
  }

  /** Evaluates unified Character Impact Entrance Transition at clip relative time. */
  fun evaluateCharacterImpact(
    cfg: com.example.vanta.core.model.CharacterImpactTransitionConfig,
    relTick: Long,
    clipDurationTicks: Long,
  ): EvaluatedCharacterImpact {
    if (!cfg.enabled || cfg.strength <= 0.001f) return EvaluatedCharacterImpact()
    val durMs = cfg.durationMs.coerceIn(100L, 2000L)
    val relMs = (relTick / 1000L).coerceAtLeast(0L)
    val clipMs = (clipDurationTicks / 1000L).coerceAtLeast(durMs)
    if (relMs > durMs || relMs > clipMs) return EvaluatedCharacterImpact()

    val u = (relMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
    val easeOut = 1f - (1f - u) * (1f - u) * (1f - u)
    val decay = (1f - easeOut).coerceIn(0f, 1f)
    val st = cfg.strength.coerceIn(0f, 1f)

    val rad = Math.toRadians(cfg.slideAngleDeg.toDouble())
    val slideOffsetPx = cfg.slideDistance * 340f * decay * st
    val shakeWave = sin(u * 26.0).toFloat() * cfg.cameraShake * 18f * decay * st

    return EvaluatedCharacterImpact(
      isActive = true,
      translateX = (cos(rad).toFloat() * slideOffsetPx) + shakeWave,
      translateY = (sin(rad).toFloat() * slideOffsetPx) - shakeWave * 0.6f,
      scaleMult = 1f + cfg.scaleBoost * decay * st,
      rotationDeg = cfg.rotationDeg * decay * st,
      shockwave = cfg.shockwave * sin(u * Math.PI).toFloat() * st,
      ripple = cfg.ripple * decay * st,
      flash = cfg.flash * (1f - (u * 2.2f).coerceIn(0f, 1f)) * st,
      glow = cfg.glow * decay * st,
      particles = cfg.particles * decay * st,
      motionBlur = cfg.motionBlur * decay * st,
    )
  }

  fun nearestPointIndex(points: List<MaskPoint2D>, normX: Float, normY: Float, threshold: Float = 0.08f): Int {
    var bestIdx = -1
    var bestDist = threshold
    points.forEachIndexed { idx, p ->
      val d = hypot(p.x - normX, p.y - normY)
      if (d < bestDist) {
        bestDist = d
        bestIdx = idx
      }
    }
    return bestIdx
  }

  fun boundingRectFromCornerDrag(start: MaskPoint2D, end: MaskPoint2D, isEllipse: Boolean): List<MaskPoint2D> {
    val l = minOf(start.x, end.x).coerceIn(0.02f, 0.95f)
    val r = maxOf(start.x, end.x).coerceIn(l + 0.05f, 0.98f)
    val t = minOf(start.y, end.y).coerceIn(0.02f, 0.95f)
    val b = maxOf(start.y, end.y).coerceIn(t + 0.05f, 0.98f)
    return if (!isEllipse) {
      listOf(MaskPoint2D(l, t), MaskPoint2D(r, t), MaskPoint2D(r, b), MaskPoint2D(l, b))
    } else {
      val cx = (l + r) * 0.5f
      val cy = (t + b) * 0.5f
      val rx = (r - l) * 0.5f
      val ry = (b - t) * 0.5f
      List(12) { i ->
        val angle = (i.toFloat() / 12f) * Math.PI * 2.0
        MaskPoint2D(cx + cos(angle).toFloat() * rx, cy + sin(angle).toFloat() * ry)
      }
    }
  }
}

data class EvaluatedCharacterImpact(
  val isActive: Boolean = false,
  val translateX: Float = 0f,
  val translateY: Float = 0f,
  val scaleMult: Float = 1f,
  val rotationDeg: Float = 0f,
  val shockwave: Float = 0f,
  val ripple: Float = 0f,
  val flash: Float = 0f,
  val glow: Float = 0f,
  val particles: Float = 0f,
  val motionBlur: Float = 0f,
)
