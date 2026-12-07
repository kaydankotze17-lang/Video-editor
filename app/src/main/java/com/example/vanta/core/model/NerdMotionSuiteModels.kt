package com.example.vanta.core.model

import java.util.UUID

// ============================================================================
// NERD MOTION 100-FEATURE EXPANSION DOMAIN MODELS (Backward Compatible v2)
// ============================================================================

// --- PART A: WORKFLOW SUITE (Features 1..10) ---

data class MultiCamSyncGroup(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Multi-Cam Bank",
  val clipIds: List<String> = emptyList(),
  val activeClipId: String? = null,
  val offsetByClipId: Map<String, Long> = emptyMap(),
  val syncConfidence: Float = 0f,
)

enum class CutOverhangMode(val label: String) {
  NONE("Flush"),
  J_CUT("J-Cut (Audio Leads)"),
  L_CUT("L-Cut (Audio Trails)"),
  SPLIT_DUAL("Split Dual J/L"),
}

data class JLCutConfig(
  val mode: CutOverhangMode = CutOverhangMode.NONE,
  val audioLeadTicks: Long = 0L,   // Positive = audio starts earlier than video (J-Cut)
  val audioTrailTicks: Long = 0L,  // Positive = audio extends past video end (L-Cut)
)

enum class SceneAssemblyMode(val label: String) {
  CHRONOLOGICAL("Chronological"),
  BEAT_PACED("Beat Paced"),
  STORYBOARD_ORDER("Storyboard Order"),
}

data class SourceMonitorState(
  val assetId: String? = null,
  val sourceInTicks: Long = 0L,
  val sourceOutTicks: Long = 0L,
  val targetTrackId: String = "v1",
  val insertOverwrite: Boolean = false,
)

data class BatchClipEditSpec(
  val speedMultiplier: Float? = null,
  val opacityDelta: Float? = null,
  val blendMode: BlendMode? = null,
  val exposureDelta: Float? = null,
  val contrastMultiplier: Float? = null,
  val saturationMultiplier: Float? = null,
)

// --- PART B: VISUAL COMPOSITION (Features 11..20) & ANIME STUDIO EXT (21..30) ---

enum class TrackMatteMode(val label: String) {
  NONE("None"),
  LUMA("Luma Matte"),
  ALPHA("Alpha Matte"),
  INVERT_LUMA("Inverted Luma"),
}

data class VisualCompositionExtConfig(
  val ssrEnabled: Boolean = false,
  val ssrIntensity: Float = 0.42f,
  val volumetricFogEnabled: Boolean = false,
  val fogDensity: Float = 0.35f,
  val fogColorArgb: Long = 0xFF9FB8D8L,
  val godRaysEnabled: Boolean = false,
  val godRayIntensity: Float = 0.55f,
  val godRayOriginX: Float = 0.72f,
  val godRayOriginY: Float = 0.14f,
  val anamorphicFlareEnabled: Boolean = false,
  val anamorphicIntensity: Float = 0.6f,
  val lensFlareEnabled: Boolean = false,
  val lensFlareIntensity: Float = 0.5f,
  val filmGateWeaveEnabled: Boolean = false,
  val gateWeaveAmplitudePx: Float = 2.4f,
  val chromaticLightingEnabled: Boolean = false,
  val chromaticLightIntensity: Float = 0.45f,
  val shadowCastingEnabled: Boolean = false,
  val shadowAngleDeg: Float = 135f,
  val shadowOpacity: Float = 0.48f,
  val reflectionMapEnabled: Boolean = false,
  val reflectionMapAmount: Float = 0.35f,
  val trackMatteMode: TrackMatteMode = TrackMatteMode.NONE,
)

data class AnimeStudioExtConfig(
  val characterOutlineEnabled: Boolean = false,
  val outlineThicknessPx: Float = 2.5f,
  val outlineColorArgb: Long = 0xFF0A0C12L,
  val celShadingEnabled: Boolean = false,
  val celBands: Int = 4,
  val spotlightEnabled: Boolean = false,
  val spotlightCenterX: Float = 0.5f,
  val spotlightCenterY: Float = 0.44f,
  val spotlightRadius: Float = 0.36f,
  val eyeHighlightEnabled: Boolean = false,
  val eyeSparkleIntensity: Float = 0.65f,
  val hairHighlightEnabled: Boolean = false,
  val hairSheenAngleDeg: Float = 28f,
  val silhouetteModeEnabled: Boolean = false,
  val mangaPanelModeEnabled: Boolean = false,
  val mangaPanelColumns: Int = 2,
  val animeSpeedBlurEnabled: Boolean = false,
  val speedBlurStrength: Float = 0.55f,
  val edgeGlowEnabled: Boolean = false,
  val edgeGlowColorArgb: Long = 0xFF38BDF8L,
  val realtimeStyliserEnabled: Boolean = false,
)

