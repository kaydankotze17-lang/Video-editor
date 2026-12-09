package com.example.vanta.engine.velocity

import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.VelocityKeyframePoint
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Evaluates variable speed ramps, cubic Bézier speed curves, reverse playback,
 * boomerang cycles, and time freezes non-destructively.
 */
object VelocityEngine {

  private var copiedGraph: VelocityProfile? = null

  fun copyGraph(profile: VelocityProfile) {
    copiedGraph = profile.copy(
      points = profile.points.map { it.copy() },
    )
  }

  fun pasteGraph(): VelocityProfile? = copiedGraph?.let {
    it.copy(points = it.points.map { pt -> pt.copy() })
  }

  fun presetProfile(preset: VelocityPreset): VelocityProfile = when (preset) {
    VelocityPreset.NORMAL -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1f),
      ),
    )
    VelocityPreset.SMOOTH_SLOW_MO -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 0.45f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.45f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
    )
    VelocityPreset.SPEED_PUNCH -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 0.5f),
        VelocityKeyframePoint(normalizedTime = 0.35f, speedMultiplier = 3.2f),
        VelocityKeyframePoint(normalizedTime = 0.65f, speedMultiplier = 3.2f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.5f),
      ),
      motionBlurAmount = 0.45f,
    )
    VelocityPreset.IMPACT_RAMP -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 3.8f),
        VelocityKeyframePoint(normalizedTime = 0.25f, speedMultiplier = 0.35f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.6f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.55f,
    )
    VelocityPreset.REVERSE_FLOW -> VelocityProfile(
      preset = preset,
      isReversed = true,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.0f),
        VelocityKeyframePoint(normalizedTime = 0.5f, speedMultiplier = 0.55f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.2f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.35f,
    )
    VelocityPreset.TWIXTOR_OPTICAL_SLOW -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.2f),
        VelocityKeyframePoint(normalizedTime = 0.25f, speedMultiplier = 0.25f),
        VelocityKeyframePoint(normalizedTime = 0.78f, speedMultiplier = 0.25f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.1f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.52f,
    )
    VelocityPreset.REVERSE_OPTICAL_SLOW -> VelocityProfile(
      preset = preset,
      isReversed = true,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 0.85f),
        VelocityKeyframePoint(normalizedTime = 0.3f, speedMultiplier = 0.35f),
        VelocityKeyframePoint(normalizedTime = 0.75f, speedMultiplier = 0.38f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.95f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.48f,
    )
    VelocityPreset.REVERSE_WHIP -> VelocityProfile(
      preset = preset,
      isReversed = true,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 3.2f),
        VelocityKeyframePoint(normalizedTime = 0.28f, speedMultiplier = 0.4f),
        VelocityKeyframePoint(normalizedTime = 0.72f, speedMultiplier = 0.45f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 2.6f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.62f,
    )
    VelocityPreset.AE_TIMEWARP -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.8f, handleOutY = 0.4f),
        VelocityKeyframePoint(normalizedTime = 0.35f, speedMultiplier = 0.22f, handleInY = -0.35f, handleOutY = 0.2f),
        VelocityKeyframePoint(normalizedTime = 0.72f, speedMultiplier = 0.28f, handleInY = -0.2f, handleOutY = 0.45f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 2.0f, handleInY = -0.35f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.68f,
    )
    VelocityPreset.CAPCUT_HERO -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 2.4f),
        VelocityKeyframePoint(normalizedTime = 0.32f, speedMultiplier = 0.45f),
        VelocityKeyframePoint(normalizedTime = 0.68f, speedMultiplier = 0.5f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 2.2f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.45f,
    )
    VelocityPreset.CAPCUT_MONTAGE -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.6f),
        VelocityKeyframePoint(normalizedTime = 0.25f, speedMultiplier = 0.6f),
        VelocityKeyframePoint(normalizedTime = 0.5f, speedMultiplier = 2.8f),
        VelocityKeyframePoint(normalizedTime = 0.75f, speedMultiplier = 0.5f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.8f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.5f,
    )
    VelocityPreset.ALIGHT_ELASTIC -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 3.0f, handleOutY = 0.65f),
        VelocityKeyframePoint(normalizedTime = 0.35f, speedMultiplier = 0.3f, handleInY = -0.55f),
        VelocityKeyframePoint(normalizedTime = 0.7f, speedMultiplier = 1.4f, handleOutY = 0.3f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.65f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
      motionBlurAmount = 0.55f,
    )
    VelocityPreset.BOOMERANG -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.5f),
        VelocityKeyframePoint(normalizedTime = 0.5f, speedMultiplier = 0.4f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.5f),
      ),
    )
    VelocityPreset.VELOCITY_BOUNCE -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 2.6f),
        VelocityKeyframePoint(normalizedTime = 0.3f, speedMultiplier = 0.4f),
        VelocityKeyframePoint(normalizedTime = 0.6f, speedMultiplier = 2.4f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.5f),
      ),
      motionBlurAmount = 0.35f,
    )
    VelocityPreset.CINEMATIC_RAMP -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.0f),
        VelocityKeyframePoint(normalizedTime = 0.45f, speedMultiplier = 0.35f),
        VelocityKeyframePoint(normalizedTime = 0.8f, speedMultiplier = 0.35f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.4f),
      ),
      interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
    )
    VelocityPreset.PHONK_VELOCITY -> VelocityProfile(
      preset = preset,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 3.5f),
        VelocityKeyframePoint(normalizedTime = 0.18f, speedMultiplier = 0.3f),
        VelocityKeyframePoint(normalizedTime = 0.5f, speedMultiplier = 2.8f),
        VelocityKeyframePoint(normalizedTime = 0.68f, speedMultiplier = 0.3f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.6f),
      ),
      motionBlurAmount = 0.65f,
    )
    VelocityPreset.TIME_FREEZE -> VelocityProfile(
      preset = preset,
      isTimeFreeze = true,
      freezeNormalizedTime = 0.5f,
      points = listOf(
        VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.0f),
        VelocityKeyframePoint(normalizedTime = 0.49f, speedMultiplier = 0.1f),
        VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 0.1f),
      ),
    )
  }

  fun evaluateSpeedAt(profile: VelocityProfile, normalizedTime: Float): Float {
    val t = normalizedTime.coerceIn(0f, 1f)
    if (profile.isTimeFreeze && abs(t - profile.freezeNormalizedTime) < 0.12f) {
      return 0.05f
    }
    val pts = profile.points.sortedBy { it.normalizedTime }
    if (pts.isEmpty()) return 1f
    if (t <= pts.first().normalizedTime) return pts.first().speedMultiplier
    if (t >= pts.last().normalizedTime) return pts.last().speedMultiplier

    for (i in 0 until pts.lastIndex) {
      val a = pts[i]
      val b = pts[i + 1]
      if (t in a.normalizedTime..b.normalizedTime) {
        val span = (b.normalizedTime - a.normalizedTime).coerceAtLeast(0.0001f)
        val u = ((t - a.normalizedTime) / span).coerceIn(0f, 1f)
        val eased = when (a.interpolation) {
          InterpolationMode.LINEAR -> u
          InterpolationMode.EASE_IN -> u * u
          InterpolationMode.EASE_OUT -> 1f - (1f - u) * (1f - u)
          InterpolationMode.EASE_IN_OUT, InterpolationMode.BEZIER -> cubicBezierY(u, a.handleOutY, b.handleInY)
          InterpolationMode.HOLD -> 0f
        }
        return (a.speedMultiplier + (b.speedMultiplier - a.speedMultiplier) * eased)
          .coerceIn(0.1f, 6.0f)
      }
    }
    return 1f
  }

  fun averageSpeed(profile: VelocityProfile): Float {
    val samples = 16
    var sum = 0f
    for (i in 0 until samples) {
      sum += evaluateSpeedAt(profile, i.toFloat() / (samples - 1).toFloat())
    }
    return (sum / samples.toFloat()).coerceIn(0.15f, 5.0f)
  }

  /**
   * Maps normalized timeline progress (0..1) into non-destructive source tick
   * by numerically integrating the speed curve, respecting Reverse, Boomerang, and Freeze Frame.
   */
  fun mapTimelineProgressToSourceTick(
    profile: VelocityProfile,
    normalizedTimelineT: Float,
    sourceInTicks: Long,
    sourceOutTicks: Long,
  ): Long {
    val t = normalizedTimelineT.coerceIn(0f, 1f)
    val sourceSpan = (sourceOutTicks - sourceInTicks).coerceAtLeast(1L)

    if (profile.isTimeFreeze) {
      val freezeT = profile.freezeNormalizedTime.coerceIn(0.05f, 0.95f)
      val frozenOffset = (sourceSpan * freezeT.toDouble()).roundToLong()
      if (t >= freezeT) {
        return (sourceInTicks + frozenOffset).coerceIn(sourceInTicks, sourceOutTicks)
      }
      val steps = 16
      val stepSize = t / steps
      val freezeStep = freezeT / steps
      var integral = 0f
      var preFreezeIntegral = 0f
      for (i in 0 until steps) {
        integral += evaluateSpeedAt(profile, (i + 0.5f) * stepSize) * stepSize
        preFreezeIntegral += evaluateSpeedAt(profile, (i + 0.5f) * freezeStep) * freezeStep
      }
      val frac = if (preFreezeIntegral > 0.001f) (integral / preFreezeIntegral).coerceIn(0f, 1f) else (t / freezeT)
      val effectiveFreezeT = frac * freezeT
      val directedT = if (profile.isReversed) 1f - effectiveFreezeT else effectiveFreezeT
      return (sourceInTicks + (sourceSpan.toDouble() * directedT.toDouble()).roundToLong())
        .coerceIn(sourceInTicks, sourceOutTicks)
    }

    val effectiveT = if (profile.preset == VelocityPreset.BOOMERANG) {
      if (t <= 0.5f) t * 2f else (1f - t) * 2f
    } else {
      val steps = 20
      val stepSize = t / steps
      var integral = 0f
      var totalIntegral = 0f
      for (i in 0 until steps) {
        integral += evaluateSpeedAt(profile, (i + 0.5f) * stepSize) * stepSize
      }
      val fullStep = 1f / steps
      for (i in 0 until steps) {
        totalIntegral += evaluateSpeedAt(profile, (i + 0.5f) * fullStep) * fullStep
      }
      if (totalIntegral > 0.001f) (integral / totalIntegral).coerceIn(0f, 1f) else t
    }

    val directedT = if (profile.isReversed) 1f - effectiveT else effectiveT
    val offset = (sourceSpan.toDouble() * directedT.toDouble()).roundToLong()
    return (sourceInTicks + offset).coerceIn(sourceInTicks, sourceOutTicks)
  }

  private fun cubicBezierY(u: Float, outHandleY: Float, inHandleY: Float): Float {
    val inv = 1f - u
    val smooth = 3f * inv * u * u + u.pow(3f) // Standard ease-in-out S-curve
    val bias = 3f * inv * inv * u * outHandleY + 3f * inv * u * u * inHandleY
    return (smooth + bias * 0.25f).coerceIn(-0.15f, 1.15f)
  }
}
