package com.example.vanta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Anchor
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.MoreHoriz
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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
import kotlin.math.roundToInt

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow

private val TrackHeaderWidth = 42.dp
private val RulerHeight = 22.dp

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
  onDeleteSelected: (Boolean) -> Unit,
  onDuplicateSelected: () -> Unit,
  onToggleGroup: () -> Unit,
  onNestSelected: () -> Unit,
  onAddMarker: () -> Unit,
  onToggleSnap: () -> Unit,
  onZoom: (Float) -> Unit,
  onFitSequence: (Float) -> Unit,
  onAddTrack: (TrackType) -> Unit,
  onToggleTrackMute: (String) -> Unit,
  onToggleTrackSolo: (String) -> Unit,
  onToggleTrackLock: (String) -> Unit,
  onToggleTrackVisibility: (String) -> Unit,
  onAdjustTrackHeight: (String, Float) -> Unit,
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

  Column(
    modifier = modifier.background(VantaColors.OledBlack),
  ) {
    // Slim Pro-Studio Contextual Action Row
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(36.dp)
        .background(VantaColors.StudioCanvas)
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
          icon = Icons.Default.ContentCut,
          label = "Split",
          tag = "timeline_split_button",
          onClick = onSplitAtPlayhead,
        )
        TimelineToolPill(
          icon = Icons.Default.ContentCopy,
          label = "Copy",
          tag = "timeline_duplicate_button",
          enabled = state.selectedClipIds.isNotEmpty(),
          onClick = onDuplicateSelected,
        )
        TimelineToolPill(
          icon = Icons.Default.Delete,
          label = "Delete",
          tag = "timeline_delete_button",
          enabled = state.selectedClipIds.isNotEmpty(),
          onClick = { onDeleteSelected(false) },
        )

        Spacer(Modifier.weight(1f, fill = false))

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

    // Track Headers + Scrollable Ruler/Lanes
    Row(modifier = Modifier.fillMaxSize()) {
      // Ultra-slim Left Track Rail
      Column(
        modifier = Modifier
          .width(TrackHeaderWidth)
          .fillMaxHeight()
          .background(VantaColors.OledBlack),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(RulerHeight)
            .background(VantaColors.OledBlack),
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

      // Scrollable Ruler + Tracks + Playhead Needle
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .background(VantaColors.OledBlack)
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
              .background(VantaColors.OledBlack)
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
          Box(modifier = Modifier.fillMaxSize()) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .verticalScroll(verticalScroll),
            ) {
              seq.tracks.forEachIndexed { trackIdx, track ->
                val trackHeight = track.heightDp.dp
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .background(if (track.type == TrackType.VIDEO) VantaColors.StudioCanvas else Color(0xFF06080A))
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
                      onMove = { targetTrackId, newStartTicks ->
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
      .background(VantaColors.OledBlack)
      .padding(horizontal = 3.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = track.name,
      style = VantaMonoSmallStyle,
      color = if (track.type == TrackType.VIDEO) VantaColors.AccentBlue else VantaColors.AudioClipBorder,
    )
    Spacer(Modifier.height(3.dp))
    if (track.type == TrackType.VIDEO) {
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(if (!track.isVisible) VantaColors.WarningRed.copy(alpha = 0.22f) else VantaColors.PanelSurface)
          .clickable(onClick = onToggleVisible),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
          contentDescription = "Toggle Track Visibility",
          tint = if (!track.isVisible) VantaColors.WarningRed else VantaColors.SilverSecondary,
          modifier = Modifier.size(12.dp),
        )
      }
    } else {
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .background(if (track.isMuted) VantaColors.WarningRed.copy(alpha = 0.22f) else VantaColors.PanelSurface)
          .clickable(onClick = onToggleMute),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (track.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
          contentDescription = "Toggle Track Mute",
          tint = if (track.isMuted) VantaColors.WarningRed else VantaColors.SilverSecondary,
          modifier = Modifier.size(12.dp),
        )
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
  onMove: (String?, Long) -> Unit,
  onTrimIn: (Long) -> Unit,
  onTrimOut: (Long) -> Unit,
) {
  val density = LocalDensity.current
  val startSec = Timebase.ticksToMillis(clip.timelineStartTicks) / 1000f
  val durSec = Timebase.ticksToMillis(clip.timelineDurationTicks) / 1000f
  val baseXDp = startSec * pps
  val widthDp = (durSec * pps).coerceAtLeast(26f)

  var dragOffsetXpx by remember(clip.id, clip.timelineStartTicks) { mutableFloatStateOf(0f) }
  var dragOffsetYpx by remember(clip.id, track.id) { mutableFloatStateOf(0f) }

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
  val borderColor = if (isSelected) VantaColors.SilverPrimary else accentColor.copy(alpha = 0.45f)

  val baseXPx = with(density) { baseXDp.dp.toPx() }
  val shape = RoundedCornerShape(8.dp)

  Box(
    modifier = Modifier
      .offset { IntOffset((baseXPx + dragOffsetXpx).roundToInt(), 3) }
      .width(widthDp.dp)
      .height((track.heightDp - 6f).dp)
      .clip(shape)
      .background(
        Brush.verticalGradient(
          colors = listOf(fillColor.copy(alpha = 0.95f), fillColor.copy(alpha = 0.72f)),
        ),
      )
      .border(if (isSelected) 2.dp else 1.dp, borderColor, shape)
      .combinedClickable(
        onClick = onTap,
        onLongClick = onLongPress,
      )
      .pointerInput(clip.id, pps, track.isLocked, clip.timelineStartTicks) {
        if (track.isLocked) return@pointerInput
        detectDragGestures(
          onDragStart = {
            dragOffsetXpx = 0f
            dragOffsetYpx = 0f
          },
          onDrag = { change, dragAmount ->
            change.consume()
            dragOffsetXpx += dragAmount.x
            dragOffsetYpx += dragAmount.y
          },
          onDragEnd = {
            val deltaSec = (dragOffsetXpx / density.density) / pps
            val newStart = (clip.timelineStartTicks + Timebase.secondsToTicks(deltaSec.toDouble()))
              .coerceAtLeast(0L)
            val trackStepDelta = (dragOffsetYpx / (track.heightDp * density.density)).roundToInt()
            val candidateTrack = allTracks.getOrNull(trackIndex + trackStepDelta)
            val targetTrackId = if (candidateTrack != null && candidateTrack.type == clip.trackType) {
              candidateTrack.id
            } else {
              track.id
            }
            dragOffsetXpx = 0f
            dragOffsetYpx = 0f
            onMove(targetTrackId, newStart)
          },
          onDragCancel = {
            dragOffsetXpx = 0f
            dragOffsetYpx = 0f
          },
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

    if (clip.keyframes.isNotEmpty()) {
      val durTicks = clip.timelineDurationTicks.coerceAtLeast(1L)
      clip.keyframes.forEach { kf ->
        val frac = (kf.relativeTick.toFloat() / durTicks.toFloat()).coerceIn(0f, 1f)
        Box(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(x = (widthDp * frac).dp - 3.dp, y = (-3).dp)
            .size(6.dp)
            .rotate(45f)
            .background(VantaColors.KeyframeDiamond),
        )
      }
    }

    // Sleek CapCut-style white side trim grips when selected
    if (!track.isLocked) {
      var trimInDragPx by remember(clip.id) { mutableFloatStateOf(0f) }
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .width(14.dp)
          .fillMaxHeight()
          .background(if (isSelected) VantaColors.SilverPrimary.copy(alpha = 0.9f) else Color.Transparent)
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
              .background(VantaColors.OledBlack),
          )
        }
      }

      var trimOutDragPx by remember(clip.id) { mutableFloatStateOf(0f) }
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .width(14.dp)
          .fillMaxHeight()
          .background(if (isSelected) VantaColors.SilverPrimary.copy(alpha = 0.9f) else Color.Transparent)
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
              .background(VantaColors.OledBlack),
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
  val bg = when {
    active -> VantaColors.AccentBlueMuted
    enabled -> VantaColors.ControlSurface
    else -> VantaColors.PanelSurface
  }
  val contentColor = when {
    !enabled -> VantaColors.SilverMuted.copy(alpha = 0.38f)
    active -> VantaColors.AccentBlue
    else -> VantaColors.SilverPrimary
  }
  Row(
    modifier = Modifier
      .height(26.dp)
      .clip(RoundedCornerShape(13.dp))
      .background(bg)
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = if (label.isEmpty()) 8.dp else 10.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
