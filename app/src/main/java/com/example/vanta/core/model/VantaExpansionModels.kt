package com.example.vanta.core.model

import java.util.UUID

// --- TIMELINE ROLES & NESTING ---

enum class ClipRole(val label: String) {
  STANDARD("Clip"),
  FREEZE_FRAME("Freeze"),
  ADJUSTMENT_LAYER("Adjustment"),
  COMPOUND("Compound"),
  SFX("SFX"),
}

// --- MASKING & BACKGROUND REMOVAL & PERSPECTIVE WARP ---

enum class MaskShapeMode(val label: String) {
  RECTANGLE("Rectangle"),
  ELLIPSE("Ellipse"),
  PEN_BEZIER("Pen / Bézier"),
  FREEHAND("Freehand"),
  BRUSH("Brush"),
}

data class MaskPoint2D(
  val x: Float, // 0f .. 1f normalized frame coordinate
  val y: Float,
)

data class MaskKeyframe(
  val id: String = UUID.randomUUID().toString(),
  val relativeTick: Long,
  val points: List<MaskPoint2D>,
  val expansion: Float = 0f,
  val feather: Float = 0.08f,
)

data class MaskPolygonConfig(
  val enabled: Boolean = false,
  val label: String = "Subject Mask",
  val shapeMode: MaskShapeMode = MaskShapeMode.RECTANGLE,
  val points: List<MaskPoint2D> = listOf(
    MaskPoint2D(0.25f, 0.2f),
    MaskPoint2D(0.75f, 0.2f),
    MaskPoint2D(0.75f, 0.8f),
    MaskPoint2D(0.25f, 0.8f),
  ),
  val feather: Float = 0.08f,
  val expansion: Float = 0f, // -0.25f .. 0.25f
  val brushRadiusNorm: Float = 0.06f,
  val inverted: Boolean = false,
  val backgroundRemovalEnabled: Boolean = false,
  val backgroundSoftness: Float = 0.18f,
  val motionTrackingEnabled: Boolean = false,
  val keyframes: List<MaskKeyframe> = emptyList(),
  val subjectTrackId: String? = null,
)

data class CharacterImpactTransitionConfig(
  val enabled: Boolean = false,
  val presetName: String = "Anime Hero Slam",
  val durationMs: Long = 420L,
  val strength: Float = 0.78f,
  val scaleBoost: Float = 0.36f,
  val rotationDeg: Float = -6f,
  val slideAngleDeg: Float = 180f,
  val slideDistance: Float = 0.22f,
  val shockwave: Float = 0.65f,
  val ripple: Float = 0.35f,
  val flash: Float = 0.72f,
  val glow: Float = 0.55f,
  val particles: Float = 0.62f,
  val cameraShake: Float = 0.48f,
  val motionBlur: Float = 0.45f,
)

data class PerspectiveWarpConfig(
  val enabled: Boolean = false,
  val topLeftX: Float = 0f,
  val topLeftY: Float = 0f,
  val topRightX: Float = 1f,
  val topRightY: Float = 0f,
  val bottomLeftX: Float = 0f,
  val bottomLeftY: Float = 1f,
  val bottomRightX: Float = 1f,
  val bottomRightY: Float = 1f,
  val showAlignmentGrid: Boolean = true,
  val animateKeyframes: List<PerspectiveWarpKeyframe> = emptyList(),
)

data class PerspectiveWarpKeyframe(
  val id: String = UUID.randomUUID().toString(),
  val normalizedTime: Float,
  val topLeftX: Float = 0f,
  val topLeftY: Float = 0f,
  val topRightX: Float = 1f,
  val topRightY: Float = 0f,
  val bottomLeftX: Float = 0f,
  val bottomLeftY: Float = 1f,
  val bottomRightX: Float = 1f,
  val bottomRightY: Float = 1f,
  val interpolation: InterpolationMode = InterpolationMode.EASE_IN_OUT,
)

// --- CREATIVE EFFECTS & ANIMATION STUDIOS (PART 3: 11..20) ---

