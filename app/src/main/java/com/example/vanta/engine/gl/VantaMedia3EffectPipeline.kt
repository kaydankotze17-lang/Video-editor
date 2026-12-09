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
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.fx.CreativeFxEngine
import com.example.vanta.engine.fx.VantaFxStackEvaluator
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.nodes.NodeMotionEvaluator
import com.example.vanta.engine.timeline.TimelineEngine
import kotlin.math.abs

data class ExportTransformSample(
  val translateX: Float,
  val translateY: Float,
  val scaleX: Float,
  val scaleY: Float,
  val rotationDeg: Float,
)

/**
 * Builds unified Media3 GPU Video Effects from a TimelineClip's Keyframes, Camera, Color,
 * Quality, Ripple, FX Stack, TikTok Anime FX, Node Motion Studio Graph,
 * Perspective Warp, Relighting, and Creative FX Studios so preview and export match.
 */
@OptIn(UnstableApi::class)
object VantaMedia3EffectPipeline {

  fun hasDynamicTransform(clip: TimelineClip): Boolean {
    val tr = clip.transform
    val rig = clip.camera
    val anime = clip.animeFx
    val cfx = clip.creativeFx
    val hasMotionKeyframes = clip.keyframes.any {
      it.property == KeyframedProperty.POSITION_X ||
        it.property == KeyframedProperty.POSITION_Y ||
        it.property == KeyframedProperty.SCALE ||
        it.property == KeyframedProperty.ROTATION ||
        it.property == KeyframedProperty.CAMERA_PAN_X ||
        it.property == KeyframedProperty.CAMERA_PAN_Y ||
        it.property == KeyframedProperty.CAMERA_ZOOM ||
        it.property == KeyframedProperty.CAMERA_ROLL ||
        it.property == KeyframedProperty.CAMERA_PITCH ||
        it.property == KeyframedProperty.CAMERA_YAW ||
        it.property == KeyframedProperty.EFFECT_INTENSITY
    }
    val hasMotionNodes = clip.nodeGraph.nodes.any {
      !it.isBypassed && it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    val hasMotionFx = clip.effects.any {
      it.isEnabled && (it.fxId.startsWith("cam_") || it.fxId.startsWith("trn_") ||
        it.fxId.startsWith("vel_") || it.fxId == "dst_twitch")
    }
    val hasAnimeMotion = anime.introTransition != AnimeTransitionStyle.NONE ||
      anime.beatPulseStrength > 0.01f
    val hasCreativeMotion = cfx.zoom3d.enabled || cfx.autoShake.enabled ||
      cfx.autoParallax.enabled || cfx.impactStudio.enabled || clip.perspectiveWarp.enabled ||
      clip.visualComp.filmGateWeaveEnabled ||
      clip.physics.rigidBodyEnabled || clip.physics.springEnabled ||
      clip.physics.pathDeformEnabled || clip.physics.meshWarpEnabled ||
      clip.physics.liquidMorphEnabled || clip.physics.preset != com.example.vanta.core.model.PhysicsPreset.NONE
    return hasMotionKeyframes ||
      tr.positionX != 0f || tr.positionY != 0f ||
      tr.scale != 1f || tr.rotationDeg != 0f ||
      rig.preset.name != "NONE" || rig.shakeIntensity > 0.001f ||
      rig.zoom != 1f || rig.panX != 0f || rig.panY != 0f || rig.rollDeg != 0f ||
      hasMotionNodes || hasMotionFx || hasAnimeMotion || hasCreativeMotion
  }

  fun evaluateExportTransformAtNormT(clip: TimelineClip, normT: Float): ExportTransformSample {
    val t = normT.coerceIn(0f, 1f)
    val relTick = (t * clip.timelineDurationTicks.toFloat()).toLong()
    val timelineTick = clip.timelineStartTicks + relTick

    val kfPosX = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.POSITION_X, timelineTick)
    val kfPosY = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.POSITION_Y, timelineTick)
    val kfScale = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.SCALE, timelineTick)
    val kfRot = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.ROTATION, timelineTick)

    val effectiveCamera = clip.camera.copy(
      panX = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CAMERA_PAN_X, timelineTick),
      panY = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CAMERA_PAN_Y, timelineTick),
      zoom = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CAMERA_ZOOM, timelineTick),
      rollDeg = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CAMERA_ROLL, timelineTick),
      pitchXDeg = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CAMERA_PITCH, timelineTick),
      yawYDeg = TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CAMERA_YAW, timelineTick),
    )
    val cam = CameraEngine.evaluate(effectiveCamera, t, clip.speed)
    val nodeFrame = NodeMotionEvaluator.evaluate(clip.nodeGraph, t)
    val animeFrame = TikTokAnimeEngine.evaluateAnimeFrame(clip, t)
    val creativeFrame = CreativeFxEngine.evaluate(clip, t)
    val fxStack = VantaFxStackEvaluator.evaluate(clip, t)
    val nmComp = com.example.vanta.engine.fx.VisualCompositionEngine.evaluateFrame(clip, timelineTick)
    val phys = nmComp.physics

    val totalScaleX = (kfScale * cam.scale * nodeFrame.scaleX * nodeFrame.perspectiveScale *
      animeFrame.scaleMult * creativeFrame.scaleX * fxStack.scaleMult * phys.scaleX).coerceIn(0.2f, 4.5f)
    val totalScaleY = (kfScale * cam.scale * nodeFrame.scaleY * nodeFrame.perspectiveScale *
      animeFrame.scaleMult * creativeFrame.scaleY * fxStack.scaleMult * phys.scaleY).coerceIn(0.2f, 4.5f)
    val totalRot = kfRot + cam.rollDeg + nodeFrame.rollZDeg +
      animeFrame.rotationDeltaDeg + creativeFrame.rotationDeg + fxStack.rotationDeg +
      nmComp.gateWeaveRollDeg + phys.rotationDeg
    val totalTx = kfPosX + cam.translateX + nodeFrame.translateX +
      animeFrame.translateX + creativeFrame.translateX + fxStack.translateX +
      nmComp.gateWeaveOffsetX + phys.offsetXNorm * 540f
    val totalTy = kfPosY + cam.translateY + nodeFrame.translateY +
      animeFrame.translateY + creativeFrame.translateY + fxStack.translateY +
      nmComp.gateWeaveOffsetY + phys.offsetYNorm * 540f

    return ExportTransformSample(
      translateX = totalTx,
      translateY = totalTy,
      scaleX = totalScaleX,
      scaleY = totalScaleY,
      rotationDeg = totalRot,
    )
  }

  fun buildEffectsForClip(clip: TimelineClip): List<Effect> {
    val effects = mutableListOf<Effect>()
    val durationUs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L) * 1000L

    // 1. Unified Keyframes + Camera + Transform + Anime + Node Motion + FX Stack + CreativeFx + 4-Corner Perspective Warp
    if (hasDynamicTransform(clip)) {
      effects += MatrixTransformation { presentationTimeUs ->
        val normT = (presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
        val sample = evaluateExportTransformAtNormT(clip, normT)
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
          postScale(sample.scaleX, sample.scaleY)
          postRotate(sample.rotationDeg)
          val nx = sample.translateX / 540f
          val ny = -sample.translateY / 540f
          postTranslate(nx, ny)
        }
      }
    }

    // 2. Color Studio + Keyframed Color + FX Stack Color + Node Motion Color Grading
    val col = clip.color
    val anime = clip.animeFx
    val cfx = clip.creativeFx
    val hasDynamicColor = clip.keyframes.any {
      it.property == KeyframedProperty.EXPOSURE ||
        it.property == KeyframedProperty.CONTRAST ||
        it.property == KeyframedProperty.SATURATION
    } || clip.nodeGraph.nodes.any {
      !it.isBypassed && it.type in setOf(
        CompositorNodeType.COLOR_CORRECTION,
        CompositorNodeType.GRADIENT_MAP,
        CompositorNodeType.SHARPEN,
      )
    } || clip.effects.any {
      it.isEnabled && (it.fxId.startsWith("cc_") || it.fxId == "lit_flicker" || it.fxId == "lit_neon_glow")
    } || clip.animeExt.celShadingEnabled || clip.animeExt.silhouetteModeEnabled ||
      clip.animeExt.realtimeStyliserEnabled || clip.colorExt.broadcastSafeRec709 ||
      clip.colorExt.selectiveColorEnabled

    if (!hasDynamicColor) {
      val midAnimeFrame = TikTokAnimeEngine.evaluateAnimeFrame(clip, 0.08f)
      val relightBoost = if (clip.relighting.enabled) {
        clip.relighting.exposureBoost * 0.3f + clip.relighting.shadowRecovery * 0.15f
      } else 0f
      val brightnessOffset = (col.exposure * 0.25f +
        midAnimeFrame.flashBoost * 0.2f + relightBoost - anime.vhsRetro * 0.04f).coerceIn(-0.9f, 0.9f)
      if (abs(brightnessOffset) > 0.01f) {
        effects += Brightness(brightnessOffset)
      }

      val impactContrast = if (cfx.impactStudio.enabled) 0.3f else 0f
      val contrastOffset = ((col.contrast * (1f + anime.mangaInk * 0.28f + impactContrast)) - 1.0f)
        .coerceIn(-0.8f, 0.95f)
      if (abs(contrastOffset) > 0.01f) {
        effects += Contrast(contrastOffset)
      }

      val effectiveSat = (col.saturation * (1f - anime.mangaInk * 0.35f)).coerceIn(0f, 2.2f)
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
    } else {
      // Hue shift and vibrance are handled cleanly via HSL when dynamic exposure/contrast/sat run in GL
      val hueDelta = col.hueShift.coerceIn(-180f, 180f)
      val vibDelta = (col.vibrance * 40f).coerceIn(-100f, 100f)
      if (abs(hueDelta) > 0.5f || abs(vibDelta) > 0.5f) {
        effects += HslAdjustment.Builder()
          .adjustSaturation(vibDelta)
          .adjustHue(hueDelta)
          .build()
      }
    }

    // 3. Custom OpenGL ES 2.0 Shader Program for per-frame Keyframed Color/Opacity, Glitch,
    // Glow, Flash, Vignette, Halftone, Light Rays, Ripple, Borders, Relight
    val customGl = VantaGlFrameEffect(clip, handleDynamicColorInGl = hasDynamicColor)
    if (!customGl.isNoOp(1920, 1080)) {
      effects += customGl
    }

    return effects
  }
}
