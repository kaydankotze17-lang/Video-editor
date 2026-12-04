package com.example.vanta

import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.NodeCompositorGraph
import com.example.vanta.core.model.NodeParamKeyframe
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.nodes.NodePresetRepository
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.nodes.NodeMotionEvaluator
import com.example.vanta.engine.timeline.TimelineEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NodeMotionEngineTest {

  private fun sampleAsset(): MediaAsset = MediaAsset(
    displayName = "sakura_amv.mp4",
    uriString = "content://video/sample",
    mimeType = "video/mp4",
    type = MediaType.VIDEO,
    durationTicks = Timebase.secondsToTicks(4.0),
    frameRate = RationalRate.FPS_60,
  )

  @Test
  fun `all 12 built-in node presets compile and evaluate without cycles`() {
    val presets = NodePresetRepository.builtInPresets
    assertEquals(12, presets.size)

    val expectedNames = setOf(
      "Smooth Anime Zoom",
      "Impact Camera",
      "Velocity Shake",
      "RGB Impact",
      "Cinematic Orbit",
      "Anime Aura",
      "Energy Burst",
      "Shockwave Impact",
      "Afterimage",
      "Phonk Camera",
      "Smooth Parallax",
      "Reality Distortion",
    )
    assertEquals(expectedNames, presets.map { it.name }.toSet())

    val asset = sampleAsset()
    val (_, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew("Node Presets").copy(mediaPool = listOf(asset)),
      asset,
    )
    val baseClip = clip!!

    presets.forEach { preset ->
      assertTrue("${preset.name} should have >= 4 nodes", preset.graph.nodes.size >= 4)
      val styledClip = baseClip.copy(nodeGraph = preset.graph)
      val early = NodeMotionEvaluator.evaluate(
        graph = styledClip.nodeGraph,
        normT = 0.08f,
        waveformPeaks = listOf(0.8f, 0.9f, 0.7f, 0.85f),
        markers = listOf(TimelineMarker(tick = Timebase.secondsToTicks(0.1), label = "Beat")),
        clipStartTicks = styledClip.timelineStartTicks,
        clipDurationTicks = styledClip.timelineDurationTicks,
      )
      val mid = NodeMotionEvaluator.evaluate(
        graph = styledClip.nodeGraph,
        normT = 0.5f,
        waveformPeaks = listOf(0.4f, 0.6f, 0.5f, 0.4f),
        markers = listOf(TimelineMarker(tick = Timebase.secondsToTicks(2.0), label = "Beat")),
        clipStartTicks = styledClip.timelineStartTicks,
        clipDurationTicks = styledClip.timelineDurationTicks,
      )
      assertTrue("${preset.name} should populate nodeSignalLevels", early.nodeSignalLevels.isNotEmpty())
      assertTrue("${preset.name} mid signal levels should exist", mid.nodeSignalLevels.isNotEmpty())
      assertFalse("${preset.name} scaleX must be finite", early.scaleX.isNaN())
    }
  }

  @Test
  fun `connection validation rejects cycles and incompatible socket types`() {
    val g0 = NodeCompositorGraph()
    val g1 = NodeCompositorEngine.addNode(g0, CompositorNodeType.DEEP_GLOW)
    val g2 = NodeCompositorEngine.addNode(g1, CompositorNodeType.AUDIO_REACTIVE)
    val g3 = NodeCompositorEngine.addNode(g2, CompositorNodeType.REROUTE)

    val glow = g3.nodes.first { it.type == CompositorNodeType.DEEP_GLOW }
    val audio = g3.nodes.first { it.type == CompositorNodeType.AUDIO_REACTIVE }
    val reroute = g3.nodes.first { it.type == CompositorNodeType.REROUTE }
    val cc = g3.nodes.first { it.type == CompositorNodeType.COLOR_CORRECTION }
    val out = g3.nodes.first { it.type == CompositorNodeType.OUTPUT }

    // Direct self-loop rejected
    val selfCheck = NodeCompositorEngine.validateConnection(g3, glow.id, "media_out", glow.id, "media_in")
    assertFalse(selfCheck.isValid)

    // Back-edge creating cycle (out -> glow or glow -> cc) rejected
    val cycleCheck = NodeCompositorEngine.validateConnection(g3, glow.id, "media_out", cc.id, "media_in")
    assertFalse(cycleCheck.isValid)
    assertTrue(cycleCheck.reason?.contains("Cycle", ignoreCase = true) == true)

    // Incompatible socket kinds rejected: Media out -> Signal mod_in
    val mismatchCheck = NodeCompositorEngine.validateConnection(g3, cc.id, "media_out", glow.id, "mod_in")
    assertFalse(mismatchCheck.isValid)

    // Incompatible socket kinds rejected: Signal out -> Media in
    val revMismatch = NodeCompositorEngine.validateConnection(g3, audio.id, "sig_out", glow.id, "media_in")
    assertFalse(revMismatch.isValid)

    // Reroute accepts ANY socket kind safely
    val rerouteIn = NodeCompositorEngine.validateConnection(g3, audio.id, "sig_out", reroute.id, "any_in")
    assertTrue(rerouteIn.isValid)
    assertFalse(out.type.outputSockets().isNotEmpty())
  }

  @Test
  fun `animation curve nodes and keyframes modulate downstream motion and fx`() {
    val asset = sampleAsset()
    val (_, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    var graph = clip!!.nodeGraph
    graph = NodeCompositorEngine.addNode(graph, CompositorNodeType.SCALE_NODE)
    val scaleNode = graph.nodes.first { it.type == CompositorNodeType.SCALE_NODE }
    graph = NodeCompositorEngine.addNode(graph, CompositorNodeType.ELASTIC_MOTION, attachTargetNodeId = scaleNode.id)
    val animNode = graph.nodes.first { it.type == CompositorNodeType.ELASTIC_MOTION }

    // Set targetParam = "scale" and add keyframes on glow intensity
    graph = graph.copy(
      nodes = graph.nodes.map { n ->
        if (n.id == animNode.id) {
          n.copy(
            intensity = 1.0f,
            targetParam = "scale",
            keyframes = listOf(
              NodeParamKeyframe(paramKey = "intensity", normalizedTime = 0.0f, value = 0.2f),
              NodeParamKeyframe(paramKey = "intensity", normalizedTime = 1.0f, value = 1.0f),
            ),
          )
        } else {
          n
        }
      },
    )

    val evalStart = NodeMotionEvaluator.evaluate(graph = graph, normT = 0.05f)
    val evalMid = NodeMotionEvaluator.evaluate(graph = graph, normT = 0.50f)

    assertTrue(evalStart.scaleX > 1.0f || evalMid.scaleX > 1.0f)
    assertNotEquals(evalStart.nodeSignalLevels[animNode.id], evalMid.nodeSignalLevels[animNode.id])
  }

  @Test
  fun `procedural audio reactive, beat detection, and math expression parser evaluate cleanly`() {
    val exprMid = NodeMotionEvaluator.evaluateExpression(
      expr = "(1 + sin(t * pi)) * 0.25 + bass * 0.5",
      t = 0.5f,
      audio = 0.6f,
      bass = 0.8f,
      beat = 0.0f,
    )
    // At t=0.5: (1 + sin(pi/2)) * 0.25 + 0.8*0.5 = (2)*0.25 + 0.4 = 0.9
    assertEquals(0.9f, exprMid, 0.02f)

    val asset = sampleAsset()
    val (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    var graph = clip!!.nodeGraph
    graph = NodeCompositorEngine.addNode(graph, CompositorNodeType.DEEP_GLOW)
    val glow = graph.nodes.first { it.type == CompositorNodeType.DEEP_GLOW }
    graph = NodeCompositorEngine.addNode(graph, CompositorNodeType.BASS_RESPONSE, attachTargetNodeId = glow.id)
    graph = NodeCompositorEngine.addNode(graph, CompositorNodeType.TEXT_INPUT)
    val textNode = graph.nodes.first { it.type == CompositorNodeType.TEXT_INPUT }
    graph = graph.copy(
      nodes = graph.nodes.map {
        if (it.id == textNode.id) it.copy(textValue = "VANTA STUDIO") else it
      },
    )
    val textOut = graph.nodes.first { it.type == CompositorNodeType.OUTPUT }
    val (connectedGraph, res) = NodeCompositorEngine.connectNodes(
      graph,
      fromId = textNode.id,
      toId = textOut.id,
      fromSocketId = "media_out",
      toSocketId = "media_in",
    )
    assertTrue(res.isValid)

    val updatedProj = TimelineEngine.updateClip(proj, clip.id) { it.copy(nodeGraph = connectedGraph) }
      .updateActiveSequence {
        it.copy(markers = listOf(TimelineMarker(tick = Timebase.secondsToTicks(1.0), label = "Drop")))
      }

    val evaluated = TimelineEngine.evaluateActiveVisualClip(updatedProj, Timebase.secondsToTicks(1.0))
    assertNotNull(evaluated)
    assertEquals("VANTA STUDIO", evaluated!!.nodeFrame.overlayText)
  }

  @Test
  fun `duplicate, copy-paste, grouping, auto-layout, and mode toggle preserve work`() {
    val g0 = NodeCompositorGraph()
    val g1 = NodeCompositorEngine.addNode(g0, CompositorNodeType.SHOCKWAVE)
    val g2 = NodeCompositorEngine.addNode(g1, CompositorNodeType.MOTION_BLUR)
    val shock = g2.nodes.first { it.type == CompositorNodeType.SHOCKWAVE }
    val blur = g2.nodes.first { it.type == CompositorNodeType.MOTION_BLUR }

    // Group 2 nodes
    val grouped = NodeCompositorEngine.groupSelectedNodes(g2, setOf(shock.id, blur.id), "Impact FX")
    assertEquals(1, grouped.groups.size)
    assertEquals("Impact FX", grouped.groups.first().name)

    // Duplicate + Paste
    val (duped, dupIds) = NodeCompositorEngine.duplicateNodes(grouped, setOf(shock.id))
    assertEquals(1, dupIds.size)
    assertEquals(grouped.nodes.size + 1, duped.nodes.size)

    val (pasted, pastedIds) = NodeCompositorEngine.pasteNodes(duped, listOf(blur), emptyList())
    assertEquals(1, pastedIds.size)
    assertEquals(duped.nodes.size + 1, pasted.nodes.size)

    // Topological auto-layout updates coordinates
    val laidOut = NodeCompositorEngine.autoLayout(pasted)
    val inNode = laidOut.nodes.first { it.type == CompositorNodeType.FOOTAGE_INPUT }
    val outNode = laidOut.nodes.first { it.type == CompositorNodeType.OUTPUT }
    assertTrue(outNode.x > inNode.x)

    // Ungroup works cleanly
    val ungrouped = NodeCompositorEngine.ungroup(laidOut, grouped.groups.first().id)
    assertTrue(ungrouped.groups.isEmpty())

    // Mode toggle preserves custom nodes
    val clip = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(sampleAsset())),
      sampleAsset(),
    ).second!!.copy(nodeGraph = ungrouped.copy(mode = NodeStudioMode.ADVANCED))

    val toggledSimple = NodeCompositorEngine.switchModePreservingWork(clip, NodeStudioMode.SIMPLE)
    assertEquals(NodeStudioMode.SIMPLE, toggledSimple.mode)
    assertEquals(ungrouped.nodes.size, toggledSimple.nodes.size)
  }
}