// --- PART C: TYPOGRAPHY & STORYTELLING (Features 31..40) ---

enum class KineticTypographyTemplate(val label: String) {
  NONE("Standard"),
  PUNCH_BOUNCE("Punch Bounce"),
  TYPEWRITER_SLAM("Typewriter Slam"),
  CHROMATIC_WHIP("Chromatic Whip"),
  MANGA_SHOUT("Manga Shout"),
}

enum class SubtitlePresetStyle(val label: String) {
  CLEAN_CINEMA("Clean Cinema"),
  NEON_PHONK("Neon Phonk"),
  ANIME_SUB("Anime Yellow"),
  VHS_CAPTION("VHS Caption"),
}

data class SubtitleCue(
  val id: String = UUID.randomUUID().toString(),
  val startTick: Long,
  val endTick: Long,
  val text: String,
  val translatedText: String? = null,
)

data class TypographySuiteConfig(
  val enabled: Boolean = false,
  val template: KineticTypographyTemplate = KineticTypographyTemplate.PUNCH_BOUNCE,
  val stylePreset: SubtitlePresetStyle = SubtitlePresetStyle.CLEAN_CINEMA,
  val wordHighlightEnabled: Boolean = false,
  val trackingPx: Float = 2.0f,
  val trackingAnimated: Boolean = false,
  val perspective3dEnabled: Boolean = false,
  val perspectivePitchDeg: Float = 12f,
  val perspectiveYawDeg: Float = -10f,
  val collisionAvoidanceEnabled: Boolean = true,
  val morphEnabled: Boolean = false,
  val morphTargetText: String = "",
  val letterPhysicsEnabled: Boolean = false,
  val letterGravity: Float = 0.45f,
  val translationLanguage: String = "EN",
  val cues: List<SubtitleCue> = emptyList(),
)

// --- PART D: MOTION & SIMULATION ENGINE (Features 41..50) ---

enum class PhysicsPreset(val label: String) {
  NONE("None"),
  SLAM_DROP("Slam Drop"),
  ELASTIC_SNAP("Elastic Snap"),
  ZERO_G_DRIFT("Zero-G Drift"),
  GLASS_SHATTER("Glass Shatter"),
}

data class PhysicsSimConfig(
  val preset: PhysicsPreset = PhysicsPreset.NONE,
  val rigidBodyEnabled: Boolean = false,
  val gravityAccel: Float = 9.8f,
  val restitutionBounce: Float = 0.58f,
  val clothSimEnabled: Boolean = false,
  val clothWindForce: Float = 0.45f,
  val springEnabled: Boolean = false,
  val springStiffness: Float = 180f,
  val springDamping: Float = 14f,
  val collisionDetectionEnabled: Boolean = false,
  val particleCollisionEnabled: Boolean = false,
  val particleCount: Int = 18, // Capped <= 24 for mobile perf
  val pathDeformEnabled: Boolean = false,
  val pathBendAmount: Float = 0.35f,
  val meshWarpEnabled: Boolean = false,
  val meshWarpOffsetNorm: List<Float> = List(16) { 0f }, // 4x4 grid Y offsets
  val liquidMorphEnabled: Boolean = false,
  val liquidViscosity: Float = 0.55f,
  val fractureEnabled: Boolean = false,
  val fractureShards: Int = 12,
)

// --- PART E: COLOR GRADING & SCOPES (Features 51..60) ---

enum class ColorScopeMode(val label: String) {
  NONE("Off"),
  FALSE_COLOR("False Color"),
  WAVEFORM("Waveform"),
  VECTORSCOPE("Vectorscope"),
  HISTOGRAM("Histogram"),
}

enum class FilmStockPreset(val label: String) {
  NONE("Digital Linear"),
  KODAK_2383("Kodak 2383 Print"),
  FUJI_ETERNA("Fuji Eterna 250D"),
  CINESTILL_800T("CineStill 800T"),
  PORTRA_400("Portra 400"),
}

