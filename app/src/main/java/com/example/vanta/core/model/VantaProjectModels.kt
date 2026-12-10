package com.example.vanta.core.model

import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import java.util.UUID
import kotlin.math.roundToLong

const val VANTA_PROJECT_SCHEMA_VERSION = 2

enum class MediaType {
  VIDEO,
  AUDIO,
  IMAGE,
}

enum class TrackType {
  VIDEO,
  AUDIO,
}

enum class BlendMode(val label: String) {
  NORMAL("Normal"),
  ADD("Add"),
  SCREEN("Screen"),
  MULTIPLY("Multiply"),
  OVERLAY("Overlay"),
}

enum class KeyframedProperty(val label: String) {
  POSITION_X("Position X"),
  POSITION_Y("Position Y"),
  SCALE("Scale"),
  ROTATION("Rotation"),
  OPACITY("Opacity"),
  EXPOSURE("Exposure"),
  CONTRAST("Contrast"),
  SATURATION("Saturation"),
  EFFECT_INTENSITY("Effect Intensity"),
  CAMERA_PAN_X("Camera Pan X"),
  CAMERA_PAN_Y("Camera Pan Y"),
  CAMERA_ZOOM("Camera Zoom"),
  CAMERA_ROLL("Camera Roll"),
  CAMERA_PITCH("Camera Pitch"),
  CAMERA_YAW("Camera Yaw"),
  AUDIO_VOLUME("Audio Volume"),
}

enum class InterpolationMode(val label: String) {
  LINEAR("Linear"),
  EASE_IN("Ease In"),
  EASE_OUT("Ease Out"),
  EASE_IN_OUT("Ease In/Out"),
  HOLD("Hold"),
  BEZIER("Custom Bézier"),
}

enum class WorkspaceMode(val label: String) {
  EDITING("Editing"),
  COLOR("Color"),
  AUDIO("Audio"),
}

enum class StudioDifficultyMode(val label: String, val summary: String) {
  EASY("Easy", "Simple trim, split, effects & presets"),
  NORMAL("Normal", "Multitrack, keyframes, speed & blend"),
  ADVANCED("Advanced", "Curve graph, node studio, masks & 3D"),
}

enum class PreviewResolution(val label: String, val scaleFactor: Float) {
  FULL("Full", 1.0f),
  HALF("1/2", 0.5f),
  QUARTER("1/4", 0.25f),
}

enum class SaveStatus(val label: String) {
  SAVED("SAVED"),
  UNSAVED("MODIFIED"),
  SAVING("SAVING..."),
  RECOVERED("RECOVERED"),
}

data class MediaAsset(
  val id: String = UUID.randomUUID().toString(),
  val displayName: String,
  val uriString: String,
  val mimeType: String,
  val type: MediaType,
  val durationTicks: Long,
  val width: Int = 0,
  val height: Int = 0,
  val frameRate: RationalRate? = null,
  val hasAudio: Boolean = false,
  val sampleRateHz: Int = 0,
  val channelCount: Int = 0,
  val fileSizeBytes: Long = 0L,
  val thumbnailPath: String? = null,
  val waveformPeaks: List<Float> = emptyList(),
  val importedAtEpochMs: Long = System.currentTimeMillis(),
)

data class ClipTransform(
  val positionX: Float = 0f,
  val positionY: Float = 0f,
  val scale: Float = 1f,
  val rotationDeg: Float = 0f,
  val opacity: Float = 1f,
  val blendMode: BlendMode = BlendMode.NORMAL,
)

data class ColorAdjustments(
  val exposure: Float = 0f,     // -2.0 .. +2.0 stops
  val contrast: Float = 1f,     // 0.2 .. 2.0
  val saturation: Float = 1f,   // 0.0 .. 2.0
  val vibrance: Float = 0f,     // -1.0 .. +1.0
  val temperature: Float = 0f,  // -1.0 .. +1.0
  val tint: Float = 0f,         // -1.0 .. +1.0
  val highlights: Float = 0f,   // -1.0 .. +1.0
  val shadows: Float = 0f,      // -1.0 .. +1.0
  val whites: Float = 0f,       // -1.0 .. +1.0
  val blacks: Float = 0f,       // -1.0 .. +1.0
  val hueShift: Float = 0f,     // -180 .. +180 deg
  val liftGain: Float = 0f,     // -0.5 .. +0.5
  val gammaGain: Float = 1f,    // 0.5 .. 1.8
  val lutName: String? = null,
  val presetName: String? = null,
)

data class AudioAdjustments(
  val volumeDb: Float = 0f,     // -36.0 .. +12.0 dB
  val pitch: Float = 1.0f,      // 0.5 .. 2.0
  val fadeInTicks: Long = 0L,
  val fadeOutTicks: Long = 0L,
  val noiseGate: Float = 0f,    // 0 .. 1
  val isMuted: Boolean = false,
)

