package com.example.vanta.engine.audio

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaExtractor
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

enum class AudioStudioFilter(val label: String) {
  NONE("Clean"),
  RADIO("Radio Bandpass"),
  REVERB("Room Reverb"),
  ECHO("Stereo Echo"),
  NOISE_REDUCTION("Noise Reduction"),
  VOICE_ENHANCE("Voice Enhance"),
}

data class AudioSynthesisResult(
  val filePath: String,
  val durationMs: Long,
  val sampleRateHz: Int = 44_100,
  val waveformPeaks: List<Float>,
)

/**
 * Unified Audio & Voice Studio Engine:
 * - Live microphone capture via AudioRecord -> 16-bit PCM WAV
 * - Text-to-Speech narration synthesis -> WAV via Android TextToSpeech
 * - Video audio extraction -> WAV via MediaExtractor + MediaCodec
 * - Offline DSP filters (Radio, Reverb, Echo, Noise Reduction, Voice Enhancement) -> WAV
 */
class VantaAudioStudioEngine(private val context: Context) {

  private val studioDir = File(context.filesDir, "vanta_audio_studio").apply { mkdirs() }

  private val _isRecording = MutableStateFlow(false)
  val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

  private val _micLevel = MutableStateFlow(0f)
  val micLevel: StateFlow<Float> = _micLevel.asStateFlow()

  @Volatile
  private var activeRecorder: AudioRecord? = null

  @Volatile
  private var activeRecordingFile: File? = null

  @Volatile
  private var recordThread: Thread? = null

  @Volatile
  private var stopFlag = false

  fun startMicRecording(): Result<String> {
    if (_isRecording.value) return Result.failure(IllegalStateException("Recording already active"))
    val sampleRate = 44_100
    val minBuf = AudioRecord.getMinBufferSize(
      sampleRate,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
    ).coerceAtLeast(4096)
    val outFile = File(studioDir, "mic_${System.currentTimeMillis()}.wav")

    val recorder = try {
      AudioRecord(
        MediaRecorder.AudioSource.MIC,
        sampleRate,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
        minBuf * 2,
      )
    } catch (sec: SecurityException) {
      return Result.failure(sec)
    } catch (t: Throwable) {
      return Result.failure(t)
    }

    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
      recorder.release()
      return Result.failure(IllegalStateException("Microphone AudioRecord failed to initialize on device"))
    }

    stopFlag = false
    activeRecorder = recorder
    activeRecordingFile = outFile
    _isRecording.value = true
    _micLevel.value = 0f

    recordThread = Thread({
      val pcmBuf = ShortArray(minBuf / 2)
      var totalPcmBytes = 0L
      val fos = FileOutputStream(outFile)
      try {
        fos.write(ByteArray(44)) // reserve WAV header
        recorder.startRecording()
        val byteBuf = ByteBuffer.allocate(pcmBuf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        while (!stopFlag) {
          val read = recorder.read(pcmBuf, 0, pcmBuf.size)
          if (read > 0) {
            byteBuf.clear()
            var peak = 0
            for (i in 0 until read) {
              val s = pcmBuf[i]
              val a = abs(s.toInt())
              if (a > peak) peak = a
              byteBuf.putShort(s)
            }
            fos.write(byteBuf.array(), 0, read * 2)
            totalPcmBytes += read * 2L
            _micLevel.value = (peak / 32767f).coerceIn(0f, 1f)
          }
        }
      } catch (_: Throwable) {
      } finally {
        runCatching { recorder.stop() }
        runCatching { recorder.release() }
        runCatching { fos.flush(); fos.close() }
        if (totalPcmBytes > 0L) {
          runCatching { writeWavHeader(outFile, sampleRate, 1, totalPcmBytes) }
        }
        _isRecording.value = false
        _micLevel.value = 0f
      }
    }, "NM-AudioRecord")
    recordThread?.start()
    return Result.success(outFile.absolutePath)
  }

