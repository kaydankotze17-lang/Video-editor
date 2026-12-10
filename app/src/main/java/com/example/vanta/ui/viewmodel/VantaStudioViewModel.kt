package com.example.vanta.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.example.ui.theme.AppThemeMode
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.DeviceCapabilities
import com.example.vanta.core.model.EffectTargetScope
import com.example.vanta.core.model.EvaluatedClipState
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.ExportLicenceAuditResult
import com.example.vanta.core.model.MusicEnergy
import com.example.vanta.core.model.MusicGenre
import com.example.vanta.core.model.MusicMood
import com.example.vanta.core.model.MusicSubmissionStatus
import com.example.vanta.core.model.MusicTrackView
import com.example.vanta.core.model.ProjectAudioLicenseInfo
import com.example.vanta.core.model.NodeCompositorGraph
import com.example.vanta.core.model.NodeConnection
import com.example.vanta.core.model.NodeGraphPreset
import com.example.vanta.core.model.NodeParamKeyframe
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.PreviewResolution
import com.example.vanta.core.model.QualityEnhancementSettings
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.SaveStatus
import com.example.vanta.core.model.StudioDifficultyMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityKeyframePoint
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.core.model.WorkspaceMode
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.audio.MusicPreviewPlayerController
import com.example.vanta.data.audio.ValidatedSubmissionMedia
import com.example.vanta.data.audio.VantaAudioCategory
import com.example.vanta.data.audio.VantaAudioLibrary
import com.example.vanta.data.audio.VantaLibraryTrack
import com.example.vanta.data.device.DeviceCapabilityDetector
import com.example.vanta.data.firebase.CopyrightComplaintDoc
import com.example.vanta.data.firebase.MusicArtistProfileDoc
import com.example.vanta.data.firebase.MusicAuditLogDoc
import com.example.vanta.data.firebase.MusicNotificationDoc
import com.example.vanta.data.firebase.MusicSubmissionDoc
import com.example.vanta.data.firebase.MusicTrackDoc
import com.example.vanta.data.media.MediaInspector
import com.example.vanta.data.nodes.NodePresetRepository
import com.example.vanta.data.project.ProjectRepository
import com.example.vanta.data.project.SavedProjectSummary
import com.example.vanta.data.update.AppUpdateInfo
import com.example.vanta.data.update.GitHubUpdateChecker
import com.example.vanta.data.update.UpdateCheckState
import com.example.vanta.data.update.WhatsNewHighlight
import com.example.vanta.engine.ai.VantaAiEngine
import com.example.vanta.engine.anime.AnimeStylePreset
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.export.ExportUiProgress
import com.example.vanta.engine.export.VantaExportEngine
import com.example.vanta.engine.fx.FxCatalogEntry
import com.example.vanta.engine.fx.SignaturePresetDefinition
import com.example.vanta.engine.fx.StudioSuiteFeature
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.history.UndoRedoManager
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.playback.VantaPlaybackController
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.velocity.VelocityEngine
import com.example.vanta.engine.video.ReverseVideoCacheEngine
import kotlin.math.roundToLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.abs

enum class VantaDestination {
  HOME,
  EDITOR,
}

enum class BottomDockPane(val label: String) {
  TIMELINE("Timeline"),
  EFFECTS("Effects"),
  INSPECTOR("Adjust"),
  MEDIA_POOL("Media"),
  EXPORT("Export"),
  // Legacy direct aliases automatically routed into unified hubs
  CAMERA("Camera"),
  VELOCITY("Velocity"),
  RIPPLE("Ripple"),
  CC_STUDIO("Color"),
  FX_BROWSER("FX"),
  ANIME_LAB("Anime"),
  NODES("Nodes"),
  AUDIO_LIB("Audio"),
  AI_TOOLS("AI"),
}

enum class EffectsSubTab(val label: String) {
  LIBRARY("Effects"),
  SLOW_MO("Slow-Mo & Rev"),
  CUSTOMIZE("Customize"),
  NODES("Node Studio"),
}

enum class LeftPanelTab(val label: String) {
  MEDIA("Files"),
  OVERLAYS("Overlays"),
  CLIPS("Clips"),
  AUDIO("Audio"),
  MARKERS("Markers"),
  AI("AI"),
  SYSTEM("Device"),
}

enum class InspectorTab(val label: String) {
  TRANSFORM("Transform"),
  COLOR("Color"),
  MASK("Mask"),
  AUDIO("Audio"),
  CURVES("Curves"),
  CLIP("Clip"),
}

data class StudioProjectTemplate(
  val id: String,
  val title: String,
  val subtitle: String,
  val category: String,
  val width: Int,
  val height: Int,
  val frameRate: RationalRate,
  val extraVideoTracks: Int = 1,
  val bpmHint: Int = 128,
)

data class VantaStudioUiState(
  val isLoading: Boolean = true,
  val loadingProgress: Float = 0.15f,
  val loadingStage: String = "Starting Nerd Motion...",
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val joinedCommunityIds: Set<String> = setOf("grp_anime", "grp_amv"),
  val destination: VantaDestination = VantaDestination.HOME,
  val project: VantaProject = VantaProject.createNew(),
  val playheadTicks: Long = 0L,
  val isPlaying: Boolean = false,
  val isLoopEnabled: Boolean = false,
  val isMonitorExpanded: Boolean = false,
  val snapEnabled: Boolean = true,
  val beforeAfterEnabled: Boolean = false,
  val showSafeGuides: Boolean = false,
  val previewResolution: PreviewResolution = PreviewResolution.HALF,
  val workspaceMode: WorkspaceMode = WorkspaceMode.EDITING,
  val difficultyMode: StudioDifficultyMode = StudioDifficultyMode.NORMAL,
  val bottomPane: BottomDockPane = BottomDockPane.TIMELINE,
  val activeEffectsTab: EffectsSubTab = EffectsSubTab.LIBRARY,
  val showRightInspectorOnWide: Boolean = true,
  val leftTab: LeftPanelTab = LeftPanelTab.MEDIA,
  val inspectorTab: InspectorTab = InspectorTab.TRANSFORM,
  val selectedClipIds: Set<String> = emptySet(),
  val selectedMediaId: String? = null,
  val missingMediaAssetIds: Set<String> = emptySet(),
  val pixelsPerSecond: Float = 84f,
  val saveStatus: SaveStatus = SaveStatus.SAVED,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val undoLabel: String? = null,
  val redoLabel: String? = null,
  val isImportingMedia: Boolean = false,
  val isRunningAiTask: Boolean = false,
  val statusMessage: String? = null,
  val savedProjects: List<SavedProjectSummary> = emptyList(),
  val deviceCapabilities: DeviceCapabilities? = null,
  val updateRepoSlug: String = "",
  val updateCheckState: UpdateCheckState = UpdateCheckState.Idle,
  val showWhatsNewPopup: Boolean = false,
  val whatsNewTitle: String = "What Changed in Nerd Motion",
  val whatsNewBullets: List<String> = emptyList(),
  val whatsNewHighlights: List<WhatsNewHighlight> = emptyList(),
  val showUpdateAvailablePopup: Boolean = false,
  val pendingUpdateInfo: AppUpdateInfo? = null,
  val isVersionTooOutdated: Boolean = false,
  val outdatedLockoutInfo: AppUpdateInfo? = null,
  val isCheckingMandatoryRecheck: Boolean = false,
  val exportedJsonPreview: String? = null,
  val audioCatalog: List<VantaLibraryTrack> = emptyList(),
  val audioCategoryFilter: VantaAudioCategory = VantaAudioCategory.ALL,
  val favoriteAudioIds: Set<String> = emptySet(),
  val favoriteFxIds: Set<String> = emptySet(),
  val recentFxIds: List<String> = emptyList(),
  val appliedSuiteIds: Map<String, Set<String>> = emptyMap(),
  val copiedEffectsStack: List<ClipEffectItem> = emptyList(),
  val nodePresets: List<NodeGraphPreset> = NodePresetRepository.builtInPresets,
  val copiedNodes: List<CompositorNode> = emptyList(),
  val copiedNodeConnections: List<NodeConnection> = emptyList(),
  val copiedClipNodeGraph: NodeCompositorGraph? = null,
  val exportedNodePresetJson: String? = null,
  val isNodeWorkspaceExpanded: Boolean = false,
  val exportConfig: ExportConfig = ExportConfig(),
  val exportProgress: ExportUiProgress = ExportUiProgress(),
  val selectedKeyframeId: String? = null,
  val isBuildingReverseVideo: Boolean = false,
  val reverseBuildProgress: Float = 0f,
  val reverseBuildClipId: String? = null,
  val audioStudioIsRecording: Boolean = false,
  val audioStudioMicLevel: Float = 0f,
  val favoriteStockClipIds: Set<String> = emptySet(),
  val publishedMusicTracks: List<MusicTrackView> = emptyList(),
  val artistProfiles: List<MusicArtistProfileDoc> = emptyList(),
  val myMusicSubmissions: List<MusicSubmissionDoc> = emptyList(),
  val adminMusicSubmissions: List<MusicSubmissionDoc> = emptyList(),
  val adminCopyrightComplaints: List<CopyrightComplaintDoc> = emptyList(),
  val musicAuditLogs: List<MusicAuditLogDoc> = emptyList(),
  val musicNotifications: List<MusicNotificationDoc> = emptyList(),
  val recentlyPlayedMusicIds: List<String> = emptyList(),
  val validatedAudioPick: ValidatedSubmissionMedia? = null,
  val validatedAudioUriString: String? = null,
  val validatedCoverPick: ValidatedSubmissionMedia? = null,
  val validatedCoverUriString: String? = null,
  val isSubmittingMusic: Boolean = false,
  val musicPortalStatusMessage: String? = null,
  val pro: VantaProState = VantaProState(),
) {
  val isMusicAdmin: Boolean
    get() = pro.authState.email?.equals("kaydankotze17@gmail.com", ignoreCase = true) == true

  val primarySelectedClip: TimelineClip?
    get() {
      val allClips = project.activeSequence.tracks.flatMap { it.clips }
      val selected = selectedClipIds.firstOrNull()?.let { id -> allClips.firstOrNull { it.id == id } }
      if (selected != null) return selected
      return activeVisualState?.clip ?: allClips.firstOrNull()
    }

  val activeVisualState: EvaluatedClipState?
    get() = TimelineEngine.evaluateActiveVisualClip(project, playheadTicks)

  val activeVisualStack: List<EvaluatedClipState>
    get() = TimelineEngine.evaluateActiveVisualStack(project, playheadTicks)
}

private data class LaunchMeta(
  val showWhatsNew: Boolean,
  val releaseBullets: List<String>,
  val releaseHighlights: List<WhatsNewHighlight>,
  val cachedLockout: AppUpdateInfo?,
  val currentBuild: Int,
)

class VantaStudioViewModel(application: Application) : AndroidViewModel(application) {

  private val repository = ProjectRepository(application)
  private val nodePresetRepo = NodePresetRepository(application)
  private val mediaInspector = MediaInspector(application)
  private val audioLibrary = VantaAudioLibrary(application)
  private val exportEngine = VantaExportEngine(application)
  private val reverseVideoCache = ReverseVideoCacheEngine(application)
  private val updateChecker = GitHubUpdateChecker(application)
  private val undoRedo = UndoRedoManager()
  private val studioPrefs by lazy {
    application.getSharedPreferences("vanta_studio_prefs", Context.MODE_PRIVATE)
  }
  val audioStudioEngine = com.example.vanta.engine.audio.VantaAudioStudioEngine(application)
  val playbackController = VantaPlaybackController(application)
  val musicPlayer = MusicPreviewPlayerController(application, viewModelScope) { track ->
    onMusicPreviewPlaybackStarted(track)
  }

  private val _uiState = MutableStateFlow(
    VantaStudioUiState(audioCatalog = audioLibrary.builtInCatalog),
  )
  val uiState: StateFlow<VantaStudioUiState> = _uiState.asStateFlow()

  private val _livePlayheadTicks = MutableStateFlow(0L)
  val livePlayheadTicks: StateFlow<Long> = _livePlayheadTicks.asStateFlow()

  private var playbackJob: Job? = null
  private var autosaveJob: Job? = null
  private var reverseBuildJob: Job? = null
  private var musicUserObserversJob: Job? = null
  private var musicAdminObserversJob: Job? = null
  private var observedMusicUid: String? = null
  private var observedMusicAdminUid: String? = null

  val proController: VantaProExtensionController = VantaProExtensionController(
    app = application,
    scope = viewModelScope,
    audioLibrary = audioLibrary,
    exportEngine = exportEngine,
    stateFlow = _uiState,
    livePlayheadFlow = _livePlayheadTicks,
    mutateProject = { label, transform -> mutateProject(label, transform) },
    syncPlayer = { force -> syncPlayerToCurrentPlayhead(forceSeek = force) },
    seekToTicks = { tick -> seekToTicks(tick) },
    replaceProjectDirect = { project, msg -> replaceActiveProject(project, msg) },
  )

