package com.example.vanta.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import com.example.vanta.core.model.AdjustmentLayerPreset
import com.example.vanta.core.model.AudioFadeCurve
import com.example.vanta.core.model.AudioProConfig
import com.example.vanta.core.model.AudioScalarKeyframe
import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.BeatCutSuggestion
import com.example.vanta.core.model.BeatSuggestionType
import com.example.vanta.core.model.BeatVisualizerStyle
import com.example.vanta.core.model.BeforeAfterMode
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.ClipTransform
import com.example.vanta.core.model.CreativeFxConfig
import com.example.vanta.core.model.EditIntelligenceSuggestion
import com.example.vanta.core.model.EffectChainPreset
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.ImpactSequencePreset
import com.example.vanta.core.model.LookProfile
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.ObjectRemovalConfig
import com.example.vanta.core.model.PerspectiveWarpConfig
import com.example.vanta.core.model.PerspectiveWarpKeyframe
import com.example.vanta.core.model.ProjectBackupSnapshot
import com.example.vanta.core.model.ReferenceMediaConfig
import com.example.vanta.core.model.RelightingSettings
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaBlueprint
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.WorkspaceLayoutProfile
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.audio.VantaAudioLibrary
import com.example.vanta.data.audio.VantaLibraryTrack
import com.example.vanta.data.firebase.CollabSaveResult
import com.example.vanta.data.firebase.CommunityPresetDoc
import com.example.vanta.data.firebase.VantaAuthManager
import com.example.vanta.data.firebase.VantaFirestoreRepository
import com.example.vanta.data.project.VantaProjectSerializer
import com.example.vanta.engine.ai.VantaAiEngine
import com.example.vanta.engine.ai.VantaAiVisionEngine
import com.example.vanta.engine.ai.VantaGeminiAiService
import com.example.vanta.engine.audio.ReversedAudioCache
import com.example.vanta.engine.audio.VantaAudioDspEngine
import com.example.vanta.engine.exclusives.VantaExclusivesEngine
import com.example.vanta.engine.export.VantaExportEngine
import com.example.vanta.engine.fx.CreativeFxEngine
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.history.VantaEditHistoryManager
import com.example.vanta.engine.timeline.ClipAlignMode
import com.example.vanta.engine.timeline.SearchResultKind
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.timeline.TimelineMultiClipEngine
import com.example.vanta.engine.timeline.TimelineSearchEngine
import com.example.vanta.engine.timeline.VantaAudioBeatAnalyzer
import com.example.vanta.engine.timeline.VantaBeatEngine
import com.example.vanta.engine.timeline.VantaCompoundFreezeReverseEngine
import com.example.vanta.engine.workflow.ExportQueueManager
import com.example.vanta.engine.workflow.VantaWorkflowEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Coordinates all VANTA Ultimate Editor Expansion systems cleanly outside
 * the core ViewModel so files stay modular (<500 lines) and decoupled.
 */
