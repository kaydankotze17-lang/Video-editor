package com.example.vanta.engine.anime

import com.example.vanta.core.model.AnimeAuraColor
import com.example.vanta.core.model.AnimeCaptionStyle
import com.example.vanta.core.model.AnimeParticleTheme
import com.example.vanta.core.model.AnimePresetCategory
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.QualityEnhancementSettings
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityKeyframePoint
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.velocity.VelocityEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

data class AnimeStylePreset(
  val id: String,
  val name: String,
  val category: AnimePresetCategory,
  val summary: String,
  val color: ColorAdjustments,
  val camera: CameraRigSettings,
  val velocity: VelocityProfile,
  val ripple: RippleSettings,
  val quality: QualityEnhancementSettings,
  val animeFx: AnimeStyleConfig,
  val effectIds: List<String>,
)

data class EvaluatedAnimeFrame(
  val scaleMult: Float = 1f,
  val translateX: Float = 0f,
  val translateY: Float = 0f,
  val rotationDeltaDeg: Float = 0f,
  val flashBoost: Float = 0f,
  val invertPulse: Float = 0f,
  val glitchTear: Float = 0f,
  val shutterSplit: Float = 0f,
  val beatPulse: Float = 0f,
  val captionScale: Float = 1f,
  val captionAlpha: Float = 1f,
)

/**
 * TikTok Anime / AMV / Phonk Style & Beat-Sync Engine.
 * Provides 32 stylized presets, real-time transition/beat-pulse/impact-frame evaluators,
 * 9:16 vertical conversion, and BPM beat-sync generators.
 */
object TikTokAnimeEngine {

  val quickCaptionTags: List<String> = listOf(
    "DOMAIN EXPANSION",
    "WAKE UP TO REALITY",
    "BANKAI",
    "THROUGHOUT HEAVEN & EARTH",
    "SHADOW MONARCH",
    "OVERDRIVE // 4K",
    "NO MERCY",
    "FINAL FLASH",
  )

