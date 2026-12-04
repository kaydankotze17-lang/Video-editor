package com.example.vanta.engine.nodes

import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.NodeCategory
import com.example.vanta.core.model.NodeCompositorGraph
import com.example.vanta.core.model.NodeConnection
import com.example.vanta.core.model.NodeGroupDefinition
import com.example.vanta.core.model.NodeSocketKind
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.TimelineClip
import java.util.UUID

data class ConnectionValidationResult(
  val isValid: Boolean,
  val reason: String? = null,
)

/**
 * Node Motion Studio graph operations, socket/cycle validation, auto-layout,
 * Simple <-> Advanced mode sync, and ClipEffectItem compiler.
 */
object NodeCompositorEngine {

  fun addNode(
    graph: NodeCompositorGraph,
    type: CompositorNodeType,
    x: Float? = null,
    y: Float? = null,
    attachTargetNodeId: String? = null,
  ): NodeCompositorGraph {
    val count = graph.nodes.size
    val isSignalProducer = type.nodeCategory == NodeCategory.ANIMATION ||
      (type.nodeCategory == NodeCategory.PROCEDURAL && type != CompositorNodeType.PARTICLE_GENERATOR)

    val newNode = CompositorNode(
      type = type,
      x = x ?: if (isSignalProducer) 120f + (count % 3) * 110f else 130f + (count % 4) * 95f,
      y = y ?: if (isSignalProducer) 24f else 110f + ((count / 4) % 2) * 85f,
      intensity = 0.65f,
    )

    val outSocket = newNode.type.outputSockets().firstOrNull()
    val inSocket = newNode.type.inputSockets().firstOrNull { it.kind == NodeSocketKind.MEDIA || it.kind == NodeSocketKind.ANY }

    val updatedConnections = if (isSignalProducer && outSocket != null) {
      // Attach signal producer to the specified target node or last non-output motion/FX node
      val target = graph.nodes.firstOrNull { it.id == attachTargetNodeId && it.type != CompositorNodeType.FOOTAGE_INPUT }
        ?: graph.nodes.lastOrNull {
          it.type != CompositorNodeType.FOOTAGE_INPUT &&
            it.type != CompositorNodeType.OUTPUT &&
            it.type.inputSockets().any { s -> s.kind == NodeSocketKind.SIGNAL }
        }
      val targetSigSocket = target?.type?.inputSockets()?.firstOrNull { it.kind == NodeSocketKind.SIGNAL }
      if (target != null && targetSigSocket != null) {
        graph.connections + NodeConnection(
          fromNodeId = newNode.id,
          toNodeId = target.id,
          fromSocketId = outSocket.id,
          toSocketId = targetSigSocket.id,
        )
      } else {
        graph.connections
      }
    } else if (outSocket != null && inSocket != null) {
      // Splice media/motion/FX node directly before OUTPUT so it takes effect immediately
      val outputNode = graph.nodes.firstOrNull { it.type == CompositorNodeType.OUTPUT }
      val incomingToOutput = outputNode?.let { out ->
        graph.connections.firstOrNull { it.toNodeId == out.id && it.toSocketId == "media_in" }
          ?: graph.connections.firstOrNull { it.toNodeId == out.id }
      }
      if (outputNode != null && incomingToOutput != null) {
        graph.connections.filterNot { it.id == incomingToOutput.id } +
          NodeConnection(
            fromNodeId = incomingToOutput.fromNodeId,
            toNodeId = newNode.id,
            fromSocketId = incomingToOutput.fromSocketId,
            toSocketId = inSocket.id,
          ) +
          NodeConnection(
            fromNodeId = newNode.id,
            toNodeId = outputNode.id,
            fromSocketId = outSocket.id,
            toSocketId = incomingToOutput.toSocketId,
          )
      } else {
        graph.connections
      }
    } else {
      graph.connections
    }

    return graph.copy(
      nodes = graph.nodes + newNode,
      connections = updatedConnections,
    )
  }

  fun removeNode(graph: NodeCompositorGraph, nodeId: String): NodeCompositorGraph {
    return removeNodes(graph, setOf(nodeId))
  }

