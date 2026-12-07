package com.example.vanta.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TrackType
import com.example.vanta.ui.components.AppUpdateDialog
import com.example.vanta.ui.components.CubeLutExportDialog
import com.example.vanta.ui.components.EffectsHubPanel
import com.example.vanta.ui.components.ExportStudioPanel
import com.example.vanta.ui.components.ExportedJsonDialog
import com.example.vanta.ui.components.InspectorPanel
import com.example.vanta.ui.components.MediaBrowserPanel
import com.example.vanta.ui.components.NewProjectDialog
import com.example.vanta.ui.components.NewUpdateAvailableDialog
import com.example.vanta.ui.components.OpenProjectDialog
import com.example.vanta.ui.components.OutdatedVersionLockoutScreen
import com.example.vanta.ui.components.ProgramMonitorPanel
import com.example.vanta.ui.components.RenameProjectDialog
import com.example.vanta.ui.components.RoadmapStatusDialog
import com.example.vanta.ui.components.SequenceSettingsDialog
import com.example.vanta.ui.components.TimelinePanel
import com.example.vanta.ui.components.VantaLoadingScreen
import com.example.vanta.ui.components.VantaTopBar
import com.example.vanta.ui.components.WhatsNewDialog
import com.example.vanta.ui.components.expansion.CollabConflictResolutionDialog
import com.example.vanta.ui.components.expansion.VantaProHubSheet
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.EffectsSubTab
import com.example.vanta.ui.viewmodel.LeftPanelTab
import com.example.vanta.ui.viewmodel.ProHubTab
import com.example.vanta.ui.viewmodel.VantaDestination
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import com.example.vanta.ui.viewmodel.VantaStudioViewModel

