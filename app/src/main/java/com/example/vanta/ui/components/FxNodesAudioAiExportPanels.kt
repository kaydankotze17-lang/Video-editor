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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ExportCodec
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.QualityEnhancementSettings
import com.example.vanta.data.audio.VantaAudioCategory
import com.example.vanta.data.audio.VantaLibraryTrack
import com.example.vanta.engine.fx.FxCatalogEntry
import com.example.vanta.engine.fx.SignaturePresetDefinition
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.ui.viewmodel.VantaStudioUiState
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
  modifier: Modifier = Modifier,
) {
  val filtered = remember(state.audioCatalog, state.audioCategoryFilter) {
    if (state.audioCategoryFilter == VantaAudioCategory.ALL) {
      state.audioCatalog
    } else {
      state.audioCatalog.filter { it.category == state.audioCategoryFilter }
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        VantaAudioCategory.entries.forEach { cat ->
          StudioChoiceChip(cat.label, state.audioCategoryFilter == cat) { onSelectCategory(cat) }
        }
      }
      Spacer(Modifier.width(6.dp))
      StudioChoiceChip("+ Device Audio", false, onClick = onImportAudio)
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      items(filtered, key = { it.id }) { track ->
        val isFav = track.id in state.favoriteAudioIds
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .padding(8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Default.GraphicEq, contentDescription = null, tint = VantaColors.AudioClipBorder, modifier = Modifier.size(18.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
            Text(
              text = "${track.category.label} · ${track.bpm} BPM · ${track.licenseNotice}",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(onClick = { onToggleFavorite(track.id) }, modifier = Modifier.size(26.dp)) {
            Icon(
              imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
              contentDescription = "Favorite Track",
              tint = if (isFav) VantaColors.PlayheadNeedle else VantaColors.SilverMuted,
              modifier = Modifier.size(14.dp),
            )
          }
          StudioChoiceChip("Add +", false) { onAddLibraryTrack(track) }
        }
      }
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
  val hevcSupported = state.deviceCapabilities?.supportsHevcEncode == true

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
      Text("MEDIA3 HARDWARE MP4 EXPORT", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
      Text("${cfg.width}×${cfg.height} · ${cfg.fps}fps · ${cfg.codec.label}", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
    }

    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      listOf(1280 to 720, 1920 to 1080, 1080 to 1920, 3840 to 2160).forEach { (w, h) ->
        val label = if (w == 1080 && h == 1920) "1080×1920" else "${h}p"
        StudioChoiceChip(label, cfg.width == w && cfg.height == h) {
          onUpdateConfig { it.copy(width = w, height = h) }
        }
      }
      listOf(24, 30, 60, 120).forEach { fps ->
        StudioChoiceChip("${fps}fps", cfg.fps == fps) {
          onUpdateConfig { it.copy(fps = fps) }
        }
      }
      StudioChoiceChip("H.264", cfg.codec == ExportCodec.H264) {
        onUpdateConfig { it.copy(codec = ExportCodec.H264) }
      }
      if (hevcSupported) {
        StudioChoiceChip("H.265", cfg.codec == ExportCodec.H265) {
          onUpdateConfig { it.copy(codec = ExportCodec.H265) }
        }
      }
    }

    CompactSlider("Target Bitrate", "${cfg.bitrateMbps} Mbps", cfg.bitrateMbps.toFloat(), 4f..60f) { v ->
      onUpdateConfig { it.copy(bitrateMbps = v.roundToInt()) }
    }

    if (prog.isExporting) {
      val animProgress by animateFloatAsState(
        targetValue = (prog.progressPercent / 100f).coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "export_progress",
      )
      LinearProgressIndicator(
        progress = { animProgress },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = VantaColors.AccentBlue,
        trackColor = VantaColors.StudioCanvas,
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Encoding MP4... ${prog.progressPercent}%", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
        StudioChoiceChip("Cancel Export", false, onClick = onCancelExport)
      }
    } else {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        CompactStudioAction(Icons.Default.Add, "Render & Export MP4", onStartExport, Modifier.weight(1f))
      }
      prog.lastOutputPath?.let { path ->
        Text("Saved MP4: $path", style = VantaMonoSmallStyle, color = VantaColors.SavedGreen)
      }
      prog.errorMessage?.let { err ->
        Text("Error: $err", style = VantaMonoSmallStyle, color = VantaColors.WarningRed)
      }
    }
  }
}
