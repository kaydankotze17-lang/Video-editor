package com.example.vanta.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.DeviceCapabilities
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.media.StockClipCatalogItem
import com.example.vanta.engine.audio.AudioStudioFilter
import com.example.vanta.engine.fx.OverlayPresetDefinition
import com.example.vanta.ui.viewmodel.LeftPanelTab
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.io.File

@Composable
fun MediaBrowserPanel(
  state: VantaStudioUiState,
  onSelectTab: (LeftPanelTab) -> Unit,
  onImportVisualMedia: () -> Unit,
  onImportAudio: () -> Unit,
  onSelectAsset: (String) -> Unit,
  onAppendAssetToTimeline: (MediaAsset) -> Unit,
  onAddMarkerAtPlayhead: () -> Unit,
  onSeekToMarker: (Long) -> Unit,
  onRemoveMarker: (String) -> Unit,
  onOpenRoadmap: () -> Unit,
  onSelectAudioCategory: (com.example.vanta.data.audio.VantaAudioCategory) -> Unit = {},
  onToggleAudioFavorite: (String) -> Unit = {},
  onAddLibraryTrack: (com.example.vanta.data.audio.VantaLibraryTrack) -> Unit = {},
  onBeatDetection: () -> Unit = {},
  onSceneDetection: () -> Unit = {},
  onMotionTracking: () -> Unit = {},
  onAutoReframe: () -> Unit = {},
  onColorMatch: () -> Unit = {},
  onAudioCleanup: () -> Unit = {},
  onUpdateQuality: ((com.example.vanta.core.model.QualityEnhancementSettings) -> com.example.vanta.core.model.QualityEnhancementSettings) -> Unit = {},
  onRelinkAsset: (String) -> Unit = {},
  onAddOverlayClip: (OverlayPresetDefinition) -> Unit = {},
  onUpdateOverlayStyle: (Long?, BlendMode?) -> Unit = { _, _ -> },
  onStartRecording: () -> Unit = {},
  onStopRecordingAndAdd: () -> Unit = {},
  onSynthesizeTts: (String, Float, Float) -> Unit = { _, _, _ -> },
  onExtractVideoAudio: () -> Unit = {},
  onApplyDspFilter: (AudioStudioFilter, Float) -> Unit = { _, _ -> },
  onToggleFavoriteStock: (String) -> Unit = {},
  onAddStockClip: (StockClipCatalogItem) -> Unit = {},
  musicHubContent: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .background(VantaColors.PanelSurface),
  ) {
    // Panel tab header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(38.dp)
        .background(VantaColors.PanelHeader)
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      LeftPanelTab.entries.forEach { tab ->
        val selected = state.leftTab == tab
        val tabBg by animateColorAsState(if (selected) VantaColors.SilverPrimary else VantaColors.ControlSurface, tween(140), label = "left_tab_bg")
        val tabBorder by animateColorAsState(if (selected) VantaColors.SilverPrimary else VantaColors.HairlineBorder, tween(140), label = "left_tab_border")
        val tabFg by animateColorAsState(if (selected) VantaColors.DeepInk else VantaColors.SilverSecondary, tween(140), label = "left_tab_fg")
        Box(
          modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tabBg)
            .border(1.dp, tabBorder, RoundedCornerShape(10.dp))
            .clickable { onSelectTab(tab) }
            .padding(horizontal = 10.dp)
            .testTag("left_tab_${tab.name.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = tab.label,
            style = VantaMonoSmallStyle,
            color = tabFg,
          )
        }
      }
    }

    if (state.isImportingMedia) {
      LinearProgressIndicator(
        modifier = Modifier
          .fillMaxWidth()
          .height(2.dp),
        color = VantaColors.AccentBlue,
        trackColor = VantaColors.StudioCanvas,
      )
    }

    AnimatedContent(
      targetState = state.leftTab,
      transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
      label = "left_tab_content",
      modifier = Modifier.weight(1f).fillMaxWidth(),
    ) { tab ->
      when (tab) {
        LeftPanelTab.MEDIA -> MediaPoolContent(
          assets = state.project.mediaPool,
          selectedMediaId = state.selectedMediaId,
          missingAssetIds = state.missingMediaAssetIds,
          onImportVisualMedia = onImportVisualMedia,
          onImportAudio = onImportAudio,
          onSelectAsset = onSelectAsset,
          onAppendAssetToTimeline = onAppendAssetToTimeline,
          onRelinkAsset = onRelinkAsset,
        )
        LeftPanelTab.OVERLAYS -> OverlayLibrarySheetPanel(
          selectedClip = state.primarySelectedClip,
          onAddOverlayClip = onAddOverlayClip,
          onUpdateOverlayStyle = onUpdateOverlayStyle,
          modifier = Modifier.fillMaxSize(),
        )
        LeftPanelTab.CLIPS -> ClipsStudioBrowserPanel(
          favoriteStockIds = state.favoriteStockClipIds,
          onToggleFavoriteStock = onToggleFavoriteStock,
          onAddStockClip = onAddStockClip,
          modifier = Modifier.fillMaxSize(),
        )
        LeftPanelTab.AUDIO -> VantaAudioPanel(
          state = state,
          onSelectCategory = onSelectAudioCategory,
          onToggleFavorite = onToggleAudioFavorite,
          onAddLibraryTrack = onAddLibraryTrack,
          onImportAudio = onImportAudio,
          onStartRecording = onStartRecording,
          onStopRecordingAndAdd = onStopRecordingAndAdd,
          onSynthesizeTts = onSynthesizeTts,
          onExtractVideoAudio = onExtractVideoAudio,
          onApplyDspFilter = onApplyDspFilter,
          musicHubContent = musicHubContent,
          modifier = Modifier.fillMaxSize(),
        )
        LeftPanelTab.MARKERS -> MarkersListContent(
          markers = state.project.activeSequence.markers,
          rate = state.project.activeSequence.frameRate,
          onAddMarkerAtPlayhead = onAddMarkerAtPlayhead,
          onSeekToMarker = onSeekToMarker,
          onRemoveMarker = onRemoveMarker,
        )
        LeftPanelTab.AI -> VantaAiToolsPanel(
          state = state,
          onBeatDetection = onBeatDetection,
          onSceneDetection = onSceneDetection,
          onMotionTracking = onMotionTracking,
          onAutoReframe = onAutoReframe,
          onColorMatch = onColorMatch,
          onAudioCleanup = onAudioCleanup,
          onUpdateQuality = onUpdateQuality,
          modifier = Modifier.fillMaxSize(),
        )
        LeftPanelTab.SYSTEM -> SystemCapabilitiesContent(
          capabilities = state.deviceCapabilities,
          onOpenRoadmap = onOpenRoadmap,
        )
      }
    }
  }
}

