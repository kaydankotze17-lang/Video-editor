package com.example.vanta.engine.fx

import com.example.vanta.core.model.BlendMode

enum class OverlayLibraryCategory(val label: String) {
  SMOKE("Smoke"),
  FIRE("Fire"),
  SPARKS("Sparks"),
  LIGHTNING("Lightning"),
  DUST("Dust"),
  PARTICLES("Particles"),
  ENERGY_AURAS("Energy Auras"),
  LENS_FLARES("Lens Flares"),
  LIGHT_LEAKS("Light Leaks"),
  GLITCHES("Glitches"),
  RAIN("Rain"),
  SNOW("Snow"),
  FILM_GRAIN("Film Grain"),
  ANIME_EFFECTS("Anime Effects"),
}

data class OverlayPresetDefinition(
  val id: String,
  val name: String,
  val category: OverlayLibraryCategory,
  val description: String,
  val defaultBlend: BlendMode,
  val defaultTintArgb: Long,
  val defaultDurationSec: Double = 4.0,
  val tags: List<String> = emptyList(),
)

/**
 * Searchable Animated Overlay Library across all 14 visual overlay categories.
 * Selecting an overlay instantiates a real editable overlay clip on an overlay track,
 * supporting Transform, Speed, Blend Mode, Masking, Keyframes, and Export rendering.
 */
object VantaOverlayLibraryCatalog {

