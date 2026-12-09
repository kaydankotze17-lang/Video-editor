package com.example.vanta.engine.fx

import com.example.vanta.core.model.AutoShakeStyle
import com.example.vanta.core.model.CreativeFxConfig
import com.example.vanta.core.model.ImpactFrameStyle
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.PerspectiveWarpConfig
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.time.Timebase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

data class EvaluatedPerspectiveCorners(
  val topLeftX: Float = 0f,
  val topLeftY: Float = 0f,
  val topRightX: Float = 1f,
  val topRightY: Float = 0f,
  val bottomLeftX: Float = 0f,
  val bottomLeftY: Float = 1f,
  val bottomRightX: Float = 1f,
  val bottomRightY: Float = 1f,
)

data class EvaluatedCreativeFxFrame(
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val translateX: Float = 0f,
  val translateY: Float = 0f,
  val rotationDeg: Float = 0f,
  val fgScaleBoost: Float = 1f,
  val bgParallaxX: Float = 0f,
  val bgParallaxY: Float = 0f,
  val dofBlur: Float = 0f,
  val motionTrailCount: Int = 0,
  val motionTrailOpacity: Float = 0f,
  val motionTrailDx: Float = 0f,
  val motionTrailDy: Float = 0f,
  val lightLeakAlpha: Float = 0f,
  val lightLeakSourceX: Float = 0.85f,
  val lightLeakSourceY: Float = 0.15f,
  val impactFlashAlpha: Float = 0f,
  val impactInvertAmount: Float = 0f,
  val impactContrastBoost: Float = 0f,
  val speedLinesAmount: Float = 0f,
  val rgbSplitPx: Float = 0f,
  val scanlineAlpha: Float = 0f,
  val horizontalTearAmount: Float = 0f,
  val digitalNoiseAmount: Float = 0f,
  val liquidMorphProgress: Float = 0f,
  val liquidDistortion: Float = 0f,
  val dynamicBorderAlpha: Float = 0f,
  val dynamicBorderThickness: Float = 0f,
  val perspectiveCorners: EvaluatedPerspectiveCorners = EvaluatedPerspectiveCorners(),
)

/**
 * Evaluates Part 3 Creative Effects & Animation Studios (Items 11..20)
 * deterministically per-frame for both live preview and Media3 Transformer export.
 */
object CreativeFxEngine {

  fun evaluate(
    clip: TimelineClip,
    normT: Float,
    beatMarkers: List<TimelineMarker> = emptyList(),
  ): EvaluatedCreativeFxFrame {
    val cfg = clip.creativeFx
    val t = normT.coerceIn(0f, 1f)
    val durationMs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L)
    val currentTick = clip.timelineStartTicks + (clip.timelineDurationTicks * t).toLong()

    // Check proximity to nearest beat marker
    val beatPulse = if (beatMarkers.isNotEmpty()) {
      val minDistMs = beatMarkers.minOf { Timebase.ticksToMillis(abs(it.tick - currentTick)) }
      if (minDistMs < 180L) 1f - (minDistMs / 180f) else 0f
    } else {
      0f
    }

    var scaleX = 1f
    var scaleY = 1f
    var tx = 0f
    var ty = 0f
    var rot = 0f
    var fgBoost = 1f
    var bgPx = 0f
    var bgPy = 0f
    var dof = 0f

    // 11. Advanced 3D Zoom
    if (cfg.zoom3d.enabled) {
      val zoomT = t * t * (3f - 2f * t)
      val z = cfg.zoom3d.zoomStart + (cfg.zoom3d.zoomEnd - cfg.zoom3d.zoomStart) * zoomT
      scaleX *= z
      scaleY *= z
      fgBoost *= (1f + (cfg.zoom3d.foregroundScale - 1f) * zoomT)
      bgPx += sin(t * PI.toFloat()) * cfg.zoom3d.parallaxDepth * 22f
      bgPy += cos(t * PI.toFloat()) * cfg.zoom3d.parallaxDepth * 14f
      dof = cfg.zoom3d.dofBlur
    }