data class ColorFinishingExtConfig(
  val scopeMode: ColorScopeMode = ColorScopeMode.NONE,
  val skinToneLineEnabled: Boolean = false,
  val selectiveColorEnabled: Boolean = false,
  val selectiveHueDeg: Float = 15f,
  val selectiveHueWidthDeg: Float = 32f,
  val hslQualifierEnabled: Boolean = false,
  val hslShowMatte: Boolean = false,
  val hslMinHueDeg: Float = 0f,
  val hslMaxHueDeg: Float = 55f,
  val hslMinSat: Float = 0.15f,
  val hslMinLuma: Float = 0.12f,
  val filmStock: FilmStockPreset = FilmStockPreset.NONE,
  val filmGrainIntensity: Float = 0f,
  val filmGrainSize: Float = 1.2f,
  val broadcastSafeRec709: Boolean = false,
)

// --- PART F: AUDIO PRO DSP EXTENSIONS (Features 61..70) ---

enum class AudioStemBus(val label: String) {
  MASTER("Master"),
  MUSIC("Music Bus"),
  DIALOGUE("Dialogue Bus"),
  SFX("SFX Bus"),
}

data class AudioProExtConfig(
  val spectrogramEnabled: Boolean = false,
  val vocalIsolationEnabled: Boolean = false,
  val vocalIsolationMix: Float = 0.8f,
  val stemBus: AudioStemBus = AudioStemBus.MASTER,
  val transientAttack: Float = 0f,  // -1..+1
  val transientSustain: Float = 0f, // -1..+1
  val stereoWidth: Float = 1.0f,    // 0 (mono) .. 2 (wide)
  val eqLowDb: Float = 0f,          // -12..+12
  val eqMidDb: Float = 0f,
  val eqHighDb: Float = 0f,
  val targetLufs: Float = -14f,
  val beatDistortionAmount: Float = 0f,
)

// --- PART G: AI SUITE REPORT (Features 71..80) ---

data class AiSuiteAnalysisState(
  val isBusy: Boolean = false,
  val referenceBreakdown: String = "",
  val styleConsistencyScore: Int = 100,
  val styleConsistencyNotes: String = "",
  val shotClassifications: List<String> = emptyList(),
  val compositionScore: Int = 82,
  val compositionNotes: String = "",
  val suggestedTransitions: List<String> = emptyList(),
  val continuityWarnings: List<String> = emptyList(),
  val audioCleanupRecommendations: List<String> = emptyList(),
  val detectedTechniques: List<String> = emptyList(),
  val errorMessage: String? = null,
)

// --- PART H: CREATOR WORKFLOW & NERD MOTION EXCLUSIVES (Features 81..100) ---

enum class ShortcutProfile(val label: String) {
  NERD_MOTION_PRO("Nerd Motion Pro"),
  PREMIERE_MOBILE("Premiere Touch"),
  DAVINCI_CUT("Resolve Cut"),
  CAPCUT_FAST("Speed Edit"),
}

data class StoryboardCard(
  val id: String = UUID.randomUUID().toString(),
  val clipId: String? = null,
  val title: String,
  val sceneNote: String = "",
  val durationMs: Long = 1800L,
  val tag: String = "Scene",
)

data class ShotListItem(
  val id: String = UUID.randomUUID().toString(),
  val shotCode: String,
  val description: String,
  val shotType: String = "MS",
  val completed: Boolean = false,
  val linkedClipId: String? = null,
)

data class AssetMetadataOverride(
  val assetId: String,
  val reelName: String = "",
  val tags: List<String> = emptyList(),
  val note: String = "",
  val fpsLabelOverride: String? = null,
)

data class WorkflowMacroStep(
  val actionKey: String,
  val param: String = "",
)

data class WorkflowMacro(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String = "",
  val steps: List<WorkflowMacroStep> = emptyList(),
)

data class ProjectHealthReport(
  val overallScore: Int,
  val unusedMediaIds: List<String>,
  val duplicateMediaGroups: List<List<String>>,
  val estimatedMediaMb: Double,
  val estimatedProjectJsonKb: Double,
  val recommendations: List<String>,
)

data class SandboxBranch(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  val clipCount: Int = 0,
  val snapshotJson: String = "",
)

data class CreatorWorkflowMeta(
  val projectNotes: String = "",
  val storyboard: List<StoryboardCard> = emptyList(),
  val shotList: List<ShotListItem> = emptyList(),
  val assetMetaOverrides: Map<String, AssetMetadataOverride> = emptyMap(),
  val shortcutProfile: ShortcutProfile = ShortcutProfile.NERD_MOTION_PRO,
  val macros: List<WorkflowMacro> = emptyList(),
)
