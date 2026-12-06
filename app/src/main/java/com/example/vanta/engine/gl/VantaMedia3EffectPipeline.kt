package com.example.vanta.engine.gl

import android.graphics.Matrix
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.RgbFilter
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.CreativeFxEngine
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.nodes.NodeMotionEvaluator
import kotlin.math.abs

/**
 * Builds unified Media3 GPU Video Effects from a TimelineClip's Camera, Color,
 * Quality, Ripple, FX Stack, TikTok Anime FX, Node Motion Studio Graph,
 * Perspective Warp, Relighting, and Creative FX Studios so preview and export match.
 */
@OptIn(UnstableApi::class)
object VantaMedia3EffectPipeline {

  fun buildEffectsForClip(clip: TimelineClip): List<Effect> {
    val effects = mutableListOf<Effect>()
    val durationUs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L) * 1000L

    // 1. Unified Camera + Transform + Anime + Node Motion + CreativeFx + 4-Corner Perspective Warp
    val tr = clip.transform
    val rig = clip.camera
    val anime = clip.animeFx
    val cfx = clip.creativeFx
    val hasMotionNodes = clip.nodeGraph.nodes.any {
      !it.isBypassed && it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    val hasAnimeMotion = anime.introTransition != AnimeTransitionStyle.NONE ||
      anime.beatPulseStrength > 0.01f
    val hasCreativeMotion = cfx.zoom3d.enabled || cfx.autoShake.enabled ||
      cfx.autoParallax.enabled || cfx.impactStudio.enabled || clip.perspectiveWarp.enabled
    val hasDynamicTransform = tr.positionX != 0f || tr.positionY != 0f ||
      tr.scale != 1f || tr.rotationDeg != 0f ||
      rig.preset.name != "NONE" || rig.shakeIntensity > 0.001f ||
      rig.zoom != 1f || rig.panX != 0f || rig.panY != 0f || rig.rollDeg != 0f ||
      hasMotionNodes || hasAnimeMotion || hasCreativeMotion

    if (hasDynamicTransform) {
      effects += MatrixTransformation { presentationTimeUs ->
        val normT = (presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
        val cam = CameraEngine.evaluate(rig, normT, clip.speed)
        val nodeFrame = NodeMotionEvaluator.evaluate(clip.nodeGraph, normT)
        val animeFrame = TikTokAnimeEngine.evaluateAnimeFrame(clip, normT)
        val creativeFrame = CreativeFxEngine.evaluate(clip, normT)

        Matrix().apply {
          if (clip.perspectiveWarp.enabled) {
            val c = creativeFrame.perspectiveCorners
            val src = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
            val dst = floatArrayOf(
              c.topLeftX * 2f - 1f, 1f - c.topLeftY * 2f,
              c.topRightX * 2f - 1f, 1f - c.topRightY * 2f,
              c.bottomLeftX * 2f - 1f, 1f - c.bottomLeftY * 2f,
              c.bottomRightX * 2f - 1f, 1f - c.bottomRightY * 2f,
            )
            setPolyToPoly(src, 0, dst, 0, 4)
          }
          val totalScaleX = (tr.scale * cam.scale * nodeFrame.scaleX * nodeFrame.perspectiveScale *
            animeFrame.scaleMult * creativeFrame.scaleX).coerceIn(0.2f, 4.5f)
          val totalScaleY = (tr.scale * cam.scale * nodeFrame.scaleY * nodeFrame.perspectiveScale *
            animeFrame.scaleMult * creativeFrame.scaleY).coerceIn(0.2f, 4.5f)
          postScale(totalScaleX, totalScaleY)
          postRotate(
            tr.rotationDeg + cam.rollDeg + nodeFrame.rollZDeg +
              animeFrame.rotationDeltaDeg + creativeFrame.rotationDeg,
          )
          val nx = (tr.positionX + cam.translateX + nodeFrame.translateX +
            animeFrame.translateX + creativeFrame.translateX) / 540f
          val ny = -(tr.positionY + cam.translateY + nodeFrame.translateY +
            animeFrame.translateY + creativeFrame.translateY) / 540f
          postTranslate(nx, ny)
        }
      }
    }

    // 2. Color Studio + Relighting + Anime Manga/Flash + Node Motion Color Grading
    val col = clip.color
    val midNodeFrame = NodeMotionEvaluator.evaluate(clip.nodeGraph, 0.25f)
    val midAnimeFrame = TikTokAnimeEngine.evaluateAnimeFrame(clip, 0.08f)
    val compiledStack = NodeCompositorEngine.compileGraphToEffects(clip).filter { it.isEnabled }
    val flashBoost = maxOf(
      compiledStack
        .filter { it.fxId == "lit_white_flash" || it.fxId == "lit_energy_burst" }
        .maxOfOrNull { it.intensity * it.opacity } ?: 0f,
      midNodeFrame.whiteFlash,
      midNodeFrame.rgbFlash * 0.7f,
      midAnimeFrame.flashBoost * 0.65f,
    )
    val relightBoost = if (clip.relighting.enabled) {
      clip.relighting.exposureBoost * 0.3f + clip.relighting.shadowRecovery * 0.15f
    } else 0f

    val brightnessOffset = ((col.exposure + midNodeFrame.exposureDelta) * 0.25f +
      flashBoost * 0.35f + relightBoost - anime.vhsRetro * 0.04f).coerceIn(-0.9f, 0.9f)
    if (abs(brightnessOffset) > 0.01f) {
      effects += Brightness(brightnessOffset)
    }

    val impactContrast = if (cfx.impactStudio.enabled) 0.3f else 0f
    val contrastOffset = ((col.contrast * midNodeFrame.contrastMult * (1f + anime.mangaInk * 0.28f + impactContrast)) - 1.0f)
      .coerceIn(-0.8f, 0.95f)
    if (abs(contrastOffset) > 0.01f) {
      effects += Contrast(contrastOffset)
    }

    val effectiveSat = (col.saturation * midNodeFrame.saturationMult * (1f - anime.mangaInk * 0.35f)).coerceIn(0f, 2.2f)
    val satDelta = ((effectiveSat - 1.0f) * 100f + col.vibrance * 40f).coerceIn(-100f, 100f)
    val hueDelta = col.hueShift.coerceIn(-180f, 180f)
    if (abs(satDelta) > 0.5f || abs(hueDelta) > 0.5f) {
      effects += HslAdjustment.Builder()
        .adjustSaturation(satDelta)
        .adjustHue(hueDelta)
        .build()
    }

    if (effectiveSat <= 0.02f) {
      effects += RgbFilter.createGrayscaleFilter()
    }

    // 3. Custom OpenGL ES 2.0 Shader Program for Glitch, Light Leak, Impact Invert, Ripple, Borders, Relight
    val customGl = VantaGlFrameEffect(clip)
    if (!customGl.isNoOp(1920, 1080)) {
      effects += customGl
    }

    return effects
  }
}