    // 20. Automatic Parallax
    if (cfg.autoParallax.enabled) {
      val camT = if (cfg.autoParallax.animateCamera) sin(t * PI.toFloat()) else 0.5f
      scaleX *= cfg.autoParallax.cameraZoom
      scaleY *= cfg.autoParallax.cameraZoom
      fgBoost *= (1f + cfg.autoParallax.depthSeparation * 0.14f * camT)
      bgPx += cfg.autoParallax.cameraTravelX * 140f * camT
      bgPy += cfg.autoParallax.cameraTravelY * 140f * camT
    }

    // 13. Auto Shake Designer
    var shakeZoom = 1f
    if (cfg.autoShake.enabled) {
      val s = cfg.autoShake
      val beatMult = if (s.beatSynced && beatMarkers.isNotEmpty()) (0.4f + 0.9f * beatPulse) else 1f
      val decayEnv = shapeDecay(t, s.decay, s.curveMode)
      val amp = s.intensity * decayEnv * beatMult
      val phase = t * (durationMs / 1000f) * s.frequencyHz * 2f * PI.toFloat()
      when (s.style) {
        AutoShakeStyle.SMOOTH -> {
          tx += sin(phase) * amp * 18f
          ty += cos(phase * 0.85f) * amp * 14f
          rot += sin(phase * 0.7f) * amp * s.rotationDeg
        }
        AutoShakeStyle.IMPACT -> {
          val hit = exp(-t * (2.5f + s.decay * 5f))
          tx += sin(phase * 1.4f) * s.intensity * hit * 34f
          ty += cos(phase * 1.8f) * s.intensity * hit * 28f
          rot += sin(phase * 1.3f) * s.intensity * hit * s.rotationDeg * 1.6f
          shakeZoom = 1f + s.zoomResponse * hit
        }
        AutoShakeStyle.DIRECTIONAL -> {
          tx += sin(phase) * amp * 32f
          rot += cos(phase) * amp * (s.rotationDeg * 0.5f)
        }
        AutoShakeStyle.RANDOM -> {
          val pseudo = sin(phase * 2.13f) * cos(phase * 1.37f)
          val pseudoY = cos(phase * 2.71f) * sin(phase * 0.93f)
          tx += pseudo * amp * 28f
          ty += pseudoY * amp * 26f
          rot += (pseudo - pseudoY) * amp * s.rotationDeg
        }
      }
      scaleX *= shakeZoom
      scaleY *= shakeZoom
    }

    // 12. Motion Trails
    val trailCount = if (cfg.motionTrails.enabled) cfg.motionTrails.trailLength.coerceIn(2, 12) else 0
    val trailAlpha = if (cfg.motionTrails.enabled) {
      val b = if (cfg.motionTrails.beatSync && beatMarkers.isNotEmpty()) (0.6f + 0.4f * beatPulse) else 1f
      (cfg.motionTrails.opacity * b).coerceIn(0.05f, 0.95f)
    } else 0f
    val radTrail = cfg.motionTrails.directionDeg * (PI / 180.0)
    val trailDx = (cos(radTrail) * 14f * cfg.motionTrails.persistence).toFloat()
    val trailDy = (sin(radTrail) * 14f * cfg.motionTrails.persistence).toFloat()

    // 14. Light Leak Studio
    val leakAlpha = if (cfg.lightLeak.enabled) {
      val drift = 0.78f + 0.22f * sin(t * 2f * PI.toFloat() * cfg.lightLeak.movementSpeed)
      (cfg.lightLeak.intensity * cfg.lightLeak.opacity * drift).coerceIn(0f, 1f)
    } else 0f
    val leakX = (cfg.lightLeak.sourceX + 0.08f * sin(t * 2f * PI.toFloat() * cfg.lightLeak.movementSpeed)).coerceIn(0f, 1f)
    val leakY = (cfg.lightLeak.sourceY + 0.08f * cos(t * 2f * PI.toFloat() * cfg.lightLeak.movementSpeed)).coerceIn(0f, 1f)

