package com.example.vanta.engine.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import androidx.core.net.toUri
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Decodes clipped audio windows to PCM via MediaCodec, reverses sample frames cleanly
 * using VantaAudioDspEngine.reversePcm16Interleaved, and caches playable 16-bit WAV files
 * for smooth reversed playback and export synchronization (Part 1 Item 4 & Part 4 Item 25).
 */
class ReversedAudioCache(context: Context) {

  private val appContext = context.applicationContext
  private val cacheDir = File(appContext.filesDir, "vanta_reversed_audio").apply { mkdirs() }

  suspend fun getOrBuildReversedWav(asset: MediaAsset, clip: TimelineClip): String? =
    withContext(Dispatchers.IO) {
      val key = "${asset.id}_${clip.sourceInTicks}_${clip.sourceOutTicks}".replace(Regex("[^a-zA-Z0-9_-]"), "_")
      val outFile = File(cacheDir, "$key.wav")
      if (outFile.exists() && outFile.length() > 44L) {
        return@withContext Uri.fromFile(outFile).toString()
      }

      val extractor = MediaExtractor()
      var codec: MediaCodec? = null
      try {
        extractor.setDataSource(appContext, asset.uriString.toUri(), null)
        var trackIdx = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
          val f = extractor.getTrackFormat(i)
          val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
          if (mime.startsWith("audio/")) {
            trackIdx = i
            format = f
            break
          }
        }
        if (trackIdx < 0 || format == null) return@withContext null
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext null
        val sampleRate = format.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44100)
        val channels = format.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 1)

        extractor.selectTrack(trackIdx)
        val startUs = Timebase.ticksToMillis(clip.sourceInTicks) * 1000L
        val endUs = (Timebase.ticksToMillis(clip.sourceOutTicks) * 1000L).coerceAtLeast(startUs + 100_000L)
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        codec = MediaCodec.createDecoderByType(mime).apply {
          configure(format, null, null, 0)
          start()
        }

        val pcmStream = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var sawInputEos = false
        var sawOutputEos = false
        // Cap reversed decode at ~60s stereo PCM (~10MB) to protect low-RAM 32-bit devices
        val maxPcmBytes = 10_000_000

        while (!sawOutputEos && pcmStream.size() < maxPcmBytes) {
          if (!sawInputEos) {
            val inIdx = codec.dequeueInputBuffer(5_000L)
            if (inIdx >= 0) {
              val inBuf = codec.getInputBuffer(inIdx)
              val size = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
              val sampleTime = extractor.sampleTime
              if (size < 0 || sampleTime > endUs) {
                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                sawInputEos = true
              } else {
                codec.queueInputBuffer(inIdx, 0, size, sampleTime, 0)
                extractor.advance()
              }
            }
          }
          val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
          if (outIdx >= 0) {
            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              sawOutputEos = true
            }
            if (info.size > 0 && info.presentationTimeUs >= startUs) {
              val outBuf = codec.getOutputBuffer(outIdx)
              if (outBuf != null) {
                val chunk = ByteArray(info.size)
                outBuf.position(info.offset)
                outBuf.get(chunk)
                pcmStream.write(chunk)
              }
            }
            codec.releaseOutputBuffer(outIdx, false)
          }
        }

        val rawBytes = pcmStream.toByteArray()
        if (rawBytes.size < 4) return@withContext null
        val shortCount = rawBytes.size / 2
        val samples = ShortArray(shortCount)
        ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
        val reversed = VantaAudioDspEngine.reversePcm16Interleaved(samples, channels)
        writeWav(outFile, reversed, sampleRate, channels)
        Uri.fromFile(outFile).toString()
      } catch (_: Throwable) {
        null
      } finally {
        runCatching { codec?.stop(); codec?.release() }
        runCatching { extractor.release() }
      }
    }

  suspend fun buildReversedWavSafe(asset: MediaAsset, clip: TimelineClip): String? =
    getOrBuildReversedWav(asset, clip)

  private fun MediaFormat.getIntegerOrDefault(key: String, defaultVal: Int): Int =
    if (containsKey(key)) getInteger(key) else defaultVal

  private fun writeWav(file: File, samples: ShortArray, sampleRate: Int, channels: Int) {
    val dataBytes = samples.size * 2
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
      put("RIFF".toByteArray())
      putInt(36 + dataBytes)
      put("WAVE".toByteArray())
      put("fmt ".toByteArray())
      putInt(16)
      putShort(1)
      putShort(channels.toShort())
      putInt(sampleRate)
      putInt(sampleRate * channels * 2)
      putShort((channels * 2).toShort())
      putShort(16)
      put("data".toByteArray())
      putInt(dataBytes)
    }
    val pcm = ByteBuffer.allocate(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
    samples.forEach { pcm.putShort(it) }
    FileOutputStream(file).use { fos ->
      fos.write(header.array())
      fos.write(pcm.array())
    }
  }
}