@Composable
fun VantaWorkspaceScreen(
  viewModel: VantaStudioViewModel,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val uriHandler = LocalUriHandler.current

  var showNewProjectDialog by remember { mutableStateOf(false) }
  var showOpenProjectDialog by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }
  var showSequenceDialog by remember { mutableStateOf(false) }
  var showRoadmapDialog by remember { mutableStateOf(false) }
  var showUpdateDialog by remember { mutableStateOf(false) }
  var exportedCubeLutText by remember { mutableStateOf<String?>(null) }
  var pendingRelinkAssetId by remember { mutableStateOf<String?>(null) }

  BackHandler(enabled = state.destination == VantaDestination.EDITOR) {
    when {
      state.isMonitorExpanded -> viewModel.toggleMonitorExpanded()
      state.bottomPane == BottomDockPane.EFFECTS &&
        state.activeEffectsTab == EffectsSubTab.NODES &&
        state.isNodeWorkspaceExpanded -> {
        viewModel.toggleNodeWorkspaceExpanded()
      }
      state.bottomPane != BottomDockPane.TIMELINE -> {
        viewModel.setBottomPane(BottomDockPane.TIMELINE)
      }
      else -> viewModel.openHomeScreen()
    }
  }

  // Google Play compliant zero-permission Android Photo Picker for Videos & Images
  val visualMediaPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12),
  ) { uris: List<Uri> ->
    if (uris.isNotEmpty()) {
      viewModel.importMediaUris(uris)
    }
  }

  // Zero-permission Storage Access Framework picker for Audio files
  val audioDocumentPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenMultipleDocuments(),
  ) { uris: List<Uri> ->
    if (uris.isNotEmpty()) {
      viewModel.importMediaUris(uris, forcedType = MediaType.AUDIO)
    }
  }

  // Zero-permission Storage Access Framework picker for .cube LUT files
  val lutDocumentPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    if (uri != null) {
      viewModel.importCubeLutFromUri(uri)
    }
  }

  // Zero-permission Reference Video Photo Picker
  val referenceVideoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri: Uri? ->
    if (uri != null) {
      viewModel.proController.attachReferenceVideoUri(uri)
    }
  }

  // Zero-permission Storage Access Framework picker for relinking offline media assets
  val relinkDocumentPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri: Uri? ->
    val targetId = pendingRelinkAssetId
    pendingRelinkAssetId = null
    if (uri != null && targetId != null) {
      viewModel.relinkMediaAsset(targetId, uri)
    }
  }

  val launchVisualPicker = {
    visualMediaPicker.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
    )
  }
  val launchReferenceVideoPicker = {
    referenceVideoPicker.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
    )
  }
  val launchAudioPicker = {
    audioDocumentPicker.launch(arrayOf("audio/*"))
  }

  LaunchedEffect(state.statusMessage) {
    val msg = state.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearStatusMessage()
    }
  }

  if (state.isLoading) {
    VantaLoadingScreen(
      progress = state.loadingProgress,
      stageLabel = state.loadingStage,
      modifier = modifier,
    )
  } else if (state.isVersionTooOutdated && state.outdatedLockoutInfo != null) {
    OutdatedVersionLockoutScreen(
      info = state.outdatedLockoutInfo!!,
      isRechecking = state.isCheckingMandatoryRecheck,
      onDownloadUpdate = { url -> uriHandler.openUri(url) },
      onRecheckVersion = viewModel::recheckMandatoryUpdate,
      modifier = modifier,
    )
  } else {
    AnimatedContent(
      targetState = state.destination,
      transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
      label = "vanta_destination",
      modifier = modifier.fillMaxSize(),
    ) { destination ->
      when (destination) {
        VantaDestination.HOME -> VantaHomeScreen(
          state = state,
          snackbarHostState = snackbarHostState,
          onContinueActiveProject = { viewModel.openEditor(BottomDockPane.TIMELINE) },
          onNewProject = { showNewProjectDialog = true },
          onQuickImportMedia = launchVisualPicker,
          onOpenProject = { id -> viewModel.openSavedProject(id) },
          onDuplicateProject = viewModel::duplicateSavedProject,
          onDeleteProject = viewModel::deleteSavedProject,
          onLaunchTool = { pane -> viewModel.openEditor(pane) },
          onOpenRoadmap = { showRoadmapDialog = true },
          onOpenUpdates = { showUpdateDialog = true },
          onOpenWhatsNew = viewModel::openWhatsNewPopup,
        )

        VantaDestination.EDITOR -> Scaffold(
          modifier = Modifier.fillMaxSize(),
          containerColor = VantaColors.AppBackground,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding)
              .background(VantaColors.AppBackground),
          ) {
            VantaTopBar(
              state = state,
              onOpenHome = viewModel::openHomeScreen,
              onNewProject = { showNewProjectDialog = true },
              onOpenProject = { showOpenProjectDialog = true },
              onSaveProject = viewModel::saveProjectNow,
              onExportJson = viewModel::showExportedJsonPreview,
              onOpenExport = { viewModel.setBottomPane(BottomDockPane.EXPORT) },
              onImportVisualMedia = launchVisualPicker,
              onImportAudioMedia = launchAudioPicker,
              onRenameProject = { showRenameDialog = true },
              onToggleBeforeAfter = viewModel::toggleBeforeAfter,
              onToggleSafeGuides = viewModel::toggleSafeGuides,
              onSequenceSettings = { showSequenceDialog = true },
              onSelectPreviewResolution = viewModel::setPreviewResolution,
              onAddVideoTrack = { viewModel.addTrack(TrackType.VIDEO) },
              onAddAudioTrack = { viewModel.addTrack(TrackType.AUDIO) },
              onAddMarker = { viewModel.addMarkerAtPlayhead() },
              onOpenRoadmap = { showRoadmapDialog = true },
              onOpenUpdates = { showUpdateDialog = true },
              onOpenWhatsNew = viewModel::openWhatsNewPopup,
              onExitCompound = { viewModel.proController.exitCompoundClip() },
              onOpenSearch = { viewModel.proController.openProHub(ProHubTab.BEAT_EDIT) },
              onOpenHistory = { viewModel.proController.openProHub(ProHubTab.WORKFLOW_PRO) },
              onOpenProHub = { viewModel.proController.openProHub() },
            )

            BoxWithConstraints(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            ) {
              val isWideStudio = maxWidth >= 600.dp
              val isNodeExpanded = state.bottomPane == BottomDockPane.EFFECTS &&
                state.activeEffectsTab == EffectsSubTab.NODES &&
                state.isNodeWorkspaceExpanded
              val monitorWeight = when {
                state.isMonitorExpanded -> 0.78f
                else -> state.pro.activeLayout.monitorWeight.coerceIn(0.38f, 0.78f)
              }

              Column(
                modifier = Modifier.fillMaxSize(),
              ) {
                // Upper Zone: Large Unobstructed Video Monitor
                if (!isNodeExpanded) {
                  Row(
                    modifier = Modifier
                      .weight(monitorWeight)
                      .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                  ) {
                    ProgramMonitorPanel(
                      state = state,
                      livePlayheadFlow = viewModel.livePlayheadTicks,
                      videoPlayer = viewModel.videoPlayer,
                      onTogglePlayPause = viewModel::togglePlayPause,
                      onStepFrames = viewModel::stepFrames,
                      onJumpEditPoint = viewModel::jumpToEditPoint,
                      onToggleLoop = viewModel::toggleLoop,
                      onUndo = viewModel::undo,
                      onRedo = viewModel::redo,
                      onToggleBeforeAfter = viewModel::toggleBeforeAfter,
                      onToggleMonitorExpanded = viewModel::toggleMonitorExpanded,
                      onUpdateCompareSplit = { ratio ->
                        viewModel.proController.setCompareMode(state.pro.compareMode, ratio)
                      },
                      onUpdatePerspectiveWarp = { transform ->
                        viewModel.proController.updatePerspectiveWarp(transform)
                      },
                      onToggleQuickKeyframeMain = viewModel::toggleQuickKeyframeMain,
                      onToggleQuickKeyframePosition = viewModel::toggleQuickKeyframePosition,
                      onToggleQuickKeyframeProperty = viewModel::toggleQuickKeyframeProperty,
                      onJumpAdjacentKeyframe = viewModel::jumpToAdjacentKeyframe,
                      modifier = Modifier
                        .weight(if (isWideStudio && state.showRightInspectorOnWide && !state.isMonitorExpanded) 0.70f else 1f)
                        .fillMaxHeight(),
                    )

                    if (isWideStudio && state.showRightInspectorOnWide && !state.isMonitorExpanded) {
                      InspectorPanel(
                        state = state,
                        onSelectTab = viewModel::setInspectorTab,
                        onUpdateTransform = viewModel::updateSelectedTransform,
                        onUpdateColor = viewModel::updateSelectedColor,
                        onUpdateAudio = viewModel::updateSelectedAudio,
                        onUpdateSpeed = viewModel::updateSelectedSpeed,
                        onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                        onResetClip = viewModel::resetSelectedClipAdjustments,
                        onSetImageClipDuration = viewModel::setImageClipDuration,
                        onStepImageClipDuration = viewModel::stepImageClipDuration,
                        modifier = Modifier
                          .weight(0.30f)
                          .fillMaxHeight(),
                      )
                    }
                  }
                }

                // Middle Workspace Slot: Timeline or Tool Sheet with smooth transition
                val canonicalPane = when (state.bottomPane) {
                  BottomDockPane.ANIME_LAB,
                  BottomDockPane.FX_BROWSER,
                  BottomDockPane.CC_STUDIO,
                  BottomDockPane.VELOCITY,
                  BottomDockPane.CAMERA,
                  BottomDockPane.RIPPLE,
                  BottomDockPane.NODES, -> BottomDockPane.EFFECTS
                  BottomDockPane.AUDIO_LIB,
                  BottomDockPane.AI_TOOLS, -> BottomDockPane.MEDIA_POOL
                  else -> state.bottomPane
                }
                AnimatedContent(
                  targetState = canonicalPane,
                  transitionSpec = {
                    (fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 18 }) togetherWith fadeOut(tween(120))
                  },
                  label = "bottom_workspace_pane",
                  modifier = Modifier
                    .weight(if (isNodeExpanded) 1f else (1f - monitorWeight).coerceAtLeast(0.20f))
                    .fillMaxWidth(),
                ) { activePane ->
                  when (activePane) {
                    BottomDockPane.TIMELINE -> TimelinePanel(
                      state = state,
                      livePlayheadFlow = viewModel.livePlayheadTicks,
                      onImportVisualMedia = launchVisualPicker,
                      onSeekTicks = viewModel::seekToTicks,
                      onSelectClip = viewModel::selectClip,
                      onMoveClip = viewModel::moveClip,
                      onTrimClipIn = viewModel::trimClipIn,
                      onTrimClipOut = viewModel::trimClipOut,
                      onSplitAtPlayhead = viewModel::splitSelectedOrPlayhead,
                      onTrimStartToPlayhead = { viewModel.trimSelectedToPlayhead(trimStart = true) },
                      onTrimEndToPlayhead = { viewModel.trimSelectedToPlayhead(trimStart = false) },
                      onCloseGaps = viewModel::closeGapsOnSelectedTrack,
                      onCycleSpeed = viewModel::cycleSelectedSpeed,
                      onApplyLookToTrack = viewModel::applySelectedLookToTrack,
                      onDeleteSelected = viewModel::deleteSelectedClips,
                      onDuplicateSelected = viewModel::duplicateSelectedClip,
                      onToggleGroup = viewModel::toggleGroupSelectedClips,
                      onNestSelected = viewModel::nestSelectedClips,
                      onAddMarker = { viewModel.addMarkerAtPlayhead() },
                      onToggleSnap = viewModel::toggleSnap,
                      onZoom = viewModel::zoomTimeline,
                      onSetPixelsPerSecond = viewModel::setTimelinePixelsPerSecond,
                      onFitSequence = viewModel::fitSequenceToWidth,
                      onAddTrack = viewModel::addTrack,
                      onToggleTrackMute = viewModel::toggleTrackMute,
                      onToggleTrackSolo = viewModel::toggleTrackSolo,
                      onToggleTrackLock = viewModel::toggleTrackLock,
                      onToggleTrackVisibility = viewModel::toggleTrackVisibility,
                      onAdjustTrackHeight = viewModel::adjustTrackHeight,
                      onToggleMultiSelect = { viewModel.proController.toggleMultiSelectMode() },
                      onCopyClipboard = { viewModel.proController.copySelectedClips() },
                      onPasteClipboard = { viewModel.proController.pasteClipsAtPlayhead() },
                      onToggleLockClip = { viewModel.proController.toggleLockSelectedClips() },
                      onAlignLeft = {
                        viewModel.proController.alignSelectedClips(com.example.vanta.engine.timeline.ClipAlignMode.LEFT_EDGE)
                      },
                      onDistributeEvenly = { viewModel.proController.distributeSelectedClipsEvenly() },
                      onFreezeFrame = { viewModel.proController.createFreezeFrameAtPlayhead() },
                      onOpenCompound = { viewModel.proController.openSelectedCompoundClip() },
                      onOpenBeatCut = { viewModel.proController.openProHub(ProHubTab.BEAT_EDIT) },
                      modifier = Modifier.fillMaxSize(),
                    )

                    BottomDockPane.EFFECTS -> EffectsHubPanel(
                      state = state,
                      onSelectSubTab = viewModel::setEffectsSubTab,
                      onBackToTimeline = { viewModel.setBottomPane(BottomDockPane.TIMELINE) },
                      onImportVisualMedia = launchVisualPicker,
                      onImportCubeLut = { lutDocumentPicker.launch(arrayOf("*/*")) },
                      onExportCubeLut = {
                        val lut = viewModel.exportCubeLutForSelected()
                        if (lut != null) {
                          exportedCubeLutText = lut
                        }
                      },
                      onAddFx = viewModel::addFxToSelectedClip,
                      onApplySignaturePreset = viewModel::applySignaturePreset,
                      onApplySuiteFeature = viewModel::applySuiteFeature,
                      onToggleSmoothReverse = viewModel::toggleSmoothReverseOnSelected,
                      onApplyOpticalSlowMo = viewModel::applyOpticalSlowMo,
                      onClearEffects = viewModel::clearEffectsOnSelected,
                      onToggleFavoriteFx = viewModel::toggleFxFavorite,
                      onUpdateEffect = viewModel::updateEffectItem,
                      onRemoveEffect = viewModel::removeEffectItem,
                      onMoveEffect = viewModel::moveEffectItem,
                      onCopyStack = viewModel::copyEffectsStack,
                      onPasteStack = viewModel::pasteEffectsStack,
                      onApplyAnimePreset = viewModel::applyAnimePreset,
                      onUpdateAnimeFx = viewModel::updateSelectedAnimeFx,
                      onRunBeatSync = viewModel::runBeatSyncAutoEdit,
                      onTriggerImpactFrame = viewModel::triggerImpactFrame,
                      onConvertTikTok9x16 = viewModel::convertProjectToTikTok9x16,
                      onApplyCcPreset = viewModel::applyCcPreset,
                      onUpdateColor = viewModel::updateSelectedColor,
                      onApplyVelocityPreset = viewModel::applyVelocityPreset,
                      onUpdateVelocity = viewModel::updateSelectedVelocity,
                      onAddVelocityPoint = viewModel::addVelocityPoint,
                      onCopyVelocityGraph = viewModel::copyVelocityGraph,
                      onPasteVelocityGraph = viewModel::pasteVelocityGraph,
                      onApplyCameraPreset = viewModel::applyCameraPreset,
                      onUpdateCameraRig = viewModel::updateSelectedCamera,
                      onUpdateRipple = viewModel::updateSelectedRipple,
                      onApplyRippleImpactCombo = viewModel::applyRippleImpactCombo,
                      onSetNodeMode = viewModel::setNodeStudioMode,
                      onAddNode = { type, targetId -> viewModel.addCompositorNode(type, attachTargetNodeId = targetId) },
                      onRemoveNodes = viewModel::removeCompositorNodes,
                      onDuplicateNodes = viewModel::duplicateCompositorNodes,
                      onCopyNodes = viewModel::copyCompositorNodes,
                      onPasteNodes = viewModel::pasteCompositorNodes,
                      onConnectSockets = viewModel::connectCompositorSockets,
                      onDisconnectWire = viewModel::disconnectCompositorConnection,
                      onUpdateNode = viewModel::updateCompositorNode,
                      onToggleNodeKeyframe = viewModel::toggleNodeKeyframe,
                      onGroupNodes = viewModel::groupSelectedCompositorNodes,
                      onUngroup = viewModel::ungroupCompositorGroup,
                      onAutoLayout = viewModel::autoLayoutCompositorNodes,
                      onApplyNodePreset = viewModel::applyNodePreset,
                      onSaveCustomPreset = viewModel::saveCustomNodePreset,
                      onRenameCustomPreset = viewModel::renameCustomNodePreset,
                      onDeleteCustomPreset = viewModel::deleteCustomNodePreset,
                      onExportPresetJson = viewModel::showExportNodePresetJson,
                      onImportPresetJson = viewModel::importNodePresetJson,
                      onCopyClipGraph = viewModel::copyClipNodeGraph,
                      onPasteClipGraph = viewModel::pasteClipNodeGraph,
                      onToggleNodeExpand = viewModel::toggleNodeWorkspaceExpanded,
                      onUndo = viewModel::undo,
                      onRedo = viewModel::redo,
                      modifier = Modifier.fillMaxSize(),
                    )

                    BottomDockPane.INSPECTOR -> InspectorPanel(
                      state = state,
                      onSelectTab = viewModel::setInspectorTab,
                      onUpdateTransform = viewModel::updateSelectedTransform,
                      onUpdateColor = viewModel::updateSelectedColor,
                      onUpdateAudio = viewModel::updateSelectedAudio,
                      onUpdateSpeed = viewModel::updateSelectedSpeed,
                      onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                      onResetClip = viewModel::resetSelectedClipAdjustments,
                      onSetImageClipDuration = viewModel::setImageClipDuration,
                      onStepImageClipDuration = viewModel::stepImageClipDuration,
                      modifier = Modifier.fillMaxSize(),
                    )

                    BottomDockPane.MEDIA_POOL -> MediaBrowserPanel(
                      state = state,
                      onSelectTab = viewModel::setLeftTab,
                      onImportVisualMedia = launchVisualPicker,
                      onImportAudio = launchAudioPicker,
                      onSelectAsset = viewModel::selectMediaAsset,
                      onAppendAssetToTimeline = { asset -> viewModel.addMediaToTimeline(asset) },
                      onRelinkAsset = { assetId ->
                        pendingRelinkAssetId = assetId
                        relinkDocumentPicker.launch(arrayOf("video/*", "image/*", "audio/*"))
                      },
                      onAddMarkerAtPlayhead = { viewModel.addMarkerAtPlayhead() },
                      onSeekToMarker = viewModel::seekToTicks,
                      onRemoveMarker = viewModel::removeMarker,
                      onOpenRoadmap = { showRoadmapDialog = true },
                      onSelectAudioCategory = viewModel::setAudioCategoryFilter,
                      onToggleAudioFavorite = viewModel::toggleAudioFavorite,
                      onAddLibraryTrack = viewModel::addLibraryTrackToTimeline,
                      onBeatDetection = viewModel::runBeatDetectionOnSelected,
                      onSceneDetection = viewModel::runSceneDetectionOnSelected,
                      onMotionTracking = viewModel::runMotionTrackingOnSelected,
                      onAutoReframe = viewModel::runAutoReframeOnSelected,
                      onColorMatch = viewModel::runColorMatchOnSelected,
                      onAudioCleanup = viewModel::runAudioCleanupOnSelected,
                      onUpdateQuality = viewModel::updateSelectedQuality,
                      modifier = Modifier.fillMaxSize(),
                    )

                    BottomDockPane.EXPORT -> ExportStudioPanel(
                      state = state,
                      onUpdateConfig = viewModel::updateExportConfig,
                      onStartExport = viewModel::startMp4Export,
                      onCancelExport = viewModel::cancelMp4Export,
                      modifier = Modifier.fillMaxSize(),
                    )

                    else -> Unit
                  }
                }

                // CapCut-style Icon-over-Label Bottom Navigation Bar
                StudioBottomNavBar(
                  state = state,
                  isWideStudio = isWideStudio,
                  onImportVisualMedia = launchVisualPicker,
                  onSelectPane = viewModel::setBottomPane,
                  onToggleWideInspector = viewModel::toggleRightInspectorOnWide,
                )
              }
            }
          }
        }
      }
    }
  }

  if (showNewProjectDialog) {
    NewProjectDialog(
      onDismiss = { showNewProjectDialog = false },
      onCreate = { name, w, h, rate ->
        showNewProjectDialog = false
        viewModel.createNewProject(name, w, h, rate)
      },
    )
  }

  if (showOpenProjectDialog) {
    OpenProjectDialog(
      projects = state.savedProjects,
      onDismiss = { showOpenProjectDialog = false },
      onOpen = { id ->
        showOpenProjectDialog = false
        viewModel.openSavedProject(id)
      },
    )
  }

  if (showRenameDialog) {
    RenameProjectDialog(
      currentName = state.project.name,
      onDismiss = { showRenameDialog = false },
      onConfirm = { newName ->
        showRenameDialog = false
        viewModel.renameProject(newName)
      },
    )
  }

  if (showSequenceDialog) {
    val seq = state.project.activeSequence
    SequenceSettingsDialog(
      currentWidth = seq.width,
      currentHeight = seq.height,
      currentRate = seq.frameRate,
      onDismiss = { showSequenceDialog = false },
      onApply = { w, h, rate ->
        showSequenceDialog = false
        viewModel.updateSequenceSettings(w, h, rate)
      },
    )
  }

  if (showRoadmapDialog) {
    RoadmapStatusDialog(onDismiss = { showRoadmapDialog = false })
  }

  if (showUpdateDialog && !state.isVersionTooOutdated) {
    AppUpdateDialog(
      repoSlug = state.updateRepoSlug,
      updateState = state.updateCheckState,
      onSaveAndCheckRepo = viewModel::saveAndCheckUpdateRepo,
      onCheckNow = { viewModel.checkForAppUpdate(silent = false) },
      onDownloadApk = { url ->
        showUpdateDialog = false
        uriHandler.openUri(url)
      },
      onDismiss = { showUpdateDialog = false },
    )
  }

  if (state.showWhatsNewPopup && !state.isLoading && !state.isVersionTooOutdated) {
    WhatsNewDialog(
      title = state.whatsNewTitle,
      bullets = state.whatsNewBullets,
      highlights = state.whatsNewHighlights,
      onDismiss = viewModel::dismissWhatsNewPopup,
      onCheckRepoUpdates = {
        viewModel.dismissWhatsNewPopup()
        showUpdateDialog = true
      },
    )
  }

  val pendingPopupInfo = state.pendingUpdateInfo
  if (state.showUpdateAvailablePopup &&
    pendingPopupInfo != null &&
    !state.isLoading &&
    !state.isVersionTooOutdated &&
    !state.showWhatsNewPopup &&
    !showUpdateDialog
  ) {
    NewUpdateAvailableDialog(
      info = pendingPopupInfo,
      onUpdateNow = { url ->
        viewModel.dismissUpdateAvailablePopup()
        uriHandler.openUri(url)
      },
      onOpenDetails = {
        viewModel.dismissUpdateAvailablePopup()
        showUpdateDialog = true
      },
      onLater = viewModel::dismissUpdateAvailablePopup,
    )
  }

  state.exportedJsonPreview?.let { json ->
    ExportedJsonDialog(
      jsonText = json,
      onDismiss = viewModel::dismissExportedJsonPreview,
    )
  }

  state.exportedNodePresetJson?.let { json ->
    ExportedJsonDialog(
      jsonText = json,
      onDismiss = viewModel::dismissExportNodePresetJson,
    )
  }

  exportedCubeLutText?.let { lut ->
    CubeLutExportDialog(
      lutText = lut,
      onDismiss = { exportedCubeLutText = null },
    )
  }

  state.pro.exportedEffectChainJson?.let { chainJson ->
    ExportedJsonDialog(
      jsonText = chainJson,
      onDismiss = { viewModel.proController.dismissEffectChainJson() },
    )
  }

  if (state.pro.showProToolsSheet) {
    VantaProHubSheet(
      state = state,
      proCtrl = viewModel.proController,
      onPickReferenceVideo = launchReferenceVideoPicker,
      onDismiss = { viewModel.proController.closeProHub() },
    )
  }

  state.pro.collabConflict?.let { conflict ->
    CollabConflictResolutionDialog(
      conflict = conflict,
      onKeepServer = { viewModel.proController.resolveCollabConflictKeepServer() },
      onForcePushMine = { viewModel.proController.resolveCollabConflictForcePushMine() },
    )
  }
}

