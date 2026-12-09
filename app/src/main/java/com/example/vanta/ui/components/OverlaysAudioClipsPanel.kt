package com.example.vanta.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.data.media.ClipsStudioCategory
import com.example.vanta.data.media.StockClipCatalogItem
import com.example.vanta.data.media.VantaClipsStudioCatalog
import com.example.vanta.engine.audio.AudioStudioFilter
import com.example.vanta.engine.fx.OverlayLibraryCategory
import com.example.vanta.engine.fx.OverlayPresetDefinition
import com.example.vanta.engine.fx.VantaOverlayLibraryCatalog
import com.example.vanta.ui.viewmodel.VantaStudioUiState

@Composable
fun OverlayLibrarySheetPanel(
  selectedClip: TimelineClip?,
  onAddOverlayClip: (OverlayPresetDefinition) -> Unit,
  onUpdateOverlayStyle: (tintArgb: Long?, blendMode: BlendMode?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<OverlayLibraryCategory?>(null) }
  val items = remember(searchQuery, selectedCategory) {
    VantaOverlayLibraryCatalog.search(searchQuery, selectedCategory)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    OutlinedTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = { Text("Search smoke, fire, sparks, flares, anime...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(15.dp)) },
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
      modifier = Modifier.fillMaxWidth().height(46.dp).testTag("overlay_search_input"),
    )

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      StudioChoiceChip("All (14)", selectedCategory == null, modifier = Modifier.testTag("ov_cat_all")) {
        selectedCategory = null
      }
      OverlayLibraryCategory.entries.forEach { cat ->
        StudioChoiceChip(cat.label, selectedCategory == cat, modifier = Modifier.testTag("ov_cat_${cat.name.lowercase()}")) {
          selectedCategory = cat
        }
      }
    }

    if (selectedClip?.overlayPresetId != null) {
      val palette = listOf(0xFFFFFFFFL, 0xFF4C8EFFL, 0xFFF97316L, 0xFFF43F5EL, 0xFFE879F9L, 0xFF34D399L, 0xFFFACC15L)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.StudioCanvas)
          .border(1.dp, VantaColors.AccentBlue, RoundedCornerShape(8.dp))
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text("ACTIVE OVERLAY TINT & BLEND (${selectedClip.label})", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          palette.forEach { hex ->
            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(hex))
                .border(
                  if (selectedClip.overlayTintArgb == hex) 2.dp else 1.dp,
                  if (selectedClip.overlayTintArgb == hex) VantaColors.SilverPrimary else VantaColors.HairlineBorder,
                  CircleShape,
                )
                .clickable { onUpdateOverlayStyle(hex, null) },
            )
          }
          Spacer(Modifier.width(6.dp))
          listOf(BlendMode.ADD, BlendMode.SCREEN, BlendMode.OVERLAY, BlendMode.MULTIPLY).forEach { mode ->
            StudioChoiceChip(mode.label, selectedClip.transform.blendMode == mode) {
              onUpdateOverlayStyle(null, mode)
            }
          }
        }
      }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
      items(items, key = { it.id }) { preset ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .clickable { onAddOverlayClip(preset) }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("overlay_preset_${preset.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(RoundedCornerShape(7.dp))
              .background(Color(preset.defaultTintArgb).copy(alpha = 0.28f))
              .border(1.dp, Color(preset.defaultTintArgb), RoundedCornerShape(7.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(preset.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = VantaColors.SilverPrimary)
            Text(
              text = "${preset.category.label} · ${preset.defaultBlend.label} · ${preset.description}",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          StudioChoiceChip("+ Overlay", false) { onAddOverlayClip(preset) }
        }
      }
    }
  }
}

