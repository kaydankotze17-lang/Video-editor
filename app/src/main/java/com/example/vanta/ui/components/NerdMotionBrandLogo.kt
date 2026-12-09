package com.example.vanta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle

enum class LogoSurfaceTone {
  DARK,
  LIGHT,
  TRANSPARENT,
}

enum class LogoColorVariant {
  ACCENT,
  MONOCHROME,
}

/**
 * Compact geometric NM monogram with a precision diagonal motion-blade cut.
 * Works cleanly on dark, light, or transparent backgrounds in monochrome or accent palette.
 */
@Composable
fun NerdMotionMonogramMark(
  modifier: Modifier = Modifier,
  size: Dp = 32.dp,
  surfaceTone: LogoSurfaceTone = LogoSurfaceTone.DARK,
  variant: LogoColorVariant = LogoColorVariant.ACCENT,
) {
  val fgPrimary = when (surfaceTone) {
    LogoSurfaceTone.DARK, LogoSurfaceTone.TRANSPARENT -> VantaColors.SilverPrimary
    LogoSurfaceTone.LIGHT -> Color(0xFF0A0C10)
  }
  val bladeColor = when {
    variant == LogoColorVariant.MONOCHROME -> fgPrimary
    surfaceTone == LogoSurfaceTone.LIGHT -> Color(0xFF2563EB)
    else -> VantaColors.AccentBlue
  }

  Canvas(
    modifier = modifier
      .size(size)
      .semantics { contentDescription = "Nerd Motion NM Monogram" },
  ) {
    val w = this.size.width
    val h = this.size.height
    if (w <= 1f || h <= 1f) return@Canvas

    if (surfaceTone == LogoSurfaceTone.DARK) {
      drawRoundRect(
        color = Color(0xFF090A0D),
        cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
      )
      drawRoundRect(
        color = Color(0xFF262B36),
        cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
        style = Stroke(width = w * 0.032f),
      )
    } else if (surfaceTone == LogoSurfaceTone.LIGHT) {
      drawRoundRect(
        color = Color(0xFFF6F7FA),
        cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
      )
      drawRoundRect(
        color = Color(0xFFD5DAE3),
        cornerRadius = CornerRadius(w * 0.24f, h * 0.24f),
        style = Stroke(width = w * 0.032f),
      )
    }

    val strokeW = (w * 0.115f).coerceAtLeast(1.8f)

    // Geometric "N" left half
    val nPath = Path().apply {
      moveTo(w * 0.18f, h * 0.72f)
      lineTo(w * 0.18f, h * 0.29f)
      lineTo(w * 0.43f, h * 0.67f)
      lineTo(w * 0.43f, h * 0.29f)
    }
    drawPath(
      path = nPath,
      color = fgPrimary,
      style = Stroke(width = strokeW, cap = StrokeCap.Square, join = StrokeJoin.Miter),
    )

    // Geometric "M" right half
    val mPath = Path().apply {
      moveTo(w * 0.56f, h * 0.71f)
      lineTo(w * 0.56f, h * 0.30f)
      lineTo(w * 0.69f, h * 0.51f)
      lineTo(w * 0.82f, h * 0.30f)
      lineTo(w * 0.82f, h * 0.72f)
    }
    drawPath(
      path = mPath,
      color = fgPrimary,
      style = Stroke(width = strokeW, cap = StrokeCap.Square, join = StrokeJoin.Miter),
    )

    // Precision diagonal motion blade slicing across the monogram seam
    val bladePath = Path().apply {
      moveTo(w * 0.34f, h * 0.82f)
      lineTo(w * 0.66f, h * 0.18f)
      lineTo(w * 0.72f, h * 0.18f)
      lineTo(w * 0.40f, h * 0.82f)
      close()
    }
    drawPath(
      path = bladePath,
      color = bladeColor,
      style = Fill,
    )

    // Subtle keyframe diamond spark at blade apex
    val spark = Path().apply {
      val cx = w * 0.73f
      val cy = h * 0.19f
      val r = w * 0.042f
      moveTo(cx, cy - r)
      lineTo(cx + r, cy)
      lineTo(cx, cy + r)
      lineTo(cx - r, cy)
      close()
    }
    drawPath(path = spark, color = bladeColor)
  }
}

/**
 * Compact rounded badge container for Home bar & Splash Screen.
 */
@Composable
fun NerdMotionAppBadge(
  modifier: Modifier = Modifier,
  size: Dp = 32.dp,
  cornerRadius: Dp = 9.dp,
  variant: LogoColorVariant = LogoColorVariant.ACCENT,
  borderGlowColor: Color = VantaColors.ActiveBorder,
) {
  Box(
    modifier = modifier
      .size(size)
      .clip(RoundedCornerShape(cornerRadius))
      .background(
        Brush.linearGradient(
          listOf(VantaColors.PanelHeader, VantaColors.ControlSurface),
        ),
      )
      .border(1.dp, borderGlowColor, RoundedCornerShape(cornerRadius)),
    contentAlignment = Alignment.Center,
  ) {
    NerdMotionMonogramMark(
      size = size * 0.86f,
      surfaceTone = LogoSurfaceTone.TRANSPARENT,
      variant = variant,
    )
  }
}

/**
 * Full Nerd Motion horizontal wordmark lockup (`NM` mark + `NERD MOTION`).
 */
@Composable
fun NerdMotionLogoLockup(
  modifier: Modifier = Modifier,
  markSize: Dp = 30.dp,
  wordmarkFontSize: TextUnit = 16.sp,
  subtitle: String? = null,
  surfaceTone: LogoSurfaceTone = LogoSurfaceTone.DARK,
  variant: LogoColorVariant = LogoColorVariant.ACCENT,
) {
  val textColor = when (surfaceTone) {
    LogoSurfaceTone.DARK, LogoSurfaceTone.TRANSPARENT -> VantaColors.SilverPrimary
    LogoSurfaceTone.LIGHT -> Color(0xFF0A0C10)
  }
  val subColor = when (surfaceTone) {
    LogoSurfaceTone.DARK, LogoSurfaceTone.TRANSPARENT -> VantaColors.SilverMuted
    LogoSurfaceTone.LIGHT -> Color(0xFF475569)
  }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    NerdMotionMonogramMark(
      size = markSize,
      surfaceTone = surfaceTone,
      variant = variant,
    )
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = "NERD MOTION",
        style = MaterialTheme.typography.titleLarge.copy(
          fontSize = wordmarkFontSize,
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.6.sp,
        ),
        color = textColor,
      )
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = VantaMonoSmallStyle,
          color = subColor,
        )
      }
    }
  }
}