    // 15. Anime Impact Frame Studio
    var impactFlash = 0f
    var impactInvert = 0f
    var impactContrast = 0f
    var speedLines = 0f
    if (cfg.impactStudio.enabled) {
      val windowFrac = (cfg.impactStudio.timingWindowMs.toFloat() / durationMs.toFloat()).coerceIn(0.04f, 0.5f)
      val inWindow = if (cfg.impactStudio.beatSync && beatMarkers.isNotEmpty()) {
        beatPulse > 0.25f || t <= windowFrac
      } else {
        t <= windowFrac
      }
      if (inWindow) {
        val burstEnv = if (t <= windowFrac) 1f - (t / windowFrac) else beatPulse
        val seqStep = ((t * cfg.impactStudio.sequenceFrames * 6f).toInt() % 2 == 0)
        speedLines = (cfg.impactStudio.speedLinesIntensity * burstEnv).coerceIn(0f, 1f)
        tx += sin(t * 95f) * cfg.impactStudio.shakeBoost * burstEnv * 24f
        ty += cos(t * 82f) * cfg.impactStudio.shakeBoost * burstEnv * 20f
        when (cfg.impactStudio.style) {
          ImpactFrameStyle.FLASH -> impactFlash = (0.85f * burstEnv).coerceIn(0f, 1f)
          ImpactFrameStyle.BW_INVERT -> {
            impactInvert = if (seqStep) (0.92f * burstEnv).coerceIn(0f, 1f) else 0f
            impactContrast = 0.65f * burstEnv
          }
          ImpactFrameStyle.HIGH_CONTRAST -> impactContrast = (0.95f * burstEnv).coerceIn(0f, 1f)
          ImpactFrameStyle.CHROMATIC_SHATTER -> {
            impactContrast = 0.5f * burstEnv
            impactFlash = 0.4f * burstEnv
          }
        }
      }
    }

    // 16. Glitch Designer
    var rgbSplit = 0f
    var scanlines = 0f
    var tear = 0f
    var noise = 0f
    if (cfg.glitchStudio.enabled) {
      val pulse = if (cfg.glitchStudio.animateIntensity) (0.5f + 0.5f * abs(sin(t * 24f))) else 1f
      rgbSplit = (cfg.glitchStudio.rgbSeparation * 28f * pulse) +
        (if (cfg.impactStudio.enabled && cfg.impactStudio.style == ImpactFrameStyle.CHROMATIC_SHATTER) impactContrast * 20f else 0f)
      scanlines = cfg.glitchStudio.scanlines * 0.7f
      tear = cfg.glitchStudio.horizontalTear * pulse
      noise = cfg.glitchStudio.digitalNoise * pulse
    }

    // 17. Liquid Transitions
    val liquidDurFrac = (cfg.liquidTransition.durationMs.toFloat() / durationMs.toFloat()).coerceIn(0.05f, 0.8f)
    val liquidProgress = if (cfg.liquidTransition.enabled && t <= liquidDurFrac) {
      (t / liquidDurFrac).coerceIn(0f, 1f)
    } else 0f

    // 18. Dynamic Borders
    val borderAlpha = if (cfg.dynamicBorder.enabled) {
      (0.68f + 0.32f * sin(t * 2f * PI.toFloat() * cfg.dynamicBorder.animateColorSpeed)).coerceIn(0.2f, 1f)
    } else 0f

    // 19. Perspective Warp
    val corners = evaluatePerspectiveWarp(clip.perspectiveWarp, t)