@Composable
fun AudioVoiceStudioSection(
  state: VantaStudioUiState,
  isRecording: Boolean,
  micLevel: Float,
  onStartRecording: () -> Unit,
  onStopRecordingAndAdd: () -> Unit,
  onSynthesizeTts: (text: String, rate: Float, pitch: Float) -> Unit,
  onExtractVideoAudio: () -> Unit,
  onApplyDspFilter: (AudioStudioFilter, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var hasRecordPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
    )
  }
  var permissionDeniedNote by remember { mutableStateOf(false) }

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    hasRecordPermission = granted
    permissionDeniedNote = !granted
    if (granted) {
      onStartRecording()
    }
  }

  var ttsText by remember { mutableStateOf("Nerd Motion edit drop incoming.") }
  var ttsRate by remember { mutableFloatStateOf(1.0f) }
  var ttsPitch by remember { mutableFloatStateOf(1.0f) }
  var dspStrength by remember { mutableFloatStateOf(0.75f) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // 1. Live Microphone Recording
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.StudioCanvas)
        .border(1.dp, if (isRecording) VantaColors.PlayheadNeedle else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text("VOICEOVER & MIC CAPTURE", style = VantaMonoSmallStyle, fontWeight = FontWeight.SemiBold, color = VantaColors.AccentBlue)
      if (permissionDeniedNote) {
        Text(
          text = "Microphone permission denied. Grant audio capture to record live voiceovers.",
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.WarningRed,
        )
      }
      if (isRecording) {
        LinearProgressIndicator(
          progress = { micLevel.coerceIn(0.05f, 1f) },
          modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
          color = VantaColors.PlayheadNeedle,
          trackColor = VantaColors.ControlSurface,
        )
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CompactStudioAction(
          icon = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
          label = if (isRecording) "Stop & Add to Track" else "Record Voiceover",
          onClick = {
            if (isRecording) {
              onStopRecordingAndAdd()
            } else if (hasRecordPermission) {
              onStartRecording()
            } else {
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
          modifier = Modifier.weight(1f).testTag("audio_studio_mic_btn"),
        )
        CompactStudioAction(
          icon = Icons.Default.AudioFile,
          label = "Extract Video Audio",
          onClick = onExtractVideoAudio,
          modifier = Modifier.weight(1f).testTag("audio_studio_extract_btn"),
        )
      }
    }

    // 2. Text-to-Speech Narration
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.StudioCanvas)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text("TEXT-TO-SPEECH NARRATION", style = VantaMonoSmallStyle, fontWeight = FontWeight.SemiBold, color = VantaColors.AccentBlue)
      OutlinedTextField(
        value = ttsText,
        onValueChange = { ttsText = it },
        placeholder = { Text("Type narration script...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.AccentBlue,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedTextColor = VantaColors.SilverPrimary,
          unfocusedTextColor = VantaColors.SilverPrimary,
        ),
        modifier = Modifier.fillMaxWidth().testTag("audio_studio_tts_input"),
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.weight(1f)) {
          CompactSlider("Rate", "%.2fx".format(ttsRate), ttsRate, 0.5f..2.0f) { ttsRate = it }
        }
        Box(modifier = Modifier.weight(1f)) {
          CompactSlider("Pitch", "%.2fx".format(ttsPitch), ttsPitch, 0.5f..2.0f) { ttsPitch = it }
        }
      }
      CompactStudioAction(
        icon = Icons.Default.RecordVoiceOver,
        label = "Synthesize Voice -> Timeline",
        onClick = { onSynthesizeTts(ttsText, ttsRate, ttsPitch) },
        modifier = Modifier.fillMaxWidth().testTag("audio_studio_tts_btn"),
      )
    }

    // 3. Offline DSP Filter Rack
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.StudioCanvas)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
        .padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val clipLabel = state.primarySelectedClip?.label ?: "Select an Audio Clip"
      Text("OFFLINE DSP FILTERS ($clipLabel)", style = VantaMonoSmallStyle, fontWeight = FontWeight.SemiBold, color = VantaColors.AccentBlue)
      CompactSlider("Filter Wet Strength", "${(dspStrength * 100).toInt()}%", dspStrength, 0.1f..1f) { dspStrength = it }
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AudioStudioFilter.entries.filter { it != AudioStudioFilter.NONE }.forEach { filter ->
          StudioChoiceChip(
            label = filter.label,
            selected = false,
            modifier = Modifier.testTag("audio_dsp_${filter.name.lowercase()}"),
          ) { onApplyDspFilter(filter, dspStrength) }
        }
      }
    }
  }
}

@Composable
fun ClipsStudioBrowserPanel(
  favoriteStockIds: Set<String>,
  onToggleFavoriteStock: (String) -> Unit,
  onAddStockClip: (StockClipCatalogItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  var query by remember { mutableStateOf("") }
  var category by remember { mutableStateOf(ClipsStudioCategory.ALL) }
  var favoritesOnly by remember { mutableStateOf(false) }

  val filtered = remember(query, category, favoritesOnly, favoriteStockIds) {
    VantaClipsStudioCatalog.search(query, category, favoritesOnly, favoriteStockIds)
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search open-stock CC0 plates & scenes...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(15.dp)) },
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
        modifier = Modifier.weight(1f).height(46.dp).testTag("clips_studio_search_input"),
      )
      StudioChoiceChip("Favorites", favoritesOnly, modifier = Modifier.testTag("clips_studio_fav_filter")) {
        favoritesOnly = !favoritesOnly
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      ClipsStudioCategory.entries.forEach { cat ->
        StudioChoiceChip(cat.label, category == cat, modifier = Modifier.testTag("clips_cat_${cat.name.lowercase()}")) {
          category = cat
        }
      }
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      items(filtered, key = { it.id }) { item ->
        val isFav = item.id in favoriteStockIds
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .clickable { onAddStockClip(item) }
            .padding(8.dp)
            .testTag("stock_clip_${item.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(width = 44.dp, height = 32.dp)
              .clip(RoundedCornerShape(7.dp))
              .background(Color(item.secondaryColor).copy(alpha = 0.35f))
              .border(1.dp, Color(item.secondaryColor), RoundedCornerShape(7.dp)),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = VantaColors.SilverPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              text = "${item.resolutionLabel} · ${item.fps}fps · ${item.licenseNotice}",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(onClick = { onToggleFavoriteStock(item.id) }, modifier = Modifier.size(28.dp)) {
            Icon(
              imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
              contentDescription = "Favorite Clip",
              tint = if (isFav) VantaColors.PlayheadNeedle else VantaColors.SilverMuted,
              modifier = Modifier.size(15.dp),
            )
          }
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(VantaColors.ControlSurface)
              .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
              .clickable { onAddStockClip(item) }
              .padding(horizontal = 8.dp, vertical = 5.dp),
          ) {
            Text("+ Add", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          }
        }
      }
    }
  }
}