  val stylePresets: List<AnimeStylePreset> by lazy {
    listOf(
      // 1. DOMAIN / AURA (6)
      preset(
        id = "anm_hollow_purple",
        name = "Hollow Purple",
        cat = AnimePresetCategory.DOMAIN_AURA,
        summary = "Violet aura + deep glow + orbital dolly + sparks",
        cc = "Purple Haze",
        cam = CameraMovementPreset.DOLLY_IN,
        vel = VelocityPreset.SMOOTH_SLOW_MO,
        fx = listOf("lit_deep_glow", "lit_anime_aura", "dst_chromatic"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.VIOLET,
          auraIntensity = 0.85f,
          speedLines = 0.35f,
          particleTheme = AnimeParticleTheme.SPARKS,
          particleDensity = 0.7f,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
          beatPulseStrength = 0.65f,
        ),
      ),
      preset(
        id = "anm_infinite_void",
        name = "Infinite Void",
        cat = AnimePresetCategory.DOMAIN_AURA,
        summary = "Impact invert flash + dark contrast + radial speed lines",
        cc = "Dark Anime",
        cam = CameraMovementPreset.IMPACT_ZOOM,
        vel = VelocityPreset.TIME_FREEZE,
        ripple = RippleSettings(enabled = true, style = RippleStyle.SHOCKWAVE, strength = 0.65f),
        fx = listOf("dst_shockwave", "lit_white_flash", "cc_vignette"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.75f,
          speedLines = 0.82f,
          impactInvert = 0.9f,
          letterboxRatio = 0.35f,
          introTransition = AnimeTransitionStyle.FLASH_SLAM,
        ),
      ),
      preset(
        id = "anm_six_eyes",
        name = "Six Eyes Cyan",
        cat = AnimePresetCategory.DOMAIN_AURA,
        summary = "Crisp icy cyan glow + smooth zoom + sharp cel edges",
        cc = "Cold Blood",
        cam = CameraMovementPreset.SMOOTH_ZOOM,
        vel = VelocityPreset.CINEMATIC_RAMP,
        fx = listOf("lit_anime_aura", "cc_sharpen", "lit_light_rays"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.8f,
          particleTheme = AnimeParticleTheme.SNOW,
          particleDensity = 0.6f,
          beatPulseStrength = 0.45f,
        ),
        quality = QualityEnhancementSettings(smartSharpen = 0.75f, detailEnhance = 0.65f, antiAlias = true),
      ),
      preset(
        id = "anm_shrine_crimson",
        name = "Malevolent Shrine",
        cat = AnimePresetCategory.DOMAIN_AURA,
        summary = "Crimson grade + slash shutter slice + ember ash",
        cc = "Crimson",
        cam = CameraMovementPreset.RGB_IMPACT_SHAKE,
        vel = VelocityPreset.PHONK_VELOCITY,
        fx = listOf("dst_rgb_split", "lit_energy_burst", "cc_vignette"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CRIMSON,
          auraIntensity = 0.9f,
          speedLines = 0.78f,
          particleTheme = AnimeParticleTheme.SNOW,
          particleDensity = 0.85f,
          introTransition = AnimeTransitionStyle.SHUTTER_SLICE,
          beatPulseStrength = 0.85f,
        ),
      ),
      preset(
        id = "anm_sun_god",
        name = "Solar Awakening",
        cat = AnimePresetCategory.DOMAIN_AURA,
        summary = "Golden volumetric rays + bloom + beat flash",
        cc = "Golden Aura",
        cam = CameraMovementPreset.ORBIT,
        vel = VelocityPreset.IMPACT_RAMP,
        fx = listOf("lit_light_rays", "lit_deep_glow", "lit_optical_flare"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.GOLD,
          auraIntensity = 0.88f,
          particleTheme = AnimeParticleTheme.SPARKS,
          particleDensity = 0.78f,
          introTransition = AnimeTransitionStyle.FLASH_SLAM,
        ),
      ),
      preset(
        id = "anm_emerald_overdrive",
        name = "Emerald Smash",
        cat = AnimePresetCategory.DOMAIN_AURA,
        summary = "Jade lightning sparks + impact zoom + speed lines",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.IMPACT_ZOOM,
        vel = VelocityPreset.SPEED_PUNCH,
        fx = listOf("lit_energy_burst", "vel_dir_blur", "cc_sharpen"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.EMERALD,
          auraIntensity = 0.82f,
          speedLines = 0.72f,
          particleTheme = AnimeParticleTheme.SPARKS,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
        ),
      ),

      // 2. PHONK / HARD CUT (6)
      preset(
        id = "anm_drift_phonk",
        name = "Drift Phonk Bass",
        cat = AnimePresetCategory.PHONK_IMPACT,
        summary = "Heavy bass pump + RGB shake + crimson edge contrast",
        cc = "Crimson",
        cam = CameraMovementPreset.RGB_IMPACT_SHAKE,
        vel = VelocityPreset.PHONK_VELOCITY,
        fx = listOf("cam_bass_shake", "dst_rgb_split", "cc_vignette"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CRIMSON,
          auraIntensity = 0.55f,
          letterboxRatio = 0.35f,
          beatPulseStrength = 0.95f,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
        ),
      ),
      preset(
        id = "anm_shadow_monarch",
        name = "Shadow Monarch",
        cat = AnimePresetCategory.PHONK_IMPACT,
        summary = "Crushed obsidian + purple aura + echo trails",
        cc = "Dark Anime",
        cam = CameraMovementPreset.VELOCITY_CAMERA,
        vel = VelocityPreset.PHONK_VELOCITY,
        fx = listOf("vel_echo_trails", "lit_anime_aura", "cc_vignette"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.VIOLET,
          auraIntensity = 0.8f,
          speedLines = 0.55f,
          beatPulseStrength = 0.8f,
          introTransition = AnimeTransitionStyle.WHIP_SPIN,
        ),
      ),
      preset(
        id = "anm_flash_cut_slam",
        name = "Flash Slam Cut",
        cat = AnimePresetCategory.PHONK_IMPACT,
        summary = "Instant white flash + damped camera slam + shockwave",
        cc = "Dark Anime",
        cam = CameraMovementPreset.CAMERA_SHAKE,
        vel = VelocityPreset.IMPACT_RAMP,
        ripple = RippleSettings(enabled = true, style = RippleStyle.IMPACT, strength = 0.72f),
        fx = listOf("lit_white_flash", "cam_impact_shake", "dst_shockwave"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.WHITE,
          auraIntensity = 0.65f,
          speedLines = 0.65f,
          impactInvert = 0.5f,
          introTransition = AnimeTransitionStyle.FLASH_SLAM,
          beatPulseStrength = 0.75f,
        ),
      ),
      preset(
        id = "anm_sigma_hardcut",
        name = "Clean Hard Cut",
        cat = AnimePresetCategory.PHONK_IMPACT,
        summary = "High-contrast cold grade + 2.39:1 cinema bars + zoom punch",
        cc = "Cold Blood",
        cam = CameraMovementPreset.IMPACT_ZOOM,
        vel = VelocityPreset.SPEED_PUNCH,
        fx = listOf("cam_zoom_punch", "cc_sharpen", "cc_vignette"),
        anime = AnimeStyleConfig(
          letterboxRatio = 0.42f,
          beatPulseStrength = 0.7f,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
        ),
      ),
      preset(
        id = "anm_kenpachi_slash",
        name = "Bankai Impact",
        cat = AnimePresetCategory.PHONK_IMPACT,
        summary = "Invert frame flash + radial speed lines + gold energy",
        cc = "Crimson",
        cam = CameraMovementPreset.IMPACT_ZOOM,
        vel = VelocityPreset.TIME_FREEZE,
        fx = listOf("lit_energy_burst", "dst_rgb_split", "lit_flicker"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.GOLD,
          auraIntensity = 0.82f,
          speedLines = 0.9f,
          impactInvert = 1.0f,
          introTransition = AnimeTransitionStyle.SHUTTER_SLICE,
          beatPulseStrength = 0.9f,
        ),
      ),
      preset(
        id = "anm_subzero_drop",
        name = "Zero Kelvin Drop",
        cat = AnimePresetCategory.PHONK_IMPACT,
        summary = "Steel cyan + whip-pan blur + glitch tear intro",
        cc = "Cold Blood",
        cam = CameraMovementPreset.WHIP_PAN,
        vel = VelocityPreset.PHONK_VELOCITY,
        fx = listOf("vel_dir_blur", "dst_chromatic", "lit_white_flash"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.6f,
          introTransition = AnimeTransitionStyle.GLITCH_TEAR,
          beatPulseStrength = 0.85f,
        ),
      ),

      // 3. VELOCITY / FLOW (5)
      preset(
        id = "anm_jugg_bounce",
        name = "Jugg Velocity Flow",
        cat = AnimePresetCategory.VELOCITY_FLOW,
        summary = "Signature TikTok velocity bounce + smooth whip rotation",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.VELOCITY_CAMERA,
        vel = VelocityPreset.PHONK_VELOCITY,
        fx = listOf("vel_bounce", "vel_dir_blur", "cc_diffusion"),
        anime = AnimeStyleConfig(
          introTransition = AnimeTransitionStyle.WHIP_SPIN,
          beatPulseStrength = 0.72f,
        ),
      ),
      preset(
        id = "anm_twixtor_god",
        name = "Twixtor Smooth 120",
        cat = AnimePresetCategory.VELOCITY_FLOW,
        summary = "Ultra optical-flow slow-mo + directional blur + bloom",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.SMOOTH_ZOOM,
        vel = VelocityPreset.SMOOTH_SLOW_MO,
        fx = listOf("vel_optical_flow", "vel_frame_blend", "lit_highlight_bloom"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.WHITE,
          auraIntensity = 0.35f,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
        ),
      ),
      preset(
        id = "anm_ghost_afterimage",
        name = "Phantom Afterimage",
        cat = AnimePresetCategory.VELOCITY_FLOW,
        summary = "Double ghost trails + violet haze + 3D parallax",
        cc = "Purple Haze",
        cam = CameraMovementPreset.PARALLAX_3D,
        vel = VelocityPreset.BOOMERANG,
        fx = listOf("vel_echo_trails", "lit_deep_glow", "dst_displacement"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.VIOLET,
          auraIntensity = 0.55f,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
        ),
      ),
      preset(
        id = "anm_flashstep_rush",
        name = "Shunpo Speed Rush",
        cat = AnimePresetCategory.VELOCITY_FLOW,
        summary = "Motion speed lines + whip pan + bullet speed ramp",
        cc = "Cold Blood",
        cam = CameraMovementPreset.WHIP_PAN,
        vel = VelocityPreset.SPEED_PUNCH,
        fx = listOf("vel_dir_blur", "cam_whip_pan", "dst_chromatic"),
        anime = AnimeStyleConfig(
          speedLines = 0.8f,
          introTransition = AnimeTransitionStyle.WHIP_SPIN,
          beatPulseStrength = 0.6f,
        ),
      ),
      preset(
        id = "anm_damped_orbit",
        name = "3D Camera Orbit",
        cat = AnimePresetCategory.VELOCITY_FLOW,
        summary = "3D parallax arc + shallow depth of field + smooth ramp",
        cc = "Golden Aura",
        cam = CameraMovementPreset.ORBIT,
        vel = VelocityPreset.CINEMATIC_RAMP,
        fx = listOf("cam_orbit", "cam_3d_parallax", "cc_diffusion"),
        anime = AnimeStyleConfig(
          letterboxRatio = 0.3f,
          particleTheme = AnimeParticleTheme.SAKURA,
          particleDensity = 0.45f,
        ),
      ),

      // 4. MANGA / 90s VHS (5)
      preset(
        id = "anm_berserk_manga",
        name = "Berserk Manga Ink",
        cat = AnimePresetCategory.MANGA_RETRO,
        summary = "Halftone dot screen + high-contrast manga ink + speed lines",
        cc = "Dark Anime",
        cam = CameraMovementPreset.CAMERA_SHAKE,
        vel = VelocityPreset.TIME_FREEZE,
        fx = listOf("cc_halftone", "cc_sharpen", "cc_vignette"),
        anime = AnimeStyleConfig(
          mangaInk = 0.9f,
          speedLines = 0.72f,
          letterboxRatio = 0.35f,
          impactInvert = 0.4f,
        ),
      ),
      preset(
        id = "anm_90s_eva_vhs",
        name = "1997 Anime VHS",
        cat = AnimePresetCategory.MANGA_RETRO,
        summary = "Analog VHS tape lines + 4:3 frame + soft halation bloom",
        cc = "Purple Haze",
        cam = CameraMovementPreset.NONE,
        vel = VelocityPreset.NORMAL,
        fx = listOf("cc_film_grain", "dst_chromatic", "cc_diffusion"),
        anime = AnimeStyleConfig(
          vhsRetro = 0.85f,
          letterboxRatio = 0.25f,
          auraColor = AnimeAuraColor.VIOLET,
          auraIntensity = 0.35f,
        ),
      ),
      preset(
        id = "anm_kyoto_rain",
        name = "Kyoto Sad Rain",
        cat = AnimePresetCategory.MANGA_RETRO,
        summary = "Melancholy blue-cyan grade + falling rain + pro-mist glow",
        cc = "Cold Blood",
        cam = CameraMovementPreset.DOLLY_OUT,
        vel = VelocityPreset.SMOOTH_SLOW_MO,
        fx = listOf("cc_diffusion", "lit_highlight_bloom", "cc_vignette"),
        anime = AnimeStyleConfig(
          particleTheme = AnimeParticleTheme.RAIN,
          particleDensity = 0.82f,
          letterboxRatio = 0.35f,
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.3f,
        ),
      ),
      preset(
        id = "anm_sakura_nostalgia",
        name = "Sakura Drift",
        cat = AnimePresetCategory.MANGA_RETRO,
        summary = "Warm sunlit glow + drifting sakura petals + dreamy slow mo",
        cc = "Golden Aura",
        cam = CameraMovementPreset.DOLLY_IN,
        vel = VelocityPreset.SMOOTH_SLOW_MO,
        fx = listOf("lit_light_rays", "cc_diffusion", "cc_film_emulation"),
        anime = AnimeStyleConfig(
          particleTheme = AnimeParticleTheme.SAKURA,
          particleDensity = 0.85f,
          auraColor = AnimeAuraColor.GOLD,
          auraIntensity = 0.45f,
        ),
      ),
      preset(
        id = "anm_cel_35mm",
        name = "Celuloid 35mm",
        cat = AnimePresetCategory.MANGA_RETRO,
        summary = "Authentic vintage 35mm cel animation grain & warm shadows",
        cc = "Golden Aura",
        cam = CameraMovementPreset.NONE,
        vel = VelocityPreset.NORMAL,
        fx = listOf("cc_film_emulation", "cc_film_grain", "lit_highlight_bloom"),
        anime = AnimeStyleConfig(
          vhsRetro = 0.3f,
          letterboxRatio = 0.28f,
        ),
      ),

      // 5. CYBER / GLITCH (5)
      preset(
        id = "anm_cyberpunk_tear",
        name = "Cyberpunk Edgerunner",
        cat = AnimePresetCategory.CYBER_GLITCH,
        summary = "Neon RGB split + digital tear transition + cyan/purple glow",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.RGB_IMPACT_SHAKE,
        vel = VelocityPreset.PHONK_VELOCITY,
        fx = listOf("dst_digital_glitch", "dst_rgb_split", "lit_neon_glow"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.78f,
          introTransition = AnimeTransitionStyle.GLITCH_TEAR,
          beatPulseStrength = 0.82f,
        ),
      ),
      preset(
        id = "anm_reality_glitch",
        name = "Reality Tear",
        cat = AnimePresetCategory.CYBER_GLITCH,
        summary = "Wave warp + shockwave ripple + chromatic dispersion",
        cc = "Purple Haze",
        cam = CameraMovementPreset.PARALLAX_3D,
        vel = VelocityPreset.REVERSE_FLOW,
        ripple = RippleSettings(enabled = true, style = RippleStyle.RGB, strength = 0.7f, chromaticShift = 0.7f),
        fx = listOf("dst_wave_warp", "dst_shockwave", "dst_rgb_split"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.VIOLET,
          auraIntensity = 0.65f,
          introTransition = AnimeTransitionStyle.GLITCH_TEAR,
        ),
      ),
      preset(
        id = "anm_twitch_burst",
        name = "Twitch Flicker Cut",
        cat = AnimePresetCategory.CYBER_GLITCH,
        summary = "Aggressive strobe flicker + twitch shake + RGB flash",
        cc = "Crimson",
        cam = CameraMovementPreset.CAMERA_SHAKE,
        vel = VelocityPreset.VELOCITY_BOUNCE,
        fx = listOf("dst_twitch", "lit_flicker", "lit_rgb_flash"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.CRIMSON,
          auraIntensity = 0.7f,
          speedLines = 0.6f,
          beatPulseStrength = 0.88f,
        ),
      ),
      preset(
        id = "anm_crt_arcade",
        name = "CRT Scanline Neon",
        cat = AnimePresetCategory.CYBER_GLITCH,
        summary = "Scanlines + neon bloom + electric chromatic fringe",
        cc = "Purple Haze",
        cam = CameraMovementPreset.SMOOTH_ZOOM,
        vel = VelocityPreset.NORMAL,
        fx = listOf("lit_neon_glow", "dst_chromatic", "cc_halftone"),
        anime = AnimeStyleConfig(
          vhsRetro = 0.6f,
          auraColor = AnimeAuraColor.VIOLET,
          auraIntensity = 0.62f,
        ),
      ),
      preset(
        id = "anm_feedback_tunnel",
        name = "Hyperspace Tunnel",
        cat = AnimePresetCategory.CYBER_GLITCH,
        summary = "Recursive echo tunnel + radial speed lines + hyper zoom",
        cc = "Cold Blood",
        cam = CameraMovementPreset.VELOCITY_CAMERA,
        vel = VelocityPreset.SPEED_PUNCH,
        fx = listOf("dst_feedback_tunnel", "vel_echo_trails", "lit_energy_burst"),
        anime = AnimeStyleConfig(
          speedLines = 0.88f,
          introTransition = AnimeTransitionStyle.WHIP_SPIN,
          auraColor = AnimeAuraColor.CYAN,
          auraIntensity = 0.72f,
        ),
      ),

      // 6. 4K / UPSCALE & CLEAN AMV (5)
      preset(
        id = "anm_4k_shinkai",
        name = "4K Shinkai Bloom",
        cat = AnimePresetCategory.QUALITY_4K,
        summary = "Crisp lineart + dreamy sky highlight bloom + vivid colors",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.NONE,
        vel = VelocityPreset.NORMAL,
        fx = listOf("cc_sharpen", "lit_highlight_bloom", "cc_diffusion"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.GOLD,
          auraIntensity = 0.42f,
          particleTheme = AnimeParticleTheme.SPARKS,
          particleDensity = 0.3f,
        ),
        quality = QualityEnhancementSettings(smartSharpen = 0.88f, detailEnhance = 0.82f, denoise = 0.35f, deband = true, antiAlias = true),
      ),
      preset(
        id = "anm_4k_topaz_cc",
        name = "4K Clean Topaz Look",
        cat = AnimePresetCategory.QUALITY_4K,
        summary = "Clean denoise + ultra-sharp cel contrast + debanding",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.NONE,
        vel = VelocityPreset.NORMAL,
        fx = listOf("cc_denoise", "cc_sharpen", "cc_rgb_curves"),
        anime = AnimeStyleConfig(mirrorEdges = true),
        quality = QualityEnhancementSettings(smartSharpen = 0.95f, detailEnhance = 0.9f, denoise = 0.55f, deband = true, antiAlias = true),
      ),
      preset(
        id = "anm_4k_dark_topaz",
        name = "4K Dark Crisp",
        cat = AnimePresetCategory.QUALITY_4K,
        summary = "Deep blacks + razor lineart sharpen + subtle vignette",
        cc = "Dark Anime",
        cam = CameraMovementPreset.SMOOTH_ZOOM,
        vel = VelocityPreset.NORMAL,
        fx = listOf("cc_sharpen", "cc_denoise", "cc_vignette"),
        anime = AnimeStyleConfig(letterboxRatio = 0.25f),
        quality = QualityEnhancementSettings(smartSharpen = 0.9f, detailEnhance = 0.85f, denoise = 0.5f, deband = true, antiAlias = true),
      ),
      preset(
        id = "anm_60fps_interpolated",
        name = "60FPS Ultra Flow",
        cat = AnimePresetCategory.QUALITY_4K,
        summary = "Optical flow motion smooth + specular pop + subtle letterbox",
        cc = "Ultra Vibrant",
        cam = CameraMovementPreset.SMOOTH_ZOOM,
        vel = VelocityPreset.SMOOTH_SLOW_MO,
        fx = listOf("vel_optical_flow", "cc_sharpen", "lit_highlight_bloom"),
        anime = AnimeStyleConfig(letterboxRatio = 0.2f),
        quality = QualityEnhancementSettings(smartSharpen = 0.7f, detailEnhance = 0.65f, antiAlias = true),
      ),
      preset(
        id = "anm_clean_amv_pro",
        name = "Clean AMV Master",
        cat = AnimePresetCategory.QUALITY_4K,
        summary = "Balanced cel pop + beat-ready zoom + crisp lineart",
        cc = "Golden Aura",
        cam = CameraMovementPreset.VELOCITY_CAMERA,
        vel = VelocityPreset.VELOCITY_BOUNCE,
        fx = listOf("cc_sharpen", "lit_deep_glow", "cc_vignette"),
        anime = AnimeStyleConfig(
          auraColor = AnimeAuraColor.WHITE,
          auraIntensity = 0.3f,
          beatPulseStrength = 0.45f,
        ),
        quality = QualityEnhancementSettings(smartSharpen = 0.78f, detailEnhance = 0.72f, antiAlias = true),
      ),
    )
  }

