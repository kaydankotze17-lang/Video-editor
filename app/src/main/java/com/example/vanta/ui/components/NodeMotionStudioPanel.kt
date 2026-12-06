package com.example.vanta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.NodeCategory
import com.example.vanta.core.model.NodeGraphPreset
import com.example.vanta.core.model.NodeSocketKind
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlin.math.abs
import kotlin.math.roundToInt

private const val NODE_WIDTH_DP = 132f
private const val NODE_HEIGHT_DP = 64f

@Composable
fun NodeMotionStudioPanel(
  state: VantaStudioUiState,
  onSetMode: (NodeStudioMode) -> Unit,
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
  onApplyPreset: (NodeGraphPreset) -> Unit,
  onSaveCustomPreset: (String, String) -> Unit,
  onRenameCustomPreset: (String, String) -> Unit,
  onDeleteCustomPreset: (String) -> Unit,
  onExportPresetJson: () -> Unit,
  onImportPresetJson: (String) -> Unit,
  onCopyClipGraph: () -> Unit,
  onPasteClipGraph: () -> Unit,
  onToggleExpand: () -> Unit,
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clip = state.primarySelectedClip
  if (clip == null) {
    EmptyClipToolPrompt("VANTA Node Motion Studio")
    return
  }

  val graph = clip.nodeGraph
  val signalLevels = state.activeVisualState?.nodeFrame?.nodeSignalLevels ?: emptyMap()

  var selectedNodeIds by remember(clip.id) {
    mutableStateOf(
      setOf(
        graph.nodes.firstOrNull {
          it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
        }?.id ?: graph.nodes.firstOrNull()?.id.orEmpty(),
      ).filter { it.isNotEmpty() }.toSet(),
    )
  }
  var multiSelectMode by remember { mutableStateOf(false) }
  var pendingOutSocket by remember(clip.id) { mutableStateOf<Pair<String, String>?>(null) } // (nodeId, socketId)

  var showCatalog by remember { mutableStateOf(false) }
  var showPresets by remember { mutableStateOf(false) }
  var showGroupDialog by remember { mutableStateOf(false) }
  var renameNodeTarget by remember { mutableStateOf<CompositorNode?>(null) }

  var canvasZoom by remember { mutableFloatStateOf(0.92f) }
  var canvasPanX by remember { mutableFloatStateOf(12f) }
  var canvasPanY by remember { mutableFloatStateOf(12f) }

  val primaryNodeId = selectedNodeIds.firstOrNull()
  val primaryNode = graph.nodes.firstOrNull { it.id == primaryNodeId }
    ?: graph.nodes.firstOrNull { it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .padding(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // 1. Studio Header Bar: Mode Switch, Add Node, Presets, Actions, Expand
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(30.dp)
        .background(VantaColors.PanelHeader, RoundedCornerShape(8.dp))
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
        .padding(horizontal = 4.dp)
        .horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      // Simple / Advanced Segmented Toggle
      Row(
        modifier = Modifier
          .background(VantaColors.AppBackground, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(1.dp),
      ) {
        NodeStudioMode.entries.forEach { mode ->
          val active = graph.mode == mode
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(if (active) VantaColors.AccentBlue else Color.Transparent)
              .clickable { onSetMode(mode) }
              .padding(horizontal = 7.dp, vertical = 2.dp)
              .testTag("node_mode_${mode.name.lowercase()}"),
          ) {
            Text(
              text = mode.label,
              style = VantaMonoSmallStyle,
              color = if (active) VantaColors.DeepInk else VantaColors.SilverSecondary,
            )
          }
        }
      }

      NodeActionChip(Icons.Default.Add, "+ Node", false, "node_open_catalog") { showCatalog = true }
      NodeActionChip(Icons.Default.Bookmarks, graph.activePresetName ?: "Presets", false, "node_open_presets") {
        showPresets = true
      }

      if (graph.mode == NodeStudioMode.ADVANCED) {
        NodeActionChip(
          if (multiSelectMode) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
          "Multi",
          multiSelectMode,
          "node_multi_select",
        ) { multiSelectMode = !multiSelectMode }
        NodeActionChip(Icons.Default.AutoAwesomeMosaic, "Layout", false, "node_auto_layout", onAutoLayout)
        NodeActionChip(Icons.Default.ContentCopy, "Copy", false, "node_copy") { onCopyNodes(selectedNodeIds) }
        if (state.copiedNodes.isNotEmpty()) {
          NodeActionChip(Icons.Default.ContentPaste, "Paste", false, "node_paste", onPasteNodes)
        }
        if (selectedNodeIds.size >= 2) {
          NodeActionChip(Icons.Default.FolderZip, "Group", false, "node_group") { showGroupDialog = true }
        }
        NodeActionChip(Icons.Default.ContentCopy, "Dup", false, "node_dup") { onDuplicateNodes(selectedNodeIds) }
        NodeActionChip(Icons.Default.DeleteOutline, "Del", false, "node_del") {
          onRemoveNodes(selectedNodeIds)
          selectedNodeIds = emptySet()
        }
      } else {
        NodeActionChip(Icons.Default.ContentCopy, "Copy Rig", false, "node_copy_rig", onCopyClipGraph)
        if (state.copiedClipNodeGraph != null) {
          NodeActionChip(Icons.Default.ContentPaste, "Paste Rig", false, "node_paste_rig", onPasteClipGraph)
        }
      }

      IconButton(onClick = onUndo, enabled = state.canUndo, modifier = Modifier.size(24.dp)) {
        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (state.canUndo) VantaColors.SilverPrimary else VantaColors.SilverMuted, modifier = Modifier.size(14.dp))
      }
      IconButton(onClick = onRedo, enabled = state.canRedo, modifier = Modifier.size(24.dp)) {
        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (state.canRedo) VantaColors.SilverPrimary else VantaColors.SilverMuted, modifier = Modifier.size(14.dp))
      }
      IconButton(onClick = onToggleExpand, modifier = Modifier.size(24.dp).testTag("node_toggle_expand")) {
        Icon(
          imageVector = if (state.isNodeWorkspaceExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
          contentDescription = "Expand Node Workspace",
          tint = VantaColors.SilverPrimary,
          modifier = Modifier.size(14.dp),
        )
      }
    }

    if (graph.mode == NodeStudioMode.SIMPLE) {
      val normT = ((state.playheadTicks - clip.timelineStartTicks).toFloat() /
        clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
      // SIMPLE MODE: Preset strip + Clean readable chain + Direct parameter controls
      SimpleNodeMotionView(
        clip = clip,
        normT = normT,
        presets = state.nodePresets,
        signalLevels = signalLevels,
        selectedNodeId = primaryNode?.id,
        onSelectNode = { id -> selectedNodeIds = setOf(id) },
        onApplyPreset = onApplyPreset,
        onAddQuickNode = { type -> onAddNode(type, primaryNode?.id) },
        onUpdateNode = onUpdateNode,
        onRemoveNode = { id -> onRemoveNodes(setOf(id)) },
        onToggleKeyframe = onToggleNodeKeyframe,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      )
    } else {
      // ADVANCED MODE: Zoomable/Pannable Node Graph Canvas + Minimap + Live Inspector
      Row(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AdvancedNodeCanvas(
          clip = clip,
          signalLevels = signalLevels,
          selectedNodeIds = selectedNodeIds,
          pendingOutSocket = pendingOutSocket,
          zoom = canvasZoom,
          panX = canvasPanX,
          panY = canvasPanY,
          onPanZoom = { dx, dy, dz ->
            canvasZoom = (canvasZoom * dz).coerceIn(0.55f, 1.85f)
            canvasPanX = (canvasPanX + dx).coerceIn(-600f, 360f)
            canvasPanY = (canvasPanY + dy).coerceIn(-400f, 260f)
          },
          onResetViewport = {
            canvasZoom = 0.92f
            canvasPanX = 12f
            canvasPanY = 12f
          },
          onTapNode = { nodeId ->
            selectedNodeIds = if (multiSelectMode) {
              if (nodeId in selectedNodeIds) selectedNodeIds - nodeId else selectedNodeIds + nodeId
            } else {
              setOf(nodeId)
            }
          },
          onDragNode = { nodeId, dxDp, dyDp ->
            onUpdateNode(nodeId) { n ->
              n.copy(
                x = (n.x + dxDp / canvasZoom).coerceIn(-120f, 1400f),
                y = (n.y + dyDp / canvasZoom).coerceIn(-60f, 700f),
              )
            }
          },
          onTapOutputSocket = { nodeId, socketId ->
            pendingOutSocket = if (pendingOutSocket == (nodeId to socketId)) null else (nodeId to socketId)
          },
          onTapInputSocket = { toNodeId, toSocketId ->
            val src = pendingOutSocket
            if (src != null) {
              onConnectSockets(src.first, src.second, toNodeId, toSocketId)
              pendingOutSocket = null
            }
          },
          onToggleBypass = { nodeId ->
            onUpdateNode(nodeId) { it.copy(isBypassed = !it.isBypassed) }
          },
          onUngroup = onUngroup,
          modifier = Modifier.weight(0.65f).fillMaxHeight(),
        )

        val normT = ((state.playheadTicks - clip.timelineStartTicks).toFloat() /
          clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        // Node Parameter & Wire Inspector
        NodePropertyInspector(
          clip = clip,
          normT = normT,
          node = primaryNode,
          signalLevel = primaryNode?.let { signalLevels[it.id] } ?: 0f,
          onUpdateNode = onUpdateNode,
          onDisconnectWire = onDisconnectWire,
          onRenameNode = { renameNodeTarget = it },
          onToggleKeyframe = onToggleNodeKeyframe,
          onRemoveNode = { id ->
            onRemoveNodes(setOf(id))
            selectedNodeIds = selectedNodeIds - id
          },
          modifier = Modifier.weight(0.35f).fillMaxHeight(),
        )
      }
    }
  }

  if (showCatalog) {
    NodeCatalogDialog(
      onDismiss = { showCatalog = false },
      onSelectType = { type -> onAddNode(type, primaryNode?.id) },
    )
  }

  if (showPresets) {
    NodePresetsDialog(
      presets = state.nodePresets,
      activePresetName = graph.activePresetName,
      onDismiss = { showPresets = false },
      onApplyPreset = onApplyPreset,
      onSaveCurrentPreset = onSaveCustomPreset,
      onRenamePreset = onRenameCustomPreset,
      onDeletePreset = onDeleteCustomPreset,
      onExportCurrentJson = onExportPresetJson,
      onImportPresetJson = onImportPresetJson,
    )
  }

  if (showGroupDialog) {
    RenameOrGroupDialog(
      title = "Create Node Group",
      initialValue = "Motion Group",
      onDismiss = { showGroupDialog = false },
      onConfirm = { name ->
        onGroupNodes(selectedNodeIds, name)
        showGroupDialog = false
      },
    )
  }

  renameNodeTarget?.let { target ->
    RenameOrGroupDialog(
      title = "Rename Node",
      initialValue = target.label,
      onDismiss = { renameNodeTarget = null },
      onConfirm = { newLabel ->
        onUpdateNode(target.id) { it.copy(label = newLabel.ifBlank { it.type.label }) }
        renameNodeTarget = null
      },
    )
  }
}

@Composable
private fun SimpleNodeMotionView(
  clip: TimelineClip,
  normT: Float,
  presets: List<NodeGraphPreset>,
  signalLevels: Map<String, Float>,
  selectedNodeId: String?,
  onSelectNode: (String) -> Unit,
  onApplyPreset: (NodeGraphPreset) -> Unit,
  onAddQuickNode: (CompositorNodeType) -> Unit,
  onUpdateNode: (String, (CompositorNode) -> CompositorNode) -> Unit,
  onRemoveNode: (String) -> Unit,
  onToggleKeyframe: (String, String, Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val editableNodes = clip.nodeGraph.nodes.filter {
    it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
  }
  val activeNode = editableNodes.firstOrNull { it.id == selectedNodeId } ?: editableNodes.firstOrNull()

  Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
    // 1. 12 Built-in + Custom Presets Strip
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      presets.forEach { preset ->
        val selected = clip.nodeGraph.activePresetName == preset.name
        StudioChoiceChip(preset.name, selected) { onApplyPreset(preset) }
      }
    }

    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      // Left: Clean auto-chain list
      Column(
        modifier = Modifier
          .weight(0.46f)
          .fillMaxHeight()
          .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(5.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text("ACTIVE NODE CHAIN (${editableNodes.size})", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        editableNodes.forEach { node ->
          val isSel = node.id == activeNode?.id
          val sig = (signalLevels[node.id] ?: node.intensity).coerceIn(0f, 1f)
          val catColor = nodeCategoryColor(node.type.nodeCategory)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(if (isSel) VantaColors.AccentBlueMuted else VantaColors.PanelHeader)
              .border(1.dp, if (isSel) catColor else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
              .clickable { onSelectNode(node.id) }
              .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Box(
              modifier = Modifier
                .width(3.dp)
                .height(22.dp)
                .background(if (node.isBypassed) VantaColors.SilverMuted else catColor, RoundedCornerShape(1.dp)),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = node.label,
                style = MaterialTheme.typography.bodySmall,
                color = if (node.isBypassed) VantaColors.SilverMuted else VantaColors.SilverPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(3.dp)
                  .background(VantaColors.AppBackground),
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(sig)
                    .fillMaxHeight()
                    .background(if (node.isBypassed) VantaColors.SilverMuted else catColor),
                )
              }
            }
            IconButton(
              onClick = { onUpdateNode(node.id) { it.copy(isBypassed = !it.isBypassed) } },
              modifier = Modifier.size(20.dp),
            ) {
              Icon(
                imageVector = if (node.isBypassed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = "Bypass",
                tint = if (node.isBypassed) VantaColors.SilverMuted else VantaColors.SilverPrimary,
                modifier = Modifier.size(13.dp),
              )
            }
          }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(
            CompositorNodeType.CAMERA_SHAKE,
            CompositorNodeType.DEEP_GLOW,
            CompositorNodeType.RGB_SPLIT,
            CompositorNodeType.AUDIO_REACTIVE,
          ).forEach { quickType ->
            StudioChoiceChip("+ ${quickType.label}", false) { onAddQuickNode(quickType) }
          }
        }
      }

      // Right: Direct parameter sliders
      NodePropertyInspector(
        clip = clip,
        normT = normT,
        node = activeNode,
        signalLevel = activeNode?.let { signalLevels[it.id] } ?: 0f,
        onUpdateNode = onUpdateNode,
        onDisconnectWire = {},
        onRenameNode = {},
        onToggleKeyframe = onToggleKeyframe,
        onRemoveNode = onRemoveNode,
        modifier = Modifier.weight(0.54f).fillMaxHeight(),
      )
    }
  }
}

