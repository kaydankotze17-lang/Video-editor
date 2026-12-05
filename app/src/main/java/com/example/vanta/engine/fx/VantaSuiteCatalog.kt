package com.example.vanta.engine.fx

import com.example.vanta.core.model.AnimeAuraColor
import com.example.vanta.core.model.AnimeParticleTheme
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.VelocityPreset

enum class FxSuite(val label: String) {
  CAPCUT("CapCut"),
  ALIGHT_MOTION("Alight Motion"),
  AFTER_EFFECTS("After Effects"),
}

data class StudioSuiteFeature(
  val id: String,
  val suite: FxSuite,
  val name: String,
  val group: String,
  val description: String,
  val effectIds: List<String> = emptyList(),
  val ccPresetName: String? = null,
  val colorDelta: ColorAdjustments? = null,
  val cameraPreset: CameraMovementPreset? = null,
  val velocityPreset: VelocityPreset? = null,
  val forceReverse: Boolean? = null,
  val rippleStyle: RippleStyle? = null,
  val nodeTypes: List<CompositorNodeType> = emptyList(),
  val animeBoost: AnimeStyleConfig? = null,
  val smartSharpen: Float = 0f,
)

private fun cc(
  id: String,
  name: String,
  group: String,
  desc: String,
  fx: List<String> = emptyList(),
  ccPreset: String? = null,
  color: ColorAdjustments? = null,
  cam: CameraMovementPreset? = null,
  vel: VelocityPreset? = null,
  rev: Boolean? = null,
  rip: RippleStyle? = null,
  nodes: List<CompositorNodeType> = emptyList(),
  anime: AnimeStyleConfig? = null,
  sharpen: Float = 0f,
) = StudioSuiteFeature(id, FxSuite.CAPCUT, name, group, desc, fx, ccPreset, color, cam, vel, rev, rip, nodes, anime, sharpen)

private fun am(
  id: String,
  name: String,
  group: String,
  desc: String,
  fx: List<String> = emptyList(),
  ccPreset: String? = null,
  color: ColorAdjustments? = null,
  cam: CameraMovementPreset? = null,
  vel: VelocityPreset? = null,
  rev: Boolean? = null,
  rip: RippleStyle? = null,
  nodes: List<CompositorNodeType> = emptyList(),
  anime: AnimeStyleConfig? = null,
  sharpen: Float = 0f,
) = StudioSuiteFeature(id, FxSuite.ALIGHT_MOTION, name, group, desc, fx, ccPreset, color, cam, vel, rev, rip, nodes, anime, sharpen)

private fun ae(
  id: String,
  name: String,
  group: String,
  desc: String,
  fx: List<String> = emptyList(),
  ccPreset: String? = null,
  color: ColorAdjustments? = null,
  cam: CameraMovementPreset? = null,
  vel: VelocityPreset? = null,
  rev: Boolean? = null,
  rip: RippleStyle? = null,
  nodes: List<CompositorNodeType> = emptyList(),
  anime: AnimeStyleConfig? = null,
  sharpen: Float = 0f,
) = StudioSuiteFeature(id, FxSuite.AFTER_EFFECTS, name, group, desc, fx, ccPreset, color, cam, vel, rev, rip, nodes, anime, sharpen)

/**
 * 150 Offline Pro Editing Presets & Motion Tools (50 CapCut + 50 Alight Motion + 50 After Effects)
 * compiled directly into VANTA's single unified engine.
 */
object VantaSuiteCatalog {

