package com.example.vanta.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineTrack
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.time.Timebase
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

private val RulerHeight = 24.dp
private val AddTextLaneHeight = 34.dp

private fun effectiveTrackHeightDp(
  track: TimelineTrack,
  primaryVideoTrackId: String?,
): Float = when {
  track.id == primaryVideoTrackId -> if (track.heightDp == 62f) 52f else track.heightDp.coerceIn(44f, 92f)
  track.type == TrackType.VIDEO -> if (track.heightDp == 54f) 38f else track.heightDp.coerceIn(32f, 84f)
  else -> if (track.heightDp == 52f || track.heightDp == 46f) 36f else track.heightDp.coerceIn(30f, 84f)
}

@Composable
fun TimelinePanel(
  state: VantaStudioUiState,
  livePlayheadFlow: StateFlow<Long>,
  onImportVisualMedia: () -> Unit,
  onSeekTicks: (Long) -> Unit,
  onSelectClip: (String, Boolean) -> Unit,
  onMoveClip: (String, String?, Long) -> Unit,
  onTrimClipIn: (String, Long) -> Unit,
  onTrimClipOut: (String, Long) -> Unit,
  onSplitAtPlayhead: () -> Unit,
  onTrimStartToPlayhead: () -> Unit = {},
  onTrimEndToPlayhead: () -> Unit = {},
  onCloseGaps: () -> Unit = {},
  onCycleSpeed: () -> Unit = {},
  onApplyLookToTrack: () -> Unit = {},
  onDeleteSelected: (Boolean) -> Unit,
  onDuplicateSelected: () -> Unit,
  onToggleGroup: () -> Unit,
  onNestSelected: () -> Unit,
  onAddMarker: () -> Unit,
  onToggleSnap: () -> Unit,
  onZoom: (Float) -> Unit,
  onSetPixelsPerSecond: (Float) -> Unit = {},
  onFitSequence: (Float) -> Unit,
  onAddTrack: (TrackType) -> Unit,
  onToggleTrackMute: (String) -> Unit,
  onToggleTrackSolo: (String) -> Unit,
  onToggleTrackLock: (String) -> Unit,
  onToggleTrackVisibility: (String) -> Unit,
  onAdjustTrackHeight: (String, Float) -> Unit,
  onToggleMultiSelect: () -> Unit = {},
  onCopyClipboard: () -> Unit = {},
  onPasteClipboard: () -> Unit = {},
  onToggleLockClip: () -> Unit = {},
  onAlignLeft: () -> Unit = {},
  onDistributeEvenly: () -> Unit = {},
  onOpenFreeze: () -> Unit = {},
  onFreezeFrame: () -> Unit = {},
  onOpenCompound: () -> Unit = {},
  onOpenBeatCut: () -> Unit = {},
  onOpenAiStudio: () -> Unit = {},
  onAddTextCue: () -> Unit = {},
  onMoveKeyframe: (String, String, Long) -> Unit = { _, _, _ -> },
  onSelectKeyframe: (String?) -> Unit = {},
  onMoveTrackLayer: (String, Int) -> Unit = { _, _ -> },
  onBringTrackToFront: (String) -> Unit = {},
  onSendTrackToBack: (String) -> Unit = {},
  onRemoveTrack: (String) -> Unit = {},
  onOpenCoverSettings: () -> Unit = {},
  onOpenTransitions: () -> Unit = {},
  onOpenInspector: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val seq = state.project.activeSequence
  val horizontalScroll = rememberScrollState()
  val verticalScroll = rememberScrollState()
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  var moreMenuOpen by remember { mutableStateOf(false) }

  val pps = state.pixelsPerSecond
  val durationSec = (Timebase.ticksToMillis(seq.durationTicks) / 1000f).coerceAtLeast(14f) + 10f
  val timelineWidthDp = (durationSec * pps).dp
  val primaryVideoTrackId = remember(seq.tracks) {
    seq.tracks.filter { it.type == TrackType.VIDEO }.minByOrNull { it.index }?.id
      ?: seq.tracks.firstOrNull { it.type == TrackType.VIDEO }?.id
  }
  val selectedClip = state.primarySelectedClip
  val hasSelection = state.selectedClipIds.isNotEmpty()
  var draggingClipTrackId by remember { mutableStateOf<String?>(null) }
  var draggingTargetTrackId by remember { mutableStateOf<String?>(null) }

  // CapCut vertical lane order: V1 main track at top -> V2 overlay -> Audio tracks (hiding unused empty a2 unless dragging)
  val visibleTracks = remember(seq.tracks, primaryVideoTrackId, draggingClipTrackId) {
    val collapsedFolders = seq.tracks.filter { it.folderCollapsed && !it.folderName.isNullOrBlank() }
      .mapNotNull { it.folderName }
      .toSet()
    val seenFolders = mutableSetOf<String>()
    val uncollapsed = seq.tracks.filter { t ->
      val folder = t.folderName
      if (folder.isNullOrBlank() || folder !in collapsedFolders) true else seenFolders.add(folder)
    }
    val videoOrdered = uncollapsed
      .filter { it.type == TrackType.VIDEO }
      .sortedBy { it.index }
    val audioOrdered = uncollapsed
      .filter { it.type == TrackType.AUDIO }
      .sortedBy { it.index }
      .filter { it.id != "a2" || it.clips.isNotEmpty() || draggingClipTrackId != null }
    videoOrdered + audioOrdered
  }

  Column(
    modifier = modifier.background(VantaColors.AppBackground),
  ) {
    val showContextualToolbar = hasSelection || state.pro.multiSelectMode || state.difficultyMode == com.example.vanta.core.model.StudioDifficultyMode.ADVANCED
    if (showContextualToolbar) {
      HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)

      // Contextual Action Row scaled by Workspace Mode (Easy / Normal / Advanced)
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxWidth()
          .height(38.dp)
          .background(VantaColors.PanelSurface)
          .padding(horizontal = 8.dp),
      ) {
        val availableLaneWidth = maxWidth.value.coerceAtLeast(140f)
        val isNormalOrHigher = state.difficultyMode != com.example.vanta.core.model.StudioDifficultyMode.EASY
        val isAdvanced = state.difficultyMode == com.example.vanta.core.model.StudioDifficultyMode.ADVANCED
        Row(
          modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(rememberScrollState()),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (isNormalOrHigher) {
            TimelineToolPill(
              icon = Icons.Default.CheckBox,
              label = if (state.pro.multiSelectMode) "Multi (${state.selectedClipIds.size})" else "Multi",
              tag = "timeline_multi_select_button",
              active = state.pro.multiSelectMode,
              onClick = onToggleMultiSelect,
            )
          }
          TimelineToolPill(
            icon = Icons.Default.ContentCut,
            label = "Split",
            tag = "timeline_split_button",
            onClick = onSplitAtPlayhead,
          )
          if (hasSelection) {
            TimelineToolPill(
              icon = Icons.Default.Layers,
              label = "Layers",
              tag = "timeline_inspector_pill",
              onClick = onOpenInspector,
            )
          }
          if (isAdvanced) {
            TimelineToolPill(
              icon = Icons.Default.AcUnit,
              label = "Freeze",
              tag = "timeline_freeze_button",
              enabled = hasSelection,
              onClick = onFreezeFrame,
            )
            TimelineToolPill(
              icon = Icons.Default.GraphicEq,
              label = "Beat Cut",
              tag = "timeline_beat_cut_button",
              onClick = onOpenBeatCut,
            )
          }
          if (selectedClip?.nestedSequenceId != null) {
            TimelineToolPill(
              icon = Icons.Default.Layers,
              label = "Open Comp",
              tag = "timeline_open_compound_button",
              active = true,
              onClick = onOpenCompound,
            )
          }
          if (isNormalOrHigher) {
            TimelineToolPill(
              icon = if (selectedClip?.isLocked == true) Icons.Default.Lock else Icons.Default.LockOpen,
              label = if (selectedClip?.isLocked == true) "Unlock" else "Lock",
              tag = "timeline_lock_clip_button",
              enabled = hasSelection,
              active = selectedClip?.isLocked == true,
              onClick = onToggleLockClip,
            )
          }
          TimelineToolPill(
            icon = Icons.Default.FirstPage,
            label = "Trim ◀",
            tag = "timeline_trim_start_button",
            enabled = hasSelection,
            onClick = onTrimStartToPlayhead,
          )
          TimelineToolPill(
            icon = Icons.AutoMirrored.Filled.LastPage,
            label = "Trim ▶",
            tag = "timeline_trim_end_button",
            enabled = hasSelection,
            onClick = onTrimEndToPlayhead,
          )
          if (isNormalOrHigher) {
            TimelineToolPill(
              icon = Icons.Default.Compress,
              label = "Close Gaps",
              tag = "timeline_close_gaps_button",
              onClick = onCloseGaps,
            )
          }
          TimelineToolPill(
            icon = Icons.Default.Speed,
            label = selectedClip?.let { "%.1fx".format(it.speed) } ?: "Speed",
            tag = "timeline_cycle_speed_button",
            enabled = hasSelection,
            active = selectedClip != null && selectedClip.speed != 1.0f,
            onClick = onCycleSpeed,
          )
          if (isAdvanced) {
            TimelineToolPill(
              icon = Icons.Default.AutoFixHigh,
              label = "Sync Look",
              tag = "timeline_sync_look_button",
              enabled = hasSelection,
              onClick = onApplyLookToTrack,
            )
          }
          if (isNormalOrHigher) {
            TimelineToolPill(
              icon = Icons.Default.ContentCopy,
              label = "Copy",
              tag = "timeline_duplicate_button",
              enabled = hasSelection,
              onClick = onDuplicateSelected,
            )
            if (state.pro.clipboard != null) {
              TimelineToolPill(
                icon = Icons.Default.ContentPaste,
                label = "Paste",
                tag = "timeline_paste_button",
                active = true,
                onClick = onPasteClipboard,
              )
            }
          }
          if (isAdvanced && state.selectedClipIds.size >= 2) {
            TimelineToolPill(
              icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
              label = "Align",
              tag = "timeline_align_button",
              onClick = onAlignLeft,
            )
          }
          if (isAdvanced && state.selectedClipIds.size >= 3) {
            TimelineToolPill(
              icon = Icons.AutoMirrored.Filled.FormatAlignLeft,
              label = "Distrib",
              tag = "timeline_distribute_button",
              onClick = onDistributeEvenly,
            )
          }
          TimelineToolPill(
            icon = Icons.Default.Delete,
            label = "Delete",
            tag = "timeline_delete_button",
            enabled = hasSelection,
            onClick = { onDeleteSelected(false) },
          )
          TimelineToolPill(
            icon = Icons.Default.Anchor,
            label = "Snap",
            tag = "timeline_snap_button",
            active = state.snapEnabled,
            onClick = onToggleSnap,
          )
          TimelineToolPill(
            icon = Icons.Default.FitScreen,
            label = "Fit",
            tag = "timeline_zoom_fit",
            onClick = { onFitSequence(availableLaneWidth) },
          )

          Box {
            TimelineToolPill(
              icon = Icons.Default.MoreHoriz,
              label = "More",
              tag = "timeline_more_button",
              onClick = { moreMenuOpen = true },
            )
            DropdownMenu(
              expanded = moreMenuOpen,
              onDismissRequest = { moreMenuOpen = false },
              modifier = Modifier
                .background(VantaColors.PanelHeader)
                .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
            ) {
              DropdownMenuItem(
                text = {
                  Text(
                    "Ripple Delete",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.selectedClipIds.isNotEmpty()) VantaColors.SilverPrimary else VantaColors.SilverMuted,
                  )
                },
                enabled = state.selectedClipIds.isNotEmpty(),
                onClick = { moreMenuOpen = false; onDeleteSelected(true) },
              )
              DropdownMenuItem(
                text = { Text("Zoom In", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { moreMenuOpen = false; onZoom(1.33f) },
              )
              DropdownMenuItem(
                text = { Text("Zoom Out", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { moreMenuOpen = false; onZoom(0.75f) },
              )
              HorizontalDivider(color = VantaColors.HairlineBorder)
              DropdownMenuItem(
                text = { Text("+ Video Track", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { moreMenuOpen = false; onAddTrack(TrackType.VIDEO) },
              )
              DropdownMenuItem(
                text = { Text("+ Audio Track", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { moreMenuOpen = false; onAddTrack(TrackType.AUDIO) },
              )
              DropdownMenuItem(
                text = { Text("+ Marker at Playhead", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { moreMenuOpen = false; onAddMarker() },
              )
              HorizontalDivider(color = VantaColors.HairlineBorder)
              DropdownMenuItem(
                text = {
                  Text(
                    "Group / Ungroup",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.selectedClipIds.size >= 2) VantaColors.SilverPrimary else VantaColors.SilverMuted,
                  )
                },
                enabled = state.selectedClipIds.size >= 2,
                onClick = { moreMenuOpen = false; onToggleGroup() },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    "Copy Selection to Clipboard",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.selectedClipIds.isNotEmpty()) VantaColors.SilverPrimary else VantaColors.SilverMuted,
                  )
                },
                enabled = state.selectedClipIds.isNotEmpty(),
                onClick = { moreMenuOpen = false; onCopyClipboard() },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    "Nest Selected",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.selectedClipIds.isNotEmpty()) VantaColors.SilverPrimary else VantaColors.SilverMuted,
                  )
                },
                enabled = state.selectedClipIds.isNotEmpty(),
                onClick = { moreMenuOpen = false; onNestSelected() },
              )
            }
          }
        }
      }
    }

    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)

    // Edge-to-Edge Scrollable Ruler & Tracks (no heavy 48dp left sidebar column)
    val latestPps by rememberUpdatedState(pps)
    val latestSeqDuration by rememberUpdatedState(seq.durationTicks.coerceAtLeast(1L))
    val latestIsPlaying by rememberUpdatedState(state.isPlaying)
    val liveTick by livePlayheadFlow.collectAsStateWithLifecycle()
    var pendingZoomScrollPx by remember { mutableStateOf<Int?>(null) }
    var isPinchZooming by remember { mutableStateOf(false) }
    var gesturePps by remember { mutableFloatStateOf(pps) }
    var draggingSnapLineTicks by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(pps) {
      if (!isPinchZooming) {
        gesturePps = pps
      }
    }

    LaunchedEffect(pps, pendingZoomScrollPx) {
      val target = pendingZoomScrollPx ?: return@LaunchedEffect
      pendingZoomScrollPx = null
      horizontalScroll.scrollTo(target.coerceIn(0, horizontalScroll.maxValue))
    }

    // Swipe timeline -> update playhead ticks live
    LaunchedEffect(horizontalScroll, pps) {
      snapshotFlow { horizontalScroll.value to horizontalScroll.isScrollInProgress }
        .collect { (scrollPx, scrolling) ->
          if (scrolling && !latestIsPlaying && !isPinchZooming) {
            val sec = (scrollPx.toDouble() / density.density) / pps.coerceAtLeast(1f)
            val seekTick = Timebase.secondsToTicks(sec.coerceAtLeast(0.0))
              .coerceIn(0L, latestSeqDuration)
            if (abs(seekTick - livePlayheadFlow.value) > 400L) {
              onSeekTicks(seekTick)
            }
          }
        }
    }

    // Playback or programmatic seek -> keep playhead aligned under centered white needle
    LaunchedEffect(liveTick, pps, state.isPlaying) {
      if (!horizontalScroll.isScrollInProgress && !isPinchZooming && pendingZoomScrollPx == null) {
        val targetPx = ((Timebase.ticksToMillis(liveTick) / 1000f) * pps * density.density)
          .roundToInt()
          .coerceIn(0, horizontalScroll.maxValue)
        if (abs(horizontalScroll.value - targetPx) >= 2) {
          horizontalScroll.scrollTo(targetPx)
        }
      }
    }

    BoxWithConstraints(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(VantaColors.AppBackground),
    ) {
      val halfViewportDp = (maxWidth / 2f).coerceAtLeast(120.dp)
      val coverThumbAsset = remember(seq.tracks, state.project.mediaPool, primaryVideoTrackId) {
        val v1FirstClip = seq.tracks.firstOrNull { it.id == primaryVideoTrackId }?.clips?.minByOrNull { it.timelineStartTicks }
        val clipAsset = v1FirstClip?.let { c -> state.project.mediaPool.firstOrNull { it.id == c.mediaAssetId } }
        clipAsset ?: state.project.mediaPool.firstOrNull { it.type != MediaType.AUDIO && !it.thumbnailPath.isNullOrBlank() }
      }
      val v1HeightDp = visibleTracks.firstOrNull { it.id == primaryVideoTrackId }
        ?.let { effectiveTrackHeightDp(it, primaryVideoTrackId) } ?: 52f

      Box(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(Unit) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              var isMultiTouch = false
              var activeAnchorSec = 0f
              var localPps = latestPps
              do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                  if (!isMultiTouch) {
                    isMultiTouch = true
                    isPinchZooming = true
                    localPps = latestPps
                    gesturePps = localPps
                    val curPxPerSec = (localPps * density.density).coerceAtLeast(1f)
                    activeAnchorSec = (horizontalScroll.value.toFloat() / curPxPerSec).coerceAtLeast(0f)
                  }
                  val zoom = event.calculateZoom()
                  val pan = event.calculatePan()
                  event.changes.forEach { it.consume() }

                  val nextPps = (localPps * zoom).coerceIn(14f, 380f)
                  val newPxPerSec = (nextPps * density.density).coerceAtLeast(1f)
                  if (abs(pan.x) > 0.2f) {
                    activeAnchorSec = (activeAnchorSec - pan.x / newPxPerSec).coerceAtLeast(0f)
                    val panTick = Timebase.secondsToTicks(activeAnchorSec.toDouble())
                      .coerceIn(0L, latestSeqDuration)
                    onSeekTicks(panTick)
                  }
                  if (abs(zoom - 1f) > 0.002f || abs(pan.x) > 0.2f) {
                    localPps = nextPps
                    gesturePps = nextPps
                    pendingZoomScrollPx = (activeAnchorSec * newPxPerSec).roundToInt().coerceAtLeast(0)
                    onSetPixelsPerSecond(nextPps)
                  }
                  if (abs(pan.y) > 0.2f) {
                    verticalScroll.dispatchRawDelta(-pan.y)
                  }
                } else if (isMultiTouch) {
                  event.changes.forEach { it.consume() }
                }
              } while (event.changes.any { it.pressed })
              isPinchZooming = false
            }
          }
          .horizontalScroll(horizontalScroll)
          .clipToBounds(),
      ) {
        val majorStepSec = when {
          pps >= 160f -> 1
          pps >= 70f -> 2
          pps >= 35f -> 5
          else -> 10
        }
        val totalSec = durationSec.toInt()
        val measuredLabels = remember(totalSec, majorStepSec) {
          buildList {
            for (s in 0..totalSec step majorStepSec) {
              val mm = s / 60
              val ss = s % 60
              val label = "%02d:%02d".format(mm, ss)
              add(
                s to textMeasurer.measure(
                  text = label,
                  style = VantaMonoSmallStyle.copy(color = VantaColors.SilverMuted),
                ),
              )
            }
          }
        }

        Row(modifier = Modifier.fillMaxHeight()) {
          // Leading spacer places 00:00 directly under centered white needle at scroll=0,
          // and houses CapCut's Cover thumbnail card right before clip 1.
          Box(
            modifier = Modifier
              .width(halfViewportDp)
              .fillMaxHeight(),
          ) {
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = RulerHeight + 3.dp, end = 6.dp)
                .size(width = 44.dp, height = (v1HeightDp - 6f).dp)
                .clip(RoundedCornerShape(6.dp))
                .background(VantaColors.PanelHeader)
                .border(0.6.dp, VantaColors.HairlineBorder, RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenCoverSettings)
                .testTag("timeline_cover_button"),
              contentAlignment = Alignment.Center,
            ) {
              val thumbPath = coverThumbAsset?.thumbnailPath
              if (!thumbPath.isNullOrBlank() && File(thumbPath).exists()) {
                AsyncImage(
                  model = File(thumbPath),
                  contentDescription = "Edit Cover",
                  contentScale = ContentScale.Crop,
                  alpha = 0.55f,
                  modifier = Modifier.fillMaxSize(),
                )
              }
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Icon(
                  imageVector = Icons.Default.Edit,
                  contentDescription = "Cover",
                  tint = Color.White,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "Cover",
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                  color = Color.White,
                )
              }
            }
          }

          Box(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
            Column(modifier = Modifier.fillMaxSize()) {
              // Clean MM:SS Ruler (tapping or dragging seeks centered needle cleanly)
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(RulerHeight)
                  .background(VantaColors.AppBackground)
                  .pointerInput(pps) {
                    detectTapGestures { offset ->
                      val sec = (offset.x / density.density) / pps
                      onSeekTicks(Timebase.secondsToTicks(sec.toDouble().coerceAtLeast(0.0)))
                    }
                  }
                  .pointerInput(pps) {
                    detectDragGestures { change, _ ->
                      change.consume()
                      val sec = (change.position.x / density.density) / pps
                      onSeekTicks(Timebase.secondsToTicks(sec.toDouble().coerceAtLeast(0.0)))
                    }
                  }
                  .testTag("timeline_ruler"),
              ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val pxPerSec = pps * density.density
                  measuredLabels.forEach { (s, layoutResult) ->
                    val x = s * pxPerSec
                    drawCircle(
                      color = VantaColors.SilverMuted.copy(alpha = 0.5f),
                      radius = 1.4.dp.toPx(),
                      center = Offset(x, size.height / 2f),
                    )
                    if (x < size.width - 28f) {
                      drawText(
                        textLayoutResult = layoutResult,
                        topLeft = Offset(x + 4.dp.toPx(), 4.dp.toPx()),
                      )
                    }
                  }

                  seq.beatGrid.events.forEach { beat ->
                    val bx = (Timebase.ticksToMillis(beat.tick) / 1000f) * pxPerSec
                    drawLine(
                      color = if (beat.isDownbeat) VantaColors.CyanAccent.copy(alpha = 0.72f) else VantaColors.AudioClipBorder.copy(alpha = 0.4f),
                      start = Offset(bx, size.height - (if (beat.isDownbeat) 7.dp.toPx() else 4.dp.toPx())),
                      end = Offset(bx, size.height),
                      strokeWidth = if (beat.isDownbeat) 1.6f else 1.1f,
                    )
                  }
                  state.pro.beatSuggestions.forEach { sug ->
                    val sx = (Timebase.ticksToMillis(sug.tick) / 1000f) * pxPerSec
                    val sugColor = when (sug.type) {
                      com.example.vanta.core.model.BeatSuggestionType.CUT -> VantaColors.PlayheadNeedle
                      com.example.vanta.core.model.BeatSuggestionType.TRANSITION -> VantaColors.CyanAccent
                      com.example.vanta.core.model.BeatSuggestionType.ZOOM -> VantaColors.SavedGreen
                      com.example.vanta.core.model.BeatSuggestionType.FLASH -> VantaColors.KeyframeDiamond
                      com.example.vanta.core.model.BeatSuggestionType.SPEED -> VantaColors.AudioClipBorder
                    }.copy(alpha = if (sug.isAccepted) 0.95f else 0.55f)
                    drawCircle(
                      color = sugColor,
                      radius = 2.2.dp.toPx(),
                      center = Offset(sx, 4.dp.toPx()),
                    )
                  }
                  seq.markers.forEach { marker ->
                    val mx = (Timebase.ticksToMillis(marker.tick) / 1000f) * pxPerSec
                    drawCircle(
                      color = VantaColors.MarkerAmber,
                      radius = 3.2.dp.toPx(),
                      center = Offset(mx, size.height - 4.dp.toPx()),
                    )
                  }
                }
              }

              // Track Lanes Stack + "+ Add text" Cue Row
              Column(
                modifier = Modifier
                  .fillMaxSize()
                  .verticalScroll(verticalScroll),
              ) {
                visibleTracks.forEachIndexed { trackIdx, track ->
                  val isPrimaryTrack = track.id == primaryVideoTrackId
                  val displayHeightDp = effectiveTrackHeightDp(track, primaryVideoTrackId)
                  val trackHeight = displayHeightDp.dp
                  val isDropTarget = draggingTargetTrackId == track.id
                  val laneBg by animateColorAsState(
                    targetValue = when {
                      isDropTarget -> VantaColors.AccentBlueMuted.copy(alpha = 0.34f)
                      isPrimaryTrack -> VantaColors.AppBackground
                      track.type == TrackType.VIDEO -> VantaColors.TextLaneSurface
                      else -> VantaColors.AudioLaneCanvas
                    },
                    animationSpec = tween(140),
                    label = "track_lane_bg",
                  )
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(trackHeight)
                      .padding(vertical = if (isPrimaryTrack) 0.dp else 1.5.dp)
                      .zIndex(if (draggingClipTrackId == track.id) 15f else 0f)
                      .background(laneBg)
                      .then(
                        if (isDropTarget) {
                          Modifier.border(1.dp, VantaColors.CyanAccent.copy(alpha = 0.65f))
                        } else {
                          Modifier
                        },
                      )
                      .pointerInput(pps) {
                        detectTapGestures { offset ->
                          val sec = (offset.x / density.density) / pps
                          onSeekTicks(Timebase.secondsToTicks(sec.toDouble().coerceAtLeast(0.0)))
                        }
                      },
                  ) {
                    val sortedClips = remember(track.clips) { track.clips.sortedBy { it.timelineStartTicks } }
                    sortedClips.forEach { clip ->
                      val asset = state.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
                      val isSelected = clip.id in state.selectedClipIds
                      TimelineClipView(
                        clip = clip,
                        track = track,
                        isPrimaryVideoTrack = isPrimaryTrack,
                        trackDisplayHeightDp = displayHeightDp,
                        trackIndex = trackIdx,
                        allTracks = visibleTracks,
                        primaryVideoTrackId = primaryVideoTrackId,
                        asset = asset,
                        pps = pps,
                        isSelected = isSelected,
                        selectedKeyframeId = state.selectedKeyframeId,
                        onTap = { onSelectClip(clip.id, false) },
                        onLongPress = { onSelectClip(clip.id, true) },
                        onDragTargetChanged = { active, targetId, snapTick ->
                          draggingClipTrackId = if (active) track.id else null
                          draggingTargetTrackId = if (active) targetId else null
                          draggingSnapLineTicks = if (active) snapTick else null
                        },
                        onMove = { targetTrackId, newStartTicks ->
                          draggingClipTrackId = null
                          draggingTargetTrackId = null
                          draggingSnapLineTicks = null
                          onMoveClip(clip.id, targetTrackId, newStartTicks)
                        },
                        onTrimIn = { newStartTicks -> onTrimClipIn(clip.id, newStartTicks) },
                        onTrimOut = { newEndTicks -> onTrimClipOut(clip.id, newEndTicks) },
                        onSelectKeyframe = { kfId, absTick ->
                          onSelectKeyframe(kfId)
                          onSeekTicks(absTick)
                        },
                        onMoveKeyframe = { kfId, newRelTick -> onMoveKeyframe(clip.id, kfId, newRelTick) },
                      )
                    }

                    // White [▶|] Cut / Transition Square Badges Between Adjacent Clips on V1 (Screenshots 1 & 2)
                    if (isPrimaryTrack && sortedClips.size >= 2) {
                      val gapSnapMax = Timebase.secondsToTicks(0.30)
                      for (i in 0 until sortedClips.lastIndex) {
                        val prevClip = sortedClips[i]
                        val nextClip = sortedClips[i + 1]
                        val gap = abs(nextClip.timelineStartTicks - prevClip.timelineEndTicks)
                        if (gap <= gapSnapMax) {
                          val cutSec = Timebase.ticksToMillis(nextClip.timelineStartTicks) / 1000f
                          val cutXPx = with(density) { (cutSec * pps).dp.toPx() }
                          val badgeHalfPx = with(density) { 11.dp.toPx() }
                          Box(
                            modifier = Modifier
                              .offset { IntOffset((cutXPx - badgeHalfPx).roundToInt(), 0) }
                              .align(Alignment.CenterStart)
                              .zIndex(12f)
                              .size(22.dp)
                              .clip(RoundedCornerShape(5.dp))
                              .background(Color.White)
                              .border(1.dp, Color.Black.copy(alpha = 0.22f), RoundedCornerShape(5.dp))
                              .clickable {
                                onSelectClip(nextClip.id, false)
                                onOpenTransitions()
                              }
                              .testTag("timeline_cut_transition_${nextClip.id}"),
                            contentAlignment = Alignment.Center,
                          ) {
                            Canvas(modifier = Modifier.size(11.dp)) {
                              val tri = Path().apply {
                                moveTo(1.dp.toPx(), 1.5.dp.toPx())
                                lineTo(size.width * 0.58f, size.height / 2f)
                                lineTo(1.dp.toPx(), size.height - 1.5.dp.toPx())
                                close()
                              }
                              drawPath(tri, color = Color(0xFF16181D))
                              drawLine(
                                color = Color(0xFF16181D),
                                start = Offset(size.width * 0.78f, 1.5.dp.toPx()),
                                end = Offset(size.width * 0.78f, size.height - 1.5.dp.toPx()),
                                strokeWidth = 1.8.dp.toPx(),
                              )
                            }
                          }
                        }
                      }
                    }

                    // Clean White Rounded "+" Add Clip Card at right end of V1 (Screenshots 1 & 2)
                    if (isPrimaryTrack) {
                      val lastEndTicks = track.clips.maxOfOrNull { it.timelineEndTicks } ?: 0L
                      val addOffsetDp = ((Timebase.ticksToMillis(lastEndTicks) / 1000f) * pps) + 6f
                      val addOffsetPx = with(density) { addOffsetDp.dp.toPx() }
                      Box(
                        modifier = Modifier
                          .offset { IntOffset(addOffsetPx.roundToInt(), 0) }
                          .align(Alignment.CenterStart)
                          .height((displayHeightDp - 12f).coerceAtLeast(30f).dp)
                          .clip(RoundedCornerShape(6.dp))
                          .background(Color.White)
                          .clickable(onClick = onImportVisualMedia)
                          .padding(horizontal = if (track.clips.isEmpty()) 14.dp else 8.dp)
                          .testTag("timeline_inline_add_button"),
                        contentAlignment = Alignment.Center,
                      ) {
                        Row(
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add clip to timeline",
                            tint = Color(0xFF14161A),
                            modifier = Modifier.size(18.dp),
                          )
                          if (track.clips.isEmpty()) {
                            Text(
                              text = "Add clip",
                              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                              color = Color(0xFF14161A),
                            )
                          }
                        }
                      }
                    }
                  }
                }

                // Subtle "+ Add text" Cue Lane beneath tracks (Screenshots 1 & 2)
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(AddTextLaneHeight)
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(VantaColors.TextLaneSurface)
                    .clickable(onClick = onAddTextCue)
                    .padding(horizontal = 10.dp)
                    .testTag("timeline_add_text_lane"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(14.dp))
                  Text(
                    text = "Add text",
                    style = MaterialTheme.typography.labelSmall,
                    color = VantaColors.SilverMuted,
                  )
                }
              }
            }

            draggingSnapLineTicks?.let { snapTick ->
              Canvas(modifier = Modifier.fillMaxHeight().width(timelineWidthDp)) {
                val sx = ((Timebase.ticksToMillis(snapTick) / 1000f) * pps).dp.toPx()
                drawLine(
                  color = VantaColors.CyanAccent,
                  start = Offset(sx, 0f),
                  end = Offset(sx, size.height),
                  strokeWidth = 2.dp.toPx(),
                )
              }
            }
          }

          // Trailing spacer allows scrubbing all the way to the end under center needle
          Spacer(modifier = Modifier.width(halfViewportDp).fillMaxHeight())
        }
      }

      // Floating Compact Left-Margin Track Menu Icons (V2 Overlay, A1 Audio, T Text) — non-intrusive like CapCut
      Column(
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(top = RulerHeight, start = 8.dp)
          .verticalScroll(verticalScroll),
      ) {
        visibleTracks.forEach { track ->
          val displayHeightDp = effectiveTrackHeightDp(track, primaryVideoTrackId)
          if (track.id == primaryVideoTrackId) {
            Spacer(modifier = Modifier.height(displayHeightDp.dp))
          } else {
            val canRemove = seq.tracks.count { it.type == track.type } > 1
            Box(
              modifier = Modifier.height(displayHeightDp.dp),
              contentAlignment = Alignment.CenterStart,
            ) {
              FloatingTrackGutterIcon(
                track = track,
                canRemove = canRemove,
                onToggleMute = { onToggleTrackMute(track.id) },
                onToggleVisible = { onToggleTrackVisibility(track.id) },
                onMoveLayer = { delta -> onMoveTrackLayer(track.id, delta) },
                onBringFront = { onBringTrackToFront(track.id) },
                onSendBack = { onSendTrackToBack(track.id) },
                onRemove = { onRemoveTrack(track.id) },
              )
            }
          }
        }
        Box(
          modifier = Modifier
            .height(AddTextLaneHeight)
            .padding(top = 4.dp),
          contentAlignment = Alignment.CenterStart,
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(RoundedCornerShape(7.dp))
              .background(VantaColors.PanelHeader.copy(alpha = 0.92f))
              .border(0.6.dp, VantaColors.HairlineBorder, RoundedCornerShape(7.dp))
              .clickable(onClick = onAddTextCue),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Default.Title,
              contentDescription = "Text Track",
              tint = VantaColors.SilverMuted,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }

      // Fixed Top-Left Ruler Timecode Overlay with Smooth Opaque Fade (prevents 00:00 bleed behind 00:06 / 00:20)
      Box(
        modifier = Modifier
          .align(Alignment.TopStart)
          .width(114.dp)
          .height(RulerHeight)
          .background(
            Brush.horizontalGradient(
              0.0f to VantaColors.AppBackground,
              0.76f to VantaColors.AppBackground,
              1.0f to Color.Transparent,
            ),
          )
          .padding(start = 10.dp),
        contentAlignment = Alignment.CenterStart,
      ) {
        Text(
          text = "${Timebase.formatCompactDuration(liveTick)} / ${Timebase.formatCompactDuration(seq.durationTicks)}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverPrimary,
        )
      }

      // Fixed Center Vertical White Playhead Needle (Screenshots 1 & 2)
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = RulerHeight - 2.dp)
          .width(2.5.dp)
          .fillMaxHeight()
          .background(Color.White)
          .testTag("timeline_center_playhead"),
      )

      // Glossy Circular Cyan-Orb AI Studio Button at Bottom-Left (Screenshots 1 & 2)
      Box(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 6.dp, bottom = 24.dp)
          .size(38.dp)
          .clip(CircleShape)
          .background(
            Brush.radialGradient(
              colors = listOf(VantaColors.PanelHeader.copy(alpha = 0.98f), VantaColors.DeepInk.copy(alpha = 0.94f)),
            ),
          )
          .border(1.2.dp, VantaColors.CyanAccent.copy(alpha = 0.72f), CircleShape)
          .clickable(onClick = onOpenAiStudio)
          .testTag("timeline_ai_orb_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.AutoAwesome,
          contentDescription = "Open AI Studio",
          tint = VantaColors.CyanAccent,
          modifier = Modifier.size(18.dp),
        )
      }

      if (isPinchZooming) {
        Text(
          text = "${(pps / 84f * 100f).roundToInt()}%",
          style = VantaMonoSmallStyle,
          color = VantaColors.CyanAccent,
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = RulerHeight + 6.dp, end = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.PanelSurface.copy(alpha = 0.94f))
            .border(1.dp, VantaColors.CyanAccent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
  }
}