@Composable
private fun AdvancedNodeCanvas(
  clip: TimelineClip,
  signalLevels: Map<String, Float>,
  selectedNodeIds: Set<String>,
  pendingOutSocket: Pair<String, String>?,
  zoom: Float,
  panX: Float,
  panY: Float,
  onPanZoom: (Float, Float, Float) -> Unit,
  onResetViewport: () -> Unit,
  onTapNode: (String) -> Unit,
  onDragNode: (String, Float, Float) -> Unit,
  onTapOutputSocket: (String, String) -> Unit,
  onTapInputSocket: (String, String) -> Unit,
  onToggleBypass: (String) -> Unit,
  onUngroup: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val graph = clip.nodeGraph
  val density = LocalDensity.current.density

  Box(
    modifier = modifier
      .background(VantaColors.AppBackground, RoundedCornerShape(8.dp))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
      .clipToBounds()
      .pointerInput(clip.id) {
        detectTransformGestures { _, pan, gestureZoom, _ ->
          onPanZoom(pan.x / density, pan.y / density, gestureZoom)
        }
      }
      .testTag("advanced_node_canvas"),
  ) {
    // Grid + Group Boxes + Cubic Bezier Wires
    Canvas(modifier = Modifier.fillMaxSize()) {
      val step = (28f * zoom).dp.toPx().coerceAtLeast(10f)
      var gx = (panX * density) % step
      while (gx < size.width) {
        if (gx >= 0f) drawLine(VantaColors.HairlineBorder.copy(alpha = 0.28f), Offset(gx, 0f), Offset(gx, size.height))
        gx += step
      }
      var gy = (panY * density) % step
      while (gy < size.height) {
        if (gy >= 0f) drawLine(VantaColors.HairlineBorder.copy(alpha = 0.28f), Offset(0f, gy), Offset(size.width, gy))
        gy += step
      }

      // Draw Node Group containers
      graph.groups.forEach { grp ->
        val members = graph.nodes.filter { it.id in grp.nodeIds }
        if (members.isNotEmpty()) {
          val minX = ((members.minOf { it.x } * zoom + panX) - 10f).dp.toPx()
          val minY = ((members.minOf { it.y } * zoom + panY) - 14f).dp.toPx()
          val maxX = (((members.maxOf { it.x } + NODE_WIDTH_DP) * zoom + panX) + 10f).dp.toPx()
          val maxY = (((members.maxOf { it.y } + NODE_HEIGHT_DP) * zoom + panY) + 10f).dp.toPx()
          drawRect(
            color = VantaColors.ControlSurface.copy(alpha = 0.3f),
            topLeft = Offset(minX, minY),
            size = Size((maxX - minX).coerceAtLeast(40f), (maxY - minY).coerceAtLeast(40f)),
          )
          drawRect(
            color = VantaColors.ActiveBorder,
            topLeft = Offset(minX, minY),
            size = Size((maxX - minX).coerceAtLeast(40f), (maxY - minY).coerceAtLeast(40f)),
            style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
          )
        }
      }

      // Draw Cubic Bezier Socket-to-Socket Wires
      graph.connections.forEach { conn ->
        val from = graph.nodes.firstOrNull { it.id == conn.fromNodeId }
        val to = graph.nodes.firstOrNull { it.id == conn.toNodeId }
        if (from != null && to != null) {
          val outList = from.type.outputSockets()
          val inList = to.type.inputSockets()
          val outIdx = outList.indexOfFirst { it.id == conn.fromSocketId }.coerceAtLeast(0)
          val inIdx = inList.indexOfFirst { it.id == conn.toSocketId }.coerceAtLeast(0)
          val outFracY = (outIdx + 1f) / (outList.size + 1f)
          val inFracY = (inIdx + 1f) / (inList.size + 1f)

          val start = Offset(
            ((from.x + NODE_WIDTH_DP) * zoom + panX).dp.toPx(),
            ((from.y + NODE_HEIGHT_DP * outFracY) * zoom + panY).dp.toPx(),
          )
          val end = Offset(
            (to.x * zoom + panX).dp.toPx(),
            ((to.y + NODE_HEIGHT_DP * inFracY) * zoom + panY).dp.toPx(),
          )
          val midX = (start.x + end.x) / 2f
          val path = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(midX, start.y, midX, end.y, end.x, end.y)
          }
          val isSignalWire = conn.toSocketId == "mod_in" || conn.fromSocketId == "sig_out"
          drawPath(
            path = path,
            color = if (isSignalWire) VantaColors.NodeAnimation else VantaColors.AccentBlue,
            style = Stroke(width = (1.8f * zoom).dp.toPx().coerceAtLeast(1.2f)),
          )
        }
      }
    }

    // Group labels / ungroup tags
    graph.groups.forEach { grp ->
      val members = graph.nodes.filter { it.id in grp.nodeIds }
      if (members.isNotEmpty()) {
        val gx = (members.minOf { it.x } * zoom + panX - 6f).dp
        val gy = (members.minOf { it.y } * zoom + panY - 26f).dp
        Row(
          modifier = Modifier
            .offset(x = gx, y = gy)
            .background(VantaColors.ControlSurface, RoundedCornerShape(8.dp))
            .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
            .clickable { onUngroup(grp.id) }
            .padding(horizontal = 5.dp, vertical = 1.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text("${grp.name} ×", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        }
      }
    }

    // Draggable Node Cards with Input / Output Sockets
    graph.nodes.forEach { node ->
      val isSelected = node.id in selectedNodeIds
      val catColor = nodeCategoryColor(node.type.nodeCategory)
      var dragDxDp by remember(node.id) { mutableFloatStateOf(0f) }
      var dragDyDp by remember(node.id) { mutableFloatStateOf(0f) }
      val screenX = (node.x * zoom + panX + dragDxDp).dp
      val screenY = (node.y * zoom + panY + dragDyDp).dp
      val sig = (signalLevels[node.id] ?: node.intensity).coerceIn(0f, 1f)
      val inSockets = node.type.inputSockets()
      val outSockets = node.type.outputSockets()

      Box(
        modifier = Modifier
          .offset { IntOffset(screenX.roundToPx(), screenY.roundToPx()) }
          .width((NODE_WIDTH_DP * zoom).dp)
          .height((NODE_HEIGHT_DP * zoom).dp)
          .pointerInput(node.id, zoom) {
            detectDragGestures(
              onDragStart = {
                dragDxDp = 0f
                dragDyDp = 0f
              },
              onDrag = { change, dragAmount ->
                change.consume()
                dragDxDp += dragAmount.x / density
                dragDyDp += dragAmount.y / density
              },
              onDragEnd = {
                if (abs(dragDxDp) > 0.5f || abs(dragDyDp) > 0.5f) {
                  onDragNode(node.id, dragDxDp, dragDyDp)
                }
                dragDxDp = 0f
                dragDyDp = 0f
              },
              onDragCancel = {
                dragDxDp = 0f
                dragDyDp = 0f
              },
            )
          }
          .testTag("node_card_${node.id}"),
      ) {
        // Main Node Body
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (node.isBypassed) VantaColors.StudioCanvas else VantaColors.PanelHeader)
            .border(
              if (isSelected) 1.5.dp else 1.dp,
              if (isSelected) VantaColors.AccentBlue else VantaColors.ActiveBorder,
              RoundedCornerShape(8.dp),
            )
            .clickable { onTapNode(node.id) }
            .padding(horizontal = 7.dp, vertical = 4.dp),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = node.type.nodeCategory.label.uppercase(),
              style = VantaMonoSmallStyle,
              color = if (node.isBypassed) VantaColors.SilverMuted else catColor,
              maxLines = 1,
            )
            Icon(
              imageVector = if (node.isBypassed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
              contentDescription = "Toggle Bypass",
              tint = if (node.isBypassed) VantaColors.SilverMuted else VantaColors.SilverSecondary,
              modifier = Modifier
                .size(12.dp)
                .clickable { onToggleBypass(node.id) },
            )
          }

          Text(
            text = node.label,
            style = MaterialTheme.typography.bodySmall,
            color = if (node.isBypassed) VantaColors.SilverMuted else VantaColors.SilverPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )

          // Live evaluated signal / intensity preview bar
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(3.dp)
              .background(VantaColors.AppBackground),
          ) {
            Box(
              modifier = Modifier
                .fillMaxWidth(sig)
                .fillMaxHeight()
                .background(if (node.isBypassed) VantaColors.SilverMuted else catColor),
            )
          }
        }

        // Left Input Sockets (24dp touchscreen target wrapping 14dp visual dot)
        Column(
          modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight(),
          verticalArrangement = Arrangement.SpaceEvenly,
        ) {
          inSockets.forEach { sock ->
            val waitingForInput = pendingOutSocket != null && pendingOutSocket.first != node.id
            Box(
              modifier = Modifier
                .size(24.dp)
                .clickable { onTapInputSocket(node.id, sock.id) }
                .testTag("in_sock_${node.id}_${sock.id}"),
              contentAlignment = Alignment.CenterStart,
            ) {
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(if (waitingForInput) VantaColors.AccentBlue else VantaColors.ControlSurface)
                  .border(
                    1.5.dp,
                    if (sock.kind == NodeSocketKind.SIGNAL) VantaColors.NodeAnimation else VantaColors.AccentBlue,
                    CircleShape,
                  ),
              )
            }
          }
        }

        // Right Output Sockets (24dp touchscreen target wrapping 14dp visual dot)
        Column(
          modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
          verticalArrangement = Arrangement.SpaceEvenly,
        ) {
          outSockets.forEach { sock ->
            val isWiringThis = pendingOutSocket == (node.id to sock.id)
            Box(
              modifier = Modifier
                .size(24.dp)
                .clickable { onTapOutputSocket(node.id, sock.id) }
                .testTag("out_sock_${node.id}_${sock.id}"),
              contentAlignment = Alignment.CenterEnd,
            ) {
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(if (isWiringThis) VantaColors.AccentBlue else VantaColors.PanelHeader)
                  .border(
                    1.5.dp,
                    if (sock.kind == NodeSocketKind.SIGNAL) VantaColors.NodeAnimation else VantaColors.AccentBlue,
                    CircleShape,
                  ),
              )
            }
          }
        }
      }
    }

    // Pending wire hint banner
    if (pendingOutSocket != null) {
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 4.dp)
          .background(VantaColors.SilverPrimary, RoundedCornerShape(8.dp))
          .padding(horizontal = 8.dp, vertical = 2.dp),
      ) {
        Text(
          text = "Tap an input socket to connect (or same output to cancel)",
          style = VantaMonoSmallStyle,
          color = VantaColors.DeepInk,
        )
      }
    }

    // Zoom controls overlay (top-left)
    Row(
      modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      MiniCanvasBtn(Icons.Default.ZoomOut, "Zoom Out") { onPanZoom(0f, 0f, 0.85f) }
      MiniCanvasBtn(Icons.Default.ZoomIn, "Zoom In") { onPanZoom(0f, 0f, 1.18f) }
      Box(
        modifier = Modifier
          .height(22.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.PanelHeader.copy(alpha = 0.85f))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .clickable(onClick = onResetViewport)
          .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text("Fit ${(zoom * 100).toInt()}%", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      }
    }

    // Live Minimap (bottom-right)
    Box(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(5.dp)
        .size(width = 76.dp, height = 44.dp)
        .background(VantaColors.PanelHeader.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
        val maxX = (graph.nodes.maxOfOrNull { it.x + NODE_WIDTH_DP } ?: 500f).coerceAtLeast(500f)
        val maxY = (graph.nodes.maxOfOrNull { it.y + NODE_HEIGHT_DP } ?: 250f).coerceAtLeast(250f)
        graph.nodes.forEach { node ->
          val nx = (node.x / maxX).coerceIn(0f, 0.92f) * size.width
          val ny = (node.y / maxY).coerceIn(0f, 0.9f) * size.height
          val isSel = node.id in selectedNodeIds
          drawRect(
            color = if (isSel) VantaColors.SilverPrimary else VantaColors.SilverMuted,
            topLeft = Offset(nx, ny),
            size = Size(8.dp.toPx(), 4.dp.toPx()),
          )
        }
      }
    }
  }
}

