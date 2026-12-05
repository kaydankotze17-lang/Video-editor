package com.example.vanta.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import com.example.vanta.ui.components.OpenProjectDialog
import com.example.vanta.ui.components.ProgramMonitorPanel
import com.example.vanta.ui.components.RenameProjectDialog
import com.example.vanta.ui.components.RoadmapStatusDialog
import com.example.vanta.ui.components.SequenceSettingsDialog
import com.example.vanta.ui.components.TimelinePanel
import com.example.vanta.ui.components.VantaTopBar
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.EffectsSubTab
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
          onOpenUpdates = { showUpdateDialog = true },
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
              onToggleBeforeAfter = viewModel::toggleBeforeAfter,
              onToggleSafeGuides = viewModel::toggleSafeGuides,
              onSequenceSettings = { showSequenceDialog = true },
              onAddVideoTrack = { viewModel.addTrack(TrackType.VIDEO) },
              onAddAudioTrack = { viewModel.addTrack(TrackType.AUDIO) },
              onAddMarker = { viewModel.addMarkerAtPlayhead() },
              onOpenRoadmap = { showRoadmapDialog = true },
              onOpenUpdates = { showUpdateDialog = true },
            )

            BoxWithConstraints(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(1.dp),
            ) {
              val isWideStudio = maxWidth >= 600.dp
              val isNodeExpanded = state.bottomPane == BottomDockPane.EFFECTS &&
                state.activeEffectsTab == EffectsSubTab.NODES &&
                state.isNodeWorkspaceExpanded
              val monitorWeight = when {
                state.isMonitorExpanded -> 0.78f
                isWideStudio -> 0.54f
                else -> 0.56f
              }

              Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                // Upper Zone: Large Program Monitor (+ optional Inspector side panel on wide tablets)
                if (!isNodeExpanded) {
                  Row(
                    modifier = Modifier
                      .weight(monitorWeight)
                      .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                      onToggleMonitorExpanded = viewModel::toggleMonitorExpanded,
                      onSelectPreviewResolution = viewModel::setPreviewResolution,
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
                        modifier = Modifier
                          .weight(0.30f)
                          .fillMaxHeight(),
                      )
                    }
                  }
                }

                // Simplified Bottom Dock Bar: + Import FIRST + 5 clean destinations
                StudioDockStrip(
                  state = state,
                  isWideStudio = isWideStudio,
                  onImportVisualMedia = launchVisualPicker,
                  onSelectPane = viewModel::setBottomPane,
                  onToggleWideInspector = viewModel::toggleRightInspectorOnWide,
                )

                // Bottom Slot
                Box(
                  modifier = Modifier
                    .weight(if (isNodeExpanded) 1f else (1f - monitorWeight).coerceAtLeast(0.20f))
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

                    BottomDockPane.EFFECTS,
                    BottomDockPane.ANIME_LAB,
                    BottomDockPane.FX_BROWSER,
                    BottomDockPane.CC_STUDIO,
                    BottomDockPane.VELOCITY,
                    BottomDockPane.CAMERA,
                    BottomDockPane.RIPPLE,
                    BottomDockPane.NODES, -> EffectsHubPanel(
                      state = state,
                      onSelectSubTab = viewModel::setEffectsSubTab,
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
                      modifier = Modifier.fillMaxSize(),
                    )

                    BottomDockPane.MEDIA_POOL,
                    BottomDockPane.AUDIO_LIB,
                    BottomDockPane.AI_TOOLS, -> MediaBrowserPanel(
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

  if (showUpdateDialog) {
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
  onImportVisualMedia: () -> Unit,
  onSelectPane: (BottomDockPane) -> Unit,
  onToggleWideInspector: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(34.dp)
      .background(VantaColors.PanelHeader)
      .border(0.5.dp, VantaColors.HairlineBorder)
      .padding(horizontal = 6.dp)
      .horizontalScroll(rememberScrollState()),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    // Primary 1-tap Import Media CTA
    Row(
      modifier = Modifier
        .height(25.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(VantaColors.AccentBlue)
        .clickable(onClick = onImportVisualMedia)
        .padding(horizontal = 9.dp)
        .testTag("dock_import_media_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      Icon(Icons.Default.Add, contentDescription = "Import Media", tint = VantaColors.OledBlack, modifier = Modifier.size(14.dp))
      Text("Import", style = VantaMonoSmallStyle, color = VantaColors.OledBlack)
    }

    DockNavTab(
      icon = Icons.Default.ViewTimeline,
      label = "Timeline",
      active = state.bottomPane == BottomDockPane.TIMELINE,
      onClick = { onSelectPane(BottomDockPane.TIMELINE) },
      tag = "dock_pane_timeline",
    )

    DockNavTab(
      icon = Icons.Default.AutoAwesome,
      label = "Effects",
      active = state.bottomPane == BottomDockPane.EFFECTS,
      onClick = { onSelectPane(BottomDockPane.EFFECTS) },
      tag = "dock_pane_effects",
    )

    if (!isWideStudio) {
      DockNavTab(
        icon = Icons.Default.Tune,
        label = "Adjust",
        active = state.bottomPane == BottomDockPane.INSPECTOR,
        onClick = { onSelectPane(BottomDockPane.INSPECTOR) },
        tag = "dock_pane_inspector",
      )
    } else {
      DockNavTab(
        icon = Icons.Default.Tune,
        label = if (state.showRightInspectorOnWide) "Hide Side" else "Side Ctrl",
        active = state.showRightInspectorOnWide,
        onClick = onToggleWideInspector,
        tag = "dock_toggle_side_inspector",
      )
    }

    DockNavTab(
      icon = Icons.Default.FolderOpen,
      label = if (state.project.mediaPool.isEmpty()) "Media" else "Media (${state.project.mediaPool.size})",
      active = state.bottomPane == BottomDockPane.MEDIA_POOL,
      onClick = { onSelectPane(BottomDockPane.MEDIA_POOL) },
      tag = "dock_media_pool_button",
    )

    DockNavTab(
      icon = Icons.Default.MovieCreation,
      label = "Export",
      active = state.bottomPane == BottomDockPane.EXPORT,
      onClick = { onSelectPane(BottomDockPane.EXPORT) },
      tag = "dock_pane_export",
    )
  }
}

@Composable
private fun DockNavTab(
  icon: ImageVector,
  label: String,
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
) {
  Row(
    modifier = Modifier
      .height(25.dp)
      .clip(RoundedCornerShape(4.dp))
      .background(if (active) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
      .border(
        1.dp,
        if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder,
        RoundedCornerShape(4.dp),
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) VantaColors.AccentBlue else VantaColors.SilverSecondary,
      modifier = Modifier.size(13.dp),
    )
    Text(
      text = label,
      style = VantaMonoSmallStyle,
      color = if (active) VantaColors.SilverPrimary else VantaColors.SilverSecondary,
    )
  }
}