@Composable
private fun MediaPoolContent(
  assets: List<MediaAsset>,
  selectedMediaId: String?,
  missingAssetIds: Set<String>,
  onImportVisualMedia: () -> Unit,
  onImportAudio: () -> Unit,
  onSelectAsset: (String) -> Unit,
  onAppendAssetToTimeline: (MediaAsset) -> Unit,
  onRelinkAsset: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      CompactStudioAction(
        icon = Icons.Default.VideoLibrary,
        label = "Import Video / Photo",
        onClick = onImportVisualMedia,
        modifier = Modifier
          .weight(1f)
          .testTag("import_media_button"),
      )
      CompactStudioAction(
        icon = Icons.Default.AudioFile,
        label = "Import Audio",
        onClick = onImportAudio,
        modifier = Modifier
          .weight(1f)
          .testTag("import_audio_button"),
      )
    }

    if (assets.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Default.VideoFile,
            contentDescription = null,
            tint = VantaColors.SilverMuted,
            modifier = Modifier.size(26.dp),
          )
          Text(
            text = "Media Pool Empty",
            style = MaterialTheme.typography.titleSmall,
            color = VantaColors.SilverSecondary,
          )
          Text(
            text = "Import videos, images, or audio tracks from device storage. Source files remain untouched.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(assets, key = { it.id }) { asset ->
          val isSelected = asset.id == selectedMediaId
          val isMissing = asset.id in missingAssetIds
          MediaAssetRow(
            asset = asset,
            isSelected = isSelected,
            isMissing = isMissing,
            onSelect = { onSelectAsset(asset.id) },
            onAddToTimeline = { onAppendAssetToTimeline(asset) },
            onRelink = { onRelinkAsset(asset.id) },
          )
        }
      }
    }
  }
}