  val capcutFeatures: List<StudioSuiteFeature> = listOf(
    // Velocity & Slow-Mo & Reverse (10)
    cc("cc_auto_vel", "Auto Velocity", "Velocity", "Beat-snapped speed punch curve", fx = listOf("vel_speed_ramp", "vel_dir_blur"), vel = VelocityPreset.PHONK_VELOCITY),
    cc("cc_hero_ramp", "Hero Ramp", "Velocity", "CapCut hero fast-slow-fast drop", fx = listOf("vel_speed_ramp", "vel_optical_flow"), vel = VelocityPreset.CAPCUT_HERO),
    cc("cc_montage_ramp", "Montage Ramp", "Velocity", "Dual rhythm montage speed ramp", fx = listOf("vel_bounce", "vel_optical_flow"), vel = VelocityPreset.CAPCUT_MONTAGE),
    cc("cc_bullet_ramp", "Bullet Time Ramp", "Velocity", "Ultra slow middle punch", fx = listOf("vel_optical_flow"), vel = VelocityPreset.TWIXTOR_OPTICAL_SLOW),
    cc("cc_smooth_slow_05", "Smooth Slow-Mo 0.5x", "Slow-Mo", "Optical-flow 0.5x buttery stretch", fx = listOf("vel_smooth_slow", "vel_optical_flow"), vel = VelocityPreset.SMOOTH_SLOW_MO),
    cc("cc_optical_025", "Optical Flow 0.25x", "Slow-Mo", "Ultra slow-mo blended motion", fx = listOf("vel_optical_flow", "vel_frame_blend"), vel = VelocityPreset.TWIXTOR_OPTICAL_SLOW),
    cc("cc_smooth_reverse", "Smooth Reverse", "Reverse", "Silky reversed optical playback", fx = listOf("vel_reverse_flow", "vel_optical_flow"), vel = VelocityPreset.REVERSE_OPTICAL_SLOW, rev = true),
    cc("cc_reverse_whip", "Reverse Whip Cut", "Reverse", "Reversed whip entry to drop", fx = listOf("vel_reverse_flow", "trn_whip"), cam = CameraMovementPreset.WHIP_PAN, vel = VelocityPreset.REVERSE_WHIP, rev = true),
    cc("cc_flash_in_vel", "Flash In Velocity", "Velocity", "Exposure burst + speed ramp", fx = listOf("lit_white_flash", "vel_speed_ramp"), vel = VelocityPreset.IMPACT_RAMP),
    cc("cc_jump_cut_pulse", "Jump Cut Pulse", "Velocity", "Beat-bounce speed rhythm", fx = listOf("vel_bounce", "vel_stutter"), vel = VelocityPreset.VELOCITY_BOUNCE),

    // Viral Effects (15)
    cc("cc_diamond_zoom", "Diamond Zoom", "Effects", "Soft prism zoom halo pulse", fx = listOf("cam_smooth_zoom", "lit_highlight_bloom"), cam = CameraMovementPreset.SMOOTH_ZOOM),
    cc("cc_playa", "Playa Glow", "Effects", "Warm highlight sheen & bloom", fx = listOf("lit_deep_glow", "cc_diffusion"), ccPreset = "Golden Aura"),
    cc("cc_holo_chrome", "Holo Chrome", "Effects", "Prismatic chromatic edge sheen", fx = listOf("dst_chromatic", "lit_rgb_flash")),
    cc("cc_3d_zoom_pro", "3D Zoom Pro", "Effects", "Depth push + parallax swing", fx = listOf("cam_3d_parallax", "cam_smooth_zoom"), cam = CameraMovementPreset.PARALLAX_3D),
    cc("cc_cam_shake", "Camera Shake", "Effects", "Handheld beat impact jolt", fx = listOf("cam_impact_shake"), cam = CameraMovementPreset.CAMERA_SHAKE),
    cc("cc_white_flash", "White Flash", "Effects", "Clean beat exposure flash", fx = listOf("lit_white_flash")),
    cc("cc_halo_aura", "Halo Aura", "Effects", "Glowing neon edge aura", fx = listOf("lit_anime_aura", "lit_neon_glow"), anime = AnimeStyleConfig(auraColor = AnimeAuraColor.CYAN, auraIntensity = 0.7f)),
    cc("cc_edge_glow", "Edge Glow", "Effects", "Crisp neon rim lighting", fx = listOf("lit_neon_glow", "cc_sharpen"), sharpen = 0.4f),
    cc("cc_playful_blur", "Playful Blur", "Effects", "Soft dream glow diffusion", fx = listOf("cc_diffusion", "vel_dir_blur"), nodes = listOf(CompositorNodeType.BLUR)),
    cc("cc_motion_trails", "Motion Trails", "Effects", "Afterimage echo smear", fx = listOf("vel_echo_trails", "vel_dir_blur")),
    cc("cc_beat_drop", "Beat Drop Punch", "Effects", "Zoom slam + bass trauma", fx = listOf("cam_zoom_punch", "cam_bass_shake", "lit_white_flash"), cam = CameraMovementPreset.IMPACT_ZOOM),
    cc("cc_rebound_swing", "Rebound Swing", "Effects", "Elastic pendular camera swing", fx = listOf("cam_overshoot", "cam_rot_shake"), cam = CameraMovementPreset.VELOCITY_CAMERA),
    cc("cc_rgb_strobe", "RGB Strobe", "Effects", "Split flash strobe pulse", fx = listOf("dst_rgb_split", "lit_flicker")),
    cc("cc_shock_ring", "Shock Ring", "Effects", "Radial shockwave burst", fx = listOf("dst_shockwave"), rip = RippleStyle.SHOCKWAVE),
    cc("cc_tunnel_zoom", "Feedback Tunnel", "Effects", "Recursive zoom echo loop", fx = listOf("dst_feedback_tunnel", "cam_smooth_zoom")),

    // Retro / DV & Color Filters (13)
    cc("cc_vhs_2", "VHS II Retro", "Retro & DV", "90s tape tracking + grain", fx = listOf("cc_film_grain", "dst_chromatic"), anime = AnimeStyleConfig(vhsRetro = 0.65f)),
    cc("cc_90s_cam", "90s Camcorder", "Retro & DV", "Play SP tape OSD & warm haze", fx = listOf("cc_film_emulation", "cc_film_grain"), anime = AnimeStyleConfig(vhsRetro = 0.8f)),
    cc("cc_dv_stamp", "DV Date Stamp", "Retro & DV", "Vintage camcorder vignette", fx = listOf("cc_vignette", "cc_film_grain"), anime = AnimeStyleConfig(vhsRetro = 0.55f)),
    cc("cc_16mm_grain", "16mm Film Grain", "Retro & DV", "Celluloid curve + grain", fx = listOf("cc_film_emulation", "cc_film_grain")),
    cc("cc_film_mist", "Black Pro-Mist", "Retro & DV", "Halation highlight veil", fx = listOf("cc_diffusion", "lit_highlight_bloom")),
    cc("cc_clear_crisp", "Clear Crisp", "Filters", "Clean punchy contrast & sharp", fx = listOf("cc_sharpen"), color = ColorAdjustments(contrast = 1.18f, saturation = 1.14f, vibrance = 0.25f, presetName = "Clear Crisp"), sharpen = 0.65f),
    cc("cc_teal_orange", "Teal & Orange", "Filters", "Blockbuster dual-tone color", fx = listOf("cc_wheels"), ccPreset = "Cold Blood"),
    cc("cc_tokyo_night", "Tokyo Night", "Filters", "Cool neon violet night shadows", fx = listOf("cc_hsl", "lit_neon_glow"), ccPreset = "Purple Haze"),
    cc("cc_miami_neon", "Miami Neon", "Filters", "Vibrant magenta-cyan pop", fx = listOf("cc_hsl"), ccPreset = "Ultra Vibrant"),
    cc("cc_nordic_cold", "Nordic Cold", "Filters", "Crisp desaturated winter slate", fx = listOf("cc_rgb_curves"), color = ColorAdjustments(saturation = 0.72f, contrast = 1.24f, temperature = -0.4f, presetName = "Nordic Cold")),
    cc("cc_noir_dark", "Noir Dark", "Filters", "Deep blacks dramatic grade", fx = listOf("cc_vignette"), ccPreset = "Dark Anime"),
    cc("cc_kodak_gold", "Kodak Gold", "Filters", "Warm sunlit 35mm film tones", fx = listOf("cc_film_emulation"), ccPreset = "Golden Aura"),
    cc("cc_manga_frame", "Manga Frame", "Filters", "Halftone ink + letterbox frame", fx = listOf("cc_halftone"), anime = AnimeStyleConfig(mangaInk = 0.7f, letterboxRatio = 0.45f)),

    // Transitions & Enhance (12)
    cc("cc_trn_pull_in", "Pull In Cut", "Transitions", "Hyper-zoom inward cut", fx = listOf("trn_zoom", "cam_smooth_zoom"), cam = CameraMovementPreset.DOLLY_IN),
    cc("cc_trn_whip_slide", "Whip Slide", "Transitions", "Directional blur swipe cut", fx = listOf("trn_whip", "vel_dir_blur"), cam = CameraMovementPreset.WHIP_PAN),
    cc("cc_trn_spin_cut", "Spin Cut", "Transitions", "360 rotational momentum cut", fx = listOf("trn_spin", "cam_rot_shake")),
    cc("cc_trn_mix", "Mix Dissolve", "Transitions", "Soft luminous blend cut", fx = listOf("trn_noise_wipe", "cc_diffusion")),
    cc("cc_trn_glitch", "Glitch Cut", "Transitions", "Digital tear transition", fx = listOf("trn_glitch", "dst_digital_glitch")),
    cc("cc_trn_jaws", "Jaws Reveal", "Transitions", "Dual shutter split cut", fx = listOf("trn_jaws")),
    cc("cc_trn_liquid", "Liquid Morph", "Transitions", "Fluid water wave transition", fx = listOf("trn_liquid", "dst_ripple"), rip = RippleStyle.WATER),
    cc("cc_uhd_sharpen", "UHD Enhance", "Enhance", "Smart sharpen + detail + deband", fx = listOf("cc_sharpen", "cc_denoise"), sharpen = 0.85f),
    cc("cc_clear_denoise", "Clean Denoise", "Enhance", "Smooth chroma/luma denoise", fx = listOf("cc_denoise")),
    cc("cc_contrast_pop", "Contrast Pop", "Enhance", "Crisp HDR clarity lift", fx = listOf("cc_rgb_curves", "cc_sharpen"), color = ColorAdjustments(contrast = 1.32f, whites = 0.14f, blacks = -0.14f, presetName = "Contrast Pop")),
    cc("cc_letterbox_239", "Cinema 2.39:1", "Enhance", "Widescreen anamorphic bars", anime = AnimeStyleConfig(letterboxRatio = 0.65f)),
    cc("cc_halation_pro", "Halation Pro", "Enhance", "Warm red film edge glow", fx = listOf("cc_diffusion", "lit_deep_glow")),
  )