data class PropertyKeyframe(
  val id: String = UUID.randomUUID().toString(),
  val property: KeyframedProperty,
  val relativeTick: Long, // Relative to clip's timelineStartTicks
  val value: Float,
  val interpolation: InterpolationMode = InterpolationMode.LINEAR,
  val handleInX: Float = -0.25f,
  val handleInY: Float = 0f,
  val handleOutX: Float = 0.25f,
  val handleOutY: Float = 0f,
  val targetEffectId: String? = null,
)

data class TimelineClip(
  val id: String = UUID.randomUUID().toString(),
  val mediaAssetId: String,
  val label: String,
  val trackType: TrackType,
  val timelineStartTicks: Long,
  val sourceInTicks: Long,
  val sourceOutTicks: Long,
  val speed: Float = 1.0f,
  val groupId: String? = null,
  val parentClipId: String? = null,
  val nestedSequenceId: String? = null,
  val isEnabled: Boolean = true,
  val isLocked: Boolean = false,
  val clipRole: ClipRole = ClipRole.STANDARD,
  val isFreezeFrame: Boolean = false,
  val freezeHoldSourceTick: Long? = null,
  val reversedVideoProxyUri: String? = null,
  val transform: ClipTransform = ClipTransform(),
  val color: ColorAdjustments = ColorAdjustments(),
  val audio: AudioAdjustments = AudioAdjustments(),
  val audioPro: AudioProConfig = AudioProConfig(),
  val camera: CameraRigSettings = CameraRigSettings(),
  val velocity: VelocityProfile = VelocityProfile(),
  val ripple: RippleSettings = RippleSettings(),
  val quality: QualityEnhancementSettings = QualityEnhancementSettings(),
  val effects: List<ClipEffectItem> = emptyList(),
  val animeFx: AnimeStyleConfig = AnimeStyleConfig(),
  val nodeGraph: NodeCompositorGraph = NodeCompositorGraph(),
  val keyframes: List<PropertyKeyframe> = emptyList(),
  val maskPolygon: MaskPolygonConfig = MaskPolygonConfig(),
  val perspectiveWarp: PerspectiveWarpConfig = PerspectiveWarpConfig(),
  val creativeFx: CreativeFxConfig = CreativeFxConfig(),
  val relighting: RelightingSettings = RelightingSettings(),
  val objectRemoval: ObjectRemovalConfig = ObjectRemovalConfig(),
  val clipNote: String = "",
  val jlCut: JLCutConfig = JLCutConfig(),
  val visualComp: VisualCompositionExtConfig = VisualCompositionExtConfig(),
  val animeExt: AnimeStudioExtConfig = AnimeStudioExtConfig(),
  val typography: TypographySuiteConfig = TypographySuiteConfig(),
  val physics: PhysicsSimConfig = PhysicsSimConfig(),
  val colorExt: ColorFinishingExtConfig = ColorFinishingExtConfig(),
  val audioProExt: AudioProExtConfig = AudioProExtConfig(),
  val overlayPresetId: String? = null,
  val overlayTintArgb: Long = 0xFFFFFFFFL,
  val characterImpact: CharacterImpactTransitionConfig = CharacterImpactTransitionConfig(),
  val unknownFieldsJson: Map<String, String> = emptyMap(),
) {
  val sourceDurationTicks: Long
    get() = (sourceOutTicks - sourceInTicks).coerceAtLeast(1L)

  val timelineDurationTicks: Long
    get() = (sourceDurationTicks.toDouble() / speed.coerceIn(0.1f, 8.0f).toDouble())
      .roundToLong()
      .coerceAtLeast(1L)

  val timelineEndTicks: Long
    get() = timelineStartTicks + timelineDurationTicks
}

data class TimelineTrack(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val type: TrackType,
  val index: Int,
  val heightDp: Float = 56f,
  val isMuted: Boolean = false,
  val isSolo: Boolean = false,
  val isLocked: Boolean = false,
  val isVisible: Boolean = true,
  val folderName: String? = null,
  val folderCollapsed: Boolean = false,
  val clips: List<TimelineClip> = emptyList(),
)

data class TimelineMarker(
  val id: String = UUID.randomUUID().toString(),
  val tick: Long,
  val label: String,
  val note: String = "",
)

