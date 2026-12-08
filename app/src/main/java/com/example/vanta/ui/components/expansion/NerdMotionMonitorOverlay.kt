package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VantaColors
import com.example.vanta.core.model.ColorScopeMode
import com.example.vanta.core.model.SubtitlePresetStyle
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.engine.fx.VisualCompositionEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Live Program Monitor overlay for Nerd Motion Visual Composition (11..20),
 * Anime Studio Extended (21..30), Kinetic Typography (31..40), Physics Particles/Shards (41..50),
 * Film Grain & False Color Scope Mode (51..60).
 */
@Composable
fun NerdMotionMonitorOverlay(
  clip: TimelineClip,
  liveTickState: State<Long>,
  applyFx: Boolean,
  modifier: Modifier = Modifier,
) {
  if (!applyFx) return
  val tick = liveTickState.value
  val eval = VisualCompositionEngine.evaluateFrame(clip, tick)
  val vc = clip.visualComp
  val ax = clip.animeExt
  val typ = eval.typography
  val phys = eval.physics
  val ce = clip.colorExt

  val hasAnyOverlay = vc.ssrEnabled || vc.volumetricFogEnabled || vc.godRaysEnabled ||
    vc.anamorphicFlareEnabled || vc.lensFlareEnabled || vc.chromaticLightingEnabled ||
    vc.shadowCastingEnabled || vc.reflectionMapEnabled ||
    ax.characterOutlineEnabled || ax.spotlightEnabled || ax.eyeHighlightEnabled ||
    ax.hairHighlightEnabled || ax.mangaPanelModeEnabled || ax.animeSpeedBlurEnabled ||
    ax.edgeGlowEnabled || phys.clothWaveY.isNotEmpty() || phys.particles.isNotEmpty() ||
    phys.shards.isNotEmpty() || ce.filmGrainIntensity > 0.02f ||
    ce.scopeMode == ColorScopeMode.FALSE_COLOR ||
    (ce.hslQualifierEnabled && ce.hslShowMatte) || clip.typography.enabled

  if (!hasAnyOverlay) return

  Box(modifier = modifier.fillMaxSize()) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w <= 1f || h <= 1f) return@Canvas

      // 11. Screen Space Reflections sweep
      if (vc.ssrEnabled) {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.04f), Color(0xFF93C5FD).copy(alpha = (vc.ssrIntensity * 0.28f).coerceIn(0f, 0.45f))),
            startY = h * 0.55f,
            endY = h,
          ),
        )
      }

      // 12. Volumetric Depth Fog
      if (vc.volumetricFogEnabled) {
        val fogCol = Color(vc.fogColorArgb)
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, fogCol.copy(alpha = (vc.fogDensity * 0.42f).coerceIn(0f, 0.6f))),
            startY = h * 0.15f,
            endY = h,
          ),
        )
      }

      // 13. God Rays
      if (vc.godRaysEnabled) {
        val ox = w * vc.godRayOriginX
        val oy = h * vc.godRayOriginY
        for (i in 0 until 5) {
          val spread = (i - 2) * 0.16f
          val rayPath = Path().apply {
            moveTo(ox, oy)
            lineTo(ox + w * (spread - 0.12f), h * 1.1f)
            lineTo(ox + w * (spread + 0.12f), h * 1.1f)
            close()
          }
          drawPath(rayPath, Color(0xFFFDE68A).copy(alpha = (vc.godRayIntensity * 0.11f).coerceIn(0f, 0.25f)))
        }
      }

      // 14 & 15. Anamorphic & Lens Flares
      if (vc.anamorphicFlareEnabled) {
        drawRect(
          brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, Color(0xFF38BDF8).copy(alpha = (vc.anamorphicIntensity * 0.45f).coerceIn(0f, 0.6f)), Color.Transparent),
          ),
          topLeft = Offset(0f, h * 0.48f),
          size = Size(w, 6.dp.toPx()),
        )
      }
      if (vc.lensFlareEnabled) {
        val c1 = Offset(w * 0.72f, h * 0.26f)
        val c2 = Offset(w * 0.36f, h * 0.62f)
        drawCircle(Color(0xFFFEF08A).copy(alpha = vc.lensFlareIntensity * 0.22f), radius = w * 0.08f, center = c1)
        drawCircle(Color(0xFF60A5FA).copy(alpha = vc.lensFlareIntensity * 0.18f), radius = w * 0.05f, center = c2, style = Stroke(2.dp.toPx()))
      }

      // 17. Chromatic Lighting fringe
      if (vc.chromaticLightingEnabled) {
        val alpha = (vc.chromaticLightIntensity * 0.35f).coerceIn(0f, 0.45f)
        drawRect(Color(0xFFEF4444).copy(alpha = alpha), topLeft = Offset.Zero, size = Size(4.dp.toPx(), h))
        drawRect(Color(0xFF38BDF8).copy(alpha = alpha), topLeft = Offset(w - 4.dp.toPx(), 0f), size = Size(4.dp.toPx(), h))
      }

      // 18 & 19. Dynamic Shadow & Metallic Reflection Map
      if (vc.shadowCastingEnabled) {
        drawRect(Color.Black.copy(alpha = (vc.shadowOpacity * 0.32f).coerceIn(0f, 0.5f)), Offset(0f, h - 10.dp.toPx()), Size(w, 10.dp.toPx()))
      }
      if (vc.reflectionMapEnabled) {
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = vc.reflectionMapAmount * 0.2f), Color.Transparent),
            start = Offset(0f, 0f),
            end = Offset(w, h),
          ),
        )
      }

      // 21, 23, 24, 25, 27, 28, 29. Anime Studio Extended Overlays
      if (ax.spotlightEnabled) {
        val cx = w * ax.spotlightCenterX
        val cy = h * ax.spotlightCenterY
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
            center = Offset(cx, cy),
            radius = (minOf(w, h) * ax.spotlightRadius.coerceIn(0.2f, 0.7f)).coerceAtLeast(1f),
          ),
        )
      }
      if (ax.eyeHighlightEnabled) {
        drawCircle(Color.White.copy(alpha = ax.eyeSparkleIntensity * 0.85f), radius = 3.5.dp.toPx(), center = Offset(w * 0.44f, h * 0.42f))
        drawCircle(Color.White.copy(alpha = ax.eyeSparkleIntensity * 0.85f), radius = 3.5.dp.toPx(), center = Offset(w * 0.56f, h * 0.42f))
      }
      if (ax.hairHighlightEnabled) {
        drawArc(
          color = Color.White.copy(alpha = 0.28f),
          startAngle = 200f + ax.hairSheenAngleDeg,
          sweepAngle = 140f,
          useCenter = false,
          topLeft = Offset(w * 0.35f, h * 0.22f),
          size = Size(w * 0.3f, h * 0.14f),
          style = Stroke(width = 3.dp.toPx()),
        )
      }
      if (ax.mangaPanelModeEnabled) {
        val cols = ax.mangaPanelColumns.coerceIn(2, 4)
        for (c in 1 until cols) {
          val x = w * (c.toFloat() / cols.toFloat())
          drawLine(Color.Black, Offset(x, 0f), Offset(x, h), strokeWidth = 4.dp.toPx())
          drawLine(Color.White, Offset(x, 0f), Offset(x, h), strokeWidth = 1.dp.toPx())
        }
        drawRect(Color.Black, style = Stroke(width = 6.dp.toPx()))
      }
      if (ax.animeSpeedBlurEnabled) {
        val cx = w * 0.5f
        val cy = h * 0.5f
        for (i in 0 until 16) {
          val ang = (i.toFloat() / 16f) * 2f * PI.toFloat()
          drawLine(
            color = Color.White.copy(alpha = ax.speedBlurStrength * 0.24f),
            start = Offset(cx + cos(ang) * w * 0.26f, cy + sin(ang) * h * 0.26f),
            end = Offset(cx + cos(ang) * w * 0.54f, cy + sin(ang) * h * 0.54f),
            strokeWidth = 1.6.dp.toPx(),
          )
        }
      }
      if (ax.characterOutlineEnabled) {
        drawRect(Color(ax.outlineColorArgb), style = Stroke(width = ax.outlineThicknessPx.dp.toPx()))
      }
      if (ax.edgeGlowEnabled) {
        drawRect(Color(ax.edgeGlowColorArgb).copy(alpha = 0.72f), style = Stroke(width = 3.5.dp.toPx()))
      }

      // 42, 45, 49. Cloth wave, Particle Collisions, Fracture Shards
      if (phys.clothWaveY.isNotEmpty()) {
        val p = Path()
        phys.clothWaveY.forEachIndexed { idx, dy ->
          val px = (idx.toFloat() / (phys.clothWaveY.size - 1).coerceAtLeast(1)) * w
          val py = h * (0.22f + dy)
          if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        drawPath(p, color = VantaColors.AccentBlue.copy(alpha = 0.6f), style = Stroke(2.dp.toPx()))
      }
      phys.particles.forEach { (nx, ny) ->
        drawCircle(color = VantaColors.MarkerAmber.copy(alpha = 0.85f), radius = 3.dp.toPx(), center = Offset(nx * w, ny * h))
      }
      phys.shards.forEachIndexed { idx, (dx, dy, _) ->
        val sx = w * (0.5f + dx)
        val sy = h * (0.5f + dy)
        drawRect(Color.White.copy(alpha = 0.28f), topLeft = Offset(sx - 6f, sy - 6f), size = Size(12f + (idx % 3) * 4f, 10f))
      }

      // 51, 57 & 59. False Color IRE tint, HSL Qualifier B&W Matte & Silver-halide Film Grain speckles
      if (ce.scopeMode == ColorScopeMode.FALSE_COLOR) {
        drawRect(
          brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF2563EB).copy(alpha = 0.16f), Color(0xFF16A34A).copy(alpha = 0.16f), Color(0xFFEF4444).copy(alpha = 0.16f)),
          ),
        )
      }
      if (ce.hslQualifierEnabled && ce.hslShowMatte) {
        val hueCenter = ((ce.hslMinHueDeg + ce.hslMaxHueDeg) * 0.5f) / 360f
        drawRect(Color.Black.copy(alpha = 0.48f))
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.65f), Color.Transparent),
            center = Offset(w * (0.25f + hueCenter * 0.5f), h * (1f - ce.hslMinLuma).coerceIn(0.25f, 0.75f)),
            radius = (minOf(w, h) * 0.42f).coerceAtLeast(1f),
          ),
        )
      }
      if (ce.filmGrainIntensity > 0.02f) {
        val seed = ((tick / 40_000L) % 97L).toInt()
        for (g in 0 until 45) {
          val gx = (((g * 73 + seed * 31) % 100) / 100f) * w
          val gy = (((g * 47 + seed * 19) % 100) / 100f) * h
          drawCircle(Color.White.copy(alpha = (ce.filmGrainIntensity * 0.28f).coerceIn(0f, 0.35f)), radius = ce.filmGrainSize, center = Offset(gx, gy))
        }
      }
    }

    if (ce.scopeMode == ColorScopeMode.FALSE_COLOR) {
      Row(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(8.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xCC0D0E12))
          .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(6.dp))
          .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text("<7 IRE", fontSize = 9.sp, color = Color(0xFFA78BFA), fontWeight = FontWeight.Bold)
        Text("50 Skin", fontSize = 9.sp, color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold)
        Text(">94 Clip", fontSize = 9.sp, color = Color(0xFFF87171), fontWeight = FontWeight.Bold)
      }
    } else if (ce.hslQualifierEnabled && ce.hslShowMatte) {
      Text(
        text = "HSL MATTE ${ce.hslMinHueDeg.toInt()}°–${ce.hslMaxHueDeg.toInt()}°",
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(8.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color(0xCC0D0E12))
          .padding(horizontal = 7.dp, vertical = 3.dp),
      )
    }

    // 31..40. Kinetic Typography & Karaoke Word-Highlight Overlay
    if (clip.typography.enabled && typ.displayText.isNotBlank()) {
      val bgCol = when (clip.typography.stylePreset) {
        SubtitlePresetStyle.NEON_PHONK -> Color(0xCC090A0D)
        SubtitlePresetStyle.ANIME_SUB -> Color(0x99000000)
        SubtitlePresetStyle.VHS_CAPTION -> Color(0xB314161D)
        SubtitlePresetStyle.CLEAN_CINEMA -> Color(0x88000000)
      }
      val baseCol = when (clip.typography.stylePreset) {
        SubtitlePresetStyle.NEON_PHONK -> Color(0xFF38BDF8)
        SubtitlePresetStyle.ANIME_SUB -> Color(0xFFFACC15)
        SubtitlePresetStyle.VHS_CAPTION -> Color(0xFFFDE68A)
        SubtitlePresetStyle.CLEAN_CINEMA -> Color.White
      }

      Row(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = if (clip.typography.collisionAvoidanceEnabled) 22.dp else 8.dp, start = 12.dp, end = 12.dp)
          .graphicsLayer {
            scaleX = typ.scale
            scaleY = typ.scale
            rotationX = typ.pitchDeg
            rotationY = typ.yawDeg
          }
          .clip(RoundedCornerShape(8.dp))
          .background(bgCol)
          .border(1.dp, baseCol.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        val words = if (typ.words.isNotEmpty()) typ.words else listOf(typ.displayText)
        words.forEachIndexed { idx, word ->
          val isActive = idx == typ.highlightedWordIndex
          val letterY = typ.letterOffsetsY.getOrElse(idx) { 0f }
          Text(
            text = word,
            fontSize = if (isActive) 15.sp else 13.sp,
            letterSpacing = typ.trackingPx.sp * 0.25f,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (isActive) VantaColors.MarkerAmber else baseCol,
            modifier = Modifier.offset { IntOffset(0, letterY.roundToInt()) },
          )
        }
      }
    }
  }
}
