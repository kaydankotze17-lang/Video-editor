package com.example.vanta.core.time

import kotlin.math.roundToLong

/**
 * Rational timebase utilities for VANTA.
 *
 * Uses integer timeline ticks (600,000 ticks/second) instead of floating-point seconds
 * so 24, 25, 30, 48, 50, 60, and 120 fps frames map to exact integer tick durations
 * without cumulative drift.
 */
object Timebase {
  const val TICKS_PER_SECOND: Long = 600_000L
  const val TICKS_PER_MILLISECOND: Long = 600L

  fun millisToTicks(millis: Long): Long = millis.coerceAtLeast(0L) * TICKS_PER_MILLISECOND

  fun ticksToMillis(ticks: Long): Long = ticks.coerceAtLeast(0L) / TICKS_PER_MILLISECOND

  fun ticksToSeconds(ticks: Long): Double = ticks.coerceAtLeast(0L).toDouble() / TICKS_PER_SECOND.toDouble()

  fun secondsToTicks(seconds: Double): Long = (seconds.coerceAtLeast(0.0) * TICKS_PER_SECOND).roundToLong()

  fun ticksPerFrame(rate: RationalRate): Long {
    return (TICKS_PER_SECOND * rate.denominator) / rate.numerator
  }

  fun ticksToFrameIndex(ticks: Long, rate: RationalRate): Long {
    val safeTicks = ticks.coerceAtLeast(0L)
    return (safeTicks * rate.numerator) / (TICKS_PER_SECOND * rate.denominator)
  }

  fun frameIndexToTicks(frameIndex: Long, rate: RationalRate): Long {
    val safeFrame = frameIndex.coerceAtLeast(0L)
    return (safeFrame * TICKS_PER_SECOND * rate.denominator) / rate.numerator
  }

  fun snapTicksToFrame(ticks: Long, rate: RationalRate): Long {
    val frame = ((ticks.coerceAtLeast(0L) * rate.numerator.toDouble()) /
      (TICKS_PER_SECOND * rate.denominator)).roundToLong()
    return frameIndexToTicks(frame, rate)
  }

  /**
   * Formats ticks as SMPTE-style HH:MM:SS:FF timecode using integer frame math.
   */
  fun formatTimecode(ticks: Long, rate: RationalRate): String {
    val totalFrames = ticksToFrameIndex(ticks, rate)
    val nominalFps = rate.nominalFps.coerceAtLeast(1)
    val frames = (totalFrames % nominalFps).toInt()
    val totalSeconds = totalFrames / nominalFps
    val seconds = (totalSeconds % 60).toInt()
    val minutes = ((totalSeconds / 60) % 60).toInt()
    val hours = (totalSeconds / 3600).toInt()
    return "%02d:%02d:%02d:%02d".format(hours, minutes, seconds, frames)
  }

  fun formatCompactDuration(ticks: Long): String {
    val totalMs = ticksToMillis(ticks)
    val totalSec = totalMs / 1000
    val sec = totalSec % 60
    val min = (totalSec / 60) % 60
    val hrs = totalSec / 3600
    val tenths = (totalMs % 1000) / 100
    return if (hrs > 0) {
      "%d:%02d:%02d".format(hrs, min, sec)
    } else if (min > 0) {
      "%d:%02d.%d".format(min, sec, tenths)
    } else {
      "%d.%ds".format(sec, tenths)
    }
  }
}

data class RationalRate(
  val numerator: Int,
  val denominator: Int = 1,
  val label: String = "${numerator}fps",
) {
  val nominalFps: Int
    get() = (numerator.toDouble() / denominator.toDouble()).roundToLong().toInt()

  val decimalFps: Double
    get() = numerator.toDouble() / denominator.toDouble()

  companion object {
    val FPS_23_976 = RationalRate(24000, 1001, "23.976 fps")
    val FPS_24 = RationalRate(24, 1, "24 fps")
    val FPS_25 = RationalRate(25, 1, "25 fps")
    val FPS_29_97 = RationalRate(30000, 1001, "29.97 fps")
    val FPS_30 = RationalRate(30, 1, "30 fps")
    val FPS_60 = RationalRate(60, 1, "60 fps")
    val FPS_120 = RationalRate(120, 1, "120 fps")

    val Presets = listOf(FPS_24, FPS_23_976, FPS_25, FPS_30, FPS_29_97, FPS_60, FPS_120)
  }
}
