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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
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
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.engine.anime.AnimeStylePreset
import com.example.vanta.engine.fx.FxCatalogEntry
import com.example.vanta.engine.fx.SignaturePresetDefinition
import com.example.vanta.ui.viewmodel.EffectsSubTab
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Unified Effects Studio Hub combining Anime Lab, 60-FX Library, CC Color,
 * Velocity Speed, Camera Rig, Ripple Engine, and Node Motion Studio cleanly.
 */
@Composable
fun EffectsHubPanel(
  state: VantaStudioUiState,
  onSelectSubTab: (EffectsSubTab) -> Unit,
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

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .border(1.dp, VantaColors.HairlineBorder),
  ) {
    // Clean Unified Effects Sub-Tab Bar + Active Clip Target Badge
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .background(VantaColors.PanelHeader)
        .border(0.5.dp, VantaColors.HairlineBorder)
        .padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        EffectsSubTab.entries.forEach { tab ->
          val active = state.activeEffectsTab == tab
          Box(
            modifier = Modifier
              .height(24.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(if (active) VantaColors.AccentBlue else VantaColors.ControlSurface)
              .border(
                1.dp,
                if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder,
                RoundedCornerShape(4.dp),
              )
              .clickable { onSelectSubTab(tab) }
              .padding(horizontal = 9.dp)
              .testTag("effects_subtab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = tab.label,
              style = VantaMonoSmallStyle,
              color = if (active) VantaColors.OledBlack else VantaColors.SilverSecondary,
            )
          }
        }
      }

      if (clip != null) {
        Row(
          modifier = Modifier
            .height(24.dp)
            .background(VantaColors.StudioCanvas, RoundedCornerShape(4.dp))
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VantaColors.SavedGreen, modifier = Modifier.size(11.dp))
          Text(
            text = clip.label,
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // If user hasn't imported any video/image to timeline yet, give an immediate 1-tap Import CTA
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
            text = "Import a video or photo to apply effects",
            style = MaterialTheme.typography.titleSmall,
            color = VantaColors.SilverPrimary,
          )
          Text(
            text = "Tap any effect after importing to instantly apply it to your clip.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
          Row(
            modifier = Modifier
              .height(38.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(VantaColors.AccentBlue)
              .clickable(onClick = onImportVisualMedia)
              .padding(horizontal = 14.dp)
              .testTag("effects_empty_import_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = "Import Video or Photo", tint = VantaColors.OledBlack, modifier = Modifier.size(16.dp))
            Text("Import Video / Photo", style = MaterialTheme.typography.labelLarge, color = VantaColors.OledBlack)
          }
        }
      }
    } else {
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (state.activeEffectsTab) {
          EffectsSubTab.ANIME -> AnimeLabPanel(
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

          EffectsSubTab.FX_60 -> FxBrowserPanel(
            state = state,
            onAddFx = onAddFx,
            onApplySignaturePreset = onApplySignaturePreset,
            onToggleFavoriteFx = onToggleFavoriteFx,
            onUpdateEffect = onUpdateEffect,
            onRemoveEffect = onRemoveEffect,
            onMoveEffect = onMoveEffect,
            onCopyStack = onCopyStack,
            onPasteStack = onPasteStack,
            onImportLut = onImportCubeLut,
            modifier = Modifier.fillMaxSize(),
          )

          EffectsSubTab.COLOR -> CcStudioPanel(
            clip = clip,
            onApplyCcPreset = onApplyCcPreset,
            onUpdateColor = onUpdateColor,
            onImportLut = onImportCubeLut,
            onExportLut = onExportCubeLut,
            modifier = Modifier.fillMaxSize(),
          )

          EffectsSubTab.SPEED -> VelocityGraphPanel(
            clip = clip,
            onApplyPreset = onApplyVelocityPreset,
            onUpdateVelocity = onUpdateVelocity,
            onAddPoint = onAddVelocityPoint,
            onCopyGraph = onCopyVelocityGraph,
            onPasteGraph = onPasteVelocityGraph,
            modifier = Modifier.fillMaxSize(),
          )

          EffectsSubTab.CAMERA -> CameraRigPanel(
            clip = clip,
            onApplyPreset = onApplyCameraPreset,
            onUpdateRig = onUpdateCameraRig,
            modifier = Modifier.fillMaxSize(),
          )

          EffectsSubTab.RIPPLE -> RippleEnginePanel(
            clip = clip,
            onUpdateRipple = onUpdateRipple,
            onApplyImpactCombo = onApplyRippleImpactCombo,
            modifier = Modifier.fillMaxSize(),
          )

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