  init {
    viewModelScope.launch {
      try {
        _uiState.update { it.copy(loadingProgress = 0.25f, loadingStage = "Initializing video engine...") }
        val caps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          DeviceCapabilityDetector.detect(application)
        }
        _uiState.update { it.copy(loadingProgress = 0.55f, loadingStage = "Loading unified effects & nodes...") }
        val initial = runCatching { repository.loadInitialProject() }
          .getOrElse { com.example.vanta.data.project.InitialLoadResult(VantaProject.createNew(), false) }
        val savedList = runCatching { repository.listSavedProjects() }.getOrDefault(emptyList())
        val customNodePresets = runCatching { nodePresetRepo.loadCustomPresets() }.getOrDefault(emptyList())
        val configuredRepo = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          runCatching { updateChecker.getConfiguredRepo() }.getOrDefault("")
        }
        val firstClip = initial.project.activeSequence.tracks.flatMap { it.clips }.firstOrNull()
        _uiState.update { it.copy(loadingProgress = 0.88f, loadingStage = "Restoring workspace...") }
        delay(320L)
        val (showWhatsNew, releaseBullets, releaseHighlights, cachedLockout, currentBuild) =
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val swn = runCatching { updateChecker.shouldShowWhatsNewOnLaunch() }.getOrDefault(false)
            val rb = runCatching { updateChecker.getWhatsNewNotes() }
              .getOrElse { GitHubUpdateChecker.defaultChangelogBullets() }
            val rh = runCatching { updateChecker.getWhatsNewHighlights(rb) }
              .getOrElse { GitHubUpdateChecker.defaultWhatsNewHighlights() }
            val cl = runCatching { updateChecker.getCachedLockoutInfoIfOutdated() }.getOrNull()
            val cb = runCatching { updateChecker.currentVersionCode() }.getOrDefault(1)
            LaunchMeta(swn, rb, rh, cl, cb)
          }
        _livePlayheadTicks.value = initial.project.playheadTicks
        val savedThemeMode = runCatching {
          AppThemeMode.valueOf(studioPrefs.getString("nerd_motion_theme_mode", AppThemeMode.SYSTEM.name) ?: AppThemeMode.SYSTEM.name)
        }.getOrDefault(AppThemeMode.SYSTEM)
        val savedDifficultyMode = runCatching {
          StudioDifficultyMode.valueOf(
            studioPrefs.getString("nerd_motion_difficulty_mode", StudioDifficultyMode.NORMAL.name)
              ?: StudioDifficultyMode.NORMAL.name,
          )
        }.getOrDefault(StudioDifficultyMode.NORMAL)
        val savedCommunities = runCatching {
          studioPrefs.getStringSet("nerd_motion_joined_communities", setOf("grp_anime", "grp_amv"))?.toSet()
        }.getOrNull() ?: setOf("grp_anime", "grp_amv")
        val savedFavoriteAudioIds = runCatching {
          studioPrefs.getStringSet("nerd_motion_favorite_audio_ids", emptySet())?.toSet()
        }.getOrNull() ?: emptySet()
        val savedRecentAudioIds = runCatching {
          studioPrefs.getString("nerd_motion_recent_audio_ids", "")
            ?.split("|")
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        }.getOrDefault(emptyList())
        _uiState.update {
          it.copy(
            isLoading = false,
            loadingProgress = 1f,
            loadingStage = "Ready",
            themeMode = savedThemeMode,
            difficultyMode = savedDifficultyMode,
            joinedCommunityIds = savedCommunities,
            favoriteAudioIds = savedFavoriteAudioIds,
            recentlyPlayedMusicIds = savedRecentAudioIds,
            project = initial.project,
            playheadTicks = initial.project.playheadTicks,
            previewResolution = caps.maxRecommendedPreviewResolution,
            saveStatus = if (initial.recoveredFromAutosave) SaveStatus.RECOVERED else SaveStatus.SAVED,
            savedProjects = savedList,
            nodePresets = NodePresetRepository.builtInPresets + customNodePresets,
            deviceCapabilities = caps,
            updateRepoSlug = configuredRepo,
            selectedClipIds = if (firstClip != null) setOf(firstClip.id) else emptySet(),
            bottomPane = BottomDockPane.TIMELINE,
            showWhatsNewPopup = showWhatsNew && cachedLockout == null,
            whatsNewTitle = "Welcome to Nerd Motion Build #$currentBuild",
            whatsNewBullets = releaseBullets,
            whatsNewHighlights = releaseHighlights,
            isVersionTooOutdated = cachedLockout != null,
            outdatedLockoutInfo = cachedLockout,
            statusMessage = if (initial.recoveredFromAutosave && cachedLockout == null) {
              "Recovered unsaved session from autosave"
            } else {
              null
            },
          )
        }
        if (cachedLockout == null) {
          runCatching {
            playbackController.syncState(initial.project, initial.project.playheadTicks, isPlaying = false, forceSeek = true, useExactSeek = true)
          }
        }
        refreshMissingMediaAssets(initial.project)
        if (configuredRepo.isNotBlank()) {
          checkForAppUpdate(silent = true)
        }
      } catch (t: Throwable) {
        val fallbackProject = VantaProject.createNew()
        _livePlayheadTicks.value = 0L
        _uiState.update {
          it.copy(
            isLoading = false,
            loadingProgress = 1f,
            loadingStage = "Ready",
            project = fallbackProject,
            playheadTicks = 0L,
            previewResolution = PreviewResolution.QUARTER,
            statusMessage = "Started in safe recovery mode",
          )
        }
      }
    }

    viewModelScope.launch {
      audioStudioEngine.isRecording.collect { rec ->
        _uiState.update { it.copy(audioStudioIsRecording = rec) }
      }
    }
    viewModelScope.launch {
      audioStudioEngine.micLevel.collect { lvl ->
        _uiState.update { it.copy(audioStudioMicLevel = lvl) }
      }
    }
    startMusicHubObservers()
  }

  val videoPlayer: Player
    get() = playbackController.videoPlayer

  // --- Repository Auto-Update, Celebratory What's New & Version Lockout ---

  fun dismissWhatsNewPopup() {
    updateChecker.markWhatsNewSeen()
    _uiState.update { it.copy(showWhatsNewPopup = false) }
  }

  fun openWhatsNewPopup() {
    if (_uiState.value.isVersionTooOutdated) return
    val readyInfo = (_uiState.value.updateCheckState as? UpdateCheckState.Ready)?.info
    val bullets = readyInfo?.changelogBullets ?: updateChecker.getWhatsNewNotes()
    val highlights = readyInfo?.highlights?.takeIf { it.isNotEmpty() }
      ?: updateChecker.getWhatsNewHighlights(bullets)
    val title = if (readyInfo != null) {
      "What's New · ${readyInfo.releaseTitle}"
    } else {
      "Welcome to Nerd Motion Build #${updateChecker.currentVersionCode()}"
    }
    _uiState.update {
      it.copy(
        showWhatsNewPopup = true,
        whatsNewTitle = title,
        whatsNewBullets = bullets,
        whatsNewHighlights = highlights,
      )
    }
  }

  fun dismissUpdateAvailablePopup() {
    val build = _uiState.value.pendingUpdateInfo?.latestBuildNumber
      ?: (_uiState.value.updateCheckState as? UpdateCheckState.Ready)?.info?.latestBuildNumber
    if (build != null) {
      updateChecker.dismissUpdatePromptForBuild(build)
    }
    _uiState.update { it.copy(showUpdateAvailablePopup = false) }
  }

  fun recheckMandatoryUpdate() {
    _uiState.update { it.copy(isCheckingMandatoryRecheck = true) }
    checkForAppUpdate(silent = false)
  }

  fun checkForAppUpdate(silent: Boolean = false, overrideRepo: String? = null) {
    viewModelScope.launch {
      if (!silent) {
        _uiState.update { it.copy(updateCheckState = UpdateCheckState.Checking) }
      }
      val outcome = updateChecker.syncInAppUpdates(overrideRepo)
      if (outcome.syncedPresets.isNotEmpty()) {
        val currentCustom = nodePresetRepo.loadCustomPresets().filter { cur ->
          outcome.syncedPresets.none { it.id == cur.id }
        }
        val mergedCustom = currentCustom + outcome.syncedPresets
        nodePresetRepo.saveCustomPresets(mergedCustom)
        _uiState.update {
          it.copy(nodePresets = NodePresetRepository.builtInPresets + mergedCustom)
        }
      }
      val result = outcome.checkState
      val readyInfo = (result as? UpdateCheckState.Ready)?.info
      if (readyInfo?.isVersionTooOutdated == true) {
        pausePlayback()
      }
      _uiState.update { state ->
        val tooOutdated = readyInfo?.isVersionTooOutdated ?: state.isVersionTooOutdated
        val lockoutInfo = if (readyInfo != null) {
          if (readyInfo.isVersionTooOutdated) readyInfo else null
        } else {
          state.outdatedLockoutInfo
        }
        val shouldShowPopup = !tooOutdated &&
          readyInfo != null &&
          readyInfo.isUpdateAvailable &&
          updateChecker.shouldPromptForUpdateBuild(readyInfo.latestBuildNumber)

        val nextMsg = when {
          tooOutdated -> null
          !silent && readyInfo != null && readyInfo.syncedPresetsCount > 0 ->
            "Synced ${readyInfo.syncedPresetsCount} studio pack(s) & changelog in-app"
          !silent && readyInfo != null && readyInfo.isUpdateAvailable ->
            "New update ready: ${readyInfo.releaseTitle}"
          !silent && readyInfo != null ->
            "Nerd Motion #${readyInfo.currentBuildNumber} is up to date"
          !silent && result is UpdateCheckState.Error -> result.message
          else -> state.statusMessage
        }
        state.copy(
          updateCheckState = result,
          whatsNewTitle = readyInfo?.let { "What's New · ${it.releaseTitle}" } ?: state.whatsNewTitle,
          whatsNewBullets = readyInfo?.changelogBullets ?: state.whatsNewBullets,
          whatsNewHighlights = readyInfo?.highlights?.takeIf { it.isNotEmpty() } ?: state.whatsNewHighlights,
          showWhatsNewPopup = if (tooOutdated) false else state.showWhatsNewPopup,
          showUpdateAvailablePopup = if (tooOutdated) false else (state.showUpdateAvailablePopup || shouldShowPopup),
          pendingUpdateInfo = if (shouldShowPopup || (readyInfo?.isUpdateAvailable == true)) readyInfo else state.pendingUpdateInfo,
          isVersionTooOutdated = tooOutdated,
          outdatedLockoutInfo = lockoutInfo,
          isCheckingMandatoryRecheck = false,
          statusMessage = nextMsg,
        )
      }
    }
  }

  fun saveAndCheckUpdateRepo(rawRepo: String) {
    val saved = updateChecker.saveConfiguredRepo(rawRepo)
    _uiState.update { it.copy(updateRepoSlug = saved) }
    checkForAppUpdate(silent = false, overrideRepo = saved)
  }

  // --- Home & Unified Bottom Dock Navigation ---

  fun openHomeScreen() {
    pausePlayback()
    viewModelScope.launch {
      val tick = _livePlayheadTicks.value
      val current = _uiState.value.project.copy(
        playheadTicks = tick,
        updatedAtEpochMs = System.currentTimeMillis(),
      )
      repository.saveProject(current)
      val list = repository.listSavedProjects()
      _uiState.update {
        it.copy(
          project = current,
          playheadTicks = tick,
          destination = VantaDestination.HOME,
          saveStatus = SaveStatus.SAVED,
          savedProjects = list,
        )
      }
    }
  }

  fun openEditor(targetPane: BottomDockPane = BottomDockPane.TIMELINE) {
    _uiState.update { it.copy(destination = VantaDestination.EDITOR) }
    setBottomPane(targetPane)
    syncPlayerToCurrentPlayhead(forceSeek = true, useExactSeek = true)
  }

  fun setBottomPane(pane: BottomDockPane) {
    _uiState.update { state ->
      when (pane) {
        BottomDockPane.ANIME_LAB,
        BottomDockPane.FX_BROWSER, -> state.copy(bottomPane = BottomDockPane.EFFECTS, activeEffectsTab = EffectsSubTab.LIBRARY)
        BottomDockPane.CC_STUDIO,
        BottomDockPane.VELOCITY,
        BottomDockPane.CAMERA,
        BottomDockPane.RIPPLE, -> state.copy(bottomPane = BottomDockPane.EFFECTS, activeEffectsTab = EffectsSubTab.CUSTOMIZE)
        BottomDockPane.NODES -> state.copy(bottomPane = BottomDockPane.EFFECTS, activeEffectsTab = EffectsSubTab.NODES)
        BottomDockPane.AUDIO_LIB -> state.copy(bottomPane = BottomDockPane.MEDIA_POOL, leftTab = LeftPanelTab.AUDIO)
        BottomDockPane.AI_TOOLS -> state.copy(bottomPane = BottomDockPane.MEDIA_POOL, leftTab = LeftPanelTab.AI)
        BottomDockPane.MEDIA_POOL -> state.copy(bottomPane = BottomDockPane.MEDIA_POOL, leftTab = LeftPanelTab.MEDIA)
        else -> state.copy(bottomPane = pane)
      }
    }
  }

  fun setEffectsSubTab(tab: EffectsSubTab) {
    _uiState.update { it.copy(bottomPane = BottomDockPane.EFFECTS, activeEffectsTab = tab) }
  }

  fun toggleMonitorExpanded() {
    _uiState.update { it.copy(isMonitorExpanded = !it.isMonitorExpanded) }
  }

  fun toggleRightInspectorOnWide() {
    _uiState.update { it.copy(showRightInspectorOnWide = !it.showRightInspectorOnWide) }
  }

  // --- Media Import (auto-returns from Media Pool to Timeline after import) ---

  fun importMediaUris(uris: List<Uri>, forcedType: MediaType? = null) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isImportingMedia = true, statusMessage = "Inspecting ${uris.size} file(s)...") }
      val imported = mutableListOf<MediaAsset>()
      for (uri in uris) {
        val asset = mediaInspector.inspectUri(uri, forcedType)
        if (asset != null) imported += asset
      }
      if (imported.isEmpty()) {
        _uiState.update {
          it.copy(isImportingMedia = false, statusMessage = "Could not decode selected media")
        }
        return@launch
      }
      var lastAddedClipId: String? = null
      mutateProject("Import Media") { proj ->
        var acc = proj.copy(
          mediaPool = proj.mediaPool + imported,
          updatedAtEpochMs = System.currentTimeMillis(),
        )
        imported.forEach { asset ->
          val (withClip, clip) = TimelineEngine.addAssetToTimeline(acc, asset)
          acc = withClip
          if (clip != null) {
            lastAddedClipId = clip.id
          }
        }
        acc
      }
      _uiState.update {
        it.copy(
          isImportingMedia = false,
          destination = VantaDestination.EDITOR,
          selectedMediaId = imported.first().id,
          selectedClipIds = lastAddedClipId?.let { id -> setOf(id) } ?: it.selectedClipIds,
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Added ${imported.size} clip(s) to timeline",
        )
      }
      syncPlayerToCurrentPlayhead(forceSeek = true)
    }
  }

  fun selectMediaAsset(assetId: String) {
    _uiState.update { it.copy(selectedMediaId = assetId) }
  }

  fun relinkMediaAsset(assetId: String, newUri: Uri) {
    val existing = _uiState.value.project.mediaPool.firstOrNull { it.id == assetId } ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isImportingMedia = true, statusMessage = "Relinking ${existing.displayName}...") }
      val relinked = mediaInspector.relinkAsset(existing, newUri)
      if (relinked == null) {
        _uiState.update { it.copy(isImportingMedia = false, statusMessage = "Could not read selected replacement file") }
        return@launch
      }
      mutateProject("Relink ${existing.displayName}") { proj ->
        proj.copy(
          mediaPool = proj.mediaPool.map { if (it.id == assetId) relinked else it },
          updatedAtEpochMs = System.currentTimeMillis(),
        )
      }
      _uiState.update {
        it.copy(
          isImportingMedia = false,
          missingMediaAssetIds = it.missingMediaAssetIds - assetId,
          statusMessage = "Relinked '${relinked.displayName}'",
        )
      }
      syncPlayerToCurrentPlayhead(forceSeek = true, useExactSeek = true)
    }
  }

  private fun refreshMissingMediaAssets(project: VantaProject) {
    viewModelScope.launch {
      val missing = mediaInspector.findMissingAssetIds(project.mediaPool)
      _uiState.update { it.copy(missingMediaAssetIds = missing) }
    }
  }

  fun addMediaToTimeline(asset: MediaAsset, atPlayhead: Boolean = false) {
    val targetTick = if (atPlayhead) _uiState.value.playheadTicks else null
    var createdClipId: String? = null
    mutateProject("Add ${asset.displayName}") { proj ->
      val (updated, clip) = TimelineEngine.addAssetToTimeline(proj, asset, atTick = targetTick)
      createdClipId = clip?.id
      updated
    }
    createdClipId?.let { id ->
      _uiState.update {
        it.copy(
          selectedClipIds = setOf(id),
          bottomPane = BottomDockPane.TIMELINE,
        )
      }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  // --- Music Library, Artist Portal, Licensing & Admin Moderation ---

  fun setAudioCategoryFilter(category: VantaAudioCategory) {
    _uiState.update { it.copy(audioCategoryFilter = category) }
  }

  fun toggleAudioFavorite(trackId: String) {
    val wasFavorite = trackId in _uiState.value.favoriteAudioIds
    val nextSet = if (wasFavorite) {
      _uiState.value.favoriteAudioIds - trackId
    } else {
      _uiState.value.favoriteAudioIds + trackId
    }
    _uiState.update { it.copy(favoriteAudioIds = nextSet) }
    runCatching {
      studioPrefs.edit().putStringSet("nerd_motion_favorite_audio_ids", nextSet).apply()
    }
    if (!wasFavorite && _uiState.value.pro.authState.isSignedIn &&
      _uiState.value.publishedMusicTracks.any { it.trackId == trackId }
    ) {
      viewModelScope.launch {
        runCatching { proController.firestoreRepo.recordTrackUsage(trackId, "FAVORITE") }
      }
    }
  }

  private fun onMusicPreviewPlaybackStarted(track: MusicTrackView) {
    val updatedRecent = (listOf(track.trackId) + _uiState.value.recentlyPlayedMusicIds)
      .distinct()
      .take(40)
    _uiState.update { it.copy(recentlyPlayedMusicIds = updatedRecent) }
    runCatching {
      studioPrefs.edit().putString("nerd_motion_recent_audio_ids", updatedRecent.joinToString("|")).apply()
    }
    if (_uiState.value.pro.authState.isSignedIn && track.trackId.isNotBlank()) {
      viewModelScope.launch {
        runCatching { proController.firestoreRepo.recordTrackUsage(track.trackId, "PLAY") }
      }
    }
  }

  fun previewMusicTrack(track: MusicTrackView) {
    pausePlayback()
    musicPlayer.playTrack(track)
  }

  fun toggleMusicPreviewPlayPause() {
    musicPlayer.togglePlayPause()
  }

  fun seekMusicPreview(positionMs: Long) {
    musicPlayer.seekTo(positionMs)
  }

  fun setMusicPreviewVolume(volume: Float) {
    musicPlayer.setVolume(volume)
  }

  fun stopMusicPreview() {
    musicPlayer.stop()
  }

  fun addApprovedMusicTrackToTimeline(track: MusicTrackView) {
    if (track.status != MusicSubmissionStatus.APPROVED || !track.nerdMotionExportAllowed) {
      _uiState.update { it.copy(statusMessage = "'${track.title}' is not permitted for timeline export.") }
      return
    }
    if (track.expiresAtEpochMs != null && track.expiresAtEpochMs < System.currentTimeMillis()) {
      _uiState.update { it.copy(statusMessage = "Licence for '${track.title}' has expired.") }
      return
    }
    viewModelScope.launch {
      musicPlayer.stop()
      val result = audioLibrary.materializeApprovedMusicTrack(track)
      result.onSuccess { asset ->
        val licenceInfo = track.toProjectLicense(asset.id)
        mutateProject("Add Music: ${track.title}") { proj ->
          val pool = if (proj.mediaPool.any { it.id == asset.id }) proj.mediaPool else proj.mediaPool + asset
          val nextLicenses = proj.audioTrackLicenses + (asset.id to licenceInfo)
          val (updated, _) = TimelineEngine.addAssetToTimeline(
            proj.copy(mediaPool = pool, audioTrackLicenses = nextLicenses),
            asset,
            atTick = _uiState.value.playheadTicks,
          )
          updated
        }
        if (_uiState.value.pro.authState.isSignedIn) {
          runCatching { proController.firestoreRepo.recordTrackUsage(track.trackId, "USE") }
        }
        _uiState.update {
          it.copy(
            bottomPane = BottomDockPane.TIMELINE,
            statusMessage = "Added '${track.title}' by ${track.artistName} to timeline",
          )
        }
        syncPlayerToCurrentPlayhead(forceSeek = true)
      }.onFailure { err ->
        _uiState.update {
          it.copy(statusMessage = err.localizedMessage ?: "Failed to add '${track.title}' to timeline")
        }
      }
    }
  }

  fun addLibraryTrackToTimeline(track: VantaLibraryTrack) {
    viewModelScope.launch {
      val asset = audioLibrary.materializeAsset(track)
      mutateProject("Add ${track.title}") { proj ->
        val pool = if (proj.mediaPool.any { it.id == asset.id }) proj.mediaPool else proj.mediaPool + asset
        val (updated, _) = TimelineEngine.addAssetToTimeline(
          proj.copy(mediaPool = pool),
          asset,
          atTick = _uiState.value.playheadTicks,
        )
        updated
      }
      _uiState.update {
        it.copy(
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Added '${track.title}' to timeline",
        )
      }
      syncPlayerToCurrentPlayhead(forceSeek = true)
    }
  }

  fun signInForMusicHub(activityContext: Context) {
    viewModelScope.launch {
      val res = proController.authManager.signInWithGoogle(activityContext)
      res.onFailure { err ->
        _uiState.update {
          it.copy(
            musicPortalStatusMessage = err.localizedMessage ?: "Google Sign-In unavailable",
            statusMessage = err.localizedMessage ?: "Google Sign-In unavailable",
          )
        }
      }
    }
  }

  fun signOutMusicHub() {
    viewModelScope.launch {
      proController.authManager.signOut()
      _uiState.update {
        it.copy(
          myMusicSubmissions = emptyList(),
          adminMusicSubmissions = emptyList(),
          adminCopyrightComplaints = emptyList(),
          musicAuditLogs = emptyList(),
          musicNotifications = emptyList(),
        )
      }
    }
  }

  fun validateSubmissionAudioFile(uri: Uri) {
    viewModelScope.launch {
      val validated = audioLibrary.validateAudioSubmissionUri(uri)
      if (validated.isValid) {
        runCatching {
          getApplication<Application>().contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        _uiState.update {
          it.copy(
            validatedAudioPick = validated,
            validatedAudioUriString = uri.toString(),
            musicPortalStatusMessage = "Audio ready: ${validated.displayName}",
          )
        }
      } else {
        _uiState.update {
          it.copy(
            validatedAudioPick = validated,
            validatedAudioUriString = null,
            musicPortalStatusMessage = validated.errorMessage ?: "Invalid audio file",
          )
        }
      }
    }
  }

  fun validateSubmissionCoverFile(uri: Uri) {
    viewModelScope.launch {
      val validated = audioLibrary.validateCoverImageUri(uri)
      if (validated.isValid) {
        _uiState.update {
          it.copy(
            validatedCoverPick = validated,
            validatedCoverUriString = uri.toString(),
            musicPortalStatusMessage = "Cover art selected: ${validated.displayName}",
          )
        }
      } else {
        _uiState.update {
          it.copy(
            validatedCoverPick = validated,
            validatedCoverUriString = null,
            musicPortalStatusMessage = validated.errorMessage ?: "Invalid cover image",
          )
        }
      }
    }
  }

  fun clearSubmissionPickedFiles() {
    _uiState.update {
      it.copy(
        validatedAudioPick = null,
        validatedAudioUriString = null,
        validatedCoverPick = null,
        validatedCoverUriString = null,
        musicPortalStatusMessage = null,
      )
    }
  }

  fun clearMusicPortalStatusMessage() {
    _uiState.update { it.copy(musicPortalStatusMessage = null) }
  }

  fun saveArtistProfile(
    artistName: String,
    bio: String,
    avatarUrl: String?,
    socialLinks: List<String>,
    genres: List<String>,
  ) {
    val uid = _uiState.value.pro.authState.uid
    if (uid.isNullOrBlank()) {
      _uiState.update { it.copy(musicPortalStatusMessage = "Sign in with Google to save your artist profile.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmittingMusic = true) }
      val result = proController.firestoreRepo.upsertMusicArtistProfile(
        uid = uid,
        artistName = artistName,
        bio = bio,
        avatarUrl = avatarUrl,
        socialLinks = socialLinks,
        genres = genres,
      )
      result.onSuccess {
        _uiState.update {
          it.copy(
            isSubmittingMusic = false,
            musicPortalStatusMessage = "Artist profile saved.",
            statusMessage = "Artist profile saved",
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isSubmittingMusic = false,
            musicPortalStatusMessage = err.localizedMessage ?: "Failed to save artist profile.",
          )
        }
      }
    }
  }

  fun submitOrResubmitMusic(
    artistName: String,
    producerName: String,
    title: String,
    audioSourceUri: String,
    audioFileName: String,
    audioFileSizeBytes: Long,
    coverArtUri: String?,
    genre: MusicGenre,
    subgenre: String,
    tags: List<String>,
    mood: MusicMood,
    energy: MusicEnergy,
    bpm: Int?,
    durationMs: Long,
    description: String,
    contactInfo: String,
    personalNonCommercialAllowed: Boolean,
    commercialAllowed: Boolean,
    nerdMotionExportAllowed: Boolean,
    externalPlatformNotes: String,
    attributionRequired: Boolean,
    attributionText: String,
    ownsOrControlsRights: Boolean,
    existingSubmissionId: String? = null,
  ) {
    val uid = _uiState.value.pro.authState.uid
    if (uid.isNullOrBlank()) {
      _uiState.update { it.copy(musicPortalStatusMessage = "Sign in with Google to submit music.") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isSubmittingMusic = true, musicPortalStatusMessage = null) }
      val result = proController.firestoreRepo.submitMusicTrack(
        submitterUid = uid,
        artistName = artistName,
        producerName = producerName,
        title = title,
        audioSourceUri = audioSourceUri,
        audioFileName = audioFileName,
        audioFileSizeBytes = audioFileSizeBytes,
        coverArtUri = coverArtUri,
        genre = genre.label,
        subgenre = subgenre,
        tags = tags,
        mood = mood.label,
        energy = energy.label,
        bpm = bpm,
        durationMs = durationMs,
        description = description,
        contactInfo = contactInfo,
        personalNonCommercialAllowed = personalNonCommercialAllowed,
        commercialAllowed = commercialAllowed,
        nerdMotionExportAllowed = nerdMotionExportAllowed,
        externalPlatformNotes = externalPlatformNotes,
        attributionRequired = attributionRequired,
        attributionText = attributionText,
        ownsOrControlsRights = ownsOrControlsRights,
        existingSubmissionId = existingSubmissionId,
      )
      result.onSuccess {
        _uiState.update {
          it.copy(
            isSubmittingMusic = false,
            validatedAudioPick = null,
            validatedAudioUriString = null,
            validatedCoverPick = null,
            validatedCoverUriString = null,
            musicPortalStatusMessage = "Submission received. Copyright remains with you while under review.",
            statusMessage = "Music submission sent for review",
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isSubmittingMusic = false,
            musicPortalStatusMessage = err.localizedMessage ?: "Submission failed.",
          )
        }
      }
    }
  }

  fun submitCopyrightComplaint(
    track: MusicTrackView,
    claimantName: String,
    claimantEmail: String,
    reason: String,
    evidenceDetails: String,
  ) {
    val uid = _uiState.value.pro.authState.uid
    if (uid.isNullOrBlank()) {
      _uiState.update { it.copy(statusMessage = "Sign in with Google to submit a formal takedown or contact nerds.team11@gmail.com.") }
      return
    }
    viewModelScope.launch {
      val result = proController.firestoreRepo.submitCopyrightComplaint(
        reporterUid = uid,
        claimantName = claimantName,
        claimantEmail = claimantEmail,
        trackId = track.trackId,
        trackTitle = track.title,
        uploaderUid = track.artistId,
        reason = reason,
        evidenceDetails = evidenceDetails,
      )
      result.onSuccess {
        _uiState.update {
          it.copy(
            statusMessage = "Copyright report logged. Support: nerds.team11@gmail.com",
            musicPortalStatusMessage = "Copyright complaint sent to moderation and uploader.",
          )
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(statusMessage = err.localizedMessage ?: "Failed to submit copyright report.")
        }
      }
    }
  }

  fun markMusicNotificationRead(notifId: String) {
    val uid = _uiState.value.pro.authState.uid ?: return
    viewModelScope.launch {
      runCatching { proController.firestoreRepo.markMusicNotificationRead(uid, notifId) }
    }
  }

  fun reviewSubmissionAsAdmin(
    submission: MusicSubmissionDoc,
    newStatus: MusicSubmissionStatus,
    reviewerNotes: String,
    editorsPick: Boolean,
    discoveryCollections: List<String>,
  ) {
    val auth = _uiState.value.pro.authState
    val uid = auth.uid ?: return
    val email = auth.email ?: return
    if (!email.equals("kaydankotze17@gmail.com", ignoreCase = true)) return
    viewModelScope.launch {
      val res = proController.firestoreRepo.reviewMusicSubmission(
        adminUid = uid,
        adminEmail = email,
        submission = submission,
        newStatus = newStatus.name,
        reviewerNotes = reviewerNotes,
        editorsPick = editorsPick,
        discoveryCollections = discoveryCollections,
      )
      res.onSuccess {
        _uiState.update { it.copy(musicPortalStatusMessage = "Submission '${submission.title}' marked ${newStatus.label}.") }
      }.onFailure { err ->
        _uiState.update { it.copy(musicPortalStatusMessage = err.localizedMessage ?: "Review action failed.") }
      }
    }
  }

  fun updateTrackMetadataAsAdmin(
    trackId: String,
    updates: Map<String, Any?>,
    auditAction: String,
    auditDetails: String,
  ) {
    val auth = _uiState.value.pro.authState
    val uid = auth.uid ?: return
    val email = auth.email ?: return
    if (!email.equals("kaydankotze17@gmail.com", ignoreCase = true)) return
    viewModelScope.launch {
      val res = proController.firestoreRepo.adminUpdateTrackAndAudit(
        adminUid = uid,
        adminEmail = email,
        trackId = trackId,
        updates = updates,
        auditAction = auditAction,
        auditDetails = auditDetails,
      )
      res.onSuccess {
        _uiState.update { it.copy(musicPortalStatusMessage = "Track updated ($auditAction).") }
      }.onFailure { err ->
        _uiState.update { it.copy(musicPortalStatusMessage = err.localizedMessage ?: "Track update failed.") }
      }
    }
  }

  fun setArtistModerationAsAdmin(artistUid: String, verified: Boolean, suspended: Boolean) {
    val auth = _uiState.value.pro.authState
    val uid = auth.uid ?: return
    val email = auth.email ?: return
    if (!email.equals("kaydankotze17@gmail.com", ignoreCase = true)) return
    viewModelScope.launch {
      val res = proController.firestoreRepo.adminSetArtistModeration(
        adminUid = uid,
        adminEmail = email,
        artistUid = artistUid,
        verified = verified,
        suspended = suspended,
      )
      res.onSuccess {
        _uiState.update { it.copy(musicPortalStatusMessage = "Artist moderation updated.") }
      }.onFailure { err ->
        _uiState.update { it.copy(musicPortalStatusMessage = err.localizedMessage ?: "Artist moderation failed.") }
      }
    }
  }

  fun resolveCopyrightComplaintAsAdmin(
    complaint: CopyrightComplaintDoc,
    takedownTrack: Boolean,
    resolutionNote: String,
  ) {
    val auth = _uiState.value.pro.authState
    val uid = auth.uid ?: return
    val email = auth.email ?: return
    if (!email.equals("kaydankotze17@gmail.com", ignoreCase = true)) return
    viewModelScope.launch {
      val res = proController.firestoreRepo.adminResolveCopyrightComplaint(
        adminUid = uid,
        adminEmail = email,
        complaint = complaint,
        takedownTrack = takedownTrack,
        resolutionNote = resolutionNote,
      )
      res.onSuccess {
        _uiState.update {
          it.copy(
            musicPortalStatusMessage = if (takedownTrack) {
              "Track '${complaint.trackTitle}' removed & uploader notified."
            } else {
              "Copyright complaint dismissed."
            },
          )
        }
      }.onFailure { err ->
        _uiState.update { it.copy(musicPortalStatusMessage = err.localizedMessage ?: "Complaint resolution failed.") }
      }
    }
  }

  private fun startMusicHubObservers() {
    val repo = proController.firestoreRepo
    viewModelScope.launch {
      runCatching {
        repo.observeApprovedMusicTracks().collect { docs ->
          val views = docs.map { it.toMusicTrackView() }
          _uiState.update { it.copy(publishedMusicTracks = views) }
        }
      }
    }
    viewModelScope.launch {
      runCatching {
        repo.observeMusicArtistProfiles().collect { profiles ->
          _uiState.update { it.copy(artistProfiles = profiles) }
        }
      }
    }
    viewModelScope.launch {
      runCatching {
        proController.authManager.authState.collect { auth ->
          val uid = auth.uid
          if (uid.isNullOrBlank()) {
            observedMusicUid = null
            observedMusicAdminUid = null
            musicUserObserversJob?.cancel()
            musicAdminObserversJob?.cancel()
            _uiState.update {
              it.copy(
                myMusicSubmissions = emptyList(),
                musicNotifications = emptyList(),
                adminMusicSubmissions = emptyList(),
                adminCopyrightComplaints = emptyList(),
                musicAuditLogs = emptyList(),
              )
            }
          } else {
            if (observedMusicUid != uid) {
              observedMusicUid = uid
              musicUserObserversJob?.cancel()
              musicUserObserversJob = viewModelScope.launch {
                launch {
                  runCatching {
                    repo.observeMyMusicSubmissions(uid).collect { subs ->
                      _uiState.update { it.copy(myMusicSubmissions = subs) }
                    }
                  }
                }
                launch {
                  runCatching {
                    repo.observeUserMusicNotifications(uid).collect { notifs ->
                      _uiState.update { it.copy(musicNotifications = notifs) }
                    }
                  }
                }
              }
            }
            val isAdmin = auth.email?.equals("kaydankotze17@gmail.com", ignoreCase = true) == true
            if (isAdmin && observedMusicAdminUid != uid) {
              observedMusicAdminUid = uid
              musicAdminObserversJob?.cancel()
              musicAdminObserversJob = viewModelScope.launch {
                launch {
                  runCatching {
                    repo.observeAllSubmissionsForAdmin().collect { subs ->
                      _uiState.update { it.copy(adminMusicSubmissions = subs) }
                    }
                  }
                }
                launch {
                  runCatching {
                    repo.observeCopyrightComplaints().collect { list ->
                      _uiState.update { it.copy(adminCopyrightComplaints = list) }
                    }
                  }
                }
                launch {
                  runCatching {
                    repo.observeMusicAuditLogs().collect { logs ->
                      _uiState.update { it.copy(musicAuditLogs = logs) }
                    }
                  }
                }
              }
            } else if (!isAdmin) {
              observedMusicAdminUid = null
              musicAdminObserversJob?.cancel()
              _uiState.update {
                it.copy(
                  adminMusicSubmissions = emptyList(),
                  adminCopyrightComplaints = emptyList(),
                  musicAuditLogs = emptyList(),
                )
              }
            }
          }
        }
      }
    }
  }

  private fun MusicTrackDoc.toMusicTrackView(): MusicTrackView {
    val parsedGenre = MusicGenre.fromKey(genre)
    val parsedMood = MusicMood.fromKey(mood)
    val parsedEnergy = MusicEnergy.fromKey(energy)
    val parsedStatus = MusicSubmissionStatus.fromKey(status)
    return MusicTrackView(
      trackId = documentId,
      title = title,
      artistName = artistName,
      artistId = artistUid,
      producerName = producerName,
      genre = parsedGenre,
      subgenre = subgenre,
      tags = tags,
      mood = parsedMood,
      energy = parsedEnergy,
      bpm = bpm,
      durationMs = durationMs,
      audioUrl = audioUrl,
      coverArtUrl = coverArtUrl.orEmpty(),
      description = description,
      status = parsedStatus,
      personalNonCommercialAllowed = personalNonCommercialAllowed,
      commercialAllowed = commercialAllowed,
      nerdMotionExportAllowed = nerdMotionExportAllowed,
      externalPlatformNotes = externalPlatformNotes,
      attributionRequired = attributionRequired,
      attributionText = attributionText,
      licenceSummary = licenceSummary,
      expiresAtEpochMs = expiresAtEpochMs,
      editorsPick = editorsPick,
      discoveryCollections = discoveryCollections,
      playCount = playCount,
      usageCount = usageCount,
      favoriteCount = favoriteCount,
      publishedAtMs = publishedAt?.toDate()?.time ?: 0L,
    )
  }

  // --- Playback & Transport ---

  fun togglePlayPause() {
    if (_uiState.value.isPlaying) pausePlayback() else startPlayback()
  }

  fun startPlayback() {
    val state = _uiState.value
    val seqDuration = state.project.activeSequence.durationTicks
    if (seqDuration <= 0L) {
      _uiState.update { it.copy(statusMessage = "Import media to timeline to play") }
      return
    }
    val curTick = _livePlayheadTicks.value
    val startTick = if (curTick >= seqDuration) 0L else curTick
    _livePlayheadTicks.value = startTick
    _uiState.update { it.copy(isPlaying = true, playheadTicks = startTick) }
    playbackController.syncState(_uiState.value.project, startTick, isPlaying = true, forceSeek = true, useExactSeek = false)

    playbackJob?.cancel()
    playbackJob = viewModelScope.launch {
      var lastNanos = SystemClock.elapsedRealtimeNanos()
      var smoothedTick = startTick
      var lastClipId = TimelineEngine.findActiveVisualClip(_uiState.value.project, startTick)?.second?.id
      var lastAudioId = TimelineEngine.findActiveAudioClip(_uiState.value.project, startTick)?.second?.id
      var lastParamSyncMs = SystemClock.elapsedRealtime()
      val snapThresholdTicks = Timebase.millisToTicks(150L)

      while (isActive && _uiState.value.isPlaying) {
        delay(16L)
        val now = SystemClock.elapsedRealtimeNanos()
        val deltaSec = (now - lastNanos) / 1_000_000_000.0
        lastNanos = now

        val cur = _uiState.value
        val maxTicks = cur.project.activeSequence.durationTicks
        val steppedTick = smoothedTick + Timebase.secondsToTicks(deltaSec)
        val masterTick = playbackController.readMasterTimelineTicks(cur.project, smoothedTick)
        val nextTick = if (masterTick == null) {
          steppedTick
        } else if (masterTick >= maxTicks) {
          masterTick
        } else {
          val drift = masterTick - steppedTick
          if (abs(drift) > snapThresholdTicks) {
            masterTick
          } else {
            (steppedTick + (drift * 0.22).roundToLong()).coerceAtLeast(0L)
          }
        }
        smoothedTick = nextTick

        if (nextTick >= maxTicks) {
          if (cur.isLoopEnabled && maxTicks > 0L) {
            smoothedTick = 0L
            _livePlayheadTicks.value = 0L
            _uiState.update { it.copy(playheadTicks = 0L) }
            playbackController.syncState(cur.project, 0L, isPlaying = true, forceSeek = true, useExactSeek = false)
            lastClipId = TimelineEngine.findActiveVisualClip(cur.project, 0L)?.second?.id
            lastAudioId = TimelineEngine.findActiveAudioClip(cur.project, 0L)?.second?.id
          } else {
            _livePlayheadTicks.value = maxTicks
            _uiState.update { it.copy(playheadTicks = maxTicks, isPlaying = false) }
            playbackController.pauseAll()
            break
          }
        } else {
          _livePlayheadTicks.value = nextTick
          val nextVisualClip = TimelineEngine.findActiveVisualClip(cur.project, nextTick)?.second
          val nextAudioClip = TimelineEngine.findActiveAudioClip(cur.project, nextTick)?.second
          val clipChanged = nextVisualClip?.id != lastClipId || nextAudioClip?.id != lastAudioId
          val nowMs = SystemClock.elapsedRealtime()
          if (clipChanged) {
            lastClipId = nextVisualClip?.id
            lastAudioId = nextAudioClip?.id
            _uiState.update { it.copy(playheadTicks = nextTick) }
            playbackController.syncState(cur.project, nextTick, isPlaying = true, forceSeek = false, useExactSeek = false)
            lastParamSyncMs = nowMs
          } else {
            val isSteppedVisual = nextVisualClip != null &&
              (nextVisualClip.velocity.isReversed || nextVisualClip.velocity.isTimeFreeze || nextVisualClip.isFreezeFrame)
            val syncIntervalMs = if (isSteppedVisual) 55L else 110L
            if (nowMs - lastParamSyncMs >= syncIntervalMs) {
              if (cur.pro.showProToolsSheet && cur.pro.activeProTab == ProHubTab.AUDIO_PRO) {
                proController.refreshSpectrumForTick(nextTick)
              }
              if (TimelineEngine.playbackRequiresContinuousSync(nextVisualClip, nextAudioClip)) {
                playbackController.syncState(cur.project, nextTick, isPlaying = true, forceSeek = false, useExactSeek = false)
              }
              lastParamSyncMs = nowMs
            }
          }
        }
      }
    }
  }

  fun pausePlayback() {
    playbackJob?.cancel()
    playbackJob = null
    val cur = _uiState.value
    val curLive = _livePlayheadTicks.value
    val settledTick = playbackController.readMasterTimelineTicks(cur.project, curLive)
      ?.coerceIn(0L, cur.project.activeSequence.durationTicks.coerceAtLeast(0L))
      ?: curLive
    playbackController.pauseAll()
    _livePlayheadTicks.value = settledTick
    _uiState.update { it.copy(isPlaying = false, playheadTicks = settledTick) }
  }

  fun seekToTicks(rawTicks: Long) {
    val state = _uiState.value
    val maxTicks = state.project.activeSequence.durationTicks.coerceAtLeast(Timebase.secondsToTicks(10.0))
    val snapped = Timebase.snapTicksToFrame(rawTicks.coerceIn(0L, maxTicks), state.project.activeSequence.frameRate)
    _livePlayheadTicks.value = snapped
    _uiState.update {
      it.copy(
        playheadTicks = snapped,
        project = it.project.copy(playheadTicks = snapped),
      )
    }
    playbackController.syncState(_uiState.value.project, snapped, isPlaying = _uiState.value.isPlaying, forceSeek = true)
  }

  fun stepFrames(frameDelta: Int) {
    pausePlayback()
    val state = _uiState.value
    val rate = state.project.activeSequence.frameRate
    val curFrame = Timebase.ticksToFrameIndex(_livePlayheadTicks.value, rate)
    val nextFrame = (curFrame + frameDelta).coerceAtLeast(0L)
    val snapped = Timebase.frameIndexToTicks(nextFrame, rate).coerceAtLeast(0L)
    _livePlayheadTicks.value = snapped
    _uiState.update {
      it.copy(
        playheadTicks = snapped,
        project = it.project.copy(playheadTicks = snapped),
      )
    }
    playbackController.syncState(_uiState.value.project, snapped, isPlaying = false, forceSeek = true, useExactSeek = true)
  }

  fun jumpToEditPoint(forward: Boolean) {
    pausePlayback()
    val state = _uiState.value
    val points = TimelineEngine.collectEditPoints(state.project.activeSequence)
    val cur = state.playheadTicks
    val target = if (forward) {
      points.firstOrNull { it > cur + 100L } ?: state.project.activeSequence.durationTicks
    } else {
      points.lastOrNull { it < cur - 100L } ?: 0L
    }
    seekToTicks(target)
  }

  fun toggleLoop() {
    _uiState.update { it.copy(isLoopEnabled = !it.isLoopEnabled) }
  }

  // --- Timeline Editing ---

  fun selectClip(clipId: String, additive: Boolean = false) {
    _uiState.update { state ->
      val useAdditive = additive || state.pro.multiSelectMode
      val next = if (useAdditive) {
        if (clipId in state.selectedClipIds) state.selectedClipIds - clipId else state.selectedClipIds + clipId
      } else {
        setOf(clipId)
      }
      state.copy(selectedClipIds = next)
    }
  }

  fun moveClip(clipId: String, targetTrackId: String?, newStartTicks: Long) {
    val snap = _uiState.value.snapEnabled
    val threshold = computeSnapThresholdTicks()
    mutateProject("Move Clip") { proj ->
      TimelineEngine.moveClip(proj, clipId, targetTrackId, newStartTicks, snap, threshold)
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun trimClipIn(clipId: String, newStartTicks: Long) {
    val snap = _uiState.value.snapEnabled
    val threshold = computeSnapThresholdTicks()
    mutateProject("Trim Clip In") { proj ->
      TimelineEngine.trimClipIn(proj, clipId, newStartTicks, snap, threshold)
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun trimClipOut(clipId: String, newEndTicks: Long) {
    val snap = _uiState.value.snapEnabled
    val threshold = computeSnapThresholdTicks()
    mutateProject("Trim Clip Out") { proj ->
      TimelineEngine.trimClipOut(proj, clipId, newEndTicks, snap, threshold)
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun splitSelectedOrPlayhead() {
    val state = _uiState.value
    val tick = state.playheadTicks
    val targetIds = if (state.selectedClipIds.isNotEmpty()) {
      state.selectedClipIds
    } else {
      state.project.activeSequence.tracks.flatMap { it.clips }
        .filter { tick > it.timelineStartTicks && tick < it.timelineEndTicks }
        .map { it.id }
        .toSet()
    }
    if (targetIds.isEmpty()) {
      _uiState.update { it.copy(statusMessage = "Move playhead inside a clip to split") }
      return
    }
    var splitCount = 0
    mutateProject("Split Clip") { proj ->
      var acc = proj
      for (id in targetIds) {
        val (next, right) = TimelineEngine.splitClipAtTick(acc, id, tick)
        if (right != null) splitCount++
        acc = next
      }
      acc
    }
    if (splitCount == 0) {
      _uiState.update { it.copy(statusMessage = "Playhead must be inside clip bounds to split") }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun deleteSelectedClips(ripple: Boolean) {
    val ids = _uiState.value.selectedClipIds
    if (ids.isEmpty()) return
    mutateProject(if (ripple) "Ripple Delete" else "Delete Clip") { proj ->
      var acc = proj
      for (id in ids) {
        acc = TimelineEngine.deleteClip(acc, id, ripple = ripple)
      }
      acc
    }
    _uiState.update { it.copy(selectedClipIds = emptySet()) }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun duplicateSelectedClip() {
    val ids = _uiState.value.selectedClipIds
    if (ids.isEmpty()) return
    if (ids.size > 1) {
      var newIds = emptySet<String>()
      mutateProject("Duplicate Selection") { proj ->
        val (updated, clones) = com.example.vanta.engine.timeline.TimelineMultiClipEngine.duplicateSelectedClips(proj, ids)
        newIds = clones
        updated
      }
      if (newIds.isNotEmpty()) {
        _uiState.update { it.copy(selectedClipIds = newIds, statusMessage = "Duplicated ${newIds.size} clips") }
      }
      return
    }
    val id = ids.firstOrNull() ?: return
    var newId: String? = null
    mutateProject("Duplicate Clip") { proj ->
      val (updated, copyClip) = TimelineEngine.duplicateClip(proj, id)
      newId = copyClip?.id
      updated
    }
    newId?.let { created -> _uiState.update { it.copy(selectedClipIds = setOf(created)) } }
  }

  fun toggleGroupSelectedClips() {
    val ids = _uiState.value.selectedClipIds
    if (ids.size < 2) {
      _uiState.update { it.copy(statusMessage = "Long-press 2+ clips to group") }
      return
    }
    mutateProject("Group / Ungroup") { proj ->
      TimelineEngine.toggleGroupClips(proj, ids)
    }
  }

  fun nestSelectedClips() {
    val ids = _uiState.value.selectedClipIds
    if (ids.isEmpty()) return
    val count = _uiState.value.project.sequences.size
    mutateProject("Nest Sequence") { proj ->
      TimelineEngine.createNestedSequenceFromClips(proj, ids, "Nested Comp $count")
    }
    _uiState.update { it.copy(selectedClipIds = emptySet(), statusMessage = "Created nested sequence") }
  }

  fun trimSelectedToPlayhead(trimStart: Boolean) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Select a clip on the timeline to trim") }
      return
    }
    val tick = _livePlayheadTicks.value
    var trimmed = false
    mutateProject(if (trimStart) "Trim Start to Playhead" else "Trim End to Playhead") { proj ->
      val next = TimelineEngine.trimClipToTick(proj, clipId, tick, trimStart)
      trimmed = next != proj
      next
    }
    if (!trimmed) {
      _uiState.update { it.copy(statusMessage = "Place playhead inside valid trim bounds") }
    } else {
      syncPlayerToCurrentPlayhead(forceSeek = true)
    }
  }

  fun closeGapsOnSelectedTrack() {
    val state = _uiState.value
    val seq = state.project.activeSequence
    val selectedId = state.selectedClipIds.firstOrNull()
    val targetTrack = if (selectedId != null) {
      seq.tracks.firstOrNull { t -> t.clips.any { it.id == selectedId } }
    } else {
      seq.tracks.firstOrNull { it.type == TrackType.VIDEO && it.clips.isNotEmpty() }
    } ?: return

    var changed = false
    mutateProject("Close Gaps (${targetTrack.name})") { proj ->
      val next = TimelineEngine.closeGapsOnTrack(proj, targetTrack.id)
      changed = next != proj
      next
    }
    _uiState.update {
      it.copy(statusMessage = if (changed) "Closed gaps on ${targetTrack.name}" else "No gaps on ${targetTrack.name}")
    }
    if (changed) syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun cycleSelectedSpeed() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val currentSpeed = _uiState.value.primarySelectedClip?.speed ?: 1.0f
    val presets = listOf(0.5f, 1.0f, 1.5f, 2.0f)
    val nextSpeed = presets.firstOrNull { it > currentSpeed + 0.05f } ?: presets.first()
    updateSelectedSpeed(nextSpeed)
    _uiState.update { it.copy(statusMessage = "Clip speed set to %.1fx".format(nextSpeed)) }
  }

  fun applySelectedLookToTrack() {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Select a styled clip first") }
      return
    }
    var applied = false
    mutateProject("Apply Look to Track") { proj ->
      val next = TimelineEngine.applyStyleToTrackClips(proj, clipId)
      applied = next != proj
      next
    }
    _uiState.update {
      it.copy(
        statusMessage = if (applied) {
          "Synced FX, color & node graph to all clips on track"
        } else {
          "Add 2+ clips on the track to sync look"
        },
      )
    }
  }

  fun addTrack(type: TrackType) = mutateProject("Add ${type.name} Track") { TimelineEngine.addTrack(it, type) }

  fun toggleTrackMute(trackId: String) {
    mutateProject("Toggle Track Mute") { TimelineEngine.updateTrack(it, trackId) { t -> t.copy(isMuted = !t.isMuted) } }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun toggleTrackSolo(trackId: String) {
    mutateProject("Toggle Track Solo") { TimelineEngine.updateTrack(it, trackId) { t -> t.copy(isSolo = !t.isSolo) } }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun toggleTrackLock(trackId: String) {
    mutateProject("Toggle Track Lock") { TimelineEngine.updateTrack(it, trackId) { t -> t.copy(isLocked = !t.isLocked) } }
  }

  fun toggleTrackVisibility(trackId: String) {
    mutateProject("Toggle Track Visibility") { TimelineEngine.updateTrack(it, trackId) { t -> t.copy(isVisible = !t.isVisible) } }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun adjustTrackHeight(trackId: String, deltaDp: Float) {
    _uiState.update { state ->
      val updated = TimelineEngine.updateTrack(state.project, trackId) {
        it.copy(heightDp = (it.heightDp + deltaDp).coerceIn(36f, 128f))
      }
      state.copy(project = updated)
    }
    scheduleAutosave()
  }

  fun moveTrackLayer(trackId: String, delta: Int) {
    mutateProject("Reorder Layer Track") { TimelineEngine.moveTrackByDelta(it, trackId, delta) }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun bringTrackToFront(trackId: String) {
    mutateProject("Bring Track to Front") { TimelineEngine.bringTrackToFront(it, trackId) }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun sendTrackToBack(trackId: String) {
    mutateProject("Send Track to Back") { TimelineEngine.sendTrackToBack(it, trackId) }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun removeTrack(trackId: String) {
    mutateProject("Remove Track") { TimelineEngine.removeTrack(it, trackId) }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun renameTrack(trackId: String, newName: String) {
    mutateProject("Rename Track") { TimelineEngine.renameTrack(it, trackId, newName) }
  }

  fun setTrackFolder(trackId: String, folderName: String?) {
    mutateProject("Set Track Folder") { TimelineEngine.setTrackFolder(it, trackId, folderName) }
  }

  fun toggleTrackFolderCollapsed(trackId: String) {
    mutateProject("Toggle Track Folder") { TimelineEngine.toggleTrackFolderCollapsed(it, trackId) }
  }

  fun setClipParent(clipId: String, parentClipId: String?) {
    mutateProject(if (parentClipId == null) "Unparent Layer" else "Parent Layer") {
      TimelineEngine.setClipParent(it, clipId, parentClipId)
    }
  }

  fun toggleClipAdjustmentLayer(clipId: String, isAdjustment: Boolean) {
    mutateProject(if (isAdjustment) "Set Adjustment Layer" else "Clear Adjustment Layer") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(
          clipRole = if (isAdjustment) com.example.vanta.core.model.ClipRole.ADJUSTMENT_LAYER else com.example.vanta.core.model.ClipRole.STANDARD,
        )
      }
    }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun copyPropertiesToClip(sourceClipId: String, targetClipId: String) {
    mutateProject("Copy Clip Properties") {
      TimelineEngine.copyClipPropertiesToTarget(it, sourceClipId, targetClipId)
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun addMarkerAtPlayhead(label: String = "") {
    val tick = _uiState.value.playheadTicks
    mutateProject("Add Marker") { TimelineEngine.addMarker(it, tick, label) }
  }

  fun removeMarker(markerId: String) {
    mutateProject("Remove Marker") { TimelineEngine.removeMarker(it, markerId) }
  }

  // --- Transform, Color, Audio, Speed, Keyframes ---

  private fun resolveOrSelectTargetClipId(): String? {
    val state = _uiState.value
    val allClips = state.project.activeSequence.tracks.flatMap { it.clips }
    if (allClips.isEmpty()) return null
    val existing = state.selectedClipIds.firstOrNull { id -> allClips.any { it.id == id } }
    if (existing != null) return existing
    val atPlayhead = state.activeVisualState?.clip?.id
      ?: allClips.firstOrNull { state.playheadTicks in it.timelineStartTicks..it.timelineEndTicks }?.id
      ?: allClips.firstOrNull { it.trackType == TrackType.VIDEO }?.id
      ?: allClips.first().id
    _uiState.update { it.copy(selectedClipIds = setOf(atPlayhead)) }
    return atPlayhead
  }

  private var preMonitorGestureSnapshot: VantaProject? = null

  fun beginMonitorTransformGesture() {
    val current = _uiState.value.project.copy(playheadTicks = _livePlayheadTicks.value)
    preMonitorGestureSnapshot = current
  }

  fun updateSelectedTransformByGesture(
    deltaX: Float,
    deltaY: Float,
    scaleFactor: Float,
    rotationDeltaDeg: Float,
  ) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    val current = _uiState.value.project
    val clip = current.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } ?: return
    val curX = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.POSITION_X, tick)
    val curY = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.POSITION_Y, tick)
    val curScale = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.SCALE, tick)
    val curRot = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.ROTATION, tick)

    val nextX = (curX + deltaX).coerceIn(-2000f, 2000f)
    val nextY = (curY + deltaY).coerceIn(-2000f, 2000f)
    val nextScale = (curScale * scaleFactor).coerceIn(0.1f, 6.0f)
    val nextRot = (curRot + rotationDeltaDeg).coerceIn(-3600f, 3600f)

    var next = TimelineEngine.updateClip(current, clipId) { c ->
      c.copy(
        transform = c.transform.copy(
          positionX = if (c.keyframes.any { it.property == KeyframedProperty.POSITION_X }) c.transform.positionX else nextX,
          positionY = if (c.keyframes.any { it.property == KeyframedProperty.POSITION_Y }) c.transform.positionY else nextY,
          scale = if (c.keyframes.any { it.property == KeyframedProperty.SCALE }) c.transform.scale else nextScale,
          rotationDeg = if (c.keyframes.any { it.property == KeyframedProperty.ROTATION }) c.transform.rotationDeg else nextRot,
        ),
      )
    }
    if (clip.keyframes.any { it.property == KeyframedProperty.POSITION_X || it.property == KeyframedProperty.POSITION_Y }) {
      next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.POSITION_X, tick, nextX)
      next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.POSITION_Y, tick, nextY)
    }
    if (clip.keyframes.any { it.property == KeyframedProperty.SCALE }) {
      next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.SCALE, tick, nextScale)
    }
    if (clip.keyframes.any { it.property == KeyframedProperty.ROTATION }) {
      next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.ROTATION, tick, nextRot)
    }
    _uiState.update { it.copy(project = next, saveStatus = SaveStatus.UNSAVED) }
  }

  fun endMonitorTransformGesture() {
    val before = preMonitorGestureSnapshot
    preMonitorGestureSnapshot = null
    val after = _uiState.value.project
    if (before != null && before != after) {
      undoRedo.record(before, "Transform Clip")
      _uiState.update {
        it.copy(
          canUndo = undoRedo.canUndo,
          canRedo = undoRedo.canRedo,
          undoLabel = undoRedo.undoLabel,
          redoLabel = undoRedo.redoLabel,
        )
      }
      scheduleAutosave()
    }
  }

  fun updateSelectedTransform(
    positionX: Float? = null,
    positionY: Float? = null,
    scale: Float? = null,
    rotationDeg: Float? = null,
    opacity: Float? = null,
    blendMode: BlendMode? = null,
  ) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Adjust Transform") { proj ->
      var next = TimelineEngine.updateClip(proj, clipId) { clip ->
        val t = clip.transform
        clip.copy(
          transform = t.copy(
            positionX = positionX ?: t.positionX,
            positionY = positionY ?: t.positionY,
            scale = scale ?: t.scale,
            rotationDeg = rotationDeg ?: t.rotationDeg,
            opacity = opacity ?: t.opacity,
            blendMode = blendMode ?: t.blendMode,
          ),
        )
      }
      val updatedClip = next.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      if (updatedClip != null) {
        if (positionX != null && updatedClip.keyframes.any { it.property == KeyframedProperty.POSITION_X }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.POSITION_X, tick, positionX)
        }
        if (positionY != null && updatedClip.keyframes.any { it.property == KeyframedProperty.POSITION_Y }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.POSITION_Y, tick, positionY)
        }
        if (scale != null && updatedClip.keyframes.any { it.property == KeyframedProperty.SCALE }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.SCALE, tick, scale)
        }
        if (rotationDeg != null && updatedClip.keyframes.any { it.property == KeyframedProperty.ROTATION }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.ROTATION, tick, rotationDeg)
        }
        if (opacity != null && updatedClip.keyframes.any { it.property == KeyframedProperty.OPACITY }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.OPACITY, tick, opacity)
        }
      }
      next
    }
  }

  fun updateSelectedColor(transformColor: (ColorAdjustments) -> ColorAdjustments) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Adjust CC") { proj ->
      var next = TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(color = transformColor(clip.color))
      }
      val beforeClip = proj.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      val afterClip = next.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      if (beforeClip != null && afterClip != null) {
        if (beforeClip.color.exposure != afterClip.color.exposure &&
          afterClip.keyframes.any { it.property == KeyframedProperty.EXPOSURE }
        ) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.EXPOSURE, tick, afterClip.color.exposure)
        }
        if (beforeClip.color.contrast != afterClip.color.contrast &&
          afterClip.keyframes.any { it.property == KeyframedProperty.CONTRAST }
        ) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CONTRAST, tick, afterClip.color.contrast)
        }
        if (beforeClip.color.saturation != afterClip.color.saturation &&
          afterClip.keyframes.any { it.property == KeyframedProperty.SATURATION }
        ) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.SATURATION, tick, afterClip.color.saturation)
        }
      }
      next
    }
  }

  fun applyCcPreset(presetName: String) {
    val preset = VantaFxCatalog.ccPresets.firstOrNull { it.name == presetName } ?: return
    val clipId = resolveOrSelectTargetClipId() ?: run {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first to apply CC") }
      return
    }
    mutateProject("Apply CC: $presetName") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(color = preset.adjustments)
      }
    }
    _uiState.update { it.copy(statusMessage = "Imported CC '$presetName'") }
  }

  fun importCubeLutFromUri(uri: Uri) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import media first to apply .cube LUT") }
      return
    }
    viewModelScope.launch {
      val content = runCatching {
        getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
          BufferedReader(InputStreamReader(stream)).readText()
        }
      }.getOrNull() ?: return@launch
      val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Custom.cube"
      val graded = VantaFxCatalog.parseCubeLutToColorAdjustments(content, name)
      mutateProject("Import LUT") { proj ->
        TimelineEngine.updateClip(proj, clipId) { it.copy(color = graded) }
      }
      _uiState.update { it.copy(statusMessage = "Applied LUT '$name'") }
    }
  }

  fun exportCubeLutForSelected(): String? {
    val clip = _uiState.value.primarySelectedClip ?: return null
    return VantaFxCatalog.exportColorToCubeLut(clip.label, clip.color)
  }

  fun updateSelectedAudio(
    volumeDb: Float? = null,
    pitch: Float? = null,
    fadeInMs: Long? = null,
    fadeOutMs: Long? = null,
    noiseGate: Float? = null,
    isMuted: Boolean? = null,
  ) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Adjust Audio") { proj ->
      var next = TimelineEngine.updateClip(proj, clipId) { clip ->
        val a = clip.audio
        clip.copy(
          audio = a.copy(
            volumeDb = volumeDb ?: a.volumeDb,
            pitch = pitch ?: a.pitch,
            fadeInTicks = fadeInMs?.let { Timebase.millisToTicks(it) } ?: a.fadeInTicks,
            fadeOutTicks = fadeOutMs?.let { Timebase.millisToTicks(it) } ?: a.fadeOutTicks,
            noiseGate = noiseGate ?: a.noiseGate,
            isMuted = isMuted ?: a.isMuted,
          ),
        )
      }
      if (volumeDb != null) {
        val after = next.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
        if (after != null && after.keyframes.any { it.property == KeyframedProperty.AUDIO_VOLUME }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.AUDIO_VOLUME, tick, volumeDb)
        }
      }
      next
    }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun updateSelectedSpeed(speed: Float) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val clamped = speed.coerceIn(0.25f, 4.0f)
    mutateProject("Change Speed") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(speed = clamped) }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun resetSelectedClipAdjustments() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Reset Clip") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(
          speed = 1.0f,
          transform = com.example.vanta.core.model.ClipTransform(),
          color = ColorAdjustments(),
          audio = com.example.vanta.core.model.AudioAdjustments(),
          camera = CameraRigSettings(),
          velocity = VelocityProfile(),
          ripple = RippleSettings(),
          quality = QualityEnhancementSettings(),
          effects = emptyList(),
          animeFx = AnimeStyleConfig(),
          keyframes = emptyList(),
        )
      }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun toggleKeyframeAtPlayhead(property: KeyframedProperty, value: Float) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Toggle ${property.label} Keyframe") { proj ->
      TimelineEngine.toggleKeyframe(proj, clipId, property, tick, value)
    }
  }

  fun toggleQuickKeyframeMain() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    val mainProps = listOf(
      KeyframedProperty.POSITION_X,
      KeyframedProperty.POSITION_Y,
      KeyframedProperty.SCALE,
      KeyframedProperty.ROTATION,
      KeyframedProperty.OPACITY,
    )
    mutateProject("Toggle Keyframes") { proj ->
      TimelineEngine.toggleKeyframesGroup(
        project = proj,
        clipId = clipId,
        properties = mainProps,
        timelineTick = tick,
        valueProvider = { clip, prop -> TimelineEngine.evaluateBaseKeyframedValue(clip, prop, tick) },
      )
    }
  }

  fun toggleQuickKeyframePosition() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    val posProps = listOf(KeyframedProperty.POSITION_X, KeyframedProperty.POSITION_Y)
    mutateProject("Toggle Position Keyframe") { proj ->
      TimelineEngine.toggleKeyframesGroup(
        project = proj,
        clipId = clipId,
        properties = posProps,
        timelineTick = tick,
        valueProvider = { clip, prop -> TimelineEngine.evaluateBaseKeyframedValue(clip, prop, tick) },
      )
    }
  }

  fun toggleQuickKeyframeProperty(property: KeyframedProperty) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val clip = _uiState.value.project.activeSequence.tracks
      .flatMap { it.clips }
      .firstOrNull { it.id == clipId } ?: return
    val tick = _livePlayheadTicks.value
    val currentVal = TimelineEngine.evaluateBaseKeyframedValue(clip, property, tick)
    mutateProject("Toggle ${property.label} Keyframe") { proj ->
      TimelineEngine.toggleKeyframe(proj, clipId, property, tick, currentVal)
    }
  }

  fun jumpToAdjacentKeyframe(forward: Boolean) {
    val clip = _uiState.value.primarySelectedClip ?: return
    val rate = _uiState.value.project.activeSequence.frameRate
    val targetTick = TimelineEngine.findAdjacentKeyframeTick(clip, _livePlayheadTicks.value, forward, rate)
      ?: return
    seekToTicks(targetTick)
  }

  fun toggleKeyframeAtTick(property: KeyframedProperty, timelineTick: Long, currentValue: Float) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Keyframe ${property.label}") { proj ->
      TimelineEngine.toggleKeyframe(proj, clipId, property, timelineTick, currentValue)
    }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun selectKeyframe(keyframeId: String?) {
    _uiState.update { it.copy(selectedKeyframeId = keyframeId) }
  }

  fun deleteKeyframe(clipId: String, keyframeId: String) {
    mutateProject("Delete Keyframe") { TimelineEngine.deleteKeyframe(it, clipId, keyframeId) }
    _uiState.update { s ->
      if (s.selectedKeyframeId == keyframeId) s.copy(selectedKeyframeId = null) else s
    }
  }

  fun duplicateKeyframe(clipId: String, keyframeId: String) {
    mutateProject("Duplicate Keyframe") { TimelineEngine.duplicateKeyframe(it, clipId, keyframeId) }
  }

  fun moveKeyframe(clipId: String, keyframeId: String, newRelativeTick: Long, newValue: Float? = null) {
    mutateProject("Move Keyframe") {
      TimelineEngine.moveKeyframe(it, clipId, keyframeId, newRelativeTick, newValue)
    }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun updateKeyframeCurve(
    clipId: String,
    keyframeId: String,
    interpolation: InterpolationMode? = null,
    handleInX: Float? = null,
    handleInY: Float? = null,
    handleOutX: Float? = null,
    handleOutY: Float? = null,
  ) {
    mutateProject("Edit Keyframe Curve") {
      TimelineEngine.updateKeyframeCurve(
        project = it,
        clipId = clipId,
        keyframeId = keyframeId,
        interpolation = interpolation,
        handleInX = handleInX,
        handleInY = handleInY,
        handleOutX = handleOutX,
        handleOutY = handleOutY,
      )
    }
  }

  fun copyOrMoveKeyframeProperty(
    clipId: String,
    keyframeId: String,
    targetProperty: KeyframedProperty,
    keepOriginal: Boolean,
  ) {
    mutateProject(if (keepOriginal) "Copy Keyframe Property" else "Move Keyframe Property") {
      TimelineEngine.copyOrMoveKeyframeToProperty(it, clipId, keyframeId, targetProperty, keepOriginal)
    }
  }

  fun toggleEffectIntensityKeyframe(effectId: String, currentValue: Float) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Keyframe Effect Intensity") {
      TimelineEngine.toggleKeyframe(
        project = it,
        clipId = clipId,
        property = KeyframedProperty.EFFECT_INTENSITY,
        timelineTick = tick,
        currentValue = currentValue,
        targetEffectId = effectId,
      )
    }
  }

  fun setImageClipDuration(clipId: String, targetDurationTicks: Long) {
    mutateProject("Set Image Duration") { proj ->
      TimelineEngine.setImageClipDuration(proj, clipId, targetDurationTicks)
    }
    syncPlayerToCurrentPlayhead(forceSeek = false)
  }

  fun stepImageClipDuration(clipId: String, deltaSeconds: Double) {
    val clip = _uiState.value.project.activeSequence.tracks
      .flatMap { it.clips }
      .firstOrNull { it.id == clipId } ?: return
    val nextSec = (Timebase.ticksToSeconds(clip.timelineDurationTicks) + deltaSeconds).coerceAtLeast(0.1)
    setImageClipDuration(clipId, Timebase.secondsToTicks(nextSec))
  }

  // --- Camera Engine Controls ---

  fun applyCameraPreset(preset: CameraMovementPreset) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val rig = CameraEngine.presetDefaults(preset)
    mutateProject("Camera: ${preset.label}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(camera = rig) }
    }
  }

  fun updateSelectedCamera(transformRig: (CameraRigSettings) -> CameraRigSettings) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Adjust Camera Rig") { proj ->
      var next = TimelineEngine.updateClip(proj, clipId) { it.copy(camera = transformRig(it.camera)) }
      val before = proj.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      val after = next.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
      if (before != null && after != null) {
        if (before.camera.panX != after.camera.panX && after.keyframes.any { it.property == KeyframedProperty.CAMERA_PAN_X }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CAMERA_PAN_X, tick, after.camera.panX)
        }
        if (before.camera.panY != after.camera.panY && after.keyframes.any { it.property == KeyframedProperty.CAMERA_PAN_Y }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CAMERA_PAN_Y, tick, after.camera.panY)
        }
        if (before.camera.zoom != after.camera.zoom && after.keyframes.any { it.property == KeyframedProperty.CAMERA_ZOOM }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CAMERA_ZOOM, tick, after.camera.zoom)
        }
        if (before.camera.rollDeg != after.camera.rollDeg && after.keyframes.any { it.property == KeyframedProperty.CAMERA_ROLL }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CAMERA_ROLL, tick, after.camera.rollDeg)
        }
        if (before.camera.pitchXDeg != after.camera.pitchXDeg && after.keyframes.any { it.property == KeyframedProperty.CAMERA_PITCH }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CAMERA_PITCH, tick, after.camera.pitchXDeg)
        }
        if (before.camera.yawYDeg != after.camera.yawYDeg && after.keyframes.any { it.property == KeyframedProperty.CAMERA_YAW }) {
          next = TimelineEngine.upsertKeyframe(next, clipId, KeyframedProperty.CAMERA_YAW, tick, after.camera.yawYDeg)
        }
      }
      next
    }
  }

  // --- Velocity Engine & Graph Editor ---

  fun applyVelocityPreset(preset: VelocityPreset) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val profile = VelocityEngine.presetProfile(preset)
    val avg = VelocityEngine.averageSpeed(profile)
    mutateProject("Velocity: ${preset.label}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(velocity = profile, speed = avg) }
    }
    if (profile.isReversed) {
      buildReverseProxyForClip(clipId)
    } else {
      syncPlayerToCurrentPlayhead(forceSeek = true)
    }
  }

  fun updateSelectedVelocity(transformVel: (VelocityProfile) -> VelocityProfile) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Edit Velocity Curve") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val updatedVel = transformVel(clip.velocity)
        clip.copy(velocity = updatedVel, speed = VelocityEngine.averageSpeed(updatedVel))
      }
    }
  }

  fun addVelocityPoint(normalizedTime: Float, speedMultiplier: Float) {
    updateSelectedVelocity { profile ->
      val pt = VelocityKeyframePoint(
        normalizedTime = normalizedTime.coerceIn(0.05f, 0.95f),
        speedMultiplier = speedMultiplier.coerceIn(0.15f, 5.0f),
      )
      profile.copy(points = (profile.points + pt).sortedBy { it.normalizedTime })
    }
  }

  fun copyVelocityGraph() {
    val clip = _uiState.value.primarySelectedClip ?: return
    VelocityEngine.copyGraph(clip.velocity)
    _uiState.update { it.copy(statusMessage = "Copied velocity graph") }
  }

  fun pasteVelocityGraph() {
    val pasted = VelocityEngine.pasteGraph() ?: return
    updateSelectedVelocity { pasted }
    _uiState.update { it.copy(statusMessage = "Pasted velocity graph") }
  }

  // --- Phase 5: Overlays, Character Impact, Mask Keyframes, Audio Voice Studio & Clips Studio ---

  fun addAnimatedOverlayClip(preset: com.example.vanta.engine.fx.OverlayPresetDefinition) {
    val tick = _livePlayheadTicks.value
    val durTicks = Timebase.secondsToTicks(preset.defaultDurationSec)
    val assetId = "ov_asset_${preset.id}"
    val syntheticAsset = MediaAsset(
      id = assetId,
      displayName = preset.name,
      uriString = "",
      mimeType = "image/png",
      type = MediaType.IMAGE,
      durationTicks = durTicks,
      width = 1080,
      height = 1920,
      hasAudio = false,
    )
    var createdId: String? = null
    mutateProject("Add Overlay: ${preset.name}") { proj ->
      var acc = if (proj.mediaPool.any { it.id == assetId }) proj else proj.copy(mediaPool = proj.mediaPool + syntheticAsset)
      if (acc.activeSequence.tracks.count { it.type == TrackType.VIDEO } < 2) {
        acc = TimelineEngine.addTrack(acc, TrackType.VIDEO)
      }
      val overlayTrackId = acc.activeSequence.tracks.lastOrNull { it.type == TrackType.VIDEO && !it.isLocked }?.id
      val (withClip, clip) = TimelineEngine.addAssetToTimeline(
        project = acc,
        asset = syntheticAsset,
        preferredTrackId = overlayTrackId,
        atTick = tick,
      )
      if (clip != null) {
        createdId = clip.id
        TimelineEngine.updateClip(withClip, clip.id) { c ->
          c.copy(
            label = preset.name,
            overlayPresetId = preset.id,
            overlayTintArgb = preset.defaultTintArgb,
            transform = c.transform.copy(blendMode = preset.defaultBlend),
          )
        }
      } else {
        withClip
      }
    }
    createdId?.let { id ->
      _uiState.update {
        it.copy(
          selectedClipIds = setOf(id),
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Added animated overlay '${preset.name}'",
        )
      }
    }
  }

  fun updateSelectedOverlayStyle(tintArgb: Long?, blendMode: BlendMode?) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Style Overlay Clip") { proj ->
      TimelineEngine.updateClip(proj, clipId) { c ->
        c.copy(
          overlayTintArgb = tintArgb ?: c.overlayTintArgb,
          transform = if (blendMode != null) c.transform.copy(blendMode = blendMode) else c.transform,
        )
      }
    }
  }

  fun updateSelectedCharacterImpact(
    transform: (com.example.vanta.core.model.CharacterImpactTransitionConfig) -> com.example.vanta.core.model.CharacterImpactTransitionConfig,
  ) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Character Impact Transition") { proj ->
      TimelineEngine.updateClip(proj, clipId) { c ->
        c.copy(characterImpact = transform(c.characterImpact))
      }
    }
  }

  fun applyCharacterImpactPreset(presetName: String) {
    val cfg = when (presetName) {
      "Shonen Flash Cut" -> com.example.vanta.core.model.CharacterImpactTransitionConfig(
        enabled = true, presetName = presetName, durationMs = 340L, strength = 0.85f,
        scaleBoost = 0.28f, rotationDeg = 8f, slideAngleDeg = 0f, slideDistance = 0.14f,
        shockwave = 0.72f, ripple = 0.25f, flash = 0.92f, glow = 0.7f, particles = 0.55f,
        cameraShake = 0.62f, motionBlur = 0.55f,
      )
      "Phonk Zoom Snap" -> com.example.vanta.core.model.CharacterImpactTransitionConfig(
        enabled = true, presetName = presetName, durationMs = 380L, strength = 0.9f,
        scaleBoost = 0.52f, rotationDeg = -10f, slideAngleDeg = 90f, slideDistance = 0.12f,
        shockwave = 0.55f, ripple = 0.45f, flash = 0.55f, glow = 0.5f, particles = 0.35f,
        cameraShake = 0.75f, motionBlur = 0.68f,
      )
      "Dimension Warp Entry" -> com.example.vanta.core.model.CharacterImpactTransitionConfig(
        enabled = true, presetName = presetName, durationMs = 520L, strength = 0.82f,
        scaleBoost = 0.42f, rotationDeg = 14f, slideAngleDeg = 270f, slideDistance = 0.24f,
        shockwave = 0.88f, ripple = 0.72f, flash = 0.6f, glow = 0.82f, particles = 0.85f,
        cameraShake = 0.4f, motionBlur = 0.5f,
      )
      else -> com.example.vanta.core.model.CharacterImpactTransitionConfig(enabled = true, presetName = presetName)
    }
    updateSelectedCharacterImpact { cfg }
  }

  fun addKeyframeForSelectedMask() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val relTick = (_livePlayheadTicks.value - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val pts = clip.maskPolygon.points
    val newKf = com.example.vanta.core.model.MaskKeyframe(
      relativeTick = relTick,
      points = pts,
      expansion = clip.maskPolygon.expansion,
      feather = clip.maskPolygon.feather,
    )
    proController.updateSelectedMaskPolygon { cur ->
      val filtered = cur.keyframes.filterNot { abs(it.relativeTick - relTick) < 10_000L }
      cur.copy(enabled = true, keyframes = (filtered + newKf).sortedBy { it.relativeTick })
    }
    _uiState.update { it.copy(statusMessage = "Keyframed mask at ${Timebase.formatCompactDuration(relTick)}") }
  }

  fun clearKeyframesForSelectedMask() {
    proController.updateSelectedMaskPolygon { it.copy(keyframes = emptyList()) }
  }

  fun trackMotionForSelectedMask() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val kfs = com.example.vanta.engine.fx.MaskEvaluator.generateOfflineMotionTrackedKeyframes(
      cfg = clip.maskPolygon,
      clipDurationTicks = clip.timelineDurationTicks,
      sampleCount = 6,
    )
    proController.updateSelectedMaskPolygon {
      it.copy(enabled = true, motionTrackingEnabled = true, keyframes = kfs)
    }
    _uiState.update { it.copy(statusMessage = "Tracked ${kfs.size} offline motion keyframes across clip") }
  }

  fun startVoiceRecording() {
    val res = audioStudioEngine.startMicRecording()
    if (res.isFailure) {
      _uiState.update { it.copy(statusMessage = res.exceptionOrNull()?.message ?: "Unable to access microphone") }
    } else {
      _uiState.update { it.copy(statusMessage = "Recording voiceover...") }
    }
  }

  fun stopVoiceRecordingAndAdd() {
    viewModelScope.launch {
      val result = audioStudioEngine.stopMicRecording()
      if (result == null) {
        _uiState.update { it.copy(statusMessage = "No recorded audio captured") }
        return@launch
      }
      addSynthesizedAudioResultToTimeline(result, "Voiceover")
    }
  }

  fun synthesizeTtsVoiceToTimeline(text: String, speechRate: Float, pitch: Float) {
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Synthesizing narration audio...") }
      val res = audioStudioEngine.synthesizeTtsToWav(text, speechRate, pitch)
      _uiState.update { it.copy(isRunningAiTask = false) }
      res.fold(
        onSuccess = { out -> addSynthesizedAudioResultToTimeline(out, "TTS: ${text.take(18)}") },
        onFailure = { err -> _uiState.update { it.copy(statusMessage = err.message ?: "TTS unavailable") } },
      )
    }
  }

  fun extractAudioFromSelectedVideo() {
    val s = _uiState.value
    val clip = s.primarySelectedClip
    val asset = clip?.let { c -> s.project.mediaPool.firstOrNull { it.id == c.mediaAssetId } }
    if (clip == null || asset == null || asset.uriString.isBlank()) {
      _uiState.update { it.copy(statusMessage = "Select an imported video clip to extract audio") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Extracting audio track from '${clip.label}'...") }
      val res = audioStudioEngine.extractVideoAudioToWav(asset.uriString, clip.label)
      _uiState.update { it.copy(isRunningAiTask = false) }
      res.fold(
        onSuccess = { out -> addSynthesizedAudioResultToTimeline(out, "Audio (${clip.label.take(14)})") },
        onFailure = { err -> _uiState.update { it.copy(statusMessage = err.message ?: "Could not extract audio") } },
      )
    }
  }

  fun applyDspFilterToSelectedAudio(
    filter: com.example.vanta.engine.audio.AudioStudioFilter,
    strength: Float,
  ) {
    val s = _uiState.value
    val clip = s.primarySelectedClip
    val asset = clip?.let { c -> s.project.mediaPool.firstOrNull { it.id == c.mediaAssetId } }
    val path = asset?.uriString?.let { android.net.Uri.parse(it).path }
    if (clip == null || asset?.type != MediaType.AUDIO || path.isNullOrBlank() || !java.io.File(path).exists()) {
      _uiState.update { it.copy(statusMessage = "Select a recorded, TTS, extracted, or stock WAV audio clip first") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Applying ${filter.label}...") }
      val res = audioStudioEngine.applyOfflineDspFilterToFile(path, filter, strength)
      _uiState.update { it.copy(isRunningAiTask = false) }
      res.fold(
        onSuccess = { out ->
          val newUri = android.net.Uri.fromFile(java.io.File(out.filePath)).toString()
          val newAsset = asset.copy(
            id = java.util.UUID.randomUUID().toString(),
            displayName = "${asset.displayName} (${filter.label})",
            uriString = newUri,
            waveformPeaks = out.waveformPeaks,
            sampleRateHz = out.sampleRateHz,
          )
          mutateProject("Audio DSP: ${filter.label}") { proj ->
            val p2 = proj.copy(mediaPool = proj.mediaPool + newAsset)
            TimelineEngine.updateClip(p2, clip.id) { c ->
              c.copy(mediaAssetId = newAsset.id, label = "${c.label} · ${filter.label}")
            }
          }
          syncPlayerToCurrentPlayhead(forceSeek = true)
          _uiState.update { it.copy(statusMessage = "Applied ${filter.label} offline DSP filter") }
        },
        onFailure = { err -> _uiState.update { it.copy(statusMessage = err.message ?: "DSP failed") } },
      )
    }
  }

  private fun addSynthesizedAudioResultToTimeline(
    out: com.example.vanta.engine.audio.AudioSynthesisResult,
    title: String,
  ) {
    val durTicks = Timebase.millisToTicks(out.durationMs)
    val newAsset = MediaAsset(
      id = java.util.UUID.randomUUID().toString(),
      displayName = title,
      uriString = android.net.Uri.fromFile(java.io.File(out.filePath)).toString(),
      mimeType = "audio/wav",
      type = MediaType.AUDIO,
      durationTicks = durTicks,
      sampleRateHz = out.sampleRateHz,
      hasAudio = true,
      waveformPeaks = out.waveformPeaks,
    )
    var createdId: String? = null
    mutateProject("Add $title") { proj ->
      val p2 = proj.copy(mediaPool = proj.mediaPool + newAsset)
      val (updated, clip) = TimelineEngine.addAssetToTimeline(p2, newAsset, atTick = _livePlayheadTicks.value)
      createdId = clip?.id
      updated
    }
    createdId?.let { id ->
      _uiState.update {
        it.copy(
          selectedClipIds = setOf(id),
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Added '$title' to audio track",
        )
      }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
  }

  fun toggleFavoriteStockClip(itemId: String) {
    _uiState.update { s ->
      val next = if (itemId in s.favoriteStockClipIds) s.favoriteStockClipIds - itemId else s.favoriteStockClipIds + itemId
      s.copy(favoriteStockClipIds = next)
    }
  }

  fun addStockClipToTimeline(item: com.example.vanta.data.media.StockClipCatalogItem) {
    viewModelScope.launch {
      _uiState.update { it.copy(isImportingMedia = true, statusMessage = "Preparing '${item.title}'...") }
      val asset = com.example.vanta.data.media.VantaClipsStudioCatalog.materializeStockAsset(getApplication(), item)
      var createdId: String? = null
      mutateProject("Add Stock: ${item.title}") { proj ->
        val p2 = proj.copy(mediaPool = proj.mediaPool + asset)
        val (updated, clip) = TimelineEngine.addAssetToTimeline(p2, asset, atTick = _livePlayheadTicks.value)
        createdId = clip?.id
        updated
      }
      _uiState.update { s ->
        s.copy(
          isImportingMedia = false,
          selectedClipIds = createdId?.let { setOf(it) } ?: s.selectedClipIds,
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Added '${item.title}' (${item.licenseNotice})",
        )
      }
      syncPlayerToCurrentPlayhead(forceSeek = true)
    }
  }

  // --- Ripple Engine Controls ---

  fun updateSelectedRipple(transformRipple: (RippleSettings) -> RippleSettings) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Adjust Ripple") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(ripple = transformRipple(it.ripple)) }
    }
  }

  fun applyRippleImpactCombo(style: RippleStyle) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Ripple + Shake + Flash") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val flashFx = VantaFxCatalog.allEffects.first { it.fxId == "lit_white_flash" }
        clip.copy(
          ripple = clip.ripple.copy(enabled = true, style = style, strength = 0.55f, chromaticShift = 0.45f),
          camera = CameraEngine.presetDefaults(CameraMovementPreset.RGB_IMPACT_SHAKE),
          effects = (clip.effects.filterNot { it.fxId == "lit_white_flash" } +
            VantaFxCatalog.instantiateEffect(flashFx)),
        )
      }
    }
  }

  // --- Quality Engine ---

  fun updateSelectedQuality(transformQ: (QualityEnhancementSettings) -> QualityEnhancementSettings) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Quality Enhance") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(quality = transformQ(it.quality)) }
    }
  }

  // --- FX Browser & 1-Tap Effect Import ---

  fun addFxToSelectedClip(entry: FxCatalogEntry) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first to apply '${entry.name}'") }
      return
    }
    val item = VantaFxCatalog.instantiateEffect(entry)
    var imported = true
    mutateProject("Import FX: ${entry.name}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val existing = clip.effects.firstOrNull { it.fxId == entry.fxId && it.sourceNodeId == null }
        if (existing != null) {
          imported = false
          clip.copy(effects = clip.effects.filterNot { it.id == existing.id })
        } else {
          imported = true
          clip.copy(effects = clip.effects + item)
        }
      }
    }
    _uiState.update { s ->
      s.copy(
        recentFxIds = (listOf(entry.fxId) + s.recentFxIds.filterNot { id -> id == entry.fxId }).take(10),
        statusMessage = if (imported) "Imported '${entry.name}' to clip" else "Removed '${entry.name}'",
      )
    }
  }

  fun applySignaturePreset(preset: SignaturePresetDefinition) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first to apply '${preset.name}'") }
      return
    }
    val fxItems = preset.effectIds.mapNotNull { fxId ->
      VantaFxCatalog.allEffects.firstOrNull { it.fxId == fxId }?.let { VantaFxCatalog.instantiateEffect(it) }
    }
    val cc = preset.colorPresetName?.let { name ->
      VantaFxCatalog.ccPresets.firstOrNull { it.name == name }?.adjustments
    }
    mutateProject("Preset: ${preset.name}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(
          effects = (clip.effects.filterNot { existing -> fxItems.any { it.fxId == existing.fxId } }) + fxItems,
          color = cc ?: clip.color,
          ripple = if ("dst_ripple" in preset.effectIds || "dst_shockwave" in preset.effectIds) {
            clip.ripple.copy(enabled = true, style = RippleStyle.SHOCKWAVE)
          } else {
            clip.ripple
          },
          camera = if ("cam_impact_shake" in preset.effectIds || "cam_zoom_punch" in preset.effectIds) {
            CameraEngine.presetDefaults(CameraMovementPreset.IMPACT_ZOOM)
          } else {
            clip.camera
          },
        )
      }
    }
    _uiState.update { it.copy(statusMessage = "Imported '${preset.name}' effects") }
  }

  fun applySuiteFeature(feature: StudioSuiteFeature) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first to apply '${feature.name}'") }
      return
    }
    val fxItems = feature.effectIds.mapNotNull { fxId ->
      VantaFxCatalog.allEffects.firstOrNull { it.fxId == fxId }?.let { VantaFxCatalog.instantiateEffect(it) }
    }
    val ccAdjust = feature.ccPresetName?.let { name ->
      VantaFxCatalog.ccPresets.firstOrNull { it.name == name }?.adjustments
    } ?: feature.colorDelta

    var timingChanged = false
    mutateProject("${feature.suite.label}: ${feature.name}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val nextVelocity = when {
          feature.velocityPreset != null -> VelocityEngine.presetProfile(feature.velocityPreset).let { prof ->
            if (feature.forceReverse != null) prof.copy(isReversed = feature.forceReverse) else prof
          }
          feature.forceReverse != null -> clip.velocity.copy(
            isReversed = feature.forceReverse,
            interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
            motionBlurAmount = maxOf(clip.velocity.motionBlurAmount, 0.35f),
          )
          else -> clip.velocity
        }
        if (nextVelocity != clip.velocity) timingChanged = true

        val nextCamera = feature.cameraPreset?.let { CameraEngine.presetDefaults(it) } ?: clip.camera
        val nextRipple = feature.rippleStyle?.let { st ->
          clip.ripple.copy(enabled = true, style = st, strength = maxOf(clip.ripple.strength, 0.45f))
        } ?: clip.ripple
        val nextQuality = if (feature.smartSharpen > 0f) {
          clip.quality.copy(
            smartSharpen = maxOf(clip.quality.smartSharpen, feature.smartSharpen),
            detailEnhance = maxOf(clip.quality.detailEnhance, feature.smartSharpen * 0.7f),
            antiAlias = true,
          )
        } else {
          clip.quality
        }
        val nextAnime = feature.animeBoost?.let { boost ->
          clip.animeFx.copy(
            auraColor = if (boost.auraIntensity > 0f) boost.auraColor else clip.animeFx.auraColor,
            auraIntensity = maxOf(clip.animeFx.auraIntensity, boost.auraIntensity),
            speedLines = maxOf(clip.animeFx.speedLines, boost.speedLines),
            letterboxRatio = maxOf(clip.animeFx.letterboxRatio, boost.letterboxRatio),
            vhsRetro = maxOf(clip.animeFx.vhsRetro, boost.vhsRetro),
            mangaInk = maxOf(clip.animeFx.mangaInk, boost.mangaInk),
            impactInvert = maxOf(clip.animeFx.impactInvert, boost.impactInvert),
            beatPulseStrength = maxOf(clip.animeFx.beatPulseStrength, boost.beatPulseStrength),
            particleTheme = if (boost.particleTheme != com.example.vanta.core.model.AnimeParticleTheme.NONE) {
              boost.particleTheme
            } else {
              clip.animeFx.particleTheme
            },
            particleDensity = maxOf(clip.animeFx.particleDensity, boost.particleDensity),
            introTransition = if (boost.introTransition != com.example.vanta.core.model.AnimeTransitionStyle.NONE) {
              boost.introTransition
            } else {
              clip.animeFx.introTransition
            },
          )
        } ?: clip.animeFx

        var nextGraph = clip.nodeGraph
        feature.nodeTypes.take(2).forEach { nodeType ->
          if (nextGraph.nodes.none { it.type == nodeType }) {
            nextGraph = NodeCompositorEngine.addNode(nextGraph, nodeType)
          }
        }

        clip.copy(
          effects = clip.effects.filterNot { existing -> fxItems.any { it.fxId == existing.fxId } } + fxItems,
          color = ccAdjust ?: clip.color,
          camera = nextCamera,
          velocity = nextVelocity,
          speed = if (nextVelocity != clip.velocity) VelocityEngine.averageSpeed(nextVelocity) else clip.speed,
          ripple = nextRipple,
          quality = nextQuality,
          animeFx = nextAnime,
          nodeGraph = nextGraph,
        )
      }
    }
    if (timingChanged) {
      syncPlayerToCurrentPlayhead(forceSeek = true)
    }
    _uiState.update { state ->
      val prevSet = state.appliedSuiteIds[clipId].orEmpty()
      state.copy(
        appliedSuiteIds = state.appliedSuiteIds + (clipId to (prevSet + feature.id)),
        statusMessage = "Applied ${feature.suite.label} '${feature.name}'",
      )
    }
  }

  fun toggleSmoothReverseOnSelected() {
    val clipId = resolveOrSelectTargetClipId() ?: run {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first to reverse") }
      return
    }
    var enabledRev = false
    mutateProject("Toggle Smooth Reverse") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        enabledRev = !clip.velocity.isReversed
        val nextVel = clip.velocity.copy(
          isReversed = enabledRev,
          preset = if (enabledRev && clip.velocity.preset == VelocityPreset.NORMAL) {
            VelocityPreset.REVERSE_FLOW
          } else {
            clip.velocity.preset
          },
          interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
          motionBlurAmount = maxOf(clip.velocity.motionBlurAmount, 0.38f),
        )
        clip.copy(velocity = nextVel)
      }
    }
    if (enabledRev) {
      buildReverseProxyForClip(clipId)
    } else {
      cancelReverseBuild()
      syncPlayerToCurrentPlayhead(forceSeek = true)
      _uiState.update { it.copy(statusMessage = "Forward playback restored") }
    }
  }

  fun buildReverseProxyForClip(clipId: String) {
    val state = _uiState.value
    val clip = state.project.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId } ?: return
    val asset = state.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    if (asset.type != MediaType.VIDEO) {
      syncPlayerToCurrentPlayhead(forceSeek = true)
      return
    }
    if (ReverseVideoCacheEngine.hasValidProxy(clip)) {
      syncPlayerToCurrentPlayhead(forceSeek = true)
      _uiState.update { it.copy(statusMessage = "Smooth Reverse ready") }
      return
    }

    reverseBuildJob?.cancel()
    reverseBuildJob = viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBuildingReverseVideo = true,
          reverseBuildProgress = 0.04f,
          reverseBuildClipId = clipId,
          statusMessage = "Building smooth reverse cache...",
        )
      }
      val uri = reverseVideoCache.getOrBuildReversedVideo(asset, clip) { prog ->
        _uiState.update { s -> s.copy(reverseBuildProgress = prog) }
      }
      if (uri != null) {
        _uiState.update { cur ->
          val updatedProj = TimelineEngine.updateClip(cur.project, clipId) { c ->
            c.copy(reversedVideoProxyUri = uri)
          }
          cur.copy(
            project = updatedProj,
            isBuildingReverseVideo = false,
            reverseBuildProgress = 1f,
            reverseBuildClipId = null,
            statusMessage = "Smooth Reverse ready for 60fps playback",
          )
        }
        scheduleAutosave()
        syncPlayerToCurrentPlayhead(forceSeek = true)
      } else {
        _uiState.update {
          it.copy(
            isBuildingReverseVideo = false,
            reverseBuildProgress = 0f,
            reverseBuildClipId = null,
            statusMessage = "Using throttled keyframe reverse scrubbing",
          )
        }
        syncPlayerToCurrentPlayhead(forceSeek = true)
      }
    }
  }

  fun cancelReverseBuild() {
    reverseBuildJob?.cancel()
    reverseBuildJob = null
    _uiState.update {
      it.copy(
        isBuildingReverseVideo = false,
        reverseBuildProgress = 0f,
        reverseBuildClipId = null,
      )
    }
  }

  fun applyOpticalSlowMo(speedMultiplier: Float) {
    val clipId = resolveOrSelectTargetClipId() ?: run {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first for Slow-Mo") }
      return
    }
    val clamped = speedMultiplier.coerceIn(0.15f, 3.0f)
    mutateProject("Optical Slow-Mo %.2fx".format(clamped)) { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val wasReversed = clip.velocity.isReversed
        val profile = VelocityProfile(
          preset = if (clamped <= 0.35f) VelocityPreset.TWIXTOR_OPTICAL_SLOW else VelocityPreset.SMOOTH_SLOW_MO,
          points = listOf(
            VelocityKeyframePoint(normalizedTime = 0f, speedMultiplier = (clamped * 1.4f).coerceAtMost(1.4f)),
            VelocityKeyframePoint(normalizedTime = 0.2f, speedMultiplier = clamped),
            VelocityKeyframePoint(normalizedTime = 0.8f, speedMultiplier = clamped),
            VelocityKeyframePoint(normalizedTime = 1f, speedMultiplier = (clamped * 1.4f).coerceAtMost(1.4f)),
          ),
          isReversed = wasReversed,
          interpolationMode = FrameInterpolationMode.OPTICAL_FLOW,
          motionBlurAmount = if (clamped < 0.75f) 0.48f else 0.2f,
        )
        clip.copy(velocity = profile, speed = clamped)
      }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
    _uiState.update {
      it.copy(statusMessage = "Optical Flow speed set to %.2fx".format(clamped))
    }
  }

  fun clearEffectsOnSelected() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Clear Clip FX") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(
          effects = emptyList(),
          ripple = RippleSettings(),
          camera = CameraRigSettings(),
          animeFx = AnimeStyleConfig(),
          color = ColorAdjustments(),
          quality = QualityEnhancementSettings(),
        )
      }
    }
    _uiState.update { state ->
      state.copy(
        appliedSuiteIds = state.appliedSuiteIds - clipId,
        statusMessage = "Cleared effects on selected clip",
      )
    }
  }

  // --- TikTok Anime / AMV / Phonk Lab ---

  fun applyAnimePreset(preset: AnimeStylePreset) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import a video or photo first to apply '${preset.name}'") }
      return
    }
    val fxItems = preset.effectIds.mapNotNull { fxId ->
      VantaFxCatalog.allEffects.firstOrNull { it.fxId == fxId }?.let { VantaFxCatalog.instantiateEffect(it) }
    }
    mutateProject("Anime Preset: ${preset.name}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(
          color = preset.color,
          camera = preset.camera,
          velocity = preset.velocity,
          speed = VelocityEngine.averageSpeed(preset.velocity),
          ripple = preset.ripple,
          quality = preset.quality,
          animeFx = preset.animeFx.copy(
            captionText = clip.animeFx.captionText,
            captionStyle = clip.animeFx.captionStyle,
            captionPositionY = clip.animeFx.captionPositionY,
          ),
          effects = fxItems,
        )
      }
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
    _uiState.update { it.copy(statusMessage = "Imported '${preset.name}' style") }
  }

  fun updateSelectedAnimeFx(transformAnime: (AnimeStyleConfig) -> AnimeStyleConfig) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Anime FX") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(animeFx = transformAnime(clip.animeFx))
      }
    }
  }

  fun runBeatSyncAutoEdit(bpm: Int = 135) {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import a clip first for Beat Sync") }
      return
    }
    mutateProject("Beat Sync ($bpm BPM)") { proj ->
      TikTokAnimeEngine.applyBeatSyncEdit(proj, clipId, bpm)
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
    _uiState.update { it.copy(statusMessage = "Generated $bpm BPM beat-sync velocity & drops") }
  }

  fun triggerImpactFrame() {
    val clipId = resolveOrSelectTargetClipId()
    if (clipId == null) {
      _uiState.update { it.copy(statusMessage = "Import a clip first to punch Impact Frame") }
      return
    }
    val tick = _uiState.value.playheadTicks
    mutateProject("Impact Frame") { proj ->
      TikTokAnimeEngine.triggerImpactFrameAtTick(proj, clipId, tick)
    }
    syncPlayerToCurrentPlayhead(forceSeek = true)
    _uiState.update { it.copy(statusMessage = "Punched Impact Frame + Flash Slam") }
  }

  fun convertProjectToTikTok9x16() {
    mutateProject("TikTok 9:16 60fps") { proj ->
      TikTokAnimeEngine.convertToTikTokVertical9x16(proj)
    }
    _uiState.update { it.copy(statusMessage = "Sequence converted to 1080×1920 9:16 @ 60fps") }
  }

  fun toggleFxFavorite(fxId: String) {
    _uiState.update { s ->
      val next = if (fxId in s.favoriteFxIds) s.favoriteFxIds - fxId else s.favoriteFxIds + fxId
      s.copy(favoriteFxIds = next)
    }
  }

  fun updateEffectItem(effectId: String, transformItem: (ClipEffectItem) -> ClipEffectItem) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val tick = _livePlayheadTicks.value
    mutateProject("Update Effect") { proj ->
      var next = TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(effects = clip.effects.map { if (it.id == effectId) transformItem(it) else it })
      }
      val before = proj.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
        ?.effects?.firstOrNull { it.id == effectId }
      val after = next.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
        ?.effects?.firstOrNull { it.id == effectId }
      val hasKf = next.activeSequence.tracks.flatMap { it.clips }.firstOrNull { it.id == clipId }
        ?.keyframes?.any {
          it.property == KeyframedProperty.EFFECT_INTENSITY &&
            (it.targetEffectId == null || it.targetEffectId == effectId)
        } == true
      if (hasKf && before != null && after != null && before.intensity != after.intensity) {
        next = TimelineEngine.upsertKeyframe(
          project = next,
          clipId = clipId,
          property = KeyframedProperty.EFFECT_INTENSITY,
          timelineTick = tick,
          value = after.intensity,
          targetEffectId = effectId,
        )
      }
      next
    }
  }

  fun updateEffectTargetScope(
    effectId: String,
    scope: EffectTargetScope,
    targetClipIds: Set<String> = _uiState.value.selectedClipIds,
    targetGroupId: String? = _uiState.value.primarySelectedClip?.groupId,
  ) {
    updateEffectItem(effectId) { fx ->
      fx.copy(
        targetScope = scope,
        targetClipIds = if (scope == EffectTargetScope.MULTI_SELECTED) targetClipIds.toList() else emptyList(),
        targetGroupId = if (scope == EffectTargetScope.GROUP) targetGroupId else null,
      )
    }
  }

  fun removeEffectItem(effectId: String) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Remove Effect") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(effects = clip.effects.filterNot { it.id == effectId })
      }
    }
  }

  fun moveEffectItem(effectId: String, delta: Int) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Reorder Effect") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val idx = clip.effects.indexOfFirst { it.id == effectId }
        val target = idx + delta
        if (idx < 0 || target !in clip.effects.indices) clip else {
          val mutable = clip.effects.toMutableList()
          val item = mutable.removeAt(idx)
          mutable.add(target, item)
          clip.copy(effects = mutable)
        }
      }
    }
  }

  fun copyEffectsStack() {
    val clip = _uiState.value.primarySelectedClip ?: return
    _uiState.update {
      it.copy(
        copiedEffectsStack = clip.effects.map { fx -> fx.copy() },
        statusMessage = "Copied ${clip.effects.size} effect(s)",
      )
    }
  }

  fun pasteEffectsStack() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val copied = _uiState.value.copiedEffectsStack
    if (copied.isEmpty()) return
    mutateProject("Paste Effects") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(effects = clip.effects + copied.map { it.copy(id = java.util.UUID.randomUUID().toString()) })
      }
    }
  }

  // --- Node Motion Studio Engine ---

  fun toggleNodeWorkspaceExpanded() {
    _uiState.update { it.copy(isNodeWorkspaceExpanded = !it.isNodeWorkspaceExpanded) }
  }

  fun setNodeStudioMode(mode: NodeStudioMode) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Node Mode: ${mode.label}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.switchModePreservingWork(clip, mode))
      }
    }
  }

  fun addCompositorNode(
    type: CompositorNodeType,
    x: Float? = null,
    y: Float? = null,
    attachTargetNodeId: String? = null,
  ) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    mutateProject("Add Node: ${type.label}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.addNode(clip.nodeGraph, type, x, y, attachTargetNodeId))
      }
    }
  }

  fun removeCompositorNode(nodeId: String) = removeCompositorNodes(setOf(nodeId))

  fun removeCompositorNodes(nodeIds: Set<String>) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    if (nodeIds.isEmpty()) return
    mutateProject("Delete Node(s)") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.removeNodes(clip.nodeGraph, nodeIds))
      }
    }
  }

  fun duplicateCompositorNodes(nodeIds: Set<String>) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    if (nodeIds.isEmpty()) return
    mutateProject("Duplicate Node(s)") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val (updated, _) = NodeCompositorEngine.duplicateNodes(clip.nodeGraph, nodeIds)
        clip.copy(nodeGraph = updated)
      }
    }
  }

  fun copyCompositorNodes(nodeIds: Set<String>) {
    val clip = _uiState.value.primarySelectedClip ?: return
    val nodes = clip.nodeGraph.nodes.filter {
      it.id in nodeIds && it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    if (nodes.isEmpty()) {
      _uiState.update { it.copy(statusMessage = "Select 1+ non-root nodes to copy") }
      return
    }
    val ids = nodes.map { it.id }.toSet()
    val conns = clip.nodeGraph.connections.filter { it.fromNodeId in ids && it.toNodeId in ids }
    _uiState.update {
      it.copy(
        copiedNodes = nodes,
        copiedNodeConnections = conns,
        statusMessage = "Copied ${nodes.size} node(s)",
      )
    }
  }

  fun pasteCompositorNodes() {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    val copied = _uiState.value.copiedNodes
    if (copied.isEmpty()) return
    mutateProject("Paste Node(s)") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val (updated, _) = NodeCompositorEngine.pasteNodes(
          clip.nodeGraph,
          copied,
          _uiState.value.copiedNodeConnections,
        )
        clip.copy(nodeGraph = updated)
      }
    }
  }

  fun connectCompositorSockets(
    fromNodeId: String,
    fromSocketId: String,
    toNodeId: String,
    toSocketId: String,
  ) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    val clip = _uiState.value.primarySelectedClip ?: return
    val (nextGraph, validation) = NodeCompositorEngine.connectNodes(
      clip.nodeGraph,
      fromNodeId,
      toNodeId,
      fromSocketId,
      toSocketId,
    )
    if (!validation.isValid) {
      _uiState.update { it.copy(statusMessage = validation.reason ?: "Invalid connection") }
      return
    }
    mutateProject("Connect Nodes") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(nodeGraph = nextGraph) }
    }
  }

  fun disconnectCompositorConnection(connectionId: String) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    mutateProject("Disconnect Node Wire") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.disconnectConnection(clip.nodeGraph, connectionId))
      }
    }
  }

  fun updateCompositorNode(nodeId: String, transformNode: (CompositorNode) -> CompositorNode) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    mutateProject("Update Node") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        val updated = clip.nodeGraph.copy(
          nodes = clip.nodeGraph.nodes.map { if (it.id == nodeId) transformNode(it) else it },
        )
        clip.copy(nodeGraph = updated)
      }
    }
  }

  fun toggleNodeKeyframe(nodeId: String, paramKey: String, currentValue: Float) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    val clip = _uiState.value.primarySelectedClip ?: return
    val dur = clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()
    val normT = ((_uiState.value.playheadTicks - clip.timelineStartTicks).toFloat() / dur).coerceIn(0f, 1f)
    updateCompositorNode(nodeId) { node ->
      val existing = node.keyframes.firstOrNull {
        it.paramKey == paramKey && abs(it.normalizedTime - normT) < 0.025f
      }
      val nextKfs = if (existing != null) {
        node.keyframes.filterNot { it.id == existing.id }
      } else {
        (node.keyframes + NodeParamKeyframe(
          paramKey = paramKey,
          normalizedTime = normT,
          value = currentValue,
          interpolation = InterpolationMode.EASE_IN_OUT,
        )).sortedBy { it.normalizedTime }
      }
      node.copy(keyframes = nextKfs)
    }
  }

  fun groupSelectedCompositorNodes(nodeIds: Set<String>, groupName: String) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    if (nodeIds.size < 2) {
      _uiState.update { it.copy(statusMessage = "Select 2+ nodes to create a group") }
      return
    }
    mutateProject("Group Nodes") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.groupSelectedNodes(clip.nodeGraph, nodeIds, groupName))
      }
    }
  }

  fun ungroupCompositorGroup(groupId: String) {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    mutateProject("Ungroup Nodes") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.ungroup(clip.nodeGraph, groupId))
      }
    }
  }

  fun autoLayoutCompositorNodes() {
    val clipId = _uiState.value.selectedClipIds.firstOrNull() ?: return
    mutateProject("Auto Layout Nodes") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(nodeGraph = NodeCompositorEngine.autoLayout(clip.nodeGraph))
      }
    }
    _uiState.update { it.copy(statusMessage = "Arranged node graph") }
  }

  fun applyNodePreset(preset: NodeGraphPreset) {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val currentMode = _uiState.value.primarySelectedClip?.nodeGraph?.mode ?: NodeStudioMode.SIMPLE
    mutateProject("Node Preset: ${preset.name}") { proj ->
      TimelineEngine.updateClip(proj, clipId) { clip ->
        clip.copy(
          nodeGraph = preset.graph.copy(
            mode = currentMode,
            activePresetName = preset.name,
          ),
        )
      }
    }
    _uiState.update { it.copy(statusMessage = "Imported node rig '${preset.name}'") }
  }

  fun copyClipNodeGraph() {
    val clip = _uiState.value.primarySelectedClip ?: return
    _uiState.update {
      it.copy(
        copiedClipNodeGraph = clip.nodeGraph.copy(),
        statusMessage = "Copied node graph from '${clip.label}'",
      )
    }
  }

  fun pasteClipNodeGraph() {
    val clipId = resolveOrSelectTargetClipId() ?: return
    val copied = _uiState.value.copiedClipNodeGraph ?: return
    mutateProject("Paste Node Graph") { proj ->
      TimelineEngine.updateClip(proj, clipId) { it.copy(nodeGraph = copied.copy()) }
    }
    _uiState.update { it.copy(statusMessage = "Pasted node graph to clip") }
  }

  fun saveCustomNodePreset(name: String, description: String) {
    val clip = _uiState.value.primarySelectedClip ?: return
    val cleanName = name.trim().ifEmpty { "Custom Rig ${_uiState.value.nodePresets.size + 1}" }
    val newPreset = NodeGraphPreset(
      name = cleanName,
      description = description.ifBlank { "Saved user node rig" },
      category = "Custom",
      isBuiltIn = false,
      graph = clip.nodeGraph.copy(activePresetName = cleanName),
    )
    viewModelScope.launch {
      val nextList = _uiState.value.nodePresets + newPreset
      nodePresetRepo.saveCustomPresets(nextList)
      _uiState.update {
        it.copy(
          nodePresets = nextList,
          statusMessage = "Saved node preset '$cleanName'",
        )
      }
    }
  }

  fun renameCustomNodePreset(presetId: String, newName: String) {
    val clean = newName.trim().ifEmpty { return }
    viewModelScope.launch {
      val nextList = _uiState.value.nodePresets.map {
        if (it.id == presetId && !it.isBuiltIn) it.copy(name = clean) else it
      }
      nodePresetRepo.saveCustomPresets(nextList)
      _uiState.update { it.copy(nodePresets = nextList, statusMessage = "Renamed preset to '$clean'") }
    }
  }

  fun deleteCustomNodePreset(presetId: String) {
    viewModelScope.launch {
      val nextList = _uiState.value.nodePresets.filterNot { it.id == presetId && !it.isBuiltIn }
      nodePresetRepo.saveCustomPresets(nextList)
      _uiState.update { it.copy(nodePresets = nextList, statusMessage = "Deleted custom preset") }
    }
  }

  fun showExportNodePresetJson() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val name = clip.nodeGraph.activePresetName ?: "${clip.label} Rig"
    val json = nodePresetRepo.exportPresetJson(name, clip.nodeGraph)
    _uiState.update { it.copy(exportedNodePresetJson = json) }
  }

  fun dismissExportNodePresetJson() {
    _uiState.update { it.copy(exportedNodePresetJson = null) }
  }

  fun importNodePresetJson(rawJson: String) {
    val imported = nodePresetRepo.importPresetJson(rawJson)
    if (imported == null) {
      _uiState.update { it.copy(statusMessage = "Invalid node preset JSON") }
      return
    }
    viewModelScope.launch {
      val nextList = _uiState.value.nodePresets + imported
      nodePresetRepo.saveCustomPresets(nextList)
      _uiState.update {
        it.copy(
          nodePresets = nextList,
          statusMessage = "Imported preset '${imported.name}'",
        )
      }
      applyNodePreset(imported)
    }
  }

  // --- VANTA AI Tools (Real On-Device Processing) ---

  fun runBeatDetectionOnSelected() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val asset = _uiState.value.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Analyzing audio flux for beats...") }
      val result = VantaAiEngine.detectBeats(getApplication(), asset, clip)
      if (result.beatTicks.isEmpty()) {
        _uiState.update { it.copy(isRunningAiTask = false, statusMessage = "No beat transients found in clip") }
        return@launch
      }
      mutateProject("AI Beat Markers") { proj ->
        var acc = proj
        result.beatTicks.forEachIndexed { idx, tick ->
          acc = TimelineEngine.addMarker(acc, tick, "Beat ${idx + 1}")
        }
        acc
      }
      _uiState.update {
        it.copy(
          isRunningAiTask = false,
          statusMessage = "Detected ~${result.estimatedBpm} BPM · Placed ${result.beatTicks.size} beat markers",
        )
      }
    }
  }

  fun runSceneDetectionOnSelected() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val asset = _uiState.value.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    if (asset.type != MediaType.VIDEO) {
      _uiState.update { it.copy(statusMessage = "Select a video clip for Scene Cut Detection") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Scanning frames for scene cuts...") }
      val cuts = VantaAiEngine.detectSceneCuts(getApplication(), asset, clip)
      if (cuts.isEmpty()) {
        _uiState.update { it.copy(isRunningAiTask = false, statusMessage = "No hard scene cuts detected") }
        return@launch
      }
      mutateProject("AI Scene Cuts") { proj ->
        var acc = proj
        cuts.forEachIndexed { idx, tick ->
          acc = TimelineEngine.addMarker(acc, tick, "Cut ${idx + 1}")
        }
        acc
      }
      _uiState.update {
        it.copy(isRunningAiTask = false, statusMessage = "Marked ${cuts.size} scene transition(s)")
      }
    }
  }

  fun runMotionTrackingOnSelected() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val asset = _uiState.value.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    if (asset.type != MediaType.VIDEO) {
      _uiState.update { it.copy(statusMessage = "Select a video clip for Motion Tracking") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Tracking subject motion across frames...") }
      val tracked = VantaAiEngine.trackSubjectMotion(getApplication(), asset, clip)
      if (tracked.isEmpty()) {
        _uiState.update { it.copy(isRunningAiTask = false, statusMessage = "Tracking could not extract frames") }
        return@launch
      }
      mutateProject("AI Motion Track") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { c ->
          val nonPos = c.keyframes.filterNot {
            it.property == KeyframedProperty.POSITION_X || it.property == KeyframedProperty.POSITION_Y
          }
          c.copy(keyframes = (nonPos + tracked).sortedBy { it.relativeTick })
        }
      }
      _uiState.update {
        it.copy(isRunningAiTask = false, statusMessage = "Generated ${tracked.size} tracking keyframes")
      }
    }
  }

  fun runAutoReframeOnSelected() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val asset = _uiState.value.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    val seq = _uiState.value.project.activeSequence
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Computing subject saliency center...") }
      val res = VantaAiEngine.autoReframe(getApplication(), asset, clip, seq.width, seq.height)
      mutateProject("AI Auto Reframe") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { c ->
          c.copy(
            transform = c.transform.copy(
              positionX = res.positionX,
              positionY = res.positionY,
              scale = res.scale,
            ),
          )
        }
      }
      _uiState.update { it.copy(isRunningAiTask = false, statusMessage = "Reframed clip to ${seq.width}×${seq.height}") }
    }
  }

  fun runColorMatchOnSelected() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val pool = _uiState.value.project.mediaPool.filter { it.type == MediaType.VIDEO || it.type == MediaType.IMAGE }
    val targetAsset = pool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    val refAsset = pool.firstOrNull { it.id != targetAsset.id } ?: run {
      _uiState.update { it.copy(statusMessage = "Import 2+ visual clips to color match against a reference") }
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Matching grade to '${refAsset.displayName}'...") }
      val matched = VantaAiEngine.matchColor(getApplication(), targetAsset, refAsset)
      mutateProject("AI Color Match") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { it.copy(color = matched) }
      }
      _uiState.update { it.copy(isRunningAiTask = false, statusMessage = "Matched color to '${refAsset.displayName}'") }
    }
  }

  fun runAudioCleanupOnSelected() {
    val clip = _uiState.value.primarySelectedClip ?: return
    val asset = _uiState.value.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isRunningAiTask = true, statusMessage = "Analyzing audio loudness & noise floor...") }
      val res = VantaAiEngine.analyzeAudioCleanup(getApplication(), asset)
      mutateProject("AI Audio Cleanup") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { c ->
          c.copy(audio = c.audio.copy(volumeDb = res.recommendedGainDb, noiseGate = res.noiseGate))
        }
      }
      syncPlayerToCurrentPlayhead(forceSeek = false)
      _uiState.update {
        it.copy(
          isRunningAiTask = false,
          statusMessage = "Normalized gain (%+.1f dB) & gate".format(res.recommendedGainDb),
        )
      }
    }
  }

  // --- Quality Engine & Real MP4 Export ---

  fun updateExportConfig(transformConfig: (ExportConfig) -> ExportConfig) {
    _uiState.update { it.copy(exportConfig = transformConfig(it.exportConfig)) }
  }

  fun startMp4Export() {
    pausePlayback()
    val state = _uiState.value
    val audit = VantaAudioLibrary.auditSequenceAudioLicences(
      project = state.project,
      liveTracks = state.publishedMusicTracks,
    )
    if (!audit.canExport) {
      val blockerMsg = audit.blockers.firstOrNull()
        ?: "One or more music tracks are restricted or expired under their current licence."
      _uiState.update {
        it.copy(
          exportProgress = ExportUiProgress(
            isExporting = false,
            progressPercent = 0,
            errorMessage = blockerMsg,
          ),
          statusMessage = blockerMsg,
        )
      }
      return
    }
    exportEngine.startExport(state.project, state.exportConfig, viewModelScope) { progress ->
      _uiState.update { it.copy(exportProgress = progress) }
      if (progress.lastOutputPath != null) {
        _uiState.update { it.copy(statusMessage = "Export complete: ${progress.lastOutputPath.substringAfterLast('/')}") }
      } else if (progress.errorMessage != null) {
        _uiState.update { it.copy(statusMessage = "Export error: ${progress.errorMessage}") }
      }
    }
  }

  fun cancelMp4Export() {
    exportEngine.cancelExport()
    _uiState.update {
      it.copy(
        exportProgress = ExportUiProgress(isExporting = false, progressPercent = 0),
        statusMessage = "Export cancelled",
      )
    }
  }

  // --- Undo / Redo ---

  fun undo() {
    pausePlayback()
    val state = _uiState.value
    val restored = undoRedo.undo(state.project) ?: return
    val clamped = restored.playheadTicks.coerceIn(0L, restored.activeSequence.durationTicks)
    _livePlayheadTicks.value = clamped
    _uiState.update {
      it.copy(
        project = restored,
        playheadTicks = clamped,
        canUndo = undoRedo.canUndo,
        canRedo = undoRedo.canRedo,
        undoLabel = undoRedo.undoLabel,
        redoLabel = undoRedo.redoLabel,
        saveStatus = SaveStatus.UNSAVED,
      )
    }
    syncPlayerToCurrentPlayhead(forceSeek = true, useExactSeek = true)
    scheduleAutosave()
  }

  fun redo() {
    pausePlayback()
    val state = _uiState.value
    val restored = undoRedo.redo(state.project) ?: return
    val clamped = restored.playheadTicks.coerceIn(0L, restored.activeSequence.durationTicks)
    _livePlayheadTicks.value = clamped
    _uiState.update {
      it.copy(
        project = restored,
        playheadTicks = clamped,
        canUndo = undoRedo.canUndo,
        canRedo = undoRedo.canRedo,
        undoLabel = undoRedo.undoLabel,
        redoLabel = undoRedo.redoLabel,
        saveStatus = SaveStatus.UNSAVED,
      )
    }
    syncPlayerToCurrentPlayhead(forceSeek = true, useExactSeek = true)
    scheduleAutosave()
  }

  // --- Workspace & View Controls ---

  fun setWorkspaceMode(mode: WorkspaceMode) {
    val nextTab = when (mode) {
      WorkspaceMode.COLOR -> EffectsSubTab.CUSTOMIZE
      WorkspaceMode.AUDIO -> EffectsSubTab.LIBRARY
      WorkspaceMode.EDITING -> EffectsSubTab.LIBRARY
    }
    val nextPane = when (mode) {
      WorkspaceMode.COLOR -> BottomDockPane.EFFECTS
      WorkspaceMode.AUDIO -> BottomDockPane.MEDIA_POOL
      WorkspaceMode.EDITING -> BottomDockPane.TIMELINE
    }
    val nextLeft = if (mode == WorkspaceMode.AUDIO) LeftPanelTab.AUDIO else _uiState.value.leftTab
    val nextInspector = when (mode) {
      WorkspaceMode.COLOR -> InspectorTab.COLOR
      WorkspaceMode.AUDIO -> InspectorTab.AUDIO
      WorkspaceMode.EDITING -> InspectorTab.TRANSFORM
    }
    _uiState.update {
      it.copy(
        workspaceMode = mode,
        bottomPane = nextPane,
        activeEffectsTab = nextTab,
        leftTab = nextLeft,
        inspectorTab = nextInspector,
      )
    }
  }

  fun setLeftTab(tab: LeftPanelTab) = _uiState.update { it.copy(leftTab = tab) }
  fun setInspectorTab(tab: InspectorTab) = _uiState.update { it.copy(inspectorTab = tab) }
  fun toggleSnap() = _uiState.update { it.copy(snapEnabled = !it.snapEnabled) }
  fun toggleBeforeAfter() = _uiState.update { it.copy(beforeAfterEnabled = !it.beforeAfterEnabled) }
  fun toggleSafeGuides() = _uiState.update { it.copy(showSafeGuides = !it.showSafeGuides) }
  fun setPreviewResolution(res: PreviewResolution) = _uiState.update { it.copy(previewResolution = res) }

  fun zoomTimeline(multiplier: Float) {
    _uiState.update {
      it.copy(pixelsPerSecond = (it.pixelsPerSecond * multiplier).coerceIn(18f, 360f))
    }
  }

  fun setTimelinePixelsPerSecond(newPps: Float) {
    _uiState.update {
      it.copy(pixelsPerSecond = newPps.coerceIn(18f, 360f))
    }
  }

  fun fitSequenceToWidth(availableWidthDp: Float) {
    val durSec = Timebase.ticksToMillis(_uiState.value.project.activeSequence.durationTicks) / 1000f
    if (durSec <= 0.5f || availableWidthDp <= 80f) return
    val fitPps = ((availableWidthDp - 48f) / durSec).coerceIn(18f, 360f)
    _uiState.update { it.copy(pixelsPerSecond = fitPps) }
  }

  // --- Project Lifecycle & Sequence Settings ---

  fun renameProject(newName: String) {
    val clean = newName.trim().ifEmpty { return }
    mutateProject("Rename Project") { it.copy(name = clean, updatedAtEpochMs = System.currentTimeMillis()) }
  }

  fun updateSequenceSettings(width: Int, height: Int, rate: RationalRate) {
    mutateProject("Sequence Settings") { proj ->
      proj.updateActiveSequence { it.copy(width = width, height = height, frameRate = rate) }
    }
  }

  fun createNewProject(name: String, width: Int, height: Int, rate: RationalRate) {
    pausePlayback()
    viewModelScope.launch {
      val fresh = VantaProject.createNew(name.ifBlank { "Untitled Edit" }, width, height, rate)
      repository.saveProject(fresh)
      undoRedo.clear()
      val list = repository.listSavedProjects()
      _livePlayheadTicks.value = 0L
      _uiState.update {
        it.copy(
          destination = VantaDestination.EDITOR,
          project = fresh,
          playheadTicks = 0L,
          selectedClipIds = emptySet(),
          selectedMediaId = null,
          missingMediaAssetIds = emptySet(),
          canUndo = false,
          canRedo = false,
          saveStatus = SaveStatus.SAVED,
          savedProjects = list,
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Created project '${fresh.name}'",
        )
      }
      playbackController.syncState(fresh, 0L, isPlaying = false, forceSeek = true, useExactSeek = true)
    }
  }

  fun setThemeMode(mode: AppThemeMode) {
    runCatching { studioPrefs.edit().putString("nerd_motion_theme_mode", mode.name).apply() }
    _uiState.update { it.copy(themeMode = mode) }
  }

  fun setDifficultyMode(mode: StudioDifficultyMode) {
    runCatching { studioPrefs.edit().putString("nerd_motion_difficulty_mode", mode.name).apply() }
    _uiState.update { it.copy(difficultyMode = mode, statusMessage = "${mode.label} workspace active") }
  }

  fun toggleJoinCommunityGroup(groupId: String) {
    _uiState.update { state ->
      val next = if (groupId in state.joinedCommunityIds) {
        state.joinedCommunityIds - groupId
      } else {
        state.joinedCommunityIds + groupId
      }
      runCatching { studioPrefs.edit().putStringSet("nerd_motion_joined_communities", next).apply() }
      state.copy(joinedCommunityIds = next)
    }
  }

  fun createProjectFromTemplate(template: StudioProjectTemplate) {
    pausePlayback()
    viewModelScope.launch {
      var fresh = VantaProject.createNew(template.title, template.width, template.height, template.frameRate)
      repeat(template.extraVideoTracks) {
        fresh = TimelineEngine.addTrack(fresh, TrackType.VIDEO)
      }
      fresh = fresh.updateActiveSequence { seq ->
        seq.copy(
          beatGrid = seq.beatGrid.copy(estimatedBpm = template.bpmHint),
        )
      }
      repository.saveProject(fresh)
      undoRedo.clear()
      val list = repository.listSavedProjects()
      _livePlayheadTicks.value = 0L
      _uiState.update {
        it.copy(
          destination = VantaDestination.EDITOR,
          project = fresh,
          playheadTicks = 0L,
          selectedClipIds = emptySet(),
          selectedMediaId = null,
          missingMediaAssetIds = emptySet(),
          canUndo = false,
          canRedo = false,
          saveStatus = SaveStatus.SAVED,
          savedProjects = list,
          bottomPane = BottomDockPane.TIMELINE,
          statusMessage = "Started '${template.title}' (${template.width}x${template.height} · ${template.frameRate.label})",
        )
      }
      playbackController.syncState(fresh, 0L, isPlaying = false, forceSeek = true, useExactSeek = true)
    }
  }

  fun openSavedProject(projectId: String, targetPane: BottomDockPane = BottomDockPane.TIMELINE) {
    pausePlayback()
    viewModelScope.launch {
      val loaded = repository.loadProjectById(projectId) ?: return@launch
      undoRedo.clear()
      val savedSession = com.example.vanta.engine.exclusives.CreatorHealthSandboxEngine.restoreWorkspaceSession(getApplication(), loaded.id)
      val restoredTick = (savedSession?.first ?: loaded.playheadTicks).coerceIn(0L, loaded.activeSequence.durationTicks)
      val restoredPps = savedSession?.third?.coerceIn(20f, 360f)
      val restoredTab = savedSession?.second?.let { tabName -> runCatching { ProHubTab.valueOf(tabName) }.getOrNull() }
      val firstClip = loaded.activeSequence.tracks.flatMap { it.clips }.firstOrNull()
      _livePlayheadTicks.value = restoredTick
      _uiState.update {
        it.copy(
          destination = VantaDestination.EDITOR,
          project = loaded,
          playheadTicks = restoredTick,
          pixelsPerSecond = restoredPps ?: it.pixelsPerSecond,
          selectedClipIds = if (firstClip != null) setOf(firstClip.id) else emptySet(),
          selectedMediaId = loaded.mediaPool.firstOrNull()?.id,
          missingMediaAssetIds = emptySet(),
          canUndo = false,
          canRedo = false,
          saveStatus = SaveStatus.SAVED,
          bottomPane = targetPane,
          pro = if (restoredTab != null) it.pro.copy(activeProTab = restoredTab) else it.pro,
          statusMessage = "Loaded '${loaded.name}'",
        )
      }
      playbackController.syncState(loaded, restoredTick, isPlaying = false, forceSeek = true, useExactSeek = true)
      refreshMissingMediaAssets(loaded)
    }
  }

  fun duplicateSavedProject(projectId: String) {
    viewModelScope.launch {
      val copy = repository.duplicateProjectById(projectId) ?: return@launch
      val list = repository.listSavedProjects()
      _uiState.update {
        it.copy(
          savedProjects = list,
          statusMessage = "Duplicated '${copy.name}'",
        )
      }
    }
  }

  fun deleteSavedProject(projectId: String) {
    viewModelScope.launch {
      val deletingActive = _uiState.value.project.id == projectId
      repository.deleteProjectById(projectId)
      var list = repository.listSavedProjects()
      if (deletingActive) {
        val replacement = list.firstOrNull()?.let { repository.loadProjectById(it.id) }
          ?: VantaProject.createNew().also { repository.saveProject(it) }
        list = repository.listSavedProjects()
        undoRedo.clear()
        _livePlayheadTicks.value = replacement.playheadTicks
        _uiState.update {
          it.copy(
            project = replacement,
            playheadTicks = replacement.playheadTicks,
            selectedClipIds = emptySet(),
            selectedMediaId = replacement.mediaPool.firstOrNull()?.id,
            canUndo = false,
            canRedo = false,
            saveStatus = SaveStatus.SAVED,
            savedProjects = list,
            statusMessage = "Deleted project",
          )
        }
      } else {
        _uiState.update {
          it.copy(
            savedProjects = list,
            statusMessage = "Deleted project",
          )
        }
      }
    }
  }

  fun saveProjectNow() {
    viewModelScope.launch {
      _uiState.update { it.copy(saveStatus = SaveStatus.SAVING) }
      val tick = _livePlayheadTicks.value
      val current = _uiState.value.project.copy(
        playheadTicks = tick,
        updatedAtEpochMs = System.currentTimeMillis(),
      )
      repository.saveProject(current)
      com.example.vanta.engine.workflow.VantaWorkflowEngine.createBackupSnapshot(getApplication(), current)
      val list = repository.listSavedProjects()
      val updatedBackups = com.example.vanta.engine.workflow.VantaWorkflowEngine.listBackupSnapshots(getApplication())
      _uiState.update {
        it.copy(
          project = current,
          playheadTicks = tick,
          saveStatus = SaveStatus.SAVED,
          savedProjects = list,
          pro = it.pro.copy(backups = updatedBackups),
          statusMessage = "Project saved",
        )
      }
    }
  }

  fun showExportedJsonPreview() {
    viewModelScope.launch {
      val json = repository.exportProjectJson(_uiState.value.project)
      _uiState.update { it.copy(exportedJsonPreview = json) }
    }
  }

  fun dismissExportedJsonPreview() = _uiState.update { it.copy(exportedJsonPreview = null) }
  fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

  private fun mutateProject(actionLabel: String, transform: (VantaProject) -> VantaProject) {
    val current = _uiState.value.project.copy(playheadTicks = _livePlayheadTicks.value)
    val next = transform(current)
    if (next == current) return
    undoRedo.record(current, actionLabel)
    _uiState.update {
      it.copy(
        project = next,
        canUndo = undoRedo.canUndo,
        canRedo = undoRedo.canRedo,
        undoLabel = undoRedo.undoLabel,
        redoLabel = undoRedo.redoLabel,
        saveStatus = SaveStatus.UNSAVED,
      )
    }
    scheduleAutosave()
  }

  private fun scheduleAutosave() {
    autosaveJob?.cancel()
    autosaveJob = viewModelScope.launch {
      delay(1200L)
      val current = _uiState.value.project.copy(playheadTicks = _livePlayheadTicks.value)
      repository.writeAutosave(current)
    }
  }

  fun flushAutosaveSync() {
    runCatching {
      val current = _uiState.value.project.copy(
        playheadTicks = _livePlayheadTicks.value,
        updatedAtEpochMs = System.currentTimeMillis(),
      )
      repository.writeAutosaveSync(current)
      com.example.vanta.engine.exclusives.CreatorHealthSandboxEngine.saveWorkspaceSession(
        context = getApplication(),
        projectId = current.id,
        playheadTicks = current.playheadTicks,
        activeProTabName = _uiState.value.pro.activeProTab.name,
        pixelsPerSecond = _uiState.value.pixelsPerSecond,
      )
    }
  }

  private fun syncPlayerToCurrentPlayhead(forceSeek: Boolean, useExactSeek: Boolean = false) {
    val state = _uiState.value
    playbackController.syncState(state.project, _livePlayheadTicks.value, state.isPlaying, forceSeek, useExactSeek)
  }

  private fun computeSnapThresholdTicks(): Long {
    val pps = _uiState.value.pixelsPerSecond.coerceAtLeast(18f)
    val seconds = (14f / pps).toDouble()
    return Timebase.secondsToTicks(seconds).coerceAtLeast(Timebase.ticksPerFrame(_uiState.value.project.activeSequence.frameRate))
  }

  private fun replaceActiveProject(nextProject: VantaProject, message: String) {
    pausePlayback()
    undoRedo.record(_uiState.value.project, message)
    val clamped = nextProject.playheadTicks.coerceIn(0L, nextProject.activeSequence.durationTicks)
    _livePlayheadTicks.value = clamped
    _uiState.update {
      it.copy(
        destination = VantaDestination.EDITOR,
        project = nextProject,
        playheadTicks = clamped,
        selectedClipIds = emptySet(),
        missingMediaAssetIds = emptySet(),
        canUndo = undoRedo.canUndo,
        canRedo = undoRedo.canRedo,
        undoLabel = undoRedo.undoLabel,
        redoLabel = undoRedo.redoLabel,
        saveStatus = SaveStatus.UNSAVED,
        statusMessage = message,
      )
    }
    syncPlayerToCurrentPlayhead(forceSeek = true, useExactSeek = true)
    refreshMissingMediaAssets(nextProject)
    scheduleAutosave()
  }

  override fun onCleared() {
    playbackJob?.cancel()
    autosaveJob?.cancel()
    reverseBuildJob?.cancel()
    musicUserObserversJob?.cancel()
    musicAdminObserversJob?.cancel()
    exportEngine.cancelExport()
    musicPlayer.release()
    audioStudioEngine.shutdown()
    playbackController.release()
    super.onCleared()
  }
}
