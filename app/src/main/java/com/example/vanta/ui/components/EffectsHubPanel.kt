package com.example.vanta.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.vanta.core.model.CharacterImpactTransitionConfig
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.EffectTargetScope
import com.example.vanta.core.model.FxLibraryCategory
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.NodeGraphPreset
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.StudioDifficultyMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.AnimeStylePreset
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.fx.FxCatalogEntry
import com.example.vanta.engine.fx.FxSuite
import com.example.vanta.engine.fx.SignaturePresetDefinition
import com.example.vanta.engine.fx.StudioSuiteFeature
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.fx.VantaSuiteCatalog
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.ui.viewmodel.EffectsSubTab
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private enum class StudioDeckTab(val label: String) {
  QUICK("Quick Picks"),
  BASE_FX("19 Categories"),
  CAPCUT("CapCut (50)"),
  ALIGHT("Alight (50)"),
  AFTER_EFFECTS("AE (50)"),
  ANIME("Anime (32)"),
  ACTIVE("Active"),
}

private enum class CustomizeSection(val label: String) {
  ANIME("Anime & Text"),
  IMPACT("Char Impact"),
  CURVES("Curve Graph"),
  SPEED("Speed Graph"),
  CAMERA("Camera & 3D"),
  RIPPLE("Ripple"),
  COLOR("Color & LUT"),
}

private sealed interface UnifiedStudioItem {
  val key: String

  data class SuiteFeatureItem(val feature: StudioSuiteFeature) : UnifiedStudioItem {
    override val key: String = "suite_${feature.id}"
  }

  data class AnimeLookItem(val preset: AnimeStylePreset) : UnifiedStudioItem {
    override val key: String = "anm_${preset.id}"
  }

  data class SignatureItem(val preset: SignaturePresetDefinition) : UnifiedStudioItem {
    override val key: String = "sig_${preset.id}"
  }

  data class FxEntryItem(val entry: FxCatalogEntry) : UnifiedStudioItem {
    override val key: String = "fx_${entry.fxId}"
  }
}

/**
 * CapCut-clean single unified Effects, Slow-Mo/Reverse, Customize & Node Studio Hub.
 */
