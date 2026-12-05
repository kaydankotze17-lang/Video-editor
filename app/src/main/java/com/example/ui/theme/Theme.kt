package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val VantaDarkColorScheme = darkColorScheme(
  primary = VantaColors.AccentBlue,
  onPrimary = VantaColors.OledBlack,
  primaryContainer = VantaColors.AccentBlueMuted,
  onPrimaryContainer = VantaColors.SilverPrimary,
  secondary = VantaColors.AudioClipBorder,
  onSecondary = VantaColors.SilverPrimary,
  tertiary = VantaColors.MarkerAmber,
  onTertiary = VantaColors.OledBlack,
  background = VantaColors.OledBlack,
  onBackground = VantaColors.SilverPrimary,
  surface = VantaColors.PanelSurface,
  onSurface = VantaColors.SilverPrimary,
  surfaceVariant = VantaColors.ControlSurface,
  onSurfaceVariant = VantaColors.SilverSecondary,
  outline = VantaColors.HairlineBorder,
  outlineVariant = VantaColors.ActiveBorder,
  error = VantaColors.WarningRed,
  onError = VantaColors.OledBlack,
)

val VantaShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(10.dp),
  large = RoundedCornerShape(14.dp),
  extraLarge = RoundedCornerShape(18.dp),
)

@Composable
fun VantaTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = VantaDarkColorScheme,
    typography = VantaTypography,
    shapes = VantaShapes,
    content = content,
  )
}