  fun evaluateAnimeFrame(
    clip: TimelineClip,
    normT: Float,
    beatMarkers: List<TimelineMarker> = emptyList(),
  ): EvaluatedAnimeFrame {
    val cfg = clip.animeFx
    val t = normT.coerceIn(0f, 1f)

    var scaleMult = 1f
    var tx = 0f
    var ty = 0f
    var rotDelta = 0f
    var flashBoost = 0f
    var glitchTear = 0f
    var shutterSplit = 0f

    // 1. Intro viral TikTok transition evaluation (first ~32% of clip)
    val trWindow = 0.32f
    if (cfg.introTransition != AnimeTransitionStyle.NONE && t < trWindow) {
      val u = (t / trWindow).coerceIn(0f, 1f)
      val invU = 1f - u
      val easeOut = 1f - invU.pow(3f)
      when (cfg.introTransition) {
        AnimeTransitionStyle.NONE -> Unit
        AnimeTransitionStyle.HYPER_ZOOM -> {
          scaleMult *= 1f + 0.65f * (1f - easeOut)
          flashBoost = maxOf(flashBoost, (1f - easeOut) * 0.25f)
        }
        AnimeTransitionStyle.WHIP_SPIN -> {
          val spin = invU.pow(2.4f)
          rotDelta += spin * 115f
          scaleMult *= 1f + spin * 0.45f
          tx += sin(spin * 3.14f) * 90f
        }
        AnimeTransitionStyle.FLASH_SLAM -> {
          flashBoost = maxOf(flashBoost, exp(-t * 14f) * 0.92f)
          scaleMult *= 1f + exp(-t * 11f) * 0.35f
        }
        AnimeTransitionStyle.GLITCH_TEAR -> {
          glitchTear = (1f - easeOut).coerceIn(0f, 1f)
          tx += sin(t * 95f) * glitchTear * 32f
          ty += sin(t * 62f) * glitchTear * 14f
        }
        AnimeTransitionStyle.SHUTTER_SLICE -> {
          shutterSplit = (1f - easeOut).coerceIn(0f, 1f)
          rotDelta += shutterSplit * -8f
          scaleMult *= 1f + shutterSplit * 0.22f
        }
      }
    }

    // 2. Impact Frame Invert pulse (sharp flash in first 16% of clip)
    val invertPulse = if (cfg.impactInvert > 0.02f && t < 0.16f) {
      (cfg.impactInvert * (1f - t / 0.16f)).coerceIn(0f, 1f)
    } else {
      0f
    }

    // 3. Beat Pulse Pump synchronized to timeline beat markers or automatic 130 BPM pulse
    var beatPulse = 0f
    if (cfg.beatPulseStrength > 0.01f) {
      val curTick = clip.timelineStartTicks + (clip.timelineDurationTicks * t).toLong()
      val clipBeats = beatMarkers.filter { it.tick in clip.timelineStartTicks..clip.timelineEndTicks }
      beatPulse = if (clipBeats.isNotEmpty()) {
        val windowTicks = Timebase.millisToTicks(210L).coerceAtLeast(1L).toFloat()
        val nearest = clipBeats.minOf { abs(it.tick - curTick) }
        val hit = (1f - (nearest.toFloat() / windowTicks)).coerceIn(0f, 1f)
        hit.pow(2.2f) * cfg.beatPulseStrength
      } else {
        // Automatic 130 BPM rhythmic drop pump
        val sec = Timebase.ticksToMillis(curTick - clip.timelineStartTicks) / 1000f
        val beatPhase = (sec * (130f / 60f)) % 1f
        exp(-beatPhase * 5.8f) * cfg.beatPulseStrength
      }
      scaleMult *= 1f + beatPulse * 0.14f
      flashBoost = maxOf(flashBoost, beatPulse * 0.26f)
    }

    // 4. Mirror / overscan margin so shakes & rotations never reveal black edges
    if (cfg.mirrorEdges && (abs(rotDelta) > 0.5f || clip.camera.shakeIntensity > 0.02f || clip.transform.rotationDeg != 0f)) {
      scaleMult = maxOf(scaleMult, 1.12f)
    }

    // 5. Kinetic caption entrance bounce
    var capScale = 1f
    var capAlpha = 1f
    if (cfg.captionStyle != AnimeCaptionStyle.NONE && cfg.captionText.isNotBlank()) {
      if (cfg.captionBounce && t < 0.2f) {
        val u = (t / 0.2f).coerceIn(0f, 1f)
        capAlpha = u
        val spring = 1f + sin(u * PI.toFloat()) * 0.22f * (1f - u)
        capScale = spring.coerceIn(0.6f, 1.35f)
      }
      capScale *= 1f + beatPulse * 0.08f
    }

    return EvaluatedAnimeFrame(
      scaleMult = scaleMult.coerceIn(0.5f, 3.0f),
      translateX = tx,
      translateY = ty,
      rotationDeltaDeg = rotDelta,
      flashBoost = flashBoost.coerceIn(0f, 1f),
      invertPulse = invertPulse,
      glitchTear = glitchTear,
      shutterSplit = shutterSplit,
      beatPulse = beatPulse,
      captionScale = capScale,
      captionAlpha = capAlpha,
    )
  }