@Composable
private fun FloatingTrackGutterIcon(
  track: TimelineTrack,
  canRemove: Boolean,
  onToggleMute: () -> Unit,
  onToggleVisible: () -> Unit,
  onMoveLayer: (Int) -> Unit,
  onBringFront: () -> Unit,
  onSendBack: () -> Unit,
  onRemove: () -> Unit,
) {
  var menuOpen by remember { mutableStateOf(false) }
  val isHiddenOrMuted = if (track.type == TrackType.VIDEO) !track.isVisible else track.isMuted
  Box {
    Box(
      modifier = Modifier
        .size(28.dp)
        .clip(RoundedCornerShape(7.dp))
        .background(
          if (isHiddenOrMuted) VantaColors.WarningRed.copy(alpha = 0.2f) else VantaColors.PanelHeader.copy(alpha = 0.92f),
        )
        .border(
          0.6.dp,
          if (isHiddenOrMuted) VantaColors.WarningRed.copy(alpha = 0.6f) else VantaColors.HairlineBorder,
          RoundedCornerShape(7.dp),
        )
        .clickable { menuOpen = true }
        .testTag("track_header_menu_${track.id}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = when {
          track.type == TrackType.VIDEO && !track.isVisible -> Icons.Default.VisibilityOff
          track.type == TrackType.VIDEO -> Icons.Default.FilterNone
          track.isMuted -> Icons.AutoMirrored.Filled.VolumeOff
          else -> Icons.Default.MusicNote
        },
        contentDescription = "${track.name} Track Options",
        tint = if (isHiddenOrMuted) VantaColors.WarningRed else VantaColors.SilverMuted,
        modifier = Modifier.size(14.dp),
      )
    }

    DropdownMenu(
      expanded = menuOpen,
      onDismissRequest = { menuOpen = false },
      modifier = Modifier
        .background(VantaColors.PanelHeader)
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
    ) {
      if (track.type == TrackType.VIDEO) {
        DropdownMenuItem(
          text = {
            Text(
              if (track.isVisible) "Hide ${track.name}" else "Show ${track.name}",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverPrimary,
            )
          },
          onClick = { menuOpen = false; onToggleVisible() },
        )
      } else {
        DropdownMenuItem(
          text = {
            Text(
              if (track.isMuted) "Unmute ${track.name}" else "Mute ${track.name}",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverPrimary,
            )
          },
          onClick = { menuOpen = false; onToggleMute() },
        )
      }
      HorizontalDivider(color = VantaColors.HairlineBorder)
      DropdownMenuItem(
        text = { Text("Move Up", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
        onClick = { menuOpen = false; onMoveLayer(1) },
      )
      DropdownMenuItem(
        text = { Text("Move Down", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
        onClick = { menuOpen = false; onMoveLayer(-1) },
      )
      DropdownMenuItem(
        text = { Text("Bring to Front", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
        onClick = { menuOpen = false; onBringFront() },
      )
      DropdownMenuItem(
        text = { Text("Send to Back", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
        onClick = { menuOpen = false; onSendBack() },
      )
      if (canRemove) {
        HorizontalDivider(color = VantaColors.HairlineBorder)
        DropdownMenuItem(
          text = { Text("Remove Track", style = MaterialTheme.typography.bodySmall, color = VantaColors.WarningRed) },
          onClick = { menuOpen = false; onRemove() },
        )
      }
    }
  }
}

@Composable
private fun TimelineClipView(
  clip: TimelineClip,
  track: TimelineTrack,
  isPrimaryVideoTrack: Boolean,
  trackDisplayHeightDp: Float,
  trackIndex: Int,
  allTracks: List<TimelineTrack>,
  primaryVideoTrackId: String?,
  asset: MediaAsset?,
  pps: Float,
  isSelected: Boolean,
  selectedKeyframeId: String?,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
  onDragTargetChanged: (Boolean, String?, Long?) -> Unit,
  onMove: (String?, Long) -> Unit,
  onTrimIn: (Long) -> Unit,
  onTrimOut: (Long) -> Unit,
  onSelectKeyframe: (String, Long) -> Unit,
  onMoveKeyframe: (String, Long) -> Unit,
) {
  val density = LocalDensity.current
  val haptics = LocalHapticFeedback.current
  val startSec = Timebase.ticksToMillis(clip.timelineStartTicks) / 1000f
  val durSec = Timebase.ticksToMillis(clip.timelineDurationTicks) / 1000f
  val baseXDp = startSec * pps
  val widthDp = (durSec * pps).coerceAtLeast(30f)

  var dragOffsetXpx by remember(clip.id, clip.timelineStartTicks) { mutableFloatStateOf(0f) }
  var dragOffsetYpx by remember(clip.id, track.id) { mutableFloatStateOf(0f) }
  var trimInDragPx by remember(clip.id, clip.timelineStartTicks) { mutableFloatStateOf(0f) }
  var trimOutDragPx by remember(clip.id, clip.timelineEndTicks) { mutableFloatStateOf(0f) }
  var isDragging by remember(clip.id) { mutableStateOf(false) }

  val isAudio = clip.trackType == TrackType.AUDIO
  val isVideo = clip.trackType == TrackType.VIDEO
  val fillColor = when {
    isAudio -> VantaColors.AudioWaveCyan
    asset?.type == MediaType.IMAGE -> VantaColors.ImageClipFill
    else -> VantaColors.VideoClipFill
  }
  val animBorderColor by animateColorAsState(
    targetValue = when {
      isDragging -> VantaColors.CyanAccent
      isSelected -> Color.White
      isAudio -> VantaColors.AudioClipBorder.copy(alpha = 0.55f)
      else -> Color.Transparent
    },
    animationSpec = tween(150),
    label = "clip_border_color",
  )
  val animScale by animateFloatAsState(
    targetValue = if (isDragging) 1.04f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "clip_drag_scale",
  )

  val baseXPx = with(density) { baseXDp.dp.toPx() }
  val rawWidthPx = with(density) { widthDp.dp.toPx() }
  val minWidthPx = with(density) { 26.dp.toPx() }
  val clampedInDrag = trimInDragPx.coerceIn(-baseXPx, (rawWidthPx - minWidthPx).coerceAtLeast(0f))
  val clampedOutDrag = trimOutDragPx.coerceAtLeast(-(rawWidthPx - minWidthPx).coerceAtLeast(0f))
  val visualWidthDp = ((rawWidthPx - clampedInDrag + clampedOutDrag).coerceAtLeast(minWidthPx) / density.density).dp
  val clipHeightDp = (trackDisplayHeightDp - if (isPrimaryVideoTrack) 4f else 5f).coerceAtLeast(24f)
  val shape = RoundedCornerShape(if (isSelected) 7.dp else if (isAudio) 6.dp else 4.dp)

  fun computeTargetTrack(): TimelineTrack {
    val dPx = density.density
    var accumY = 0f
    var currentCenterY = 0f
    val trackCenters = allTracks.map { t ->
      val h = effectiveTrackHeightDp(t, primaryVideoTrackId) * dPx
      val center = accumY + h / 2f
      if (t.id == track.id) currentCenterY = center
      accumY += h
      t to center
    }
    val movedCenterY = currentCenterY + dragOffsetYpx
    return trackCenters
      .filter { (t, _) -> t.type == clip.trackType && !t.isLocked }
      .minByOrNull { (_, center) -> abs(center - movedCenterY) }
      ?.first ?: track
  }

  fun computeDraggedStartTicks(): Long {
    val deltaSec = (dragOffsetXpx / density.density) / pps
    return (clip.timelineStartTicks + Timebase.secondsToTicks(deltaSec.toDouble())).coerceAtLeast(0L)
  }

  fun finishDrag() {
    val targetTrack = computeTargetTrack()
    val newStart = computeDraggedStartTicks()
    isDragging = false
    dragOffsetXpx = 0f
    dragOffsetYpx = 0f
    onMove(targetTrack.id, newStart)
  }

  fun cancelDrag() {
    isDragging = false
    dragOffsetXpx = 0f
    dragOffsetYpx = 0f
    onDragTargetChanged(false, null, null)
  }

  Box(
    modifier = Modifier
      .offset {
        IntOffset(
          x = (baseXPx + dragOffsetXpx + clampedInDrag).coerceAtLeast(0f).roundToInt(),
          y = ((if (isPrimaryVideoTrack) 2f else 1.5f) * density.density + dragOffsetYpx).roundToInt(),
        )
      }
      .zIndex(if (isDragging) 20f else if (isSelected) 3f else 0f)
      .graphicsLayer {
        scaleX = animScale
        scaleY = animScale
      }
      .width(visualWidthDp)
      .height(clipHeightDp.dp)
      .clip(shape)
      .background(
        if (isAudio) {
          Brush.horizontalGradient(
            colors = listOf(VantaColors.AudioWaveCyan, VantaColors.AudioClipFill),
          )
        } else {
          Brush.verticalGradient(
            colors = listOf(fillColor.copy(alpha = 0.94f), fillColor.copy(alpha = 0.78f)),
          )
        },
      )
      .then(
        if (isSelected || isDragging || isAudio) {
          Modifier.border(if (isSelected || isDragging) 3.dp else 0.8.dp, animBorderColor, shape)
        } else {
          Modifier
        },
      )
      .pointerInput(clip.id) {
        detectTapGestures(
          onTap = { onTap() },
          onLongPress = { onLongPress() },
        )
      }
      .pointerInput(clip.id, pps, isSelected, track.isLocked, clip.isLocked, clip.timelineStartTicks, trackIndex) {
        if (track.isLocked || clip.isLocked) return@pointerInput
        if (isSelected) {
          detectDragGestures(
            onDragStart = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              isDragging = true
              dragOffsetXpx = 0f
              dragOffsetYpx = 0f
              onDragTargetChanged(true, track.id, clip.timelineStartTicks)
            },
            onDrag = { change, dragAmount ->
              change.consume()
              dragOffsetXpx += dragAmount.x
              dragOffsetYpx += dragAmount.y
              onDragTargetChanged(true, computeTargetTrack().id, computeDraggedStartTicks())
            },
            onDragEnd = { finishDrag() },
            onDragCancel = { cancelDrag() },
          )
        } else {
          detectDragGesturesAfterLongPress(
            onDragStart = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              isDragging = true
              dragOffsetXpx = 0f
              dragOffsetYpx = 0f
              onTap()
              onDragTargetChanged(true, track.id, clip.timelineStartTicks)
            },
            onDrag = { change, dragAmount ->
              change.consume()
              dragOffsetXpx += dragAmount.x
              dragOffsetYpx += dragAmount.y
              onDragTargetChanged(true, computeTargetTrack().id, computeDraggedStartTicks())
            },
            onDragEnd = { finishDrag() },
            onDragCancel = { cancelDrag() },
          )
        }
      }
      .testTag("timeline_clip_${clip.id}"),
  ) {
    // 1. Visual Filmstrip (Bright full-bleed continuous repeating frames matching CapCut!)
    val thumbPath = asset?.thumbnailPath
    if (isVideo && !thumbPath.isNullOrBlank() && File(thumbPath).exists()) {
      val tileDp = clipHeightDp.coerceIn(30f, 48f)
      val tileCount = (visualWidthDp.value / tileDp).roundToInt().coerceIn(1, 36)
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = if (isSelected) 14.dp else 0.dp),
      ) {
        val thumbFile = remember(thumbPath) { File(thumbPath) }
        repeat(tileCount) {
          AsyncImage(
            model = thumbFile,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 1f,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight(),
          )
        }
      }
    } else if (isAudio && asset != null && asset.waveformPeaks.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 3.dp, horizontal = 4.dp)) {
        val peaks = asset.waveformPeaks
        val step = size.width / peaks.size.coerceAtLeast(1)
        val midY = size.height / 2f
        peaks.forEachIndexed { idx, amp ->
          val h = (amp * size.height * 0.88f).coerceAtLeast(2.5f)
          val x = idx * step + step / 2f
          drawLine(
            color = VantaColors.CyanAccent.copy(alpha = 0.55f),
            start = Offset(x, midY - h / 2f),
            end = Offset(x, midY + h / 2f),
            strokeWidth = (step * 0.58f).coerceAtLeast(1.4f),
          )
        }
      }
    }

    // 2. Clean CapCut Overlays:
    // - Audio clips show crisp single-line white label directly over cyan waveform bar
    // - Video clips show clean filmstrip without obscuring title block, plus micro-badges only when relevant
    if (isAudio) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = if (isSelected) 20.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = clip.label,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
          color = Color.White,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (clip.velocity.isReversed || clip.audioPro.isAudioReversed) {
          Text(
            text = "REV",
            style = VantaMonoSmallStyle,
            color = Color.White,
            modifier = Modifier
              .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(3.dp))
              .padding(horizontal = 3.dp, vertical = 0.5.dp),
          )
        }
      }
    } else {
      // Top-left subtle duration / mute micro-readout matching Screenshot 1 ("5.7s" + mute speaker icon)
      Row(
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(
            start = if (isSelected) 18.dp else 4.dp,
            top = 3.dp,
            end = if (isSelected) 18.dp else 4.dp,
          ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        if (isSelected) {
          Text(
            text = "%.1fs".format(durSec),
            style = VantaMonoSmallStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier
              .background(Color.Black.copy(alpha = 0.58f), RoundedCornerShape(3.dp))
              .padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
        if (track.isMuted || clip.audio.isMuted || clip.audio.volumeDb <= -35f) {
          Box(
            modifier = Modifier
              .size(14.dp)
              .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.VolumeOff,
              contentDescription = "Muted",
              tint = Color.White,
              modifier = Modifier.size(10.dp),
            )
          }
        }
      }

      // Top-right compact FX / Speed / Lock micro-badges only when non-default
      Row(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(end = if (isSelected) 18.dp else 4.dp, top = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (clip.isLocked) {
          Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = "Clip Locked",
            tint = VantaColors.MarkerAmber,
            modifier = Modifier.size(11.dp),
          )
        }
        if (clip.velocity.isReversed || clip.audioPro.isAudioReversed) {
          Text(
            text = "REV",
            style = VantaMonoSmallStyle.copy(fontSize = 8.sp),
            color = VantaColors.PlayheadNeedle,
            modifier = Modifier
              .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(3.dp))
              .padding(horizontal = 3.dp, vertical = 0.5.dp),
          )
        }
        if (clip.effects.isNotEmpty()) {
          Text(
            text = "FX·${clip.effects.size}",
            style = VantaMonoSmallStyle.copy(fontSize = 8.sp),
            color = VantaColors.CyanAccent,
            modifier = Modifier
              .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
              .padding(horizontal = 3.dp, vertical = 0.5.dp),
          )
        }
        if (clip.speed != 1.0f) {
          Text(
            text = "%.1fx".format(clip.speed),
            style = VantaMonoSmallStyle.copy(fontSize = 8.sp),
            color = VantaColors.KeyframeDiamond,
            modifier = Modifier
              .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
              .padding(horizontal = 3.dp, vertical = 0.5.dp),
          )
        }
      }
    }

    if (isDragging || abs(trimInDragPx) > 1f || abs(trimOutDragPx) > 1f) {
      val previewBadge = when {
        abs(trimInDragPx) > 1f -> {
          val deltaTicks = Timebase.secondsToTicks(((trimInDragPx / density.density) / pps).toDouble())
          "IN ${Timebase.formatCompactDuration((clip.timelineStartTicks + deltaTicks).coerceAtLeast(0L))}"
        }
        abs(trimOutDragPx) > 1f -> {
          val deltaTicks = Timebase.secondsToTicks(((trimOutDragPx / density.density) / pps).toDouble())
          "OUT ${Timebase.formatCompactDuration((clip.timelineEndTicks + deltaTicks).coerceAtLeast(0L))}"
        }
        else -> "${Timebase.formatCompactDuration(computeDraggedStartTicks())} · ${computeTargetTrack().name}"
      }
      Box(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 3.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(VantaColors.PanelSurface.copy(alpha = 0.94f))
          .border(1.dp, VantaColors.CyanAccent, RoundedCornerShape(4.dp))
          .padding(horizontal = 6.dp, vertical = 1.dp),
      ) {
        Text(
          text = previewBadge,
          style = VantaMonoSmallStyle,
          color = VantaColors.CyanAccent,
        )
      }
    }

    if (clip.keyframes.isNotEmpty()) {
      val durTicks = clip.timelineDurationTicks.coerceAtLeast(1L)
      clip.keyframes.forEach { kf ->
        var kfDragPx by remember(kf.id, kf.relativeTick) { mutableFloatStateOf(0f) }
        var isDraggingKf by remember(kf.id) { mutableStateOf(false) }
        val baseFrac = (kf.relativeTick.toFloat() / durTicks.toFloat()).coerceIn(0f, 1f)
        val baseKfXPx = with(density) { (visualWidthDp * baseFrac).toPx() }
        val isKfSel = kf.id == selectedKeyframeId
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .offset {
              IntOffset(
                x = (baseKfXPx + kfDragPx - 14f * density.density).roundToInt(),
                y = (4f * density.density).roundToInt(),
              )
            }
            .size(28.dp)
            .zIndex(9f)
            .pointerInput(kf.id, pps, durTicks, track.isLocked, clip.isLocked) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                var totalDragX = 0f
                var dragged = false
                var lastX = down.position.x
                val slop = viewConfiguration.touchSlop
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  if (!change.pressed) {
                    change.consume()
                    if (!dragged) {
                      onSelectKeyframe(kf.id, clip.timelineStartTicks + kf.relativeTick)
                    } else if (!track.isLocked && !clip.isLocked) {
                      val deltaSec = (kfDragPx / density.density) / pps
                      val nextRel = (kf.relativeTick + Timebase.secondsToTicks(deltaSec.toDouble()))
                        .coerceIn(0L, durTicks)
                      kfDragPx = 0f
                      isDraggingKf = false
                      onMoveKeyframe(kf.id, nextRel)
                    }
                    break
                  }
                  val dx = change.position.x - lastX
                  lastX = change.position.x
                  totalDragX += dx
                  if (!dragged && abs(totalDragX) > slop && !track.isLocked && !clip.isLocked) {
                    dragged = true
                    isDraggingKf = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectKeyframe(kf.id, clip.timelineStartTicks + kf.relativeTick)
                  }
                  if (dragged) {
                    change.consume()
                    val minPx = -baseKfXPx
                    val maxPx = with(density) { visualWidthDp.toPx() } - baseKfXPx
                    kfDragPx = totalDragX.coerceIn(minPx, maxPx)
                  }
                }
                kfDragPx = 0f
                isDraggingKf = false
              }
            }
            .testTag("timeline_kf_diamond_${kf.id}"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier = Modifier
              .size(if (isDraggingKf) 12.dp else if (isKfSel) 10.dp else 8.dp)
              .rotate(45f)
              .background(if (isKfSel || isDraggingKf) VantaColors.MarkerAmber else VantaColors.KeyframeDiamond)
              .then(
                if (isKfSel || isDraggingKf) Modifier.border(1.2.dp, Color.White) else Modifier,
              ),
          )
        }
      }
    }

    // Crisp CapCut-style Pure White Left & Right Trim Bars with Rounded Outer Edges (Screenshot 1)
    if (!track.isLocked) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .width(if (isSelected) 16.dp else 12.dp)
          .fillMaxHeight()
          .background(if (isSelected) Color.White else Color.Transparent)
          .pointerInput(clip.id, pps, clip.timelineStartTicks) {
            detectDragGestures(
              onDragStart = { trimInDragPx = 0f },
              onDrag = { change, dragAmount ->
                change.consume()
                trimInDragPx += dragAmount.x
              },
              onDragEnd = {
                val deltaSec = (trimInDragPx / density.density) / pps
                val newStart = clip.timelineStartTicks + Timebase.secondsToTicks(deltaSec.toDouble())
                trimInDragPx = 0f
                onTrimIn(newStart)
              },
              onDragCancel = { trimInDragPx = 0f },
            )
          },
        contentAlignment = Alignment.Center,
      ) {
        if (isSelected) {
          Box(
            modifier = Modifier
              .width(2.5.dp)
              .height(16.dp)
              .clip(CircleShape)
              .background(Color(0xFF1E2229)),
          )
        }
      }

      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .width(if (isSelected) 16.dp else 12.dp)
          .fillMaxHeight()
          .background(if (isSelected) Color.White else Color.Transparent)
          .pointerInput(clip.id, pps, clip.timelineEndTicks) {
            detectDragGestures(
              onDragStart = { trimOutDragPx = 0f },
              onDrag = { change, dragAmount ->
                change.consume()
                trimOutDragPx += dragAmount.x
              },
              onDragEnd = {
                val deltaSec = (trimOutDragPx / density.density) / pps
                val newEnd = clip.timelineEndTicks + Timebase.secondsToTicks(deltaSec.toDouble())
                trimOutDragPx = 0f
                onTrimOut(newEnd)
              },
              onDragCancel = { trimOutDragPx = 0f },
            )
          },
        contentAlignment = Alignment.Center,
      ) {
        if (isSelected) {
          Box(
            modifier = Modifier
              .width(2.5.dp)
              .height(16.dp)
              .clip(CircleShape)
              .background(Color(0xFF1E2229)),
          )
        }
      }
    }
  }
}

@Composable
private fun TimelineToolPill(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tag: String,
  enabled: Boolean = true,
  active: Boolean = false,
  onClick: () -> Unit,
) {
  val bg by animateColorAsState(
    targetValue = when {
      active -> VantaColors.AccentBlueMuted
      enabled -> VantaColors.ControlSurface
      else -> VantaColors.PanelSurface
    },
    animationSpec = tween(160),
    label = "tool_pill_bg",
  )
  val contentColor by animateColorAsState(
    targetValue = when {
      !enabled -> VantaColors.SilverMuted.copy(alpha = 0.38f)
      active -> VantaColors.AccentBlue
      else -> VantaColors.SilverPrimary
    },
    animationSpec = tween(160),
    label = "tool_pill_fg",
  )
  Row(
    modifier = Modifier
      .height(32.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(bg)
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = if (label.isEmpty()) 10.dp else 11.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label.ifEmpty { tag },
      tint = contentColor,
      modifier = Modifier.size(13.dp),
    )
    if (label.isNotEmpty()) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
      )
    }
  }
}