    return EvaluatedCreativeFxFrame(
      scaleX = scaleX.coerceIn(0.2f, 4.5f),
      scaleY = scaleY.coerceIn(0.2f, 4.5f),
      translateX = tx,
      translateY = ty,
      rotationDeg = rot,
      fgScaleBoost = fgBoost,
      bgParallaxX = bgPx,
      bgParallaxY = bgPy,
      dofBlur = dof,
      motionTrailCount = trailCount,
      motionTrailOpacity = trailAlpha,
      motionTrailDx = trailDx,
      motionTrailDy = trailDy,
      lightLeakAlpha = leakAlpha,
      lightLeakSourceX = leakX,
      lightLeakSourceY = leakY,
      impactFlashAlpha = impactFlash,
      impactInvertAmount = impactInvert,
      impactContrastBoost = impactContrast,
      speedLinesAmount = speedLines,
      rgbSplitPx = rgbSplit,
      scanlineAlpha = scanlines,
      horizontalTearAmount = tear,
      digitalNoiseAmount = noise,
      liquidMorphProgress = liquidProgress,
      liquidDistortion = if (cfg.liquidTransition.enabled) cfg.liquidTransition.distortionIntensity else 0f,
      dynamicBorderAlpha = borderAlpha,
      dynamicBorderThickness = if (cfg.dynamicBorder.enabled) cfg.dynamicBorder.thicknessPx else 0f,
      perspectiveCorners = corners,
    )
  }

  fun evaluatePerspectiveWarp(cfg: PerspectiveWarpConfig, normT: Float): EvaluatedPerspectiveCorners {
    if (!cfg.enabled) return EvaluatedPerspectiveCorners()
    val kfs = cfg.animateKeyframes.sortedBy { it.normalizedTime }
    if (kfs.isEmpty()) {
      return EvaluatedPerspectiveCorners(
        cfg.topLeftX, cfg.topLeftY, cfg.topRightX, cfg.topRightY,
        cfg.bottomLeftX, cfg.bottomLeftY, cfg.bottomRightX, cfg.bottomRightY,
      )
    }
    if (normT <= kfs.first().normalizedTime) {
      val k = kfs.first()
      return EvaluatedPerspectiveCorners(k.topLeftX, k.topLeftY, k.topRightX, k.topRightY, k.bottomLeftX, k.bottomLeftY, k.bottomRightX, k.bottomRightY)
    }
    if (normT >= kfs.last().normalizedTime) {
      val k = kfs.last()
      return EvaluatedPerspectiveCorners(k.topLeftX, k.topLeftY, k.topRightX, k.topRightY, k.bottomLeftX, k.bottomLeftY, k.bottomRightX, k.bottomRightY)
    }
    for (i in 0 until kfs.lastIndex) {
      val a = kfs[i]
      val b = kfs[i + 1]
      if (normT in a.normalizedTime..b.normalizedTime) {
        val raw = ((normT - a.normalizedTime) / (b.normalizedTime - a.normalizedTime).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        val t = when (a.interpolation) {
          InterpolationMode.LINEAR -> raw
          InterpolationMode.EASE_IN -> raw * raw
          InterpolationMode.EASE_OUT -> 1f - (1f - raw).pow(2f)
          InterpolationMode.EASE_IN_OUT -> if (raw < 0.5f) 2f * raw * raw else 1f - (-2f * raw + 2f).pow(2f) / 2f
          InterpolationMode.BEZIER -> if (raw < 0.5f) 2f * raw * raw else 1f - (-2f * raw + 2f).pow(2f) / 2f
          InterpolationMode.HOLD -> 0f
        }
        fun lerp(v0: Float, v1: Float) = v0 + (v1 - v0) * t
        return EvaluatedPerspectiveCorners(
          lerp(a.topLeftX, b.topLeftX),
          lerp(a.topLeftY, b.topLeftY),
          lerp(a.topRightX, b.topRightX),
          lerp(a.topRightY, b.topRightY),
          lerp(a.bottomLeftX, b.bottomLeftX),
          lerp(a.bottomLeftY, b.bottomLeftY),
          lerp(a.bottomRightX, b.bottomRightX),
          lerp(a.bottomRightY, b.bottomRightY),
        )
      }
    }
    return EvaluatedPerspectiveCorners()
  }

  private fun shapeDecay(t: Float, decay: Float, mode: InterpolationMode): Float {
    val raw = (1f - t * decay.coerceIn(0f, 1f)).coerceIn(0.1f, 1f)
    return when (mode) {
      InterpolationMode.EASE_IN -> raw * raw
      InterpolationMode.EASE_OUT -> 1f - (1f - raw).pow(2f)
      InterpolationMode.EASE_IN_OUT -> raw * raw * (3f - 2f * raw)
      else -> raw
    }
  }
}
