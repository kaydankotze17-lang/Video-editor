package com.example.vanta.data.audio

import android.content.Context
import android.net.Uri
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.time.Timebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

enum class VantaAudioCategory(val label: String) {
  ALL("All"),
  PHONK("Phonk"),
  TRAP("Trap"),
  CINEMATIC("Cinematic"),
  SFX_IMPACTS("Impacts"),
  SFX_WHOOSHES("Whooshes"),
  SFX_RISERS("Risers"),
  SFX_GLITCH("Glitch"),
  AMBIENT("Ambient"),
}

data class VantaLibraryTrack(
  val id: String,
  val title: String,
  val artist: String,
  val category: VantaAudioCategory,
  val bpm: Int,
  val durationMs: Long,
  val licenseNotice: String,
  val isSfx: Boolean,
  val fileName: String,
  val isFavorite: Boolean = false,
)

/**
 * Generates real, playable offline 16-bit PCM .wav sound packs and loops locally
 * so VANTA Sound Effects & Music Library tracks preview and drop onto the timeline
 * with real waveforms and zero external network dependencies.
 */
class VantaAudioLibrary(private val context: Context) {

  private val sfxDir = File(context.filesDir, "vanta_sfx").apply { mkdirs() }

  val builtInCatalog: List<VantaLibraryTrack> = listOf(
    VantaLibraryTrack(
      id = "sfx_phonk_140",
      title = "Night Drift Cowbell (140 BPM)",
      artist = "NM Synth Lab",
      category = VantaAudioCategory.PHONK,
      bpm = 140,
      durationMs = 3428L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion Pack (No attribution required)",
      isSfx = false,
      fileName = "phonk_cowbell_140.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_trap_808",
      title = "Sub 808 Punch Loop (130 BPM)",
      artist = "NM Synth Lab",
      category = VantaAudioCategory.TRAP,
      bpm = 130,
      durationMs = 3692L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion Pack (No attribution required)",
      isSfx = false,
      fileName = "trap_808_130.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_impact_sub",
      title = "Dimensional Sub Impact",
      artist = "NM Foley",
      category = VantaAudioCategory.SFX_IMPACTS,
      bpm = 120,
      durationMs = 1400L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion SFX (Commercial & Edit Safe)",
      isSfx = true,
      fileName = "impact_sub.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_whoosh_whip",
      title = "Whip Pan Air Whoosh",
      artist = "NM Foley",
      category = VantaAudioCategory.SFX_WHOOSHES,
      bpm = 120,
      durationMs = 950L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion SFX (Commercial & Edit Safe)",
      isSfx = true,
      fileName = "whoosh_whip.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_cinematic_riser",
      title = "Tension Drop Riser",
      artist = "NM Scoring",
      category = VantaAudioCategory.SFX_RISERS,
      bpm = 128,
      durationMs = 2400L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion SFX (Commercial & Edit Safe)",
      isSfx = true,
      fileName = "cinematic_riser.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_cinematic_pulse",
      title = "Dark Pulse Drone (110 BPM)",
      artist = "NM Scoring",
      category = VantaAudioCategory.AMBIENT,
      bpm = 110,
      durationMs = 4000L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion Pack (No attribution required)",
      isSfx = false,
      fileName = "dark_pulse_110.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_glitch_zap",
      title = "Digital Tear Glitch Zap",
      artist = "NM Foley",
      category = VantaAudioCategory.SFX_GLITCH,
      bpm = 140,
      durationMs = 650L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion SFX (Commercial & Edit Safe)",
      isSfx = true,
      fileName = "glitch_tear_zap.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_anime_boom",
      title = "Sakuga Bass Drop Boom",
      artist = "NM Scoring",
      category = VantaAudioCategory.SFX_IMPACTS,
      bpm = 140,
      durationMs = 1750L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion SFX (Commercial & Edit Safe)",
      isSfx = true,
      fileName = "sakuga_bass_boom.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_tape_stop",
      title = "Vinyl Tape Stop Downshift",
      artist = "NM Foley",
      category = VantaAudioCategory.SFX_WHOOSHES,
      bpm = 128,
      durationMs = 1100L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion SFX (Commercial & Edit Safe)",
      isSfx = true,
      fileName = "tape_stop_downshift.wav",
    ),
    VantaLibraryTrack(
      id = "sfx_ambient_drift",
      title = "Neon Horizon Pad (100 BPM)",
      artist = "NM Scoring",
      category = VantaAudioCategory.AMBIENT,
      bpm = 100,
      durationMs = 4200L,
      licenseNotice = "CC0 Royalty-Free · Nerd Motion Pack (No attribution required)",
      isSfx = false,
      fileName = "neon_horizon_pad.wav",
    ),
  )