  /**
   * Generates a complete beat-synced velocity + impact camera + beat marker edit pass.
   */
  fun applyBeatSyncEdit(
    project: VantaProject,
    clipId: String,
    bpm: Int = 135,
  ): VantaProject {
    val clip = project.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      ?: return project
    val durMs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(300L)
    val beatIntervalMs = (60_000f / bpm.coerceIn(70, 200)).toLong().coerceAtLeast(220L)

    // Place beat markers inside clip bounds if sequence doesn't already have markers in clip range
    val existingClipMarkers = project.activeSequence.markers.filter {
      it.tick in clip.timelineStartTicks..clip.timelineEndTicks
    }
    var updatedProject = project
    val beatNorms = mutableListOf<Float>()
    if (existingClipMarkers.isNotEmpty()) {
      existingClipMarkers.sortedBy { it.tick }.forEach { m ->
        val frac = ((m.tick - clip.timelineStartTicks).toFloat() / clip.timelineDurationTicks.coerceAtLeast(1L).toFloat())
          .coerceIn(0.02f, 0.96f)
        beatNorms += frac
      }
    } else {
      var cursorMs = beatIntervalMs
      var idx = 1
      while (cursorMs < durMs - 120L && idx <= 12) {
        val tick = clip.timelineStartTicks + Timebase.millisToTicks(cursorMs)
        updatedProject = TimelineEngine.addMarker(updatedProject, tick, "Drop $idx")
        beatNorms += (cursorMs.toFloat() / durMs.toFloat()).coerceIn(0.02f, 0.96f)
        cursorMs += beatIntervalMs
        idx++
      }
    }

    // Build alternating fast/slow velocity ramp points aligned to beats
    val velPoints = mutableListOf(VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1.9f))
    beatNorms.take(6).forEachIndexed { idx, norm ->
      val pre = (norm - 0.05f).coerceIn(0.03f, 0.94f)
      velPoints += VelocityKeyframePoint(normalizedTime = pre, speedMultiplier = 2.5f)
      velPoints += VelocityKeyframePoint(normalizedTime = norm, speedMultiplier = if (idx % 2 == 0) 0.45f else 0.55f)
    }
    velPoints += VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1.3f)

    val syncedVelocity = VelocityProfile(
      preset = VelocityPreset.PHONK_VELOCITY,
      points = velPoints.distinctBy { (it.normalizedTime * 100).toInt() }.sortedBy { it.normalizedTime },
      motionBlurAmount = 0.68f,
    )

    return TimelineEngine.updateClip(updatedProject, clipId) { c ->
      c.copy(
        velocity = syncedVelocity,
        speed = VelocityEngine.averageSpeed(syncedVelocity),
        camera = CameraEngine.presetDefaults(CameraMovementPreset.VELOCITY_CAMERA).copy(shakeIntensity = 0.35f),
        animeFx = c.animeFx.copy(
          beatPulseStrength = 0.85f,
          mirrorEdges = true,
          introTransition = AnimeTransitionStyle.HYPER_ZOOM,
        ),
      )
    }
  }

  /**
   * Splits/punches an iconic anime Impact Frame right at the playhead tick.
   */
  fun triggerImpactFrameAtTick(
    project: VantaProject,
    clipId: String,
    playheadTick: Long,
  ): VantaProject {
    val clip = project.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      ?: return project
    val margin = Timebase.millisToTicks(220L)
    val canSplit = playheadTick > clip.timelineStartTicks + margin && playheadTick < clip.timelineEndTicks - margin
    val (afterSplitProj, rightClip) = if (canSplit) {
      TimelineEngine.splitClipAtTick(project, clipId, playheadTick)
    } else {
      project to clip
    }
    val targetId = (rightClip ?: clip).id
    val flashEntry = VantaFxCatalog.allEffects.first { it.fxId == "lit_white_flash" }
    val shockEntry = VantaFxCatalog.allEffects.first { it.fxId == "dst_shockwave" }

    return TimelineEngine.updateClip(afterSplitProj, targetId) { c ->
      val cleanFx = c.effects.filterNot { it.fxId == "lit_white_flash" || it.fxId == "dst_shockwave" }
      c.copy(
        camera = CameraEngine.presetDefaults(CameraMovementPreset.RGB_IMPACT_SHAKE),
        ripple = RippleSettings(enabled = true, style = RippleStyle.SHOCKWAVE, strength = 0.72f, chromaticShift = 0.5f),
        effects = cleanFx + VantaFxCatalog.instantiateEffect(flashEntry) + VantaFxCatalog.instantiateEffect(shockEntry),
        animeFx = c.animeFx.copy(
          impactInvert = 0.92f,
          speedLines = maxOf(c.animeFx.speedLines, 0.82f),
          introTransition = AnimeTransitionStyle.FLASH_SLAM,
          mirrorEdges = true,
        ),
      )
    }
  }

  /**
   * One-tap TikTok 9:16 60fps vertical sequence setup + auto-scales clips cleanly.
   */
  fun convertToTikTokVertical9x16(project: VantaProject): VantaProject {
    val updatedSeqProj = project.updateActiveSequence { seq ->
      seq.copy(
        width = 1080,
        height = 1920,
        frameRate = RationalRate.FPS_60,
        tracks = seq.tracks.map { tr ->
          tr.copy(
            clips = tr.clips.map { c ->
              c.copy(
                transform = c.transform.copy(scale = maxOf(c.transform.scale, 1.25f)),
                animeFx = c.animeFx.copy(mirrorEdges = true),
              )
            },
          )
        },
      )
    }
    return updatedSeqProj
  }

  private fun preset(
    id: String,
    name: String,
    cat: AnimePresetCategory,
    summary: String,
    cc: String,
    cam: CameraMovementPreset,
    vel: VelocityPreset,
    fx: List<String>,
    anime: AnimeStyleConfig,
    ripple: RippleSettings = RippleSettings(),
    quality: QualityEnhancementSettings = QualityEnhancementSettings(smartSharpen = 0.45f, antiAlias = true),
  ): AnimeStylePreset {
    val colorAdj = VantaFxCatalog.ccPresets.firstOrNull { it.name == cc }?.adjustments ?: ColorAdjustments()
    return AnimeStylePreset(
      id = id,
      name = name,
      category = cat,
      summary = summary,
      color = colorAdj,
      camera = CameraEngine.presetDefaults(cam),
      velocity = VelocityEngine.presetProfile(vel),
      ripple = ripple,
      quality = quality,
      animeFx = anime.copy(activePresetId = id),
      effectIds = fx,
    )
  }
}
