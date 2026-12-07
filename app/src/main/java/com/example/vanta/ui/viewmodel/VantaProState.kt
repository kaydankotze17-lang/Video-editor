package com.example.vanta.ui.viewmodel

import com.example.vanta.core.model.AdjustmentLayerPreset
import com.example.vanta.core.model.AiSuiteAnalysisState
import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.BeatCutSuggestion
import com.example.vanta.core.model.BeatVisualizerStyle
import com.example.vanta.core.model.BeforeAfterMode
import com.example.vanta.core.model.EffectChainPreset
import com.example.vanta.core.model.ExportIntelligenceReport
import com.example.vanta.core.model.ExportQueueJob
import com.example.vanta.core.model.FrameInterpolationResult
import com.example.vanta.core.model.ImpactSequencePreset
import com.example.vanta.core.model.LookProfile
import com.example.vanta.core.model.ProjectBackupSnapshot
import com.example.vanta.core.model.ProjectDiagnosticIssue
import com.example.vanta.core.model.ProjectHealthReport
import com.example.vanta.core.model.SceneCutCandidate
import com.example.vanta.core.model.SmartPreviewStatus
import com.example.vanta.core.model.SourceMonitorState
import com.example.vanta.core.model.SubjectTrackResult
import com.example.vanta.core.model.VantaBlueprint
import com.example.vanta.core.model.WorkspaceLayoutProfile
import com.example.vanta.data.firebase.CollaborationCommentDoc
import com.example.vanta.data.firebase.CollaborationProjectDoc
import com.example.vanta.data.firebase.CommunityChallengeDoc
import com.example.vanta.data.firebase.CommunityPresetDoc
import com.example.vanta.data.firebase.CreatorCollectionDoc
import com.example.vanta.data.firebase.CreatorProfileDoc
import com.example.vanta.data.firebase.PresetReviewDoc
import com.example.vanta.data.firebase.PresetVersionDoc
import com.example.vanta.data.firebase.VantaAuthState
import com.example.vanta.engine.ai.EditIntelligenceOutput
import com.example.vanta.engine.audio.AudioDspTelemetry
import com.example.vanta.engine.audio.BeatSpectrumFrame
import com.example.vanta.engine.exclusives.VantaExclusivesEngine
import com.example.vanta.engine.fx.ColorScopesData
import com.example.vanta.engine.timeline.ClipSelectionClipboard
import com.example.vanta.engine.timeline.SearchResultKind
import com.example.vanta.engine.timeline.TimelineSearchResult
import com.example.vanta.engine.workflow.VantaWorkflowEngine

enum class ProHubTab(val label: String) {
  BEAT_EDIT("Beat & Edit"),
  WORKFLOW_SUITE("Workflow"),
  COMP_ANIME("Comp & Anime"),
  TYPE_PHYSICS("Type & Physics"),
  COLOR_SCOPES("Scopes & Grade"),
  CREATIVE_FX("Creative FX"),
  AI_INTEL("AI Suite"),
  AUDIO_PRO("Audio DSP"),
  CREATOR_LAB("Creator & Lab"),
  WORKFLOW_PRO("Backups & Export"),
  COMMUNITY("Community"),
}

data class CollabConflictBanner(
  val collabId: String,
  val serverVersion: Long,
  val serverEditor: String,
  val serverProjectJson: String,
)