enum class AutoShakeStyle(val label: String) {
  SMOOTH("Smooth"),
  IMPACT("Impact"),
  DIRECTIONAL("Directional"),
  RANDOM("Randomized"),
}

enum class ImpactFrameStyle(val label: String) {
  FLASH("Flash Burst"),
  BW_INVERT("B&W Invert"),
  HIGH_CONTRAST("High Contrast"),
  CHROMATIC_SHATTER("Chromatic Shatter"),
}

enum class LiquidShape(val label: String) {
  CIRCLE("Orb Morph"),
  WAVE("Fluid Wave"),
  SHARD("Liquid Shard"),
  ORGANIC("Organic Blob"),
}

enum class DynamicBorderStyle(val label: String) {
  OUTLINE("Animated Outline"),
  CHARACTER_FOLLOW("Character Follow"),
  GLOWING("Neon Glow"),
  GRADIENT("Gradient Pulse"),
  SHAPE("Geometric Frame"),
}

data class Zoom3DConfig(
  val enabled: Boolean = false,
  val foregroundScale: Float = 1.25f,
  val backgroundScale: Float = 1.06f,
  val parallaxDepth: Float = 0.45f,
  val focalDistance: Float = 0.5f,
  val dofBlur: Float = 0.25f,
  val pitchDeg: Float = 0f,
  val yawDeg: Float = 0f,
  val zoomStart: Float = 1.0f,
  val zoomEnd: Float = 1.35f,
)

data class MotionTrailsConfig(
  val enabled: Boolean = false,
  val trailLength: Int = 5, // 2 .. 12 ghost echoes
  val opacity: Float = 0.55f,
  val colorArgb: Long = 0xFF4C8EFFL,
  val directionDeg: Float = 180f,
  val persistence: Float = 0.7f,
  val beatSync: Boolean = true,
)

data class AutoShakeConfig(
  val enabled: Boolean = false,
  val style: AutoShakeStyle = AutoShakeStyle.IMPACT,
  val frequencyHz: Float = 14f,
  val intensity: Float = 0.55f,
  val decay: Float = 0.65f,
  val rotationDeg: Float = 3.5f,
  val zoomResponse: Float = 0.12f,
  val curveMode: InterpolationMode = InterpolationMode.EASE_OUT,
  val beatSynced: Boolean = true,
)

data class LightLeakConfig(
  val enabled: Boolean = false,
  val sourceX: Float = 0.85f,
  val sourceY: Float = 0.15f,
  val angleDeg: Float = 38f,
  val movementSpeed: Float = 0.5f,
  val intensity: Float = 0.65f,
  val colorArgb: Long = 0xFFFF8A3DL,
  val blendMode: BlendMode = BlendMode.SCREEN,
  val opacity: Float = 0.72f,
  val presetName: String = "Solar Amber",
)

data class ImpactFrameConfig(
  val enabled: Boolean = false,
  val style: ImpactFrameStyle = ImpactFrameStyle.BW_INVERT,
  val sequenceFrames: Int = 4,
  val speedLinesIntensity: Float = 0.65f,
  val distortion: Float = 0.35f,
  val shakeBoost: Float = 0.5f,
  val timingWindowMs: Long = 160L,
  val beatSync: Boolean = true,
  val presetName: String = "Sakuga Flash",
)

data class GlitchDesignerConfig(
  val enabled: Boolean = false,
  val rgbSeparation: Float = 0.45f,
  val digitalDisplacement: Float = 0.35f,
  val scanlines: Float = 0.4f,
  val pixelDistortion: Float = 0.25f,
  val digitalNoise: Float = 0.22f,
  val signalInterference: Float = 0.3f,
  val frameDisplacement: Float = 0.2f,
  val horizontalTear: Float = 0.38f,
  val animateIntensity: Boolean = true,
)

data class LiquidTransitionConfig(
  val enabled: Boolean = false,
  val durationMs: Long = 450L,
  val directionDeg: Float = 0f,
  val distortionIntensity: Float = 0.6f,
  val morphShape: LiquidShape = LiquidShape.WAVE,
  val smoothFeather: Float = 0.5f,
)

