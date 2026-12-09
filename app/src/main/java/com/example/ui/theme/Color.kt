package com.example.ui.theme

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

enum class AppThemeMode(val label: String) {
  DARK("Dark"),
  LIGHT("Light"),
  SYSTEM("Follow System"),
}

data class NerdMotionPalette(
  val AppBackground: Color,
  val StudioCanvas: Color,
  val PanelSurface: Color,
  val PanelHeader: Color,
  val ControlSurface: Color,
  val ControlSurfaceHover: Color,
  val DeepInk: Color,
  val MonitorBackdrop: Color,
  val AudioLaneCanvas: Color,
  val HairlineBorder: Color,
  val ActiveBorder: Color,
  val SubtleSheen: Color,
  val SilverPrimary: Color,
  val SilverSecondary: Color,
  val SilverMuted: Color,
  val AccentBlue: Color,
  val AccentBlueMuted: Color,
  val CyanAccent: Color,
  val CyanTintSurface: Color,
  val OnCyanAccent: Color,
  val AudioWaveCyan: Color,
  val TextLaneSurface: Color,
  val PlayheadNeedle: Color,
  val VideoClipFill: Color,
  val VideoClipBorder: Color,
  val ImageClipFill: Color,
  val ImageClipBorder: Color,
  val AudioClipFill: Color,
  val AudioClipBorder: Color,
  val MarkerAmber: Color,
  val KeyframeDiamond: Color,
  val SavedGreen: Color,
  val UnsavedAmber: Color,
  val WarningRed: Color,
  val NodeMotion: Color,
  val NodeAnimation: Color,
  val NodeFx: Color,
  val NodeComposite: Color,
  val NodeProcedural: Color,
  val NodeRouting: Color,
  val ToolRose: Color,
)

val DarkNerdMotionPalette = NerdMotionPalette(
  // Charcoal and layered dark-grey studio surfaces (never pure pitch black everywhere)
  AppBackground = Color(0xFF111317),
  StudioCanvas = Color(0xFF16191F),
  PanelSurface = Color(0xFF1D2129),
  PanelHeader = Color(0xFF242933),
  ControlSurface = Color(0xFF2C323E),
  ControlSurfaceHover = Color(0xFF353D4C),
  DeepInk = Color(0xFF0A0D12),
  MonitorBackdrop = Color(0xFF0A0C0F),
  AudioLaneCanvas = Color(0xFF14181F),
  HairlineBorder = Color(0xFF2F3645),
  ActiveBorder = Color(0xFF4C576D),
  SubtleSheen = Color(0x14FFFFFF),
  SilverPrimary = Color(0xFFF3F6FC),
  SilverSecondary = Color(0xFFC2CBD9),
  SilverMuted = Color(0xFF8893A8),
  AccentBlue = Color(0xFF00DCE8),
  AccentBlueMuted = Color(0xFF13333C),
  CyanAccent = Color(0xFF00E5F0),
  CyanTintSurface = Color(0xFF16333B),
  OnCyanAccent = Color(0xFF06161A),
  AudioWaveCyan = Color(0xFF06899D),
  TextLaneSurface = Color(0xFF1B1F27),
  PlayheadNeedle = Color(0xFFF43F5E),
  VideoClipFill = Color(0xFF1B2738),
  VideoClipBorder = Color(0xFF4B84CE),
  ImageClipFill = Color(0xFF282140),
  ImageClipBorder = Color(0xFF947BD4),
  AudioClipFill = Color(0xFF077D90),
  AudioClipBorder = Color(0xFF00DCE8),
  MarkerAmber = Color(0xFFF59E0B),
  KeyframeDiamond = Color(0xFFFBBF24),
  SavedGreen = Color(0xFF2AD198),
  UnsavedAmber = Color(0xFFFBBF24),
  WarningRed = Color(0xFFFB7185),
  NodeMotion = Color(0xFF00DCE8),
  NodeAnimation = Color(0xFFF59E0B),
  NodeFx = Color(0xFFA78BFA),
  NodeComposite = Color(0xFFE2E8F0),
  NodeProcedural = Color(0xFF2DD4BF),
  NodeRouting = Color(0xFF94A3B8),
  ToolRose = Color(0xFFFB7185),
)

