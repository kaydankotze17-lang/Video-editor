package com.example.vanta.engine.fx

import com.example.vanta.core.model.AnimeStudioExtConfig
import com.example.vanta.core.model.ColorFinishingExtConfig
import com.example.vanta.core.model.KineticTypographyTemplate
import com.example.vanta.core.model.PhysicsPreset
import com.example.vanta.core.model.PhysicsSimConfig
import com.example.vanta.core.model.SubtitleCue
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TypographySuiteConfig
import com.example.vanta.core.model.VisualCompositionExtConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class EvaluatedPhysicsFrame(
  val offsetXNorm: Float = 0f,
  val offsetYNorm: Float = 0f,
  val rotationDeg: Float = 0f,
  val scaleX: Float = 1f,
  val scaleY: Float = 1f,
  val skewX: Float = 0f,
  val clothWaveY: List<Float> = emptyList(),
  val particles: List<Pair<Float, Float>> = emptyList(), // normalized x, y inside [0..1]
  val shards: List<Triple<Float, Float, Float>> = emptyList(), // dxNorm, dyNorm, rotDeg
  val meshWarpMeanDisp: Float = 0f,
)

data class EvaluatedTypographyFrame(
  val activeCue: SubtitleCue? = null,
  val displayText: String = "",
  val words: List<String> = emptyList(),
  val highlightedWordIndex: Int = -1,
  val trackingPx: Float = 2f,
  val offsetYNorm: Float = 0.78f,
  val scale: Float = 1f,
  val pitchDeg: Float = 0f,
  val yawDeg: Float = 0f,
  val letterOffsetsY: List<Float> = emptyList(),
)

data class EvaluatedCompositionFrame(
  val gateWeaveOffsetX: Float = 0f,
  val gateWeaveOffsetY: Float = 0f,
  val gateWeaveRollDeg: Float = 0f,
  val physics: EvaluatedPhysicsFrame = EvaluatedPhysicsFrame(),
  val typography: EvaluatedTypographyFrame = EvaluatedTypographyFrame(),
  val effectiveContrastBoost: Float = 1f,
  val effectiveSaturationBoost: Float = 1f,
)

/**
 * Deterministic frame evaluator for Visual Composition (11..20),
 * Anime Studio Extensions (21..30), Typography (31..40), and Physics Simulation (41..50).
 */
object VisualCompositionEngine {

  private const val FIXED_DT = 1f / 60f