  suspend fun stopMicRecording(): AudioSynthesisResult? = withContext(Dispatchers.IO) {
    stopFlag = true
    runCatching { recordThread?.join(1500L) }
    recordThread = null
    activeRecorder = null
    _isRecording.value = false
    _micLevel.value = 0f
    val file = activeRecordingFile ?: return@withContext null
    activeRecordingFile = null
    if (!file.exists() || file.length() <= 44L) return@withContext null
    val samples = readWavMonoSamples(file)
    val durationMs = ((samples.size.toDouble() / 44_100.0) * 1000.0).toLong().coerceAtLeast(250L)
    return@withContext AudioSynthesisResult(
      filePath = file.absolutePath,
      durationMs = durationMs,
      sampleRateHz = 44_100,
      waveformPeaks = computePeaks(samples),
    )
  }

  fun shutdown() {
    stopFlag = true
    runCatching { recordThread?.interrupt() }
    runCatching { activeRecorder?.stop() }
    runCatching { activeRecorder?.release() }
    activeRecorder = null
    recordThread = null
    _isRecording.value = false
    _micLevel.value = 0f
  }

  suspend fun synthesizeTtsToWav(
    text: String,
    speechRate: Float = 1.0f,
    pitch: Float = 1.0f,
  ): Result<AudioSynthesisResult> = withContext(Dispatchers.Main) {
    val clean = text.trim()
    if (clean.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Enter narration text first"))
    val outFile = File(studioDir, "tts_${UUID.randomUUID().toString().take(8)}.wav")
    val utteranceId = "nm_tts_${System.currentTimeMillis()}"

    val ok = suspendCancellableCoroutine { cont ->
      var ttsRef: TextToSpeech? = null
      ttsRef = TextToSpeech(context) { status ->
        val engine = ttsRef
        if (status != TextToSpeech.SUCCESS || engine == null) {
          runCatching { engine?.shutdown() }
          if (cont.isActive) cont.resume(false)
          return@TextToSpeech
        }
        engine.language = Locale.getDefault()
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
          override fun onStart(id: String?) {}
          override fun onDone(id: String?) {
            runCatching { engine.shutdown() }
            if (cont.isActive) cont.resume(true)
          }

          @Deprecated("Deprecated in Java")
          override fun onError(id: String?) {
            runCatching { engine.shutdown() }
            if (cont.isActive) cont.resume(false)
          }

          override fun onError(id: String?, errorCode: Int) {
            runCatching { engine.shutdown() }
            if (cont.isActive) cont.resume(false)
          }
        })
        val res = engine.synthesizeToFile(clean, Bundle(), outFile, utteranceId)
        if (res != TextToSpeech.SUCCESS) {
          runCatching { engine.shutdown() }
          if (cont.isActive) cont.resume(false)
        }
      }
      cont.invokeOnCancellation {
        runCatching { ttsRef?.stop(); ttsRef?.shutdown() }
      }
    }