@Composable
private fun NodePropertyInspector(
  clip: TimelineClip,
  normT: Float,
  node: CompositorNode?,
  signalLevel: Float,
  onUpdateNode: (String, (CompositorNode) -> CompositorNode) -> Unit,
  onDisconnectWire: (String) -> Unit,
  onRenameNode: (CompositorNode) -> Unit,
  onToggleKeyframe: (String, String, Float) -> Unit,
  onRemoveNode: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
      .padding(6.dp)
      .verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    if (node == null) {
      Text("Tap any node to edit parameters, curves, or connections.", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
      return@Column
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
      Text(
        text = node.type.nodeCategory.label.uppercase(),
        style = VantaMonoSmallStyle,
        color = nodeCategoryColor(node.type.nodeCategory),
      )
        Text(node.label, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      IconButton(onClick = { onRenameNode(node) }, modifier = Modifier.size(22.dp)) {
        Icon(Icons.Default.Edit, contentDescription = "Rename Node", tint = VantaColors.SilverSecondary, modifier = Modifier.size(13.dp))
      }
    }

    // Live signal readout bar
    Text("EVALUATED OUT: ${(signalLevel * 100).toInt()}%", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)

    val hasKfAtPlayhead = node.keyframes.any { it.paramKey == "intensity" && abs(it.normalizedTime - normT) <= 0.03f }
    val hasAnyKf = node.keyframes.any { it.paramKey == "intensity" }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clickable { onToggleKeyframe(node.id, "intensity", node.intensity) },
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .size(9.dp)
            .rotate(45f)
            .background(
              when {
                hasKfAtPlayhead -> VantaColors.KeyframeDiamond
                hasAnyKf -> VantaColors.AccentBlue
                else -> VantaColors.ControlSurface
              },
            )
            .border(1.dp, if (hasKfAtPlayhead) VantaColors.KeyframeDiamond else VantaColors.AccentBlue),
        )
      }
      Box(modifier = Modifier.weight(1f)) {
        CompactSlider("Strength / Mix", "${(node.intensity * 100).toInt()}%", node.intensity, 0f..1.5f) { v ->
          onUpdateNode(node.id) { cur ->
            val updatedKfs = if (cur.keyframes.any { it.paramKey == "intensity" }) {
              val existing = cur.keyframes.firstOrNull { it.paramKey == "intensity" && abs(it.normalizedTime - normT) <= 0.03f }
              if (existing != null) {
                cur.keyframes.map { if (it.id == existing.id) it.copy(value = v) else it }
              } else {
                (cur.keyframes + com.example.vanta.core.model.NodeParamKeyframe(
                  paramKey = "intensity",
                  normalizedTime = normT,
                  value = v,
                )).sortedBy { it.normalizedTime }
              }
            } else {
              cur.keyframes
            }
            cur.copy(intensity = v, keyframes = updatedKfs)
          }
        }
      }
    }

    CompactSlider("Rate / Spread", "${(node.secondaryValue * 100).toInt()}%", node.secondaryValue, 0f..1f) { v ->
      onUpdateNode(node.id) { it.copy(secondaryValue = v) }
    }

    // Text / Expression input for TEXT_INPUT or EXPRESSION_INPUT
    if (node.type == CompositorNodeType.TEXT_INPUT || node.type == CompositorNodeType.EXPRESSION_INPUT) {
      OutlinedTextField(
        value = node.textValue,
        onValueChange = { txt -> onUpdateNode(node.id) { it.copy(textValue = txt) } },
        placeholder = {
          Text(
            if (node.type == CompositorNodeType.EXPRESSION_INPUT) "sin(t*6.28)*0.5+0.5" else "Overlay text...",
            style = MaterialTheme.typography.bodySmall,
          )
        },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.SilverPrimary,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedTextColor = VantaColors.SilverPrimary,
          unfocusedTextColor = VantaColors.SilverPrimary,
        ),
        modifier = Modifier.fillMaxWidth().height(44.dp),
      )
    }

    // Target parameter picker for Animation & Procedural drivers
    if (node.type.nodeCategory == NodeCategory.ANIMATION || node.type.nodeCategory == NodeCategory.PROCEDURAL) {
      Text("TARGET PARAM", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf("intensity", "scale", "posX", "posY", "rotZ").forEach { paramKey ->
          StudioChoiceChip(paramKey, node.targetParam == paramKey) {
            onUpdateNode(node.id) { it.copy(targetParam = paramKey) }
          }
        }
      }
    }

    // Wire connections list (tap to disconnect)
    val attachedConns = clip.nodeGraph.connections.filter { it.toNodeId == node.id || it.fromNodeId == node.id }
    if (attachedConns.isNotEmpty()) {
      Text("WIRES (${attachedConns.size})", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      attachedConns.take(4).forEach { conn ->
        val peerId = if (conn.fromNodeId == node.id) conn.toNodeId else conn.fromNodeId
        val peerName = clip.nodeGraph.nodes.firstOrNull { it.id == peerId }?.label ?: "Node"
        val dir = if (conn.fromNodeId == node.id) "→ $peerName" else "← $peerName"
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.PanelHeader)
            .clickable { onDisconnectWire(conn.id) }
            .padding(horizontal = 5.dp, vertical = 3.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(dir, style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary, maxLines = 1)
          Text("Cut ×", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
        }
      }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      StudioChoiceChip(if (node.isBypassed) "Enable" else "Bypass", node.isBypassed) {
        onUpdateNode(node.id) { it.copy(isBypassed = !it.isBypassed) }
      }
      if (node.type != CompositorNodeType.FOOTAGE_INPUT && node.type != CompositorNodeType.OUTPUT) {
        StudioChoiceChip("Remove", false) { onRemoveNode(node.id) }
      }
    }
  }
}

