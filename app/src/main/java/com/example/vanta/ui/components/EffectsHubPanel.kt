package com.example.vanta.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.NodeGraphPreset
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.engine.anime.AnimeStylePreset
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.fx.FxCatalogEntry
import com.example.vanta.engine.fx.SignaturePresetDefinition
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.ui.viewmodel.EffectsSubTab
import com.example.vanta.ui.viewmodel.VantaStudioUiState

private enum class UnifiedLibraryFilter(val label: String) {
  ALL("All"),
  ANIME("Anime"),
  FX("FX (60)"),
  SPEED("Speed"),
  CAMERA("Camera"),
  RIPPLE("Ripple"),
  COLOR("Color"),
  ACTIVE("Active"),
}

private enum class CustomizeSection(val label: String) {
  ANIME("Anime & Captions"),
  SPEED("Speed Curve"),
  CAMERA("Camera & 3D"),
  RIPPLE("Ripple"),
  COLOR("Color & LUTs"),
}

private sealed interface UnifiedStudioItem {
  val key: String

  data class AnimeLookItem(val preset: AnimeStylePreset) : UnifiedStudioItem {
    override val key: String = "anm_${preset.id}"
  }

  data class SignatureItem(val preset: SignaturePresetDefinition) : UnifiedStudioItem {
    override val key: String = "sig_${preset.id}"
  }

  data class FxEntryItem(val entry: FxCatalogEntry) : UnifiedStudioItem {
    override val key: String = "fx_${entry.fxId}"
  }

  data class SpeedItem(val preset: VelocityPreset) : UnifiedStudioItem {
    override val key: String = "spd_${preset.name}"
  }

  data class CameraItem(val preset: CameraMovementPreset) : UnifiedStudioItem {
    override val key: String = "cam_${preset.name}"
  }

  data class RippleItem(val style: RippleStyle) : UnifiedStudioItem {
    override val key: String = "rip_${style.name}"
  }

  data class ColorPresetItem(val name: String, val tag: String) : UnifiedStudioItem {
    override val key: String = "col_$name"
  }
}

/**
 * Single Unified VANTA Studio Engine Hub:
 * 1) Effects: All offline anime looks, 60 FX, speed ramps, camera motion, ripples & color grades in one place.
 * 2) Customize: Deep parameter tweaking for the selected clip.
 * 3) Node Studio: Build anything manually with the full visual node graph.
 */