data class DynamicBorderConfig(
  val enabled: Boolean = false,
  val style: DynamicBorderStyle = DynamicBorderStyle.GLOWING,
  val thicknessPx: Float = 8f,
  val primaryColorArgb: Long = 0xFF4C8EFFL,
  val secondaryColorArgb: Long = 0xFF8B5CF6L,
  val animateColorSpeed: Float = 1.2f,
  val useMaskContour: Boolean = false,
)

data class AutoParallaxConfig(
  val enabled: Boolean = false,
  val depthSeparation: Float = 0.55f,
  val cameraTravelX: Float = 0.14f,
  val cameraTravelY: Float = 0.06f,
  val cameraZoom: Float = 1.12f,
  val depthBias: Float = 0.5f,
  val animateCamera: Boolean = true,
)

data class CreativeFxConfig(
  val zoom3d: Zoom3DConfig = Zoom3DConfig(),
  val motionTrails: MotionTrailsConfig = MotionTrailsConfig(),
  val autoShake: AutoShakeConfig = AutoShakeConfig(),
  val lightLeak: LightLeakConfig = LightLeakConfig(),
  val impactStudio: ImpactFrameConfig = ImpactFrameConfig(),
  val glitchStudio: GlitchDesignerConfig = GlitchDesignerConfig(),
  val liquidTransition: LiquidTransitionConfig = LiquidTransitionConfig(),
  val dynamicBorder: DynamicBorderConfig = DynamicBorderConfig(),
  val autoParallax: AutoParallaxConfig = AutoParallaxConfig(),
)

// --- ADVANCED AUDIO PRO SYSTEM (PART 4: 21..28) ---

enum class AudioFadeCurve(val label: String) {
  LINEAR("Linear"),
  LOGARITHMIC("Log"),
  S_CURVE("S-Curve"),
}

enum class BeatVisualizerStyle(val label: String) {
  SPECTRUM_BARS("Spectrum"),
  WAVEFORM_PULSE("Waveform"),
  DUAL_RING("Bass Ring"),
  ENERGY_GRAPH("Intensity"),
}

data class AudioTimeRange(
  val startMs: Long,
  val endMs: Long,
)

data class AudioScalarKeyframe(
  val id: String = UUID.randomUUID().toString(),
  val relativeTick: Long,
  val value: Float,
)

data class AudioProConfig(
  val duckingEnabled: Boolean = false,
  val duckingIntensity: Float = 0.55f, // 0..1 reduction under speech
  val duckingAttackMs: Long = 60L,
  val duckingReleaseMs: Long = 260L,
  val fadeCurve: AudioFadeCurve = AudioFadeCurve.S_CURVE,
  val crossfadeWithAdjacentMs: Long = 0L,
  val pitchKeyframes: List<AudioScalarKeyframe> = emptyList(),
  val volumeKeyframes: List<AudioScalarKeyframe> = emptyList(),
  val speechSegments: List<AudioTimeRange> = emptyList(),
  val isAudioReversed: Boolean = false,
  val reversedAudioUri: String? = null,
  val syncOffsetTicks: Long = 0L,
)

// --- BEAT & SCENE ANALYSIS ---

enum class BeatCutCadence(val label: String, val stepBeats: Int) {
  DOWNBEAT_ONLY("Downbeats (1/Bar)", 4),
  EVERY_TWO_BEATS("Half Bar (2 Beats)", 2),
  QUARTER_BEAT("Every Beat", 1),
  DROP_ACCENT("Drops & Peaks", 0),
  CUSTOM_INTENSITY("Custom Intensity", 0),
}

data class BeatEventMarker(
  val id: String = UUID.randomUUID().toString(),
  val tick: Long,
  val strength: Float, // 0..1
  val isDownbeat: Boolean,
  val isDropAccent: Boolean = false,
  val measureIndex: Int = 0,
  val beatInMeasure: Int = 1,
  val bpmAtEvent: Int = 128,
)