  val alightMotionFeatures: List<StudioSuiteFeature> = listOf(
    // Graphs & Springs (10)
    am("am_elastic_ease", "Elastic Ease Graph", "Motion Graph", "Bouncy Alight elastic velocity curve", fx = listOf("cam_overshoot", "vel_speed_ramp"), vel = VelocityPreset.ALIGHT_ELASTIC),
    am("am_overshoot", "Overshoot Bounce", "Motion Graph", "Spring settle overshoot curve", fx = listOf("cam_overshoot"), nodes = listOf(CompositorNodeType.SPRING_MOTION, CompositorNodeType.SCALE_NODE)),
    am("am_expo_slam", "Expo Out Slam", "Motion Graph", "Snap ease-out punch arrival", fx = listOf("cam_zoom_punch"), cam = CameraMovementPreset.IMPACT_ZOOM, nodes = listOf(CompositorNodeType.EASE_OUT)),
    am("am_cubic_snap", "Cubic Snap Curve", "Motion Graph", "Snappy Alight Bezier S-curve", fx = listOf("vel_speed_ramp"), vel = VelocityPreset.SPEED_PUNCH, nodes = listOf(CompositorNodeType.BEZIER_CURVE)),
    am("am_spring_settle", "Spring Physics", "Motion Graph", "Natural spring oscillation", nodes = listOf(CompositorNodeType.SPRING_MOTION)),
    am("am_smooth_rev", "AM Smooth Reverse", "Reverse", "Reversed Alight curve + flow", fx = listOf("vel_reverse_flow", "vel_optical_flow"), vel = VelocityPreset.REVERSE_OPTICAL_SLOW, rev = true),
    am("am_optical_slow", "AM Optical Slow", "Slow-Mo", "0.25x fluid curve + blur", fx = listOf("vel_optical_flow", "vel_dir_blur"), vel = VelocityPreset.TWIXTOR_OPTICAL_SLOW),
    am("am_boomerang", "AM Ping-Pong Loop", "Motion Graph", "Forward-reverse seamless bounce", fx = listOf("vel_bounce"), vel = VelocityPreset.BOOMERANG, nodes = listOf(CompositorNodeType.PING_PONG)),
    am("am_freeze_hold", "Frame Hold Lock", "Motion Graph", "Freeze pose mid-motion", fx = listOf("vel_time_freeze"), vel = VelocityPreset.TIME_FREEZE),
    am("am_time_remap_node", "Time Remap Graph", "Motion Graph", "Custom graph speed curve node", fx = listOf("vel_speed_ramp"), nodes = listOf(CompositorNodeType.TIME_REMAP)),

    // Warps, Tiles & Transforms (15)
    am("am_tiles_mirror", "Tiles Mirror Overscan", "Warps & Motion", "Mirror-edge padding for shakes", cam = CameraMovementPreset.CAMERA_SHAKE, nodes = listOf(CompositorNodeType.TRANSFORM_2D, CompositorNodeType.POS_XYZ)),
    am("am_pinch_bulge", "Pinch / Bulge Warp", "Warps & Motion", "Radial lens bulge impact", fx = listOf("dst_shockwave"), rip = RippleStyle.IMPACT),
    am("am_swirl_twirl", "Swirl Twirl", "Warps & Motion", "Vortex spiral twist ripple", fx = listOf("dst_ripple", "trn_spin"), rip = RippleStyle.REALITY),
    am("am_wave_warp", "Wave Warp", "Warps & Motion", "Fluid sinusoidal displacement", fx = listOf("dst_wave_warp"), rip = RippleStyle.WAVE_WARP, nodes = listOf(CompositorNodeType.WAVE_WARP)),
    am("am_fractal_warp", "Fractal Warp", "Warps & Motion", "Organic turbulent drift warp", fx = listOf("dst_displacement"), nodes = listOf(CompositorNodeType.DISPLACEMENT)),
    am("am_circular_rip", "Circular Ripple", "Warps & Motion", "Concentric ring water ripple", fx = listOf("dst_ripple"), rip = RippleStyle.WATER, nodes = listOf(CompositorNodeType.RIPPLE)),
    am("am_rand_disp", "Random Displace", "Warps & Motion", "Jitter noise displacement", fx = listOf("dst_displacement", "dst_twitch"), nodes = listOf(CompositorNodeType.NOISE_GEN)),
    am("am_polar_coords", "Polar Lens", "Warps & Motion", "Circular tunnel warp coordinates", fx = listOf("dst_feedback_tunnel"), rip = RippleStyle.INFINITE),
    am("am_strip_repeat", "Strip Repeat", "Warps & Motion", "Sliced rhythmic scan strips", fx = listOf("dst_digital_glitch")),
    am("am_oscillate", "Oscillate Float", "Warps & Motion", "Smooth floating wave motion", nodes = listOf(CompositorNodeType.OSCILLATOR, CompositorNodeType.POS_XYZ)),
    am("am_swing_pend", "Swing Pendulum", "Warps & Motion", "Gentle tilt pendulum sway", cam = CameraMovementPreset.VELOCITY_CAMERA, nodes = listOf(CompositorNodeType.ROT_XYZ)),
    am("am_pulse_size", "Pulse Scale", "Warps & Motion", "Beat-synced scale thump", fx = listOf("cam_bass_shake"), anime = AnimeStyleConfig(beatPulseStrength = 0.7f)),
    am("am_spin_rot", "Spin Rotation", "Warps & Motion", "Continuous or whip Z-spin", fx = listOf("cam_rot_shake", "trn_spin")),
    am("am_orbit_3d", "3D Camera Orbit", "Warps & Motion", "Spatial X/Y/Z arc orbit", fx = listOf("cam_orbit", "cam_3d_parallax"), cam = CameraMovementPreset.ORBIT, nodes = listOf(CompositorNodeType.CAMERA_ORBIT)),
    am("am_parallax_push", "Parallax Null Push", "Warps & Motion", "3D depth layer push", fx = listOf("cam_3d_parallax"), cam = CameraMovementPreset.PARALLAX_3D, nodes = listOf(CompositorNodeType.PARALLAX_NODE)),

    // Color, Blurs, Glows & Stylized (25)
    am("am_hue_cycle", "Hue Shift Cycle", "Color & Key", "Prismatic hue spectrum rotate", fx = listOf("cc_hsl"), color = ColorAdjustments(hueShift = 42f, saturation = 1.35f, presetName = "Hue Shift")),
    am("am_exp_gamma", "Exposure / Gamma Flash", "Color & Key", "Punchy gamma impact flash", fx = listOf("lit_white_flash", "cc_rgb_curves")),
    am("am_vignette_burn", "Vignette Burn", "Color & Key", "Deep edge focus burn", fx = listOf("cc_vignette"), nodes = listOf(CompositorNodeType.VIGNETTE)),
    am("am_rgb_remap", "Channel Remap RGB", "Color & Key", "Stylized color split remap", fx = listOf("dst_rgb_split", "cc_wheels")),
    am("am_mono_ink", "Manga Mono Ink", "Color & Key", "High-contrast B&W ink look", color = ColorAdjustments(saturation = 0.08f, contrast = 1.5f, presetName = "Mono Ink"), anime = AnimeStyleConfig(mangaInk = 0.75f)),
    am("am_motion_blur", "Motion Blur", "Blur & Edge", "Shutter vector frame blur", fx = listOf("vel_dir_blur"), nodes = listOf(CompositorNodeType.MOTION_BLUR)),
    am("am_dir_blur", "Directional Blur", "Blur & Edge", "Fast whip pan directional blur", fx = listOf("vel_dir_blur", "cam_whip_pan"), nodes = listOf(CompositorNodeType.DIRECTIONAL_BLUR)),
    am("am_radial_blur", "Radial Zoom Blur", "Blur & Edge", "Center zoom streak blur", fx = listOf("cam_zoom_punch", "vel_dir_blur")),
    am("am_soft_box_blur", "Gaussian Soft Blur", "Blur & Edge", "Smooth glow base blur", fx = listOf("cc_diffusion"), nodes = listOf(CompositorNodeType.GAUSSIAN_BLUR)),
    am("am_chroma_ab", "Chromatic Aberration", "Blur & Edge", "Lens dispersion edge fringe", fx = listOf("dst_chromatic"), nodes = listOf(CompositorNodeType.CHROMATIC_ABERRATION)),
    am("am_deep_glow", "Deep Glow", "Glow & FX", "Multi-radius falloff glow", fx = listOf("lit_deep_glow"), nodes = listOf(CompositorNodeType.DEEP_GLOW)),
    am("am_long_shadow", "Long Shadow Depth", "Glow & FX", "Dark vignette + lift contrast", fx = listOf("cc_vignette", "cc_sharpen")),
    am("am_stroke_contour", "Stroke Rim Contour", "Glow & FX", "Electric anime outline", fx = listOf("lit_anime_aura", "cc_sharpen"), anime = AnimeStyleConfig(auraIntensity = 0.75f)),
    am("am_neon_edge", "Neon Glow Edge", "Glow & FX", "High-energy neon rim bleed", fx = listOf("lit_neon_glow", "lit_deep_glow")),
    am("am_flicker_strobe", "Flicker Strobe", "Glow & FX", "Rapid opacity flash flicker", fx = listOf("lit_flicker")),
    am("am_highlight_bloom", "Highlight Bloom", "Glow & FX", "Specular white bleed glow", fx = listOf("lit_highlight_bloom")),
    am("am_energy_aura", "Energy Aura Burst", "Glow & FX", "Shonen power-up halo", fx = listOf("lit_energy_burst", "lit_anime_aura"), anime = AnimeStyleConfig(auraColor = AnimeAuraColor.GOLD, auraIntensity = 0.85f)),
    am("am_shockwave", "Shockwave Ring", "Glow & FX", "Refractive pulse shockwave", fx = listOf("dst_shockwave", "lit_white_flash"), rip = RippleStyle.SHOCKWAVE, nodes = listOf(CompositorNodeType.SHOCKWAVE)),
    am("am_echo_ghost", "Echo Afterimage", "Glow & FX", "Ghost trail frame echo", fx = listOf("vel_echo_trails"), nodes = listOf(CompositorNodeType.ECHO_TRAILS)),
    am("am_turb_disp", "Turbulent Displace", "Glow & FX", "Heat & wave organic edge bend", fx = listOf("dst_heat_haze"), rip = RippleStyle.HEAT),
    am("am_halftone", "Halftone Screen", "Glow & FX", "Comic dot grid texture", fx = listOf("cc_halftone"), nodes = listOf(CompositorNodeType.HALFTONE)),
    am("am_crt_scan", "CRT Scanlines", "Glow & FX", "Retro monitor scanline weave", fx = listOf("cc_film_grain", "dst_chromatic"), anime = AnimeStyleConfig(vhsRetro = 0.6f)),
    am("am_light_streaks", "Anamorphic Streaks", "Glow & FX", "Horizontal flare streaks", fx = listOf("lit_optical_flare", "lit_light_rays")),
    am("am_speed_lines", "Anime Speed Lines", "Glow & FX", "Radial action focus streaks", anime = AnimeStyleConfig(speedLines = 0.8f)),
    am("am_kaleidoscope", "Prism Mirror Split", "Glow & FX", "Multi-channel RGB prism split", fx = listOf("dst_rgb_split", "dst_feedback_tunnel"), rip = RippleStyle.DOUBLE),
  )

