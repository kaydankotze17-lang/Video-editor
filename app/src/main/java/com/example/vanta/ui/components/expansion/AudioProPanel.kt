package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.AudioFadeCurve
import com.example.vanta.core.model.BeatVisualizerStyle
import com.example.vanta.data.audio.VantaAudioCategory
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Part 4 Advanced Audio System (Items 21..28):
 * Beat Visualiser, Auto Audio Ducking, Cross-Correlation Sync, Pitch Automation,
 * Audio Reverse WAV Cache, Sound Effect Layering, Beat Intensity Graph, Fade Curves.
 */
@Composable
fun AudioProPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  val pro = state.pro
  val spectrum = pro.beatSpectrumFrame
  val seq = state.project.activeSequence

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 21 & 27. Live Beat Visualiser + Beat Intensity Graph
    ProSectionCard(
      title = "21 & 27. Live Beat Visualiser & Intensity Graph",
      subtitle = "Bass ${(spectrum.bassLevel * 100).toInt()}% · Mid ${(spectrum.midLevel * 100).toInt()}% · High ${(spectrum.highLevel * 100).toInt()}%",
    ) {
      ProChoiceStrip(BeatVisualizerStyle.entries, pro.beatVisualizerStyle, { it.label }) { st ->
        proCtrl.setBeatVisualizerStyle(st)
      }
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(78.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.MonitorBackdrop)
          .border(1.dp, if (spectrum.isBeatHit) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(6.dp),
      ) {
        val w = size.width
        val h = size.height
        val bands = spectrum.spectrumBands
        val energyCurve = seq.beatGrid.energyCurve
        when (pro.beatVisualizerStyle) {
          BeatVisualizerStyle.ENERGY_GRAPH -> {
            val pts = if (energyCurve.size >= 2) energyCurve else bands
            val path = Path()
            pts.forEachIndexed { idx, v ->
              val x = (idx.toFloat() / (pts.size - 1).coerceAtLeast(1)) * w
              val y = h - (v.coerceIn(0.05f, 1f) * h * 0.9f)
              if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = VantaColors.AudioClipBorder, style = Stroke(width = 2.5.dp.toPx()))
          }
          BeatVisualizerStyle.DUAL_RING -> {
            val cx = w * 0.5f
            val cy = h * 0.5f
            drawCircle(VantaColors.AccentBlue.copy(alpha = 0.65f), radius = (h * 0.42f) * spectrum.bassLevel, center = Offset(cx, cy), style = Stroke(3.dp.toPx()))
            drawCircle(VantaColors.AudioClipBorder.copy(alpha = 0.65f), radius = (h * 0.36f) * spectrum.midLevel, center = Offset(cx, cy), style = Stroke(2.dp.toPx()))
          }
          else -> {
            val step = w / bands.size.coerceAtLeast(1)
            bands.forEachIndexed { idx, amp ->
              val bh = (amp * h * 0.92f).coerceAtLeast(4f)
              val col = when {
                idx < 5 -> VantaColors.PlayheadNeedle
                idx < 11 -> VantaColors.AccentBlue
                else -> VantaColors.AudioClipBorder
              }
              drawRect(
                color = col,
                topLeft = Offset(idx * step + step * 0.15f, h - bh),
                size = Size((step * 0.7f).coerceAtLeast(3f), bh),
              )
            }
          }
        }
      }
    }

    // 22. Automatic Audio Ducking
    ProSectionCard(
      title = "22. Automatic Speech Audio Ducking",
      subtitle = if (clip?.audioPro?.speechSegments?.isNotEmpty() == true) {
        "${clip.audioPro.speechSegments.size} speech window(s) tracked"
      } else {
        "Lowers music under detected speech passages"
      },
      trailing = {
        ProActionChip(
          label = "Detect & Duck",
          active = clip?.audioPro?.duckingEnabled == true,
          enabled = clip != null,
          onClick = { proCtrl.detectSpeechAndEnableDucking() },
          tag = "pro_auto_duck_btn",
        )
      },
    ) {
      if (clip != null) {
        ProSliderRow("Ducking Depth", clip.audioPro.duckingIntensity, 0.1f..0.9f, "${(clip.audioPro.duckingIntensity * 100).toInt()}%") { v ->
          proCtrl.updateAudioPro { it.copy(duckingEnabled = true, duckingIntensity = v) }
        }
        ProSliderRow("Release Time", clip.audioPro.duckingReleaseMs.toFloat(), 60f..800f, "${clip.audioPro.duckingReleaseMs} ms") { ms ->
          proCtrl.updateAudioPro { it.copy(duckingReleaseMs = ms.toLong()) }
        }
      }
    }

    // 23, 24, 25: Audio Sync, Pitch Automation, Audio Reverse
    ProSectionCard(
      title = "23-25. Audio Sync, Pitch Automation & Reverse",
      subtitle = "Cross-correlation alignment, pitch keyframes & WAV audio reverse",
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProActionChip(
          label = "Auto Sync Tracks",
          enabled = clip != null,
          onClick = { proCtrl.syncSelectedAudioToOtherTrack() },
          tag = "pro_audio_sync_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = if (clip?.audioPro?.isAudioReversed == true) "Audio: Reversed" else "Reverse Audio WAV",
          enabled = clip != null && !pro.isBuildingReversedAudio,
          active = clip?.audioPro?.isAudioReversed == true,
          onClick = { proCtrl.toggleAudioReverseIndependent() },
          modifier = Modifier.weight(1f),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(0.8f to "Pitch 0.8x", 1.0f to "1.0x", 1.25f to "1.25x", 1.5f to "1.5x").forEach { (p, label) ->
          ProActionChip(
            label = "+ $label",
            enabled = clip != null,
            onClick = { proCtrl.addPitchKeyframeAtPlayhead(p) },
            modifier = Modifier.weight(1f),
          )
        }
      }
      if (clip != null) {
        Text(
          text = "Pitch Keyframes: ${clip.audioPro.pitchKeyframes.size} · Gain Keyframes: ${clip.audioPro.volumeKeyframes.size}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }
    }

    // 26. Sound Effect Layering
    val sfxTracks = state.audioCatalog.filter { it.isSfx }
    ProSectionCard(
      title = "26. Sound Effect Layering & Gain Curve",
      subtitle = "Layer device audio or verified hub tracks directly at playhead",
    ) {
      if (sfxTracks.isEmpty()) {
        Text(
          text = "No stock SFX bundled locally. Import custom sound effects via Device Audio or browse tracks in the Music Hub.",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      } else {
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          sfxTracks.forEach { track ->
            ProActionChip(
              label = "+ ${track.title}",
              onClick = { proCtrl.addSfxToTimeline(track) },
            )
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProActionChip(
          label = "+ Duck Vol 40%",
          enabled = clip != null,
          onClick = { proCtrl.addVolumeKeyframeAtPlayhead(0.4f) },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "+ Boost Vol 130%",
          enabled = clip != null,
          onClick = { proCtrl.addVolumeKeyframeAtPlayhead(1.3f) },
          modifier = Modifier.weight(1f),
        )
      }
    }

    // 28. Automatic Audio Fades
    ProSectionCard(
      title = "28. Automatic Audio Fade Curves",
      subtitle = "Linear, Logarithmic & S-Curve transitions",
    ) {
      if (clip != null) {
        ProChoiceStrip(AudioFadeCurve.entries, clip.audioPro.fadeCurve, { it.label }) { curve ->
          proCtrl.updateAudioPro { it.copy(fadeCurve = curve) }
        }
        ProSliderRow("Crossfade Overlap", clip.audioPro.crossfadeWithAdjacentMs.toFloat(), 0f..2000f, "${clip.audioPro.crossfadeWithAdjacentMs} ms") { ms ->
          proCtrl.updateAudioPro { it.copy(crossfadeWithAdjacentMs = ms.toLong()) }
        }
      }
    }

    // 61-70. Nerd Motion Audio Pro DSP Suite
    val ext = clip?.audioProExt ?: com.example.vanta.core.model.AudioProExtConfig()
    val dsp = pro.audioDspTelemetry
    ProSectionCard(
      title = "61-70. Spectrogram, Stem Routing, EQ & LUFS Match",
      subtitle = "Est ${"%.1f".format(dsp.estimatedLufs)} LUFS · Peak ${"%.1f".format(dsp.peakDbFs)} dBFS · Phase ${"%+.2f".format(dsp.phaseCorrelation)}",
      trailing = {
        ProActionChip(
          label = "Scan DSP",
          onClick = { proCtrl.suite.refreshAudioDspTelemetry() },
          tag = "nm_audio_dsp_scan_btn",
        )
      },
    ) {
      // 61. Real 512-pt Radix-2 FFT Spectrogram Heatmap Canvas
      if (dsp.spectrogramColumns.isNotEmpty()) {
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.MonitorBackdrop)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
            .padding(4.dp),
        ) {
          val cols = dsp.spectrogramColumns.size.coerceAtLeast(1)
          val rows = dsp.spectrogramColumns.first().size.coerceAtLeast(1)
          val cellW = size.width / cols
          val cellH = size.height / rows
          dsp.spectrogramColumns.forEachIndexed { cx, colBands ->
            colBands.forEachIndexed { ry, energy ->
              val hueColor = when {
                energy > 0.72f -> VantaColors.MarkerAmber
                energy > 0.4f -> VantaColors.AccentBlue
                else -> VantaColors.AudioClipBorder
              }
              drawRect(
                color = hueColor.copy(alpha = (0.12f + energy * 0.88f).coerceIn(0.08f, 1f)),
                topLeft = Offset(cx * cellW, size.height - (ry + 1) * cellH),
                size = Size(cellW.coerceAtLeast(2f), cellH.coerceAtLeast(2f)),
              )
            }
          }
        }
      }

      // 66. Phase Correlation Gauge (-1.0 .. 0 .. +1.0)
      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(14.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(VantaColors.StudioCanvas)
          .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(6.dp)),
      ) {
        val midX = size.width * 0.5f
        drawLine(VantaColors.HairlineBorder, Offset(midX, 0f), Offset(midX, size.height), strokeWidth = 1.5f)
        val norm = ((dsp.phaseCorrelation + 1f) * 0.5f).coerceIn(0.02f, 0.98f)
        val markerX = size.width * norm
        val col = if (dsp.phaseCorrelation >= 0f) VantaColors.AudioClipBorder else VantaColors.WarningRed
        drawRect(
          color = col,
          topLeft = Offset(minOf(midX, markerX), 2.dp.toPx()),
          size = Size(kotlin.math.abs(markerX - midX).coerceAtLeast(3.dp.toPx()), size.height - 4.dp.toPx()),
        )
      }

      if (clip != null) {
        ProToggleRow("62. Dialogue / Vocal Center Isolation", ext.vocalIsolationEnabled, tag = "nm_vocal_iso_toggle") { on ->
          proCtrl.suite.updateAudioProExt { it.copy(vocalIsolationEnabled = on) }
        }
        Text("63. Multi-Track Stem Bus Route", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
        ProChoiceStrip(com.example.vanta.core.model.AudioStemBus.entries, ext.stemBus, { it.label }) { bus ->
          proCtrl.suite.updateAudioProExt { it.copy(stemBus = bus) }
        }
        ProSliderRow("64. Transient Attack", ext.transientAttack, -1f..1f, "${"%+.0f".format(ext.transientAttack * 100)}%") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(transientAttack = v) }
        }
        ProSliderRow("64. Transient Sustain", ext.transientSustain, -1f..1f, "${"%+.0f".format(ext.transientSustain * 100)}%") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(transientSustain = v) }
        }
        ProSliderRow("65 & 66. Stereo Width (M/S)", ext.stereoWidth, 0f..2f, "${(ext.stereoWidth * 100).toInt()}%") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(stereoWidth = v) }
        }
        // 67. 24-Band EQ Response Curve Preview
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.MonitorBackdrop)
            .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
            .padding(6.dp),
        ) {
          val w = size.width
          val h = size.height
          val zeroY = h * 0.5f
          drawLine(VantaColors.HairlineBorder, Offset(0f, zeroY), Offset(w, zeroY), strokeWidth = 1f)
          val eqPath = Path()
          for (i in 0 until 24) {
            val xNorm = i.toFloat() / 23f
            val gainDb = when {
              xNorm < 0.25f -> ext.eqLowDb
              xNorm < 0.65f -> {
                val blend = (xNorm - 0.25f) / 0.4f
                ext.eqLowDb * (1f - blend) + ext.eqMidDb * blend
              }
              else -> {
                val blend = (xNorm - 0.65f) / 0.35f
                ext.eqMidDb * (1f - blend) + ext.eqHighDb * blend
              }
            }
            val px = xNorm * w
            val py = (zeroY - (gainDb / 14f) * (h * 0.45f)).coerceIn(2f, h - 2f)
            if (i == 0) eqPath.moveTo(px, py) else eqPath.lineTo(px, py)
          }
          drawPath(eqPath, color = VantaColors.AccentBlue, style = Stroke(2.2.dp.toPx()))
        }
        ProSliderRow("67. EQ Low (120Hz)", ext.eqLowDb, -12f..12f, "${"%+.1f".format(ext.eqLowDb)} dB") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(eqLowDb = v) }
        }
        ProSliderRow("67. EQ Mid (1.2kHz)", ext.eqMidDb, -12f..12f, "${"%+.1f".format(ext.eqMidDb)} dB") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(eqMidDb = v) }
        }
        ProSliderRow("67. EQ High (8kHz)", ext.eqHighDb, -12f..12f, "${"%+.1f".format(ext.eqHighDb)} dB") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(eqHighDb = v) }
        }
        ProSliderRow("70. Beat Waveshaper Drive", ext.beatDistortionAmount, 0f..1f, "${(ext.beatDistortionAmount * 100).toInt()}%") { v ->
          proCtrl.suite.updateAudioProExt { it.copy(beatDistortionAmount = v) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ProActionChip(
            label = "68. Match -14 LUFS",
            onClick = { proCtrl.suite.applyLoudnessMatch(-14f) },
            tag = "nm_lufs_match_btn",
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "Match -16 LUFS",
            onClick = { proCtrl.suite.applyLoudnessMatch(-16f) },
            modifier = Modifier.weight(1f),
          )
        }
      }

      Text("69. Synchronized Sound Design Layering", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Sub Hit", "Riser", "Whoosh").forEach { layer ->
          ProActionChip(
            label = "+ $layer",
            onClick = { proCtrl.suite.addSoundDesignLayer(layer) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}