data class VantaSequence(
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Main Sequence",
  val width: Int = 1920,
  val height: Int = 1080,
  val frameRate: RationalRate = RationalRate.FPS_60,
  val tracks: List<TimelineTrack> = defaultTracks(),
  val markers: List<TimelineMarker> = emptyList(),
  val beatGrid: BeatTempoGrid = BeatTempoGrid(),
  val unknownFieldsJson: Map<String, String> = emptyMap(),
) {
  val durationTicks: Long
    get() = tracks.flatMap { it.clips }.maxOfOrNull { it.timelineEndTicks } ?: 0L

  companion object {
    fun defaultTracks(): List<TimelineTrack> = listOf(
      TimelineTrack(id = "v2", name = "V2", type = TrackType.VIDEO, index = 1, heightDp = 54f),
      TimelineTrack(id = "v1", name = "V1", type = TrackType.VIDEO, index = 0, heightDp = 62f),
      TimelineTrack(id = "a1", name = "A1", type = TrackType.AUDIO, index = 0, heightDp = 52f),
      TimelineTrack(id = "a2", name = "A2", type = TrackType.AUDIO, index = 1, heightDp = 46f),
    )
  }
}

data class VantaProject(
  val schemaVersion: Int = VANTA_PROJECT_SCHEMA_VERSION,
  val id: String = UUID.randomUUID().toString(),
  val name: String = "Untitled Edit",
  val createdAtEpochMs: Long = System.currentTimeMillis(),
  val updatedAtEpochMs: Long = System.currentTimeMillis(),
  val activeSequenceId: String = "main_seq",
  val sequenceStack: List<String> = listOf("main_seq"),
  val sequences: List<VantaSequence> = listOf(VantaSequence(id = "main_seq", name = "Main Sequence")),
  val mediaPool: List<MediaAsset> = emptyList(),
  val playheadTicks: Long = 0L,
  val referenceMedia: ReferenceMediaConfig = ReferenceMediaConfig(),
  val adjustmentPresets: List<AdjustmentLayerPreset> = emptyList(),
  val effectChains: List<EffectChainPreset> = emptyList(),
  val lookProfiles: List<LookProfile> = emptyList(),
  val impactSequences: List<ImpactSequencePreset> = emptyList(),
  val motionDna: MotionDnaSignature? = null,
  val historyCheckpoints: List<EditHistoryCheckpoint> = emptyList(),
  val creatorMeta: CreatorWorkflowMeta = CreatorWorkflowMeta(),
  val multiCamGroups: List<MultiCamSyncGroup> = emptyList(),
  val sandboxBranches: List<SandboxBranch> = emptyList(),
  val audioTrackLicenses: Map<String, ProjectAudioLicenseInfo> = emptyMap(),
  val unknownFieldsJson: Map<String, String> = emptyMap(),
) {
  val activeSequence: VantaSequence
    get() = sequences.firstOrNull { it.id == activeSequenceId } ?: sequences.first()

  fun updateActiveSequence(transform: (VantaSequence) -> VantaSequence): VantaProject {
    val updated = sequences.map { seq ->
      if (seq.id == activeSequence.id) transform(seq) else seq
    }
    return copy(
      sequences = updated,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }

  companion object {
    fun createNew(
      name: String = "Untitled Edit",
      width: Int = 1920,
      height: Int = 1080,
      frameRate: RationalRate = RationalRate.FPS_60,
    ): VantaProject {
      val seq = VantaSequence(
        id = "main_seq",
        name = "Main Sequence",
        width = width,
        height = height,
        frameRate = frameRate,
        tracks = VantaSequence.defaultTracks(),
      )
      return VantaProject(
        name = name,
        activeSequenceId = seq.id,
        sequences = listOf(seq),
        playheadTicks = 0L,
      )
    }

    val DefaultImageDurationTicks: Long = Timebase.secondsToTicks(4.0)
  }
}

data class EvaluatedClipState(
  val clip: TimelineClip,
  val asset: MediaAsset?,
  val track: TimelineTrack,
  val transform: ClipTransform,
  val color: ColorAdjustments,
  val audio: AudioAdjustments,
  val sourcePositionTicks: Long,
  val nodeFrame: com.example.vanta.engine.nodes.EvaluatedNodeFrame =
    com.example.vanta.engine.nodes.EvaluatedNodeFrame(),
  val animeFrame: com.example.vanta.engine.anime.EvaluatedAnimeFrame =
    com.example.vanta.engine.anime.EvaluatedAnimeFrame(),
)

data class DeviceCapabilities(
  val deviceModel: String,
  val androidApiLevel: Int,
  val cpuCores: Int,
  val totalRamMb: Long,
  val supportsOpenGlEs3: Boolean,
  val hardwareVideoDecoders: List<String>,
  val hardwareVideoEncoders: List<String>,
  val supportsHevcEncode: Boolean,
  val maxRecommendedPreviewResolution: PreviewResolution,
)
