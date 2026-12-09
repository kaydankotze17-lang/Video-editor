package com.example.vanta.core.model

import java.util.UUID

// --- 4. VANTA CAMERA ENGINE ---

enum class CameraMovementPreset(val label: String) {
  NONE("None"),
  SMOOTH_ZOOM("Smooth Zoom"),
  IMPACT_ZOOM("Impact Zoom"),
  WHIP_PAN("Whip Pan"),
  CAMERA_SHAKE("Camera Shake"),
  RGB_IMPACT_SHAKE("RGB Impact Shake"),
  DOLLY_IN("Dolly In"),
  DOLLY_OUT("Dolly Out"),
  ORBIT("Orbit"),
  PARALLAX_3D("3D Parallax Push"),
  VELOCITY_CAMERA("Velocity Camera"),
}

data class CameraRigSettings(
  val preset: CameraMovementPreset = CameraMovementPreset.NONE,
  val panX: Float = 0f,
  val panY: Float = 0f,
  val zoom: Float = 1f,
  val rollDeg: Float = 0f,
  val shakeIntensity: Float = 0f,    // 0f .. 1f
  val shakeFrequency: Float = 12f,   // Hz
  val posZ: Float = 0f,              // -1f .. +1f
  val pitchXDeg: Float = 0f,         // -45 .. +45
  val yawYDeg: Float = 0f,           // -45 .. +45
  val focalLengthMm: Float = 35f,    // 14 .. 135 mm
  val dofBlur: Float = 0f,           // 0 .. 1
  val motionPathCurvature: Float = 0f,
  // Distinct 2.5D Depth Parallax Layer Separation controls
  val depthParallaxEnabled: Boolean = false,
  val depthParallaxStrength: Float = 0.45f,
  val depthForegroundLayer: Boolean = false,
  // Distinct Real 3D Geometry Layer controls
  val geometry3dEnabled: Boolean = false,
  val shadowEnabled3d: Boolean = false,
  val reflectionEnabled3d: Boolean = false,
  val reflectionOpacity3d: Float = 0.35f,
  val text3dExtrude: Float = 0f,
)

// --- 5. VANTA VELOCITY ENGINE ---

enum class FrameInterpolationMode(val label: String) {
  NEAREST("Nearest"),
  FRAME_BLEND("Frame Blend"),
  OPTICAL_FLOW("Optical Flow"),
}

enum class VelocityPreset(val label: String) {
  NORMAL("1.0x Linear"),
  SMOOTH_SLOW_MO("Smooth Slow-Mo"),
  TWIXTOR_OPTICAL_SLOW("Twixtor Slow 0.25x"),
  REVERSE_FLOW("Reverse Flow"),
  REVERSE_OPTICAL_SLOW("Reverse Slow -0.5x"),
  REVERSE_WHIP("Reverse Whip Ramp"),
  AE_TIMEWARP("AE Timewarp Feather"),
  CAPCUT_HERO("CapCut Hero Ramp"),
  CAPCUT_MONTAGE("CapCut Montage"),
  ALIGHT_ELASTIC("Alight Elastic Ramp"),
  SPEED_PUNCH("Speed Punch"),
  IMPACT_RAMP("Impact Ramp"),
  BOOMERANG("Boomerang"),
  VELOCITY_BOUNCE("Velocity Bounce"),
  CINEMATIC_RAMP("Cinematic Ramp"),
  PHONK_VELOCITY("Phonk Velocity"),
  TIME_FREEZE("Time Freeze"),
}

data class VelocityKeyframePoint(
  val id: String = UUID.randomUUID().toString(),
  val normalizedTime: Float, // 0f .. 1f across clip
  val speedMultiplier: Float, // 0.1f .. 6.0f
  val handleInX: Float = -0.1f,
  val handleInY: Float = 0f,
  val handleOutX: Float = 0.1f,
  val handleOutY: Float = 0f,
  val interpolation: InterpolationMode = InterpolationMode.EASE_IN_OUT,
)

data class VelocityProfile(
  val preset: VelocityPreset = VelocityPreset.NORMAL,
  val points: List<VelocityKeyframePoint> = listOf(
    VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = 1f),
    VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = 1f),
  ),
  val isReversed: Boolean = false,
  val isTimeFreeze: Boolean = false,
  val freezeNormalizedTime: Float = 0.5f,
  val interpolationMode: FrameInterpolationMode = FrameInterpolationMode.FRAME_BLEND,
  val motionBlurAmount: Float = 0f, // 0f .. 1f
)

// --- 6. VANTA RIPPLE ENGINE ---

