package com.example.vanta.core.model

import java.util.UUID

enum class NodeStudioMode(val label: String) {
  SIMPLE("Simple"),
  ADVANCED("Advanced"),
}

enum class NodeCategory(val label: String) {
  MOTION("Motion"),
  ANIMATION("Animation"),
  VISUAL_FX("Visual FX"),
  COMPOSITING("Compositing"),
  PROCEDURAL("Procedural"),
  ROUTING("Routing"),
}

enum class NodeSocketKind(val label: String) {
  MEDIA("Media"),
  SIGNAL("Signal"),
  ANY("Any"),
}

data class NodeSocketSpec(
  val id: String,
  val name: String,
  val kind: NodeSocketKind,
  val isInput: Boolean,
)

enum class CompositorNodeType(
  val label: String,
  val nodeCategory: NodeCategory,
  val category: String = nodeCategory.label,
) {
  // --- Compositing Nodes ---
  FOOTAGE_INPUT("Video Input", NodeCategory.COMPOSITING),
  IMAGE_INPUT("Image Input", NodeCategory.COMPOSITING),
  COLOR_INPUT("Colour Input", NodeCategory.COMPOSITING),
  TEXT_INPUT("Text Input", NodeCategory.COMPOSITING),
  COMPOSITION_INPUT("Nested Comp", NodeCategory.COMPOSITING),
  MERGE("Merge", NodeCategory.COMPOSITING),
  ALPHA_OVER("Alpha Over", NodeCategory.COMPOSITING),
  BLEND("Blend", NodeCategory.COMPOSITING),
  MASK("Mask", NodeCategory.COMPOSITING),
  TRACK_MATTE("Track Matte", NodeCategory.COMPOSITING),
  MATTE("Luma Matte", NodeCategory.COMPOSITING),
  TRANSFORM("Transform", NodeCategory.COMPOSITING),
  ADJUSTMENT_LAYER("Adjustment Layer", NodeCategory.COMPOSITING),
  LAYER_MERGE("Layer Merge", NodeCategory.COMPOSITING),
  OUTPUT("Composite Output", NodeCategory.COMPOSITING),

  // --- Motion Nodes ---
  POS_XYZ("Position X/Y/Z", NodeCategory.MOTION),
  ROT_XYZ("Rotation X/Y/Z", NodeCategory.MOTION),
  SCALE_NODE("Scale", NodeCategory.MOTION),
  ANCHOR_POINT("Anchor Point", NodeCategory.MOTION),
  OPACITY_NODE("Opacity", NodeCategory.MOTION),
  TRANSFORM_2D("2D Transform", NodeCategory.MOTION),
  TRANSFORM_3D("3D Transform", NodeCategory.MOTION),
  PERSPECTIVE_NODE("Perspective", NodeCategory.MOTION),
  MOTION_PATH("Motion Path", NodeCategory.MOTION),
  CAMERA_MOVEMENT("Camera Movement", NodeCategory.MOTION),
  CAMERA_SHAKE("Camera Shake", NodeCategory.MOTION),
  CAMERA_ORBIT("Camera Orbit", NodeCategory.MOTION),
  DOLLY_MOVEMENT("Dolly Movement", NodeCategory.MOTION),
  PARALLAX_NODE("Parallax", NodeCategory.MOTION),
  DEPTH_OF_FIELD("Depth of Field", NodeCategory.MOTION),

  // --- Animation Nodes ---
  KEYFRAME_INPUT("Keyframe Input", NodeCategory.ANIMATION),
  BEZIER_CURVE("Bézier Curves", NodeCategory.ANIMATION),
  LINEAR_INTERP("Linear Interp", NodeCategory.ANIMATION),
  EASE_IN("Ease In", NodeCategory.ANIMATION),
  EASE_OUT("Ease Out", NodeCategory.ANIMATION),
  SMOOTH_STEP("Smooth Step", NodeCategory.ANIMATION),
  BOUNCE_MOTION("Bounce", NodeCategory.ANIMATION),
  ELASTIC_MOTION("Elastic Motion", NodeCategory.ANIMATION),
  SPRING_MOTION("Spring Motion", NodeCategory.ANIMATION),
  LOOP_ANIM("Loop", NodeCategory.ANIMATION),
  PING_PONG("Ping Pong", NodeCategory.ANIMATION),
  TIME_REMAP("Time Remap", NodeCategory.ANIMATION),
  ANIM_DELAY("Anim Delay", NodeCategory.ANIMATION),
  OSCILLATOR("Oscillator", NodeCategory.ANIMATION),
  NOISE_GEN("Noise Gen", NodeCategory.ANIMATION),
  WAVE_GEN("Wave Gen", NodeCategory.ANIMATION),
  RANDOM_MOTION("Random Motion", NodeCategory.ANIMATION),

  // --- Visual Effect Nodes ---
  GLOW("Glow", NodeCategory.VISUAL_FX),
  DEEP_GLOW("Deep Glow", NodeCategory.VISUAL_FX),
  GAUSSIAN_BLUR("Gaussian Blur", NodeCategory.VISUAL_FX),
  BLUR("Blur", NodeCategory.VISUAL_FX),
  DIRECTIONAL_BLUR("Directional Blur", NodeCategory.VISUAL_FX),
  MOTION_BLUR("Motion Blur", NodeCategory.VISUAL_FX),
  SHARPEN("Sharpen", NodeCategory.VISUAL_FX),
  DENOISE("Denoise", NodeCategory.VISUAL_FX),
  RGB_SPLIT("RGB Split", NodeCategory.VISUAL_FX),
  CHROMATIC_ABERRATION("Chromatic Aberration", NodeCategory.VISUAL_FX),
  RIPPLE("Ripple", NodeCategory.VISUAL_FX),
  SHOCKWAVE("Shockwave", NodeCategory.VISUAL_FX),
  DISPLACEMENT("Displacement", NodeCategory.VISUAL_FX),
  WAVE_WARP("Wave Warp", NodeCategory.VISUAL_FX),
  DISTORTION("Distortion", NodeCategory.VISUAL_FX),
  FILM_GRAIN("Film Grain", NodeCategory.VISUAL_FX),
  VIGNETTE("Vignette", NodeCategory.VISUAL_FX),
  WHITE_FLASH("White Flash", NodeCategory.VISUAL_FX),
  RGB_FLASH("RGB Flash", NodeCategory.VISUAL_FX),
  LIGHT_RAYS("Light Rays", NodeCategory.VISUAL_FX),
  COLOR_CORRECTION("Colour Correction", NodeCategory.VISUAL_FX),
  GRADIENT_MAP("Gradient Mapping", NodeCategory.VISUAL_FX),
  DIFFUSION("Diffusion", NodeCategory.VISUAL_FX),
  ECHO_TRAILS("Echo Trails", NodeCategory.VISUAL_FX),
  HALFTONE("Halftone", NodeCategory.VISUAL_FX),

  // --- Procedural Animation Nodes ---
  AUDIO_REACTIVE("Audio Reactive", NodeCategory.PROCEDURAL),
  BEAT_DETECTION("Beat Detection", NodeCategory.PROCEDURAL),
  FREQUENCY_ANALYSIS("Freq Analysis", NodeCategory.PROCEDURAL),
  BASS_RESPONSE("Bass Response", NodeCategory.PROCEDURAL),
  PARTICLE_GENERATOR("Particles", NodeCategory.PROCEDURAL),
  MOTION_TRACKER("Motion Tracker", NodeCategory.PROCEDURAL),
  EXPRESSION_INPUT("Expression", NodeCategory.PROCEDURAL),
  MOTION_LINK("Motion Link", NodeCategory.PROCEDURAL),
  AUTO_CAMERA("Auto Camera", NodeCategory.PROCEDURAL),
  MOVEMENT_SYNC("Movement Sync", NodeCategory.PROCEDURAL),

  // --- Routing & Groups ---
  REROUTE("Reroute", NodeCategory.ROUTING),
  GROUP_CONTAINER("Node Group", NodeCategory.ROUTING),
  ;

  fun inputSockets(): List<NodeSocketSpec> = when (this) {
    FOOTAGE_INPUT, IMAGE_INPUT, COLOR_INPUT, TEXT_INPUT, COMPOSITION_INPUT -> emptyList()
    OUTPUT -> listOf(
      NodeSocketSpec("media_in", "Composite", NodeSocketKind.MEDIA, true),
      NodeSocketSpec("mod_in", "Mod", NodeSocketKind.SIGNAL, true),
    )
    MERGE, ALPHA_OVER, BLEND, LAYER_MERGE, TRACK_MATTE, MATTE -> listOf(
      NodeSocketSpec("media_in", "Bg", NodeSocketKind.MEDIA, true),
      NodeSocketSpec("fg_in", "Fg/Matte", NodeSocketKind.MEDIA, true),
      NodeSocketSpec("mod_in", "Mix", NodeSocketKind.SIGNAL, true),
    )
    REROUTE -> listOf(
      NodeSocketSpec("any_in", "In", NodeSocketKind.ANY, true),
    )
    else -> when (nodeCategory) {
      NodeCategory.ANIMATION -> listOf(
        NodeSocketSpec("sig_in", "Driver", NodeSocketKind.SIGNAL, true),
      )
      NodeCategory.PROCEDURAL -> if (this == PARTICLE_GENERATOR) {
        listOf(
          NodeSocketSpec("media_in", "Media", NodeSocketKind.MEDIA, true),
          NodeSocketSpec("mod_in", "Trigger", NodeSocketKind.SIGNAL, true),
        )
      } else {
        listOf(NodeSocketSpec("sig_in", "Sync", NodeSocketKind.SIGNAL, true))
      }
      else -> listOf(
        NodeSocketSpec("media_in", "Media", NodeSocketKind.MEDIA, true),
        NodeSocketSpec("mod_in", "Anim", NodeSocketKind.SIGNAL, true),
      )
    }
  }

  fun outputSockets(): List<NodeSocketSpec> = when (this) {
    OUTPUT -> emptyList()
    REROUTE -> listOf(
      NodeSocketSpec("any_out", "Out", NodeSocketKind.ANY, false),
    )
    else -> when (nodeCategory) {
      NodeCategory.ANIMATION -> listOf(
        NodeSocketSpec("sig_out", "Signal", NodeSocketKind.SIGNAL, false),
      )
      NodeCategory.PROCEDURAL -> if (this == PARTICLE_GENERATOR) {
        listOf(
          NodeSocketSpec("media_out", "Media", NodeSocketKind.MEDIA, false),
          NodeSocketSpec("sig_out", "Signal", NodeSocketKind.SIGNAL, false),
        )
      } else {
        listOf(NodeSocketSpec("sig_out", "Signal", NodeSocketKind.SIGNAL, false))
      }
      else -> listOf(
        NodeSocketSpec("media_out", "Media", NodeSocketKind.MEDIA, false),
      )
    }
  }
}

