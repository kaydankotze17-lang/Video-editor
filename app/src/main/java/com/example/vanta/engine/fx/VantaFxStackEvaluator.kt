package com.example.vanta.engine.fx

import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.engine.nodes.NodeCompositorEngine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

data class EvaluatedFxStackFrame(
  val translateX: Float = 0f,
  val translateY: Float = 0f,
  val scaleMult: Float = 1f,
  val rotationDeg: Float = 0f,
  val opacityMult: Float = 1f,
  val glow: Float = 0f,
  val deepGlow: Float = 0f,
  val animeAura: Float = 0f,
  val whiteFlash: Float = 0f,
  val rgbFlash: Float = 0f,
  val lightRays: Float = 0f,
  val opticalFlare: Float = 0f,
  val rgbSplit: Float = 0f,
  val ripple: Float = 0f,
  val shockwave: Float = 0f,
  val waveWarp: Float = 0f,
  val glitchTear: Float = 0f,
  val feedbackTunnel: Float = 0f,
  val filmGrain: Float = 0f,
  val halftone: Float = 0f,
  val diffusion: Float = 0f,
  val sharpen: Float = 0f,
  val denoise: Float = 0f,
  val motionBlur: Float = 0f,
  val echoTrails: Float = 0f,
  val vignette: Float = 0f,
  val jawsAmount: Float = 0f,
  val maskRevealProgress: Float = 1f,
  val exposureDelta: Float = 0f,
  val contrastMult: Float = 1f,
  val saturationMult: Float = 1f,
  val particles: Float = 0f,
  val smokeFog: Float = 0f,
  val fireSparks: Float = 0f,
  val lightningBolts: Float = 0f,
  val speedLines: Float = 0f,
  val blurAmount: Float = 0f,
  val lensFlareRing: Float = 0f,
)

/**
 * Deterministic unified evaluator for all 60 VantaFxCatalog effects (manual clip.effects +
 * compiled Node Studio effects). Consumed by TimelineEngine, ProgramMonitorPanel,
 * VantaMedia3EffectPipeline, and VantaGlFrameEffect so Preview and Export match.
 */
object VantaFxStackEvaluator {

