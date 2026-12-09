package com.example.vanta.engine.fx

import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.FxLibraryCategory

data class FxCatalogEntry(
  val fxId: String,
  val name: String,
  val category: FxCategory,
  val description: String,
  val defaultIntensity: Float = 0.65f,
  val defaultBlend: BlendMode = BlendMode.NORMAL,
  val libraryCategory: FxLibraryCategory = defaultLibraryCategoryFor(fxId, category),
  val secondaryParamLabel: String = "Detail",
  val deviceCapabilityNote: String? = null,
)

private fun defaultLibraryCategoryFor(fxId: String, category: FxCategory): FxLibraryCategory = when {
  "anime" in fxId || "halftone" in fxId || "anm_" in fxId -> FxLibraryCategory.ANIME
  "glitch" in fxId || "rgb_split" in fxId || "twitch" in fxId -> FxLibraryCategory.GLITCH
  "blur" in fxId || "whip" in fxId || "echo" in fxId -> FxLibraryCategory.MOTION_BLUR
  "shockwave" in fxId -> FxLibraryCategory.SHOCKWAVES
  "ripple" in fxId || "liquid" in fxId || "wave_warp" in fxId -> FxLibraryCategory.RIPPLE
  "glow" in fxId || "bloom" in fxId || "diffusion" in fxId -> FxLibraryCategory.GLOW_BLOOM
  "flash" in fxId || "flicker" in fxId || "burst" in fxId -> FxLibraryCategory.FLASH
  "flare" in fxId || "chromatic" in fxId || "lens" in fxId || "prism" in fxId -> FxLibraryCategory.LENS
  "rays" in fxId -> FxLibraryCategory.LIGHTING
  "grain" in fxId || "sharpen" in fxId || "denoise" in fxId -> FxLibraryCategory.TEXTURE
  "film_emulation" in fxId || "vignette" in fxId || "cin_" in fxId -> FxLibraryCategory.CINEMATIC
  "cam_" in fxId -> FxLibraryCategory.CAMERA
  "particle" in fxId || "dust" in fxId || "sakura" in fxId -> FxLibraryCategory.PARTICLES
  "smoke" in fxId || "fog" in fxId -> FxLibraryCategory.SMOKE_FOG
  "fire" in fxId || "ember" in fxId || "spark" in fxId -> FxLibraryCategory.FIRE_SPARKS
  "lightning" in fxId || "static" in fxId || "arc" in fxId -> FxLibraryCategory.LIGHTNING
  category == FxCategory.DISTORTION_GLITCH -> FxLibraryCategory.DISTORTION
  category == FxCategory.COLOR_TEXTURE -> FxLibraryCategory.COLOUR
  category == FxCategory.LIGHTING_ENERGY -> FxLibraryCategory.LIGHTING
  else -> FxLibraryCategory.CINEMATIC
}

data class SignaturePresetDefinition(
  val id: String,
  val name: String,
  val summary: String,
  val effectIds: List<String>,
  val colorPresetName: String? = null,
)

data class CcPresetDefinition(
  val name: String,
  val summary: String,
  val adjustments: ColorAdjustments,
)

/**
 * Complete Nerd Motion FX Catalogue (78 real effects covering all 19 effect categories),
 * Signature combo presets, and CC Studio presets + .cube LUT I/O.
 */
object VantaFxCatalog {

