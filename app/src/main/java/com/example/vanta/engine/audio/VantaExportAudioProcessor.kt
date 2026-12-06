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

    for (f in 0 until frames) {
      val currentMs = ((processedFrames + f) * 1000L) / sampleRate
      val relTick = Timebase.millisToTicks(currentMs)
      val timelineMs = Timebase.ticksToMillis(clip.timelineStartTicks) + currentMs
      val gain = VantaAudioDspEngine.evaluateEffectiveGainLinear(
        clip = clip,
        relTick = relTick,
        timelineMs = timelineMs,
        speechSegments = speechSegments,
      )
      for (c in 0 until channels) {
        val sample = inputBuffer.getShort()
        val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        out.putShort(scaled.toShort())
      }
    }
    processedFrames += frames
    // Copy any trailing partial bytes safely
    while (inputBuffer.hasRemaining()) {
      out.put(inputBuffer.get())
    }
    out.flip()
  }
}
