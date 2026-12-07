package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.example.vanta.core.model.ColorFinishingExtConfig
import com.example.vanta.core.model.ColorScopeMode
import com.example.vanta.core.model.FilmStockPreset
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nerd Motion Color Scopes & Pro Finishing Panel (Features 51..60).
 */
@Composable
fun NerdMotionScopesGradePanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val suite = proCtrl.suite
  val clip = state.primarySelectedClip
  val ext = clip?.colorExt ?: ColorFinishingExtConfig()
  val scopes = state.pro.scopesData

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 51..55. Real Video Scopes (False Color, Waveform, Vectorscope + Skin Line, Histogram)
    ProSectionCard(
      title = "51-55. Live Color Scopes & Skin-Tone Line",
      subtitle = "Clipped ${"%.1f".format(scopes.clippedHighlightPercent)}% · Crushed ${"%.1f".format(scopes.crushedShadowPercent)}% · Skin I-Line ${scopes.skinLineAlignmentScore}%",
      trailing = {
        ProActionChip(
          label = "Refresh",
          onClick = { suite.refreshScopesSnapshot() },
          tag = "nm_scopes_refresh_btn",
        )
      },
    ) {
      ProChoiceStrip(ColorScopeMode.entries, ext.scopeMode, { it.label }) { mode ->
        suite.selectColorScopeMode(mode)
      }
      ProToggleRow("55. Rec.709 Skin-Tone I-Line Indicator", ext.skinToneLineEnabled) { on ->
        suite.updateColorExt { it.copy(skinToneLineEnabled = on) }
      }

      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(126.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.MonitorBackdrop)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(6.dp),
      ) {
        val w = size.width
        val h = size.height

        // Graticule lines
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
          drawLine(VantaColors.HairlineBorder, Offset(0f, h * frac), Offset(w, h * frac), strokeWidth = 1f)
        }

        when (ext.scopeMode) {
          ColorScopeMode.VECTORSCOPE -> {
            val cx = w * 0.5f
            val cy = h * 0.5f
            val r = minOf(w, h) * 0.44f
            drawCircle(VantaColors.ActiveBorder, radius = r, center = Offset(cx, cy), style = Stroke(1.2f))
            // Rec.709 I-line (~123 deg polar in Cb/Cr space)
            if (ext.skinToneLineEnabled || true) {
              val rad = Math.toRadians(123.0)
              drawLine(
                color = VantaColors.MarkerAmber.copy(alpha = if (ext.skinToneLineEnabled) 0.95f else 0.4f),
                start = Offset(cx, cy),
                end = Offset(cx + cos(rad).toFloat() * r, cy - sin(rad).toFloat() * r),
                strokeWidth = if (ext.skinToneLineEnabled) 2.5f else 1.2f,
              )
            }
            scopes.vectorPoints.forEach { (cb, cr) ->
              drawCircle(
                color = VantaColors.AccentBlue.copy(alpha = 0.75f),
                radius = 2.2f,
                center = Offset(cx + cb * r * 1.9f, cy - cr * r * 1.9f),
              )
            }
          }
          ColorScopeMode.WAVEFORM -> {
            val colCount = scopes.waveformColumns.size.coerceAtLeast(1)
            val colW = w / colCount
            scopes.waveformColumns.forEachIndexed { cIdx, bins ->
              val binH = h / bins.size.coerceAtLeast(1)
              bins.forEachIndexed { rIdx, density ->
                if (density > 0.03f) {
                  val yPos = h - (rIdx + 1) * binH
                  drawRect(
                    color = VantaColors.AudioClipBorder.copy(alpha = (0.25f + density * 0.75f).coerceIn(0f, 1f)),
                    topLeft = Offset(cIdx * colW, yPos),
                    size = Size(colW.coerceAtLeast(2f), binH.coerceAtLeast(2f)),
                  )
                }
              }
            }
          }
          ColorScopeMode.FALSE_COLOR -> {
            val ireColors = listOf(
              Color(0xFF7C3AED), Color(0xFF2563EB), Color(0xFF06B6D4),
              Color(0xFF16A34A), Color(0xFFF472B6), Color(0xFFFACC15), Color(0xFFEF4444),
            )
            val sw = w / ireColors.size
            ireColors.forEachIndexed { idx, col ->
              drawRect(col.copy(alpha = 0.75f), Offset(idx * sw, h - 18.dp.toPx()), Size(sw - 2f, 14.dp.toPx()))
            }
            val path = Path()
            scopes.lumaHistogram.forEachIndexed { idx, v ->
              val px = (idx.toFloat() / (scopes.lumaHistogram.size - 1).coerceAtLeast(1)) * w
              val py = (h - 24.dp.toPx()) * (1f - v.coerceIn(0f, 1f))
              if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, Color.White, style = Stroke(2.dp.toPx()))
          }
          else -> {
            // RGB + Luma Histogram
            fun drawChannel(bins: List<Float>, col: Color) {
              if (bins.isEmpty()) return
              val p = Path()
              bins.forEachIndexed { idx, v ->
                val x = (idx.toFloat() / (bins.size - 1).coerceAtLeast(1)) * w
                val y = h - (v.coerceIn(0f, 1f) * h * 0.92f)
                if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
              }
              drawPath(p, col, style = Stroke(1.8.dp.toPx()))
            }
            drawChannel(scopes.redHistogram, Color(0xFFEF4444))
            drawChannel(scopes.greenHistogram, Color(0xFF22C55E))
            drawChannel(scopes.blueHistogram, Color(0xFF3B82F6))
            drawChannel(scopes.lumaHistogram, VantaColors.SilverPrimary.copy(alpha = 0.85f))
          }
        }
      }
    }

    if (clip != null) {
      // 56 & 57. Selective Color Isolation & HSL Qualifier
      ProSectionCard(
        title = "56 & 57. Selective Color & HSL Qualifier",
        subtitle = "HSL Qualified Frame Area: ${"%.1f".format(scopes.hslQualifiedPercent)}%",
      ) {
        ProToggleRow("56. Selective Color Hue Isolation", ext.selectiveColorEnabled) { on ->
          suite.updateColorExt { it.copy(selectiveColorEnabled = on) }
        }
        if (ext.selectiveColorEnabled) {
          ProSliderRow("Target Hue", ext.selectiveHueDeg, 0f..360f, "${ext.selectiveHueDeg.toInt()}°") { v ->
            suite.updateColorExt { it.copy(selectiveHueDeg = v) }
          }
          ProSliderRow("Hue Bandwidth", ext.selectiveHueWidthDeg, 5f..90f, "±${ext.selectiveHueWidthDeg.toInt()}°") { v ->
            suite.updateColorExt { it.copy(selectiveHueWidthDeg = v) }
          }
        }
        ProToggleRow("57. HSL Qualifier Key", ext.hslQualifierEnabled) { on ->
          suite.updateColorExt { it.copy(hslQualifierEnabled = on) }
        }
        if (ext.hslQualifierEnabled) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProActionChip(
              label = if (ext.hslShowMatte) "Matte Preview: ON" else "Show B&W Matte",
              active = ext.hslShowMatte,
              onClick = { suite.updateColorExt { it.copy(hslShowMatte = !it.hslShowMatte) } },
              tag = "nm_hsl_matte_btn",
              modifier = Modifier.weight(1f),
            )
          }
          ProSliderRow("Hue Min", ext.hslMinHueDeg, 0f..360f, "${ext.hslMinHueDeg.toInt()}°") { v ->
            suite.updateColorExt { it.copy(hslMinHueDeg = v) }
          }
          ProSliderRow("Hue Max", ext.hslMaxHueDeg, 0f..360f, "${ext.hslMaxHueDeg.toInt()}°") { v ->
            suite.updateColorExt { it.copy(hslMaxHueDeg = v) }
          }
          ProSliderRow("Min Saturation", ext.hslMinSat, 0f..0.9f, "${(ext.hslMinSat * 100).toInt()}%") { v ->
            suite.updateColorExt { it.copy(hslMinSat = v) }
          }
          ProSliderRow("Min Luma", ext.hslMinLuma, 0f..0.9f, "${(ext.hslMinLuma * 100).toInt()}%") { v ->
            suite.updateColorExt { it.copy(hslMinLuma = v) }
          }
        }
      }

      // 58, 59 & 60. Film Stock Emulation, Film Grain & Broadcast Safe Rec.709
      ProSectionCard(
        title = "58-60. Film Stock, Grain & Broadcast Safe",
        subtitle = "Out-of-Rec.709 telemetry: ${"%.1f".format(scopes.rec709OutOfGamutPercent)}%",
      ) {
        Text("58. Film Stock Emulation", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
        ProChoiceStrip(FilmStockPreset.entries, ext.filmStock, { it.label }) { stock ->
          suite.selectFilmStock(stock)
        }
        ProSliderRow("59. Organic Film Grain", ext.filmGrainIntensity, 0f..0.85f, "${(ext.filmGrainIntensity * 100).toInt()}%") { v ->
          suite.updateColorExt { it.copy(filmGrainIntensity = v) }
        }
        ProToggleRow("60. Broadcast Safe Rec.709 (16-235 Clamp)", ext.broadcastSafeRec709, tag = "nm_rec709_safe_toggle") { on ->
          suite.updateColorExt { it.copy(broadcastSafeRec709 = on) }
        }
        Text(
          text = "Grade: Exp ${"%.2f".format(clip.color.exposure)} · Con ${"%.2f".format(clip.color.contrast)} · Sat ${"%.2f".format(clip.color.saturation)}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }
    }
  }
}