  suspend fun materializeAsset(track: VantaLibraryTrack): MediaAsset = withContext(Dispatchers.IO) {
    val file = File(sfxDir, track.fileName)
    val sampleRate = 44100
    val sampleCount = ((track.durationMs / 1000.0) * sampleRate).roundToInt().coerceAtLeast(1024)
    val samples = synthesizeTrackSamples(track.id, sampleCount, sampleRate, track.bpm)
    if (!file.exists()) {
      writeWavMono16(file, samples, sampleRate)
    }
    val peaks = computePeaks(samples, 48)
    MediaAsset(
      id = "lib_${track.id}",
      displayName = track.title,
      uriString = Uri.fromFile(file).toString(),
      mimeType = "audio/wav",
      type = MediaType.AUDIO,
      durationTicks = Timebase.millisToTicks(track.durationMs),
      hasAudio = true,
      sampleRateHz = sampleRate,
      channelCount = 1,
      fileSizeBytes = file.length(),
      waveformPeaks = peaks,
    )
  }

  private fun synthesizeTrackSamples(
    id: String,
    count: Int,
    sampleRate: Int,
    bpm: Int,
  ): ShortArray {
    val out = ShortArray(count)
    val beatSec = 60.0 / bpm.coerceAtLeast(60)
    var seed = 1337L

    fun nextNoise(): Double {
      seed = (seed * 1103515245L + 12345L) and 0x7fffffffL
      return (seed.toDouble() / 0x3fffffff.toDouble()) - 1.0
    }

    for (i in 0 until count) {
      val t = i.toDouble() / sampleRate.toDouble()
      val v = when (id) {
        "sfx_phonk_140" -> {
          val beatPos = t % (beatSec / 2.0)
          val step = (t / (beatSec / 2.0)).toInt() % 8
          val freq = when (step) {
            0, 3, 6 -> 587.33
            1, 4 -> 698.46
            2, 5 -> 783.99
            else -> 523.25
          }
          val cowbellEnv = exp(-beatPos * 16.0)
          val cowbell = (sin(2 * PI * freq * t) + 0.6 * sin(2 * PI * freq * 1.48 * t)) * cowbellEnv
          val kickPos = t % beatSec
          val kickFreq = 48.0 + 110.0 * exp(-kickPos * 28.0)
          val kick = sin(2 * PI * kickFreq * kickPos) * exp(-kickPos * 9.0)
          0.45 * cowbell + 0.55 * kick
        }
        "sfx_trap_808" -> {
          val beatPos = t % beatSec
          val subFreq = 46.0 + 130.0 * exp(-beatPos * 35.0)
          val sub = sin(2 * PI * subFreq * beatPos) * exp(-beatPos * 4.5)
          val hatPos = t % (beatSec / 2.0)
          val hat = nextNoise() * exp(-hatPos * 42.0) * 0.25
          0.78 * sub + hat
        }
        "sfx_impact_sub" -> {
          val freq = 38.0 + 160.0 * exp(-t * 14.0)
          val sub = sin(2 * PI * freq * t) * exp(-t * 3.2)
          val crack = nextNoise() * exp(-t * 28.0) * 0.55
          (sub * 0.8 + crack) * 0.9
        }
        "sfx_whoosh_whip" -> {
          val env = sin(PI * (t / 0.95).coerceIn(0.0, 1.0))
          val sweepFreq = 180.0 + 950.0 * env
          val body = sin(2 * PI * sweepFreq * t) * 0.35 + nextNoise() * 0.65
          body * env * 0.85
        }
        "sfx_cinematic_riser" -> {
          val progress = (t / 2.4).coerceIn(0.0, 1.0)
          val freq = 75.0 + 780.0 * progress * progress
          val saw = ((t * freq) % 1.0) * 2.0 - 1.0
          val shimmer = sin(2 * PI * freq * 1.5 * t)
          (0.6 * saw + 0.4 * shimmer) * (0.15 + 0.85 * progress) * 0.7
        }
        "sfx_glitch_zap" -> {
          val stutter = if (((t * 32.0).toInt() % 2) == 0) 1.0 else -0.4
          val modFreq = 260.0 + 1800.0 * abs(sin(2 * PI * 19.0 * t))
          val buzz = sin(2 * PI * modFreq * t) * 0.55 + nextNoise() * 0.45
          buzz * stutter * exp(-t * 3.8)
        }
        "sfx_anime_boom" -> {
          val sweep = 42.0 + 210.0 * exp(-t * 11.0)
          val sub = sin(2 * PI * sweep * t) * exp(-t * 2.1)
          val punch = nextNoise() * exp(-t * 24.0) * 0.65
          (sub * 0.85 + punch).coerceIn(-0.98, 0.98)
        }
        "sfx_tape_stop" -> {
          val p = (t / 1.1).coerceIn(0.0, 1.0)
          val instFreq = 320.0 * (1.0 - p * 0.92)
          sin(2 * PI * instFreq * t * (1.0 - 0.35 * p)) * (1.0 - p * 0.85)
        }
        "sfx_ambient_drift" -> {
          val chord = sin(2 * PI * 130.81 * t) * 0.45 +
            sin(2 * PI * 196.0 * t) * 0.32 +
            sin(2 * PI * 246.94 * t) * 0.23
          chord * (0.55 + 0.35 * sin(2 * PI * 0.35 * t))
        }
        else -> {
          val lfo = 0.5 + 0.5 * sin(2 * PI * (bpm / 60.0) * 0.5 * t)
          val drone = sin(2 * PI * 65.41 * t) * 0.6 + sin(2 * PI * 98.0 * t) * 0.4
          drone * (0.4 + 0.5 * lfo) * 0.75
        }
      }
      out[i] = (v.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).roundToInt().toShort()
    }
    return out
  }

  private fun computePeaks(samples: ShortArray, buckets: Int): List<Float> {
    if (samples.isEmpty()) return emptyList()
    val step = (samples.size / buckets).coerceAtLeast(1)
    return List(buckets) { b ->
      val start = b * step
      val end = (start + step).coerceAtMost(samples.size)
      var maxAmp = 0
      for (i in start until end) {
        val a = abs(samples[i].toInt())
        if (a > maxAmp) maxAmp = a
      }
      (maxAmp / Short.MAX_VALUE.toFloat()).coerceIn(0.1f, 1.0f)
    }
  }

  private fun writeWavMono16(file: File, samples: ShortArray, sampleRate: Int) {
    val dataBytes = samples.size * 2
    val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
      put("RIFF".toByteArray())
      putInt(36 + dataBytes)
      put("WAVE".toByteArray())
      put("fmt ".toByteArray())
      putInt(16) // PCM chunk size
      putShort(1) // PCM format
      putShort(1) // Mono
      putInt(sampleRate)
      putInt(sampleRate * 2) // Byte rate
      putShort(2) // Block align
      putShort(16) // Bits per sample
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