  fun removeNodes(graph: NodeCompositorGraph, nodeIds: Set<String>): NodeCompositorGraph {
    var current = graph
    for (id in nodeIds) {
      val node = current.nodes.firstOrNull { it.id == id } ?: continue
      if (node.type == CompositorNodeType.FOOTAGE_INPUT || node.type == CompositorNodeType.OUTPUT) {
        continue
      }
      val incomingMedia = current.connections.firstOrNull { it.toNodeId == id && it.toSocketId != "mod_in" }
      val outgoingMedia = current.connections.firstOrNull { it.fromNodeId == id && it.fromSocketId != "sig_out" }
      val bridged = if (incomingMedia != null && outgoingMedia != null) {
        listOf(
          NodeConnection(
            fromNodeId = incomingMedia.fromNodeId,
            toNodeId = outgoingMedia.toNodeId,
            fromSocketId = incomingMedia.fromSocketId,
            toSocketId = outgoingMedia.toSocketId,
          ),
        )
      } else {
        emptyList()
      }
      current = current.copy(
        nodes = current.nodes.filterNot { it.id == id },
        connections = current.connections.filterNot { it.fromNodeId == id || it.toNodeId == id } + bridged,
        groups = current.groups.mapNotNull { g ->
          val nextIds = g.nodeIds.filterNot { it == id }
          if (nextIds.isEmpty()) null else g.copy(nodeIds = nextIds)
        },
      )
    }
    return current
  }

  fun validateConnection(
    graph: NodeCompositorGraph,
    fromNodeId: String,
    fromSocketId: String,
    toNodeId: String,
    toSocketId: String,
  ): ConnectionValidationResult {
    if (fromNodeId == toNodeId) {
      return ConnectionValidationResult(false, "Cannot connect a node to itself")
    }
    val fromNode = graph.nodes.firstOrNull { it.id == fromNodeId }
      ?: return ConnectionValidationResult(false, "Source node missing")
    val toNode = graph.nodes.firstOrNull { it.id == toNodeId }
      ?: return ConnectionValidationResult(false, "Target node missing")

    val fromSocket = fromNode.type.outputSockets().firstOrNull { it.id == fromSocketId }
      ?: return ConnectionValidationResult(false, "Invalid output socket")
    val toSocket = toNode.type.inputSockets().firstOrNull { it.id == toSocketId }
      ?: return ConnectionValidationResult(false, "Invalid input socket")

    val kindsCompatible = fromSocket.kind == NodeSocketKind.ANY ||
      toSocket.kind == NodeSocketKind.ANY ||
      fromSocket.kind == toSocket.kind
    if (!kindsCompatible) {
      return ConnectionValidationResult(
        false,
        "Incompatible sockets: ${fromSocket.kind.label} → ${toSocket.kind.label}",
      )
    }

    if (graph.connections.any {
        it.fromNodeId == fromNodeId &&
          it.toNodeId == toNodeId &&
          it.fromSocketId == fromSocketId &&
          it.toSocketId == toSocketId
      }
    ) {
      return ConnectionValidationResult(false, "Connection already exists")
    }

    if (wouldCreateCycle(graph, fromNodeId, toNodeId)) {
      return ConnectionValidationResult(false, "Cycle rejected: graph must remain acyclic")
    }

    return ConnectionValidationResult(true)
  }

  fun wouldCreateCycle(graph: NodeCompositorGraph, fromNodeId: String, toNodeId: String): Boolean {
    if (fromNodeId == toNodeId) return true
    // Adding edge fromNodeId -> toNodeId creates a cycle iff fromNodeId is reachable from toNodeId
    val visited = mutableSetOf<String>()
    val stack = ArrayDeque<String>()
    stack.addLast(toNodeId)
    while (stack.isNotEmpty()) {
      val cur = stack.removeLast()
      if (cur == fromNodeId) return true
      if (!visited.add(cur)) continue
      graph.connections.filter { it.fromNodeId == cur }.forEach { conn ->
        stack.addLast(conn.toNodeId)
      }
    }
    return false
  }

  fun connectNodes(
    graph: NodeCompositorGraph,
    fromId: String,
    toId: String,
    fromSocketId: String = "media_out",
    toSocketId: String = "media_in",
  ): Pair<NodeCompositorGraph, ConnectionValidationResult> {
    val validation = validateConnection(graph, fromId, fromSocketId, toId, toSocketId)
    if (!validation.isValid) return graph to validation

    // Single-wire replacement on specific input socket to prevent ambiguous double media feeds
    val filtered = if (toSocketId != "mod_in") {
      graph.connections.filterNot { it.toNodeId == toId && it.toSocketId == toSocketId }
    } else {
      graph.connections
    }

    return graph.copy(
      connections = filtered + NodeConnection(
        fromNodeId = fromId,
        toNodeId = toId,
        fromSocketId = fromSocketId,
        toSocketId = toSocketId,
      ),
    ) to validation
  }

  fun disconnectConnection(graph: NodeCompositorGraph, connectionId: String): NodeCompositorGraph {
    return graph.copy(connections = graph.connections.filterNot { it.id == connectionId })
  }