class VantaProExtensionController(
  private val app: Application,
  private val scope: CoroutineScope,
  private val audioLibrary: VantaAudioLibrary,
  exportEngine: VantaExportEngine,
  private val stateFlow: MutableStateFlow<VantaStudioUiState>,
  private val livePlayheadFlow: MutableStateFlow<Long>,
  private val mutateProject: (String, (VantaProject) -> VantaProject) -> Unit,
  private val syncPlayer: (Boolean) -> Unit,
  private val seekToTicks: (Long) -> Unit,
  private val replaceProjectDirect: (VantaProject, String) -> Unit,
) {
  val reversedAudioCache = ReversedAudioCache(app)
  val exportQueueManager = ExportQueueManager(app, exportEngine)
  val authManager = VantaAuthManager(app)
  val firestoreRepo = VantaFirestoreRepository(app)
  val suite = NerdMotionSuiteController(
    app = app,
    scope = scope,
    stateFlow = stateFlow,
    livePlayheadFlow = livePlayheadFlow,
    mutateProject = mutateProject,
    syncPlayer = syncPlayer,
    replaceProjectDirect = replaceProjectDirect,
  )

  private var cloudListenersStarted = false
  private var collabCommentsJob: kotlinx.coroutines.Job? = null

  init {
    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
      runCatching {
        val savedLayouts = VantaWorkflowEngine.loadSavedLayouts(app)
        val initialBackups = VantaWorkflowEngine.listBackupSnapshots(app)
        updatePro {
          it.copy(
            workspaceLayouts = savedLayouts,
            activeLayout = savedLayouts.firstOrNull() ?: VantaWorkflowEngine.builtInLayouts.first(),
            backups = initialBackups,
          )
        }
      }
    }

    scope.launch {
      runCatching {
        exportQueueManager.jobs.collect { jobs ->
          updatePro { it.copy(exportQueueJobs = jobs) }
        }
      }
    }
    scope.launch {
      runCatching {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          authManager.initializeIfAvailable()
        }
        authManager.authState.collect { auth ->
          updatePro { it.copy(authState = auth) }
          if (auth.uid != null) {
            val profile = firestoreRepo.fetchCreatorProfile(auth.uid)
            updatePro { it.copy(creatorProfile = profile) }
            startCloudObservers(auth.uid)
          }
        }
      }
    }
  }

  private fun startCloudObservers(uid: String) {
    if (cloudListenersStarted) return
    cloudListenersStarted = true
    scope.launch {
      runCatching {
        firestoreRepo.observeCommunityPresets().collect { list ->
          updatePro { it.copy(communityPresets = list) }
        }
      }
    }
    scope.launch {
      runCatching {
        firestoreRepo.observePublicCollections().collect { list ->
          updatePro { it.copy(publicCollections = list) }
        }
      }
    }
    scope.launch {
      runCatching {
        firestoreRepo.observeUserCollaborations(uid).collect { list ->
          val firstCollab = list.firstOrNull()
          val chosenId = stateFlow.value.pro.activeCollabId ?: firstCollab?.documentId
          val matched = list.firstOrNull { it.documentId == chosenId }
          updatePro {
            it.copy(
              collaborations = list,
              activeCollabId = chosenId,
              activeCollabExpectedVersion = matched?.version ?: it.activeCollabExpectedVersion,
            )
          }
          if (chosenId != null && collabCommentsJob == null) {
            observeCommentsForCollab(chosenId)
          }
        }
      }
    }
    scope.launch {
      runCatching {
        firestoreRepo.observeChallenges().collect { list ->
          updatePro { it.copy(challenges = list) }
        }
      }
    }
  }

  private fun observeCommentsForCollab(collabId: String) {
    collabCommentsJob?.cancel()
    collabCommentsJob = scope.launch {
      firestoreRepo.observeCollaborationComments(collabId).collect { comments ->
        updatePro { it.copy(collabComments = comments) }
      }
    }
  }

  fun selectCollaborationSession(doc: com.example.vanta.data.firebase.CollaborationProjectDoc) {
    updatePro {
      it.copy(
        activeCollabId = doc.documentId,
        activeCollabExpectedVersion = doc.version,
        collabConflict = null,
      )
    }
    observeCommentsForCollab(doc.documentId)
    val loaded = runCatching { VantaProjectSerializer.fromJsonString(doc.projectJson) }.getOrNull()
    if (loaded != null) {
      replaceProjectDirect(loaded, "Opened collab '${doc.title}' v${doc.version}")
    }
  }

  fun jumpPlayheadToTick(tick: Long) {
    seekToTicks(tick.coerceAtLeast(0L))
  }

  private fun updatePro(block: (VantaProState) -> VantaProState) {
    stateFlow.update { s -> s.copy(pro = block(s.pro)) }
  }

  fun openProHub(tab: ProHubTab? = null) {
    val curState = stateFlow.value
    val targetTab = tab ?: curState.pro.activeProTab
    updatePro {
      it.copy(
        showProToolsSheet = true,
        activeProTab = targetTab,
        timelineSearchResults = TimelineSearchEngine.search(curState.project, it.timelineSearchQuery, it.timelineSearchFilter),
      )
    }
    when (targetTab) {
      ProHubTab.COLOR_SCOPES -> suite.refreshScopesSnapshot()
      ProHubTab.AUDIO_PRO -> suite.refreshAudioDspTelemetry()
      ProHubTab.CREATOR_LAB -> suite.refreshHealthReport()
      else -> {}
    }
  }

  fun closeProHub() = updatePro { it.copy(showProToolsSheet = false) }
  fun selectProTab(tab: ProHubTab) {
    updatePro { it.copy(activeProTab = tab) }
    when (tab) {
      ProHubTab.COLOR_SCOPES -> suite.refreshScopesSnapshot()
      ProHubTab.AUDIO_PRO -> suite.refreshAudioDspTelemetry()
      ProHubTab.CREATOR_LAB -> suite.refreshHealthReport()
      else -> {}
    }
  }

  // --- PART 1 ITEM 1: MULTI-CLIP EDITING ---

  fun toggleMultiSelectMode() {
    updatePro { it.copy(multiSelectMode = !it.multiSelectMode) }
  }

  fun copySelectedClips() {
    val s = stateFlow.value
    val clipIds = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    val clipBoard = TimelineMultiClipEngine.copySelection(s.project, clipIds) ?: return
    updatePro { it.copy(clipboard = clipBoard) }
    stateFlow.update { it.copy(statusMessage = "Copied ${clipBoard.items.size} clip(s)") }
  }

  fun pasteClipsAtPlayhead() {
    val clipBoard = stateFlow.value.pro.clipboard ?: return
    val tick = livePlayheadFlow.value
    var pastedIds = emptySet<String>()
    mutateProject("Paste Clips") { proj ->
      val (next, ids) = TimelineMultiClipEngine.pasteSelection(proj, clipBoard, tick)
      pastedIds = ids
      next
    }
    if (pastedIds.isNotEmpty()) {
      stateFlow.update { it.copy(selectedClipIds = pastedIds, statusMessage = "Pasted ${pastedIds.size} clip(s)") }
      syncPlayer(true)
    }
  }

  fun toggleLockSelectedClips() {
    val s = stateFlow.value
    val ids = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    if (ids.isEmpty()) return
    mutateProject("Toggle Lock Clips") { proj ->
      TimelineMultiClipEngine.toggleLockSelected(proj, ids)
    }
  }

  fun alignSelectedClips(mode: ClipAlignMode) {
    val ids = stateFlow.value.selectedClipIds
    if (ids.size < 2) {
      stateFlow.update { it.copy(statusMessage = "Select 2+ clips to align") }
      return
    }
    mutateProject(mode.label) { proj ->
      TimelineMultiClipEngine.alignSelectedClips(proj, ids, mode)
    }
    syncPlayer(true)
  }

  fun distributeSelectedClipsEvenly() {
    val ids = stateFlow.value.selectedClipIds
    if (ids.size < 3) {
      stateFlow.update { it.copy(statusMessage = "Select 3+ clips to distribute evenly") }
      return
    }
    mutateProject("Distribute Clips") { proj ->
      TimelineMultiClipEngine.distributeSelectedClipsEvenly(proj, ids)
    }
    syncPlayer(true)
  }

  fun moveSelectedClipsByMs(deltaMs: Long) {
    val ids = stateFlow.value.selectedClipIds.ifEmpty { stateFlow.value.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    if (ids.isEmpty()) return
    val deltaTicks = Timebase.millisToTicks(deltaMs)
    mutateProject("Nudge Clips") { proj ->
      TimelineMultiClipEngine.moveSelectedClipsByDelta(proj, ids, deltaTicks)
    }
    syncPlayer(true)
  }

  // --- PART 1 ITEM 2: AUTOMATIC BEAT CUTTING ---

  fun analyzeSequenceBeatGrid() {
    val s = stateFlow.value
    val audioClip = s.project.activeSequence.tracks
      .filter { it.type == TrackType.AUDIO }
      .flatMap { it.clips }
      .firstOrNull()
    val audioAsset = audioClip?.let { c -> s.project.mediaPool.firstOrNull { it.id == c.mediaAssetId } }

    scope.launch {
      stateFlow.update { it.copy(isRunningAiTask = true, statusMessage = "Detecting audio transients & beat onsets...") }
      val detected = if (audioClip != null && audioAsset != null) {
        VantaAiEngine.detectBeats(app, audioAsset, audioClip)
      } else {
        null
      }
      val cadence = stateFlow.value.pro.beatCadence
      val threshold = stateFlow.value.pro.beatIntensityThreshold
      val peaks = audioAsset?.waveformPeaks.orEmpty()
      val durationTicks = (audioClip?.timelineDurationTicks ?: s.project.activeSequence.durationTicks)
        .coerceAtLeast(Timebase.secondsToTicks(4.0))

      val (grid, suggestions) = if (peaks.size >= 8) {
        VantaAudioBeatAnalyzer.analyzeEnvelopeToBeats(
          peaks = peaks,
          durationTicks = durationTicks,
          cadence = cadence,
          intensityThreshold = threshold,
        )
      } else {
        val g = VantaBeatEngine.buildGridFromPeaks(
          rawBeatTicks = detected?.beatTicks ?: emptyList(),
          estimatedBpm = detected?.estimatedBpm ?: 128,
          energyCurve = peaks,
        )
        val sug = VantaBeatEngine.suggestCuts(g, cadence, threshold).map { it.copy(isAccepted = false) }
        g to sug
      }

      mutateProject("Store Beat Tempo Grid") { proj ->
        proj.updateActiveSequence { seq -> seq.copy(beatGrid = grid) }
      }
      updatePro { it.copy(beatSuggestions = suggestions) }
      stateFlow.update {
        it.copy(
          isRunningAiTask = false,
          statusMessage = "Detected ${grid.estimatedBpm} BPM · ${suggestions.size} optional beat suggestions",
        )
      }
    }
  }

  fun setBeatCadence(cadence: BeatCutCadence, intensityThreshold: Float = stateFlow.value.pro.beatIntensityThreshold) {
    var grid = stateFlow.value.project.activeSequence.beatGrid
    if (grid.events.isEmpty()) {
      grid = VantaBeatEngine.buildGridFromPeaks(emptyList(), grid.estimatedBpm)
    }
    val suggestions = VantaBeatEngine.suggestCuts(grid, cadence, intensityThreshold).map { it.copy(isAccepted = false) }
    updatePro {
      it.copy(
        beatCadence = cadence,
        beatIntensityThreshold = intensityThreshold.coerceIn(0.3f, 0.98f),
        beatSuggestions = suggestions,
      )
    }
  }

  fun toggleBeatSuggestion(suggestionId: String) {
    updatePro { p ->
      p.copy(
        beatSuggestions = p.beatSuggestions.map { s ->
          if (s.id == suggestionId) s.copy(isAccepted = !s.isAccepted) else s
        },
      )
    }
  }

  fun applyBeatSuggestionAction(suggestion: BeatCutSuggestion) {
    val s = stateFlow.value
    val target = s.primarySelectedClip ?: return
    when (suggestion.type) {
      BeatSuggestionType.CUT -> {
        mutateProject("Beat Cut @ ${Timebase.formatCompactDuration(suggestion.tick)}") { proj ->
          VantaBeatEngine.applyBeatCutsToClip(proj, target.id, listOf(suggestion.copy(isAccepted = true)))
        }
      }
      BeatSuggestionType.TRANSITION -> {
        val fx = VantaFxCatalog.allEffects.firstOrNull { it.fxId == "trn_flash_cut" } ?: return
        mutateProject("Beat Transition") { proj ->
          TimelineEngine.updateClip(proj, target.id) { c ->
            c.copy(effects = c.effects.filterNot { it.fxId == fx.fxId } + VantaFxCatalog.instantiateEffect(fx))
          }
        }
      }
      BeatSuggestionType.ZOOM -> {
        mutateProject("Beat Zoom Pulse") { proj ->
          var next = TimelineEngine.upsertKeyframe(proj, target.id, KeyframedProperty.SCALE, suggestion.tick, 1.18f)
          next = TimelineEngine.upsertKeyframe(next, target.id, KeyframedProperty.SCALE, suggestion.tick + Timebase.millisToTicks(180L), 1.0f)
          next
        }
      }
      BeatSuggestionType.FLASH -> {
        val fx = VantaFxCatalog.allEffects.firstOrNull { it.fxId == "lit_white_flash" } ?: return
        mutateProject("Beat White Flash") { proj ->
          TimelineEngine.updateClip(proj, target.id) { c ->
            c.copy(effects = c.effects.filterNot { it.fxId == fx.fxId } + VantaFxCatalog.instantiateEffect(fx))
          }
        }
      }
      BeatSuggestionType.SPEED -> {
        mutateProject("Beat Speed Accent") { proj ->
          val normT = ((suggestion.tick - target.timelineStartTicks).toFloat() / target.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0.05f, 0.95f)
          TimelineEngine.updateClip(proj, target.id) { c ->
            val pt = com.example.vanta.core.model.VelocityKeyframePoint(normalizedTime = normT, speedMultiplier = 1.85f)
            c.copy(velocity = c.velocity.copy(points = (c.velocity.points + pt).sortedBy { it.normalizedTime }))
          }
        }
      }
    }
    updatePro { p ->
      p.copy(beatSuggestions = p.beatSuggestions.map { if (it.id == suggestion.id) it.copy(isAccepted = true) else it })
    }
    syncPlayer(true)
    stateFlow.update { it.copy(statusMessage = "Applied ${suggestion.type.label} suggestion") }
  }

  fun applyAcceptedBeatCutsToSelected() {
    val s = stateFlow.value
    val target = s.primarySelectedClip ?: return
    val suggestions = s.pro.beatSuggestions
    if (suggestions.none { it.isAccepted }) {
      stateFlow.update { it.copy(statusMessage = "Analyze beats and select cut points first") }
      return
    }
    mutateProject("Automatic Beat Cuts") { proj ->
      VantaBeatEngine.applyBeatCutsToClip(proj, target.id, suggestions)
    }
    syncPlayer(true)
    stateFlow.update { it.copy(statusMessage = "Applied ${suggestions.count { it.isAccepted }} beat cuts") }
  }

  fun arrangeSelectedClipsToBeats() {
    val s = stateFlow.value
    val ids = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    val ticks = s.pro.beatSuggestions.filter { it.isAccepted }.map { it.tick }
      .ifEmpty { s.project.activeSequence.beatGrid.events.filter { it.isDownbeat }.map { it.tick } }
    if (ids.isEmpty() || ticks.size < 2) {
      stateFlow.update { it.copy(statusMessage = "Analyze beats & select clips to align to rhythm") }
      return
    }
    mutateProject("Arrange Footage to Beats") { proj ->
      VantaBeatEngine.arrangeClipsToBeatGrid(proj, ids, ticks)
    }
    syncPlayer(true)
  }

  // --- PART 1 ITEM 3: FREEZE FRAME STUDIO ---

  fun setFreezeDurationMs(ms: Long) = updatePro { it.copy(freezeDurationMs = ms.coerceIn(250L, 15_000L)) }

  fun createFreezeFrameAtPlayhead() {
    val s = stateFlow.value
    val target = s.primarySelectedClip ?: return
    val tick = livePlayheadFlow.value
    var createdId: String? = null
    mutateProject("Freeze Frame Studio") { proj ->
      val (next, freezeClip) = VantaCompoundFreezeReverseEngine.createFreezeFrameAtPlayhead(
        project = proj,
        clipId = target.id,
        playheadTicks = tick,
        freezeDurationMs = s.pro.freezeDurationMs,
      )
      createdId = freezeClip?.id
      next
    }
    if (createdId != null) {
      stateFlow.update { it.copy(selectedClipIds = setOf(createdId!!), statusMessage = "Freeze frame inserted (${s.pro.freezeDurationMs}ms)") }
      syncPlayer(true)
    } else {
      stateFlow.update { it.copy(statusMessage = "Place playhead inside selected clip to freeze") }
    }
  }

  fun resizeSelectedFreezeFrame(durationMs: Long) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    if (!clip.isFreezeFrame) return
    mutateProject("Resize Freeze Frame") { proj ->
      VantaCompoundFreezeReverseEngine.resizeFreezeFrame(proj, clip.id, durationMs)
    }
    updatePro { it.copy(freezeDurationMs = durationMs) }
    syncPlayer(true)
  }

  // --- PART 1 ITEM 4 & PART 4 ITEM 25: REVERSE EDITING ---

  fun toggleVideoReverseIndependent() {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Reverse Video Track") { proj ->
      VantaCompoundFreezeReverseEngine.toggleVideoReverseIndependent(proj, clip.id, reverseKeyframesToo = true)
    }
    syncPlayer(true)
  }

  fun toggleAudioReverseIndependent() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
    scope.launch {
      updatePro { it.copy(isBuildingReversedAudio = true) }
      val cachedUri = if (!clip.audioPro.isAudioReversed && asset != null) {
        reversedAudioCache.getOrBuildReversedWav(asset, clip)
      } else {
        null
      }
      mutateProject("Reverse Audio Track") { proj ->
        VantaCompoundFreezeReverseEngine.toggleAudioReverseIndependent(proj, clip.id, cachedUri)
      }
      updatePro { it.copy(isBuildingReversedAudio = false) }
      syncPlayer(true)
      stateFlow.update {
        it.copy(
          statusMessage = if (!clip.audioPro.isAudioReversed) "Audio reversed & WAV cached" else "Audio forward restored",
        )
      }
    }
  }

  fun createReversedSubSectionAroundPlayhead(halfWindowMs: Long = 500L) {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val center = livePlayheadFlow.value
    val half = Timebase.millisToTicks(halfWindowMs)
    mutateProject("Reverse Section") { proj ->
      VantaCompoundFreezeReverseEngine.createReversedSubSection(
        project = proj,
        clipId = clip.id,
        startTick = (center - half).coerceAtLeast(clip.timelineStartTicks),
        endTick = (center + half).coerceAtMost(clip.timelineEndTicks),
        reverseVideo = true,
        reverseAudio = clip.trackType == TrackType.AUDIO,
      )
    }
    syncPlayer(true)
  }

  // --- PART 1 ITEM 5: ADVANCED COMPOUND CLIPS ---

  fun createCompoundClipFromSelection(name: String = "") {
    val s = stateFlow.value
    val ids = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    if (ids.isEmpty()) return
    val finalName = name.ifBlank { "Compound ${s.project.sequences.size}" }
    var createdId: String? = null
    mutateProject("Create Compound Clip") { proj ->
      val (next, clip) = VantaCompoundFreezeReverseEngine.createCompoundClip(proj, ids, finalName)
      createdId = clip?.id
      next
    }
    if (createdId != null) {
      stateFlow.update { it.copy(selectedClipIds = setOf(createdId!!), statusMessage = "Created compound '$finalName'") }
    }
  }

  fun openSelectedCompoundClip() {
    val clip = stateFlow.value.primarySelectedClip ?: return
    if (clip.nestedSequenceId == null) {
      stateFlow.update { it.copy(statusMessage = "Select a Compound clip to open its internal tracks") }
      return
    }
    mutateProject("Open Compound Clip") { proj ->
      VantaCompoundFreezeReverseEngine.openCompoundClip(proj, clip.id)
    }
    livePlayheadFlow.value = 0L
    stateFlow.update { it.copy(playheadTicks = 0L, selectedClipIds = emptySet(), statusMessage = "Inside compound '${clip.label}'") }
    syncPlayer(true)
  }

  fun exitCompoundClip() {
    if (stateFlow.value.project.sequenceStack.size <= 1) return
    mutateProject("Exit Compound Clip") { proj ->
      VantaCompoundFreezeReverseEngine.exitCompoundClip(proj)
    }
    livePlayheadFlow.value = 0L
    stateFlow.update { it.copy(playheadTicks = 0L, selectedClipIds = emptySet()) }
    syncPlayer(true)
  }

  fun reuseCompoundSequence(nestedSequenceId: String) {
    val tick = livePlayheadFlow.value
    var createdId: String? = null
    mutateProject("Reuse Compound Clip") { proj ->
      val (next, clip) = VantaCompoundFreezeReverseEngine.reuseCompoundClip(proj, nestedSequenceId, tick)
      createdId = clip?.id
      next
    }
    createdId?.let { id ->
      stateFlow.update { it.copy(selectedClipIds = setOf(id), statusMessage = "Added reusable compound instance") }
    }
  }

  // --- PART 2 ITEMS 6..10: ADVANCED AI EDITING ---

  fun detectSubjectsOnSelected() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    scope.launch {
      stateFlow.update { it.copy(isRunningAiTask = true, statusMessage = "Detecting subjects & anime silhouettes...") }
      val subjects = VantaAiVisionEngine.detectSubjectsInClip(app, asset, clip)
      val primaryMask = subjects.firstOrNull()?.maskPolygon
      if (primaryMask != null) {
        mutateProject("Apply Smart Subject Mask") { proj ->
          TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(maskPolygon = primaryMask) }
        }
      }
      updatePro { it.copy(detectedSubjects = subjects) }
      stateFlow.update { it.copy(isRunningAiTask = false, statusMessage = "Tracked ${subjects.size} subject(s)") }
    }
  }

  fun selectTrackedSubjectMask(subjectId: String) {
    val subj = stateFlow.value.pro.detectedSubjects.firstOrNull { it.id == subjectId } ?: return
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Select Subject Mask") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(maskPolygon = subj.maskPolygon) }
    }
  }

  fun updateSelectedMaskPolygon(transform: (MaskPolygonConfig) -> MaskPolygonConfig) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Adjust Subject Mask") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(maskPolygon = transform(c.maskPolygon)) }
    }
  }

  fun nudgeSelectedMask(dx: Float, dy: Float, scaleFactor: Float = 1f) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Refine Subject Mask") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c ->
        c.copy(maskPolygon = VantaAiVisionEngine.nudgeMaskPolygon(c.maskPolygon, dx, dy, scaleFactor))
      }
    }
  }

  fun detectSceneCandidatesOnSelected() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    scope.launch {
      stateFlow.update { it.copy(isRunningAiTask = true, statusMessage = "Scanning visual scene boundaries...") }
      val candidates = VantaAiVisionEngine.detectSceneCandidates(app, asset, clip)
      updatePro { it.copy(sceneCandidates = candidates) }
      stateFlow.update { it.copy(isRunningAiTask = false, statusMessage = "Found ${candidates.size} scene change candidate(s)") }
    }
  }

  fun toggleSceneCandidate(candidateId: String) {
    updatePro { p ->
      p.copy(
        sceneCandidates = p.sceneCandidates.map { c ->
          if (c.id == candidateId) c.copy(isAccepted = !c.isAccepted) else c
        },
      )
    }
  }

  fun applyAcceptedSceneCuts() {
    val s = stateFlow.value
    val target = s.primarySelectedClip ?: return
    val accepted = s.pro.sceneCandidates.filter { it.isAccepted }.map {
      BeatCutSuggestion(tick = it.tick, label = "Scene (${it.suggestedTransition})", intensity = it.visualDelta, isDownbeat = true, isAccepted = true)
    }
    if (accepted.isEmpty()) return
    mutateProject("Apply Scene Cuts") { proj ->
      VantaBeatEngine.applyBeatCutsToClip(proj, target.id, accepted)
    }
    syncPlayer(true)
  }

  fun runAiFrameInterpolation(targetFps: Int) {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    scope.launch {
      stateFlow.update { it.copy(isRunningAiTask = true, statusMessage = "Running optical block-motion ${targetFps}fps preview...") }
      val result = VantaAiVisionEngine.runFrameInterpolationPreview(app, asset, clip, targetFps, s.deviceCapabilities)
      mutateProject("AI Frame Interpolation (${targetFps}fps)") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { c ->
          c.copy(velocity = c.velocity.copy(interpolationMode = FrameInterpolationMode.OPTICAL_FLOW))
        }
      }
      updatePro { it.copy(frameInterpTargetFps = targetFps, frameInterpResult = result) }
      stateFlow.update { it.copy(isRunningAiTask = false, statusMessage = result.qualityLabel) }
    }
  }

  fun analyzeAndApplyRelighting() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    scope.launch {
      stateFlow.update { it.copy(isRunningAiTask = true, statusMessage = "Analyzing subject foreground/background lighting...") }
      val relight = VantaAiVisionEngine.analyzeRelighting(app, asset, clip)
      val pair = VantaAiVisionEngine.previewRelightingComparison(app, asset, clip, relight)
      mutateProject("AI Relighting") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(relighting = relight) }
      }
      updatePro {
        it.copy(
          relightPreviewOrigPath = pair?.first,
          relightPreviewAfterPath = pair?.second,
        )
      }
      stateFlow.update { it.copy(isRunningAiTask = false, statusMessage = "AI Relighting calibrated") }
    }
  }

  fun refreshRelightingPreview() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    scope.launch {
      val pair = VantaAiVisionEngine.previewRelightingComparison(app, asset, clip, clip.relighting)
      updatePro { it.copy(relightPreviewOrigPath = pair?.first, relightPreviewAfterPath = pair?.second) }
    }
  }

  fun updateSelectedRelighting(transform: (RelightingSettings) -> RelightingSettings) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Adjust AI Relighting") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(relighting = transform(c.relighting)) }
    }
  }

  fun updateSelectedObjectRemoval(transform: (ObjectRemovalConfig) -> ObjectRemovalConfig) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Adjust Object Mask") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(objectRemoval = transform(c.objectRemoval)) }
    }
  }

  fun previewObjectRemovalOnSelected() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return
    scope.launch {
      stateFlow.update { it.copy(isRunningAiTask = true, statusMessage = "Reconstructing masked region...") }
      val cfg = clip.objectRemoval.copy(enabled = true, previewReady = true)
      val path = VantaAiVisionEngine.previewObjectRemoval(app, asset, clip, cfg)
      val stabilityMsg = VantaAiVisionEngine.evaluateTemporalRemovalStability(app, asset, clip, cfg)
      mutateProject("Enable Object Removal") { proj ->
        TimelineEngine.updateClip(proj, clip.id) { c -> c.copy(objectRemoval = cfg) }
      }
      updatePro { it.copy(objectRemovalPreviewPath = path, objectRemovalNotice = stabilityMsg) }
      stateFlow.update {
        it.copy(
          isRunningAiTask = false,
          statusMessage = if (path != null) "Object removal preview ready" else "Select a video frame to preview removal",
        )
      }
    }
  }

  // --- PART 3 ITEMS 11..20: CREATIVE EFFECTS & PERSPECTIVE WARP ---

  fun updateCreativeFx(transform: (CreativeFxConfig) -> CreativeFxConfig) {
    val s = stateFlow.value
    val ids = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    if (ids.isEmpty()) return
    mutateProject("Creative FX Studio") { proj ->
      var acc = proj
      ids.forEach { id ->
        acc = TimelineEngine.updateClip(acc, id) { clip ->
          if (clip.isLocked) clip else clip.copy(creativeFx = transform(clip.creativeFx))
        }
      }
      acc
    }
  }

  fun updatePerspectiveWarp(transform: (PerspectiveWarpConfig) -> PerspectiveWarpConfig) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Perspective Warp") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c ->
        if (c.isLocked) c else c.copy(perspectiveWarp = transform(c.perspectiveWarp))
      }
    }
  }

  fun togglePerspectiveHandles(enabled: Boolean? = null) {
    updatePro { it.copy(showPerspectiveHandles = enabled ?: !it.showPerspectiveHandles) }
  }

  fun addPerspectiveWarpKeyframe() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: return
    val normT = ((livePlayheadFlow.value - clip.timelineStartTicks).toFloat() /
      clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val pw = clip.perspectiveWarp
    val kf = PerspectiveWarpKeyframe(
      normalizedTime = normT,
      topLeftX = pw.topLeftX, topLeftY = pw.topLeftY,
      topRightX = pw.topRightX, topRightY = pw.topRightY,
      bottomLeftX = pw.bottomLeftX, bottomLeftY = pw.bottomLeftY,
      bottomRightX = pw.bottomRightX, bottomRightY = pw.bottomRightY,
    )
    updatePerspectiveWarp { cfg ->
      val cleaned = cfg.animateKeyframes.filterNot { kotlin.math.abs(it.normalizedTime - normT) < 0.02f }
      cfg.copy(enabled = true, animateKeyframes = (cleaned + kf).sortedBy { it.normalizedTime })
    }
  }

  // --- PART 4 ITEMS 21..28: ADVANCED AUDIO PRO ---

  fun setBeatVisualizerStyle(style: BeatVisualizerStyle) {
    updatePro { it.copy(beatVisualizerStyle = style) }
  }

  fun refreshSpectrumForTick(tick: Long) {
    val s = stateFlow.value
    val seq = s.project.activeSequence
    val audioClip = TimelineEngine.findActiveAudioClip(s.project, tick)?.second
      ?: seq.tracks.filter { it.type == TrackType.AUDIO }.flatMap { it.clips }.firstOrNull()
    val peaks = audioClip?.let { ac -> s.project.mediaPool.firstOrNull { it.id == ac.mediaAssetId }?.waveformPeaks }
      ?: emptyList()
    val frame = VantaAudioDspEngine.evaluateSpectrumAtTick(peaks, seq.beatGrid, tick, seq.durationTicks)
    updatePro { it.copy(beatSpectrumFrame = frame) }
  }

  fun updateAudioPro(transform: (AudioProConfig) -> AudioProConfig) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Audio Pro Update") { proj ->
      TimelineEngine.updateClip(proj, clip.id) { c ->
        if (c.isLocked) c else c.copy(audioPro = transform(c.audioPro))
      }
    }
    syncPlayer(true)
  }

  fun detectSpeechAndEnableDucking() {
    val s = stateFlow.value
    val target = s.primarySelectedClip ?: return
    val voiceTrackAsset = s.project.activeSequence.tracks
      .filter { it.type == TrackType.AUDIO }
      .flatMap { it.clips }
      .firstOrNull { it.id != target.id }
      ?.let { c -> s.project.mediaPool.firstOrNull { it.id == c.mediaAssetId } }
      ?: s.project.mediaPool.firstOrNull { it.id == target.mediaAssetId }

    val peaks = voiceTrackAsset?.waveformPeaks ?: listOf(0.1f, 0.35f, 0.42f, 0.15f, 0.38f, 0.12f)
    val durMs = Timebase.ticksToMillis(target.timelineDurationTicks).coerceAtLeast(1000L)
    val speech = VantaAudioDspEngine.detectSpeechSegmentsFromPeaks(peaks, durMs)
    mutateProject("Auto Audio Ducking") { proj ->
      TimelineEngine.updateClip(proj, target.id) { c ->
        c.copy(
          audioPro = c.audioPro.copy(
            duckingEnabled = true,
            speechSegments = speech,
          ),
        )
      }
    }
    stateFlow.update { it.copy(statusMessage = "Detected ${speech.size} speech window(s) for ducking") }
  }

  fun syncSelectedAudioToOtherTrack() {
    val s = stateFlow.value
    val target = s.primarySelectedClip ?: return
    val refClip = s.project.activeSequence.tracks
      .filter { it.type == TrackType.AUDIO }
      .flatMap { it.clips }
      .firstOrNull { it.id != target.id }
      ?: run {
        stateFlow.update { it.copy(statusMessage = "Add a 2nd audio clip to cross-correlate sync") }
        return
      }
    val targetPeaks = s.project.mediaPool.firstOrNull { it.id == target.mediaAssetId }?.waveformPeaks ?: emptyList()
    val refPeaks = s.project.mediaPool.firstOrNull { it.id == refClip.mediaAssetId }?.waveformPeaks ?: emptyList()
    val offset = VantaAudioDspEngine.computeSyncOffsetTicks(
      targetPeaks = targetPeaks,
      referencePeaks = refPeaks,
      targetDurationTicks = target.timelineDurationTicks,
      referenceDurationTicks = refClip.timelineDurationTicks,
    )
    mutateProject("Audio Cross-Correlation Sync") { proj ->
      val alignedStart = (refClip.timelineStartTicks + offset).coerceAtLeast(0L)
      val moved = TimelineEngine.moveClip(proj, target.id, null, alignedStart, snapEnabled = false, snapThresholdTicks = 0L)
      TimelineEngine.updateClip(moved, target.id) { c ->
        c.copy(audioPro = c.audioPro.copy(syncOffsetTicks = offset))
      }
    }
    syncPlayer(true)
    stateFlow.update { it.copy(statusMessage = "Audio synced (offset ${Timebase.ticksToMillis(offset)}ms)") }
  }

  fun addPitchKeyframeAtPlayhead(pitch: Float) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val rel = (livePlayheadFlow.value - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val kf = AudioScalarKeyframe(relativeTick = rel, value = pitch.coerceIn(0.5f, 2.0f))
    updateAudioPro { ap ->
      val filtered = ap.pitchKeyframes.filterNot { kotlin.math.abs(it.relativeTick - rel) < 200L }
      ap.copy(pitchKeyframes = (filtered + kf).sortedBy { it.relativeTick })
    }
  }

  fun addVolumeKeyframeAtPlayhead(gainLinear: Float) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val rel = (livePlayheadFlow.value - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val kf = AudioScalarKeyframe(relativeTick = rel, value = gainLinear.coerceIn(0f, 2f))
    updateAudioPro { ap ->
      val filtered = ap.volumeKeyframes.filterNot { kotlin.math.abs(it.relativeTick - rel) < 200L }
      ap.copy(volumeKeyframes = (filtered + kf).sortedBy { it.relativeTick })
    }
  }

  fun addSfxToTimeline(track: VantaLibraryTrack) {
    scope.launch {
      val asset = audioLibrary.materializeAsset(track)
      val tick = livePlayheadFlow.value
      mutateProject("Layer SFX ${track.title}") { proj ->
        val pool = if (proj.mediaPool.any { it.id == asset.id }) proj.mediaPool else proj.mediaPool + asset
        val audioTracks = proj.activeSequence.tracks.filter { it.type == TrackType.AUDIO && !it.isLocked }
        val targetTrack = audioTracks.lastOrNull() ?: audioTracks.firstOrNull()
        val (addedProj, clip) = TimelineEngine.addAssetToTimeline(
          proj.copy(mediaPool = pool),
          asset,
          preferredTrackId = targetTrack?.id,
          atTick = tick,
        )
        if (clip != null) {
          TimelineEngine.updateClip(addedProj, clip.id) { c ->
            c.copy(clipRole = com.example.vanta.core.model.ClipRole.SFX)
          }
        } else {
          addedProj
        }
      }
      syncPlayer(true)
      stateFlow.update { it.copy(statusMessage = "Layered SFX '${track.title}' at playhead") }
    }
  }

  // --- PART 6 ITEMS 37..45: WORKFLOW SUITE ---

  fun addAdjustmentLayerPreset(preset: AdjustmentLayerPreset) {
    val tick = livePlayheadFlow.value
    var newClipId: String? = null
    mutateProject("Add Adjustment Layer") { proj ->
      val (next, clip) = VantaWorkflowEngine.addAdjustmentLayerClip(proj, preset, tick)
      newClipId = clip?.id
      next
    }
    newClipId?.let { id ->
      stateFlow.update { it.copy(selectedClipIds = setOf(id), statusMessage = "Added '${preset.name}' adjustment layer") }
    }
  }

  fun updateTimelineSearch(query: String, kind: SearchResultKind? = stateFlow.value.pro.timelineSearchFilter) {
    val results = TimelineSearchEngine.search(stateFlow.value.project, query, kind)
    updatePro {
      it.copy(
        timelineSearchQuery = query,
        timelineSearchFilter = kind,
        timelineSearchResults = results,
      )
    }
  }

  fun jumpToSearchResult(resultId: String) {
    val res = stateFlow.value.pro.timelineSearchResults.firstOrNull { it.id == resultId } ?: return
    seekToTicks(res.jumpTick)
    res.clipId?.let { cid ->
      stateFlow.update { it.copy(selectedClipIds = setOf(cid)) }
    }
  }

  fun updateReferenceMedia(transform: (ReferenceMediaConfig) -> ReferenceMediaConfig) {
    mutateProject("Reference Video Settings") { proj ->
      proj.copy(referenceMedia = transform(proj.referenceMedia))
    }
  }

  fun attachReferenceVideoUri(uri: Uri) {
    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Reference Video"
    updateReferenceMedia { ref ->
      ref.copy(uriString = uri.toString(), displayName = name)
    }
    updatePro { it.copy(showReferenceOverlay = true) }
    stateFlow.update { it.copy(statusMessage = "Reference video linked: $name") }
  }

  fun addReferenceMarker(label: String) {
    val tick = livePlayheadFlow.value
    mutateProject("Add Reference Marker") { proj ->
      TimelineSearchEngine.addReferenceMarker(proj, tick, label)
    }
  }

  fun setCompareMode(mode: BeforeAfterMode, splitRatio: Float = stateFlow.value.pro.compareSplitRatio) {
    stateFlow.update {
      it.copy(
        beforeAfterEnabled = mode == BeforeAfterMode.TOGGLE,
        pro = it.pro.copy(compareMode = mode, compareSplitRatio = splitRatio.coerceIn(0.1f, 0.9f)),
      )
    }
  }

  fun runDiagnostics() {
    val issues = VantaWorkflowEngine.runDiagnostics(app, stateFlow.value.project)
    updatePro { it.copy(diagnosticIssues = issues) }
  }

  fun fixDiagnosticIssue(actionId: String) {
    mutateProject("Auto-Fix Diagnostics") { proj ->
      VantaWorkflowEngine.applyDiagnosticFix(proj, actionId)
    }
    runDiagnostics()
  }

  fun createBackupSnapshotNow() {
    val snap = VantaWorkflowEngine.createBackupSnapshot(app, stateFlow.value.project)
    val list = VantaWorkflowEngine.listBackupSnapshots(app)
    updatePro { it.copy(backups = list) }
    if (snap != null) {
      stateFlow.update { it.copy(statusMessage = "Backup snapshot saved") }
    }
  }

  fun restoreBackupSnapshot(snapshot: ProjectBackupSnapshot) {
    val restored = VantaWorkflowEngine.restoreBackup(snapshot) ?: return
    replaceProjectDirect(restored, "Restored backup '${snapshot.projectName}'")
  }

  fun enqueueExportJob(presetName: String, config: ExportConfig) {
    val s = stateFlow.value
    exportQueueManager.enqueueJob(
      project = s.project,
      presetName = presetName,
      config = config,
      scope = scope,
      projectLookup = { id -> if (stateFlow.value.project.id == id) stateFlow.value.project else s.project },
    )
    stateFlow.update { it.copy(statusMessage = "Queued '$presetName' export") }
  }

  fun applyWorkspaceLayout(profile: WorkspaceLayoutProfile) {
    updatePro { it.copy(activeLayout = profile) }
    stateFlow.update { it.copy(showRightInspectorOnWide = profile.showInspectorOnWide, statusMessage = "Layout: ${profile.name}") }
  }

  fun saveCustomLayout(name: String) {
    val s = stateFlow.value
    val profile = WorkspaceLayoutProfile(
      name = name.ifBlank { "Custom Layout ${s.pro.workspaceLayouts.size + 1}" },
      monitorWeight = s.pro.activeLayout.monitorWeight,
      showInspectorOnWide = s.showRightInspectorOnWide,
    )
    val list = VantaWorkflowEngine.saveCustomLayout(app, profile)
    updatePro { it.copy(workspaceLayouts = list, activeLayout = profile) }
  }

  fun saveSelectedAsEffectChain(name: String) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val chain = VantaWorkflowEngine.captureEffectChainFromClip(clip, name)
    mutateProject("Save Effect Chain") { proj ->
      proj.copy(effectChains = proj.effectChains + chain)
    }
    updatePro { it.copy(customEffectChains = it.customEffectChains + chain) }
    stateFlow.update { it.copy(statusMessage = "Saved effect chain '${chain.name}'") }
  }

  fun applyEffectChainPreset(chain: EffectChainPreset) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Apply Effect Chain") { proj ->
      VantaWorkflowEngine.applyEffectChainToClip(proj, clip.id, chain)
    }
    syncPlayer(true)
  }

  fun exportSelectedChainJson(name: String) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val chain = VantaWorkflowEngine.captureEffectChainFromClip(clip, name)
    exportEffectChainToJson(chain)
  }

  fun exportEffectChainToJson(chain: EffectChainPreset) {
    updatePro { it.copy(exportedEffectChainJson = VantaWorkflowEngine.exportEffectChainJson(chain)) }
  }

  fun dismissEffectChainJson() = updatePro { it.copy(exportedEffectChainJson = null) }

  fun importEffectChainFromJson(rawJson: String): Boolean {
    val parsed = VantaWorkflowEngine.importEffectChainJson(rawJson) ?: run {
      stateFlow.update { it.copy(statusMessage = "Invalid effect chain JSON") }
      return false
    }
    mutateProject("Import Effect Chain") { proj ->
      val updated = proj.copy(effectChains = proj.effectChains + parsed)
      val clip = stateFlow.value.primarySelectedClip
      if (clip != null) VantaWorkflowEngine.applyEffectChainToClip(updated, clip.id, parsed) else updated
    }
    updatePro { it.copy(customEffectChains = it.customEffectChains + parsed) }
    syncPlayer(true)
    stateFlow.update { it.copy(statusMessage = "Imported chain '${parsed.name}'") }
    return true
  }

  // --- PART 6 ITEMS 46..54: VANTA EXCLUSIVES ---

  fun runEditIntelligence() {
    val s = stateFlow.value
    updatePro { it.copy(isAnalyzingEditIntelligence = true) }
    scope.launch {
      VantaGeminiAiService.analyzeTimelineIntelligence(s.project, s.primarySelectedClip?.id).collect { out ->
        updatePro { it.copy(editIntelligence = out, isAnalyzingEditIntelligence = false) }
      }
    }
  }

  fun applyEditIntelligenceSuggestion(suggestion: EditIntelligenceSuggestion) {
    val targetId = suggestion.targetClipId ?: stateFlow.value.primarySelectedClip?.id
    when (suggestion.actionKey) {
      "BEAT_CUT_DROPS" -> {
        setBeatCadence(BeatCutCadence.DROP_ACCENT)
        applyAcceptedBeatCutsToSelected()
      }
      "ADD_IMPACT_BURST" -> {
        val preset = VantaExclusivesEngine.builtInImpactSequences.first()
        applyImpactSequencePreset(preset)
      }
      "APPLY_SLOW_MO_RAMP" -> {
        if (targetId != null) {
          mutateProject("AI Velocity Ramp") { proj ->
            TimelineEngine.updateClip(proj, targetId) { c ->
              c.copy(speed = 0.6f, velocity = c.velocity.copy(interpolationMode = FrameInterpolationMode.OPTICAL_FLOW))
            }
          }
        }
      }
      "AUTO_DUCK_AUDIO" -> detectSpeechAndEnableDucking()
      "APPLY_DARK_ANIME_LOOK" -> applyLookProfile(VantaExclusivesEngine.builtInLookProfiles[1])
      "ADD_SHAKE_IMPACT" -> updateCreativeFx {
        it.copy(autoShake = it.autoShake.copy(enabled = true, style = com.example.vanta.core.model.AutoShakeStyle.IMPACT, intensity = 0.72f))
      }
    }
    updatePro { p ->
      val cur = p.editIntelligence ?: return@updatePro p
      p.copy(
        editIntelligence = cur.copy(
          suggestions = cur.suggestions.map { s -> if (s.id == suggestion.id) s.copy(isApplied = true) else s },
        ),
      )
    }
  }

  fun applyImpactSequencePreset(preset: ImpactSequencePreset) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Nerd Motion Impact Sequence") { proj ->
      VantaExclusivesEngine.applyImpactSequenceToClip(proj, clip.id, preset)
    }
    syncPlayer(true)
    stateFlow.update { it.copy(statusMessage = "Applied Impact '${preset.name}'") }
  }

  fun captureMotionMatchSource() {
    val clip = stateFlow.value.primarySelectedClip ?: return
    updatePro { it.copy(motionMatchSourceClipId = clip.id) }
    stateFlow.update { it.copy(statusMessage = "Captured motion from '${clip.label}'") }
  }

  fun applyMotionMatchToSelected() {
    val srcId = stateFlow.value.pro.motionMatchSourceClipId ?: return
    val target = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Nerd Motion Motion Match") { proj ->
      VantaExclusivesEngine.matchMotionBetweenClips(proj, srcId, target.id)
    }
    syncPlayer(true)
    stateFlow.update { it.copy(statusMessage = "Transferred Motion Match to '${target.label}'") }
  }

  fun applyLookProfile(look: LookProfile) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Nerd Motion Look Developer") { proj ->
      VantaExclusivesEngine.applyLookProfileToClip(proj, clip.id, look)
    }
  }

  fun createProjectBlueprint(title: String, includePrivateMedia: Boolean) {
    val bp = VantaExclusivesEngine.exportProjectBlueprint(stateFlow.value.project, title, includePrivateMedia)
    updatePro { it.copy(blueprints = it.blueprints + bp) }
    stateFlow.update { it.copy(statusMessage = "Blueprint '${bp.title}' created (${bp.slotCount} slots)") }
  }

  fun instantiateBlueprint(bp: VantaBlueprint) {
    val instantiated = VantaExclusivesEngine.instantiateFromBlueprint(bp) ?: return
    replaceProjectDirect(instantiated, "Opened blueprint '${bp.title}'")
  }

  fun extractMotionDnaFromProject(name: String) {
    val dna = VantaExclusivesEngine.extractMotionDna(stateFlow.value.project, name)
    mutateProject("Extract Motion DNA") { proj ->
      proj.copy(motionDna = dna)
    }
    stateFlow.update { it.copy(statusMessage = "Extracted Motion DNA (${dna.bpm} BPM)") }
  }

  fun applyProjectMotionDnaToSelected() {
    val dna = stateFlow.value.project.motionDna ?: return
    val clip = stateFlow.value.primarySelectedClip ?: return
    mutateProject("Apply Motion DNA") { proj ->
      VantaExclusivesEngine.applyMotionDnaToClip(proj, clip.id, dna)
    }
  }

  fun toggleSmartPreview(simplifiedFx: Boolean = true) {
    val s = stateFlow.value
    val nextEnabled = !s.pro.smartPreviewStatus.enabled
    val nextRes = if (nextEnabled) com.example.vanta.core.model.PreviewResolution.HALF else com.example.vanta.core.model.PreviewResolution.FULL
    val nextStatus = VantaExclusivesEngine.buildSmartPreviewStatus(
      enabled = nextEnabled,
      resolution = nextRes,
      cachedFrames = if (nextEnabled) s.project.activeSequence.tracks.sumOf { it.clips.size } * 12 else 0,
      simplifiedFx = nextEnabled && simplifiedFx,
    )
    stateFlow.update {
      it.copy(
        previewResolution = nextRes,
        pro = it.pro.copy(smartPreviewStatus = nextStatus),
        statusMessage = nextStatus.statusLabel,
      )
    }
  }

  fun createHistoryCheckpoint(label: String) {
    mutateProject("History Checkpoint") { proj ->
      VantaEditHistoryManager.createCheckpoint(proj, label)
    }
    stateFlow.update { it.copy(statusMessage = "Saved edit history checkpoint") }
  }

  fun restoreHistoryCheckpoint(checkpointId: String) {
    val restored = VantaEditHistoryManager.restoreCheckpoint(stateFlow.value.project, checkpointId) ?: return
    replaceProjectDirect(restored, "Restored edit history checkpoint")
  }

  fun refreshExportIntelligence() {
    val s = stateFlow.value
    val report = VantaExclusivesEngine.analyzeExportReadiness(app, s.project, s.exportConfig)
    updatePro { it.copy(exportIntelligence = report) }
  }

  // --- PART 5 & 55: FIREBASE AUTH & CREATOR ECOSYSTEM ---

  fun signInWithGoogle(activityContext: Context) {
    scope.launch {
      val res = authManager.signInWithGoogle(activityContext)
      res.onSuccess { auth ->
        stateFlow.update { it.copy(statusMessage = "Signed in as ${auth.displayName}") }
      }.onFailure { err ->
        stateFlow.update { it.copy(statusMessage = err.localizedMessage ?: "Sign-in cancelled") }
      }
    }
  }

  fun signOut() {
    scope.launch {
      authManager.signOut()
      stateFlow.update { it.copy(statusMessage = "Signed out of Creator Hub") }
    }
  }

  fun saveCreatorProfile(handle: String, displayName: String, bio: String, specialties: List<String>) {
    val uid = stateFlow.value.pro.authState.uid ?: return
    scope.launch {
      updatePro { it.copy(isCloudBusy = true) }
      val res = firestoreRepo.upsertCreatorProfile(uid, handle, displayName, bio, specialties)
      val refreshed = firestoreRepo.fetchCreatorProfile(uid)
      updatePro { it.copy(isCloudBusy = false, creatorProfile = refreshed) }
      stateFlow.update {
        it.copy(statusMessage = if (res.isSuccess) "Creator Identity saved" else "Save failed")
      }
    }
  }

  fun publishSelectedChainToCommunity(title: String, description: String, category: String, remixFrom: CommunityPresetDoc? = null) {
    val auth = stateFlow.value.pro.authState
    val uid = auth.uid ?: return
    val clip = stateFlow.value.primarySelectedClip ?: return
    val chain = VantaWorkflowEngine.captureEffectChainFromClip(clip, title)
    val json = VantaWorkflowEngine.exportEffectChainJson(chain)
    val handle = stateFlow.value.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")

    scope.launch {
      updatePro { it.copy(isCloudBusy = true) }
      val res = firestoreRepo.publishPreset(
        authorUid = uid,
        authorHandle = handle,
        title = title.ifBlank { chain.name },
        description = description,
        category = category,
        presetJson = json,
        remixedFromId = remixFrom?.documentId,
        remixedFromAuthor = remixFrom?.authorHandle,
      )
      updatePro { it.copy(isCloudBusy = false) }
      stateFlow.update {
        it.copy(statusMessage = if (res.isSuccess) "Published preset to Creator Hub" else "Publish failed")
      }
    }
  }

  fun applyCommunityPreset(doc: CommunityPresetDoc) {
    val chain = VantaWorkflowEngine.importEffectChainJson(doc.presetJson) ?: run {
      stateFlow.update { it.copy(statusMessage = "Could not parse preset payload") }
      return
    }
    applyEffectChainPreset(chain)
  }

  fun loadPresetDetails(presetId: String) {
    updatePro { it.copy(selectedCommunityPresetId = presetId) }
    scope.launch {
      val vers = firestoreRepo.fetchPresetVersions(presetId)
      val revs = firestoreRepo.fetchPresetReviews(presetId)
      updatePro { it.copy(selectedPresetVersions = vers, selectedPresetReviews = revs) }
    }
  }

  fun publishNewPresetVersion(presetId: String, changelog: String) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val json = VantaWorkflowEngine.exportEffectChainJson(VantaWorkflowEngine.captureEffectChainFromClip(clip, "vNext"))
    scope.launch {
      val res = firestoreRepo.publishPresetNewVersion(presetId, json, changelog)
      res.onSuccess { ver ->
        val vers = firestoreRepo.fetchPresetVersions(presetId)
        updatePro { it.copy(selectedPresetVersions = vers) }
        stateFlow.update { it.copy(statusMessage = "Published v$ver") }
      }
    }
  }

  fun submitPresetReview(presetId: String, rating: Int, comment: String) {
    val auth = stateFlow.value.pro.authState
    val uid = auth.uid ?: return
    val handle = stateFlow.value.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")
    scope.launch {
      val res = firestoreRepo.submitPresetReview(presetId, uid, handle, rating, comment)
      if (res.isSuccess) {
        val revs = firestoreRepo.fetchPresetReviews(presetId)
        updatePro { it.copy(selectedPresetReviews = revs) }
        stateFlow.update { it.copy(statusMessage = "Review posted ($rating/5)") }
      }
    }
  }

  fun createCollection(name: String, description: String) {
    val auth = stateFlow.value.pro.authState
    val uid = auth.uid ?: return
    val handle = stateFlow.value.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")
    val presetIds = stateFlow.value.pro.communityPresets.take(3).map { it.documentId }
    scope.launch {
      val res = firestoreRepo.createCollection(uid, handle, name, description, presetIds)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Created collection '$name'" else "Collection create failed") }
    }
  }

  fun addPresetToCollection(collectionId: String, presetId: String) {
    scope.launch {
      val res = firestoreRepo.addPresetToCollection(collectionId, presetId)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Added preset to collection" else "Add to collection failed") }
    }
  }

  fun applyPresetVersion(verDoc: com.example.vanta.data.firebase.PresetVersionDoc) {
    val chain = VantaWorkflowEngine.importEffectChainJson(verDoc.presetJson) ?: return
    applyEffectChainPreset(chain)
  }

  fun createChallenge(title: String, theme: String, bpmTarget: Int) {
    val uid = stateFlow.value.pro.authState.uid ?: return
    scope.launch {
      val res = firestoreRepo.createChallenge(uid, title, theme, bpmTarget)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Created challenge '$title'" else "Challenge create failed") }
    }
  }

  fun createCollaborationFromProject(title: String) {
    val auth = stateFlow.value.pro.authState
    val uid = auth.uid ?: return
    val handle = stateFlow.value.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")
    val bp = VantaExclusivesEngine.exportProjectBlueprint(stateFlow.value.project, title, includePrivateMediaUris = false)
    scope.launch {
      val res = firestoreRepo.createCollaborationSession(uid, handle, title, bp.serializedProjectJson)
      res.onSuccess { doc ->
        updatePro { it.copy(activeCollabId = doc.documentId, activeCollabExpectedVersion = doc.version) }
        observeCommentsForCollab(doc.documentId)
        stateFlow.update { it.copy(statusMessage = "Collaboration session started (v${doc.version})") }
      }
    }
  }

  fun commitCurrentProjectToCollaboration() {
    val s = stateFlow.value
    val auth = s.pro.authState
    val uid = auth.uid ?: return
    val collabId = s.pro.activeCollabId ?: s.pro.collaborations.firstOrNull()?.documentId ?: return
    val handle = s.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")
    val json = VantaProjectSerializer.toJsonString(s.project, pretty = false)

    scope.launch {
      when (val res = firestoreRepo.saveCollaborationWithConflictCheck(collabId, s.pro.activeCollabExpectedVersion, uid, handle, json)) {
        is CollabSaveResult.Saved -> {
          updatePro { it.copy(activeCollabExpectedVersion = res.newVersion, collabConflict = null) }
          stateFlow.update { it.copy(statusMessage = "Synced collaboration v${res.newVersion}") }
        }
        is CollabSaveResult.VersionConflict -> {
          updatePro {
            it.copy(
              collabConflict = CollabConflictBanner(collabId, res.serverVersion, res.serverEditor, res.serverProjectJson),
            )
          }
        }
        is CollabSaveResult.Failed -> {
          stateFlow.update { it.copy(statusMessage = "Sync failed: ${res.message}") }
        }
      }
    }
  }

  fun resolveCollabConflictKeepServer() {
    val conflict = stateFlow.value.pro.collabConflict ?: return
    val loaded = runCatching { VantaProjectSerializer.fromJsonString(conflict.serverProjectJson) }.getOrNull()
    updatePro { it.copy(activeCollabExpectedVersion = conflict.serverVersion, collabConflict = null) }
    if (loaded != null) {
      replaceProjectDirect(loaded, "Loaded server version v${conflict.serverVersion}")
    }
  }

  fun resolveCollabConflictForcePushMine() {
    val conflict = stateFlow.value.pro.collabConflict ?: return
    updatePro { it.copy(activeCollabExpectedVersion = conflict.serverVersion, collabConflict = null) }
    commitCurrentProjectToCollaboration()
  }

  fun inviteCollaborator(targetUid: String, role: String) {
    val collabId = stateFlow.value.pro.activeCollabId ?: stateFlow.value.pro.collaborations.firstOrNull()?.documentId ?: return
    scope.launch {
      val res = firestoreRepo.inviteCollaborator(collabId, targetUid.trim(), role)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Invited collaborator ($role)" else "Invite failed") }
    }
  }

  fun addCollaborationComment(body: String) {
    val auth = stateFlow.value.pro.authState
    val uid = auth.uid ?: return
    val collabId = stateFlow.value.pro.activeCollabId ?: stateFlow.value.pro.collaborations.firstOrNull()?.documentId ?: return
    val handle = stateFlow.value.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")
    scope.launch {
      val res = firestoreRepo.addCollaborationComment(collabId, uid, handle, livePlayheadFlow.value, body)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Added timestamp comment" else "Comment failed") }
    }
  }

  fun submitChallengeEntry(challengeId: String) {
    val auth = stateFlow.value.pro.authState
    val uid = auth.uid ?: return
    val clip = stateFlow.value.primarySelectedClip ?: return
    val handle = stateFlow.value.pro.creatorProfile?.handle ?: (auth.displayName ?: "creator")
    val json = VantaWorkflowEngine.exportEffectChainJson(VantaWorkflowEngine.captureEffectChainFromClip(clip, "Challenge Entry"))
    scope.launch {
      val res = firestoreRepo.submitChallengeEntry(challengeId, uid, handle, json)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Submitted challenge entry" else "Submission failed") }
    }
  }

  fun reportCommunityContent(targetType: String, targetId: String, reason: String) {
    val uid = stateFlow.value.pro.authState.uid ?: return
    scope.launch {
      val res = firestoreRepo.submitModerationReport(uid, targetType, targetId, reason)
      stateFlow.update { it.copy(statusMessage = if (res.isSuccess) "Report submitted for review" else "Report failed") }
    }
  }
}
