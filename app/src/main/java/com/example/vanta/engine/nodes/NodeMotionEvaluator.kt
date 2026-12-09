package com.example.vanta.engine.nodes

import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.NodeCategory
import com.example.vanta.core.model.NodeCompositorGraph
import com.example.vanta.core.model.NodeConnection
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class EvaluatedNodeFrame(
  val translateX: Float = 0f,
  val translateY: Float = 0f,
  val translateZ: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val anchorX: Float = 0.5f,
  val anchorY: Float = 0.5f,
  val pitchXDeg: Float = 0f,
  val yawYDeg: Float = 0f,
  val rollZDeg: Float = 0f,
  val perspectiveScale: Float = 1f,
  val opacity: Float = 1f,
  val dofBlur: Float = 0f,
  val blurAmount: Float = 0f,
  val directionalBlur: Float = 0f,
  val motionBlur: Float = 0f,
  val sharpenAmount: Float = 0f,
  val denoiseAmount: Float = 0f,
  val glowAmount: Float = 0f,
  val deepGlowAmount: Float = 0f,
  val rgbSplit: Float = 0f,
  val chromaticAberration: Float = 0f,
  val rippleAmount: Float = 0f,
  val shockwaveAmount: Float = 0f,
  val displacementAmount: Float = 0f,
  val waveWarpAmount: Float = 0f,
  val distortionAmount: Float = 0f,
  val filmGrain: Float = 0f,
  val vignette: Float = 0f,
  val whiteFlash: Float = 0f,
  val rgbFlash: Float = 0f,
  val lightRays: Float = 0f,
  val exposureDelta: Float = 0f,
  val contrastMult: Float = 1f,
  val saturationMult: Float = 1f,
  val gradientMapAmount: Float = 0f,
  val diffusionAmount: Float = 0f,
  val echoTrailsAmount: Float = 0f,
  val halftoneAmount: Float = 0f,
  val maskAmount: Float = 0f,
  val matteAmount: Float = 0f,
  val particleIntensity: Float = 0f,
  val particleSpread: Float = 0.5f,
  val overlayText: String? = null,
  val overlayColorStrength: Float = 0f,
  val audioEnvelope: Float = 0f,
  val beatPulse: Float = 0f,
  val nodeSignalLevels: Map<String, Float> = emptyMap(),
)

/**
 * Deterministic, low-memory Node Motion & Visual FX evaluator with bounded LRU frame cache.
 * Supports Animation curves, Audio-Reactive / Procedural drivers, Expression evaluation,
 * 2D/3D Motion transforms, and 23 Visual FX / Compositing nodes.
 */
object NodeMotionEvaluator {