data class NodeParamKeyframe(
  val id: String = UUID.randomUUID().toString(),
  val paramKey: String,
  val normalizedTime: Float, // 0f .. 1f across clip
  val value: Float,
  val interpolation: InterpolationMode = InterpolationMode.EASE_IN_OUT,
)

data class CompositorNode(
  val id: String = UUID.randomUUID().toString(),
  val type: CompositorNodeType,
  val label: String = type.label,
  val x: Float,
  val y: Float,
  val intensity: Float = 0.6f,
  val secondaryValue: Float = 0.5f,
  val params: Map<String, Float> = emptyMap(),
  val textValue: String = "",
  val targetParam: String = "intensity",
  val isBypassed: Boolean = false,
  val groupId: String? = null,
  val keyframes: List<NodeParamKeyframe> = emptyList(),
)

data class NodeConnection(
  val id: String = UUID.randomUUID().toString(),
  val fromNodeId: String,
  val toNodeId: String,
  val fromSocketId: String = "media_out",
  val toSocketId: String = "media_in",
)

data class NodeGroupDefinition(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val nodeIds: List<String> = emptyList(),
  val isCollapsed: Boolean = false,
)

data class NodeCompositorGraph(
  val schemaVersion: Int = 2,
  val mode: NodeStudioMode = NodeStudioMode.SIMPLE,
  val activePresetName: String? = null,
  val nodes: List<CompositorNode> = defaultGraphNodes(),
  val connections: List<NodeConnection> = defaultGraphConnections(),
  val groups: List<NodeGroupDefinition> = emptyList(),
) {
  companion object {
    fun defaultGraphNodes(): List<CompositorNode> = listOf(
      CompositorNode(id = "node_in", type = CompositorNodeType.FOOTAGE_INPUT, x = 24f, y = 90f),
      CompositorNode(id = "node_cc", type = CompositorNodeType.COLOR_CORRECTION, x = 195f, y = 90f, intensity = 0.35f),
      CompositorNode(id = "node_out", type = CompositorNodeType.OUTPUT, x = 368f, y = 90f),
    )

    fun defaultGraphConnections(): List<NodeConnection> = listOf(
      NodeConnection(
        id = "conn_1",
        fromNodeId = "node_in",
        toNodeId = "node_cc",
        fromSocketId = "media_out",
        toSocketId = "media_in",
      ),
      NodeConnection(
        id = "conn_2",
        fromNodeId = "node_cc",
        toNodeId = "node_out",
        fromSocketId = "media_out",
        toSocketId = "media_in",
      ),
    )
  }
}

data class NodeGraphPreset(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val description: String,
  val category: String,
  val isBuiltIn: Boolean = false,
  val graph: NodeCompositorGraph,
)
