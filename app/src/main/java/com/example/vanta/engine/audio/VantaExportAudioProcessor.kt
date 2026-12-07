package com.example.vanta.engine.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.vanta.core.model.AudioTimeRange
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Media3 AudioProcessor wired into VantaExportEngine to bake real gain, volume keyframes,
 * fade curves (Linear/Log/S-Curve), and speech ducking envelopes into exported MP4 audio.
 */
@OptIn(UnstableApi::class)
class VantaExportAudioProcessor(
  private val clip: TimelineClip,
  private val speechSegments: List<AudioTimeRange>,
) : BaseAudioProcessor() {

  private var processedFrames = 0L

  override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
    if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
      return AudioFormat.NOT_SET
    }
    return inputAudioFormat
  }

  override fun onFlush() {
    processedFrames = 0L
  }

  override fun onReset() {
    processedFrames = 0L
  }

  override fun queueInput(inputBuffer: ByteBuffer) {
    val remaining = inputBuffer.remaining()
    if (remaining == 0) return

    val out = replaceOutputBuffer(remaining)
    val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
    val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
    val bytesPerFrame = channels * 2
    val frames = remaining / bytesPerFrame

    val ext = clip.audioProExt
    val eqLinear = Math.pow(10.0, ((ext.eqLowDb * 0.35f + ext.eqMidDb * 0.4f + ext.eqHighDb * 0.25f) / 20.0)).toFloat().coerceIn(0.35f, 2.5f)
    val drive = if (ext.beatDistortionAmount > 0.02f) 1.0 + ext.beatDistortionAmount * 3.5 else 1.0

    for (f in 0 until frames) {
      val currentMs = ((processedFrames + f) * 1000L) / sampleRate
      val relTick = Timebase.millisToTicks(currentMs)
      val timelineMs = Timebase.ticksToMillis(clip.timelineStartTicks) + currentMs
      val gain = VantaAudioDspEngine.evaluateEffectiveGainLinear(
        clip = clip,
        relTick = relTick,
        timelineMs = timelineMs,
        speechSegments = speechSegments,
      ) * eqLinear
      if (channels == 2) {
        val rawL = inputBuffer.getShort().toFloat()
        val rawR = inputBuffer.getShort().toFloat()
        val mid = 0.5f * (rawL + rawR)
        val side = 0.5f * (rawL - rawR) * ext.stereoWidth.coerceIn(0f, 2f)
        val lPre = if (ext.vocalIsolationEnabled) mid * (1f + ext.vocalIsolationMix * 0.25f) + side * (1f - ext.vocalIsolationMix * 0.7f) else (mid + side)
        val rPre = if (ext.vocalIsolationEnabled) mid * (1f + ext.vocalIsolationMix * 0.25f) - side * (1f - ext.vocalIsolationMix * 0.7f) else (mid - side)
        val lOut = if (drive > 1.01) (kotlin.math.tanh((lPre / 32768.0) * drive) / kotlin.math.tanh(drive) * 32768.0).toFloat() else lPre
        val rOut = if (drive > 1.01) (kotlin.math.tanh((rPre / 32768.0) * drive) / kotlin.math.tanh(drive) * 32768.0).toFloat() else rPre
        out.putShort((lOut * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
        out.putShort((rOut * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
      } else {
        for (c in 0 until channels) {
          val sample = inputBuffer.getShort().toFloat()
          val driven = if (drive > 1.01) (kotlin.math.tanh((sample / 32768.0) * drive) / kotlin.math.tanh(drive) * 32768.0).toFloat() else sample
          val scaled = (driven * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
          out.putShort(scaled.toShort())
        }
      }
    }
    processedFrames += frames
    while (inputBuffer.hasRemaining()) {
      out.put(inputBuffer.get())
    }
    out.flip()
  }
}