  private const val MAX_CACHE_ENTRIES = 128
  private val frameCache = object : LinkedHashMap<Long, EvaluatedNodeFrame>(160, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, EvaluatedNodeFrame>?): Boolean {
      return size > MAX_CACHE_ENTRIES
    }
  }

  fun clearCache() {
    synchronized(frameCache) { frameCache.clear() }
  }

  fun evaluateCached(
    clip: TimelineClip,
    normT: Float,
    waveformPeaks: List<Float> = emptyList(),
    markers: List<TimelineMarker> = emptyList(),
    previewScale: Float = 1f,
  ): EvaluatedNodeFrame {
    val clampedT = normT.coerceIn(0f, 1f)
    val bucketT = (clampedT * 240f).toInt()
    val wfHash = waveformPeaks.size * 31 + (waveformPeaks.firstOrNull()?.times(100f)?.toInt() ?: 0)
    val key = (clip.id.hashCode().toLong() shl 32) xor
      (clip.nodeGraph.hashCode().toLong() * 31L) xor
      (bucketT.toLong() shl 10) xor
      wfHash.toLong() xor
      ((previewScale * 100f).toLong())

    synchronized(frameCache) {
      frameCache[key]?.let { return it }
    }
    val evaluated = evaluate(clip.nodeGraph, clampedT, waveformPeaks, markers, clip.timelineStartTicks, clip.timelineDurationTicks, previewScale)
    synchronized(frameCache) {
      frameCache[key] = evaluated
    }
    return evaluated
  }

  fun evaluate(
    graph: NodeCompositorGraph,
    normT: Float,
    waveformPeaks: List<Float> = emptyList(),
    markers: List<TimelineMarker> = emptyList(),
    clipStartTicks: Long = 0L,
    clipDurationTicks: Long = 1L,
    previewScale: Float = 1f,
  ): EvaluatedNodeFrame {
    val t = normT.coerceIn(0f, 1f)
    val nodeMap = graph.nodes.associateBy { it.id }
    val output = graph.nodes.firstOrNull { it.type == CompositorNodeType.OUTPUT }

    // Topological order reachable from OUTPUT (plus standalone signal generators feeding active nodes)
    val ordered = mutableListOf<CompositorNode>()
    val visited = mutableSetOf<String>()
    fun walk(nodeId: String) {
      if (!visited.add(nodeId)) return
      graph.connections.filter { it.toNodeId == nodeId }.forEach { conn ->
        walk(conn.fromNodeId)
      }
      nodeMap[nodeId]?.let { ordered += it }
    }
    if (output != null) {
      walk(output.id)
    } else {
      ordered.addAll(graph.nodes)
    }

    val audioEnv = sampleAudioEnvelope(waveformPeaks, t)
    val bassEnv = sampleBassEnvelope(waveformPeaks, t)
    val freqFlux = sampleFrequencyFlux(waveformPeaks, t)
    val beatPulse = sampleBeatPulse(waveformPeaks, markers, clipStartTicks, clipDurationTicks, t)

    val signalOutByNode = mutableMapOf<String, Float>()
    val nodePreviewLevels = mutableMapOf<String, Float>()

    var tx = 0f
    var ty = 0f
    var tz = 0f
    var sx = 1f
    var sy = 1f
    var anchorX = 0.5f
    var anchorY = 0.5f
    var pitchX = 0f
    var yawY = 0f
    var rollZ = 0f
    var persp = 1f
    var opacity = 1f
    var dofBlur = 0f
    var blur = 0f
    var dirBlur = 0f
    var motionBlur = 0f
    var sharpen = 0f
    var denoise = 0f
    var glow = 0f
    var deepGlow = 0f
    var rgbSplit = 0f
    var chromAb = 0f
    var ripple = 0f
    var shockwave = 0f
    var disp = 0f
    var waveWarp = 0f
    var distort = 0f
    var grain = 0f
    var vignette = 0f
    var whiteFlash = 0f
    var rgbFlash = 0f
    var lightRays = 0f
    var expDelta = 0f
    var contrastMult = 1f
    var satMult = 1f
    var gradMap = 0f
    var diffusion = 0f
    var echoTrails = 0f
    var halftone = 0f
    var mask = 0f
    var matte = 0f
    var particles = 0f
    var particleSpread = 0.5f
    var overlayText: String? = null
    var overlayColorStrength = 0f

    val qualityMul = previewScale.coerceIn(0.25f, 1f)

    for (node in ordered) {
      if (node.isBypassed) {
        signalOutByNode[node.id] = 0f
        nodePreviewLevels[node.id] = 0f
        continue
      }

      val incomingConns = graph.connections.filter { it.toNodeId == node.id }
      val signalConns = incomingConns.filter { conn ->
        val src = nodeMap[conn.fromNodeId]
        conn.toSocketId == "mod_in" || conn.toSocketId == "sig_in" ||
          src?.type?.nodeCategory == NodeCategory.ANIMATION ||
          src?.type?.nodeCategory == NodeCategory.PROCEDURAL
      }
      val driverSignals = signalConns.mapNotNull { conn ->
        val srcNode = nodeMap[conn.fromNodeId] ?: return@mapNotNull null
        val v = signalOutByNode[conn.fromNodeId] ?: 0f
        srcNode to v
      }
      val primaryDriver = if (driverSignals.isEmpty()) null else driverSignals.map { it.second }.average().toFloat()

      fun modulatedIntensity(): Float {
        val base = evalNodeKeyframedParam(node, "intensity", node.intensity, t)
        val targeted = driverSignals.firstOrNull { it.first.targetParam == "intensity" }?.second ?: primaryDriver
        return if (targeted != null) (base * (0.4f + targeted * 1.2f)).coerceIn(0f, 1.5f) else base
      }

      fun param(key: String, defaultVal: Float): Float {
        val base = evalNodeKeyframedParam(node, key, node.params[key] ?: defaultVal, t)
        val matched = driverSignals.firstOrNull { it.first.targetParam == key }?.second
        return if (matched != null) base + matched * node.intensity else base
      }

      val signalDriverT = primaryDriver ?: t

      when (node.type) {
        // --- Animation Nodes ---
        CompositorNodeType.KEYFRAME_INPUT -> {
          val v = if (node.keyframes.isNotEmpty()) {
            evalNodeKeyframedParam(node, node.keyframes.first().paramKey, node.intensity, t)
          } else {
            smoothStep(t) * node.intensity
          }
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.BEZIER_CURVE -> {
          val p1 = node.params["p1"] ?: 0.2f
          val p2 = node.params["p2"] ?: 0.85f
          val v = cubicBezier1D(signalDriverT, p1.coerceIn(0f, 1f), p2.coerceIn(0f, 1f)) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.LINEAR_INTERP -> {
          val v = signalDriverT * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.EASE_IN -> {
          val v = signalDriverT.pow(2.4f) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.EASE_OUT -> {
          val v = (1f - (1f - signalDriverT).pow(2.4f)) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.SMOOTH_STEP -> {
          val v = smoothStep(signalDriverT) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.BOUNCE_MOTION -> {
          val v = bounceEaseOut(signalDriverT) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.ELASTIC_MOTION -> {
          val v = elasticEaseOut(signalDriverT) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.SPRING_MOTION -> {
          val stiffness = (node.params["stiffness"] ?: 14f).coerceIn(4f, 36f)
          val damping = (node.params["damping"] ?: 4.5f).coerceIn(1f, 14f)
          val v = (1f - exp(-damping * signalDriverT) * cos(stiffness * signalDriverT)) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v.coerceIn(0f, 1.2f)
        }
        CompositorNodeType.LOOP_ANIM -> {
          val cycles = (node.secondaryValue * 6f + 1f).coerceIn(1f, 12f)
          val v = ((signalDriverT * cycles) % 1f) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.PING_PONG -> {
          val cycles = (node.secondaryValue * 6f + 1f).coerceIn(1f, 12f)
          val p = (signalDriverT * cycles) % 2f
          val v = (1f - abs(p - 1f)) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.TIME_REMAP -> {
          val warp = (node.secondaryValue * 2f + 0.5f).coerceIn(0.25f, 3f)
          val v = signalDriverT.pow(warp) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.ANIM_DELAY -> {
          val delay = (node.secondaryValue * 0.65f).coerceIn(0f, 0.8f)
          val v = ((signalDriverT - delay) / (1f - delay).coerceAtLeast(0.05f)).coerceIn(0f, 1f) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.OSCILLATOR -> {
          val freq = (node.secondaryValue * 10f + 1f).coerceIn(0.5f, 24f)
          val v = (0.5f + 0.5f * sin(2f * PI.toFloat() * freq * signalDriverT)) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.NOISE_GEN -> {
          val freq = (node.secondaryValue * 14f + 2f)
          val v = valueNoise1D(signalDriverT * freq, node.id.hashCode()) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.WAVE_GEN -> {
          val freq = (node.secondaryValue * 8f + 1f)
          val v = abs(sin(PI.toFloat() * freq * signalDriverT)) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.RANDOM_MOTION -> {
          val step = (signalDriverT * (node.secondaryValue * 20f + 4f)).toInt()
          val v = hashToUnitFloat(node.id.hashCode() * 397 + step) * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }

        // --- Procedural & Audio-Reactive Nodes ---
        CompositorNodeType.AUDIO_REACTIVE -> {
          val sens = 0.6f + node.secondaryValue * 1.4f
          val v = (audioEnv * sens * node.intensity).coerceIn(0f, 1.5f)
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.BEAT_DETECTION -> {
          val v = (beatPulse * node.intensity * (0.7f + node.secondaryValue)).coerceIn(0f, 1.5f)
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.FREQUENCY_ANALYSIS -> {
          val v = (freqFlux * node.intensity * (0.7f + node.secondaryValue)).coerceIn(0f, 1.5f)
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.BASS_RESPONSE -> {
          val threshold = node.secondaryValue * 0.4f
          val v = ((bassEnv - threshold).coerceAtLeast(0f) * 1.5f * node.intensity).coerceIn(0f, 1.5f)
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.PARTICLE_GENERATOR -> {
          val mod = modulatedIntensity()
          particles = max(particles, mod * qualityMul)
          particleSpread = node.secondaryValue.coerceIn(0.1f, 1f)
          signalOutByNode[node.id] = mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.MOTION_TRACKER -> {
          val trackCurve = valueNoise1D(t * 4f, node.id.hashCode()) * 0.6f + audioEnv * 0.4f
          val v = trackCurve * node.intensity
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.EXPRESSION_INPUT -> {
          val expr = node.textValue.ifBlank { "sin(t*6.283)*0.5+0.5" }
          val raw = evaluateExpression(expr, t, audioEnv, bassEnv, beatPulse)
          val v = (raw * node.intensity).coerceIn(-2f, 2f)
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = abs(v).coerceIn(0f, 1f)
        }
        CompositorNodeType.MOTION_LINK, CompositorNodeType.MOVEMENT_SYNC -> {
          val v = ((primaryDriver ?: audioEnv) * node.intensity).coerceIn(0f, 1.5f)
          signalOutByNode[node.id] = v
          nodePreviewLevels[node.id] = v
        }
        CompositorNodeType.AUTO_CAMERA -> {
          val pulse = beatPulse * 0.5f + smoothStep(t) * 0.5f
          val mod = modulatedIntensity()
          sx *= (1f + pulse * 0.22f * mod)
          sy *= (1f + pulse * 0.22f * mod)
          rollZ += sin(t * 2f * PI.toFloat()) * 2.5f * mod
          signalOutByNode[node.id] = pulse * mod
          nodePreviewLevels[node.id] = mod
        }

        // --- Motion Nodes ---
        CompositorNodeType.POS_XYZ -> {
          val mod = modulatedIntensity()
          tx += param("posX", (node.secondaryValue - 0.5f) * 160f) * mod
          ty += param("posY", 0f) * mod
          tz += param("posZ", 0f) * mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.ROT_XYZ -> {
          val mod = modulatedIntensity()
          pitchX += param("rotX", 0f) * mod
          yawY += param("rotY", 0f) * mod
          rollZ += param("rotZ", (node.secondaryValue - 0.5f) * 40f) * mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.SCALE_NODE -> {
          val mod = modulatedIntensity()
          val sc = param("scale", 1f + mod * 0.35f).coerceIn(0.2f, 3.5f)
          sx *= sc
          sy *= sc
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.ANCHOR_POINT -> {
          anchorX = param("anchorX", 0.5f).coerceIn(0f, 1f)
          anchorY = param("anchorY", 0.5f).coerceIn(0f, 1f)
          nodePreviewLevels[node.id] = node.intensity
        }
        CompositorNodeType.OPACITY_NODE -> {
          val mod = modulatedIntensity()
          opacity = (opacity * (1f - mod * (1f - node.secondaryValue))).coerceIn(0f, 1f)
          nodePreviewLevels[node.id] = opacity
        }
        CompositorNodeType.TRANSFORM, CompositorNodeType.TRANSFORM_2D -> {
          val mod = modulatedIntensity()
          tx += param("posX", 0f) * mod
          ty += param("posY", 0f) * mod
          val sc = (1f + (node.secondaryValue - 0.5f) * 0.6f * mod).coerceIn(0.3f, 3.0f)
          sx *= sc
          sy *= sc
          rollZ += param("rotZ", 0f) * mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.TRANSFORM_3D -> {
          val mod = modulatedIntensity()
          pitchX += (node.secondaryValue - 0.5f) * 28f * mod + param("rotX", 0f)
          yawY += param("rotY", 12f * mod * sin(t * PI.toFloat()))
          tz += param("posZ", mod * 0.25f)
          sx *= (1f + tz * 0.35f).coerceIn(0.4f, 2.8f)
          sy *= (1f + tz * 0.35f).coerceIn(0.4f, 2.8f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.PERSPECTIVE_NODE -> {
          val mod = modulatedIntensity()
          persp = (1f + mod * 0.5f).coerceIn(0.4f, 2.5f)
          pitchX += (node.secondaryValue - 0.5f) * 24f * mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.MOTION_PATH -> {
          val mod = modulatedIntensity()
          val arc = sin(t * PI.toFloat()) * 42f * mod
          tx += (t - 0.5f) * 90f * mod
          ty -= arc * (0.5f + node.secondaryValue)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.CAMERA_MOVEMENT -> {
          val mod = modulatedIntensity()
          val curve = smoothStep(t)
          sx *= (1f + curve * 0.32f * mod)
          sy *= (1f + curve * 0.32f * mod)
          tx += sin(t * 2f * PI.toFloat()) * 16f * node.secondaryValue * mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.CAMERA_SHAKE -> {
          val mod = modulatedIntensity()
          val freq = (node.secondaryValue * 22f + 6f)
          val amp = mod * 24f
          tx += sin(t * freq * 2f * PI.toFloat()) * amp
          ty += cos(t * freq * 1.7f * 2f * PI.toFloat()) * amp * 0.85f
          rollZ += sin(t * freq * 1.3f * 2f * PI.toFloat()) * mod * 2.8f
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.CAMERA_ORBIT -> {
          val mod = modulatedIntensity()
          val angle = (t - 0.5f) * 32f * mod
          yawY += angle
          tx += sin(t * PI.toFloat()) * 22f * node.secondaryValue * mod
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DOLLY_MOVEMENT -> {
          val mod = modulatedIntensity()
          val dolly = (1f + smoothStep(t) * (0.15f + node.secondaryValue * 0.45f) * mod)
          sx *= dolly
          sy *= dolly
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.PARALLAX_NODE -> {
          val mod = modulatedIntensity()
          val shift = (smoothStep(t) - 0.5f) * 48f * mod
          tx += shift
          yawY += (t - 0.5f) * 14f * mod
          sx *= (1f + 0.14f * mod)
          sy *= (1f + 0.14f * mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DEPTH_OF_FIELD -> {
          val mod = modulatedIntensity()
          dofBlur = max(dofBlur, mod * qualityMul)
          blur = max(blur, mod * 0.25f * qualityMul)
          nodePreviewLevels[node.id] = mod
        }

        // --- Visual FX Nodes ---
        CompositorNodeType.GLOW -> {
          val mod = modulatedIntensity()
          glow = max(glow, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DEEP_GLOW -> {
          val mod = modulatedIntensity()
          deepGlow = max(deepGlow, mod * qualityMul)
          glow = max(glow, mod * 0.7f * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.GAUSSIAN_BLUR, CompositorNodeType.BLUR -> {
          val mod = modulatedIntensity()
          blur = max(blur, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DIRECTIONAL_BLUR -> {
          val mod = modulatedIntensity()
          dirBlur = max(dirBlur, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.MOTION_BLUR -> {
          val mod = modulatedIntensity()
          motionBlur = max(motionBlur, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.SHARPEN -> {
          val mod = modulatedIntensity()
          sharpen = max(sharpen, mod)
          contrastMult *= (1f + mod * 0.15f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DENOISE -> {
          val mod = modulatedIntensity()
          denoise = max(denoise, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.RGB_SPLIT -> {
          val mod = modulatedIntensity()
          rgbSplit = max(rgbSplit, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.CHROMATIC_ABERRATION -> {
          val mod = modulatedIntensity()
          chromAb = max(chromAb, mod)
          rgbSplit = max(rgbSplit, mod * 0.85f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.RIPPLE -> {
          val mod = modulatedIntensity()
          ripple = max(ripple, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.SHOCKWAVE -> {
          val mod = modulatedIntensity()
          shockwave = max(shockwave, mod)
          ripple = max(ripple, mod * 0.8f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DISPLACEMENT -> {
          val mod = modulatedIntensity()
          disp = max(disp, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.WAVE_WARP -> {
          val mod = modulatedIntensity()
          waveWarp = max(waveWarp, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DISTORTION -> {
          val mod = modulatedIntensity()
          distort = max(distort, mod)
          ripple = max(ripple, mod * 0.6f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.FILM_GRAIN -> {
          val mod = modulatedIntensity()
          grain = max(grain, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.VIGNETTE -> {
          val mod = modulatedIntensity()
          vignette = max(vignette, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.WHITE_FLASH -> {
          val mod = modulatedIntensity()
          val decay = exp(-t * (2.5f + node.secondaryValue * 5f))
          whiteFlash = max(whiteFlash, (mod * decay).coerceIn(0f, 1f))
          nodePreviewLevels[node.id] = whiteFlash
        }
        CompositorNodeType.RGB_FLASH -> {
          val mod = modulatedIntensity()
          val decay = exp(-t * (2.5f + node.secondaryValue * 4f))
          rgbFlash = max(rgbFlash, (mod * decay).coerceIn(0f, 1f))
          nodePreviewLevels[node.id] = rgbFlash
        }
        CompositorNodeType.LIGHT_RAYS -> {
          val mod = modulatedIntensity()
          lightRays = max(lightRays, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.COLOR_CORRECTION -> {
          val mod = modulatedIntensity()
          expDelta += (node.secondaryValue - 0.5f) * 0.7f * mod
          contrastMult *= (1f + (mod - 0.35f) * 0.35f).coerceIn(0.5f, 1.8f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.GRADIENT_MAP -> {
          val mod = modulatedIntensity()
          gradMap = max(gradMap, mod)
          satMult *= (1f - mod * 0.6f).coerceIn(0.15f, 1.5f)
          contrastMult *= (1f + mod * 0.25f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.DIFFUSION -> {
          val mod = modulatedIntensity()
          diffusion = max(diffusion, mod * qualityMul)
          glow = max(glow, mod * 0.45f * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.ECHO_TRAILS -> {
          val mod = modulatedIntensity()
          echoTrails = max(echoTrails, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.HALFTONE -> {
          val mod = modulatedIntensity()
          halftone = max(halftone, mod * qualityMul)
          nodePreviewLevels[node.id] = mod
        }

        // --- Compositing & Routing Nodes ---
        CompositorNodeType.MASK -> {
          val mod = modulatedIntensity()
          mask = max(mask, mod)
          vignette = max(vignette, mod * 0.85f)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.TRACK_MATTE, CompositorNodeType.MATTE -> {
          val mod = modulatedIntensity()
          matte = max(matte, mod)
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.TEXT_INPUT -> {
          if (node.textValue.isNotBlank()) overlayText = node.textValue
          nodePreviewLevels[node.id] = node.intensity
        }
        CompositorNodeType.COLOR_INPUT -> {
          overlayColorStrength = max(overlayColorStrength, node.intensity * 0.45f)
          nodePreviewLevels[node.id] = node.intensity
        }
        CompositorNodeType.MERGE,
        CompositorNodeType.ALPHA_OVER,
        CompositorNodeType.BLEND,
        CompositorNodeType.ADJUSTMENT_LAYER,
        CompositorNodeType.LAYER_MERGE,
        -> {
          val mod = modulatedIntensity()
          if (node.type == CompositorNodeType.BLEND || node.type == CompositorNodeType.ALPHA_OVER) {
            opacity = (opacity * (0.2f + 0.8f * mod)).coerceIn(0f, 1f)
          }
          nodePreviewLevels[node.id] = mod
        }
        CompositorNodeType.REROUTE -> {
          val fwd = primaryDriver ?: 0.5f
          signalOutByNode[node.id] = fwd
          nodePreviewLevels[node.id] = fwd
        }
        CompositorNodeType.FOOTAGE_INPUT,
        CompositorNodeType.IMAGE_INPUT,
        CompositorNodeType.COMPOSITION_INPUT,
        CompositorNodeType.OUTPUT,
        CompositorNodeType.GROUP_CONTAINER,
        -> {
          nodePreviewLevels[node.id] = 1f
        }
      }
    }

    return EvaluatedNodeFrame(
      translateX = tx,
      translateY = ty,
      translateZ = tz,
      scaleX = sx.coerceIn(0.15f, 4.5f),
      scaleY = sy.coerceIn(0.15f, 4.5f),
      anchorX = anchorX,
      anchorY = anchorY,
      pitchXDeg = pitchX.coerceIn(-65f, 65f),
      yawYDeg = yawY.coerceIn(-65f, 65f),
      rollZDeg = rollZ,
      perspectiveScale = persp,
      opacity = opacity.coerceIn(0f, 1f),
      dofBlur = dofBlur,
      blurAmount = blur,
      directionalBlur = dirBlur,
      motionBlur = motionBlur,
      sharpenAmount = sharpen,
      denoiseAmount = denoise,
      glowAmount = glow,
      deepGlowAmount = deepGlow,
      rgbSplit = rgbSplit,
      chromaticAberration = chromAb,
      rippleAmount = ripple,
      shockwaveAmount = shockwave,
      displacementAmount = disp,
      waveWarpAmount = waveWarp,
      distortionAmount = distort,
      filmGrain = grain,
      vignette = vignette,
      whiteFlash = whiteFlash,
      rgbFlash = rgbFlash,
      lightRays = lightRays,
      exposureDelta = expDelta.coerceIn(-1.5f, 1.5f),
      contrastMult = contrastMult.coerceIn(0.3f, 2.2f),
      saturationMult = satMult.coerceIn(0f, 2.2f),
      gradientMapAmount = gradMap,
      diffusionAmount = diffusion,
      echoTrailsAmount = echoTrails,
      halftoneAmount = halftone,
      maskAmount = mask,
      matteAmount = matte,
      particleIntensity = particles,
      particleSpread = particleSpread,
      overlayText = overlayText,
      overlayColorStrength = overlayColorStrength,
      audioEnvelope = audioEnv,
      beatPulse = beatPulse,
      nodeSignalLevels = nodePreviewLevels,
    )
  }

  private fun evalNodeKeyframedParam(node: CompositorNode, key: String, fallback: Float, t: Float): Float {
    val kfs = node.keyframes.filter { it.paramKey == key }.sortedBy { it.normalizedTime }
    if (kfs.isEmpty()) return fallback
    if (t <= kfs.first().normalizedTime) return kfs.first().value
    if (t >= kfs.last().normalizedTime) return kfs.last().value
    for (i in 0 until kfs.lastIndex) {
      val a = kfs[i]
      val b = kfs[i + 1]
      if (t in a.normalizedTime..b.normalizedTime) {
        val span = (b.normalizedTime - a.normalizedTime).coerceAtLeast(0.0001f)
        val raw = ((t - a.normalizedTime) / span).coerceIn(0f, 1f)
        val shaped = when (a.interpolation) {
          com.example.vanta.core.model.InterpolationMode.LINEAR -> raw
          com.example.vanta.core.model.InterpolationMode.EASE_IN -> raw.pow(2.2f)
          com.example.vanta.core.model.InterpolationMode.EASE_OUT -> 1f - (1f - raw).pow(2.2f)
          com.example.vanta.core.model.InterpolationMode.EASE_IN_OUT -> smoothStep(raw)
          com.example.vanta.core.model.InterpolationMode.BEZIER -> smoothStep(raw)
          com.example.vanta.core.model.InterpolationMode.HOLD -> 0f
        }
        return a.value + (b.value - a.value) * shaped
      }
    }
    return fallback
  }

  private fun sampleAudioEnvelope(peaks: List<Float>, normT: Float): Float {
    if (peaks.isEmpty()) {
      // Subtle rhythmic fallback pulse if clip has no waveform peaks
      return (0.35f + 0.25f * sin(normT * 4f * PI.toFloat())).coerceIn(0f, 1f)
    }
    val fIdx = normT.coerceIn(0f, 1f) * (peaks.size - 1)
    val i0 = fIdx.toInt().coerceIn(0, peaks.lastIndex)
    val i1 = (i0 + 1).coerceIn(0, peaks.lastIndex)
    val frac = fIdx - i0
    return (peaks[i0] * (1f - frac) + peaks[i1] * frac).coerceIn(0f, 1f)
  }

  private fun sampleBassEnvelope(peaks: List<Float>, normT: Float): Float {
    if (peaks.isEmpty()) return sampleAudioEnvelope(peaks, normT)
    val idx = (normT.coerceIn(0f, 1f) * (peaks.size - 1)).toInt()
    val start = max(0, idx - 2)
    val end = min(peaks.lastIndex, idx + 2)
    var sum = 0f
    for (i in start..end) sum += peaks[i]
    return (sum / (end - start + 1)).coerceIn(0f, 1f)
  }

  private fun sampleFrequencyFlux(peaks: List<Float>, normT: Float): Float {
    if (peaks.size < 2) return 0.3f
    val idx = (normT.coerceIn(0f, 1f) * (peaks.size - 1)).toInt().coerceIn(1, peaks.lastIndex)
    return abs(peaks[idx] - peaks[idx - 1]).coerceIn(0f, 1f)
  }

  private fun sampleBeatPulse(
    peaks: List<Float>,
    markers: List<TimelineMarker>,
    clipStartTicks: Long,
    clipDurationTicks: Long,
    normT: Float,
  ): Float {
    val curTick = clipStartTicks + (normT * clipDurationTicks).toLong()
    val markerPulse = markers.maxOfOrNull { m ->
      val distFrac = abs(m.tick - curTick).toFloat() / clipDurationTicks.coerceAtLeast(1L).toFloat()
      exp(-distFrac * 24f)
    } ?: 0f
    val fluxPulse = if (peaks.size >= 3) {
      val idx = (normT.coerceIn(0f, 1f) * (peaks.size - 1)).toInt().coerceIn(1, peaks.lastIndex)
      ((peaks[idx] - peaks[idx - 1]).coerceAtLeast(0f) * 2.2f).coerceIn(0f, 1f)
    } else {
      0f
    }
    return max(markerPulse, fluxPulse).coerceIn(0f, 1f)
  }

  fun smoothStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
  }

  fun cubicBezier1D(t: Float, p1: Float, p2: Float): Float {
    val u = 1f - t.coerceIn(0f, 1f)
    val x = t.coerceIn(0f, 1f)
    return 3f * u * u * x * p1 + 3f * u * x * x * p2 + x * x * x
  }

  fun bounceEaseOut(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    val n1 = 7.5625f
    val d1 = 2.75f
    return when {
      t < 1f / d1 -> n1 * t * t
      t < 2f / d1 -> {
        val k = t - 1.5f / d1
        n1 * k * k + 0.75f
      }
      t < 2.5f / d1 -> {
        val k = t - 2.25f / d1
        n1 * k * k + 0.9375f
      }
      else -> {
        val k = t - 2.625f / d1
        n1 * k * k + 0.984375f
      }
    }
  }

  fun elasticEaseOut(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    if (t == 0f || t == 1f) return t
    val c4 = (2f * PI.toFloat()) / 3f
    return (2f.pow(-10f * t) * sin((t * 10f - 0.75f) * c4) + 1f).coerceIn(0f, 1.35f)
  }

  private fun valueNoise1D(x: Float, seed: Int): Float {
    val xi = kotlin.math.floor(x).toInt()
    val xf = x - xi
    val u = xf * xf * (3f - 2f * xf)
    val a = hashToUnitFloat(seed + xi)
    val b = hashToUnitFloat(seed + xi + 1)
    return (a * (1f - u) + b * u).coerceIn(0f, 1f)
  }

  private fun hashToUnitFloat(n: Int): Float {
    var x = n xor 0x27d4eb2d
    x = (x xor (x ushr 15)) * 0x85ebca6b.toInt()
    x = x xor (x ushr 13)
    return ((x and 0xFFFF).toFloat() / 65535f).coerceIn(0f, 1f)
  }

  /**
   * Lightweight, safe recursive-descent math expression evaluator for Expression Input node.
   * Variables: t, pi, audio, bass, beat. Functions: sin, cos, abs, sqrt, min, max, clamp.
   */
  fun evaluateExpression(
    expr: String,
    t: Float,
    audio: Float,
    bass: Float,
    beat: Float,
  ): Float {
    val clean = expr.replace(" ", "").lowercase()
    if (clean.isEmpty()) return t
    return runCatching {
      var pos = 0
      fun peek(): Char = if (pos < clean.length) clean[pos] else '\u0000'
      fun consume(): Char = clean[pos++]

      lateinit var parseExpr: () -> Double

      fun parseFactor(): Double {
        if (peek() == '+') { consume(); return parseFactor() }
        if (peek() == '-') { consume(); return -parseFactor() }
        if (peek() == '(') {
          consume()
          val v = parseExpr()
          if (peek() == ')') consume()
          return v
        }
        val start = pos
        if (peek().isDigit() || peek() == '.') {
          while (peek().isDigit() || peek() == '.') consume()
          return clean.substring(start, pos).toDoubleOrNull() ?: 0.0
        }
        if (peek().isLetter()) {
          while (peek().isLetterOrDigit() || peek() == '_') consume()
          val ident = clean.substring(start, pos)
          if (peek() == '(') {
            consume()
            val args = mutableListOf(parseExpr())
            while (peek() == ',') {
              consume()
              args += parseExpr()
            }
            if (peek() == ')') consume()
            val a0 = args.getOrElse(0) { 0.0 }
            val a1 = args.getOrElse(1) { 0.0 }
            val a2 = args.getOrElse(2) { 1.0 }
            return when (ident) {
              "sin" -> sin(a0)
              "cos" -> cos(a0)
              "abs" -> abs(a0)
              "sqrt" -> sqrt(max(0.0, a0))
              "min" -> min(a0, a1)
              "max" -> max(a0, a1)
              "clamp" -> a0.coerceIn(min(a1, a2), max(a1, a2))
              else -> a0
            }
          }
          return when (ident) {
            "t" -> t.toDouble()
            "pi" -> PI
            "audio" -> audio.toDouble()
            "bass" -> bass.toDouble()
            "beat" -> beat.toDouble()
            else -> 0.0
          }
        }
        return 0.0
      }

      fun parsePower(): Double {
        var v = parseFactor()
        while (peek() == '^') {
          consume()
          v = v.pow(parseFactor())
        }
        return v
      }

      fun parseTerm(): Double {
        var v = parsePower()
        while (true) {
          v = when (peek()) {
            '*' -> { consume(); v * parsePower() }
            '/' -> {
              consume()
              val d = parsePower()
              if (abs(d) < 1e-6) 0.0 else v / d
            }
            else -> return v
          }
        }
      }

      parseExpr = {
        var v = parseTerm()
        while (peek() == '+' || peek() == '-') {
          when (consume()) {
            '+' -> v += parseTerm()
            '-' -> v -= parseTerm()
          }
        }
        v
      }
      parseExpr().toFloat()
    }.getOrDefault(t)
  }
}