  val presets: List<OverlayPresetDefinition> = listOf(
    OverlayPresetDefinition("ov_smoke_plume", "Atmospheric Smoke Plume", OverlayLibraryCategory.SMOKE, "Soft rising theatrical smoke wisps", BlendMode.SCREEN, 0xFFD6E0EBL, 5.0, listOf("mist", "fog", "haze")),
    OverlayPresetDefinition("ov_smoke_ground", "Ground Fog Roll", OverlayLibraryCategory.SMOKE, "Low drifting volumetric mist layer", BlendMode.SCREEN, 0xFFAABBD1L, 6.0, listOf("atmosphere", "ambient")),
    OverlayPresetDefinition("ov_fire_flame", "Blaze Ember Flames", OverlayLibraryCategory.FIRE, "Rising bright heat flames & ash glow", BlendMode.ADD, 0xFFFF7A18L, 4.0, listOf("flame", "burn", "anime")),
    OverlayPresetDefinition("ov_fire_cinders", "Crimson Cinder Drift", OverlayLibraryCategory.FIRE, "Glowing orange cinders sweeping upward", BlendMode.ADD, 0xFFFB5607L, 5.0, listOf("embers", "sakuga")),
    OverlayPresetDefinition("ov_sparks_shower", "Welding Sparks Shower", OverlayLibraryCategory.SPARKS, "Crisp diagonal hot metallic sparks", BlendMode.ADD, 0xFFFACC15L, 3.5, listOf("clash", "sword", "impact")),
    OverlayPresetDefinition("ov_sparks_electric", "Arc Sparks Spray", OverlayLibraryCategory.SPARKS, "Fast snapping burst spark streaks", BlendMode.ADD, 0xFF38BDF8L, 3.0, listOf("energy", "velocity")),
    OverlayPresetDefinition("ov_lightning_strike", "Plasma Lightning Bolts", OverlayLibraryCategory.LIGHTNING, "Branching electric arc bolts", BlendMode.ADD, 0xFF60A5FAL, 2.5, listOf("thunder", "storm", "shock")),
    OverlayPresetDefinition("ov_lightning_aura", "Super Saiyan Static", OverlayLibraryCategory.LIGHTNING, "Framing crackling energy arcs", BlendMode.ADD, 0xFF93C5FDL, 4.0, listOf("anime", "power", "aura")),
    OverlayPresetDefinition("ov_dust_motes", "Cinema Floating Dust", OverlayLibraryCategory.DUST, "Suspended sunlit floating micro motes", BlendMode.SCREEN, 0xFFFEF3C7L, 6.0, listOf("bokeh", "film")),
    OverlayPresetDefinition("ov_particles_orb", "Luminous Bokeh Orbs", OverlayLibraryCategory.PARTICLES, "Soft out-of-focus drifting orbs", BlendMode.ADD, 0xFF7DD3FCL, 5.0, listOf("dreamy", "particles")),
    OverlayPresetDefinition("ov_particles_sakura", "Anime Petal Drift", OverlayLibraryCategory.PARTICLES, "Flowing sakura petal particle sweep", BlendMode.SCREEN, 0xFFF9A8D4L, 5.0, listOf("cherry", "blossom")),
    OverlayPresetDefinition("ov_aura_crimson", "Crimson Ki Energy Aura", OverlayLibraryCategory.ENERGY_AURAS, "Pulsing chromatic power halo around subject", BlendMode.ADD, 0xFFF43F5EL, 4.0, listOf("powerup", "chakra")),
    OverlayPresetDefinition("ov_aura_cobalt", "Cobalt Shonen Aura", OverlayLibraryCategory.ENERGY_AURAS, "Radial cyan-blue aura shock ring", BlendMode.ADD, 0xFF3B82F6L, 4.0, listOf("mana", "energy")),
    OverlayPresetDefinition("ov_flare_anamorphic", "Anamorphic Blue Streak", OverlayLibraryCategory.LENS_FLARES, "Cinema scope horizontal streak flare", BlendMode.ADD, 0xFF38BDF8L, 4.0, listOf("sci-fi", "cinema")),
    OverlayPresetDefinition("ov_flare_sun", "Solar Prism Burst", OverlayLibraryCategory.LENS_FLARES, "Golden circular optical flare rings", BlendMode.SCREEN, 0xFFFBBF24L, 4.5, listOf("sun", "warm")),
    OverlayPresetDefinition("ov_leak_warm", "Amber Film Light Leak", OverlayLibraryCategory.LIGHT_LEAKS, "16mm warm edge light burn sweep", BlendMode.SCREEN, 0xFFFF8A3DL, 3.0, listOf("vintage", "burn")),
    OverlayPresetDefinition("ov_leak_neon", "Neon Prism Light Leak", OverlayLibraryCategory.LIGHT_LEAKS, "Cyberpunk magenta/cyan edge bleed", BlendMode.ADD, 0xFFE879F9L, 3.5, listOf("night", "amv")),
    OverlayPresetDefinition("ov_glitch_vhs", "VHS Tracking Glitch", OverlayLibraryCategory.GLITCHES, "Animated scanline jitter & tear bars", BlendMode.SCREEN, 0xFF22D3EEL, 3.0, listOf("crt", "retro")),
    OverlayPresetDefinition("ov_glitch_rgb", "RGB Digital Shatter", OverlayLibraryCategory.GLITCHES, "Block displacement & chroma split bars", BlendMode.ADD, 0xFFEF4444L, 2.5, listOf("cyber", "cut")),
    OverlayPresetDefinition("ov_rain_heavy", "Storm Diagonal Rain", OverlayLibraryCategory.RAIN, "High-speed falling diagonal rain streaks", BlendMode.SCREEN, 0xFFBAE6FDL, 5.0, listOf("weather", "sad", "edit")),
    OverlayPresetDefinition("ov_snow_gentle", "Winter Snowfall Flurry", OverlayLibraryCategory.SNOW, "Layered parallax falling snowflakes", BlendMode.SCREEN, 0xFFFFFFFFL, 6.0, listOf("winter", "soft")),
    OverlayPresetDefinition("ov_grain_35mm", "35mm Kodak Grain Gate", OverlayLibraryCategory.FILM_GRAIN, "Analog grain & subtle sprocket dust", BlendMode.OVERLAY, 0xFFE5E7EBL, 6.0, listOf("cinema", "texture")),
    OverlayPresetDefinition("ov_anime_speedlines", "Manga Radial Speedlines", OverlayLibraryCategory.ANIME_EFFECTS, "Dynamic kinetic impact focus lines", BlendMode.ADD, 0xFFFFFFFFL, 3.0, listOf("sakuga", "action", "shonen")),
    OverlayPresetDefinition("ov_anime_halftone", "Comic Impact Burst Frame", OverlayLibraryCategory.ANIME_EFFECTS, "Border flash burst & manga dots", BlendMode.OVERLAY, 0xFFF8FAACL, 2.5, listOf("manga", "punch")),
  )

  fun findById(id: String?): OverlayPresetDefinition? = presets.firstOrNull { it.id == id }

  fun search(query: String, category: OverlayLibraryCategory? = null): List<OverlayPresetDefinition> {
    val q = query.trim()
    return presets.filter { item ->
      val catOk = category == null || item.category == category
      val textOk = q.isEmpty() ||
        item.name.contains(q, ignoreCase = true) ||
        item.description.contains(q, ignoreCase = true) ||
        item.category.label.contains(q, ignoreCase = true) ||
        item.tags.any { it.contains(q, ignoreCase = true) }
      catOk && textOk
    }
  }
}