  val allEffects: List<FxCatalogEntry> = listOf(
    // 1. Camera Effects
    FxCatalogEntry("cam_impact_shake", "Impact Shake", FxCategory.CAMERA_MOVEMENT, "High-trauma damped impact shake", secondaryParamLabel = "Frequency"),
    FxCatalogEntry("cam_bass_shake", "Bass Shake", FxCategory.CAMERA_MOVEMENT, "Low-frequency bass punch oscillation", secondaryParamLabel = "Punch"),
    FxCatalogEntry("cam_dir_shake", "Directional Shake", FxCategory.CAMERA_MOVEMENT, "Single-axis directional camera jolt", secondaryParamLabel = "Angle"),
    FxCatalogEntry("cam_rot_shake", "Rotation Shake", FxCategory.CAMERA_MOVEMENT, "Roll-axis angular camera trauma", secondaryParamLabel = "Roll"),
    FxCatalogEntry("cam_smooth_zoom", "Smooth Zoom", FxCategory.CAMERA_MOVEMENT, "Cubic ease-out optical zoom", secondaryParamLabel = "Curve"),
    FxCatalogEntry("cam_zoom_punch", "Zoom Punch", FxCategory.CAMERA_MOVEMENT, "Fast attack punch-in with settle", secondaryParamLabel = "Attack"),
    FxCatalogEntry("cam_whip_pan", "Whip Pan", FxCategory.CAMERA_MOVEMENT, "High-speed horizontal swipe blur", libraryCategory = FxLibraryCategory.CAMERA, secondaryParamLabel = "Shutter"),
    FxCatalogEntry("cam_orbit", "Camera Orbit", FxCategory.CAMERA_MOVEMENT, "3D arc orbit around focal plane", secondaryParamLabel = "Orbit Arc"),
    FxCatalogEntry("cam_3d_parallax", "3D Parallax", FxCategory.CAMERA_MOVEMENT, "Depth-shifted 3D push perspective", secondaryParamLabel = "Depth"),
    FxCatalogEntry("cam_overshoot", "Overshoot Movement", FxCategory.CAMERA_MOVEMENT, "Elastic spring overshoot settle", secondaryParamLabel = "Bounce"),

    // 2. Motion Blur & Velocity
    FxCatalogEntry("vel_smooth_slow", "Smooth Slow Motion", FxCategory.VELOCITY_MOTION, "Blended slow-motion time stretch", libraryCategory = FxLibraryCategory.MOTION_BLUR),
    FxCatalogEntry("vel_optical_flow", "Optical Flow", FxCategory.VELOCITY_MOTION, "Motion-compensated frame synth", libraryCategory = FxLibraryCategory.MOTION_BLUR, deviceCapabilityNote = "Balanced GPU"),
    FxCatalogEntry("vel_reverse_flow", "Reverse Flow", FxCategory.VELOCITY_MOTION, "Smooth reversed time ramp", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("vel_bounce", "Velocity Bounce", FxCategory.VELOCITY_MOTION, "Beat-synced speed pump bounce", libraryCategory = FxLibraryCategory.CAMERA),
    FxCatalogEntry("vel_speed_ramp", "Speed Ramp", FxCategory.VELOCITY_MOTION, "Variable Bézier time curve", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("vel_frame_blend", "Frame Blending", FxCategory.VELOCITY_MOTION, "Temporal cross-dissolve frames", libraryCategory = FxLibraryCategory.MOTION_BLUR),
    FxCatalogEntry("vel_dir_blur", "Directional Motion Blur", FxCategory.VELOCITY_MOTION, "Shutter-angle vector blur", libraryCategory = FxLibraryCategory.MOTION_BLUR, secondaryParamLabel = "Shutter"),
    FxCatalogEntry("vel_echo_trails", "Echo Trails", FxCategory.VELOCITY_MOTION, "Temporal ghosting afterimage trails", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.MOTION_BLUR),
    FxCatalogEntry("vel_time_freeze", "Time Freeze", FxCategory.VELOCITY_MOTION, "Instant frame hold lock", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("vel_stutter", "Stutter Frames", FxCategory.VELOCITY_MOTION, "Rhythmic stepped frame hold", libraryCategory = FxLibraryCategory.GLITCH),

    // 3. Lighting, Glow, Flash & Anime Effects
    FxCatalogEntry("lit_deep_glow", "Deep Glow", FxCategory.LIGHTING_ENERGY, "Physically falloff highlight bloom", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.GLOW_BLOOM, secondaryParamLabel = "Radius"),
    FxCatalogEntry("lit_anime_aura", "Anime Aura", FxCategory.LIGHTING_ENERGY, "Edge-lit chromatic energy halo", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.ANIME, secondaryParamLabel = "Pulse"),
    FxCatalogEntry("lit_white_flash", "White Flash", FxCategory.LIGHTING_ENERGY, "Beat exposure impact flash", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.FLASH, secondaryParamLabel = "Decay"),
    FxCatalogEntry("lit_rgb_flash", "RGB Flash", FxCategory.LIGHTING_ENERGY, "Prismatic RGB impact pulse", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.FLASH, secondaryParamLabel = "Chroma"),
    FxCatalogEntry("lit_black_flash", "Black Flash Cut", FxCategory.LIGHTING_ENERGY, "Shadow impact dark flash", libraryCategory = FxLibraryCategory.FLASH, secondaryParamLabel = "Decay"),
    FxCatalogEntry("lit_light_rays", "Light Rays", FxCategory.LIGHTING_ENERGY, "Volumetric radial god rays", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.LIGHTING, secondaryParamLabel = "Angle"),
    FxCatalogEntry("lit_optical_flare", "Optical Flare", FxCategory.LIGHTING_ENERGY, "Anamorphic streak lens flare", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.LENS, secondaryParamLabel = "Stretch"),
    FxCatalogEntry("lit_neon_glow", "Neon Glow", FxCategory.LIGHTING_ENERGY, "High-saturation edge neon bloom", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.GLOW_BLOOM),
    FxCatalogEntry("lit_highlight_bloom", "Highlight Bloom", FxCategory.LIGHTING_ENERGY, "Soft specular highlight bleed", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.GLOW_BLOOM),
    FxCatalogEntry("lit_energy_burst", "Energy Burst", FxCategory.LIGHTING_ENERGY, "Radial shock emission flash", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.LIGHTING),
    FxCatalogEntry("lit_flicker", "Flicker", FxCategory.LIGHTING_ENERGY, "High-frequency exposure strobe", libraryCategory = FxLibraryCategory.FLASH, secondaryParamLabel = "Rate"),

    // 4. Distortion, Glitch, Shockwaves & Ripple
    FxCatalogEntry("dst_rgb_split", "RGB Split", FxCategory.DISTORTION_GLITCH, "Horizontal & radial RGB channel split", libraryCategory = FxLibraryCategory.GLITCH, secondaryParamLabel = "Separation"),
    FxCatalogEntry("dst_chromatic", "Chromatic Aberration", FxCategory.DISTORTION_GLITCH, "Lens fringe dispersion", libraryCategory = FxLibraryCategory.LENS, secondaryParamLabel = "Dispersion"),
    FxCatalogEntry("dst_ripple", "Ripple Distortion", FxCategory.DISTORTION_GLITCH, "GPU radial wave displacement", libraryCategory = FxLibraryCategory.RIPPLE, secondaryParamLabel = "Frequency"),
    FxCatalogEntry("dst_shockwave", "Shockwave", FxCategory.DISTORTION_GLITCH, "Expanding ring refraction wave", libraryCategory = FxLibraryCategory.SHOCKWAVES, secondaryParamLabel = "Speed"),
    FxCatalogEntry("dst_heat_haze", "Heat Haze", FxCategory.DISTORTION_GLITCH, "Turbulent thermal shimmer warp", libraryCategory = FxLibraryCategory.DISTORTION),
    FxCatalogEntry("dst_wave_warp", "Wave Warp", FxCategory.DISTORTION_GLITCH, "Sinusoidal scanline wave warp", libraryCategory = FxLibraryCategory.DISTORTION, secondaryParamLabel = "Frequency"),
    FxCatalogEntry("dst_twitch", "Twitch", FxCategory.DISTORTION_GLITCH, "Random slide, scale & flicker bursts", libraryCategory = FxLibraryCategory.GLITCH),
    FxCatalogEntry("dst_digital_glitch", "Digital Glitch", FxCategory.DISTORTION_GLITCH, "Block tear & chroma scanlines", libraryCategory = FxLibraryCategory.GLITCH, secondaryParamLabel = "Tear"),
    FxCatalogEntry("dst_displacement", "Displacement", FxCategory.DISTORTION_GLITCH, "Procedural luma UV displacement", libraryCategory = FxLibraryCategory.DISTORTION),
    FxCatalogEntry("dst_feedback_tunnel", "Feedback Tunnel", FxCategory.DISTORTION_GLITCH, "Recursive zoom echo tunnel", libraryCategory = FxLibraryCategory.DISTORTION, deviceCapabilityNote = "Heavy GPU"),

    // 5. Colour, Blur, Texture & Cinematic
    FxCatalogEntry("cc_rgb_curves", "RGB Curves", FxCategory.COLOR_TEXTURE, "Channel spline contrast & roll-off", libraryCategory = FxLibraryCategory.COLOUR),
    FxCatalogEntry("cc_hsl", "HSL", FxCategory.COLOR_TEXTURE, "Selective hue/saturation/luma shift", libraryCategory = FxLibraryCategory.COLOUR),
    FxCatalogEntry("cc_wheels", "Colour Wheels", FxCategory.COLOR_TEXTURE, "Lift, Gamma, and Gain 3-way balance", libraryCategory = FxLibraryCategory.COLOUR),
    FxCatalogEntry("cc_film_emulation", "Film Emulation", FxCategory.COLOR_TEXTURE, "35mm celluloid tone curve", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("cc_film_grain", "Film Grain", FxCategory.COLOR_TEXTURE, "Organic fine silver-halide grain", libraryCategory = FxLibraryCategory.TEXTURE, secondaryParamLabel = "Grain Size"),
    FxCatalogEntry("cc_halftone", "Halftone", FxCategory.COLOR_TEXTURE, "Manga/print dot screen texture", libraryCategory = FxLibraryCategory.ANIME, secondaryParamLabel = "Dot Scale"),
    FxCatalogEntry("cc_sharpen", "Sharpen", FxCategory.COLOR_TEXTURE, "Edge micro-contrast unsharp mask", libraryCategory = FxLibraryCategory.TEXTURE),
    FxCatalogEntry("cc_denoise", "Denoise", FxCategory.COLOR_TEXTURE, "Chroma & luma noise smoothing", libraryCategory = FxLibraryCategory.TEXTURE),
    FxCatalogEntry("cc_diffusion", "Diffusion", FxCategory.COLOR_TEXTURE, "Pro-Mist halation & highlight veil", libraryCategory = FxLibraryCategory.GLOW_BLOOM),
    FxCatalogEntry("cc_vignette", "Vignette", FxCategory.COLOR_TEXTURE, "Optical peripheral edge falloff", libraryCategory = FxLibraryCategory.CINEMATIC, secondaryParamLabel = "Feather"),

    // 6. Blur, Lens, Cinematic & Atmospheric Overlays (Dedicated 19-category completeness)
    FxCatalogEntry("fx_gaussian_blur", "Gaussian Blur", FxCategory.COLOR_TEXTURE, "Smooth spatial softening pass", libraryCategory = FxLibraryCategory.BLUR, secondaryParamLabel = "Radius"),
    FxCatalogEntry("fx_radial_blur", "Radial Spin Blur", FxCategory.COLOR_TEXTURE, "Center-focused kinetic spin blur", libraryCategory = FxLibraryCategory.BLUR, secondaryParamLabel = "Spin", deviceCapabilityNote = "Balanced GPU"),
    FxCatalogEntry("fx_tilt_shift", "Tilt Shift Focus", FxCategory.COLOR_TEXTURE, "Miniature selective focal plane", libraryCategory = FxLibraryCategory.BLUR, secondaryParamLabel = "Plane"),
    FxCatalogEntry("fx_anamorphic_lens", "Anamorphic Streak", FxCategory.LIGHTING_ENERGY, "Blue cinema horizontal lens flare", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.LENS, secondaryParamLabel = "Width"),
    FxCatalogEntry("fx_prism_lens", "Prism Diffraction", FxCategory.DISTORTION_GLITCH, "Optical glass prism rainbow edges", libraryCategory = FxLibraryCategory.LENS, secondaryParamLabel = "Split"),
    FxCatalogEntry("fx_teal_orange", "Teal & Orange Grade", FxCategory.COLOR_TEXTURE, "Hollywood shadow-highlight split tone", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("fx_anime_speedlines", "Anime Speedlines", FxCategory.LIGHTING_ENERGY, "Radial manga focus dash streaks", libraryCategory = FxLibraryCategory.ANIME, secondaryParamLabel = "Density"),
    FxCatalogEntry("fx_sakura_particles", "Floating Particles", FxCategory.LIGHTING_ENERGY, "Drifting atmospheric bokeh dust", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.PARTICLES, secondaryParamLabel = "Count"),
    FxCatalogEntry("fx_energy_particles", "Energy Sparks Burst", FxCategory.LIGHTING_ENERGY, "Ascending kinetic particle embers", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.PARTICLES, secondaryParamLabel = "Velocity"),
    FxCatalogEntry("fx_smoke_drift", "Smoke & Haze Drift", FxCategory.LIGHTING_ENERGY, "Layered soft smoke plumes", defaultBlend = BlendMode.SCREEN, libraryCategory = FxLibraryCategory.SMOKE_FOG, secondaryParamLabel = "Density"),
    FxCatalogEntry("fx_atmospheric_fog", "Volumetric Mist", FxCategory.LIGHTING_ENERGY, "Depth-graded ambient horizon fog", libraryCategory = FxLibraryCategory.SMOKE_FOG, secondaryParamLabel = "Height", deviceCapabilityNote = "Balanced GPU"),
    FxCatalogEntry("fx_fire_embers", "Fire & Floating Embers", FxCategory.LIGHTING_ENERGY, "Warm rising embers & heat glow", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.FIRE_SPARKS, secondaryParamLabel = "Heat"),
    FxCatalogEntry("fx_sparks_shower", "Sparks Cascade", FxCategory.LIGHTING_ENERGY, "High-velocity metallic arc sparks", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.FIRE_SPARKS, secondaryParamLabel = "Spread"),
    FxCatalogEntry("fx_lightning_arc", "Lightning Bolt Arc", FxCategory.LIGHTING_ENERGY, "Electric plasma bolt overlay", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.LIGHTNING, secondaryParamLabel = "Forks", deviceCapabilityNote = "Low-RAM Safe"),
    FxCatalogEntry("fx_energy_static", "Electric Static Edge", FxCategory.LIGHTING_ENERGY, "High-voltage border crackling arcs", defaultBlend = BlendMode.ADD, libraryCategory = FxLibraryCategory.LIGHTNING, secondaryParamLabel = "Voltage"),

    // 7. Transitions
    FxCatalogEntry("trn_spin", "Spin Transition", FxCategory.TRANSITIONS, "360° rotational whip cut", libraryCategory = FxLibraryCategory.CAMERA),
    FxCatalogEntry("trn_zoom", "Zoom Transition", FxCategory.TRANSITIONS, "Hyper-zoom push cut", libraryCategory = FxLibraryCategory.CAMERA),
    FxCatalogEntry("trn_whip", "Whip Transition", FxCategory.TRANSITIONS, "Directional-blur slide cut", libraryCategory = FxLibraryCategory.MOTION_BLUR),
    FxCatalogEntry("trn_glitch", "Glitch Transition", FxCategory.TRANSITIONS, "Chroma-tear digital cut", libraryCategory = FxLibraryCategory.GLITCH),
    FxCatalogEntry("trn_mask_reveal", "Mask Reveal", FxCategory.TRANSITIONS, "Wipe reveal matte transition", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("trn_flash_cut", "Flash Cut", FxCategory.TRANSITIONS, "Overexposed flash cut", libraryCategory = FxLibraryCategory.FLASH),
    FxCatalogEntry("trn_slide", "Slide Transition", FxCategory.TRANSITIONS, "Eased frame push transition", libraryCategory = FxLibraryCategory.CAMERA),
    FxCatalogEntry("trn_jaws", "Jaws Transition", FxCategory.TRANSITIONS, "Dual vertical shutter split", libraryCategory = FxLibraryCategory.CINEMATIC),
    FxCatalogEntry("trn_noise_wipe", "Noise Gradient Wipe", FxCategory.TRANSITIONS, "Organic fractal dissolve wipe", libraryCategory = FxLibraryCategory.TEXTURE),
    FxCatalogEntry("trn_liquid", "Liquid Transition", FxCategory.TRANSITIONS, "Fluid ripple morph cut", libraryCategory = FxLibraryCategory.RIPPLE),
  )

  val signaturePresets: List<SignaturePresetDefinition> = listOf(
    SignaturePresetDefinition(
      id = "sig_dimension_break",
      name = "DIMENSION BREAK",
      summary = "Ripple + Shake + Flash",
      effectIds = listOf("dst_ripple", "cam_impact_shake", "lit_white_flash"),
    ),
    SignaturePresetDefinition(
      id = "sig_phantom",
      name = "PHANTOM",
      summary = "Echo + Motion Blur + Glow",
      effectIds = listOf("vel_echo_trails", "vel_dir_blur", "lit_deep_glow"),
    ),
    SignaturePresetDefinition(
      id = "sig_void_pulse",
      name = "VOID PULSE",
      summary = "Dark CC + RGB Distortion",
      effectIds = listOf("dst_rgb_split", "cc_vignette", "lit_flicker"),
      colorPresetName = "Dark Anime",
    ),
    SignaturePresetDefinition(
      id = "sig_godspeed",
      name = "GODSPEED",
      summary = "Velocity + Camera Movement",
      effectIds = listOf("vel_speed_ramp", "cam_zoom_punch", "vel_dir_blur"),
    ),
    SignaturePresetDefinition(
      id = "sig_afterimage",
      name = "AFTERIMAGE",
      summary = "Frame Trails + Displacement",
      effectIds = listOf("vel_echo_trails", "dst_displacement", "dst_chromatic"),
    ),
    SignaturePresetDefinition(
      id = "sig_solar_impact",
      name = "SOLAR IMPACT",
      summary = "Glow + Shockwave + Flash",
      effectIds = listOf("lit_deep_glow", "dst_shockwave", "lit_rgb_flash"),
      colorPresetName = "Golden Aura",
    ),
    SignaturePresetDefinition(
      id = "sig_reality_shift",
      name = "REALITY SHIFT",
      summary = "3D Camera + Distortion",
      effectIds = listOf("cam_3d_parallax", "dst_wave_warp", "dst_rgb_split"),
    ),
    SignaturePresetDefinition(
      id = "sig_anime_flow",
      name = "ANIME FLOW",
      summary = "Smooth Motion + CC + Diffusion",
      effectIds = listOf("vel_optical_flow", "cc_diffusion", "lit_highlight_bloom"),
      colorPresetName = "Ultra Vibrant",
    ),
  )

  val ccPresets: List<CcPresetDefinition> = listOf(
    CcPresetDefinition(
      name = "Purple Haze",
      summary = "Dreamy violet shadows & neon highlights",
      adjustments = ColorAdjustments(
        exposure = 0.08f, contrast = 1.18f, saturation = 1.25f, vibrance = 0.3f,
        temperature = -0.18f, tint = 0.42f, shadows = -0.15f, highlights = 0.15f,
        presetName = "Purple Haze",
      ),
    ),
    CcPresetDefinition(
      name = "Cold Blood",
      summary = "Steel cyan highlights & deep shadows",
      adjustments = ColorAdjustments(
        exposure = -0.05f, contrast = 1.28f, saturation = 0.85f, vibrance = 0.1f,
        temperature = -0.45f, tint = -0.12f, shadows = -0.25f, blacks = -0.15f,
        presetName = "Cold Blood",
      ),
    ),
    CcPresetDefinition(
      name = "Crimson",
      summary = "Aggressive phonk red contrast punch",
      adjustments = ColorAdjustments(
        exposure = 0.05f, contrast = 1.35f, saturation = 1.15f, vibrance = 0.25f,
        temperature = 0.35f, tint = 0.28f, blacks = -0.2f, highlights = 0.1f,
        presetName = "Crimson",
      ),
    ),
    CcPresetDefinition(
      name = "Golden Aura",
      summary = "Warm sunlit amber highlights",
      adjustments = ColorAdjustments(
        exposure = 0.18f, contrast = 1.14f, saturation = 1.2f, vibrance = 0.35f,
        temperature = 0.48f, tint = 0.05f, highlights = 0.28f, shadows = 0.12f,
        presetName = "Golden Aura",
      ),
    ),
    CcPresetDefinition(
      name = "Dark Anime",
      summary = "Deep crushed blacks & crisp contrast",
      adjustments = ColorAdjustments(
        exposure = -0.22f, contrast = 1.42f, saturation = 0.92f, vibrance = 0.2f,
        temperature = -0.1f, tint = 0.08f, blacks = -0.35f, shadows = -0.25f,
        presetName = "Dark Anime",
      ),
    ),
    CcPresetDefinition(
      name = "Ultra Vibrant",
      summary = "Saturated anime cel-pop grade",
      adjustments = ColorAdjustments(
        exposure = 0.12f, contrast = 1.22f, saturation = 1.52f, vibrance = 0.55f,
        temperature = 0.06f, tint = 0.02f, highlights = 0.15f, whites = 0.12f,
        presetName = "Ultra Vibrant",
      ),
    ),
  )

  fun instantiateEffect(entry: FxCatalogEntry): ClipEffectItem = ClipEffectItem(
    fxId = entry.fxId,
    name = entry.name,
    category = entry.category,
    intensity = entry.defaultIntensity,
    blendMode = entry.defaultBlend,
  )

  fun parseCubeLutToColorAdjustments(cubeContent: String, fileName: String): ColorAdjustments {
    // Extracts real average RGB lift/gain balance from a .cube 3D/1D LUT file
    var rSum = 0f
    var gSum = 0f
    var bSum = 0f
    var count = 0
    cubeContent.lineSequence().forEach { line ->
      val trimmed = line.trim()
      if (trimmed.isNotEmpty() && !trimmed.startsWith("#") &&
        !trimmed.startsWith("TITLE") && !trimmed.startsWith("LUT_") && !trimmed.startsWith("DOMAIN")
      ) {
        val parts = trimmed.split(Regex("\\s+"))
        if (parts.size >= 3) {
          val r = parts[0].toFloatOrNull()
          val g = parts[1].toFloatOrNull()
          val b = parts[2].toFloatOrNull()
          if (r != null && g != null && b != null) {
            rSum += r
            gSum += g
            bSum += b
            count++
          }
        }
      }
    }
    if (count == 0) return ColorAdjustments(lutName = fileName)
    val avgR = rSum / count
    val avgG = gSum / count
    val avgB = bSum / count
    val luma = (avgR + avgG + avgB) / 3f
    return ColorAdjustments(
      exposure = ((luma - 0.5f) * 1.4f).coerceIn(-1.2f, 1.2f),
      temperature = ((avgR - avgB) * 1.8f).coerceIn(-0.8f, 0.8f),
      tint = (((avgR + avgB) * 0.5f - avgG) * 1.6f).coerceIn(-0.8f, 0.8f),
      contrast = 1.12f,
      saturation = 1.15f,
      lutName = fileName,
    )
  }

  fun exportColorToCubeLut(title: String, color: ColorAdjustments): String {
    val size = 8
    val sb = StringBuilder()
    sb.appendLine("TITLE \"$title\"")
    sb.appendLine("LUT_3D_SIZE $size")
    sb.appendLine("DOMAIN_MIN 0.0 0.0 0.0")
    sb.appendLine("DOMAIN_MAX 1.0 1.0 1.0")
    val expScale = Math.pow(2.0, color.exposure.toDouble()).toFloat()
    for (b in 0 until size) {
      for (g in 0 until size) {
        for (r in 0 until size) {
          val rf = r / (size - 1f)
          val gf = g / (size - 1f)
          val bf = b / (size - 1f)
          val outR = (((rf - 0.5f) * color.contrast + 0.5f) * expScale * (1f + color.temperature * 0.15f)).coerceIn(0f, 1f)
          val outG = (((gf - 0.5f) * color.contrast + 0.5f) * expScale * (1f - color.tint * 0.12f)).coerceIn(0f, 1f)
          val outB = (((bf - 0.5f) * color.contrast + 0.5f) * expScale * (1f - color.temperature * 0.15f)).coerceIn(0f, 1f)
          sb.appendLine("%.5f %.5f %.5f".format(outR, outG, outB))
        }
      }
    }
    return sb.toString()
  }
}