  fun evaluate(
    clip: TimelineClip,
    normT: Float,
    compiledEffects: List<ClipEffectItem> = NodeCompositorEngine.compileGraphToEffects(clip),
  ): EvaluatedFxStackFrame {
    val t = normT.coerceIn(0f, 1f)
    val enabledManual = compiledEffects.filter { it.isEnabled && it.sourceNodeId == null }
    val enabledAll = compiledEffects.filter { it.isEnabled }
    val relTick = (t * clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).toLong()
    val impact = MaskEvaluator.evaluateCharacterImpact(clip.characterImpact, relTick, clip.timelineDurationTicks)
    val hasOverlay = !clip.overlayPresetId.isNullOrBlank()
    if (enabledAll.isEmpty() && !impact.isActive && !hasOverlay) return EvaluatedFxStackFrame()
    val hasEffectKeyframes = clip.keyframes.any {
      it.property == com.example.vanta.core.model.KeyframedProperty.EFFECT_INTENSITY
    }
    val timelineTick = clip.timelineStartTicks + relTick

    fun effectiveIntensity(fx: ClipEffectItem): Float {
      if (!hasEffectKeyframes) return fx.intensity
      val hasForFx = clip.keyframes.any {
        it.property == com.example.vanta.core.model.KeyframedProperty.EFFECT_INTENSITY &&
          (it.targetEffectId == null || it.targetEffectId == fx.id)
      }
      if (!hasForFx) return fx.intensity
      return com.example.vanta.engine.timeline.TimelineEngine
        .evaluateBaseKeyframedValue(
          clip = clip,
          property = com.example.vanta.core.model.KeyframedProperty.EFFECT_INTENSITY,
          timelineTick = timelineTick,
          targetEffectId = fx.id,
        )
        .coerceIn(0f, 1.5f)
    }

    var tx = 0f
    var ty = 0f
    var scaleMult = 1f
    var rotDeg = 0f
    var opacityMult = 1f
    var glow = 0f
    var deepGlow = 0f
    var animeAura = 0f
    var whiteFlash = 0f
    var rgbFlash = 0f
    var lightRays = 0f
    var opticalFlare = 0f
    var rgbSplit = 0f
    var ripple = 0f
    var shockwave = 0f
    var waveWarp = 0f
    var glitchTear = 0f
    var feedbackTunnel = 0f
    var filmGrain = 0f
    var halftone = 0f
    var diffusion = 0f
    var sharpen = 0f
    var denoise = 0f
    var motionBlur = 0f
    var echoTrails = 0f
    var vignette = 0f
    var jawsAmount = 0f
    var maskRevealProgress = 1f
    var exposureDelta = 0f
    var contrastMult = 1f
    var saturationMult = 1f
    var particles = 0f
    var smokeFog = 0f
    var fireSparks = 0f
    var lightningBolts = 0f
    var speedLines = 0f
    var blurAmount = 0f
    var lensFlareRing = 0f

    // Note: Node-sourced FX already contribute through NodeMotionEvaluator for node effects;
    // manual clip.effects are evaluated in full here so adding any FX Explorer item immediately
    // drives transform, color, and GL/Canvas overlays in both Preview and Export.
    for (fx in enabledManual) {
      val s = (effectiveIntensity(fx) * fx.opacity).coerceIn(0f, 1.5f)
      if (s <= 0.005f) continue
      when (fx.fxId) {
        // 1. Camera & Movement
        "cam_impact_shake" -> {
          val hit = exp(-t * 5.2f)
          tx += sin(t * 68f) * 28f * s * hit
          ty += cos(t * 59f) * 22f * s * hit
          rotDeg += sin(t * 48f) * 4.2f * s * hit
          scaleMult *= (1f + 0.06f * s * hit)
        }
        "cam_bass_shake" -> {
          val wave = sin(t * 8f * PI.toFloat())
          scaleMult *= (1f + abs(wave) * 0.10f * s)
          ty += wave * 12f * s
        }
        "cam_dir_shake" -> {
          val env = exp(-t * 3.5f)
          tx += sin(t * 54f) * 30f * s * env
        }
        "cam_rot_shake" -> {
          val env = exp(-t * 4.0f)
          rotDeg += sin(t * 42f) * 9f * s * env
          scaleMult *= (1f + 0.05f * s)
        }
        "cam_smooth_zoom" -> {
          val smooth = t * t * (3f - 2f * t)
          scaleMult *= (1f + smooth * 0.35f * s)
        }
        "cam_zoom_punch" -> {
          val punch = exp(-t * 6.5f)
          scaleMult *= (1f + punch * 0.42f * s)
        }
        "cam_whip_pan" -> {
          val edge = exp(-t * 8f)
          tx += edge * 90f * s
          motionBlur = max(motionBlur, edge * s)
        }
        "cam_orbit" -> {
          tx += sin(t * 2f * PI.toFloat()) * 20f * s
          rotDeg += cos(t * 2f * PI.toFloat()) * 4f * s
          scaleMult *= (1f + 0.06f * s)
        }
        "cam_3d_parallax" -> {
          tx += (t - 0.5f) * 32f * s
          scaleMult *= (1f + 0.14f * s)
        }
        "cam_overshoot" -> {
          val spring = 1f - exp(-t * 7f) * cos(t * 18f)
          scaleMult *= (0.88f + spring * 0.12f * s + 0.06f * s)
        }

        // 2. Velocity & Motion visual companions
        "vel_dir_blur", "vel_motion_blur" -> motionBlur = max(motionBlur, s)
        "vel_echo_trails" -> echoTrails = max(echoTrails, s)
        "vel_frame_blend", "vel_optical_flow", "vel_smooth_slow" -> {
          diffusion = max(diffusion, s * 0.25f)
          motionBlur = max(motionBlur, s * 0.22f)
        }
        "vel_bounce" -> {
          val beat = abs(sin(t * 4f * PI.toFloat()))
          scaleMult *= (1f + beat * 0.09f * s)
        }
        "vel_speed_ramp", "vel_reverse_flow" -> {
          motionBlur = max(motionBlur, abs(sin(t * PI.toFloat())) * 0.45f * s)
        }
        "vel_stutter" -> {
          val pulse = if ((t * 12f).toInt() % 2 == 0) 1f else 0.96f
          scaleMult *= (1f + (pulse - 1f) * s)
        }

        // 3. Lighting & Energy
        "lit_deep_glow", "lit_neon_glow" -> {
          deepGlow = max(deepGlow, s)
          glow = max(glow, s * 0.78f)
          if (fx.fxId == "lit_neon_glow") saturationMult *= (1f + 0.28f * s)
        }
        "lit_highlight_bloom" -> {
          glow = max(glow, s * 0.85f)
          diffusion = max(diffusion, s * 0.45f)
        }
        "lit_anime_aura" -> {
          animeAura = max(animeAura, s)
          glow = max(glow, s * 0.55f)
        }
        "lit_white_flash", "lit_energy_burst" -> {
          val decay = exp(-t * 5.2f)
          whiteFlash = max(whiteFlash, (s * decay).coerceIn(0f, 1f))
        }
        "lit_black_flash" -> {
          val decay = exp(-t * 6.0f)
          exposureDelta -= s * decay * 1.4f
        }
        "lit_rgb_flash" -> {
          val decay = exp(-t * 4.8f)
          rgbFlash = max(rgbFlash, (s * decay).coerceIn(0f, 1f))
          rgbSplit = max(rgbSplit, s * decay * 0.7f)
        }
        "lit_light_rays" -> lightRays = max(lightRays, s)
        "lit_optical_flare" -> {
          opticalFlare = max(opticalFlare, s)
          lightRays = max(lightRays, s * 0.6f)
        }
        "lit_flicker" -> {
          val strobe = 0.5f + 0.5f * sin(t * 48f)
          exposureDelta += (strobe - 0.5f) * 0.65f * s
        }

        // 4. Distortion & Glitch
        "dst_rgb_split", "dst_chromatic" -> rgbSplit = max(rgbSplit, s)
        "dst_ripple", "dst_displacement", "dst_heat_haze" -> ripple = max(ripple, s)
        "dst_shockwave" -> {
          shockwave = max(shockwave, s)
          ripple = max(ripple, s * 0.75f)
        }
        "dst_wave_warp" -> waveWarp = max(waveWarp, s)
        "dst_twitch" -> {
          val twitch = sin(t * 42f) * cos(t * 27f)
          tx += twitch * 26f * s
          rgbSplit = max(rgbSplit, abs(twitch) * s * 0.8f)
          exposureDelta += abs(twitch) * 0.25f * s
        }
        "dst_digital_glitch" -> {
          glitchTear = max(glitchTear, s)
          rgbSplit = max(rgbSplit, s * 0.7f)
          filmGrain = max(filmGrain, s * 0.5f)
        }
        "dst_feedback_tunnel" -> {
          feedbackTunnel = max(feedbackTunnel, s)
          echoTrails = max(echoTrails, s * 0.8f)
        }

        // 5. Colour Correction & Texture
        "cc_rgb_curves" -> {
          contrastMult *= (1f + 0.28f * s)
        }
        "cc_hsl" -> {
          saturationMult *= (1f + 0.35f * s)
        }
        "cc_wheels" -> {
          contrastMult *= (1f + 0.16f * s)
          exposureDelta += 0.10f * s
        }
        "cc_film_emulation" -> {
          contrastMult *= (1f + 0.22f * s)
          saturationMult *= (1f - 0.10f * s)
          vignette = max(vignette, s * 0.35f)
        }
        "cc_film_grain", "col_crt_scanlines" -> filmGrain = max(filmGrain, s)
        "cc_halftone" -> halftone = max(halftone, s)
        "cc_sharpen" -> {
          sharpen = max(sharpen, s)
          contrastMult *= (1f + 0.12f * s)
        }
        "cc_denoise" -> denoise = max(denoise, s)
        "cc_diffusion" -> {
          diffusion = max(diffusion, s)
          glow = max(glow, s * 0.45f)
        }
        "cc_vignette", "col_vignette" -> vignette = max(vignette, s)

        // 6. Transitions (intro ease window across first 35% of clip)
        "trn_spin" -> {
          val prog = (1f - (t / 0.35f).coerceIn(0f, 1f))
          val eased = prog * prog
          rotDeg += eased * 360f * s
          scaleMult *= (1f + eased * 0.25f * s)
        }
        "trn_zoom" -> {
          val prog = (1f - (t / 0.32f).coerceIn(0f, 1f))
          scaleMult *= (1f + prog * prog * 0.9f * s)
          motionBlur = max(motionBlur, prog * s)
        }
        "trn_whip" -> {
          val prog = (1f - (t / 0.28f).coerceIn(0f, 1f))
          tx += prog * prog * 240f * s
          motionBlur = max(motionBlur, prog * s)
        }
        "trn_glitch" -> {
          val prog = (1f - (t / 0.35f).coerceIn(0f, 1f))
          glitchTear = max(glitchTear, prog * s)
          rgbSplit = max(rgbSplit, prog * s)
        }
        "trn_mask_reveal" -> {
          val prog = (t / 0.35f).coerceIn(0f, 1f)
          maskRevealProgress = minOf(maskRevealProgress, prog.coerceAtLeast(1f - s))
        }
        "trn_flash_cut" -> {
          val decay = exp(-t * 8f)
          whiteFlash = max(whiteFlash, decay * s)
        }
        "trn_slide" -> {
          val prog = (1f - (t / 0.3f).coerceIn(0f, 1f))
          tx -= prog * prog * 220f * s
        }
        "trn_jaws" -> {
          val prog = (1f - (t / 0.32f).coerceIn(0f, 1f))
          jawsAmount = max(jawsAmount, prog * s)
        }
        "trn_noise_wipe" -> {
          val prog = (1f - (t / 0.38f).coerceIn(0f, 1f))
          opacityMult *= (1f - prog * 0.7f * s).coerceIn(0.1f, 1f)
          filmGrain = max(filmGrain, prog * s)
        }
        "trn_liquid" -> {
          val prog = (1f - (t / 0.38f).coerceIn(0f, 1f))
          ripple = max(ripple, prog * s)
          waveWarp = max(waveWarp, prog * s * 0.8f)
        }
        "fx_gaussian_blur", "fx_radial_blur", "fx_tilt_shift" -> {
          blurAmount = max(blurAmount, s * (0.65f + fx.secondaryParam * 0.35f))
          diffusion = max(diffusion, s * 0.35f)
        }
        "fx_anamorphic_lens", "fx_prism_lens" -> {
          opticalFlare = max(opticalFlare, s)
          lensFlareRing = max(lensFlareRing, s)
          rgbSplit = max(rgbSplit, if (fx.fxId == "fx_prism_lens") s * 0.65f else s * 0.25f)
        }
        "fx_teal_orange" -> {
          contrastMult *= (1f + 0.18f * s)
          saturationMult *= (1f + 0.22f * s)
          vignette = max(vignette, s * 0.3f)
        }
        "fx_anime_speedlines" -> speedLines = max(speedLines, s)
        "fx_sakura_particles", "fx_energy_particles" -> particles = max(particles, s)
        "fx_smoke_drift", "fx_atmospheric_fog" -> smokeFog = max(smokeFog, s)
        "fx_fire_embers", "fx_sparks_shower" -> {
          fireSparks = max(fireSparks, s)
          glow = max(glow, s * 0.45f)
        }
        "fx_lightning_arc", "fx_energy_static" -> {
          lightningBolts = max(lightningBolts, s)
          glow = max(glow, s * 0.4f)
        }
      }
    }

    // Also reflect enabled node-compiled FX for glow/flash/rgbSplit/vignette/scanlines in unified summary
    // when manual effects didn't cover them (preserving exact fallback parity)
    for (fx in enabledAll) {
      if (fx.sourceNodeId == null) continue
      val s = (fx.intensity * fx.opacity).coerceIn(0f, 1.5f)
      when (fx.fxId) {
        "lit_deep_glow" -> glow = max(glow, s * 0.7f)
        "lit_light_rays" -> lightRays = max(lightRays, s)
        "lit_white_flash" -> whiteFlash = max(whiteFlash, s * exp(-t * 4.5f))
        "lit_energy_burst" -> rgbFlash = max(rgbFlash, s * exp(-t * 4.5f))
        "dst_rgb_split" -> rgbSplit = max(rgbSplit, s)
        "dst_ripple" -> ripple = max(ripple, s)
        "dst_shockwave" -> shockwave = max(shockwave, s)
        "col_crt_scanlines" -> filmGrain = max(filmGrain, s)
        "col_vignette" -> vignette = max(vignette, s)
        "vel_echo_trails" -> echoTrails = max(echoTrails, s)
        "vel_motion_blur" -> motionBlur = max(motionBlur, s)
        "cc_diffusion" -> diffusion = max(diffusion, s)
        "cc_sharpen" -> sharpen = max(sharpen, s)
      }
    }

    // Merge Unified Character Impact Entrance Transition channels
    if (impact.isActive) {
      tx += impact.translateX
      ty += impact.translateY
      scaleMult *= impact.scaleMult
      rotDeg += impact.rotationDeg
      shockwave = max(shockwave, impact.shockwave)
      ripple = max(ripple, impact.ripple)
      whiteFlash = max(whiteFlash, impact.flash)
      glow = max(glow, impact.glow)
      particles = max(particles, impact.particles)
      motionBlur = max(motionBlur, impact.motionBlur)
    }

    // Merge Animated Overlay clip channels for unified export parity
    if (hasOverlay) {
      val ov = VantaOverlayLibraryCatalog.findById(clip.overlayPresetId)
      when (ov?.category) {
        OverlayLibraryCategory.SMOKE -> smokeFog = max(smokeFog, 0.85f)
        OverlayLibraryCategory.FIRE, OverlayLibraryCategory.SPARKS -> fireSparks = max(fireSparks, 0.9f)
        OverlayLibraryCategory.LIGHTNING -> lightningBolts = max(lightningBolts, 0.9f)
        OverlayLibraryCategory.DUST, OverlayLibraryCategory.PARTICLES,
        OverlayLibraryCategory.RAIN, OverlayLibraryCategory.SNOW -> particles = max(particles, 0.85f)
        OverlayLibraryCategory.ENERGY_AURAS -> animeAura = max(animeAura, 0.85f)
        OverlayLibraryCategory.LENS_FLARES, OverlayLibraryCategory.LIGHT_LEAKS -> {
          opticalFlare = max(opticalFlare, 0.8f)
          lensFlareRing = max(lensFlareRing, 0.8f)
        }
        OverlayLibraryCategory.GLITCHES -> {
          rgbSplit = max(rgbSplit, 0.65f)
          glitchTear = max(glitchTear, 0.7f)
        }
        OverlayLibraryCategory.FILM_GRAIN -> filmGrain = max(filmGrain, 0.85f)
        OverlayLibraryCategory.ANIME_EFFECTS -> speedLines = max(speedLines, 0.9f)
        null -> Unit
      }
    }

    return EvaluatedFxStackFrame(
      translateX = tx,
      translateY = ty,
      scaleMult = scaleMult.coerceIn(0.25f, 4.5f),
      rotationDeg = rotDeg,
      opacityMult = opacityMult.coerceIn(0f, 1f),
      glow = glow,
      deepGlow = deepGlow,
      animeAura = animeAura,
      whiteFlash = whiteFlash,
      rgbFlash = rgbFlash,
      lightRays = lightRays,
      opticalFlare = opticalFlare,
      rgbSplit = rgbSplit,
      ripple = ripple,
      shockwave = shockwave,
      waveWarp = waveWarp,
      glitchTear = glitchTear,
      feedbackTunnel = feedbackTunnel,
      filmGrain = filmGrain,
      halftone = halftone,
      diffusion = diffusion,
      sharpen = sharpen,
      denoise = denoise,
      motionBlur = motionBlur,
      echoTrails = echoTrails,
      vignette = vignette,
      jawsAmount = jawsAmount,
      maskRevealProgress = maskRevealProgress,
      exposureDelta = exposureDelta.coerceIn(-1.5f, 1.5f),
      contrastMult = contrastMult.coerceIn(0.3f, 2.2f),
      saturationMult = saturationMult.coerceIn(0f, 2.2f),
      particles = particles,
      smokeFog = smokeFog,
      fireSparks = fireSparks,
      lightningBolts = lightningBolts,
      speedLines = speedLines,
      blurAmount = blurAmount,
      lensFlareRing = lensFlareRing,
    )
  }
}