  fun evaluateFrame(
    clip: TimelineClip,
    playheadTicks: Long,
    beatPulse: Float = 0f,
  ): EvaluatedCompositionFrame {
    val dur = clip.timelineDurationTicks.coerceAtLeast(1L)
    val relTicks = (playheadTicks - clip.timelineStartTicks).coerceIn(0L, dur)
    val normT = (relTicks.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val seconds = relTicks.toDouble() / 1_000_000.0

    val vc = clip.visualComp
    val gateX: Float
    val gateY: Float
    val gateRoll: Float
    if (vc.filmGateWeaveEnabled) {
      val f = (seconds * 24.0).toInt()
      gateX = (sin(f * 1.93) * 0.65 + cos(f * 3.17) * 0.35).toFloat() * vc.gateWeaveAmplitudePx
      gateY = (cos(f * 2.41) * 0.65 + sin(f * 4.07) * 0.35).toFloat() * vc.gateWeaveAmplitudePx
      gateRoll = ((sin(f * 1.31) * 0.25).toFloat()) * (vc.gateWeaveAmplitudePx / 2.5f).coerceIn(0.2f, 2f)
    } else {
      gateX = 0f; gateY = 0f; gateRoll = 0f
    }

    val physics = evaluatePhysics(clip.physics, normT, seconds.toFloat())
    val typography = evaluateTypography(clip.typography, relTicks, normT, clip.label)

    var contrastBoost = 1f
    var satBoost = 1f
    if (clip.animeExt.celShadingEnabled || clip.animeExt.realtimeStyliserEnabled) {
      contrastBoost *= 1.18f
      satBoost *= 1.14f
    }
    if (clip.animeExt.silhouetteModeEnabled) {
      contrastBoost *= 1.85f
      satBoost *= 0.12f
    }
    if (clip.colorExt.broadcastSafeRec709) {
      contrastBoost = contrastBoost.coerceAtMost(1.35f)
      satBoost = satBoost.coerceAtMost(1.25f)
    }

    return EvaluatedCompositionFrame(
      gateWeaveOffsetX = gateX,
      gateWeaveOffsetY = gateY,
      gateWeaveRollDeg = gateRoll,
      physics = physics,
      typography = typography,
      effectiveContrastBoost = contrastBoost,
      effectiveSaturationBoost = satBoost + beatPulse * 0.08f,
    )
  }

  /** Features 41..50: Bounded fixed-timestep (1/60s) Physics & Simulation evaluator. */
  fun evaluatePhysics(
    cfg: PhysicsSimConfig,
    normT: Float,
    seconds: Float,
  ): EvaluatedPhysicsFrame {
    var dx = 0f
    var dy = 0f
    var rot = 0f
    var sx = 1f
    var sy = 1f
    var skew = 0f

    // 41 & 44: Bounded Rigid Body bounce + floor collision inside [0..1]
    if (cfg.rigidBodyEnabled) {
      val steps = (seconds / FIXED_DT).roundToInt().coerceIn(0, 180)
      var y = -0.35f
      var vy = 0f
      val g = cfg.gravityAccel.coerceIn(1f, 28f) * 0.16f
      val restitution = cfg.restitutionBounce.coerceIn(0.1f, 0.92f)
      for (i in 0 until steps) {
        vy += g * FIXED_DT
        y += vy * FIXED_DT
        if (y >= 0f) {
          y = 0f
          vy = -abs(vy) * restitution
          if (abs(vy) < 0.02f) vy = 0f
        }
      }
      dy += y.coerceIn(-0.45f, 0.2f)
      val floorSquash = if (y > -0.02f && abs(vy) > 0.05f) (abs(vy) * 0.14f).coerceAtMost(0.18f) else 0f
      sx += floorSquash
      sy -= floorSquash * 0.8f
    }

    // 43: Hooke's Law Spring & Damping
    if (cfg.springEnabled || cfg.preset == PhysicsPreset.ELASTIC_SNAP) {
      val omega = sqrt(cfg.springStiffness.coerceIn(20f, 450f))
      val zeta = (cfg.springDamping.coerceIn(2f, 40f) / (2f * omega)).coerceIn(0.1f, 0.95f)
      val t = seconds.coerceIn(0f, 3f)
      val damped = exp(-zeta * omega * t) * cos(omega * sqrt(max(0.05f, 1f - zeta * zeta)) * t)
      val springScale = 1f - 0.18f * damped
      sx *= springScale.coerceIn(0.75f, 1.35f)
      sy *= springScale.coerceIn(0.75f, 1.35f)
    }

    // 42: Cloth simulation wave columns
    val clothWave = if (cfg.clothSimEnabled) {
      val wind = cfg.clothWindForce.coerceIn(0f, 1.5f)
      List(10) { col ->
        (sin(seconds * 5.2f + col * 0.65f) * 0.035f * wind +
          cos(seconds * 2.9f - col * 0.4f) * 0.015f * wind).coerceIn(-0.12f, 0.12f)
      }
    } else emptyList()

    // 45: Particle collision simulation (capped <= 24 particles)
    val particles = if (cfg.particleCollisionEnabled) {
      val count = cfg.particleCount.coerceIn(4, 24)
      List(count) { idx ->
        val seedAngle = (idx * 2.39996f)
        val vx = cos(seedAngle) * 0.42f
        val vy0 = sin(seedAngle) * 0.35f - 0.35f
        val rawX = 0.5f + vx * seconds
        val px = abs(((rawX % 2f) + 2f) % 2f - 1f).coerceIn(0.04f, 0.96f)
        val rawY = 0.38f + vy0 * seconds + 0.5f * 0.95f * seconds * seconds
        val py = (1f - abs(((rawY % 2f) + 2f) % 2f - 1f)).coerceIn(0.05f, 0.95f)
        px to py
      }
    } else emptyList()

    // 46: Motion path deformation (curved trajectory + velocity tangent tilt)
    if (cfg.pathDeformEnabled) {
      val bend = cfg.pathBendAmount.coerceIn(-1f, 1f)
      val arcX = (normT - 0.5f) * 0.25f * bend
      val arcY = -4f * normT * (1f - normT) * 0.14f * bend
      dx += arcX
      dy += arcY
      rot += (0.5f - normT) * 18f * bend
      skew += 8f * bend * sin(normT * PI.toFloat())
    }

    // 47: 4x4 Mesh Warp summary offset
    val warpDisp = if (cfg.meshWarpEnabled && cfg.meshWarpOffsetNorm.size == 16) {
      cfg.meshWarpOffsetNorm.sumOf { it.toDouble() }.toFloat() / 16f
    } else 0f
    dy += warpDisp * 0.25f

    // 48: Liquid morph organic breath
    if (cfg.liquidMorphEnabled) {
      val v = (1f - cfg.liquidViscosity.coerceIn(0f, 0.95f)) * 0.08f
      sx *= 1f + sin(seconds * 4.5f) * v
      sy *= 1f + cos(seconds * 4.5f) * v
    }

    // 49: Shatter & fracture shards
    val shards = if (cfg.fractureEnabled || cfg.preset == PhysicsPreset.GLASS_SHATTER) {
      val n = cfg.fractureShards.coerceIn(4, 24)
      val progress = (normT * 1.4f).coerceIn(0f, 1f)
      List(n) { i ->
        val angle = (i.toFloat() / n.toFloat()) * 2f * PI.toFloat()
        val dist = progress * (0.14f + (i % 4) * 0.06f)
        Triple(cos(angle) * dist, sin(angle) * dist + progress * progress * 0.18f, progress * ((i % 2 * 2 - 1) * 85f))
      }
    } else emptyList()

    // 50: Physics Preset overlays
    when (cfg.preset) {
      PhysicsPreset.ZERO_G_DRIFT -> {
        dx += sin(seconds * 1.2f) * 0.03f
        dy += cos(seconds * 0.9f) * 0.035f
        rot += sin(seconds * 0.7f) * 4.5f
      }
      PhysicsPreset.SLAM_DROP -> {
        val drop = max(0f, 1f - seconds * 5.5f)
        dy -= drop * 0.28f
        val squash = exp(-seconds * 6f) * sin(seconds * 26f) * 0.08f
        sx += squash; sy -= squash
      }
      else -> {}
    }

    return EvaluatedPhysicsFrame(
      offsetXNorm = dx.coerceIn(-0.5f, 0.5f),
      offsetYNorm = dy.coerceIn(-0.5f, 0.5f),
      rotationDeg = rot.coerceIn(-180f, 180f),
      scaleX = sx.coerceIn(0.4f, 2.2f),
      scaleY = sy.coerceIn(0.4f, 2.2f),
      skewX = skew.coerceIn(-35f, 35f),
      clothWaveY = clothWave,
      particles = particles,
      shards = shards,
      meshWarpMeanDisp = warpDisp,
    )
  }

  /** Features 31..40: Typography, Karaoke Word Highlight, 3D Tilt, Morph & Letter Physics. */
  fun evaluateTypography(
    cfg: TypographySuiteConfig,
    relTicks: Long,
    normT: Float,
    fallbackLabel: String,
  ): EvaluatedTypographyFrame {
    if (!cfg.enabled) return EvaluatedTypographyFrame()
    val cue = cfg.cues.firstOrNull { relTicks in it.startTick..it.endTick } ?: cfg.cues.firstOrNull()
    val rawText = cue?.translatedText?.takeIf { it.isNotBlank() } ?: cue?.text?.takeIf { it.isNotBlank() } ?: fallbackLabel

    val finalText = if (cfg.morphEnabled && cfg.morphTargetText.isNotBlank() && normT > 0.5f) {
      cfg.morphTargetText
    } else {
      rawText
    }
    val words = finalText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    val activeWordIdx = if (cfg.wordHighlightEnabled && words.isNotEmpty()) {
      val cueSpan = cue?.let { (it.endTick - it.startTick).coerceAtLeast(1L) } ?: 1L
      val cueProgress = if (cue != null) {
        ((relTicks - cue.startTick).toFloat() / cueSpan.toFloat()).coerceIn(0f, 0.999f)
      } else normT.coerceIn(0f, 0.999f)
      (cueProgress * words.size).toInt().coerceIn(0, words.lastIndex)
    } else -1

    val tracking = if (cfg.trackingAnimated) {
      cfg.trackingPx + sin(normT * PI.toFloat()) * 6f
    } else cfg.trackingPx

    val punchScale = when (cfg.template) {
      KineticTypographyTemplate.PUNCH_BOUNCE -> 1f + exp(-normT * 7f) * 0.28f
      KineticTypographyTemplate.MANGA_SHOUT -> 1.12f + abs(sin(normT * 18f)) * 0.08f
      else -> 1f
    }

    val safeY = if (cfg.collisionAvoidanceEnabled) 0.76f else 0.85f
    val letterOffsets = if (cfg.letterPhysicsEnabled) {
      val g = cfg.letterGravity.coerceIn(0f, 1.5f)
      List(finalText.length.coerceAtMost(32)) { idx ->
        sin(normT * 12f + idx * 0.55f) * 5f * g
      }
    } else emptyList()

    return EvaluatedTypographyFrame(
      activeCue = cue,
      displayText = finalText,
      words = words,
      highlightedWordIndex = activeWordIdx,
      trackingPx = tracking,
      offsetYNorm = safeY,
      scale = punchScale,
      pitchDeg = if (cfg.perspective3dEnabled) cfg.perspectivePitchDeg else 0f,
      yawDeg = if (cfg.perspective3dEnabled) cfg.perspectiveYawDeg else 0f,
      letterOffsetsY = letterOffsets,
    )
  }

  /** Helper for feature #31: Generate editable beat-aligned subtitle cues from clip duration & text. */
  fun generateAutoSubtitles(
    clip: TimelineClip,
    scriptText: String,
  ): List<SubtitleCue> {
    val dur = clip.timelineDurationTicks.coerceAtLeast(300_000L)
    val words = scriptText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) {
      return listOf(
        SubtitleCue(startTick = 0L, endTick = dur / 2, text = clip.label.uppercase()),
        SubtitleCue(startTick = dur / 2, endTick = dur, text = "NERD MOTION EDIT"),
      )
    }
    val chunkSize = 4
    val chunks = words.chunked(chunkSize)
    val slot = (dur / chunks.size.coerceAtLeast(1)).coerceAtLeast(100_000L)
    return chunks.mapIndexed { idx, group ->
      val start = idx * slot
      val end = if (idx == chunks.lastIndex) dur else ((idx + 1) * slot)
      SubtitleCue(startTick = start, endTick = end, text = group.joinToString(" "))
    }
  }

  /** Apply an Anime Master Styliser bundle cleanly (Feature #30). */
  fun applyRealtimeAnimeStyliser(cfg: AnimeStudioExtConfig, enable: Boolean): AnimeStudioExtConfig {
    return if (enable) {
      cfg.copy(
        realtimeStyliserEnabled = true,
        characterOutlineEnabled = true,
        celShadingEnabled = true,
        eyeHighlightEnabled = true,
        hairHighlightEnabled = true,
        edgeGlowEnabled = true,
      )
    } else {
      cfg.copy(realtimeStyliserEnabled = false)
    }
  }

  /** Apply a film stock color grade transform helper (Feature #58). */
  fun filmStockMultiplierDescription(cfg: ColorFinishingExtConfig): String = cfg.filmStock.label
}