  fun duplicateNodes(graph: NodeCompositorGraph, nodeIds: Set<String>): Pair<NodeCompositorGraph, Set<String>> {
    val candidates = graph.nodes.filter {
      it.id in nodeIds && it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    if (candidates.isEmpty()) return graph to emptySet()
    val idMap = candidates.associate { it.id to UUID.randomUUID().toString() }
    val clonedNodes = candidates.map { n ->
      n.copy(
        id = idMap.getValue(n.id),
        label = "${n.label} Copy",
        x = n.x + 32f,
        y = n.y + 38f,
        groupId = null,
      )
    }
    val clonedConns = graph.connections.mapNotNull { c ->
      val newFrom = idMap[c.fromNodeId]
      val newTo = idMap[c.toNodeId]
      if (newFrom != null && newTo != null) {
        c.copy(id = UUID.randomUUID().toString(), fromNodeId = newFrom, toNodeId = newTo)
      } else {
        null
      }
    }
    return graph.copy(
      nodes = graph.nodes + clonedNodes,
      connections = graph.connections + clonedConns,
    ) to clonedNodes.map { it.id }.toSet()
  }

  fun pasteNodes(
    graph: NodeCompositorGraph,
    copiedNodes: List<CompositorNode>,
    copiedConnections: List<NodeConnection>,
  ): Pair<NodeCompositorGraph, Set<String>> {
    val pasteable = copiedNodes.filter {
      it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    if (pasteable.isEmpty()) return graph to emptySet()
    val idMap = pasteable.associate { it.id to UUID.randomUUID().toString() }
    val newNodes = pasteable.map { n ->
      n.copy(
        id = idMap.getValue(n.id),
        x = n.x + 28f,
        y = n.y + 34f,
        groupId = null,
      )
    }
    val newConns = copiedConnections.mapNotNull { c ->
      val nf = idMap[c.fromNodeId]
      val nt = idMap[c.toNodeId]
      if (nf != null && nt != null) {
        c.copy(id = UUID.randomUUID().toString(), fromNodeId = nf, toNodeId = nt)
      } else {
        null
      }
    }
    return graph.copy(
      nodes = graph.nodes + newNodes,
      connections = graph.connections + newConns,
    ) to newNodes.map { it.id }.toSet()
  }

  fun groupSelectedNodes(
    graph: NodeCompositorGraph,
    nodeIds: Set<String>,
    groupName: String,
  ): NodeCompositorGraph {
    val validIds = graph.nodes
      .filter {
        it.id in nodeIds &&
          it.type != CompositorNodeType.FOOTAGE_INPUT &&
          it.type != CompositorNodeType.OUTPUT
      }
      .map { it.id }
    if (validIds.size < 2) return graph
    val grpId = UUID.randomUUID().toString()
    val cleanedGroups = graph.groups.mapNotNull { g ->
      val rem = g.nodeIds.filterNot { it in validIds }
      if (rem.isEmpty()) null else g.copy(nodeIds = rem)
    }
    val newGroup = NodeGroupDefinition(
      id = grpId,
      name = groupName.ifBlank { "Group ${cleanedGroups.size + 1}" },
      nodeIds = validIds,
    )
    return graph.copy(
      nodes = graph.nodes.map { n -> if (n.id in validIds) n.copy(groupId = grpId) else n },
      groups = cleanedGroups + newGroup,
    )
  }

  fun ungroup(graph: NodeCompositorGraph, groupId: String): NodeCompositorGraph {
    return graph.copy(
      nodes = graph.nodes.map { n -> if (n.groupId == groupId) n.copy(groupId = null) else n },
      groups = graph.groups.filterNot { it.id == groupId },
    )
  }

  /**
   * Topological rank-based auto-layout keeping media chain along main horizontal spine
   * and signal/procedural drivers cleanly positioned above their consumer nodes.
   */
  fun autoLayout(graph: NodeCompositorGraph): NodeCompositorGraph {
    if (graph.nodes.isEmpty()) return graph
    val nodeMap = graph.nodes.associateBy { it.id }
    val ranks = mutableMapOf<String, Int>()
    graph.nodes.forEach { ranks[it.id] = 0 }

    // Relax longest-path ranks (DAG)
    repeat(graph.nodes.size) {
      var changed = false
      for (conn in graph.connections) {
        val rFrom = ranks[conn.fromNodeId] ?: 0
        val rTo = ranks[conn.toNodeId] ?: 0
        if (rFrom + 1 > rTo) {
          ranks[conn.toNodeId] = rFrom + 1
          changed = true
        }
      }
      if (!changed) return@repeat
    }

    val mediaByRank = mutableMapOf<Int, MutableList<CompositorNode>>()
    val signalByRank = mutableMapOf<Int, MutableList<CompositorNode>>()

    for (node in graph.nodes) {
      val rank = ranks[node.id] ?: 0
      val isSignal = node.type.nodeCategory == NodeCategory.ANIMATION ||
        (node.type.nodeCategory == NodeCategory.PROCEDURAL && node.type != CompositorNodeType.PARTICLE_GENERATOR)
      if (isSignal) {
        signalByRank.getOrPut(rank) { mutableListOf() }.add(node)
      } else {
        mediaByRank.getOrPut(rank) { mutableListOf() }.add(node)
      }
    }

    val colWidth = 158f
    val rowHeight = 92f
    val positioned = mutableMapOf<String, CompositorNode>()

    mediaByRank.forEach { (rank, list) ->
      list.forEachIndexed { idx, node ->
        positioned[node.id] = node.copy(
          x = 24f + rank * colWidth,
          y = 112f + idx * rowHeight,
        )
      }
    }

    signalByRank.forEach { (rank, list) ->
      list.forEachIndexed { idx, node ->
        positioned[node.id] = node.copy(
          x = 24f + rank * colWidth,
          y = 16f + idx * 78f,
        )
      }
    }

    return graph.copy(nodes = graph.nodes.map { positioned[it.id] ?: it })
  }

  /**
   * Switches between Simple and Advanced mode without discarding custom nodes or connections.
   * When switching into SIMPLE on a minimal/default graph, syncs visible chain nodes from clip settings.
   */
  fun switchModePreservingWork(clip: TimelineClip, targetMode: NodeStudioMode): NodeCompositorGraph {
    val cur = clip.nodeGraph
    if (cur.mode == targetMode) return cur
    if (targetMode == NodeStudioMode.SIMPLE && cur.nodes.size <= 3 && cur.activePresetName == null) {
      return generateSimpleGraphFromClip(clip).copy(mode = NodeStudioMode.SIMPLE)
    }
    return cur.copy(mode = targetMode)
  }

  fun generateSimpleGraphFromClip(clip: TimelineClip): NodeCompositorGraph {
    val nodes = mutableListOf<CompositorNode>()
    val conns = mutableListOf<NodeConnection>()

    val input = CompositorNode(id = "simple_in", type = CompositorNodeType.FOOTAGE_INPUT, x = 24f, y = 110f)
    nodes += input
    var prevId = input.id
    var nextX = 180f

    if (clip.camera.preset.name != "NONE" || clip.camera.shakeIntensity > 0.01f || clip.camera.zoom != 1f) {
      val camNode = CompositorNode(
        id = "simple_cam",
        type = CompositorNodeType.CAMERA_MOVEMENT,
        label = clip.camera.preset.label,
        x = nextX,
        y = 110f,
        intensity = (clip.camera.shakeIntensity.coerceAtLeast(0.45f)).coerceIn(0f, 1f),
      )
      nodes += camNode
      conns += NodeConnection(fromNodeId = prevId, toNodeId = camNode.id)
      prevId = camNode.id
      nextX += 156f
    }

    if (clip.ripple.enabled) {
      val ripNode = CompositorNode(
        id = "simple_rip",
        type = CompositorNodeType.RIPPLE,
        label = clip.ripple.style.label,
        x = nextX,
        y = 110f,
        intensity = clip.ripple.strength,
      )
      nodes += ripNode
      conns += NodeConnection(fromNodeId = prevId, toNodeId = ripNode.id)
      prevId = ripNode.id
      nextX += 156f
    }

    val ccNode = CompositorNode(
      id = "simple_cc",
      type = CompositorNodeType.COLOR_CORRECTION,
      label = clip.color.presetName ?: "Colour Correction",
      x = nextX,
      y = 110f,
      intensity = (0.35f + kotlin.math.abs(clip.color.contrast - 1f)).coerceIn(0.2f, 1f),
    )
    nodes += ccNode
    conns += NodeConnection(fromNodeId = prevId, toNodeId = ccNode.id)
    prevId = ccNode.id
    nextX += 156f

    val outNode = CompositorNode(id = "simple_out", type = CompositorNodeType.OUTPUT, x = nextX, y = 110f)
    nodes += outNode
    conns += NodeConnection(fromNodeId = prevId, toNodeId = outNode.id)

    return NodeCompositorGraph(
      schemaVersion = 2,
      mode = NodeStudioMode.SIMPLE,
      activePresetName = clip.nodeGraph.activePresetName,
      nodes = nodes,
      connections = conns,
    )
  }

  /**
   * Walks reachable nodes ending at OUTPUT and emits unified ClipEffectItems
   * so node edits, preset graphs, and effect stack edits drive the exact same preview & export pipeline.
   */
  fun compileGraphToEffects(clip: TimelineClip): List<ClipEffectItem> {
    val graph = clip.nodeGraph
    val manualEffects = clip.effects.filter { it.sourceNodeId == null }
    val output = graph.nodes.firstOrNull { it.type == CompositorNodeType.OUTPUT } ?: return manualEffects

    val ordered = mutableListOf<CompositorNode>()
    val visited = mutableSetOf<String>()
    fun walkBack(nodeId: String) {
      if (!visited.add(nodeId)) return
      graph.connections.filter { it.toNodeId == nodeId }.forEach { conn ->
        walkBack(conn.fromNodeId)
      }
      graph.nodes.firstOrNull { it.id == nodeId }?.let { ordered += it }
    }
    walkBack(output.id)

    val nodeEffects = ordered.mapNotNull { node ->
      if (node.isBypassed) return@mapNotNull null
      when (node.type) {
        CompositorNodeType.GAUSSIAN_BLUR, CompositorNodeType.BLUR, CompositorNodeType.DIFFUSION ->
          fxItem(node, "cc_diffusion", FxCategory.COLOR_TEXTURE)
        CompositorNodeType.DIRECTIONAL_BLUR, CompositorNodeType.MOTION_BLUR ->
          fxItem(node, "vel_motion_blur", FxCategory.VELOCITY_MOTION)
        CompositorNodeType.SHARPEN, CompositorNodeType.DENOISE ->
          fxItem(node, "cc_sharpen", FxCategory.COLOR_TEXTURE)
        CompositorNodeType.GLOW, CompositorNodeType.DEEP_GLOW ->
          fxItem(node, "lit_deep_glow", FxCategory.LIGHTING_ENERGY, BlendMode.ADD)
        CompositorNodeType.LIGHT_RAYS ->
          fxItem(node, "lit_light_rays", FxCategory.LIGHTING_ENERGY, BlendMode.SCREEN)
        CompositorNodeType.WHITE_FLASH ->
          fxItem(node, "lit_white_flash", FxCategory.LIGHTING_ENERGY, BlendMode.ADD)
        CompositorNodeType.RGB_FLASH ->
          fxItem(node, "lit_energy_burst", FxCategory.LIGHTING_ENERGY, BlendMode.ADD)
        CompositorNodeType.RGB_SPLIT, CompositorNodeType.CHROMATIC_ABERRATION ->
          fxItem(node, "dst_rgb_split", FxCategory.DISTORTION_GLITCH)
        CompositorNodeType.RIPPLE, CompositorNodeType.WAVE_WARP ->
          fxItem(node, "dst_ripple", FxCategory.DISTORTION_GLITCH)
        CompositorNodeType.SHOCKWAVE, CompositorNodeType.DISPLACEMENT, CompositorNodeType.DISTORTION ->
          fxItem(node, "dst_shockwave", FxCategory.DISTORTION_GLITCH)
        CompositorNodeType.COLOR_CORRECTION, CompositorNodeType.GRADIENT_MAP ->
          fxItem(node, "cc_film_emulation", FxCategory.COLOR_TEXTURE)
        CompositorNodeType.FILM_GRAIN, CompositorNodeType.HALFTONE ->
          fxItem(node, "col_crt_scanlines", FxCategory.COLOR_TEXTURE)
        CompositorNodeType.ECHO_TRAILS ->
          fxItem(node, "vel_echo_trails", FxCategory.VELOCITY_MOTION)
        CompositorNodeType.MASK, CompositorNodeType.MATTE, CompositorNodeType.TRACK_MATTE, CompositorNodeType.VIGNETTE ->
          fxItem(node, "col_vignette", FxCategory.COLOR_TEXTURE)
        else -> null
      }
    }

    return manualEffects + nodeEffects
  }

  private fun fxItem(
    node: CompositorNode,
    fxId: String,
    cat: FxCategory,
    blendMode: BlendMode = BlendMode.NORMAL,
  ): ClipEffectItem = ClipEffectItem(
    id = "node_fx_${node.id}",
    fxId = fxId,
    name = "${node.label} (Node)",
    category = cat,
    intensity = node.intensity,
    blendMode = blendMode,
    sourceNodeId = node.id,
  )
}
