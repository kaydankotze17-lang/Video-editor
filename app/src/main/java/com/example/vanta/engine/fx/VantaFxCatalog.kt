package com.example.vanta.engine.fx

import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.FxCategory

data class FxCatalogEntry(
  val fxId: String,
  val name: String,
  val category: FxCategory,
  val description: String,
  val defaultIntensity: Float = 0.65f,
  val defaultBlend: BlendMode = BlendMode.NORMAL,
)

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
 * Complete VANTA FX Catalogue (60 effects across 6 categories),
 * 8 Signature VANTA combo presets, and 6 CC Studio presets + .cube LUT I/O.
 */
object VantaFxCatalog {

  val allEffects: List<FxCatalogEntry> = listOf(
    // 1. Camera & Movement (10)
    FxCatalogEntry("cam_impact_shake", "Impact Shake", FxCategory.CAMERA_MOVEMENT, "High-trauma damped impact shake"),
    FxCatalogEntry("cam_bass_shake", "Bass Shake", FxCategory.CAMERA_MOVEMENT, "Low-frequency bass punch oscillation"),
    FxCatalogEntry("cam_dir_shake", "Directional Shake", FxCategory.CAMERA_MOVEMENT, "Single-axis directional camera jolt"),
    FxCatalogEntry("cam_rot_shake", "Rotation Shake", FxCategory.CAMERA_MOVEMENT, "Roll-axis angular camera trauma"),
    FxCatalogEntry("cam_smooth_zoom", "Smooth Zoom", FxCategory.CAMERA_MOVEMENT, "Cubic ease-out optical zoom"),
    FxCatalogEntry("cam_zoom_punch", "Zoom Punch", FxCategory.CAMERA_MOVEMENT, "Fast attack punch-in with settle"),
    FxCatalogEntry("cam_whip_pan", "Whip Pan", FxCategory.CAMERA_MOVEMENT, "High-speed horizontal swipe blur"),
    FxCatalogEntry("cam_orbit", "Camera Orbit", FxCategory.CAMERA_MOVEMENT, "3D arc orbit around focal plane"),
    FxCatalogEntry("cam_3d_parallax", "3D Parallax", FxCategory.CAMERA_MOVEMENT, "Depth-shifted 3D push perspective"),
    FxCatalogEntry("cam_overshoot", "Overshoot Movement", FxCategory.CAMERA_MOVEMENT, "Elastic spring overshoot settle"),

    // 2. Velocity & Motion (10)
    FxCatalogEntry("vel_smooth_slow", "Smooth Slow Motion", FxCategory.VELOCITY_MOTION, "Blended slow-motion time stretch"),
    FxCatalogEntry("vel_optical_flow", "Optical Flow", FxCategory.VELOCITY_MOTION, "Motion-compensated frame synth"),
    FxCatalogEntry("vel_reverse_flow", "Reverse Flow", FxCategory.VELOCITY_MOTION, "Smooth reversed time ramp"),
    FxCatalogEntry("vel_bounce", "Velocity Bounce", FxCategory.VELOCITY_MOTION, "Beat-synced speed pump bounce"),
    FxCatalogEntry("vel_speed_ramp", "Speed Ramp", FxCategory.VELOCITY_MOTION, "Variable Bézier time curve"),
    FxCatalogEntry("vel_frame_blend", "Frame Blending", FxCategory.VELOCITY_MOTION, "Temporal cross-dissolve frames"),
    FxCatalogEntry("vel_dir_blur", "Directional Motion Blur", FxCategory.VELOCITY_MOTION, "Shutter-angle vector blur"),
    FxCatalogEntry("vel_echo_trails", "Echo Trails", FxCategory.VELOCITY_MOTION, "Temporal ghosting afterimage trails", defaultBlend = BlendMode.SCREEN),
    FxCatalogEntry("vel_time_freeze", "Time Freeze", FxCategory.VELOCITY_MOTION, "Instant frame hold lock"),
    FxCatalogEntry("vel_stutter", "Stutter Frames", FxCategory.VELOCITY_MOTION, "Rhythmic stepped frame hold"),

    // 3. Lighting & Energy (10)
    FxCatalogEntry("lit_deep_glow", "Deep Glow", FxCategory.LIGHTING_ENERGY, "Physically falloff highlight bloom", defaultBlend = BlendMode.ADD),
    FxCatalogEntry("lit_anime_aura", "Anime Aura", FxCategory.LIGHTING_ENERGY, "Edge-lit chromatic energy halo", defaultBlend = BlendMode.SCREEN),
    FxCatalogEntry("lit_white_flash", "White Flash", FxCategory.LIGHTING_ENERGY, "Beat exposure impact flash", defaultBlend = BlendMode.ADD),
    FxCatalogEntry("lit_rgb_flash", "RGB Flash", FxCategory.LIGHTING_ENERGY, "Prismatic RGB impact pulse", defaultBlend = BlendMode.ADD),
    FxCatalogEntry("lit_light_rays", "Light Rays", FxCategory.LIGHTING_ENERGY, "Volumetric radial god rays", defaultBlend = BlendMode.SCREEN),
    FxCatalogEntry("lit_optical_flare", "Optical Flare", FxCategory.LIGHTING_ENERGY, "Anamorphic streak lens flare", defaultBlend = BlendMode.ADD),
    FxCatalogEntry("lit_neon_glow", "Neon Glow", FxCategory.LIGHTING_ENERGY, "High-saturation edge neon bloom", defaultBlend = BlendMode.SCREEN),
    FxCatalogEntry("lit_highlight_bloom", "Highlight Bloom", FxCategory.LIGHTING_ENERGY, "Soft specular highlight bleed", defaultBlend = BlendMode.SCREEN),
    FxCatalogEntry("lit_energy_burst", "Energy Burst", FxCategory.LIGHTING_ENERGY, "Radial shock emission flash", defaultBlend = BlendMode.ADD),
    FxCatalogEntry("lit_flicker", "Flicker", FxCategory.LIGHTING_ENERGY, "High-frequency exposure strobe"),

    // 4. Distortion & Glitch (10)
    FxCatalogEntry("dst_rgb_split", "RGB Split", FxCategory.DISTORTION_GLITCH, "Horizontal & radial RGB channel split"),
    FxCatalogEntry("dst_chromatic", "Chromatic Aberration", FxCategory.DISTORTION_GLITCH, "Lens fringe dispersion"),
    FxCatalogEntry("dst_ripple", "Ripple Distortion", FxCategory.DISTORTION_GLITCH, "GPU radial wave displacement"),
    FxCatalogEntry("dst_shockwave", "Shockwave", FxCategory.DISTORTION_GLITCH, "Expanding ring refraction wave"),
    FxCatalogEntry("dst_heat_haze", "Heat Haze", FxCategory.DISTORTION_GLITCH, "Turbulent thermal shimmer warp"),
    FxCatalogEntry("dst_wave_warp", "Wave Warp", FxCategory.DISTORTION_GLITCH, "Sinusoidal scanline wave warp"),
    FxCatalogEntry("dst_twitch", "Twitch", FxCategory.DISTORTION_GLITCH, "Random slide, scale & flicker bursts"),
    FxCatalogEntry("dst_digital_glitch", "Digital Glitch", FxCategory.DISTORTION_GLITCH, "Block tear & chroma scanlines"),
    FxCatalogEntry("dst_displacement", "Displacement", FxCategory.DISTORTION_GLITCH, "Procedural luma UV displacement"),
    FxCatalogEntry("dst_feedback_tunnel", "Feedback Tunnel", FxCategory.DISTORTION_GLITCH, "Recursive zoom echo tunnel"),

    // 5. Colour Correction & Texture (10)
    FxCatalogEntry("cc_rgb_curves", "RGB Curves", FxCategory.COLOR_TEXTURE, "Channel spline contrast & roll-off"),
    FxCatalogEntry("cc_hsl", "HSL", FxCategory.COLOR_TEXTURE, "Selective hue/saturation/luma shift"),
    FxCatalogEntry("cc_wheels", "Colour Wheels", FxCategory.COLOR_TEXTURE, "Lift, Gamma, and Gain 3-way balance"),
    FxCatalogEntry("cc_film_emulation", "Film Emulation", FxCategory.COLOR_TEXTURE, "35mm celluloid tone curve"),
    FxCatalogEntry("cc_film_grain", "Film Grain", FxCategory.COLOR_TEXTURE, "Organic fine silver-halide grain"),
    FxCatalogEntry("cc_halftone", "Halftone", FxCategory.COLOR_TEXTURE, "Manga/print dot screen texture"),
    FxCatalogEntry("cc_sharpen", "Sharpen", FxCategory.COLOR_TEXTURE, "Edge micro-contrast unsharp mask"),
    FxCatalogEntry("cc_denoise", "Denoise", FxCategory.COLOR_TEXTURE, "Chroma & luma noise smoothing"),
    FxCatalogEntry("cc_diffusion", "Diffusion", FxCategory.COLOR_TEXTURE, "Pro-Mist halation & highlight veil"),
    FxCatalogEntry("cc_vignette", "Vignette", FxCategory.COLOR_TEXTURE, "Optical peripheral edge falloff"),

    // 6. Transitions (10)
    FxCatalogEntry("trn_spin", "Spin Transition", FxCategory.TRANSITIONS, "360° rotational whip cut"),
    FxCatalogEntry("trn_zoom", "Zoom Transition", FxCategory.TRANSITIONS, "Hyper-zoom push cut"),
    FxCatalogEntry("trn_whip", "Whip Transition", FxCategory.TRANSITIONS, "Directional directional-blur slide cut"),
    FxCatalogEntry("trn_glitch", "Glitch Transition", FxCategory.TRANSITIONS, "Chroma-tear digital cut"),
    FxCatalogEntry("trn_mask_reveal", "Mask Reveal", FxCategory.TRANSITIONS, "Wipe reveal matte transition"),
    FxCatalogEntry("trn_flash_cut", "Flash Cut", FxCategory.TRANSITIONS, "Overexposed flash cut"),
    FxCatalogEntry("trn_slide", "Slide Transition", FxCategory.TRANSITIONS, "Eased frame push transition"),
    FxCatalogEntry("trn_jaws", "Jaws Transition", FxCategory.TRANSITIONS, "Dual vertical shutter split"),
    FxCatalogEntry("trn_noise_wipe", "Noise Gradient Wipe", FxCategory.TRANSITIONS, "Organic fractal dissolve wipe"),
    FxCatalogEntry("trn_liquid", "Liquid Transition", FxCategory.TRANSITIONS, "Fluid ripple morph cut"),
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
