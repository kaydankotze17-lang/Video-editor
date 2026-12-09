package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private fun paletteToColorScheme(
  palette: NerdMotionPalette,
  isDark: Boolean,
): ColorScheme {
  return if (isDark) {
    darkColorScheme(
      primary = palette.AccentBlue,
      onPrimary = palette.DeepInk,
      primaryContainer = palette.AccentBlueMuted,
      onPrimaryContainer = palette.SilverPrimary,
      secondary = palette.AudioClipBorder,
      onSecondary = palette.DeepInk,
      tertiary = palette.MarkerAmber,
      onTertiary = palette.DeepInk,
      background = palette.AppBackground,
      onBackground = palette.SilverPrimary,
      surface = palette.PanelSurface,
      onSurface = palette.SilverPrimary,
      surfaceVariant = palette.ControlSurface,
      onSurfaceVariant = palette.SilverSecondary,
      outline = palette.HairlineBorder,
      outlineVariant = palette.ActiveBorder,
      error = palette.WarningRed,
      onError = palette.DeepInk,
    )
  } else {
    lightColorScheme(
      primary = palette.AccentBlue,
      onPrimary = palette.DeepInk,
      primaryContainer = palette.AccentBlueMuted,
      onPrimaryContainer = palette.SilverPrimary,
      secondary = palette.AudioClipBorder,
      onSecondary = palette.DeepInk,
      tertiary = palette.MarkerAmber,
      onTertiary = palette.DeepInk,
      background = palette.AppBackground,
      onBackground = palette.SilverPrimary,
      surface = palette.PanelSurface,
      onSurface = palette.SilverPrimary,
      surfaceVariant = palette.ControlSurface,
      onSurfaceVariant = palette.SilverSecondary,
      outline = palette.HairlineBorder,
      outlineVariant = palette.ActiveBorder,
      error = palette.WarningRed,
      onError = palette.DeepInk,
    )
  }
}

val VantaShapes = Shapes(
  extraSmall = RoundedCornerShape(6.dp),
  small = RoundedCornerShape(8.dp),
  medium = RoundedCornerShape(10.dp),
  large = RoundedCornerShape(14.dp),
  extraLarge = RoundedCornerShape(18.dp),
)

@Composable
fun VantaTheme(
  themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  val isDark = when (themeMode) {
    AppThemeMode.DARK -> true
    AppThemeMode.LIGHT -> false
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  }
  val palette = if (isDark) DarkNerdMotionPalette else LightNerdMotionPalette
  if (activeNerdMotionPaletteState.value != palette) {
    activeNerdMotionPaletteState.value = palette
  }

  MaterialTheme(
    colorScheme = paletteToColorScheme(palette, isDark),
    typography = VantaTypography,
    shapes = VantaShapes,
    content = content,
  )
}

@Composable
fun NerdMotionTheme(
  themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  content: @Composable () -> Unit,
) {
  VantaTheme(themeMode = themeMode, content = content)
}