@Composable
fun EffectsHubPanel(
  state: VantaStudioUiState,
  onSelectSubTab: (EffectsSubTab) -> Unit,
  onBackToTimeline: () -> Unit,
  onImportVisualMedia: () -> Unit,
  onImportCubeLut: () -> Unit,
  onExportCubeLut: () -> Unit,
  // 60 FX
  onAddFx: (FxCatalogEntry) -> Unit,
  onApplySignaturePreset: (SignaturePresetDefinition) -> Unit,
  onToggleFavoriteFx: (String) -> Unit,
  onUpdateEffect: (String, (ClipEffectItem) -> ClipEffectItem) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onMoveEffect: (String, Int) -> Unit,
  onCopyStack: () -> Unit,
  onPasteStack: () -> Unit,
  // Anime Lab
  onApplyAnimePreset: (AnimeStylePreset) -> Unit,
  onUpdateAnimeFx: ((AnimeStyleConfig) -> AnimeStyleConfig) -> Unit,
  onRunBeatSync: (Int) -> Unit,
  onTriggerImpactFrame: () -> Unit,
  onConvertTikTok9x16: () -> Unit,
  // Color
  onApplyCcPreset: (String) -> Unit,
  onUpdateColor: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
  // Speed
  onApplyVelocityPreset: (VelocityPreset) -> Unit,
  onUpdateVelocity: ((VelocityProfile) -> VelocityProfile) -> Unit,
  onAddVelocityPoint: (Float, Float) -> Unit,
  onCopyVelocityGraph: () -> Unit,
  onPasteVelocityGraph: () -> Unit,
  // Camera
  onApplyCameraPreset: (CameraMovementPreset) -> Unit,
  onUpdateCameraRig: ((CameraRigSettings) -> CameraRigSettings) -> Unit,
  // Ripple
  onUpdateRipple: ((RippleSettings) -> RippleSettings) -> Unit,
  onApplyRippleImpactCombo: (RippleStyle) -> Unit,
  // Nodes
  onSetNodeMode: (NodeStudioMode) -> Unit,
  onAddNode: (CompositorNodeType, String?) -> Unit,
  onRemoveNodes: (Set<String>) -> Unit,
  onDuplicateNodes: (Set<String>) -> Unit,
  onCopyNodes: (Set<String>) -> Unit,
  onPasteNodes: () -> Unit,
  onConnectSockets: (String, String, String, String) -> Unit,
  onDisconnectWire: (String) -> Unit,
  onUpdateNode: (String, (CompositorNode) -> CompositorNode) -> Unit,
  onToggleNodeKeyframe: (String, String, Float) -> Unit,
  onGroupNodes: (Set<String>, String) -> Unit,
  onUngroup: (String) -> Unit,
  onAutoLayout: () -> Unit,
  onApplyNodePreset: (NodeGraphPreset) -> Unit,
  onSaveCustomPreset: (String, String) -> Unit,
  onRenameCustomPreset: (String, String) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onExportPresetJson: () -> Unit,
  onImportPresetJson: (String) -> Unit,
  onCopyClipGraph: () -> Unit,
  onPasteClipGraph: () -> Unit,
  onToggleNodeExpand: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  var customizeSection by remember { mutableStateOf(CustomizeSection.ANIME) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface),
  ) {
    // Unified 3-Mode Header (Effects · Customize · Node Studio) + Done
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
        .background(VantaColors.StudioCanvas)
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        EffectsSubTab.entries.forEach { tab ->
          val active = state.activeEffectsTab == tab
          Box(
            modifier = Modifier
              .height(28.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (active) VantaColors.SilverPrimary else VantaColors.ControlSurface)
              .clickable { onSelectSubTab(tab) }
              .padding(horizontal = 13.dp)
              .testTag("effects_subtab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = if (active) VantaColors.OledBlack else VantaColors.SilverSecondary,
            )
          }
        }
      }

      Row(
        modifier = Modifier
          .height(28.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .clickable(onClick = onBackToTimeline)
          .padding(horizontal = 10.dp)
          .testTag("effects_done_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(Icons.Default.Check, contentDescription = "Done", tint = VantaColors.SavedGreen, modifier = Modifier.size(13.dp))
        Text("Done", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary)
      }
    }

    if (clip == null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(VantaColors.PanelSurface)
          .padding(16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = "Import a video or photo to use VANTA Studio",
            style = MaterialTheme.typography.titleSmall,
            color = VantaColors.SilverPrimary,
          )
          Text(
            text = "All effects, anime looks, speed ramps, and nodes work offline in one engine.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
          Row(
            modifier = Modifier
              .height(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(VantaColors.SilverPrimary)
              .clickable(onClick = onImportVisualMedia)
              .padding(horizontal = 16.dp)
              .testTag("effects_empty_import_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = "Import Video or Photo", tint = VantaColors.OledBlack, modifier = Modifier.size(16.dp))
            Text("Import Video / Photo", style = MaterialTheme.typography.labelLarge, color = VantaColors.OledBlack)
          }
        }
      }
    } else {
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (state.activeEffectsTab) {
          EffectsSubTab.LIBRARY -> UnifiedOfflineLibraryView(
            state = state,
            clip = clip,
            onAddFx = onAddFx,
            onApplySignaturePreset = onApplySignaturePreset,
            onToggleFavoriteFx = onToggleFavoriteFx,
            onUpdateEffect = onUpdateEffect,
            onRemoveEffect = onRemoveEffect,
            onMoveEffect = onMoveEffect,
            onCopyStack = onCopyStack,
            onPasteStack = onPasteStack,
            onApplyAnimePreset = onApplyAnimePreset,
            onRunBeatSync = onRunBeatSync,
            onTriggerImpactFrame = onTriggerImpactFrame,
            onConvertTikTok9x16 = onConvertTikTok9x16,
            onApplyVelocityPreset = onApplyVelocityPreset,
            onApplyCameraPreset = onApplyCameraPreset,
            onApplyRippleStyle = { style -> onUpdateRipple { it.copy(enabled = true, style = style) } },
            onApplyCcPreset = onApplyCcPreset,
            onImportCubeLut = onImportCubeLut,
            onOpenCustomize = { section ->
              customizeSection = section
              onSelectSubTab(EffectsSubTab.CUSTOMIZE)
            },
          )

          EffectsSubTab.CUSTOMIZE -> Column(modifier = Modifier.fillMaxSize()) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(VantaColors.PanelHeader)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              CustomizeSection.entries.forEach { sec ->
                val active = customizeSection == sec
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                    .border(1.dp, if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
                    .clickable { customizeSection = sec }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("customize_sec_${sec.name.lowercase()}"),
                ) {
                  Text(sec.label, style = VantaMonoSmallStyle, color = if (active) VantaColors.SilverPrimary else VantaColors.SilverSecondary)
                }
              }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
              when (customizeSection) {
                CustomizeSection.ANIME -> AnimeLabPanel(
                  clip = clip,
                  seqWidth = state.project.activeSequence.width,
                  seqHeight = state.project.activeSequence.height,
                  onApplyPreset = onApplyAnimePreset,
                  onUpdateAnimeFx = onUpdateAnimeFx,
                  onRunBeatSync = onRunBeatSync,
                  onTriggerImpactFrame = onTriggerImpactFrame,
                  onConvertTikTok9x16 = onConvertTikTok9x16,
                  modifier = Modifier.fillMaxSize(),
                )
                CustomizeSection.SPEED -> VelocityGraphPanel(
                  clip = clip,
                  onApplyPreset = onApplyVelocityPreset,
                  onUpdateVelocity = onUpdateVelocity,
                  onAddPoint = onAddVelocityPoint,
                  onCopyGraph = onCopyVelocityGraph,
                  onPasteGraph = onPasteVelocityGraph,
                  modifier = Modifier.fillMaxSize(),
                )
                CustomizeSection.CAMERA -> CameraRigPanel(
                  clip = clip,
                  onApplyPreset = onApplyCameraPreset,
                  onUpdateRig = onUpdateCameraRig,
                  modifier = Modifier.fillMaxSize(),
                )
                CustomizeSection.RIPPLE -> RippleEnginePanel(
                  clip = clip,
                  onUpdateRipple = onUpdateRipple,
                  onApplyImpactCombo = onApplyRippleImpactCombo,
                  modifier = Modifier.fillMaxSize(),
                )
                CustomizeSection.COLOR -> CcStudioPanel(
                  clip = clip,
                  onApplyCcPreset = onApplyCcPreset,
                  onUpdateColor = onUpdateColor,
                  onImportLut = onImportCubeLut,
                  onExportLut = onExportCubeLut,
                  modifier = Modifier.fillMaxSize(),
                )
              }
            }
          }

          EffectsSubTab.NODES -> NodeMotionStudioPanel(
            state = state,
            onSetMode = onSetNodeMode,
            onAddNode = onAddNode,
            onRemoveNodes = onRemoveNodes,
            onDuplicateNodes = onDuplicateNodes,
            onCopyNodes = onCopyNodes,
            onPasteNodes = onPasteNodes,
            onConnectSockets = onConnectSockets,
            onDisconnectWire = onDisconnectWire,
            onUpdateNode = onUpdateNode,
            onToggleNodeKeyframe = onToggleNodeKeyframe,
            onGroupNodes = onGroupNodes,
            onUngroup = onUngroup,
            onAutoLayout = onAutoLayout,
            onApplyPreset = onApplyNodePreset,
            onSaveCustomPreset = onSaveCustomPreset,
            onRenameCustomPreset = onRenameCustomPreset,
            onDeleteCustomPreset = onDeleteCustomPreset,
            onExportPresetJson = onExportPresetJson,
            onImportPresetJson = onImportPresetJson,
            onCopyClipGraph = onCopyClipGraph,
            onPasteClipGraph = onPasteClipGraph,
            onToggleExpand = onToggleNodeExpand,
            onUndo = onUndo,
            onRedo = onRedo,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
  }
}

@Composable
private fun UnifiedOfflineLibraryView(
  state: VantaStudioUiState,
  clip: TimelineClip,
  onAddFx: (FxCatalogEntry) -> Unit,
  onApplySignaturePreset: (SignaturePresetDefinition) -> Unit,
  onToggleFavoriteFx: (String) -> Unit,
  onUpdateEffect: (String, (ClipEffectItem) -> ClipEffectItem) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onMoveEffect: (String, Int) -> Unit,
  onCopyStack: () -> Unit,
  onPasteStack: () -> Unit,
  onApplyAnimePreset: (AnimeStylePreset) -> Unit,
  onRunBeatSync: (Int) -> Unit,
  onTriggerImpactFrame: () -> Unit,
  onConvertTikTok9x16: () -> Unit,
  onApplyVelocityPreset: (VelocityPreset) -> Unit,
  onApplyCameraPreset: (CameraMovementPreset) -> Unit,
  onApplyRippleStyle: (RippleStyle) -> Unit,
  onApplyCcPreset: (String) -> Unit,
  onImportCubeLut: () -> Unit,
  onOpenCustomize: (CustomizeSection) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(UnifiedLibraryFilter.ALL) }

  val compiled = remember(clip.id, clip.effects, clip.nodeGraph) {
    NodeCompositorEngine.compileGraphToEffects(clip)
  }
  val activeFxIds = remember(compiled) { compiled.filter { it.isEnabled }.map { it.fxId }.toSet() }

  val unifiedItems = remember(searchQuery, filter) {
    val q = searchQuery.trim()
    val list = mutableListOf<UnifiedStudioItem>()
    if (filter == UnifiedLibraryFilter.ALL || filter == UnifiedLibraryFilter.ANIME) {
      TikTokAnimeEngine.stylePresets
        .filter { q.isEmpty() || it.name.contains(q, true) || it.summary.contains(q, true) }
        .forEach { list += UnifiedStudioItem.AnimeLookItem(it) }
    }
    if (filter == UnifiedLibraryFilter.ALL || filter == UnifiedLibraryFilter.FX) {
      VantaFxCatalog.signaturePresets
        .filter { q.isEmpty() || it.name.contains(q, true) || it.summary.contains(q, true) }
        .forEach { list += UnifiedStudioItem.SignatureItem(it) }
      VantaFxCatalog.allEffects
        .filter { q.isEmpty() || it.name.contains(q, true) || it.description.contains(q, true) || it.category.label.contains(q, true) }
        .forEach { list += UnifiedStudioItem.FxEntryItem(it) }
    }
    if (filter == UnifiedLibraryFilter.ALL || filter == UnifiedLibraryFilter.SPEED) {
      VelocityPreset.entries
        .filter { q.isEmpty() || it.label.contains(q, true) }
        .forEach { list += UnifiedStudioItem.SpeedItem(it) }
    }
    if (filter == UnifiedLibraryFilter.ALL || filter == UnifiedLibraryFilter.CAMERA) {
      CameraMovementPreset.entries
        .filter { q.isEmpty() || it.label.contains(q, true) }
        .forEach { list += UnifiedStudioItem.CameraItem(it) }
    }
    if (filter == UnifiedLibraryFilter.ALL || filter == UnifiedLibraryFilter.RIPPLE) {
      RippleStyle.entries
        .filter { q.isEmpty() || it.label.contains(q, true) }
        .forEach { list += UnifiedStudioItem.RippleItem(it) }
    }
    if (filter == UnifiedLibraryFilter.ALL || filter == UnifiedLibraryFilter.COLOR) {
      VantaFxCatalog.ccPresets
        .filter { q.isEmpty() || it.name.contains(q, true) }
        .forEach { list += UnifiedStudioItem.ColorPresetItem(it.name, "Offline CC Look") }
    }
    list
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Search + Quick Actions Bar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search offline effects, looks & motion...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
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
        modifier = Modifier.weight(1f).height(48.dp),
      )
      StudioChoiceChip("+ LUT", false, onClick = onImportCubeLut)
    }

    // One-Tap Studio Action Pills
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val is916 = state.project.activeSequence.width == 1080 && state.project.activeSequence.height == 1920
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(if (is916) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
          .border(1.dp, if (is916) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
          .clickable(onClick = onConvertTikTok9x16)
          .padding(horizontal = 9.dp, vertical = 5.dp)
          .testTag("anime_9x16_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Default.AspectRatio, contentDescription = "9:16 TikTok", tint = VantaColors.AccentBlue, modifier = Modifier.size(13.dp))
        Text(if (is916) "9:16 60FPS ✓" else "9:16 TikTok", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
          .clickable { onRunBeatSync(135) }
          .padding(horizontal = 9.dp, vertical = 5.dp)
          .testTag("anime_beat_sync_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Default.GraphicEq, contentDescription = "Auto Beat Sync", tint = VantaColors.AccentBlue, modifier = Modifier.size(13.dp))
        Text("Beat Sync", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.PlayheadNeedle.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
          .clickable(onClick = onTriggerImpactFrame)
          .padding(horizontal = 9.dp, vertical = 5.dp)
          .testTag("anime_impact_frame_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Default.Bolt, contentDescription = "Impact Frame", tint = VantaColors.PlayheadNeedle, modifier = Modifier.size(13.dp))
        Text("Impact Frame", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }
    }

    // Unified Filter Chips
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      UnifiedLibraryFilter.entries.forEach { f ->
        val label = if (f == UnifiedLibraryFilter.ACTIVE) "Active (${compiled.size})" else f.label
        StudioChoiceChip(label, filter == f) { filter = f }
      }
    }

    if (filter == UnifiedLibraryFilter.ACTIVE) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("ACTIVE CLIP EFFECTS (${compiled.size})", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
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
            text = "No effects added yet. Tap any preset or FX in 'All' to apply it instantly offline.",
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
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        items(unifiedItems, key = { it.key }) { item ->
          when (item) {
            is UnifiedStudioItem.AnimeLookItem -> {
              val isApplied = clip.animeFx.activePresetId == item.preset.id
              UnifiedEffectRow(
                title = item.preset.name,
                subtitle = item.preset.summary,
                categoryTag = "ANIME",
                accentColor = Color(item.preset.animeFx.auraColor.argbHex),
                isApplied = isApplied,
                onClick = { onApplyAnimePreset(item.preset) },
                onCustomize = { onOpenCustomize(CustomizeSection.ANIME) },
                testTag = "anime_preset_${item.preset.id}",
              )
            }
            is UnifiedStudioItem.SignatureItem -> {
              UnifiedEffectRow(
                title = item.preset.name,
                subtitle = item.preset.summary,
                categoryTag = "COMBO",
                accentColor = VantaColors.AccentBlue,
                isApplied = false,
                onClick = { onApplySignaturePreset(item.preset) },
              )
            }
            is UnifiedStudioItem.FxEntryItem -> {
              val isFav = item.entry.fxId in state.favoriteFxIds
              val isImported = item.entry.fxId in activeFxIds
              UnifiedFxCatalogRow(
                entry = item.entry,
                isFav = isFav,
                isImported = isImported,
                onApply = { onAddFx(item.entry) },
                onToggleFav = { onToggleFavoriteFx(item.entry.fxId) },
              )
            }
            is UnifiedStudioItem.SpeedItem -> {
              UnifiedEffectRow(
                title = item.preset.label,
                subtitle = "Time-remap speed curve preset",
                categoryTag = "SPEED",
                accentColor = VantaColors.SavedGreen,
                isApplied = clip.velocity.preset == item.preset,
                onClick = { onApplyVelocityPreset(item.preset) },
                onCustomize = { onOpenCustomize(CustomizeSection.SPEED) },
              )
            }
            is UnifiedStudioItem.CameraItem -> {
              UnifiedEffectRow(
                title = item.preset.label,
                subtitle = "2D/3D procedural camera motion",
                categoryTag = "CAMERA",
                accentColor = VantaColors.MarkerAmber,
                isApplied = clip.camera.preset == item.preset,
                onClick = { onApplyCameraPreset(item.preset) },
                onCustomize = { onOpenCustomize(CustomizeSection.CAMERA) },
              )
            }
            is UnifiedStudioItem.RippleItem -> {
              UnifiedEffectRow(
                title = item.style.label,
                subtitle = "Radial displacement shockwave ripple",
                categoryTag = "RIPPLE",
                accentColor = Color(0xFF22D3EE),
                isApplied = clip.ripple.enabled && clip.ripple.style == item.style,
                onClick = { onApplyRippleStyle(item.style) },
                onCustomize = { onOpenCustomize(CustomizeSection.RIPPLE) },
              )
            }
            is UnifiedStudioItem.ColorPresetItem -> {
              UnifiedEffectRow(
                title = item.name,
                subtitle = item.tag,
                categoryTag = "COLOR",
                accentColor = Color(0xFFF59E0B),
                isApplied = clip.color.presetName == item.name,
                onClick = { onApplyCcPreset(item.name) },
                onCustomize = { onOpenCustomize(CustomizeSection.COLOR) },
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun UnifiedEffectRow(
  title: String,
  subtitle: String,
  categoryTag: String,
  accentColor: Color,
  isApplied: Boolean,
  onClick: () -> Unit,
  onCustomize: (() -> Unit)? = null,
  testTag: String? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isApplied) VantaColors.AccentBlueMuted.copy(alpha = 0.55f) else VantaColors.StudioCanvas)
      .border(1.dp, if (isApplied) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 9.dp, vertical = 8.dp)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier
        .size(8.dp)
        .clip(CircleShape)
        .background(accentColor),
    )
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = categoryTag,
          style = VantaMonoSmallStyle,
          color = accentColor,
          modifier = Modifier
            .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(3.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
      Text(
        text = subtitle,
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (isApplied && onCustomize != null) {
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
          .clickable(onClick = onCustomize)
          .padding(horizontal = 7.dp, vertical = 4.dp),
      ) {
        Text("TUNE", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }
    }
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (isApplied) VantaColors.SavedGreen.copy(alpha = 0.2f) else VantaColors.ControlSurface)
        .border(1.dp, if (isApplied) VantaColors.SavedGreen else VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
        .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
      Text(
        text = if (isApplied) "ADDED ✓" else "APPLY",
        style = VantaMonoSmallStyle,
        color = if (isApplied) VantaColors.SavedGreen else VantaColors.AccentBlue,
      )
    }
  }
}

@Composable
private fun UnifiedFxCatalogRow(
  entry: FxCatalogEntry,
  isFav: Boolean,
  isImported: Boolean,
  onApply: () -> Unit,
  onToggleFav: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(if (isImported) VantaColors.AccentBlueMuted.copy(alpha = 0.55f) else VantaColors.StudioCanvas)
      .border(1.dp, if (isImported) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
      .clickable(onClick = onApply)
      .padding(horizontal = 9.dp, vertical = 7.dp)
      .testTag("fx_item_${entry.fxId}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = entry.name,
          style = MaterialTheme.typography.titleSmall,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = entry.category.label.uppercase(),
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }
      Text(
        text = entry.description,
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    IconButton(onClick = onToggleFav, modifier = Modifier.size(28.dp)) {
      Icon(
        imageVector = if (isFav) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        contentDescription = "Favorite Effect",
        tint = if (isFav) VantaColors.PlayheadNeedle else VantaColors.SilverMuted,
        modifier = Modifier.size(14.dp),
      )
    }
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (isImported) VantaColors.SavedGreen.copy(alpha = 0.2f) else VantaColors.ControlSurface)
        .border(1.dp, if (isImported) VantaColors.SavedGreen else VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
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
