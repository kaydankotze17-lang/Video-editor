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
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AlignHorizontalLeft
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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

private val TrackHeaderWidth = 48.dp
private val RulerHeight = 26.dp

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
  onFreezeFrame: () -> Unit = {},
  onOpenCompound: () -> Unit = {},
  onOpenBeatCut: () -> Unit = {},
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
  val primaryVideoTrackId = seq.tracks.firstOrNull { it.type == TrackType.VIDEO }?.id
  val selectedClip = state.primarySelectedClip
  val hasSelection = state.selectedClipIds.isNotEmpty()

  Column(
    modifier = modifier.background(VantaColors.AppBackground),
  ) {
    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)

    // Slim Pro-Studio Contextual Action Row
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
        .background(VantaColors.PanelHeader)
        .padding(horizontal = 8.dp),
    ) {
      val availableLaneWidth = (maxWidth - TrackHeaderWidth).value.coerceAtLeast(120f)
      Row(
        modifier = Modifier
          .fillMaxSize()
          .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        TimelineToolPill(
          icon = Icons.Default.CheckBox,
          label = if (state.pro.multiSelectMode) "Multi (${state.selectedClipIds.size})" else "Multi",
          tag = "timeline_multi_select_button",
          active = state.pro.multiSelectMode,
          onClick = onToggleMultiSelect,
        )
        TimelineToolPill(
          icon = Icons.Default.ContentCut,
          label = "Split",
          tag = "timeline_split_button",
          onClick = onSplitAtPlayhead,
        )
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
        if (selectedClip?.nestedSequenceId != null) {
          TimelineToolPill(
            icon = Icons.Default.Layers,
            label = "Open Comp",
            tag = "timeline_open_compound_button",
            active = true,
            onClick = onOpenCompound,
          )
        }
        TimelineToolPill(
          icon = if (selectedClip?.isLocked == true) Icons.Default.Lock else Icons.Default.LockOpen,
          label = if (selectedClip?.isLocked == true) "Unlock" else "Lock",
          tag = "timeline_lock_clip_button",
          enabled = hasSelection,
          active = selectedClip?.isLocked == true,
          onClick = onToggleLockClip,
        )
        TimelineToolPill(
          icon = Icons.Default.FirstPage,
          label = "Trim ◀",
          tag = "timeline_trim_start_button",
          enabled = hasSelection,
          onClick = onTrimStartToPlayhead,
        )
        TimelineToolPill(
          icon = Icons.Default.LastPage,
          label = "Trim ▶",
          tag = "timeline_trim_end_button",
          enabled = hasSelection,
          onClick = onTrimEndToPlayhead,
        )
        TimelineToolPill(
          icon = Icons.Default.Compress,
          label = "Close Gaps",
          tag = "timeline_close_gaps_button",
          onClick = onCloseGaps,
        )
        TimelineToolPill(
          icon = Icons.Default.Speed,
          label = selectedClip?.let { "%.1fx".format(it.speed) } ?: "Speed",
          tag = "timeline_cycle_speed_button",
          enabled = hasSelection,
          active = selectedClip != null && selectedClip.speed != 1.0f,
          onClick = onCycleSpeed,
        )
        TimelineToolPill(
          icon = Icons.Default.AutoFixHigh,
          label = "Sync Look",
          tag = "timeline_sync_look_button",
          enabled = hasSelection,
          onClick = onApplyLookToTrack,
        )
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
        if (state.selectedClipIds.size >= 2) {
          TimelineToolPill(
            icon = Icons.Default.AlignHorizontalLeft,
            label = "Align",
            tag = "timeline_align_button",
            onClick = onAlignLeft,
          )
        }
        if (state.selectedClipIds.size >= 3) {
          TimelineToolPill(
            icon = Icons.Default.AlignHorizontalLeft,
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

    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)

    // Track Headers + Scrollable Ruler/Lanes
    Row(modifier = Modifier.fillMaxSize()) {
      // Ultra-slim Left Track Rail
      Column(
        modifier = Modifier
          .width(TrackHeaderWidth)
          .fillMaxHeight()
          .background(VantaColors.StudioCanvas),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(RulerHeight)
            .background(VantaColors.PanelSurface),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${seq.frameRate.nominalFps}",
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverMuted,
          )
        }

        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(verticalScroll),
        ) {
          seq.tracks.forEach { track ->
            TrackHeaderCell(
              track = track,
              onToggleMute = { onToggleTrackMute(track.id) },
              onToggleVisible = { onToggleTrackVisibility(track.id) },
            )
          }
        }
      }

      // Scrollable Ruler + Tracks + Playhead Needle (with anchored Pinch-to-Zoom & 2-Finger Navigation)
      val latestPps by rememberUpdatedState(pps)
      var pendingZoomScrollPx by remember { mutableStateOf<Int?>(null) }
      LaunchedEffect(pps, pendingZoomScrollPx) {
        val target = pendingZoomScrollPx ?: return@LaunchedEffect
        pendingZoomScrollPx = null
        horizontalScroll.scrollTo(target.coerceIn(0, horizontalScroll.maxValue))
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .background(VantaColors.AppBackground)
          .pointerInput(Unit) {
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              var isMultiTouch = false
              do {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount >= 2) {
                  isMultiTouch = true
                  val zoom = event.calculateZoom()
                  val pan = event.calculatePan()
                  val centroid = event.calculateCentroid(useCurrent = false)
                  event.changes.forEach { it.consume() }

                  val curPps = latestPps
                  if (centroid != Offset.Unspecified && abs(zoom - 1f) > 0.003f) {
                    val oldPxPerSec = curPps * density.density
                    val anchorSec = (horizontalScroll.value.toFloat() + centroid.x) / oldPxPerSec
                    val nextPps = (curPps * zoom).coerceIn(18f, 360f)
                    val newPxPerSec = nextPps * density.density
                    pendingZoomScrollPx = (anchorSec * newPxPerSec - centroid.x - pan.x).roundToInt().coerceAtLeast(0)
                    onSetPixelsPerSecond(nextPps)
                  } else if (abs(pan.x) > 0.2f) {
                    horizontalScroll.dispatchRawDelta(-pan.x)
                  }
                  if (abs(pan.y) > 0.2f) {
                    verticalScroll.dispatchRawDelta(-pan.y)
                  }
                } else if (isMultiTouch) {
                  event.changes.forEach { it.consume() }
                }
              } while (event.changes.any { it.pressed })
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
              add(
                s to textMeasurer.measure(
                  text = "${s}s",
                  style = VantaMonoSmallStyle.copy(color = VantaColors.SilverMuted),
                ),
              )
            }
          }
        }

        Column(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
          // Clean Second Ruler
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(RulerHeight)
              .background(VantaColors.PanelSurface)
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
                  color = VantaColors.SilverMuted.copy(alpha = 0.45f),
                  radius = 1.5.dp.toPx(),
                  center = Offset(x, size.height - 4.dp.toPx()),
                )
                if (x < size.width - 18f) {
                  drawText(
                    textLayoutResult = layoutResult,
                    topLeft = Offset(x + 3.dp.toPx(), 2.dp.toPx()),
                  )
                }
              }

              seq.beatGrid.events.forEach { beat ->
                val bx = (Timebase.ticksToMillis(beat.tick) / 1000f) * pxPerSec
                drawLine(
                  color = if (beat.isDownbeat) VantaColors.AccentBlue.copy(alpha = 0.7f) else VantaColors.AudioClipBorder.copy(alpha = 0.4f),
                  start = Offset(bx, size.height - (if (beat.isDownbeat) 9.dp.toPx() else 5.dp.toPx())),
                  end = Offset(bx, size.height),
                  strokeWidth = if (beat.isDownbeat) 1.6f else 1.1f,
                )
              }
              seq.markers.forEach { marker ->
                val mx = (Timebase.ticksToMillis(marker.tick) / 1000f) * pxPerSec
                drawCircle(
                  color = VantaColors.MarkerAmber,
                  radius = 3.5.dp.toPx(),
                  center = Offset(mx, size.height - 6.dp.toPx()),
                )
              }
            }
          }

          // Track Lanes Stack
          var draggingClipTrackId by remember { mutableStateOf<String?>(null) }
          var draggingTargetTrackId by remember { mutableStateOf<String?>(null) }
          Box(modifier = Modifier.fillMaxSize()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll),
            ) {
              seq.tracks.forEachIndexed { trackIdx, track ->
                val trackHeight = track.heightDp.dp
                val isDropTarget = draggingTargetTrackId == track.id
                val laneBg by animateColorAsState(
                  targetValue = when {
                    isDropTarget -> VantaColors.AccentBlueMuted.copy(alpha = 0.34f)
                    track.type == TrackType.VIDEO -> VantaColors.AppBackground
                    else -> VantaColors.AudioLaneCanvas
                  },
                  animationSpec = tween(140),
                  label = "track_lane_bg",
                )
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .zIndex(if (draggingClipTrackId == track.id) 15f else 0f)
                    .background(laneBg)
                    .then(
                      if (isDropTarget) {
                        Modifier.border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.65f))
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
                  track.clips.forEach { clip ->
                    val asset = state.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
                    val isSelected = clip.id in state.selectedClipIds
                    TimelineClipView(
                      clip = clip,
                      track = track,
                      trackIndex = trackIdx,
                      allTracks = seq.tracks,
                      asset = asset,
                      pps = pps,
                      isSelected = isSelected,
                      onTap = { onSelectClip(clip.id, false) },
                      onLongPress = { onSelectClip(clip.id, true) },
                      onDragTargetChanged = { active, targetId ->
                        draggingClipTrackId = if (active) track.id else null
                        draggingTargetTrackId = if (active) targetId else null
                      },
                      onMove = { targetTrackId, newStartTicks ->
                        draggingClipTrackId = null
                        draggingTargetTrackId = null
                        onMoveClip(clip.id, targetTrackId, newStartTicks)
                      },
                      onTrimIn = { newStartTicks -> onTrimClipIn(clip.id, newStartTicks) },
                      onTrimOut = { newEndTicks -> onTrimClipOut(clip.id, newEndTicks) },
                    )
                  }

                  // CapCut-style inline "+" Add Clip card at the end of primary V1 track
                  if (track.id == primaryVideoTrackId) {
                    val lastEndTicks = track.clips.maxOfOrNull { it.timelineEndTicks } ?: 0L
                    val addOffsetDp = ((Timebase.ticksToMillis(lastEndTicks) / 1000f) * pps) + 6f
                    val addOffsetPx = with(density) { addOffsetDp.dp.toPx() }
                    Box(
                      modifier = Modifier
                        .offset { IntOffset(addOffsetPx.roundToInt(), 5) }
                        .height((track.heightDp - 10f).dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(VantaColors.ControlSurface)
                        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
                        .clickable(onClick = onImportVisualMedia)
                        .padding(horizontal = if (track.clips.isEmpty()) 14.dp else 10.dp)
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
                          tint = VantaColors.SilverPrimary,
                          modifier = Modifier.size(16.dp),
                        )
                        if (track.clips.isEmpty()) {
                          Text(
                            text = "Add clip",
                            style = MaterialTheme.typography.labelMedium,
                            color = VantaColors.SilverPrimary,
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

        TimelinePlayheadNeedle(
          livePlayheadFlow = livePlayheadFlow,
          pps = pps,
          timelineWidthDp = timelineWidthDp,
        )
      }
    }
  }
}

@Composable
private fun TimelinePlayheadNeedle(
  livePlayheadFlow: StateFlow<Long>,
  pps: Float,
  timelineWidthDp: androidx.compose.ui.unit.Dp,
) {
  val liveTickState = livePlayheadFlow.collectAsStateWithLifecycle()
  Canvas(
    modifier = Modifier
      .fillMaxHeight()
      .width(timelineWidthDp),
  ) {
    val playheadXpx = ((Timebase.ticksToMillis(liveTickState.value) / 1000f) * pps).dp.toPx()
    drawLine(
      color = VantaColors.SilverPrimary,
      start = Offset(playheadXpx, 0f),
      end = Offset(playheadXpx, size.height),
      strokeWidth = 1.8.dp.toPx(),
    )
    drawRoundRect(
      color = VantaColors.PlayheadNeedle,
      topLeft = Offset(playheadXpx - 4.5.dp.toPx(), 1.dp.toPx()),
      size = Size(9.dp.toPx(), 11.dp.toPx()),
      cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
    )
  }
}

@Composable
private fun TrackHeaderCell(
  track: TimelineTrack,
  onToggleMute: () -> Unit,
  onToggleVisible: () -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .height(track.heightDp.dp)
      .background(VantaColors.StudioCanvas)
      .padding(horizontal = 2.dp, vertical = 2.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = track.name,
      style = VantaMonoSmallStyle,
      color = if (track.type == TrackType.VIDEO) VantaColors.AccentBlue else VantaColors.AudioClipBorder,
    )
    if (track.type == TrackType.VIDEO) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .clickable(onClick = onToggleVisible),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (!track.isVisible) VantaColors.WarningRed.copy(alpha = 0.22f) else VantaColors.PanelSurface),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            contentDescription = "Toggle Track Visibility",
            tint = if (!track.isVisible) VantaColors.WarningRed else VantaColors.SilverSecondary,
            modifier = Modifier.size(13.dp),
          )
        }
      }
    } else {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(CircleShape)
          .clickable(onClick = onToggleMute),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(if (track.isMuted) VantaColors.WarningRed.copy(alpha = 0.22f) else VantaColors.PanelSurface),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (track.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
            contentDescription = "Toggle Track Mute",
            tint = if (track.isMuted) VantaColors.WarningRed else VantaColors.SilverSecondary,
            modifier = Modifier.size(13.dp),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimelineClipView(
  clip: TimelineClip,
  track: TimelineTrack,
  trackIndex: Int,
  allTracks: List<TimelineTrack>,
  asset: MediaAsset?,
  pps: Float,
  isSelected: Boolean,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
  onDragTargetChanged: (Boolean, String?) -> Unit,
  onMove: (String?, Long) -> Unit,
  onTrimIn: (Long) -> Unit,
  onTrimOut: (Long) -> Unit,
) {
  val density = LocalDensity.current
  val haptics = LocalHapticFeedback.current
  val startSec = Timebase.ticksToMillis(clip.timelineStartTicks) / 1000f
  val durSec = Timebase.ticksToMillis(clip.timelineDurationTicks) / 1000f
  val baseXDp = startSec * pps
  val widthDp = (durSec * pps).coerceAtLeast(34f)

  var dragOffsetXpx by remember(clip.id, clip.timelineStartTicks) { mutableFloatStateOf(0f) }
  var dragOffsetYpx by remember(clip.id, track.id) { mutableFloatStateOf(0f) }
  var trimInDragPx by remember(clip.id, clip.timelineStartTicks) { mutableFloatStateOf(0f) }
  var trimOutDragPx by remember(clip.id, clip.timelineEndTicks) { mutableFloatStateOf(0f) }
  var isDragging by remember(clip.id) { mutableStateOf(false) }

  val fillColor = when {
    clip.trackType == TrackType.AUDIO -> VantaColors.AudioClipFill
    asset?.type == MediaType.IMAGE -> VantaColors.ImageClipFill
    else -> VantaColors.VideoClipFill
  }
  val accentColor = when {
    clip.trackType == TrackType.AUDIO -> VantaColors.AudioClipBorder
    asset?.type == MediaType.IMAGE -> VantaColors.ImageClipBorder
    else -> VantaColors.VideoClipBorder
  }
  val animBorderColor by animateColorAsState(
    targetValue = when {
      isDragging -> VantaColors.AccentBlue
      isSelected -> VantaColors.SilverPrimary
      else -> accentColor.copy(alpha = 0.45f)
    },
    animationSpec = tween(160),
    label = "clip_border_color",
  )
  val animScale by animateFloatAsState(
    targetValue = if (isDragging) 1.04f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "clip_drag_scale",
  )

  val baseXPx = with(density) { baseXDp.dp.toPx() }
  val rawWidthPx = with(density) { widthDp.dp.toPx() }
  val minWidthPx = with(density) { 28.dp.toPx() }
  val clampedInDrag = trimInDragPx.coerceIn(-baseXPx, (rawWidthPx - minWidthPx).coerceAtLeast(0f))
  val clampedOutDrag = trimOutDragPx.coerceAtLeast(-(rawWidthPx - minWidthPx).coerceAtLeast(0f))
  val visualWidthDp = ((rawWidthPx - clampedInDrag + clampedOutDrag).coerceAtLeast(minWidthPx) / density.density).dp
  val shape = RoundedCornerShape(8.dp)

  fun computeTargetTrack(): TimelineTrack {
    val dPx = density.density
    var accumY = 0f
    var currentCenterY = 0f
    val trackCenters = allTracks.map { t ->
      val h = t.heightDp * dPx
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
    onDragTargetChanged(false, null)
  }

  Box(
    modifier = Modifier
      .offset {
        IntOffset(
          x = (baseXPx + dragOffsetXpx + clampedInDrag).coerceAtLeast(0f).roundToInt(),
          y = (3f + dragOffsetYpx).roundToInt(),
        )
      }
      .zIndex(if (isDragging) 20f else if (isSelected) 2f else 0f)
      .graphicsLayer {
        scaleX = animScale
        scaleY = animScale
      }
      .width(visualWidthDp)
      .height((track.heightDp - 6f).dp)
      .clip(shape)
      .background(
        Brush.verticalGradient(
          colors = listOf(fillColor.copy(alpha = 0.96f), fillColor.copy(alpha = 0.74f)),
        ),
      )
      .border(if (isSelected || isDragging) 2.dp else 1.dp, animBorderColor, shape)
      .combinedClickable(
        onClick = onTap,
        onLongClick = onLongPress,
      )
      .pointerInput(clip.id, pps, track.isLocked, clip.timelineStartTicks, trackIndex) {
        if (track.isLocked) return@pointerInput
        detectDragGesturesAfterLongPress(
          onDragStart = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            isDragging = true
            dragOffsetXpx = 0f
            dragOffsetYpx = 0f
            onTap()
            onDragTargetChanged(true, track.id)
          },
          onDrag = { change, dragAmount ->
            change.consume()
            dragOffsetXpx += dragAmount.x
            dragOffsetYpx += dragAmount.y
            onDragTargetChanged(true, computeTargetTrack().id)
          },
          onDragEnd = { finishDrag() },
          onDragCancel = { cancelDrag() },
        )
      }
      .testTag("timeline_clip_${clip.id}"),
  ) {
    if (clip.trackType == TrackType.VIDEO && asset?.thumbnailPath != null && File(asset.thumbnailPath).exists()) {
      AsyncImage(
        model = File(asset.thumbnailPath),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = 0.48f,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (clip.trackType == TrackType.AUDIO && asset != null && asset.waveformPeaks.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 5.dp, horizontal = 4.dp)) {
        val peaks = asset.waveformPeaks
        val step = size.width / peaks.size.coerceAtLeast(1)
        val midY = size.height / 2f
        peaks.forEachIndexed { idx, amp ->
          val h = (amp * size.height * 0.85f).coerceAtLeast(2.5f)
          val x = idx * step + step / 2f
          drawLine(
            color = VantaColors.AudioClipBorder.copy(alpha = 0.85f),
            start = Offset(x, midY - h / 2f),
            end = Offset(x, midY + h / 2f),
            strokeWidth = (step * 0.56f).coerceAtLeast(1.4f),
          )
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      if (isSelected && !track.isLocked) {
        Box(
          modifier = Modifier
            .size(width = 20.dp, height = 22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(VantaColors.DeepInk.copy(alpha = 0.72f))
            .pointerInput(clip.id, pps, clip.timelineStartTicks, trackIndex) {
              detectDragGestures(
                onDragStart = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  isDragging = true
                  dragOffsetXpx = 0f
                  dragOffsetYpx = 0f
                  onDragTargetChanged(true, track.id)
                },
                onDrag = { change, dragAmount ->
                  change.consume()
                  dragOffsetXpx += dragAmount.x
                  dragOffsetYpx += dragAmount.y
                  onDragTargetChanged(true, computeTargetTrack().id)
                },
                onDragEnd = { finishDrag() },
                onDragCancel = { cancelDrag() },
              )
            }
            .testTag("timeline_clip_drag_handle_${clip.id}"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Default.DragIndicator,
            contentDescription = "Drag Clip",
            tint = VantaColors.AccentBlue,
            modifier = Modifier.size(13.dp),
          )
        }
      }
      Text(
        text = clip.label,
        style = MaterialTheme.typography.labelSmall,
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .weight(1f, fill = false)
          .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(4.dp))
          .padding(horizontal = 5.dp, vertical = 1.dp),
      )
      if (clip.isLocked) {
        Icon(
          imageVector = Icons.Default.Lock,
          contentDescription = "Clip Locked",
          tint = VantaColors.MarkerAmber,
          modifier = Modifier.size(12.dp),
        )
      }
      if (clip.clipRole != com.example.vanta.core.model.ClipRole.STANDARD) {
        Text(
          text = clip.clipRole.label.uppercase().take(4),
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
          modifier = Modifier
            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
      }
      if (clip.velocity.isReversed || clip.audioPro.isAudioReversed) {
        Text(
          text = "REV",
          style = VantaMonoSmallStyle,
          color = VantaColors.PlayheadNeedle,
          modifier = Modifier
            .background(Color.Black.copy(alpha = 0.68f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
      }
      if (clip.effects.isNotEmpty()) {
        Text(
          text = "FX·${clip.effects.size}",
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
          modifier = Modifier
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
      }
      if (clip.speed != 1.0f) {
        Text(
          text = "%.1fx".format(clip.speed),
          style = VantaMonoSmallStyle,
          color = VantaColors.KeyframeDiamond,
          modifier = Modifier
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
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
          .background(VantaColors.DeepInk.copy(alpha = 0.92f))
          .border(1.dp, VantaColors.AccentBlue, RoundedCornerShape(4.dp))
          .padding(horizontal = 6.dp, vertical = 1.dp),
      ) {
        Text(
          text = previewBadge,
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
        )
      }
    }

    if (clip.keyframes.isNotEmpty()) {
      val durTicks = clip.timelineDurationTicks.coerceAtLeast(1L)
      clip.keyframes.forEach { kf ->
        val frac = (kf.relativeTick.toFloat() / durTicks.toFloat()).coerceIn(0f, 1f)
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(x = (visualWidthDp * frac) - 3.dp, y = (-3).dp)
            .size(6.dp)
            .rotate(45f)
            .background(VantaColors.KeyframeDiamond),
        )
      }
    }

    // Sleek CapCut-style white side trim grips with generous 20dp touch target when selected
    if (!track.isLocked) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .width(if (isSelected) 20.dp else 14.dp)
          .fillMaxHeight()
          .background(if (isSelected) VantaColors.SilverPrimary.copy(alpha = 0.92f) else Color.Transparent)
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
              .height(18.dp)
              .clip(CircleShape)
              .background(VantaColors.DeepInk),
          )
        }
      }

      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .width(if (isSelected) 20.dp else 14.dp)
          .fillMaxHeight()
          .background(if (isSelected) VantaColors.SilverPrimary.copy(alpha = 0.92f) else Color.Transparent)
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
              .height(18.dp)
              .clip(CircleShape)
              .background(VantaColors.DeepInk),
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