data class BeatTempoGrid(
  val estimatedBpm: Int = 128,
  val timeSignatureNumerator: Int = 4,
  val tempoChanges: List<Pair<Long, Int>> = emptyList(),
  val events: List<BeatEventMarker> = emptyList(),
  val energyCurve: List<Float> = emptyList(),
)

enum class BeatSuggestionType(val label: String) {
  CUT("Cut"),
  TRANSITION("Transition"),
  ZOOM("Zoom"),
  FLASH("Flash"),
  SPEED("Speed"),
}

data class BeatCutSuggestion(
  val id: String = UUID.randomUUID().toString(),
  val tick: Long,
  val label: String,
  val intensity: Float,
  val isDownbeat: Boolean,
  val isAccepted: Boolean = true,
  val type: BeatSuggestionType = BeatSuggestionType.CUT,
)

data class SceneCutCandidate(
  val id: String = UUID.randomUUID().toString(),
  val tick: Long,
  val visualDelta: Float,
  val suggestedTransition: String = "Cut",
  val isAccepted: Boolean = false,
)

// --- AI VISION RESULTS (PART 2: 6..10) ---

data class SubjectTrackResult(
  val id: String = UUID.randomUUID().toString(),
  val label: String = "Subject 1",
  val centerX: Float = 0.5f,
  val centerY: Float = 0.5f,
  val widthNorm: Float = 0.42f,
  val heightNorm: Float = 0.62f,
  val confidence: Float = 0.85f,
  val maskPolygon: MaskPolygonConfig = MaskPolygonConfig(enabled = true),
)

data class RelightingSettings(
  val enabled: Boolean = false,
  val exposureBoost: Float = 0.15f,
  val shadowRecovery: Float = 0.35f,
  val highlightRollOff: Float = 0.2f,
  val foregroundLightBoost: Float = 0.25f,
  val backgroundDim: Float = -0.15f,
  val lightDirectionDeg: Float = 45f,
  val keyLightColorArgb: Long = 0xFFFFD8A8L,
  val keyLightIntensity: Float = 0.45f,
)

data class ObjectRemovalConfig(
  val enabled: Boolean = false,
  val maskLabel: String = "Object Mask",
  val roiCenterX: Float = 0.5f,
  val roiCenterY: Float = 0.5f,
  val roiWidth: Float = 0.18f,
  val roiHeight: Float = 0.18f,
  val temporalSmoothing: Float = 0.7f,
  val previewReady: Boolean = false,
  val limitationNotice: String = "Uses local patch reconstruction around tracked ROI; complex large occlusions may show soft textures.",
)

data class FrameInterpolationResult(
  val supported: Boolean,
  val targetFps: Int,
  val qualityLabel: String,
  val framesSynthesized: Int,
  val hardwareLimitationNote: String?,
  val previewOriginalPath: String? = null,
  val previewInterpolatedPath: String? = null,
)

// --- WORKFLOW & REFERENCE TOOLS ---

enum class BeforeAfterMode(val label: String) {
  OFF("Off"),
  TOGGLE("Before/After Toggle"),
  SPLIT_SCREEN("Split Divider"),
  SIDE_BY_SIDE("Side by Side"),
}

enum class ReferenceViewMode(val label: String) {
  SIDE_BY_SIDE("Side by Side"),
  SPLIT("Split Screen"),
  OVERLAY("Onion Overlay"),
}

data class ReferenceMediaConfig(
  val assetId: String? = null,
  val uriString: String? = null,
  val displayName: String = "",
  val syncOffsetTicks: Long = 0L,
  val viewMode: ReferenceViewMode = ReferenceViewMode.SIDE_BY_SIDE,
  val overlayOpacity: Float = 0.45f,
  val markers: List<TimelineMarker> = emptyList(),
)

data class AdjustmentLayerPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val color: ColorAdjustments,
  val effects: List<ClipEffectItem> = emptyList(),
  val creativeFx: CreativeFxConfig = CreativeFxConfig(),
)

