package com.example.ui.theme

import androidx.compose.ui.graphics.Color

typealias NerdMotionColors = VantaColors

object VantaColors {
  // Nerd Motion Dark OLED-first studio palette: pure OLED black + precision obsidian/graphite + brushed silver
  val AppBackground = Color(0xFF000000)
  val StudioCanvas = Color(0xFF090A0D)
  val PanelSurface = Color(0xFF111318)
  val PanelHeader = Color(0xFF181B22)
  val ControlSurface = Color(0xFF21252F)
  val ControlSurfaceHover = Color(0xFF2B303E)

  // Deep ink for high-contrast text/icons on bright pills, and true monitor frame backdrop
  val DeepInk = Color(0xFF050608)
  val MonitorBackdrop = Color(0xFF000000)
  val AudioLaneCanvas = Color(0xFF0C0E13)

  // Precision graphite hairlines & specular highlights
  val HairlineBorder = Color(0xFF262B36)
  val ActiveBorder = Color(0xFF444D62)
  val SubtleSheen = Color(0x14FFFFFF)

  // Platinum & brushed silver typography hierarchy
  val SilverPrimary = Color(0xFFF5F7FA)
  val SilverSecondary = Color(0xFFB6BFCE)
  val SilverMuted = Color(0xFF758096)

  // Restrained Nerd Motion accents (Precision Cobalt + Tungsten Amber + Emerald Scope + Tally Rose)
  val AccentBlue = Color(0xFF5B9EFF)
  val AccentBlueMuted = Color(0xFF16253D)
  val PlayheadNeedle = Color(0xFFF43F5E)
  val VideoClipFill = Color(0xFF141E30)
  val VideoClipBorder = Color(0xFF548AD6)
  val ImageClipFill = Color(0xFF1F1933)
  val ImageClipBorder = Color(0xFF947BD4)
  val AudioClipFill = Color(0xFF0F2522)
  val AudioClipBorder = Color(0xFF2EC0A9)
  val MarkerAmber = Color(0xFFF59E0B)
  val KeyframeDiamond = Color(0xFFFBBF24)
  val SavedGreen = Color(0xFF2AD198)
  val UnsavedAmber = Color(0xFFFBBF24)
  val WarningRed = Color(0xFFFB7185)

  // Node Motion Studio category accents
  val NodeMotion = Color(0xFF5B9EFF)
  val NodeAnimation = Color(0xFFF59E0B)
  val NodeFx = Color(0xFFA78BFA)
  val NodeComposite = Color(0xFFE2E8F0)
  val NodeProcedural = Color(0xFF2DD4BF)
  val NodeRouting = Color(0xFF94A3B8)
  val ToolRose = Color(0xFFFB7185)
}