    withContext(Dispatchers.IO) {
      if (ok && outFile.exists() && outFile.length() > 44L) {
        val samples = readWavMonoSamples(outFile)
        val sr = readWavSampleRate(outFile)
        val durMs = ((samples.size.toDouble() / sr.coerceAtLeast(8000)) * 1000.0).toLong().coerceAtLeast(400L)
        Result.success(AudioSynthesisResult(outFile.absolutePath, durMs, sr, computePeaks(samples)))
      } else {
        Result.failure(IllegalStateException("Text-to-Speech engine is unavailable in this environment"))
      }
    }
  }

  /**
   * Extracts real decoded PCM audio track from a video clip URI into a local WAV file
   * using Android MediaExtractor + MediaCodec.
   */
  suspend fun extractVideoAudioToWav(uriString: String, labelHint: String): Result<AudioSynthesisResult> =
    withContext(Dispatchers.IO) {
      val extractor = MediaExtractor()
      var codec: MediaCodec? = null
      try {
        val uri = Uri.parse(uriString)
        if (uri.scheme == "file" && uri.path != null) {
          extractor.setDataSource(uri.path!!)
        } else {
          extractor.setDataSource(context, uri, null)
        }
        var audioTrackIdx = -1
        var audioFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
          val fmt = extractor.getTrackFormat(i)
          val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
          if (mime.startsWith("audio/")) {
            audioTrackIdx = i
            audioFormat = fmt
            break
          }
        }
        if (audioTrackIdx < 0 || audioFormat == null) {
          return@withContext Result.failure(IllegalStateException("Selected video has no embedded audio track"))
        }

        extractor.selectTrack(audioTrackIdx)
        val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
        val srcSampleRate = audioFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        val srcChannels = audioFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

        codec = MediaCodec.createDecoderByType(mime)
        codec.configure(audioFormat, null, null, 0)
        codec.start()

        val pcmStream = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        val maxSamplesLimitBytes = srcSampleRate * srcChannels * 2 * 120 // cap at 120s for 32-bit safety

        while (!outputDone && pcmStream.size() < maxSamplesLimitBytes) {
          if (!inputDone) {
            val inIdx = codec.dequeueInputBuffer(10_000L)
            if (inIdx >= 0) {
              val inBuf = codec.getInputBuffer(inIdx)!!
              val sampleSize = extractor.readSampleData(inBuf, 0)
              if (sampleSize < 0) {
                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputDone = true
              } else {
                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                extractor.advance()
              }
            }
          }
          val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
          if (outIdx >= 0) {
            val outBuf = codec.getOutputBuffer(outIdx)
            if (outBuf != null && info.size > 0) {
              val chunk = ByteArray(info.size)
              outBuf.position(info.offset)
              outBuf.get(chunk)
              pcmStream.write(chunk)
            }
            codec.releaseOutputBuffer(outIdx, false)
            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              outputDone = true
            }
          }
        }

        val rawBytes = pcmStream.toByteArray()
        if (rawBytes.isEmpty()) {
          return@withContext Result.failure(IllegalStateException("No decodable audio frames found"))
        }
        val monoSamples = downmix16BitToMono(rawBytes, srcChannels)
        val safeName = labelHint.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24).ifEmpty { "clip" }
        val outFile = File(studioDir, "extracted_${safeName}_${System.currentTimeMillis()}.wav")
        writeMonoWavFile(outFile, srcSampleRate, monoSamples)
        val durMs = ((monoSamples.size.toDouble() / srcSampleRate.coerceAtLeast(8000)) * 1000.0).toLong().coerceAtLeast(250L)
        Result.success(AudioSynthesisResult(outFile.absolutePath, durMs, srcSampleRate, computePeaks(monoSamples)))
      } catch (t: Throwable) {
        Result.failure(t)
      } finally {
        runCatching { codec?.stop(); codec?.release() }
        runCatching { extractor.release() }
      }
    }

  /**
   * Real offline PCM DSP Filter Suite (Radio bandpass, Schroeder Reverb, Echo, Noise Reduction, Voice Enhance).
   * Writes filtered 16-bit WAV file for unified Preview & Export parity.
   */
  suspend fun applyOfflineDspFilterToFile(
    sourcePath: String,
    filter: AudioStudioFilter,
    strength: Float = 0.75f,
  ): Result<AudioSynthesisResult> = withContext(Dispatchers.IO) {
    val srcFile = File(sourcePath)
    if (!srcFile.exists() || srcFile.length() <= 44L) {
      return@withContext Result.failure(IllegalArgumentException("Source WAV file not found"))
    }
    val sr = readWavSampleRate(srcFile)
    val input = readWavMonoSamples(srcFile)
    val processed = applyDspFilter(input, sr, filter, strength)
    val outFile = File(studioDir, "dsp_${filter.name.lowercase()}_${System.currentTimeMillis()}.wav")
    writeMonoWavFile(outFile, sr, processed)
    val durMs = ((processed.size.toDouble() / sr.coerceAtLeast(8000)) * 1000.0).toLong().coerceAtLeast(200L)
    Result.success(AudioSynthesisResult(outFile.absolutePath, durMs, sr, computePeaks(processed)))
  }

  companion object {
    fun applyDspFilter(
      samples: FloatArray,
      sampleRate: Int,
      filter: AudioStudioFilter,
      strength: Float = 0.75f,
    ): FloatArray {
      if (samples.isEmpty() || filter == AudioStudioFilter.NONE) return samples.copyOf()
      val wet = strength.coerceIn(0.1f, 1f)
      val out = FloatArray(samples.size)

      when (filter) {
        AudioStudioFilter.NONE -> return samples.copyOf()
        AudioStudioFilter.RADIO -> {
          // 400Hz HPF + 3200Hz LPF + warm transistor drive
          var hpPrevIn = 0f
          var hpPrevOut = 0f
          var lpPrev = 0f
          val alphaHp = 0.92f
          val alphaLp = 0.34f
          val drive = 1.5f + wet * 2.5f
          for (i in samples.indices) {
            val hp = alphaHp * (hpPrevOut + samples[i] - hpPrevIn)
            hpPrevIn = samples[i]
            hpPrevOut = hp
            lpPrev += alphaLp * (hp - lpPrev)
            val driven = tanh((lpPrev * drive).toDouble()).toFloat() / tanh(drive.toDouble()).toFloat()
            out[i] = ((1f - wet) * samples[i] + wet * driven).coerceIn(-0.98f, 0.98f)
          }
        }
        AudioStudioFilter.REVERB -> {
          // 4-tap prime delay Schroeder comb reverb
          val d1 = (sampleRate * 0.0297).toInt().coerceAtLeast(16)
          val d2 = (sampleRate * 0.0371).toInt().coerceAtLeast(16)
          val d3 = (sampleRate * 0.0411).toInt().coerceAtLeast(16)
          val d4 = (sampleRate * 0.0537).toInt().coerceAtLeast(16)
          val fb = 0.42f * wet + 0.2f
          val buf1 = FloatArray(d1); val buf2 = FloatArray(d2); val buf3 = FloatArray(d3); val buf4 = FloatArray(d4)
          var i1 = 0; var i2 = 0; var i3 = 0; var i4 = 0
          for (i in samples.indices) {
            val x = samples[i]
            val c1 = buf1[i1]; buf1[i1] = x + c1 * fb; i1 = (i1 + 1) % d1
            val c2 = buf2[i2]; buf2[i2] = x + c2 * fb; i2 = (i2 + 1) % d2
            val c3 = buf3[i3]; buf3[i3] = x + c3 * fb; i3 = (i3 + 1) % d3
            val c4 = buf4[i4]; buf4[i4] = x + c4 * fb; i4 = (i4 + 1) % d4
            val reverb = (c1 + c2 + c3 + c4) * 0.25f
            out[i] = (x * (1f - wet * 0.35f) + reverb * wet).coerceIn(-0.98f, 0.98f)
          }
        }
        AudioStudioFilter.ECHO -> {
          val delaySamples = (sampleRate * 0.24).toInt().coerceAtLeast(64)
          val fb = (0.48f * wet).coerceIn(0.1f, 0.72f)
          val delayLine = FloatArray(delaySamples)
          var ptr = 0
          for (i in samples.indices) {
            val delayed = delayLine[ptr]
            val next = samples[i] + delayed * fb
            delayLine[ptr] = next
            ptr = (ptr + 1) % delaySamples
            out[i] = (samples[i] + delayed * wet * 0.75f).coerceIn(-0.98f, 0.98f)
          }
        }
        AudioStudioFilter.NOISE_REDUCTION -> {
          // Adaptive smoothed envelope soft downward expander gate
          var env = 0f
          val threshold = 0.03f + wet * 0.055f
          for (i in samples.indices) {
            val mag = abs(samples[i])
            env = env * 0.992f + mag * 0.008f
            val gateGain = if (env < threshold) {
              (env / threshold).coerceIn(0.08f, 1f)
            } else {
              1f
            }
            out[i] = (samples[i] * gateGain).coerceIn(-0.98f, 0.98f)
          }
        }
        AudioStudioFilter.VOICE_ENHANCE -> {
          // Gentle sub-rumble cut + mid/presence lift + soft limiter
          var hpPrevIn = 0f
          var hpPrevOut = 0f
          var prev = 0f
          val gain = 1.15f + wet * 0.45f
          for (i in samples.indices) {
            val hp = 0.97f * (hpPrevOut + samples[i] - hpPrevIn)
            hpPrevIn = samples[i]
            hpPrevOut = hp
            val presence = hp + (hp - prev) * (0.28f * wet)
            prev = hp
            out[i] = tanh((presence * gain).toDouble()).toFloat()
          }
        }
      }
      return out
    }

    fun computePeaks(samples: FloatArray, buckets: Int = 96): List<Float> {
      if (samples.isEmpty()) return List(buckets) { 0.1f }
      val step = max(1, samples.size / buckets)
      return List(buckets) { b ->
        val start = min(b * step, samples.lastIndex)
        val end = min((b + 1) * step, samples.size)
        var peak = 0.04f
        for (i in start until end) {
          val a = abs(samples[i])
          if (a > peak) peak = a
        }
        peak.coerceIn(0.04f, 1f)
      }
    }

    fun downmix16BitToMono(rawBytes: ByteArray, channels: Int): FloatArray {
      val ch = channels.coerceAtLeast(1)
      val totalShorts = rawBytes.size / 2
      val frameCount = totalShorts / ch
      val out = FloatArray(frameCount)
      val bb = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
      for (f in 0 until frameCount) {
        var acc = 0f
        for (c in 0 until ch) {
          acc += bb.getShort() / 32768f
        }
        out[f] = (acc / ch).coerceIn(-1f, 1f)
      }
      return out
    }

    fun readWavSampleRate(file: File): Int {
      return runCatching {
        val header = ByteArray(44)
        file.inputStream().use { it.read(header) }
        ByteBuffer.wrap(header, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int.coerceIn(8000, 96_000)
      }.getOrDefault(44_100)
    }

    fun readWavMonoSamples(file: File): FloatArray {
      val bytes = file.readBytes()
      if (bytes.size <= 44) return FloatArray(0)
      val channels = ByteBuffer.wrap(bytes, 22, 2).order(ByteOrder.LITTLE_ENDIAN).short.toInt().coerceAtLeast(1)
      val dataBytes = bytes.copyOfRange(44, bytes.size)
      return downmix16BitToMono(dataBytes, channels)
    }

    fun writeMonoWavFile(file: File, sampleRate: Int, samples: FloatArray) {
      val pcmBytes = ByteArray(samples.size * 2)
      val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
      for (s in samples) {
        val v = (s.coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()
        bb.putShort(v)
      }
      FileOutputStream(file).use { fos ->
        fos.write(ByteArray(44))
        fos.write(pcmBytes)
      }
      writeWavHeader(file, sampleRate, 1, pcmBytes.size.toLong())
    }

    fun writeWavHeader(file: File, sampleRate: Int, channels: Int, pcmDataBytes: Long) {
      val totalDataLen = pcmDataBytes + 36L
      val byteRate = sampleRate.toLong() * channels * 2L
      val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray(Charsets.US_ASCII))
        putInt(totalDataLen.toInt())
        put("WAVE".toByteArray(Charsets.US_ASCII))
        put("fmt ".toByteArray(Charsets.US_ASCII))
        putInt(16)
        putShort(1.toShort())
        putShort(channels.toShort())
        putInt(sampleRate)
        putInt(byteRate.toInt())
        putShort((channels * 2).toShort())
        putShort(16.toShort())
        put("data".toByteArray(Charsets.US_ASCII))
        putInt(pcmDataBytes.toInt())
      }.array()
      RandomAccessFile(file, "rw").use { raf ->
        raf.seek(0)
        raf.write(header)
      }
    }
  }
}
