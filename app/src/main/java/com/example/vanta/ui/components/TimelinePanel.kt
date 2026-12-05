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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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

private val TrackHeaderWidth = 60.dp
private val RulerHeight = 26.dp

@Composable
fun TimelinePanel(
  state: VantaStudioUiState,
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
  val durationSec = (Timebase.ticksToMillis(seq.durationTicks) / 1000f).coerceAtLeast(16f) + 10f
  val timelineWidthDp = (durationSec * pps).dp
  val hasClips = seq.tracks.any { it.clips.isNotEmpty() }

  Column(
    modifier = modifier
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder),
  ) {
    // Sleek Modern Timeline Toolbar
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .background(VantaColors.PanelHeader)
        .border(0.5.dp, VantaColors.HairlineBorder)
        .padding(horizontal = 6.dp),
    ) {
      val availableLaneWidth = (maxWidth - TrackHeaderWidth).value.coerceAtLeast(120f)
      Row(
        modifier = Modifier
          .fillMaxSize()
          .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        TimelineToolPill(
          icon = Icons.Default.ContentCut,
          label = "Split",
          tag = "timeline_split_button",
          onClick = onSplitAtPlayhead,
        )
        TimelineToolPill(
          icon = Icons.Default.ContentCopy,
          label = "Dup",
          tag = "timeline_duplicate_button",
          enabled = state.selectedClipIds.isNotEmpty(),
          onClick = onDuplicateSelected,
        )
        TimelineToolPill(
          icon = Icons.Default.Delete,
          label = "Del",
          tag = "timeline_delete_button",
          enabled = state.selectedClipIds.isNotEmpty(),
          onClick = { onDeleteSelected(false) },
        )
        TimelineToolPill(
          icon = Icons.Default.DeleteSweep,
          label = "Ripple",
          tag = "timeline_ripple_button",
          enabled = state.selectedClipIds.isNotEmpty(),
          onClick = { onDeleteSelected(true) },
        )
        TimelineToolPill(
          icon = Icons.Default.Anchor,
          label = "Snap",
          tag = "timeline_snap_button",
          active = state.snapEnabled,
          onClick = onToggleSnap,
        )

        // Compact Tracks / Markers / Group Overflow
        Box {
          TimelineToolPill(
            icon = Icons.Default.MoreHoriz,
            label = "Track",
            tag = "timeline_more_button",
            onClick = { moreMenuOpen = true },
          )
          DropdownMenu(
            expanded = moreMenuOpen,
            onDismissRequest = { moreMenuOpen = false },
            modifier = Modifier
              .background(VantaColors.PanelHeader)
              .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(4.dp)),
          ) {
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

        Spacer(Modifier.width(2.dp))

        TimelineToolPill(
          icon = Icons.Default.ZoomOut,
          label = "",
          tag = "timeline_zoom_out",
          onClick = { onZoom(0.75f) },
        )
        TimelineToolPill(
          icon = Icons.Default.ZoomIn,
          label = "",
          tag = "timeline_zoom_in",
          onClick = { onZoom(1.33f) },
        )
        TimelineToolPill(
          icon = Icons.Default.FitScreen,
          label = "Fit",
          tag = "timeline_zoom_fit",
          onClick = { onFitSequence(availableLaneWidth) },
        )
      }
    }

    // Track Headers + Scrollable Ruler/Lanes
    Row(modifier = Modifier.fillMaxSize()) {
      // Narrow Clean Left Track Headers Column
      Column(
        modifier = Modifier
          .width(TrackHeaderWidth)
          .fillMaxHeight()
          .background(VantaColors.PanelSurface)
          .border(0.5.dp, VantaColors.HairlineBorder),
      ) {
        // Timecode / Tracks Corner
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(RulerHeight)
            .background(VantaColors.PanelHeader)
            .border(0.5.dp, VantaColors.HairlineBorder),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${seq.frameRate.nominalFps}fps",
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
              onToggleSolo = { onToggleTrackSolo(track.id) },
              onToggleLock = { onToggleTrackLock(track.id) },
              onToggleVisible = { onToggleTrackVisibility(track.id) },
            )
          }
        }
      }

      // Right Scrollable Ruler + Tracks + Playhead Needle
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .background(VantaColors.OledBlack)
          .horizontalScroll(horizontalScroll)
          .clipToBounds(),
      ) {
        val playheadXpx = with(density) {
          ((Timebase.ticksToMillis(state.playheadTicks) / 1000f) * pps).dp.toPx()
        }

        Column(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
          // Time Ruler with Seconds Labels, Scrubbing & Markers
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(RulerHeight)
              .background(VantaColors.PanelHeader)
              .border(0.5.dp, VantaColors.HairlineBorder)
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
              val majorStepSec = when {
                pps >= 160f -> 1
                pps >= 70f -> 2
                pps >= 35f -> 5
                else -> 10
              }
              val totalSec = durationSec.toInt()
              for (s in 0..totalSec) {
                val x = s * pxPerSec
                val isMajor = s % majorStepSec == 0
                drawLine(
                  color = if (isMajor) VantaColors.SilverSecondary.copy(alpha = 0.7f) else VantaColors.HairlineBorder,
                  start = Offset(x, if (isMajor) size.height * 0.56f else size.height * 0.74f),
                  end = Offset(x, size.height),
                  strokeWidth = if (isMajor) 1.4f else 1f,
                )
                if (isMajor && x < size.width - 18f) {
                  val label = "${s}s"
                  val result = textMeasurer.measure(
                    text = label,
                    style = VantaMonoSmallStyle.copy(color = VantaColors.SilverMuted),
                  )
                  drawText(
                    textLayoutResult = result,
                    topLeft = Offset(x + 3.dp.toPx(), 2.dp.toPx()),
                  )
                }
              }

              // Sequence Markers on Ruler
              seq.markers.forEach { marker ->
                val mx = (Timebase.ticksToMillis(marker.tick) / 1000f) * pxPerSec
                drawCircle(
                  color = VantaColors.MarkerAmber,
                  radius = 3.5.dp.toPx(),
                  center = Offset(mx, 8.dp.toPx()),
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
                val laneBg = if (track.type == TrackType.VIDEO) {
                  VantaColors.StudioCanvas
                } else {
                  Color(0xFF06080A)
                }
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(track.heightDp.dp)
                    .background(laneBg)
                    .border(0.5.dp, VantaColors.HairlineBorder.copy(alpha = 0.65f))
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
                }
              }
            }

            if (!hasClips) {
              Text(
                text = "Tap + Import above to drop videos or photos here",
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverMuted,
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(start = 18.dp, top = 22.dp),
              )
            }
          }
        }

        // Sleek Full-Height Playhead Needle + Rounded Handle Pill
        Canvas(
          modifier = Modifier
            .fillMaxHeight()
            .width(timelineWidthDp),
        ) {
          drawLine(
            color = VantaColors.PlayheadNeedle,
            start = Offset(playheadXpx, 0f),
            end = Offset(playheadXpx, size.height),
            strokeWidth = 2.dp.toPx(),
          )
          val capW = 12.dp.toPx()
          val capH = 10.dp.toPx()
          drawRoundRect(
            color = VantaColors.PlayheadNeedle,
            topLeft = Offset(playheadXpx - capW / 2f, 1.dp.toPx()),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
          )
        }
      }
    }
  }
}