val LightNerdMotionPalette = NerdMotionPalette(
  // Clean crisp white backgrounds + soft cool-grey panels + pastel sky-cyan primary action tiles
  AppBackground = Color(0xFFFFFFFF),
  StudioCanvas = Color(0xFFF6F8FA),
  PanelSurface = Color(0xFFF2F4F8),
  PanelHeader = Color(0xFFE8ECF2),
  ControlSurface = Color(0xFFE1E6EF),
  ControlSurfaceHover = Color(0xFFD3DCE8),
  DeepInk = Color(0xFFFFFFFF),
  MonitorBackdrop = Color(0xFF11141B),
  AudioLaneCanvas = Color(0xFFEEF2F7),
  HairlineBorder = Color(0xFFD9E0EA),
  ActiveBorder = Color(0xFF98A6BA),
  SubtleSheen = Color(0x140F172A),
  SilverPrimary = Color(0xFF0F172A),
  SilverSecondary = Color(0xFF334155),
  SilverMuted = Color(0xFF64748B),
  AccentBlue = Color(0xFF0099AA),
  AccentBlueMuted = Color(0xFFD4F3FF),
  CyanAccent = Color(0xFF00D6E4),
  CyanTintSurface = Color(0xFFD2F3FF),
  OnCyanAccent = Color(0xFF06161A),
  AudioWaveCyan = Color(0xFF0891B2),
  TextLaneSurface = Color(0xFFEDF1F6),
  PlayheadNeedle = Color(0xFFE11D48),
  VideoClipFill = Color(0xFFDCEAFE),
  VideoClipBorder = Color(0xFF2563EB),
  ImageClipFill = Color(0xFFEDE9FE),
  ImageClipBorder = Color(0xFF7C3AED),
  AudioClipFill = Color(0xFFCFFAFE),
  AudioClipBorder = Color(0xFF0891B2),
  MarkerAmber = Color(0xFFD97706),
  KeyframeDiamond = Color(0xFFD97706),
  SavedGreen = Color(0xFF059669),
  UnsavedAmber = Color(0xFFD97706),
  WarningRed = Color(0xFFDC2626),
  NodeMotion = Color(0xFF0284C7),
  NodeAnimation = Color(0xFFD97706),
  NodeFx = Color(0xFF7C3AED),
  NodeComposite = Color(0xFF334155),
  NodeProcedural = Color(0xFF0D9488),
  NodeRouting = Color(0xFF64748B),
  ToolRose = Color(0xFFE11D48),
)

internal val activeNerdMotionPaletteState = mutableStateOf(DarkNerdMotionPalette)

typealias NerdMotionColors = VantaColors

object VantaColors {
  val AppBackground: Color get() = activeNerdMotionPaletteState.value.AppBackground
  val StudioCanvas: Color get() = activeNerdMotionPaletteState.value.StudioCanvas
  val PanelSurface: Color get() = activeNerdMotionPaletteState.value.PanelSurface
  val PanelHeader: Color get() = activeNerdMotionPaletteState.value.PanelHeader
  val ControlSurface: Color get() = activeNerdMotionPaletteState.value.ControlSurface
  val ControlSurfaceHover: Color get() = activeNerdMotionPaletteState.value.ControlSurfaceHover

  val DeepInk: Color get() = activeNerdMotionPaletteState.value.DeepInk
  val MonitorBackdrop: Color get() = activeNerdMotionPaletteState.value.MonitorBackdrop
  val AudioLaneCanvas: Color get() = activeNerdMotionPaletteState.value.AudioLaneCanvas

  val HairlineBorder: Color get() = activeNerdMotionPaletteState.value.HairlineBorder
  val ActiveBorder: Color get() = activeNerdMotionPaletteState.value.ActiveBorder
  val SubtleSheen: Color get() = activeNerdMotionPaletteState.value.SubtleSheen

  val SilverPrimary: Color get() = activeNerdMotionPaletteState.value.SilverPrimary
  val SilverSecondary: Color get() = activeNerdMotionPaletteState.value.SilverSecondary
  val SilverMuted: Color get() = activeNerdMotionPaletteState.value.SilverMuted

  val AccentBlue: Color get() = activeNerdMotionPaletteState.value.AccentBlue
  val AccentBlueMuted: Color get() = activeNerdMotionPaletteState.value.AccentBlueMuted
  val CyanAccent: Color get() = activeNerdMotionPaletteState.value.CyanAccent
  val CyanTintSurface: Color get() = activeNerdMotionPaletteState.value.CyanTintSurface
  val OnCyanAccent: Color get() = activeNerdMotionPaletteState.value.OnCyanAccent
  val AudioWaveCyan: Color get() = activeNerdMotionPaletteState.value.AudioWaveCyan
  val TextLaneSurface: Color get() = activeNerdMotionPaletteState.value.TextLaneSurface
  val PlayheadNeedle: Color get() = activeNerdMotionPaletteState.value.PlayheadNeedle
  val VideoClipFill: Color get() = activeNerdMotionPaletteState.value.VideoClipFill
  val VideoClipBorder: Color get() = activeNerdMotionPaletteState.value.VideoClipBorder
  val ImageClipFill: Color get() = activeNerdMotionPaletteState.value.ImageClipFill
  val ImageClipBorder: Color get() = activeNerdMotionPaletteState.value.ImageClipBorder
  val AudioClipFill: Color get() = activeNerdMotionPaletteState.value.AudioClipFill
  val AudioClipBorder: Color get() = activeNerdMotionPaletteState.value.AudioClipBorder
  val MarkerAmber: Color get() = activeNerdMotionPaletteState.value.MarkerAmber
  val KeyframeDiamond: Color get() = activeNerdMotionPaletteState.value.KeyframeDiamond
  val SavedGreen: Color get() = activeNerdMotionPaletteState.value.SavedGreen
  val UnsavedAmber: Color get() = activeNerdMotionPaletteState.value.UnsavedAmber
  val WarningRed: Color get() = activeNerdMotionPaletteState.value.WarningRed

  val NodeMotion: Color get() = activeNerdMotionPaletteState.value.NodeMotion
  val NodeAnimation: Color get() = activeNerdMotionPaletteState.value.NodeAnimation
  val NodeFx: Color get() = activeNerdMotionPaletteState.value.NodeFx
  val NodeComposite: Color get() = activeNerdMotionPaletteState.value.NodeComposite
  val NodeProcedural: Color get() = activeNerdMotionPaletteState.value.NodeProcedural
  val NodeRouting: Color get() = activeNerdMotionPaletteState.value.NodeRouting
  val ToolRose: Color get() = activeNerdMotionPaletteState.value.ToolRose
}