@Composable
fun EffectsHubPanel(
  state: VantaStudioUiState,
  onSelectSubTab: (EffectsSubTab) -> Unit,
  onBackToTimeline: () -> Unit,
  onImportVisualMedia: () -> Unit,
  onImportCubeLut: () -> Unit,
  onExportCubeLut: () -> Unit,
  onAddFx: (FxCatalogEntry) -> Unit,
  onApplySignaturePreset: (SignaturePresetDefinition) -> Unit,
  onApplySuiteFeature: (StudioSuiteFeature) -> Unit,
  onToggleSmoothReverse: () -> Unit,
  onApplyOpticalSlowMo: (Float) -> Unit,
  onClearEffects: () -> Unit,
  onToggleFavoriteFx: (String) -> Unit,
  onUpdateEffect: (String, (ClipEffectItem) -> ClipEffectItem) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onMoveEffect: (String, Int) -> Unit,
  onCopyStack: () -> Unit,
  onPasteStack: () -> Unit,
  onApplyAnimePreset: (AnimeStylePreset) -> Unit,
  onUpdateAnimeFx: ((AnimeStyleConfig) -> AnimeStyleConfig) -> Unit,
  onRunBeatSync: (Int) -> Unit,
  onTriggerImpactFrame: () -> Unit,
  onConvertTikTok9x16: () -> Unit,
  onApplyCcPreset: (String) -> Unit,
  onUpdateColor: ((ColorAdjustments) -> ColorAdjustments) -> Unit,
  onApplyVelocityPreset: (VelocityPreset) -> Unit,
  onUpdateVelocity: ((VelocityProfile) -> VelocityProfile) -> Unit,
  onAddVelocityPoint: (Float, Float) -> Unit,
  onCopyVelocityGraph: () -> Unit,
  onPasteVelocityGraph: () -> Unit,
  onApplyCameraPreset: (CameraMovementPreset) -> Unit,
  onUpdateCameraRig: ((CameraRigSettings) -> CameraRigSettings) -> Unit,
  onUpdateRipple: ((RippleSettings) -> RippleSettings) -> Unit,
  onApplyRippleImpactCombo: (RippleStyle) -> Unit,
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
  onToggleBeforeAfter: () -> Unit = {},
  onToggleEffectIntensityKeyframe: (String, Float) -> Unit = { _, _ -> },
  onSelectKeyframe: (String?) -> Unit = {},
  onToggleKeyframeAtTick: (KeyframedProperty, Long, Float) -> Unit = { _, _, _ -> },
  onMoveKeyframe: (String, String, Long, Float?) -> Unit = { _, _, _, _ -> },
  onUpdateKeyframeCurve: (String, String, InterpolationMode?, Float?, Float?, Float?, Float?) -> Unit = { _, _, _, _, _, _, _ -> },
  onDuplicateKeyframe: (String, String) -> Unit = { _, _ -> },
  onDeleteKeyframe: (String, String) -> Unit = { _, _ -> },
  onCopyOrMoveKeyframeToProperty: (String, String, KeyframedProperty, Boolean) -> Unit = { _, _, _, _ -> },
  onApplyCharacterImpactPreset: (String) -> Unit = {},
  onUpdateCharacterImpact: ((CharacterImpactTransitionConfig) -> CharacterImpactTransitionConfig) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  var customizeSection by remember { mutableStateOf(CustomizeSection.ANIME) }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface),
  ) {
    // Clean CapCut-style Header (Effects · Slow-Mo & Rev · Customize · Node Studio + Done)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
        .background(VantaColors.PanelHeader)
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
        val visibleSubTabs = if (state.difficultyMode == StudioDifficultyMode.EASY) {
          listOf(EffectsSubTab.LIBRARY, EffectsSubTab.SLOW_MO, EffectsSubTab.CUSTOMIZE)
        } else {
          EffectsSubTab.entries
        }
        visibleSubTabs.forEach { tab ->
          val active = state.activeEffectsTab == tab
          val pillBg by animateColorAsState(
            targetValue = if (active) VantaColors.SilverPrimary else VantaColors.ControlSurface,
            animationSpec = tween(150),
            label = "subtab_bg_${tab.name}",
          )
          val pillText by animateColorAsState(
            targetValue = if (active) VantaColors.DeepInk else VantaColors.SilverSecondary,
            animationSpec = tween(150),
            label = "subtab_fg_${tab.name}",
          )
          Box(
            modifier = Modifier
              .height(28.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(pillBg)
              .clickable { onSelectSubTab(tab) }
              .padding(horizontal = 13.dp)
              .testTag("effects_subtab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = pillText,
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
            text = "Import media to use Nerd Motion Studio",
            style = MaterialTheme.typography.titleSmall,
            color = VantaColors.SilverPrimary,
          )
          Text(
            text = "150 CapCut, Alight Motion & AE tools + Anime + Slow-Mo & Reverse in one offline engine.",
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
            Icon(Icons.Default.Add, contentDescription = "Import Video or Photo", tint = VantaColors.DeepInk, modifier = Modifier.size(16.dp))
            Text("Import Video / Photo", style = MaterialTheme.typography.labelLarge, color = VantaColors.DeepInk)
          }
        }
      }
    } else {
      AnimatedContent(
        targetState = state.activeEffectsTab,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(110)) },
        label = "effects_subtab_content",
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) { subTab ->
        when (subTab) {
          EffectsSubTab.LIBRARY -> UnifiedOfflineLibraryView(
            state = state,
            clip = clip,
            onAddFx = onAddFx,
            onApplySignaturePreset = onApplySignaturePreset,
            onApplySuiteFeature = onApplySuiteFeature,
            onToggleSmoothReverse = onToggleSmoothReverse,
            onApplyOpticalSlowMo = onApplyOpticalSlowMo,
            onClearEffects = onClearEffects,
            onToggleFavoriteFx = onToggleFavoriteFx,
            onUpdateEffect = onUpdateEffect,
            onRemoveEffect = onRemoveEffect,
            onMoveEffect = onMoveEffect,
            onUpdateNode = onUpdateNode,
            onRemoveNodes = onRemoveNodes,
            onCopyStack = onCopyStack,
            onPasteStack = onPasteStack,
            onApplyAnimePreset = onApplyAnimePreset,
            onImportCubeLut = onImportCubeLut,
            onToggleBeforeAfter = onToggleBeforeAfter,
            onToggleEffectIntensityKeyframe = onToggleEffectIntensityKeyframe,
          )

          EffectsSubTab.SLOW_MO -> SlowMoReversePanel(
            clip = clip,
            onToggleSmoothReverse = onToggleSmoothReverse,
            onApplyOpticalSlowMo = onApplyOpticalSlowMo,
            onApplyVelocityPreset = onApplyVelocityPreset,
            onUpdateVelocity = onUpdateVelocity,
            onOpenBezierGraph = {
              customizeSection = CustomizeSection.SPEED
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
                StudioChoiceChip(
                  label = sec.label,
                  selected = active,
                  modifier = Modifier.testTag("customize_sec_${sec.name.lowercase()}"),
                ) { customizeSection = sec }
              }
            }

            AnimatedContent(
              targetState = customizeSection,
              transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
              label = "customize_section_content",
              modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { sec ->
              when (sec) {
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
                CustomizeSection.IMPACT -> Column(
                  modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                ) {
                  CharacterImpactTransitionCard(
                    clip = clip,
                    onApplyPreset = onApplyCharacterImpactPreset,
                    onUpdateImpact = onUpdateCharacterImpact,
                  )
                }
                CustomizeSection.CURVES -> CurveGraphEditorPanel(
                  clip = clip,
                  playheadTicks = state.playheadTicks,
                  selectedKeyframeId = state.selectedKeyframeId,
                  onSelectKeyframe = onSelectKeyframe,
                  onToggleOrAddKeyframeAt = onToggleKeyframeAtTick,
                  onMoveKeyframe = { kfId, newTick, newVal -> onMoveKeyframe(clip.id, kfId, newTick, newVal) },
                  onUpdateKeyframeCurve = { kfId, mode, inX, inY, outX, outY ->
                    onUpdateKeyframeCurve(clip.id, kfId, mode, inX, inY, outX, outY)
                  },
                  onDuplicateKeyframe = { kfId -> onDuplicateKeyframe(clip.id, kfId) },
                  onDeleteKeyframe = { kfId -> onDeleteKeyframe(clip.id, kfId) },
                  onCopyOrMoveKeyframeToProperty = { kfId, targetProp, keep ->
                    onCopyOrMoveKeyframeToProperty(clip.id, kfId, targetProp, keep)
                  },
                  onOpenVelocitySpeedGraph = { customizeSection = CustomizeSection.SPEED },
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
  onApplySuiteFeature: (StudioSuiteFeature) -> Unit,
  onToggleSmoothReverse: () -> Unit,
  onApplyOpticalSlowMo: (Float) -> Unit,
  onClearEffects: () -> Unit,
  onToggleFavoriteFx: (String) -> Unit,
  onUpdateEffect: (String, (ClipEffectItem) -> ClipEffectItem) -> Unit,
  onRemoveEffect: (String) -> Unit,
  onMoveEffect: (String, Int) -> Unit,
  onUpdateNode: (String, (CompositorNode) -> CompositorNode) -> Unit,
  onRemoveNodes: (Set<String>) -> Unit,
  onCopyStack: () -> Unit,
  onPasteStack: () -> Unit,
  onApplyAnimePreset: (AnimeStylePreset) -> Unit,
  onImportCubeLut: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onToggleEffectIntensityKeyframe: (String, Float) -> Unit,
) {
  var searchQuery by remember { mutableStateOf("") }
  var deckTab by remember { mutableStateOf(StudioDeckTab.QUICK) }
  var groupFilter by remember(deckTab) { mutableStateOf("All") }
  var libraryCatFilter by remember { mutableStateOf<FxLibraryCategory?>(null) }

  val infiniteTransition = rememberInfiniteTransition(label = "fx_swatch_anim")
  val previewPhase by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1800, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "fx_swatch_phase",
  )

  val compiled = remember(clip.id, clip.effects, clip.nodeGraph) {
    NodeCompositorEngine.compileGraphToEffects(clip)
  }
  val activeFxIds = remember(compiled) { compiled.filter { it.isEnabled }.map { it.fxId }.toSet() }
  val appliedSuiteIds = state.appliedSuiteIds[clip.id].orEmpty()

  val suiteGroups = remember(deckTab) {
    val src = when (deckTab) {
      StudioDeckTab.CAPCUT -> VantaSuiteCatalog.capcutFeatures
      StudioDeckTab.ALIGHT -> VantaSuiteCatalog.alightMotionFeatures
      StudioDeckTab.AFTER_EFFECTS -> VantaSuiteCatalog.afterEffectsFeatures
      else -> emptyList()
    }
    if (src.isEmpty()) emptyList() else listOf("All") + src.map { it.group }.distinct()
  }

  val items = remember(searchQuery, deckTab, groupFilter, libraryCatFilter) {
    val q = searchQuery.trim()
    val list = mutableListOf<UnifiedStudioItem>()
    if (q.isNotEmpty() && deckTab == StudioDeckTab.QUICK) {
      VantaFxCatalog.allEffects
        .filter { it.name.contains(q, true) || it.description.contains(q, true) || it.libraryCategory.label.contains(q, true) }
        .forEach { list += UnifiedStudioItem.FxEntryItem(it) }
      VantaSuiteCatalog.allFeatures
        .filter { it.name.contains(q, true) || it.description.contains(q, true) || it.suite.label.contains(q, true) }
        .forEach { list += UnifiedStudioItem.SuiteFeatureItem(it) }
      TikTokAnimeEngine.stylePresets
        .filter { it.name.contains(q, true) || it.summary.contains(q, true) }
        .forEach { list += UnifiedStudioItem.AnimeLookItem(it) }
    } else {
      when (deckTab) {
        StudioDeckTab.QUICK -> {
          VantaSuiteCatalog.quickPicks.forEach { list += UnifiedStudioItem.SuiteFeatureItem(it) }
          VantaFxCatalog.signaturePresets.forEach { list += UnifiedStudioItem.SignatureItem(it) }
          TikTokAnimeEngine.stylePresets.take(6).forEach { list += UnifiedStudioItem.AnimeLookItem(it) }
        }
        StudioDeckTab.BASE_FX -> {
          VantaFxCatalog.allEffects
            .filter { libraryCatFilter == null || it.libraryCategory == libraryCatFilter }
            .filter {
              q.isEmpty() || it.name.contains(q, true) || it.description.contains(q, true) ||
                it.libraryCategory.label.contains(q, true)
            }
            .forEach { list += UnifiedStudioItem.FxEntryItem(it) }
        }
        StudioDeckTab.CAPCUT,
        StudioDeckTab.ALIGHT,
        StudioDeckTab.AFTER_EFFECTS, -> {
          val suiteList = when (deckTab) {
            StudioDeckTab.CAPCUT -> VantaSuiteCatalog.capcutFeatures
            StudioDeckTab.ALIGHT -> VantaSuiteCatalog.alightMotionFeatures
            else -> VantaSuiteCatalog.afterEffectsFeatures
          }
          suiteList
            .filter { (groupFilter == "All" || it.group == groupFilter) }
            .filter { q.isEmpty() || it.name.contains(q, true) || it.description.contains(q, true) || it.group.contains(q, true) }
            .forEach { list += UnifiedStudioItem.SuiteFeatureItem(it) }
        }
        StudioDeckTab.ANIME -> {
          TikTokAnimeEngine.stylePresets
            .filter { q.isEmpty() || it.name.contains(q, true) || it.summary.contains(q, true) }
            .forEach { list += UnifiedStudioItem.AnimeLookItem(it) }
        }
        StudioDeckTab.ACTIVE -> Unit
      }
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
    // Search + Compare Raw + Reverse + LUT quick actions
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search 19 FX categories, CapCut, AE...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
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
        modifier = Modifier.weight(1f).height(46.dp),
      )
      StudioChoiceChip("Compare", state.beforeAfterEnabled, onClick = onToggleBeforeAfter)
      StudioChoiceChip("Reverse", clip.velocity.isReversed, onClick = onToggleSmoothReverse)
      StudioChoiceChip("+ LUT", false, onClick = onImportCubeLut)
    }

    // Suite & 19-Category Deck Tabs
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StudioDeckTab.entries.forEach { tab ->
        val label = if (tab == StudioDeckTab.ACTIVE) "Active (${compiled.size})" else tab.label
        StudioChoiceChip(
          label = label,
          selected = deckTab == tab,
          modifier = Modifier.testTag("fx_deck_${tab.name.lowercase()}"),
        ) { deckTab = tab }
      }
      if (compiled.isNotEmpty() || appliedSuiteIds.isNotEmpty()) {
        StudioChoiceChip("Clear FX", false, onClick = onClearEffects)
      }
    }

    // 19-Category Filter Ribbon inside 19 Categories tab (or Suite sub-groups)
    if (deckTab == StudioDeckTab.BASE_FX) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        StudioChoiceChip(
          label = "All (19)",
          selected = libraryCatFilter == null,
          modifier = Modifier.testTag("fx_cat_all"),
        ) { libraryCatFilter = null }
        FxLibraryCategory.entries.forEach { cat ->
          StudioChoiceChip(
            label = cat.label,
            selected = libraryCatFilter == cat,
            modifier = Modifier.testTag("fx_cat_${cat.name.lowercase()}"),
          ) { libraryCatFilter = cat }
        }
      }
    } else if (suiteGroups.isNotEmpty()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        suiteGroups.forEach { grp ->
          StudioChoiceChip(grp, groupFilter == grp) { groupFilter = grp }
        }
      }
    } else if (deckTab == StudioDeckTab.QUICK) {
      // One-tap Slow-Mo & Reverse strip at top of Quick Picks
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (clip.velocity.isReversed) VantaColors.PlayheadNeedle.copy(alpha = 0.22f) else VantaColors.ControlSurface)
            .border(1.dp, if (clip.velocity.isReversed) VantaColors.PlayheadNeedle else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleSmoothReverse)
            .padding(horizontal = 9.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.Replay, contentDescription = null, tint = VantaColors.PlayheadNeedle, modifier = Modifier.size(13.dp))
          Text(if (clip.velocity.isReversed) "Smooth Rev ON" else "Smooth Reverse", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
        }
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.ControlSurface)
            .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
            .clickable { onApplyOpticalSlowMo(0.25f) }
            .padding(horizontal = 9.dp, vertical = 5.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.SlowMotionVideo, contentDescription = null, tint = VantaColors.AccentBlue, modifier = Modifier.size(13.dp))
          Text("Twixtor 0.25x", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
        }
        StudioChoiceChip("0.5x Flow", false) { onApplyOpticalSlowMo(0.5f) }
      }
    }

    if (deckTab == StudioDeckTab.ACTIVE) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("CLIP FX STACK (${compiled.size})", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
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
            text = "No effects added yet. Tap any preset in CapCut, Alight, AE, or Quick Picks to apply it.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
        }
      } else {
        LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          items(compiled, key = { it.id }) { fx ->
            val srcNodeId = fx.sourceNodeId
            val sourceNode = srcNodeId?.let { nid -> clip.nodeGraph.nodes.firstOrNull { it.id == nid } }
            val effectiveEnabled = if (sourceNode != null) !sourceNode.isBypassed else fx.isEnabled
            val effectiveIntensity = sourceNode?.intensity ?: fx.intensity
            val relTick = (state.playheadTicks - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
            val halfFrame = Timebase.ticksPerFrame(state.project.activeSequence.frameRate) / 2
            val hasIntensityKfAtPlayhead = clip.keyframes.any {
              it.property == KeyframedProperty.EFFECT_INTENSITY &&
                (it.targetEffectId == null || it.targetEffectId == fx.id) &&
                abs(it.relativeTick - relTick) <= halfFrame
            }
            val secondaryLabel = VantaFxCatalog.allEffects.firstOrNull { it.fxId == fx.fxId }?.secondaryParamLabel ?: "Detail"

            ActiveEffectStackRow(
              fx = fx.copy(isEnabled = effectiveEnabled, intensity = effectiveIntensity),
              previewPhase = previewPhase,
              secondaryLabel = secondaryLabel,
              hasKeyframeAtPlayhead = hasIntensityKfAtPlayhead,
              onToggleKeyframe = { onToggleEffectIntensityKeyframe(fx.id, effectiveIntensity) },
              onToggleEnabled = {
                if (srcNodeId != null) {
                  onUpdateNode(srcNodeId) { it.copy(isBypassed = !it.isBypassed) }
                } else {
                  onUpdateEffect(fx.id) { it.copy(isEnabled = !it.isEnabled) }
                }
              },
              onMove = { d -> onMoveEffect(fx.id, d) },
              onRemove = {
                if (srcNodeId != null) {
                  onRemoveNodes(setOf(srcNodeId))
                } else {
                  onRemoveEffect(fx.id)
                }
              },
              onIntensityChange = { v ->
                if (srcNodeId != null) {
                  onUpdateNode(srcNodeId) { it.copy(intensity = v) }
                } else {
                  onUpdateEffect(fx.id) { it.copy(intensity = v) }
                }
              },
              onSecondaryParamChange = { v ->
                if (srcNodeId == null) {
                  onUpdateEffect(fx.id) { it.copy(secondaryParam = v) }
                }
              },
              onChangeTargetScope = { scope ->
                if (srcNodeId == null) {
                  onUpdateEffect(fx.id) { it.copy(targetScope = scope) }
                }
              },
            )
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        items(items, key = { it.key }) { item ->
          when (item) {
            is UnifiedStudioItem.SuiteFeatureItem -> {
              val feat = item.feature
              val accent = when (feat.suite) {
                FxSuite.CAPCUT -> Color(0xFF38BDF8)
                FxSuite.ALIGHT_MOTION -> Color(0xFF34D399)
                FxSuite.AFTER_EFFECTS -> Color(0xFFA78BFA)
              }
              UnifiedEffectRow(
                title = feat.name,
                subtitle = feat.description,
                categoryTag = "${feat.suite.label.uppercase()} · ${feat.group.uppercase()}",
                accentColor = accent,
                previewPhase = previewPhase,
                isApplied = feat.id in appliedSuiteIds,
                onClick = { onApplySuiteFeature(feat) },
                testTag = "suite_fx_${feat.id}",
              )
            }
            is UnifiedStudioItem.AnimeLookItem -> UnifiedEffectRow(
              title = item.preset.name,
              subtitle = item.preset.summary,
              categoryTag = "ANIME",
              accentColor = Color(item.preset.animeFx.auraColor.argbHex),
              previewPhase = previewPhase,
              isApplied = clip.animeFx.activePresetId == item.preset.id,
              onClick = { onApplyAnimePreset(item.preset) },
              testTag = "anime_preset_${item.preset.id}",
            )
            is UnifiedStudioItem.SignatureItem -> UnifiedEffectRow(
              title = item.preset.name,
              subtitle = item.preset.summary,
              categoryTag = "COMBO",
              accentColor = VantaColors.AccentBlue,
              previewPhase = previewPhase,
              isApplied = false,
              onClick = { onApplySignaturePreset(item.preset) },
            )
            is UnifiedStudioItem.FxEntryItem -> UnifiedFxCatalogRow(
              entry = item.entry,
              previewPhase = previewPhase,
              isFav = item.entry.fxId in state.favoriteFxIds,
              isImported = item.entry.fxId in activeFxIds,
              onApply = { onAddFx(item.entry) },
              onToggleFav = { onToggleFavoriteFx(item.entry.fxId) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ActiveEffectStackRow(
  fx: ClipEffectItem,
  previewPhase: Float,
  secondaryLabel: String,
  hasKeyframeAtPlayhead: Boolean,
  onToggleKeyframe: () -> Unit,
  onToggleEnabled: () -> Unit,
  onMove: (Int) -> Unit,
  onRemove: () -> Unit,
  onIntensityChange: (Float) -> Unit,
  onSecondaryParamChange: (Float) -> Unit,
  onChangeTargetScope: (EffectTargetScope) -> Unit,
) {
  var scopeMenuOpen by remember { mutableStateOf(false) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(VantaColors.StudioCanvas, RoundedCornerShape(10.dp))
      .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(10.dp))
      .padding(8.dp)
      .testTag("active_fx_${fx.id}"),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      FxVisualPreviewSwatch(fxId = fx.fxId, accentColor = VantaColors.AccentBlue, phase = previewPhase)
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = fx.name,
          style = MaterialTheme.typography.titleSmall,
          color = if (fx.isEnabled) VantaColors.SilverPrimary else VantaColors.SilverMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (fx.sourceNodeId == null) {
        Box {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(VantaColors.PanelHeader)
              .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(6.dp))
              .clickable { scopeMenuOpen = true }
              .padding(horizontal = 6.dp, vertical = 3.dp)
              .testTag("fx_scope_${fx.id}"),
          ) {
            Text(
              text = fx.targetScope.label,
              style = VantaMonoSmallStyle,
              color = VantaColors.AccentBlue,
              maxLines = 1,
            )
          }
          DropdownMenu(
            expanded = scopeMenuOpen,
            onDismissRequest = { scopeMenuOpen = false },
            modifier = Modifier.background(VantaColors.PanelHeader).border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
          ) {
            EffectTargetScope.entries.forEach { scope ->
              DropdownMenuItem(
                text = { Text(scope.label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                onClick = { scopeMenuOpen = false; onChangeTargetScope(scope) },
              )
            }
          }
        }
      }
      IconButton(onClick = onToggleEnabled, modifier = Modifier.size(28.dp)) {
        Icon(
          imageVector = if (fx.isEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
          contentDescription = if (fx.isEnabled) "Bypass FX" else "Enable FX",
          tint = if (fx.isEnabled) VantaColors.AccentBlue else VantaColors.SilverMuted,
          modifier = Modifier.size(15.dp),
        )
      }
      if (fx.sourceNodeId == null) {
        IconButton(onClick = { onMove(-1) }, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up", tint = VantaColors.SilverSecondary, modifier = Modifier.size(14.dp))
        }
        IconButton(onClick = { onMove(1) }, modifier = Modifier.size(28.dp)) {
          Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down", tint = VantaColors.SilverSecondary, modifier = Modifier.size(14.dp))
        }
      }
      IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
        Icon(Icons.Default.Close, contentDescription = "Remove FX", tint = VantaColors.WarningRed, modifier = Modifier.size(14.dp))
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clickable(onClick = onToggleKeyframe)
          .testTag("fx_kf_${fx.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .size(9.dp)
            .rotate(45f)
            .background(if (hasKeyframeAtPlayhead) VantaColors.KeyframeDiamond else VantaColors.ControlSurface)
            .border(1.2.dp, if (hasKeyframeAtPlayhead) VantaColors.KeyframeDiamond else VantaColors.SilverMuted),
        )
      }
      Box(modifier = Modifier.weight(1f)) {
        CompactSlider(
          label = "Intensity",
          valueDisplay = "${(fx.intensity * 100).toInt()}%",
          value = fx.intensity,
          range = 0f..1.25f,
          onValueChange = onIntensityChange,
        )
      }
    }

    if (fx.sourceNodeId == null) {
      CompactSlider(
        label = secondaryLabel,
        valueDisplay = "${(fx.secondaryParam * 100).toInt()}%",
        value = fx.secondaryParam,
        range = 0f..1f,
        onValueChange = onSecondaryParamChange,
      )
    }
  }
}

@Composable
private fun UnifiedEffectRow(
  title: String,
  subtitle: String,
  categoryTag: String,
  accentColor: Color,
  previewPhase: Float,
  isApplied: Boolean,
  onClick: () -> Unit,
  testTag: String? = null,
) {
  val bg by animateColorAsState(
    targetValue = if (isApplied) VantaColors.AccentBlueMuted.copy(alpha = 0.55f) else VantaColors.StudioCanvas,
    animationSpec = tween(140),
    label = "fx_row_bg",
  )
  val borderCol by animateColorAsState(
    targetValue = if (isApplied) VantaColors.AccentBlue else VantaColors.HairlineBorder,
    animationSpec = tween(140),
    label = "fx_row_border",
  )
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .border(1.dp, borderCol, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 9.dp, vertical = 8.dp)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    FxVisualPreviewSwatch(fxId = title.lowercase(), accentColor = accentColor, phase = previewPhase)
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
          text = categoryTag,
          style = VantaMonoSmallStyle,
          color = accentColor,
          maxLines = 1,
          modifier = Modifier.background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(4.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
        )
      }
      Text(subtitle, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
  previewPhase: Float,
  isFav: Boolean,
  isImported: Boolean,
  onApply: () -> Unit,
  onToggleFav: () -> Unit,
) {
  val bg by animateColorAsState(
    targetValue = if (isImported) VantaColors.AccentBlueMuted.copy(alpha = 0.55f) else VantaColors.StudioCanvas,
    animationSpec = tween(140),
    label = "cat_row_bg",
  )
  val borderCol by animateColorAsState(
    targetValue = if (isImported) VantaColors.AccentBlue else VantaColors.HairlineBorder,
    animationSpec = tween(140),
    label = "cat_row_border",
  )
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .border(1.dp, borderCol, RoundedCornerShape(10.dp))
      .clickable(onClick = onApply)
      .padding(horizontal = 9.dp, vertical = 7.dp)
      .testTag("fx_item_${entry.fxId}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    FxVisualPreviewSwatch(fxId = entry.fxId, accentColor = VantaColors.AccentBlue, phase = previewPhase)
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(entry.name, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(entry.libraryCategory.label.uppercase(), style = VantaMonoSmallStyle, color = VantaColors.AccentBlue, maxLines = 1)
        entry.deviceCapabilityNote?.let { note ->
          Text(
            text = note,
            style = VantaMonoSmallStyle,
            color = VantaColors.MarkerAmber,
            maxLines = 1,
            modifier = Modifier.background(VantaColors.MarkerAmber.copy(alpha = 0.14f), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }
      Text(entry.description, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun FxVisualPreviewSwatch(
  fxId: String,
  accentColor: Color,
  phase: Float = 0.35f,
) {
  val key = fxId.lowercase()
  Canvas(
    modifier = Modifier
      .size(34.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(VantaColors.MonitorBackdrop)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp)),
  ) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas
    val cx = w / 2f
    val cy = h / 2f
    val pulse = 0.5f + 0.5f * sin(phase * Math.PI.toFloat() * 2f)
    when {
      "lightning" in key || "static" in key || "arc" in key -> {
        val bolt = Path().apply {
          moveTo(w * (0.38f + 0.08f * pulse), h * 0.1f)
          lineTo(w * 0.62f, h * 0.46f)
          lineTo(w * 0.42f, h * 0.52f)
          lineTo(w * (0.58f - 0.08f * pulse), h * 0.9f)
        }
        drawPath(bolt, color = Color(0xFF60A5FA).copy(alpha = 0.5f), style = Stroke(3.2.dp.toPx()))
        drawPath(bolt, color = Color.White, style = Stroke(1.4.dp.toPx()))
      }
      "fire" in key || "ember" in key || "spark" in key || "particle" in key || "sakura" in key -> {
        val isFire = "fire" in key || "ember" in key || "spark" in key
        for (i in 0..4) {
          val x = w * (0.18f + i * 0.16f)
          val y = h * ((1f - ((phase + i * 0.21f) % 1f)) * 0.8f + 0.1f)
          val col = if (isFire) Color(0xFFF97316) else Color(0xFFBAE6FD)
          drawCircle(col.copy(alpha = 0.85f), radius = (1.6f + (i % 2)).dp.toPx(), center = Offset(x, y))
        }
      }
      "smoke" in key || "fog" in key -> {
        drawRect(
          brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFFCBD5E1).copy(alpha = 0.4f + 0.3f * pulse)),
            startY = h * 0.25f,
            endY = h,
          ),
        )
      }
      "glow" in key || "bloom" in key || "aura" in key || "flash" in key -> {
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.65f + 0.3f * pulse), accentColor.copy(alpha = 0.55f), Color.Transparent),
            center = Offset(cx, cy),
            radius = (w * (0.45f + 0.25f * pulse)).coerceAtLeast(1f),
          ),
        )
      }
      "rgb" in key || "chromatic" in key || "glitch" in key || "prism" in key -> {
        val shift = (0.06f * pulse) * w
        drawRect(Color(0xFFEF4444).copy(alpha = 0.72f), topLeft = Offset(w * 0.14f + shift, h * 0.22f), size = Size(w * 0.48f, h * 0.48f))
        drawRect(Color(0xFF06B6D4).copy(alpha = 0.72f), topLeft = Offset(w * 0.34f - shift, h * 0.28f), size = Size(w * 0.48f, h * 0.48f))
      }
      "ripple" in key || "shockwave" in key || "wave" in key || "liquid" in key -> {
        val r1 = w * (0.14f + 0.18f * phase)
        val r2 = w * (0.14f + 0.18f * ((phase + 0.5f) % 1f))
        drawCircle(accentColor, radius = r1.coerceAtLeast(1f), center = Offset(cx, cy), style = Stroke(1.4.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.65f), radius = r2.coerceAtLeast(1f), center = Offset(cx, cy), style = Stroke(1.1.dp.toPx()))
      }
      "halftone" in key || "manga" in key || "grain" in key || "crt" in key || "speedlines" in key -> {
        for (ix in 0..2) {
          for (iy in 0..2) {
            drawCircle(accentColor.copy(alpha = 0.6f + 0.3f * pulse), radius = 1.6.dp.toPx(), center = Offset(w * (0.24f + ix * 0.26f), h * (0.24f + iy * 0.26f)))
          }
        }
      }
      "vel" in key || "speed" in key || "slow" in key || "rev" in key -> {
        val path = Path().apply {
          moveTo(w * 0.14f, h * 0.78f)
          cubicTo(w * 0.4f, h * (0.75f - 0.15f * pulse), w * 0.55f, h * 0.22f, w * 0.86f, h * 0.24f)
        }
        drawPath(path, color = accentColor, style = Stroke(width = 2.dp.toPx()))
      }
      "blur" in key || "flare" in key || "lens" in key -> {
        drawLine(Color(0xFF60A5FA).copy(alpha = 0.6f + 0.3f * pulse), Offset(0f, cy), Offset(w, cy), strokeWidth = 2.8.dp.toPx())
        drawCircle(Color.White.copy(alpha = 0.8f), radius = (3.5f + 2f * pulse).dp.toPx(), center = Offset(cx, cy))
      }
      "vignette" in key || "dark" in key -> {
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = 0.45f), Color.Black),
            center = Offset(cx, cy),
            radius = (w * 0.65f).coerceAtLeast(1f),
          ),
        )
      }
      else -> {
        drawRect(
          brush = Brush.linearGradient(
            colors = listOf(accentColor.copy(alpha = 0.75f), VantaColors.PanelHeader),
          ),
        )
        drawCircle(Color.White.copy(alpha = 0.7f + 0.25f * pulse), radius = (2.4f + 1.2f * pulse).dp.toPx(), center = Offset(cx, cy))
      }
    }
  }
}