@Composable
private fun TrackHeaderCell(
  track: TimelineTrack,
  onToggleMute: () -> Unit,
  onToggleSolo: () -> Unit,
  onToggleLock: () -> Unit,
  onToggleVisible: () -> Unit,
) {
  val accentColor = if (track.type == TrackType.VIDEO) VantaColors.VideoClipBorder else VantaColors.AudioClipBorder

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(track.heightDp.dp)
      .background(VantaColors.PanelSurface)
      .border(0.5.dp, VantaColors.HairlineBorder.copy(alpha = 0.7f))
      .padding(horizontal = 4.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Box(
      modifier = Modifier
        .width(3.dp)
        .fillMaxHeight()
        .clip(RoundedCornerShape(2.dp))
        .background(accentColor),
    )

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(3.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = track.name,
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverPrimary,
      )

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (track.type == TrackType.VIDEO) {
          TrackToggleIcon(
            active = !track.isVisible,
            icon = if (track.isVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
            desc = "Toggle Track Visibility",
            activeColor = VantaColors.WarningRed,
            onClick = onToggleVisible,
          )
        } else {
          TrackToggleIcon(
            active = track.isMuted,
            icon = if (track.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
            desc = "Toggle Track Mute",
            activeColor = VantaColors.WarningRed,
            onClick = onToggleMute,
          )
        }
        TrackToggleIcon(
          active = track.isLocked,
          icon = if (track.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
          desc = "Toggle Track Lock",
          activeColor = VantaColors.MarkerAmber,
          onClick = onToggleLock,
        )
      }
    }
  }
}

@Composable
private fun TrackToggleIcon(
  active: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  desc: String,
  activeColor: Color,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(20.dp)
      .clip(RoundedCornerShape(4.dp))
      .background(if (active) activeColor.copy(alpha = 0.22f) else VantaColors.ControlSurface)
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = desc,
      tint = if (active) activeColor else VantaColors.SilverSecondary,
      modifier = Modifier.size(12.dp),
    )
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
  val widthDp = (durSec * pps).coerceAtLeast(24f)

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
  val borderColor = if (isSelected) VantaColors.SilverPrimary else accentColor.copy(alpha = 0.7f)

  val baseXPx = with(density) { baseXDp.dp.toPx() }
  val shape = RoundedCornerShape(6.dp)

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
      .border(if (isSelected) 1.5.dp else 1.dp, borderColor, shape)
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
    // Background visual: cached thumbnail or waveform bars
    if (clip.trackType == TrackType.VIDEO && asset?.thumbnailPath != null && File(asset.thumbnailPath).exists()) {
      AsyncImage(
        model = File(asset.thumbnailPath),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = 0.38f,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (clip.trackType == TrackType.AUDIO && asset != null && asset.waveformPeaks.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 5.dp, horizontal = 3.dp)) {
        val peaks = asset.waveformPeaks
        val step = size.width / peaks.size.coerceAtLeast(1)
        val midY = size.height / 2f
        peaks.forEachIndexed { idx, amp ->
          val h = (amp * size.height * 0.85f).coerceAtLeast(2.5f)
          val x = idx * step + step / 2f
          drawLine(
            color = VantaColors.AudioClipBorder.copy(alpha = 0.82f),
            start = Offset(x, midY - h / 2f),
            end = Offset(x, midY + h / 2f),
            strokeWidth = (step * 0.56f).coerceAtLeast(1.4f),
          )
        }
      }
    }

    // Crisp colored top bar
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(2.dp)
        .align(Alignment.TopCenter)
        .background(accentColor),
    )

    // Clip Title & Badges over translucent pill for clean readability
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 4.dp),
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
          .background(Color.Black.copy(alpha = 0.52f), RoundedCornerShape(3.dp))
          .padding(horizontal = 4.dp, vertical = 1.dp),
      )
      if (clip.effects.isNotEmpty()) {
        Text(
          text = "FX·${clip.effects.size}",
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
          modifier = Modifier
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
      }
      if (clip.speed != 1.0f) {
        Text(
          text = "%.1fx".format(clip.speed),
          style = VantaMonoSmallStyle,
          color = VantaColors.KeyframeDiamond,
          modifier = Modifier
            .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
            .padding(horizontal = 3.dp, vertical = 1.dp),
        )
      }
    }

    // Keyframe diamonds along bottom edge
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

    // Touch-friendly Trim Handles with visual pill grips when selected
    if (!track.isLocked) {
      var trimInDragPx by remember(clip.id) { mutableFloatStateOf(0f) }
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .width(14.dp)
          .fillMaxHeight()
          .background(if (isSelected) VantaColors.SilverPrimary.copy(alpha = 0.22f) else Color.Transparent)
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
              .width(3.dp)
              .height(20.dp)
              .clip(CircleShape)
              .background(VantaColors.SilverPrimary),
          )
        }
      }

      var trimOutDragPx by remember(clip.id) { mutableFloatStateOf(0f) }
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .width(14.dp)
          .fillMaxHeight()
          .background(if (isSelected) VantaColors.SilverPrimary.copy(alpha = 0.22f) else Color.Transparent)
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
              .width(3.dp)
              .height(20.dp)
              .clip(CircleShape)
              .background(VantaColors.SilverPrimary),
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
    else -> VantaColors.StudioCanvas
  }
  val contentColor = when {
    !enabled -> VantaColors.SilverMuted.copy(alpha = 0.4f)
    active -> VantaColors.AccentBlue
    else -> VantaColors.SilverPrimary
  }
  Row(
    modifier = Modifier
      .height(25.dp)
      .clip(RoundedCornerShape(4.dp))
      .background(bg)
      .border(1.dp, if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(4.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = if (label.isEmpty()) 6.dp else 7.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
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
        style = VantaMonoSmallStyle,
        color = contentColor,
      )
    }
  }
}