  val afterEffectsFeatures: List<StudioSuiteFeature> = listOf(
    // Timewarp & Twixtor & Reverse (10)
    ae("ae_twixtor_025", "Twixtor Pro 0.25x", "Time & Twixtor", "Motion-vector optical slow-mo", fx = listOf("vel_optical_flow", "vel_smooth_slow", "vel_dir_blur"), vel = VelocityPreset.TWIXTOR_OPTICAL_SLOW),
    ae("ae_timewarp", "AE Timewarp Feather", "Time & Twixtor", "Bezier optical timewarp + blur", fx = listOf("vel_optical_flow", "vel_speed_ramp"), vel = VelocityPreset.AE_TIMEWARP),
    ae("ae_smooth_reverse", "Smooth Time Reverse", "Time & Twixtor", "Optical-flow smooth backward time", fx = listOf("vel_reverse_flow", "vel_optical_flow"), vel = VelocityPreset.REVERSE_OPTICAL_SLOW, rev = true),
    ae("ae_reverse_whip", "Reverse Whip Ramp", "Time & Twixtor", "Reversed whip entry velocity", fx = listOf("vel_reverse_flow", "vel_dir_blur", "trn_whip"), cam = CameraMovementPreset.WHIP_PAN, vel = VelocityPreset.REVERSE_WHIP, rev = true),
    ae("ae_time_disp", "Time Displacement", "Time & Twixtor", "Luma-offset echo slice", fx = listOf("vel_echo_trails", "dst_displacement")),
    ae("ae_posterize_12", "Posterize Time 12fps", "Time & Twixtor", "Anime stepped 2s cadence", fx = listOf("vel_stutter")),
    ae("ae_frame_blend", "Pixel Motion Blend", "Time & Twixtor", "Frame-blended ultra slow transition", fx = listOf("vel_frame_blend", "vel_optical_flow"), vel = VelocityPreset.CINEMATIC_RAMP),
    ae("ae_speed_graph", "Speed Graph S-Curve", "Time & Twixtor", "Smooth cubic speed bell ramp", fx = listOf("vel_speed_ramp"), vel = VelocityPreset.IMPACT_RAMP),
    ae("ae_ramp_slam", "Ramp Impact Slam", "Time & Twixtor", "Phonk multi-drop speed graph", fx = listOf("vel_speed_ramp", "cam_zoom_punch"), vel = VelocityPreset.PHONK_VELOCITY),
    ae("ae_time_freeze", "Freeze Frame Hold", "Time & Twixtor", "Pin frame for impact callout", fx = listOf("vel_time_freeze"), vel = VelocityPreset.TIME_FREEZE),

    // Sapphire & Boris CC (15)
    ae("ae_s_shake", "S_Shake Trauma", "Sapphire FX", "Multi-octave damped camera shake", fx = listOf("cam_impact_shake", "vel_dir_blur"), cam = CameraMovementPreset.CAMERA_SHAKE, nodes = listOf(CompositorNodeType.CAMERA_SHAKE)),
    ae("ae_s_glow", "S_Glow Radiance", "Sapphire FX", "Atmospheric high-radius glow", fx = listOf("lit_deep_glow"), nodes = listOf(CompositorNodeType.DEEP_GLOW)),
    ae("ae_s_blurmo", "S_BlurMoCurves", "Sapphire FX", "Z-dist motion curve whip", fx = listOf("vel_dir_blur", "cam_whip_pan"), cam = CameraMovementPreset.WHIP_PAN),
    ae("ae_s_flicker", "S_Flicker Strobe", "Sapphire FX", "Beat exposure flicker pulse", fx = listOf("lit_flicker")),
    ae("ae_s_halation", "S_Halation Warm", "Sapphire FX", "Red film highlight halation", fx = listOf("cc_diffusion", "lit_highlight_bloom")),
    ae("ae_s_rgbsplit", "S_RGBSplit", "Sapphire FX", "Channel offset RGB punch", fx = listOf("dst_rgb_split", "cam_impact_shake"), cam = CameraMovementPreset.RGB_IMPACT_SHAKE, nodes = listOf(CompositorNodeType.RGB_SPLIT)),
    ae("ae_cc_lens", "CC Lens Distortion", "Boris CC", "Wide-angle optical bow warp", fx = listOf("dst_shockwave", "cam_smooth_zoom"), rip = RippleStyle.IMPACT),
    ae("ae_cc_light_sweep", "CC Light Sweep", "Boris CC", "Diagonal volumetric light sweep", fx = listOf("lit_light_rays"), nodes = listOf(CompositorNodeType.LIGHT_RAYS)),
    ae("ae_cc_force_mb", "CC Force Motion Blur", "Boris CC", "Sub-frame vector motion blur", fx = listOf("vel_dir_blur"), nodes = listOf(CompositorNodeType.MOTION_BLUR)),
    ae("ae_cc_radial", "CC Radial Fast Blur", "Boris CC", "Center-out speed streak blur", fx = listOf("lit_light_rays", "cam_zoom_punch")),
    ae("ae_cc_jaws", "CC Jaws Split", "Boris CC", "Dual horizontal blade shutter", fx = listOf("trn_jaws")),
    ae("ae_cc_toner", "CC Toner Warm", "Boris CC", "Sepia-gold cinematic tone map", fx = listOf("cc_wheels"), ccPreset = "Golden Aura"),
    ae("ae_cc_vignette", "CC Vignette Focus", "Boris CC", "Dark studio periphery vignette", fx = listOf("cc_vignette"), nodes = listOf(CompositorNodeType.VIGNETTE)),
    ae("ae_optics_comp", "Optics Compensation", "Boris CC", "Reversed FOV fish-eye curve", fx = listOf("dst_chromatic", "cam_zoom_punch")),
    ae("ae_rsmb_pro", "RSMB Motion Vectors", "Boris CC", "Silky frame motion blur pass", fx = listOf("vel_dir_blur", "vel_optical_flow"), nodes = listOf(CompositorNodeType.MOTION_BLUR)),

    // Optics, Particles, Expressions & Film Looks (25)
    ae("ae_deep_glow", "Deep Glow AE", "Optics & Glow", "Inverse-square realistic bloom", fx = listOf("lit_deep_glow", "lit_highlight_bloom"), nodes = listOf(CompositorNodeType.DEEP_GLOW)),
    ae("ae_turb_displace", "Turbulent Displace", "Optics & Glow", "Fractal heat wave distortion", fx = listOf("dst_displacement", "dst_heat_haze"), rip = RippleStyle.HEAT, nodes = listOf(CompositorNodeType.DISPLACEMENT)),
    ae("ae_echo_after", "Echo Afterimage", "Optics & Glow", "Additive trail composite", fx = listOf("vel_echo_trails"), nodes = listOf(CompositorNodeType.ECHO_TRAILS)),
    ae("ae_part_sparks", "Particular Sparks", "Particles", "Rising ember sparks + aura", fx = listOf("lit_deep_glow"), anime = AnimeStyleConfig(particleTheme = AnimeParticleTheme.SPARKS, particleDensity = 0.8f), nodes = listOf(CompositorNodeType.PARTICLE_GENERATOR)),
    ae("ae_part_sakura", "Particular Sakura", "Particles", "Drifting anime blossom petals", anime = AnimeStyleConfig(particleTheme = AnimeParticleTheme.SAKURA, particleDensity = 0.75f), nodes = listOf(CompositorNodeType.PARTICLE_GENERATOR)),
    ae("ae_part_snow", "Particular Snow", "Particles", "Atmospheric snow & dust motes", anime = AnimeStyleConfig(particleTheme = AnimeParticleTheme.SNOW, particleDensity = 0.75f), nodes = listOf(CompositorNodeType.PARTICLE_GENERATOR)),
    ae("ae_part_rain", "Particular Rain", "Particles", "Cinematic slanted rain streaks", anime = AnimeStyleConfig(particleTheme = AnimeParticleTheme.RAIN, particleDensity = 0.8f), nodes = listOf(CompositorNodeType.PARTICLE_GENERATOR)),
    ae("ae_starglow", "Trapcode StarGlow", "Optics & Glow", "Cross-streak specular flare", fx = listOf("lit_optical_flare", "lit_deep_glow")),
    ae("ae_magic_bullet", "Magic Bullet Looks", "Film Looks", "Rich filmic contrast & halation", fx = listOf("cc_film_emulation", "cc_diffusion", "cc_vignette"), ccPreset = "Purple Haze"),
    ae("ae_lumetri_steel", "Lumetri Cold Steel", "Film Looks", "Icy high-contrast cinema grade", fx = listOf("cc_rgb_curves", "cc_sharpen"), ccPreset = "Cold Blood"),
    ae("ae_lumetri_gold", "Lumetri Golden Film", "Film Looks", "Warm anamorphic highlight lift", fx = listOf("cc_wheels"), ccPreset = "Golden Aura"),
    ae("ae_lumetri_noir", "Lumetri Dark Noir", "Film Looks", "Crushed shadows thriller look", fx = listOf("cc_vignette", "cc_rgb_curves"), ccPreset = "Dark Anime"),
    ae("ae_null_3d_cam", "Null 3D Camera Rig", "3D & Expr", "Null-driven 3D parallax camera", fx = listOf("cam_3d_parallax"), cam = CameraMovementPreset.PARALLAX_3D, nodes = listOf(CompositorNodeType.TRANSFORM_3D)),
    ae("ae_3d_dolly", "3D Camera Dolly", "3D & Expr", "50mm smooth depth push-in", fx = listOf("cam_smooth_zoom"), cam = CameraMovementPreset.DOLLY_IN, nodes = listOf(CompositorNodeType.DOLLY_MOVEMENT)),
    ae("ae_wiggle_expr", "wiggle(14, 28) Expr", "3D & Expr", "Procedural trauma shake expression", fx = listOf("cam_impact_shake"), cam = CameraMovementPreset.CAMERA_SHAKE, nodes = listOf(CompositorNodeType.EXPRESSION_INPUT)),
    ae("ae_inertia_expr", "Inertia Bounce Expr", "3D & Expr", "Decay sine overshoot expression", fx = listOf("cam_overshoot"), nodes = listOf(CompositorNodeType.ELASTIC_MOTION)),
    ae("ae_beat_osc", "Beat Oscillator Expr", "3D & Expr", "BPM-synced expression driver", fx = listOf("cam_bass_shake"), nodes = listOf(CompositorNodeType.BEAT_DETECTION, CompositorNodeType.AUDIO_REACTIVE)),
    ae("ae_block_glitch", "Block Glitch Tear", "Optics & Glow", "RGB displacement scanline tear", fx = listOf("dst_digital_glitch", "dst_rgb_split")),
    ae("ae_saber_neon", "VideoCopilot Saber", "Optics & Glow", "High-voltage neon edge aura", fx = listOf("lit_neon_glow", "lit_anime_aura", "lit_deep_glow"), anime = AnimeStyleConfig(auraColor = AnimeAuraColor.CYAN, auraIntensity = 0.88f)),
    ae("ae_liquify_rip", "Liquify Energy Wave", "Optics & Glow", "Dense multi-wave energy ripple", fx = listOf("dst_ripple"), rip = RippleStyle.ENERGY),
    ae("ae_film_35mm", "Kodak 2383 35mm", "Film Looks", "Print film contrast + silver grain", fx = listOf("cc_film_emulation", "cc_film_grain")),
    ae("ae_unsharp_mask", "Unsharp Mask Crisp", "Film Looks", "Detail micro-contrast sharpen", fx = listOf("cc_sharpen"), sharpen = 0.9f),
    ae("ae_denoise_pro", "Neat Denoise Pass", "Film Looks", "Clean temporal grain reduction", fx = listOf("cc_denoise")),
    ae("ae_impact_invert", "Impact Invert Cut", "3D & Expr", "Anime flash + negative invert", fx = listOf("lit_white_flash", "dst_shockwave"), anime = AnimeStyleConfig(impactInvert = 0.9f, introTransition = AnimeTransitionStyle.FLASH_SLAM)),
    ae("ae_cinema_239", "Anamorphic 2.39:1", "Film Looks", "Letterbox + optical lens flare", fx = listOf("lit_optical_flare"), anime = AnimeStyleConfig(letterboxRatio = 0.7f)),
  )

  val allFeatures: List<StudioSuiteFeature> by lazy {
    capcutFeatures + alightMotionFeatures + afterEffectsFeatures
  }

  val quickPicks: List<StudioSuiteFeature> by lazy {
    listOf(
      "cc_smooth_reverse",
      "ae_twixtor_025",
      "cc_hero_ramp",
      "am_elastic_ease",
      "ae_deep_glow",
      "cc_diamond_zoom",
      "am_tiles_mirror",
      "ae_s_rgbsplit",
      "cc_clear_crisp",
      "am_shockwave",
      "ae_part_sparks",
      "cc_vhs_2",
    ).mapNotNull { id -> allFeatures.firstOrNull { it.id == id } }
  }
}
