package com.example.vanta.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ExportCodec
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.ExportFormat
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.QualityEnhancementSettings
import com.example.vanta.data.audio.VantaAudioCategory
import com.example.vanta.data.audio.VantaAudioLibrary
import com.example.vanta.data.audio.VantaLibraryTrack
import com.example.vanta.engine.audio.AudioStudioFilter
import com.example.vanta.engine.export.VantaGifExporter
import com.example.vanta.engine.fx.FxCatalogEntry
import com.example.vanta.engine.fx.SignaturePresetDefinition
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun FxBrowserPanel(
  state: VantaStudioUiState,
  onAddFx: (FxCatalogEntry) -> Unit,
  onApplySignaturePreset: (SignaturePresetDefinition) -> Unit,
  onToggleFavoriteFx: (String) -> Unit,
  onUpdateEffect: (String, (ClipEffectItem) -> ClipEffectItem) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onMoveEffect: (String, Int) -> Unit,
  onCopyStack: () -> Unit,
  onPasteStack: () -> Unit,
  onImportLut: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<FxCategory?>(null) }
  var showFavoritesOnly by remember { mutableStateOf(false) }
  var showActiveStackOnly by remember { mutableStateOf(false) }
  val clip = state.primarySelectedClip
  val compiled = remember(clip) {
    if (clip != null) NodeCompositorEngine.compileGraphToEffects(clip) else emptyList()
  }
  val activeFxIds = remember(compiled) { compiled.filter { it.isEnabled }.map { it.fxId }.toSet() }

  val filtered = remember(searchQuery, selectedCategory, showFavoritesOnly, state.favoriteFxIds) {
    VantaFxCatalog.allEffects.filter { fx ->
      val matchesSearch = searchQuery.isBlank() ||
        fx.name.contains(searchQuery, ignoreCase = true) ||
        fx.description.contains(searchQuery, ignoreCase = true)
      val matchesCat = selectedCategory == null || fx.category == selectedCategory
      val matchesFav = !showFavoritesOnly || fx.fxId in state.favoriteFxIds
      matchesSearch && matchesCat && matchesFav
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Search + Active Stack toggle + Import .cube LUT
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search 60 FX...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(14.dp)) },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.ActiveBorder,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedContainerColor = VantaColors.StudioCanvas,
          unfocusedContainerColor = VantaColors.StudioCanvas,
          focusedTextColor = VantaColors.SilverPrimary,
          unfocusedTextColor = VantaColors.SilverPrimary,
        ),
        modifier = Modifier.weight(1f).height(48.dp),
      )
      StudioChoiceChip("Favs", showFavoritesOnly) { showFavoritesOnly = !showFavoritesOnly }
      StudioChoiceChip("Active (${compiled.size})", showActiveStackOnly) {
        showActiveStackOnly = !showActiveStackOnly
      }
      StudioChoiceChip("+ LUT", false, onClick = onImportLut)
    }

    if (showActiveStackOnly) {
      // Active Stack Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("IMPORTED CLIP EFFECTS (${compiled.size})", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          StudioChoiceChip("Copy", false, onClick = onCopyStack)
          StudioChoiceChip("Paste", false, onClick = onPasteStack)
        }
      }

      if (compiled.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(VantaColors.StudioCanvas, RoundedCornerShape(10.dp))
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .padding(16.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "No effects imported on this clip yet. Switch off 'Active' and tap any effect to import it.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          items(compiled, key = { it.id }) { fx ->
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(VantaColors.StudioCanvas, RoundedCornerShape(10.dp))
                .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = fx.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = if (fx.isEnabled) VantaColors.SilverPrimary else VantaColors.SilverMuted,
                  modifier = Modifier.weight(1f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                if (fx.sourceNodeId == null) {
                  IconButton(onClick = { onMoveEffect(fx.id, -1) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = VantaColors.SilverSecondary, modifier = Modifier.size(14.dp))
                  }
                  IconButton(onClick = { onMoveEffect(fx.id, 1) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = VantaColors.SilverSecondary, modifier = Modifier.size(14.dp))
                  }
                  IconButton(onClick = { onRemoveEffect(fx.id) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Remove FX", tint = VantaColors.WarningRed, modifier = Modifier.size(14.dp))
                  }
                }
              }
              if (fx.sourceNodeId == null) {
                CompactSlider("Intensity", "${(fx.intensity * 100).toInt()}%", fx.intensity, 0f..1f) { v ->
                  onUpdateEffect(fx.id) { it.copy(intensity = v) }
                }
              }
            }
          }
        }
      }
    } else {
      // 1-Tap Signature Combos
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        VantaFxCatalog.signaturePresets.forEach { sig ->
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(VantaColors.AccentBlueMuted.copy(alpha = 0.75f))
              .border(1.dp, VantaColors.AccentBlue, RoundedCornerShape(10.dp))
              .clickable { onApplySignaturePreset(sig) }
              .padding(horizontal = 9.dp, vertical = 5.dp),
          ) {
            Text("+ ${sig.name}", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
          }
        }
      }

      // Category Filter Chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        StudioChoiceChip("All (60)", selectedCategory == null) { selectedCategory = null }
        FxCategory.entries.forEach { cat ->
          StudioChoiceChip(cat.label, selectedCategory == cat) { selectedCategory = cat }
        }
      }

      // Effect List: Tap anywhere on card to immediately import/toggle onto the clip
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        items(filtered, key = { it.fxId }) { entry ->
          val isFav = entry.fxId in state.favoriteFxIds
          val isImported = entry.fxId in activeFxIds
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(if (isImported) VantaColors.AccentBlueMuted.copy(alpha = 0.55f) else VantaColors.StudioCanvas)
              .border(
                1.dp,
                if (isImported) VantaColors.AccentBlue else VantaColors.HairlineBorder,
                RoundedCornerShape(10.dp),
              )
              .clickable { onAddFx(entry) }
              .padding(horizontal = 8.dp, vertical = 7.dp)
              .testTag("fx_item_${entry.fxId}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = entry.name,
                style = MaterialTheme.typography.titleSmall,
                color = VantaColors.SilverPrimary,
              )
              Text(
                text = entry.description,
                style = VantaMonoSmallStyle,
                color = VantaColors.SilverMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(onClick = { onToggleFavoriteFx(entry.fxId) }, modifier = Modifier.size(28.dp)) {
              Icon(
                imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Favorite Effect",
                tint = if (isFav) VantaColors.PlayheadNeedle else VantaColors.SilverMuted,
                modifier = Modifier.size(14.dp),
              )
            }
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (isImported) VantaColors.SavedGreen.copy(alpha = 0.2f) else VantaColors.ControlSurface)
                .border(
                  1.dp,
                  if (isImported) VantaColors.SavedGreen else VantaColors.ActiveBorder,
                  RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
              Text(
                text = if (isImported) "ADDED ✓" else "IMPORT",
                style = VantaMonoSmallStyle,
                color = if (isImported) VantaColors.SavedGreen else VantaColors.AccentBlue,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun VantaAudioPanel(
  state: VantaStudioUiState,
  onSelectCategory: (VantaAudioCategory) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onAddLibraryTrack: (VantaLibraryTrack) -> Unit,
  onImportAudio: () -> Unit,
  onStartRecording: () -> Unit = {},
  onStopRecordingAndAdd: () -> Unit = {},
  onSynthesizeTts: (String, Float, Float) -> Unit = { _, _, _ -> },
  onExtractVideoAudio: () -> Unit = {},
  onApplyDspFilter: (AudioStudioFilter, Float) -> Unit = { _, _ -> },
  musicHubContent: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var voiceStudioMode by remember { mutableStateOf(false) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StudioChoiceChip(
        label = "Music Hub",
        selected = !voiceStudioMode,
        modifier = Modifier.testTag("audio_mode_stock"),
      ) { voiceStudioMode = false }
      StudioChoiceChip(
        label = "Voice & DSP",
        selected = voiceStudioMode,
        modifier = Modifier.testTag("audio_mode_voice_studio"),
      ) { voiceStudioMode = true }
      Spacer(Modifier.weight(1f))
      StudioChoiceChip("+ Device Audio", false, onClick = onImportAudio)
    }

    if (voiceStudioMode) {
      AudioVoiceStudioSection(
        state = state,
        isRecording = state.audioStudioIsRecording,
        micLevel = state.audioStudioMicLevel,
        onStartRecording = onStartRecording,
        onStopRecordingAndAdd = onStopRecordingAndAdd,
        onSynthesizeTts = onSynthesizeTts,
        onExtractVideoAudio = onExtractVideoAudio,
        onApplyDspFilter = onApplyDspFilter,
        modifier = Modifier.fillMaxSize(),
      )
    } else if (musicHubContent != null) {
      Box(modifier = Modifier.fillMaxSize()) {
        musicHubContent()
      }
    } else {
      MusicLibraryHubPanel(
        state = state,
        musicPlayer = null,
        onToggleFavorite = onToggleFavorite,
        onPreviewTrack = {},
        onTogglePreviewPlayPause = {},
        onSeekPreview = {},
        onSetPreviewVolume = {},
        onStopPreview = {},
        onAddApprovedTrack = {},
        onImportDeviceAudio = onImportAudio,
        onSignIn = {},
        onSignOut = {},
        onLaunchSubmissionAudioPicker = {},
        onLaunchSubmissionCoverPicker = {},
        onClearSubmissionPickedFiles = {},
        onSaveArtistProfile = { _, _, _, _, _ -> },
        onSubmitOrResubmitMusic = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
        onSubmitCopyrightComplaint = { _, _, _, _, _ -> },
        onMarkNotificationRead = {},
        onReviewSubmissionAsAdmin = { _, _, _, _, _ -> },
        onUpdateTrackAsAdmin = { _, _, _, _ -> },
        onSetArtistModerationAsAdmin = { _, _, _ -> },
        onResolveComplaintAsAdmin = { _, _, _ -> },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

@Composable
fun VantaAiToolsPanel(
  state: VantaStudioUiState,
  onBeatDetection: () -> Unit,
  onSceneDetection: () -> Unit,
  onMotionTracking: () -> Unit,
  onAutoReframe: () -> Unit,
  onColorMatch: () -> Unit,
  onAudioCleanup: () -> Unit,
  onUpdateQuality: ((QualityEnhancementSettings) -> QualityEnhancementSettings) -> Unit,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("NERD MOTION ON-DEVICE ASSIST", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
      if (state.isRunningAiTask) {
        Text("ANALYZING...", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
      }
    }

    if (state.isRunningAiTask) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp), color = VantaColors.AccentBlue)
    }

    if (clip == null) {
      Text("Select a clip on the timeline to run AI Beat Detection, Scene Cuts, Motion Tracking, Reframe, Color Match, or Audio Cleanup.", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    } else {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CompactStudioAction(Icons.Default.AutoFixHigh, "Beat Markers", onBeatDetection, Modifier.weight(1f))
        CompactStudioAction(Icons.Default.AutoFixHigh, "Scene Cuts", onSceneDetection, Modifier.weight(1f))
        CompactStudioAction(Icons.Default.AutoFixHigh, "Motion Track", onMotionTracking, Modifier.weight(1f))
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CompactStudioAction(Icons.Default.AutoFixHigh, "Auto Reframe", onAutoReframe, Modifier.weight(1f))
        CompactStudioAction(Icons.Default.AutoFixHigh, "Color Match", onColorMatch, Modifier.weight(1f))
        CompactStudioAction(Icons.Default.GraphicEq, "Audio Cleanup", onAudioCleanup, Modifier.weight(1f))
      }

      Text("QUALITY ENGINE", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.weight(1f)) {
          CompactSlider("Smart Sharpen", "${(clip.quality.smartSharpen * 100).toInt()}%", clip.quality.smartSharpen, 0f..1f) { v ->
            onUpdateQuality { it.copy(smartSharpen = v) }
          }
          CompactSlider("Detail Enhance", "${(clip.quality.detailEnhance * 100).toInt()}%", clip.quality.detailEnhance, 0f..1f) { v ->
            onUpdateQuality { it.copy(detailEnhance = v) }
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          CompactSlider("Denoise", "${(clip.quality.denoise * 100).toInt()}%", clip.quality.denoise, 0f..1f) { v ->
            onUpdateQuality { it.copy(denoise = v) }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioChoiceChip("Deband", clip.quality.deband) {
              onUpdateQuality { it.copy(deband = !it.deband) }
            }
            StudioChoiceChip("Anti-Alias", clip.quality.antiAlias) {
              onUpdateQuality { it.copy(antiAlias = !it.antiAlias) }
            }
          }
        }
      }
    }
  }
}

@Composable
fun ExportStudioPanel(
  state: VantaStudioUiState,
  onUpdateConfig: ((ExportConfig) -> ExportConfig) -> Unit,
  onStartExport: () -> Unit,
  onCancelExport: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cfg = state.exportConfig
  val prog = state.exportProgress
  val seq = state.project.activeSequence
  val isPortrait = seq.height > seq.width
  val hevcSupported = state.deviceCapabilities?.supportsHevcEncode == true
  val supports4k = ((state.deviceCapabilities?.totalRamMb ?: 0L) >= 4096L) && hevcSupported
  var codecMenuOpen by remember { mutableStateOf(false) }

  val resolutionSteps = remember(supports4k, isPortrait) {
    val base = mutableListOf(
      "480p" to (if (isPortrait) 480 to 854 else 854 to 480),
      "540p" to (if (isPortrait) 540 to 960 else 960 to 540),
      "720p" to (if (isPortrait) 720 to 1280 else 1280 to 720),
      "1080p" to (if (isPortrait) 1080 to 1920 else 1920 to 1080),
    )
    if (supports4k) {
      base += "4K" to (if (isPortrait) 2160 to 3840 else 3840 to 2160)
    }
    base.toList()
  }
  val currentShortSide = min(cfg.width, cfg.height)
  val resIndex = resolutionSteps.indexOfFirst { (_, wh) -> min(wh.first, wh.second) == currentShortSide }
    .takeIf { it >= 0 } ?: (resolutionSteps.size - 1).coerceAtLeast(0)

  val resHint = when (resolutionSteps[resIndex].first) {
    "480p" -> "Compact size — fastest share"
    "540p" -> "Normal definition — uses less space"
    "720p" -> "Standard HD — crisp & light"
    "1080p" -> "Full HD — sharp social quality"
    else -> "Ultra HD — maximum detail"
  }

  val fpsSteps = if (cfg.format == ExportFormat.GIF) {
    listOf(10, 12, 15, 20, 24)
  } else {
    listOf(24, 25, 30, 50, 60)
  }
  val fpsIndex = fpsSteps.indexOfFirst { it == cfg.fps }
    .takeIf { it >= 0 }
    ?: fpsSteps.indices.minByOrNull { kotlin.math.abs(fpsSteps[it] - cfg.fps) }
    ?: 0
  val fpsHint = when {
    fpsSteps[fpsIndex] <= 15 -> "Compact GIF cadence"
    fpsSteps[fpsIndex] <= 25 -> "Cinema cadence"
    fpsSteps[fpsIndex] <= 30 -> "Balanced motion"
    else -> "Smoother playback"
  }

  val bitrateSteps = listOf(5, 10, 20, 50, 100)
  val bitrateIndex = bitrateSteps.indices.minByOrNull { kotlin.math.abs(bitrateSteps[it] - cfg.bitrateMbps) } ?: 1
  val bitrateHint = when (bitrateSteps[bitrateIndex]) {
    5 -> "Light streaming size"
    10 -> "Recommended for this video (10)"
    20 -> "Crisp detail preservation"
    50 -> "High-motion AMV master"
    else -> "Studio archival bitrate"
  }

  val estimatedMb = remember(seq.durationTicks, cfg) {
    VantaGifExporter.estimateOutputSizeMb(seq.durationTicks, cfg)
  }
  val licenceAudit = remember(state.project, state.publishedMusicTracks) {
    VantaAudioLibrary.auditSequenceAudioLicences(state.project, state.publishedMusicTracks)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.AppBackground)
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Top Header Row: Video | GIF tabs + Codec Badge + Cyan Export CTA (Screenshot 4)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        ExportFormat.entries.forEach { fmt ->
          val active = cfg.format == fmt
          Column(
            modifier = Modifier
              .clickable {
                val defaultFps = if (fmt == ExportFormat.GIF && cfg.fps > 24) 15 else if (fmt == ExportFormat.VIDEO && cfg.fps < 24) 60 else cfg.fps
                onUpdateConfig { it.copy(format = fmt, fps = defaultFps) }
              }
              .padding(vertical = 4.dp)
              .testTag("export_tab_${fmt.name.lowercase()}"),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = if (fmt == ExportFormat.VIDEO) "video" else "GIF",
              style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
              ),
              color = if (active) VantaColors.SilverPrimary else VantaColors.SilverMuted,
            )
            Spacer(Modifier.height(4.dp))
            Box(
              modifier = Modifier
                .width(34.dp)
                .height(2.5.dp)
                .clip(CircleShape)
                .background(if (active) VantaColors.CyanAccent else androidx.compose.ui.graphics.Color.Transparent),
            )
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (cfg.format == ExportFormat.VIDEO) {
          Box {
            Row(
              modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(VantaColors.PanelHeader)
                .clickable { codecMenuOpen = true }
                .padding(horizontal = 10.dp)
                .testTag("export_codec_pill"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = if (cfg.codec == ExportCodec.H265) "HEVC" else "H.264",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = VantaColors.SilverPrimary,
              )
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Select Video Codec",
                tint = VantaColors.SilverPrimary,
                modifier = Modifier.size(16.dp),
              )
            }
            DropdownMenu(
              expanded = codecMenuOpen,
              onDismissRequest = { codecMenuOpen = false },
              modifier = Modifier
                .background(VantaColors.PanelHeader)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp)),
            ) {
              DropdownMenuItem(
                text = { Text("H.264 / AVC (Universal)", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { codecMenuOpen = false; onUpdateConfig { it.copy(codec = ExportCodec.H264) } },
              )
              if (hevcSupported) {
                DropdownMenuItem(
                  text = { Text("H.265 / HEVC (High Efficiency)", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                  onClick = { codecMenuOpen = false; onUpdateConfig { it.copy(codec = ExportCodec.H265) } },
                )
              }
            }
          }
        }

        Box(
          modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
              when {
                prog.isExporting -> VantaColors.WarningRed
                !licenceAudit.canExport -> VantaColors.ControlSurface
                else -> VantaColors.CyanAccent
              },
            )
            .clickable {
              if (prog.isExporting) onCancelExport() else onStartExport()
            }
            .padding(horizontal = 16.dp)
            .testTag("export_cta_button"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = if (prog.isExporting) "Cancel ${prog.progressPercent}%" else if (!licenceAudit.canExport) "Licence Blocked" else "Export",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = when {
              prog.isExporting -> VantaColors.SilverPrimary
              !licenceAudit.canExport -> VantaColors.WarningRed
              else -> VantaColors.OnCyanAccent
            },
          )
        }
      }
    }

    if (!licenceAudit.canExport || licenceAudit.attributions.isNotEmpty() || licenceAudit.externalPlatformCaveats.isNotEmpty()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(
            if (!licenceAudit.canExport) VantaColors.WarningRed.copy(alpha = 0.12f)
            else VantaColors.PanelHeader,
          )
          .border(
            1.dp,
            if (!licenceAudit.canExport) VantaColors.WarningRed.copy(alpha = 0.55f) else VantaColors.HairlineBorder,
            RoundedCornerShape(12.dp),
          )
          .padding(12.dp)
          .testTag("export_licence_audit_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = if (!licenceAudit.canExport) "Export Blocked by Music Licence" else "Music Licensing & Attribution Summary",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (!licenceAudit.canExport) VantaColors.WarningRed else VantaColors.SilverPrimary,
        )
        licenceAudit.blockers.forEach { blocker ->
          Text(text = "• $blocker", style = MaterialTheme.typography.bodySmall, color = VantaColors.WarningRed)
        }
        if (licenceAudit.attributions.isNotEmpty()) {
          Text("Required Credit:", style = MaterialTheme.typography.labelSmall, color = VantaColors.CyanAccent)
          licenceAudit.attributions.forEach { attr ->
            Text(text = attr, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
          }
        }
        licenceAudit.externalPlatformCaveats.forEach { caveat ->
          Text(text = caveat, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
        }
      }
    }

    if (prog.isExporting) {
      val animProgress by animateFloatAsState(
        targetValue = (prog.progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "export_progress",
      )
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(
          progress = { animProgress },
          modifier = Modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape),
          color = VantaColors.CyanAccent,
          trackColor = VantaColors.ControlSurface,
        )
        Text(
          text = if (cfg.format == ExportFormat.GIF) {
            "Rendering Animated GIF… ${prog.progressPercent}%"
          } else {
            "Encoding Hardware MP4… ${prog.progressPercent}%"
          },
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverSecondary,
        )
      }
    }

    // Quality Enhance Switch Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = "Quality Enhance",
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "Boost edge clarity, detail contrast, and crisp frame definition during export.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
      Switch(
        checked = cfg.qualityEnhanceEnabled,
        onCheckedChange = { enabled -> onUpdateConfig { it.copy(qualityEnhanceEnabled = enabled) } },
        modifier = Modifier.testTag("export_quality_enhance_switch"),
        colors = SwitchDefaults.colors(
          checkedThumbColor = VantaColors.SilverPrimary,
          checkedTrackColor = VantaColors.CyanAccent,
          uncheckedThumbColor = VantaColors.SilverSecondary,
          uncheckedTrackColor = VantaColors.ControlSurface,
        ),
      )
    }

    // Stepped Resolution Control
    SteppedCyanExportSlider(
      title = "Resolution",
      description = resHint,
      labels = resolutionSteps.map { it.first },
      selectedIndex = resIndex,
      tagPrefix = "export_res_step",
      onSelectIndex = { idx ->
        val (_, wh) = resolutionSteps[idx]
        onUpdateConfig { it.copy(width = wh.first, height = wh.second) }
      },
    )

    // Stepped Frame Rate Control
    SteppedCyanExportSlider(
      title = "Frame rate",
      description = fpsHint,
      labels = fpsSteps.map { "$it" },
      selectedIndex = fpsIndex,
      tagPrefix = "export_fps_step",
      onSelectIndex = { idx ->
        onUpdateConfig { it.copy(fps = fpsSteps[idx]) }
      },
    )

    // Stepped Bitrate Control (for Video) or GIF Looping Summary
    if (cfg.format == ExportFormat.VIDEO) {
      SteppedCyanExportSlider(
        title = "Bitrate (Mbps)",
        description = bitrateHint,
        labels = bitrateSteps.map { "$it" },
        selectedIndex = bitrateIndex,
        tagPrefix = "export_bitrate_step",
        onSelectIndex = { idx ->
          onUpdateConfig { it.copy(bitrateMbps = bitrateSteps[idx]) }
        },
      )
    } else {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.PanelHeader)
          .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "GIF Playback",
          style = MaterialTheme.typography.bodyMedium,
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "Infinite Loop · 256-Color Palette",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.CyanAccent,
        )
      }
    }

    // Watermark Row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable { onUpdateConfig { it.copy(includeWatermark = !it.includeWatermark) } }
        .testTag("export_watermark_row"),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Watermark",
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        color = VantaColors.SilverPrimary,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = if (cfg.includeWatermark) "Nerd Motion" else "None",
          style = MaterialTheme.typography.bodyMedium,
          color = if (cfg.includeWatermark) VantaColors.CyanAccent else VantaColors.SilverMuted,
        )
        Icon(
          imageVector = Icons.Default.ChevronRight,
          contentDescription = "Toggle Watermark",
          tint = VantaColors.SilverMuted,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)

    // Estimated File Size + Saved Output Readout
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "Estimated file size: %.1f MB".format(estimatedMb),
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.testTag("export_estimated_size_text"),
      )

      prog.lastOutputPath?.let { path ->
        Text(
          text = "Saved: ${path.substringAfterLast('/')}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SavedGreen,
          textAlign = TextAlign.Center,
        )
      }
      prog.errorMessage?.let { err ->
        Text(
          text = "Error: $err",
          style = VantaMonoSmallStyle,
          color = VantaColors.WarningRed,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun SteppedCyanExportSlider(
  title: String,
  description: String,
  labels: List<String>,
  selectedIndex: Int,
  tagPrefix: String,
  onSelectIndex: (Int) -> Unit,
) {
  val count = labels.size.coerceAtLeast(2)
  val clampedIdx = selectedIndex.coerceIn(0, count - 1)
  val activeCyan = VantaColors.CyanAccent
  val inactiveTrack = VantaColors.ControlSurface
  val thumbFill = VantaColors.SilverPrimary

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        color = VantaColors.SilverPrimary,
      )
      Spacer(Modifier.width(12.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f),
      )
    }

    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(28.dp)
        .pointerInput(count) {
          detectTapGestures { pos ->
            val padPx = 10.dp.toPx()
            val span = (size.width - padPx * 2f).coerceAtLeast(1f)
            val norm = ((pos.x - padPx) / span).coerceIn(0f, 1f)
            val targetIdx = (norm * (count - 1)).roundToInt().coerceIn(0, count - 1)
            onSelectIndex(targetIdx)
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val pad = 10.dp.toPx()
        val cy = size.height / 2f
        val leftX = pad
        val rightX = (size.width - pad).coerceAtLeast(leftX + 1f)
        val span = rightX - leftX
        val activeX = leftX + span * (clampedIdx.toFloat() / (count - 1).toFloat())

        // Full inactive track
        drawLine(
          color = inactiveTrack,
          start = Offset(leftX, cy),
          end = Offset(rightX, cy),
          strokeWidth = 3.dp.toPx(),
        )
        // Active cyan track up to thumb
        drawLine(
          color = activeCyan,
          start = Offset(leftX, cy),
          end = Offset(activeX, cy),
          strokeWidth = 3.dp.toPx(),
        )
        // Discrete vertical tick marks
        val tickHalf = 4.dp.toPx()
        for (i in 0 until count) {
          val tx = leftX + span * (i.toFloat() / (count - 1).toFloat())
          drawLine(
            color = if (i <= clampedIdx) activeCyan else VantaColors.SilverMuted.copy(alpha = 0.45f),
            start = Offset(tx, cy - tickHalf),
            end = Offset(tx, cy + tickHalf),
            strokeWidth = 1.6.dp.toPx(),
          )
        }
        // Crisp circular thumb
        drawCircle(
          color = thumbFill,
          radius = 8.dp.toPx(),
          center = Offset(activeX, cy),
        )
      }
    }

    // Tappable labeled stops directly underneath the stepped bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      labels.forEachIndexed { idx, label ->
        val active = idx == clampedIdx
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onSelectIndex(idx) }
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag("${tagPrefix}_$idx"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 11.sp,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            ),
            color = if (active) VantaColors.SilverPrimary else VantaColors.SilverMuted,
          )
        }
      }
    }
  }
}
