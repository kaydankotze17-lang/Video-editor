package com.example.vanta.core.model

enum class AnimePresetCategory(val label: String) {
  ALL("All (32)"),
  DOMAIN_AURA("Domain / Aura"),
  PHONK_IMPACT("Phonk / Hard Cut"),
  VELOCITY_FLOW("Velocity / Flow"),
  MANGA_RETRO("Manga / 90s VHS"),
  CYBER_GLITCH("Cyber / Glitch"),
  QUALITY_4K("4K / Upscale"),
}

enum class AnimeAuraColor(val label: String, val argbHex: Long) {
  WHITE("Pure White", 0xFFFFFFFF),
  VIOLET("Hollow Purple", 0xFFA855F7),
  CRIMSON("Shrine Crimson", 0xFFEF4444),
  CYAN("Six Eyes Cyan", 0xFF22D3EE),
  GOLD("Solar Gold", 0xFFFACC15),
  EMERALD("Jade Slash", 0xFF34D399),
}

enum class AnimeParticleTheme(val label: String) {
  NONE("Off"),
  SPARKS("Energy Sparks"),
  SAKURA("Sakura Petals"),
  RAIN("Anime Rain"),
  SNOW("Ash / Embers"),
}

enum class AnimeCaptionStyle(val label: String) {
  NONE("Off"),
  SUBTITLE("Classic Sub"),
  MANGA_BOLD("Manga Impact"),
  NEON_GLOW("Neon Title"),
  WATERMARK("Watermark"),
}

enum class AnimeTransitionStyle(val label: String) {
  NONE("None"),
  HYPER_ZOOM("Hyper Zoom"),
  WHIP_SPIN("360° Whip Spin"),
  FLASH_SLAM("Flash Slam"),
  GLITCH_TEAR("Glitch Tear"),
  SHUTTER_SLICE("Manga Slice"),
}

data class AnimeStyleConfig(
  val activePresetId: String? = null,
  val speedLines: Float = 0f,
  val letterboxRatio: Float = 0f,
  val vhsRetro: Float = 0f,
  val mangaInk: Float = 0f,
  val impactInvert: Float = 0f,
  val mirrorEdges: Boolean = true,
  val auraColor: AnimeAuraColor = AnimeAuraColor.VIOLET,
  val auraIntensity: Float = 0f,
  val particleTheme: AnimeParticleTheme = AnimeParticleTheme.NONE,
  val particleDensity: Float = 0.55f,
  val introTransition: AnimeTransitionStyle = AnimeTransitionStyle.NONE,
  val captionText: String = "",
  val captionStyle: AnimeCaptionStyle = AnimeCaptionStyle.NONE,
  val captionPositionY: Float = 0.78f,
  val captionBounce: Boolean = true,
  val beatPulseStrength: Float = 0f,
)