@Composable
private fun StudioBottomNavBar(
  state: VantaStudioUiState,
  isWideStudio: Boolean,
  onImportVisualMedia: () -> Unit,
  onSelectPane: (BottomDockPane) -> Unit,
  onToggleWideInspector: () -> Unit,
) {
  val isFilesTab = state.bottomPane == BottomDockPane.MEDIA_POOL && state.leftTab != LeftPanelTab.AUDIO
  val isAudioTab = state.bottomPane == BottomDockPane.MEDIA_POOL && state.leftTab == LeftPanelTab.AUDIO

  Column(modifier = Modifier.fillMaxWidth().background(VantaColors.PanelSurface)) {
    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(56.dp)
        .padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BottomNavButton(
        icon = Icons.Default.ViewTimeline,
        label = "Timeline",
        active = state.bottomPane == BottomDockPane.TIMELINE,
        onClick = { onSelectPane(BottomDockPane.TIMELINE) },
        tag = "dock_pane_timeline",
        modifier = Modifier.weight(1f),
      )

      BottomNavButton(
        icon = Icons.Default.AddCircle,
        label = "Import",
        active = false,
        tintOverride = VantaColors.SilverPrimary,
        onClick = onImportVisualMedia,
        tag = "dock_import_media_button",
        modifier = Modifier.weight(1f),
      )

      BottomNavButton(
        icon = Icons.Default.AutoAwesome,
        label = "Effects",
        active = state.bottomPane == BottomDockPane.EFFECTS,
        onClick = {
          onSelectPane(
            if (state.bottomPane == BottomDockPane.EFFECTS) BottomDockPane.TIMELINE else BottomDockPane.EFFECTS,
          )
        },
        tag = "dock_pane_effects",
        modifier = Modifier.weight(1f),
      )

      BottomNavButton(
        icon = Icons.Default.MusicNote,
        label = "Audio",
        active = isAudioTab,
        onClick = {
          onSelectPane(
            if (isAudioTab) BottomDockPane.TIMELINE else BottomDockPane.AUDIO_LIB,
          )
        },
        tag = "dock_pane_audio",
        modifier = Modifier.weight(1f),
      )

      if (!isWideStudio) {
        BottomNavButton(
          icon = Icons.Default.Tune,
          label = "Adjust",
          active = state.bottomPane == BottomDockPane.INSPECTOR,
          onClick = {
            onSelectPane(
              if (state.bottomPane == BottomDockPane.INSPECTOR) BottomDockPane.TIMELINE else BottomDockPane.INSPECTOR,
            )
          },
          tag = "dock_pane_inspector",
          modifier = Modifier.weight(1f),
        )
      } else {
        BottomNavButton(
          icon = Icons.Default.Tune,
          label = "Adjust",
          active = state.showRightInspectorOnWide,
          onClick = onToggleWideInspector,
          tag = "dock_toggle_side_inspector",
          modifier = Modifier.weight(1f),
        )
      }

      BottomNavButton(
        icon = Icons.Default.FolderOpen,
        label = "Files",
        active = isFilesTab,
        onClick = {
          if (isFilesTab) {
            onSelectPane(BottomDockPane.TIMELINE)
          } else {
            onSelectPane(BottomDockPane.MEDIA_POOL)
          }
        },
        tag = "dock_media_pool_button",
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun BottomNavButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier,
  tintOverride: Color? = null,
) {
  val targetTint = when {
    tintOverride != null -> tintOverride
    active -> VantaColors.AccentBlue
    else -> VantaColors.SilverSecondary
  }
  val tint by animateColorAsState(targetTint, animationSpec = tween(150), label = "nav_tint")
  val bg by animateColorAsState(
    if (active) VantaColors.AccentBlueMuted.copy(alpha = 0.72f) else Color.Transparent,
    animationSpec = tween(150),
    label = "nav_bg",
  )
  val iconScale by animateFloatAsState(
    targetValue = if (active) 1.08f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "nav_scale",
  )
  Column(
    modifier = modifier
      .fillMaxHeight()
      .padding(horizontal = 2.dp, vertical = 4.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .clickable(onClick = onClick)
      .padding(vertical = 3.dp)
      .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(19.dp).scale(iconScale),
    )
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (active || tintOverride != null) tint else VantaColors.SilverMuted,
      maxLines = 1,
    )
  }
}