@Composable
private fun NodeActionChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  active: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .height(22.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(if (active) VantaColors.AccentBlue else VantaColors.ControlSurface)
      .border(1.dp, if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 6.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = if (active) VantaColors.DeepInk else VantaColors.SilverPrimary,
      modifier = Modifier.size(12.dp),
    )
    Text(
      text = label,
      style = VantaMonoSmallStyle,
      color = if (active) VantaColors.DeepInk else VantaColors.SilverPrimary,
    )
  }
}

@Composable
private fun MiniCanvasBtn(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  desc: String,
  onClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .size(22.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(VantaColors.PanelHeader.copy(alpha = 0.85f))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Icon(icon, contentDescription = desc, tint = VantaColors.SilverPrimary, modifier = Modifier.size(13.dp))
  }
}

private fun nodeCategoryColor(category: NodeCategory): Color = when (category) {
  NodeCategory.MOTION -> VantaColors.NodeMotion
  NodeCategory.ANIMATION -> VantaColors.NodeAnimation
  NodeCategory.VISUAL_FX -> VantaColors.NodeFx
  NodeCategory.COMPOSITING -> VantaColors.NodeComposite
  NodeCategory.PROCEDURAL -> VantaColors.NodeProcedural
  NodeCategory.ROUTING -> VantaColors.NodeRouting
}