@Composable
private fun MediaAssetRow(
  asset: MediaAsset,
  isSelected: Boolean,
  isMissing: Boolean,
  onSelect: () -> Unit,
  onAddToTimeline: () -> Unit,
  onRelink: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isSelected) VantaColors.ControlSurfaceHover else VantaColors.StudioCanvas)
      .border(
        1.dp,
        when {
          isMissing -> VantaColors.MarkerAmber
          isSelected -> VantaColors.AccentBlue
          else -> VantaColors.HairlineBorder
        },
        RoundedCornerShape(10.dp),
      )
      .clickable(onClick = onSelect)
      .padding(5.dp)
      .testTag("media_asset_${asset.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Thumbnail or audio waveform badge
    Box(
      modifier = Modifier
        .size(width = 48.dp, height = 32.dp)
        .background(VantaColors.AppBackground, RoundedCornerShape(8.dp))
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp)),
      contentAlignment = Alignment.Center,
    ) {
      if (asset.thumbnailPath != null && File(asset.thumbnailPath).exists()) {
        AsyncImage(
          model = File(asset.thumbnailPath),
          contentDescription = asset.displayName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else if (asset.type == MediaType.AUDIO) {
        if (asset.waveformPeaks.isNotEmpty()) {
          Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            val step = size.width / asset.waveformPeaks.size
            val midY = size.height / 2f
            asset.waveformPeaks.forEachIndexed { idx, amp ->
              val h = (amp * size.height * 0.8f).coerceAtLeast(2f)
              val x = idx * step + step / 2f
              drawLine(
                color = VantaColors.AudioClipBorder,
                start = Offset(x, midY - h / 2f),
                end = Offset(x, midY + h / 2f),
                strokeWidth = (step * 0.65f).coerceAtLeast(1f),
              )
            }
          }
        } else {
          Icon(
            imageVector = Icons.Default.AudioFile,
            contentDescription = "Audio Asset",
            tint = VantaColors.AudioClipBorder,
            modifier = Modifier.size(16.dp),
          )
        }
      } else {
        Icon(
          imageVector = Icons.Default.Image,
          contentDescription = "Visual Asset",
          tint = VantaColors.SilverMuted,
          modifier = Modifier.size(16.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = asset.displayName,
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val meta = when (asset.type) {
        MediaType.VIDEO ->
          "${Timebase.formatCompactDuration(asset.durationTicks)} · ${asset.width}×${asset.height}"
        MediaType.IMAGE ->
          "${asset.width}×${asset.height} · Still"
        MediaType.AUDIO ->
          "${Timebase.formatCompactDuration(asset.durationTicks)} · ${asset.sampleRateHz / 1000}kHz"
      }
      Text(
        text = if (isMissing) "OFFLINE · $meta" else meta,
        style = VantaMonoSmallStyle,
        color = if (isMissing) VantaColors.MarkerAmber else VantaColors.SilverMuted,
        maxLines = 1,
      )
    }

    if (isMissing) {
      Box(
        modifier = Modifier
          .height(30.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.MarkerAmber.copy(alpha = 0.16f))
          .border(1.dp, VantaColors.MarkerAmber, RoundedCornerShape(8.dp))
          .clickable(onClick = onRelink)
          .padding(horizontal = 8.dp)
          .testTag("relink_asset_${asset.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Text("Relink", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
      }
    }

    IconButton(
      onClick = onAddToTimeline,
      modifier = Modifier
        .size(32.dp)
        .background(VantaColors.ControlSurface, RoundedCornerShape(8.dp))
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
        .testTag("add_to_timeline_${asset.id}"),
    ) {
      Icon(
        imageVector = Icons.Default.Add,
        contentDescription = "Add to Timeline",
        tint = VantaColors.SilverPrimary,
        modifier = Modifier.size(15.dp),
      )
    }
  }
}

@Composable
private fun MarkersListContent(
  markers: List<TimelineMarker>,
  rate: com.example.vanta.core.time.RationalRate,
  onAddMarkerAtPlayhead: () -> Unit,
  onSeekToMarker: (Long) -> Unit,
  onRemoveMarker: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxSize().padding(6.dp)) {
    CompactStudioAction(
      icon = Icons.Default.BookmarkAdd,
      label = "Add Marker @ Playhead",
      onClick = onAddMarkerAtPlayhead,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("add_marker_panel_button"),
    )
    Spacer(Modifier.height(6.dp))
    if (markers.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = "No sequence markers yet.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(markers, key = { it.id }) { marker ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(VantaColors.StudioCanvas)
              .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
              .clickable { onSeekToMarker(marker.tick) }
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              modifier = Modifier
                .size(7.dp)
                .background(VantaColors.MarkerAmber, RoundedCornerShape(1.dp)),
            )
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = marker.label,
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverPrimary,
              )
              Text(
                text = Timebase.formatTimecode(marker.tick, rate),
                style = VantaMonoSmallStyle,
                color = VantaColors.SilverMuted,
              )
            }
            IconButton(
              onClick = { onRemoveMarker(marker.id) },
              modifier = Modifier.size(28.dp),
            ) {
              Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete Marker",
                tint = VantaColors.SilverMuted,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SystemCapabilitiesContent(
  capabilities: DeviceCapabilities?,
  onOpenRoadmap: () -> Unit,
) {
  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    item {
      Text(
        text = "DEVICE CAPABILITIES",
        style = MaterialTheme.typography.labelSmall,
        color = VantaColors.AccentBlue,
      )
    }
    if (capabilities != null) {
      item {
        CapabilityRow("Device", capabilities.deviceModel)
        CapabilityRow("Android API", "${capabilities.androidApiLevel}")
        CapabilityRow("CPU / RAM", "${capabilities.cpuCores} cores · ${capabilities.totalRamMb} MB")
        CapabilityRow("OpenGL ES 3.0", if (capabilities.supportsOpenGlEs3) "Supported" else "Fallback ES 2.0")
        CapabilityRow("HEVC Encode", if (capabilities.supportsHevcEncode) "Hardware" else "H.264 Baseline")
        CapabilityRow("Rec. Preview", capabilities.maxRecommendedPreviewResolution.label)
      }
      if (capabilities.hardwareVideoDecoders.isNotEmpty()) {
        item {
          Spacer(Modifier.height(4.dp))
          Text(
            text = "HW VIDEO DECODERS",
            style = MaterialTheme.typography.labelSmall,
            color = VantaColors.SilverSecondary,
          )
          capabilities.hardwareVideoDecoders.forEach { dec ->
            Text(
              text = "• $dec",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
    item {
      Spacer(Modifier.height(4.dp))
      CompactStudioAction(
        icon = Icons.Default.VideoLibrary,
        label = "View Architecture & Roadmap",
        onClick = onOpenRoadmap,
        modifier = Modifier.fillMaxWidth(),
      )
    }
  }
}

@Composable
private fun CapabilityRow(label: String, value: String) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    Text(text = value, style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
  }
}

@Composable
fun CompactStudioAction(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .height(38.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(VantaColors.ControlSurface)
      .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = VantaColors.SilverPrimary,
      modifier = Modifier.size(14.dp),
    )
    Spacer(Modifier.width(5.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = VantaColors.SilverPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
