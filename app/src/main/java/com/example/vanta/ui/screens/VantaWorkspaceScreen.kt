package com.example.vanta.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TrackType
import com.example.vanta.ui.components.AnimeLabPanel
import com.example.vanta.ui.components.CameraRigPanel
import com.example.vanta.ui.components.CcStudioPanel
import com.example.vanta.ui.components.CubeLutExportDialog
import com.example.vanta.ui.components.ExportStudioPanel
import com.example.vanta.ui.components.ExportedJsonDialog
import com.example.vanta.ui.components.FxBrowserPanel
import com.example.vanta.ui.components.InspectorPanel
import com.example.vanta.ui.components.MediaBrowserPanel
import com.example.vanta.ui.components.NewProjectDialog
import com.example.vanta.ui.components.NodeMotionStudioPanel
import com.example.vanta.ui.components.OpenProjectDialog
import com.example.vanta.ui.components.ProgramMonitorPanel
import com.example.vanta.ui.components.RenameProjectDialog
import com.example.vanta.ui.components.RippleEnginePanel
import com.example.vanta.ui.components.RoadmapStatusDialog
import com.example.vanta.ui.components.SequenceSettingsDialog
import com.example.vanta.ui.components.TimelinePanel
import com.example.vanta.ui.components.VantaAiToolsPanel
import com.example.vanta.ui.components.VantaAudioPanel
import com.example.vanta.ui.components.VantaTopBar
import com.example.vanta.ui.components.VelocityGraphPanel
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import com.example.vanta.ui.viewmodel.BottomDockPane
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

  var showNewProjectDialog by remember { mutableStateOf(false) }
  var showOpenProjectDialog by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }
  var showSequenceDialog by remember { mutableStateOf(false) }
  var showRoadmapDialog by remember { mutableStateOf(false) }
  var exportedCubeLutText by remember { mutableStateOf<String?>(null) }

  BackHandler(enabled = state.destination == VantaDestination.EDITOR) {
    when {
      state.bottomPane == BottomDockPane.NODES && state.isNodeWorkspaceExpanded -> {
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

  val launchVisualPicker = {
    visualMediaPicker.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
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
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(VantaColors.OledBlack),
      contentAlignment = Alignment.Center,
    ) {
      CircularProgressIndicator(color = VantaColors.AccentBlue)
    }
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
        )

        VantaDestination.EDITOR -> Scaffold(
          modifier = Modifier.fillMaxSize(),
          containerColor = VantaColors.OledBlack,
          contentWindowInsets = WindowInsets.safeDrawing,
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding)
              .background(VantaColors.OledBlack),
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
        onUndo = viewModel::undo,
        onRedo = viewModel::redo,
        onSplit = viewModel::splitSelectedOrPlayhead,
        onDuplicate = viewModel::duplicateSelectedClip,
        onDelete = { viewModel.deleteSelectedClips(ripple = false) },
        onRippleDelete = { viewModel.deleteSelectedClips(ripple = true) },
        onToggleGroup = viewModel::toggleGroupSelectedClips,
        onNestSequence = viewModel::nestSelectedClips,
        onToggleSnap = viewModel::toggleSnap,
        onToggleBeforeAfter = viewModel::toggleBeforeAfter,
        onToggleSafeGuides = viewModel::toggleSafeGuides,
        onZoomIn = { viewModel.zoomTimeline(1.33f) },
        onZoomOut = { viewModel.zoomTimeline(0.75f) },
        onFitSequence = { viewModel.fitSequenceToWidth(560f) },
        onSequenceSettings = { showSequenceDialog = true },
        onAddVideoTrack = { viewModel.addTrack(TrackType.VIDEO) },
        onAddAudioTrack = { viewModel.addTrack(TrackType.AUDIO) },
        onAddMarker = { viewModel.addMarkerAtPlayhead() },
        onSelectWorkspace = viewModel::setWorkspaceMode,
        onSelectBottomPane = viewModel::setBottomPane,
        onOpenRoadmap = { showRoadmapDialog = true },
      )

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(3.dp),
      ) {
        val isWideStudio = maxWidth >= 600.dp
        val isNodeExpanded = state.bottomPane == BottomDockPane.NODES && state.isNodeWorkspaceExpanded

        Column(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          // Upper Zone: Dominant Program Monitor (+ optional collapsible Effect Controls on wide screens)
          if (!isNodeExpanded) {
            Row(
              modifier = Modifier
                .weight(if (isWideStudio) 0.50f else 0.45f)
                .fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
              ProgramMonitorPanel(
                state = state,
                videoPlayer = viewModel.videoPlayer,
                onTogglePlayPause = viewModel::togglePlayPause,
                onStepFrames = viewModel::stepFrames,
                onJumpToStart = { viewModel.seekToTicks(0L) },
                onJumpEditPoint = viewModel::jumpToEditPoint,
                onToggleLoop = viewModel::toggleLoop,
                onToggleBeforeAfter = viewModel::toggleBeforeAfter,
                onToggleSafeGuides = viewModel::toggleSafeGuides,
                onSelectPreviewResolution = viewModel::setPreviewResolution,
                modifier = Modifier
                  .weight(if (isWideStudio && state.showRightInspectorOnWide) 0.70f else 1f)
                  .fillMaxHeight(),
              )

              if (isWideStudio && state.showRightInspectorOnWide) {
                InspectorPanel(
                  state = state,
                  onSelectTab = viewModel::setInspectorTab,
                  onUpdateTransform = viewModel::updateSelectedTransform,
                  onUpdateColor = viewModel::updateSelectedColor,
                  onUpdateAudio = viewModel::updateSelectedAudio,
                  onUpdateSpeed = viewModel::updateSelectedSpeed,
                  onToggleKeyframe = viewModel::toggleKeyframeAtPlayhead,
                  onResetClip = viewModel::resetSelectedClipAdjustments,
                  modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight(),
                )
              }
            }
          }

          // Compact Studio Dock Bar: Media Pool & Import buttons FIRST, then studio bottom-slot tools
          StudioDockStrip(
            state = state,
            isWideStudio = isWideStudio,
            onToggleMediaPool = {
              val next = if (state.bottomPane == BottomDockPane.MEDIA_POOL) {
                BottomDockPane.TIMELINE
              } else {
                BottomDockPane.MEDIA_POOL
              }
              viewModel.setBottomPane(next)
            },
            onImportVisualMedia = launchVisualPicker,
            onImportAudio = launchAudioPicker,
            onSelectPane = viewModel::setBottomPane,
            onToggleWideInspector = viewModel::toggleRightInspectorOnWide,
          )

          // Bottom Slot: Timeline OR Media Pool (until import) OR active Engine Panel
          Box(
            modifier = Modifier
              .weight(if (isNodeExpanded) 1f else if (isWideStudio) 0.50f else 0.55f)
              .fillMaxWidth(),
          ) {
            when (state.bottomPane) {
              BottomDockPane.TIMELINE -> TimelinePanel(
                state = state,
                onSeekTicks = viewModel::seekToTicks,
                onSelectClip = viewModel::selectClip,
                onMoveClip = viewModel::moveClip,
                onTrimClipIn = viewModel::trimClipIn,
                onTrimClipOut = viewModel::trimClipOut,
                onSplitAtPlayhead = viewModel::splitSelectedOrPlayhead,
                onDeleteSelected = viewModel::deleteSelectedClips,
                onDuplicateSelected = viewModel::duplicateSelectedClip,
                onToggleGroup = viewModel::toggleGroupSelectedClips,
                onNestSelected = viewModel::nestSelectedClips,
                onAddMarker = { viewModel.addMarkerAtPlayhead() },
                onToggleSnap = viewModel::toggleSnap,
                onZoom = viewModel::zoomTimeline,
                onFitSequence = viewModel::fitSequenceToWidth,
                onAddTrack = viewModel::addTrack,
                onToggleTrackMute = viewModel::toggleTrackMute,
                onToggleTrackSolo = viewModel::toggleTrackSolo,
                onToggleTrackLock = viewModel::toggleTrackLock,
                onToggleTrackVisibility = viewModel::toggleTrackVisibility,
                onAdjustTrackHeight = viewModel::adjustTrackHeight,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.MEDIA_POOL -> MediaBrowserPanel(
                state = state,
                onSelectTab = viewModel::setLeftTab,
                onImportVisualMedia = launchVisualPicker,
                onImportAudio = launchAudioPicker,
                onSelectAsset = viewModel::selectMediaAsset,
                onAppendAssetToTimeline = { asset -> viewModel.addMediaToTimeline(asset) },
                onAddMarkerAtPlayhead = { viewModel.addMarkerAtPlayhead() },
                onSeekToMarker = viewModel::seekToTicks,
                onRemoveMarker = viewModel::removeMarker,
                onOpenRoadmap = { showRoadmapDialog = true },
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
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.CAMERA -> CameraRigPanel(
                clip = state.primarySelectedClip,
                onApplyPreset = viewModel::applyCameraPreset,
                onUpdateRig = viewModel::updateSelectedCamera,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.VELOCITY -> VelocityGraphPanel(
                clip = state.primarySelectedClip,
                onApplyPreset = viewModel::applyVelocityPreset,
                onUpdateVelocity = viewModel::updateSelectedVelocity,
                onAddPoint = viewModel::addVelocityPoint,
                onCopyGraph = viewModel::copyVelocityGraph,
                onPasteGraph = viewModel::pasteVelocityGraph,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.RIPPLE -> RippleEnginePanel(
                clip = state.primarySelectedClip,
                onUpdateRipple = viewModel::updateSelectedRipple,
                onApplyImpactCombo = viewModel::applyRippleImpactCombo,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.CC_STUDIO -> CcStudioPanel(
                clip = state.primarySelectedClip,
                onApplyCcPreset = viewModel::applyCcPreset,
                onUpdateColor = viewModel::updateSelectedColor,
                onImportLut = { lutDocumentPicker.launch(arrayOf("*/*")) },
                onExportLut = {
                  val lut = viewModel.exportCubeLutForSelected()
                  if (lut != null) {
                    exportedCubeLutText = lut
                  }
                },
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.FX_BROWSER -> FxBrowserPanel(
                state = state,
                onAddFx = viewModel::addFxToSelectedClip,
                onApplySignaturePreset = viewModel::applySignaturePreset,
                onToggleFavoriteFx = viewModel::toggleFxFavorite,
                onUpdateEffect = viewModel::updateEffectItem,
                onRemoveEffect = viewModel::removeEffectItem,
                onMoveEffect = viewModel::moveEffectItem,
                onCopyStack = viewModel::copyEffectsStack,
                onPasteStack = viewModel::pasteEffectsStack,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.ANIME_LAB -> AnimeLabPanel(
                clip = state.primarySelectedClip,
                seqWidth = state.project.activeSequence.width,
                seqHeight = state.project.activeSequence.height,
                onApplyPreset = viewModel::applyAnimePreset,
                onUpdateAnimeFx = viewModel::updateSelectedAnimeFx,
                onRunBeatSync = viewModel::runBeatSyncAutoEdit,
                onTriggerImpactFrame = viewModel::triggerImpactFrame,
                onConvertTikTok9x16 = viewModel::convertProjectToTikTok9x16,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.NODES -> NodeMotionStudioPanel(
                state = state,
                onSetMode = viewModel::setNodeStudioMode,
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
                onApplyPreset = viewModel::applyNodePreset,
                onSaveCustomPreset = viewModel::saveCustomNodePreset,
                onRenameCustomPreset = viewModel::renameCustomNodePreset,
                onDeleteCustomPreset = viewModel::deleteCustomNodePreset,
                onExportPresetJson = viewModel::showExportNodePresetJson,
                onImportPresetJson = viewModel::importNodePresetJson,
                onCopyClipGraph = viewModel::copyClipNodeGraph,
                onPasteClipGraph = viewModel::pasteClipNodeGraph,
                onToggleExpand = viewModel::toggleNodeWorkspaceExpanded,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.AUDIO_LIB -> VantaAudioPanel(
                state = state,
                onSelectCategory = viewModel::setAudioCategoryFilter,
                onToggleFavorite = viewModel::toggleAudioFavorite,
                onAddLibraryTrack = viewModel::addLibraryTrackToTimeline,
                onImportAudio = launchAudioPicker,
                modifier = Modifier.fillMaxSize(),
              )

              BottomDockPane.AI_TOOLS -> VantaAiToolsPanel(
                state = state,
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
            }
          }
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
}

@Composable
private fun StudioDockStrip(
  state: VantaStudioUiState,
  isWideStudio: Boolean,
  onToggleMediaPool: () -> Unit,
  onImportVisualMedia: () -> Unit,
  onImportAudio: () -> Unit,
  onSelectPane: (BottomDockPane) -> Unit,
  onToggleWideInspector: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(34.dp)
      .background(VantaColors.PanelHeader)
      .border(1.dp, VantaColors.HairlineBorder)
      .padding(horizontal = 4.dp)
      .horizontalScroll(rememberScrollState()),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    // 1. Media Pool & Import Buttons FIRST (replaces Timeline slot when opened)
    val mediaPoolOpen = state.bottomPane == BottomDockPane.MEDIA_POOL
    DockActionButton(
      icon = Icons.Default.FolderOpen,
      label = if (state.project.mediaPool.isEmpty()) "Media Pool" else "Pool (${state.project.mediaPool.size})",
      active = mediaPoolOpen,
      onClick = onToggleMediaPool,
      tag = "dock_media_pool_button",
    )
    DockActionButton(
      icon = Icons.Default.Add,
      label = "+ Media",
      active = false,
      onClick = onImportVisualMedia,
      tag = "dock_import_media_button",
    )
    DockActionButton(
      icon = Icons.Default.AudioFile,
      label = "+ Audio",
      active = false,
      onClick = onImportAudio,
      tag = "dock_import_audio_button",
    )

    if (isWideStudio) {
      DockActionButton(
        icon = Icons.Default.Tune,
        label = if (state.showRightInspectorOnWide) "Hide Controls" else "Controls",
        active = state.showRightInspectorOnWide,
        onClick = onToggleWideInspector,
        tag = "dock_toggle_side_inspector",
      )
    }

    // Subtle divider
    Box(
      modifier = Modifier
        .width(1.dp)
        .height(20.dp)
        .background(VantaColors.HairlineBorder),
    )

    // 2. Bottom Workspace Panes
    val orderedPanes = listOf(
      BottomDockPane.TIMELINE,
      BottomDockPane.INSPECTOR,
      BottomDockPane.CAMERA,
      BottomDockPane.VELOCITY,
      BottomDockPane.RIPPLE,
      BottomDockPane.CC_STUDIO,
      BottomDockPane.FX_BROWSER,
      BottomDockPane.ANIME_LAB,
      BottomDockPane.NODES,
      BottomDockPane.AUDIO_LIB,
      BottomDockPane.AI_TOOLS,
      BottomDockPane.EXPORT,
    )

    orderedPanes.forEach { pane ->
      if (pane == BottomDockPane.INSPECTOR && isWideStudio && state.showRightInspectorOnWide) {
        return@forEach
      }
      val active = state.bottomPane == pane
      Box(
        modifier = Modifier
          .height(24.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(if (active) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
          .border(
            1.dp,
            if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder,
            RoundedCornerShape(2.dp),
          )
          .clickable { onSelectPane(pane) }
          .padding(horizontal = 8.dp)
          .testTag("dock_pane_${pane.name.lowercase()}"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = pane.label,
          style = VantaMonoSmallStyle,
          color = if (active) VantaColors.SilverPrimary else VantaColors.SilverSecondary,
        )
      }
    }
  }
}

@Composable
private fun DockActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier
      .height(24.dp)
      .clip(RoundedCornerShape(2.dp))
      .background(if (active) VantaColors.AccentBlueMuted else VantaColors.StudioCanvas)
      .border(
        1.dp,
        if (active) VantaColors.AccentBlue else VantaColors.ActiveBorder,
        RoundedCornerShape(2.dp),
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 7.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) VantaColors.AccentBlue else VantaColors.SilverPrimary,
      modifier = Modifier.size(13.dp),
    )
    Text(
      text = label,
      style = VantaMonoSmallStyle,
      color = VantaColors.SilverPrimary,
    )
  }
}