data class VantaProState(
  val showProToolsSheet: Boolean = false,
  val activeProTab: ProHubTab = ProHubTab.BEAT_EDIT,
  // Part 1: Multi-clip, Beat Cut, Freeze, Reverse, Compound
  val multiSelectMode: Boolean = false,
  val clipboard: ClipSelectionClipboard? = null,
  val beatCadence: BeatCutCadence = BeatCutCadence.DOWNBEAT_ONLY,
  val beatIntensityThreshold: Float = 0.7f,
  val beatSuggestions: List<BeatCutSuggestion> = emptyList(),
  val freezeDurationMs: Long = 1500L,
  val isBuildingReversedAudio: Boolean = false,
  // Part 2: AI Vision
  val detectedSubjects: List<SubjectTrackResult> = emptyList(),
  val sceneCandidates: List<SceneCutCandidate> = emptyList(),
  val frameInterpTargetFps: Int = 60,
  val frameInterpResult: FrameInterpolationResult? = null,
  val relightPreviewOrigPath: String? = null,
  val relightPreviewAfterPath: String? = null,
  val objectRemovalPreviewPath: String? = null,
  val objectRemovalNotice: String? = null,
  // Part 3: Creative FX / Perspective grid handle toggle
  val showPerspectiveHandles: Boolean = false,
  // Part 4: Audio Pro
  val beatVisualizerStyle: BeatVisualizerStyle = BeatVisualizerStyle.SPECTRUM_BARS,
  val beatSpectrumFrame: BeatSpectrumFrame = BeatSpectrumFrame(0.2f, 0.25f, 0.15f, false, List(16) { 0.2f }),
  // Part 6: Workflow & Exclusives
  val timelineSearchQuery: String = "",
  val timelineSearchFilter: SearchResultKind? = null,
  val timelineSearchResults: List<TimelineSearchResult> = emptyList(),
  val compareMode: BeforeAfterMode = BeforeAfterMode.OFF,
  val compareSplitRatio: Float = 0.5f,
  val showReferenceOverlay: Boolean = false,
  val diagnosticIssues: List<ProjectDiagnosticIssue> = emptyList(),
  val backups: List<ProjectBackupSnapshot> = emptyList(),
  val exportQueueJobs: List<ExportQueueJob> = emptyList(),
  val workspaceLayouts: List<WorkspaceLayoutProfile> = VantaWorkflowEngine.builtInLayouts,
  val activeLayout: WorkspaceLayoutProfile = VantaWorkflowEngine.builtInLayouts.first(),
  val customAdjustmentPresets: List<AdjustmentLayerPreset> = VantaWorkflowEngine.builtInAdjustmentPresets,
  val customEffectChains: List<EffectChainPreset> = emptyList(),
  val exportedEffectChainJson: String? = null,
  val impactPresets: List<ImpactSequencePreset> = VantaExclusivesEngine.builtInImpactSequences,
  val lookProfiles: List<LookProfile> = VantaExclusivesEngine.builtInLookProfiles,
  val motionMatchSourceClipId: String? = null,
  val blueprints: List<VantaBlueprint> = emptyList(),
  val smartPreviewStatus: SmartPreviewStatus = SmartPreviewStatus(),
  val exportIntelligence: ExportIntelligenceReport? = null,
  val editIntelligence: EditIntelligenceOutput? = null,
  val isAnalyzingEditIntelligence: Boolean = false,
  // Nerd Motion 100-Feature Expansion Live Telemetry & States
  val sourceMonitor: SourceMonitorState = SourceMonitorState(),
  val scopesData: ColorScopesData = ColorScopesData(),
  val audioDspTelemetry: AudioDspTelemetry = AudioDspTelemetry(),
  val aiSuiteState: AiSuiteAnalysisState = AiSuiteAnalysisState(),
  val healthReport: ProjectHealthReport? = null,
  val historySearchQuery: String = "",
  val isTranslatingSubtitles: Boolean = false,
  val learningModeEnabled: Boolean = false,
  val extractedAssetMessage: String? = null,
  // Part 5 & 55: Auth & Community
  val authState: VantaAuthState = VantaAuthState(),
  val creatorProfile: CreatorProfileDoc? = null,
  val communityPresets: List<CommunityPresetDoc> = emptyList(),
  val selectedCommunityPresetId: String? = null,
  val selectedPresetVersions: List<PresetVersionDoc> = emptyList(),
  val selectedPresetReviews: List<PresetReviewDoc> = emptyList(),
  val publicCollections: List<CreatorCollectionDoc> = emptyList(),
  val collaborations: List<CollaborationProjectDoc> = emptyList(),
  val activeCollabId: String? = null,
  val activeCollabExpectedVersion: Long = 1L,
  val collabComments: List<CollaborationCommentDoc> = emptyList(),
  val collabConflict: CollabConflictBanner? = null,
  val challenges: List<CommunityChallengeDoc> = emptyList(),
  val isCloudBusy: Boolean = false,
)