data class EffectChainPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val authorName: String = "Local Studio",
  val effects: List<ClipEffectItem> = emptyList(),
  val color: ColorAdjustments = ColorAdjustments(),
  val camera: CameraRigSettings = CameraRigSettings(),
  val creativeFx: CreativeFxConfig = CreativeFxConfig(),
  val keyframes: List<PropertyKeyframe> = emptyList(),
  val nodeGraph: NodeCompositorGraph = NodeCompositorGraph(),
)

enum class DiagnosticSeverity { INFO, WARNING, ERROR }

data class ProjectDiagnosticIssue(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val detail: String,
  val severity: DiagnosticSeverity,
  val fixActionId: String? = null,
  val fixLabel: String? = null,
)

data class ProjectBackupSnapshot(
  val id: String,
  val projectId: String,
  val projectName: String,
  val savedAtEpochMs: Long,
  val filePath: String,
  val clipCount: Int,
  val schemaVersion: Int,
)

enum class ExportJobStatus(val label: String) {
  QUEUED("Queued"),
  RUNNING("Exporting"),
  PAUSED("Paused"),
  COMPLETED("Completed"),
  FAILED("Failed"),
  CANCELLED("Cancelled"),
}

data class ExportQueueJob(
  val id: String = UUID.randomUUID().toString(),
  val projectId: String,
  val projectName: String,
  val presetName: String,
  val config: ExportConfig,
  val status: ExportJobStatus = ExportJobStatus.QUEUED,
  val progressPercent: Int = 0,
  val outputPath: String? = null,
  val errorMessage: String? = null,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
)

data class WorkspaceLayoutProfile(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val isLandscape: Boolean = false,
  val monitorWeight: Float = 0.56f,
  val showInspectorOnWide: Boolean = true,
  val compactTimelineHeaders: Boolean = false,
  val showAudioMetersPanel: Boolean = false,
)

// --- VANTA EXCLUSIVES (PART 6: 46..54) ---

data class EditHistoryCheckpoint(
  val id: String = UUID.randomUUID().toString(),
  val label: String,
  val diffSummary: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  val snapshotJson: String,
)

data class VantaBlueprint(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val description: String,
  val slotCount: Int,
  val durationTicks: Long,
  val includesPrivateMedia: Boolean = false,
  val tags: List<String> = emptyList(),
  val serializedProjectJson: String,
)

data class MotionDnaSignature(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val bpm: Int,
  val averageCutDurationMs: Long,
  val velocityEnergy: Float,
  val shakeIndex: Float,
  val impactDensity: Float,
  val contrastBias: Float,
  val saturationBias: Float,
  val signatureFxIds: List<String> = emptyList(),
)

data class LookProfile(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val color: ColorAdjustments,
  val lightLeak: LightLeakConfig = LightLeakConfig(),
  val vignetteStrength: Float = 0.25f,
  val grainStrength: Float = 0.15f,
  val halationStrength: Float = 0.2f,
)

data class ImpactSequencePreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val config: ImpactFrameConfig,
  val sfxTrackId: String = "sfx_impact_sub",
  val cameraShake: AutoShakeConfig = AutoShakeConfig(enabled = true),
)

data class EditIntelligenceSuggestion(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val category: String,
  val rationale: String,
  val actionKey: String,
  val targetClipId: String? = null,
  val isApplied: Boolean = false,
)

data class SmartPreviewStatus(
  val enabled: Boolean = false,
  val resolutionScale: Float = 0.5f,
  val cachedFramesCount: Int = 0,
  val simplifiedEffectsActive: Boolean = false,
  val statusLabel: String = "Standard Preview",
)

data class ExportIntelligenceReport(
  val readinessLabel: String,
  val hardwareEncoderAvailable: Boolean,
  val hevcSupported: Boolean,
  val estimatedFileSizeMb: Long,
  val availableStorageMb: Long,
  val deviceRamMb: Long,
  val recommendedPresetLabel: String,
  val warnings: List<String>,
)