enum class RippleStyle(val label: String) {
  WATER("Water Ripple"),
  IMPACT("Impact Ripple"),
  REALITY("Reality Ripple"),
  HEAT("Heat Ripple"),
  ENERGY("Energy Ripple"),
  RGB("RGB Ripple"),
  DOUBLE("Double Ripple"),
  INFINITE("Infinite Ripple"),
  SHOCKWAVE("Shockwave"),
  WAVE_WARP("Wave Warp"),
}

data class RippleSettings(
  val enabled: Boolean = false,
  val style: RippleStyle = RippleStyle.WATER,
  val strength: Float = 0.35f,      // 0f .. 1f
  val radius: Float = 0.6f,         // 0.05f .. 1.5f
  val frequency: Float = 14f,       // 1f .. 40f
  val speed: Float = 4.0f,          // 0.2f .. 15f
  val damping: Float = 0.35f,       // 0f .. 1f
  val directionDeg: Float = 0f,     // 0 .. 360
  val chromaticShift: Float = 0.25f,// 0f .. 1f
  val blur: Float = 0.1f,           // 0f .. 1f
  val centerX: Float = 0.5f,        // 0f .. 1f
  val centerY: Float = 0.5f,        // 0f .. 1f
  val secondaryCenterX: Float = 0.25f,
  val secondaryCenterY: Float = 0.75f,
)

// --- 8. VANTA QUALITY ENGINE ---

data class QualityEnhancementSettings(
  val smartSharpen: Float = 0f,     // 0f .. 1f
  val detailEnhance: Float = 0f,    // 0f .. 1f
  val denoise: Float = 0f,          // 0f .. 1f
  val deband: Boolean = false,
  val antiAlias: Boolean = true,
)

enum class ExportCodec(val label: String, val mimeType: String) {
  H264("H.264 / AVC", "video/avc"),
  H265("H.265 / HEVC", "video/hevc"),
}

enum class ExportFormat(val label: String) {
  VIDEO("Video"),
  GIF("GIF"),
}

data class ExportConfig(
  val width: Int = 1920,
  val height: Int = 1080,
  val fps: Int = 60,
  val codec: ExportCodec = ExportCodec.H264,
  val bitrateMbps: Int = 10,
  val hdrEnabled: Boolean = false,
  val format: ExportFormat = ExportFormat.VIDEO,
  val qualityEnhanceEnabled: Boolean = false,
  val includeWatermark: Boolean = false,
)

// --- 11 & 12. VANTA FX CATALOGUE ---

enum class FxCategory(val label: String) {
  CAMERA_MOVEMENT("Camera & Movement"),
  VELOCITY_MOTION("Velocity & Motion"),
  LIGHTING_ENERGY("Lighting & Energy"),
  DISTORTION_GLITCH("Distortion & Glitch"),
  COLOR_TEXTURE("Colour & Texture"),
  TRANSITIONS("Transitions"),
}

enum class FxLibraryCategory(val label: String) {
  ANIME("Anime Effects"),
  DISTORTION("Distortion"),
  GLITCH("Glitch"),
  MOTION_BLUR("Motion Blur"),
  CAMERA("Camera Effects"),
  LIGHTING("Lighting"),
  GLOW_BLOOM("Glow & Bloom"),
  SHOCKWAVES("Shockwaves"),
  RIPPLE("Ripple"),
  PARTICLES("Particles"),
  SMOKE_FOG("Smoke & Fog"),
  FIRE_SPARKS("Fire & Sparks"),
  LIGHTNING("Lightning"),
  FLASH("Flash Effects"),
  CINEMATIC("Cinematic Effects"),
  COLOUR("Colour Effects"),
  BLUR("Blur"),
  TEXTURE("Texture"),
  LENS("Lens Effects"),
}

enum class EffectTargetScope(val label: String) {
  SINGLE_LAYER("Single Layer"),
  MULTI_SELECTED("Selected Layers"),
  GROUP("Layer Group"),
  ADJUSTMENT_LAYER("Adjustment Layer"),
  ENTIRE_COMPOSITION("Entire Composition"),
}

data class ClipEffectItem(
  val id: String = UUID.randomUUID().toString(),
  val fxId: String,
  val name: String,
  val category: FxCategory,
  val intensity: Float = 0.65f,     // 0f .. 1f
  val opacity: Float = 1.0f,        // 0f .. 1f
  val blendMode: BlendMode = BlendMode.NORMAL,
  val isEnabled: Boolean = true,
  val sourceNodeId: String? = null,
  val targetScope: EffectTargetScope = EffectTargetScope.SINGLE_LAYER,
  val targetClipIds: List<String> = emptyList(),
  val targetGroupId: String? = null,
  val maskEnabled: Boolean = false,
  val maskInverted: Boolean = false,
  val maskFeather: Float = 0.2f,
  val secondaryParam: Float = 0.5f,
)

