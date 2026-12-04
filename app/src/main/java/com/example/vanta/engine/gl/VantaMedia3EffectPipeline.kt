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
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.nodes.NodeMotionEvaluator
import kotlin.math.abs

/**
 * Builds unified Media3 GPU Video Effects from a TimelineClip's Camera, Color,
 * Quality, Ripple, FX Stack, and Node Motion Studio Graph so preview and export use the same math.
 */
@OptIn(UnstableApi::class)
object VantaMedia3EffectPipeline {

  fun buildEffectsForClip(clip: TimelineClip): List<Effect> {
    val effects = mutableListOf<Effect>()
    val durationUs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L) * 1000L

    // 1. Unified Camera + Transform + Node Motion MatrixTransformation (evaluated per presentationTimeUs)
    val tr = clip.transform
    val rig = clip.camera
    val hasMotionNodes = clip.nodeGraph.nodes.any {
      !it.isBypassed && it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    val hasDynamicTransform = tr.positionX != 0f || tr.positionY != 0f ||
      tr.scale != 1f || tr.rotationDeg != 0f ||
      rig.preset.name != "NONE" || rig.shakeIntensity > 0.001f ||
      rig.zoom != 1f || rig.panX != 0f || rig.panY != 0f || rig.rollDeg != 0f ||
      hasMotionNodes

    if (hasDynamicTransform) {
      effects += MatrixTransformation { presentationTimeUs ->
        val normT = (presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
        val cam = CameraEngine.evaluate(rig, normT, clip.speed)
        val nodeFrame = NodeMotionEvaluator.evaluate(clip.nodeGraph, normT)
        Matrix().apply {
          val totalScaleX = (tr.scale * cam.scale * nodeFrame.scaleX * nodeFrame.perspectiveScale).coerceIn(0.2f, 4.5f)
          val totalScaleY = (tr.scale * cam.scale * nodeFrame.scaleY * nodeFrame.perspectiveScale).coerceIn(0.2f, 4.5f)
          postScale(totalScaleX, totalScaleY)
          postRotate(tr.rotationDeg + cam.rollDeg + nodeFrame.rollZDeg)
          val nx = (tr.positionX + cam.translateX + nodeFrame.translateX) / 540f
          val ny = -(tr.positionY + cam.translateY + nodeFrame.translateY) / 540f
          postTranslate(nx, ny)
        }
      }
    }

    // 2. Color Studio + Node Motion Color / Flash Grading
    val col = clip.color
    val midNodeFrame = NodeMotionEvaluator.evaluate(clip.nodeGraph, 0.25f)
    val compiledStack = NodeCompositorEngine.compileGraphToEffects(clip).filter { it.isEnabled }
    val flashBoost = maxOf(
      compiledStack
        .filter { it.fxId == "lit_white_flash" || it.fxId == "lit_energy_burst" }
        .maxOfOrNull { it.intensity * it.opacity } ?: 0f,
      midNodeFrame.whiteFlash,
      midNodeFrame.rgbFlash * 0.7f,
    )

    val brightnessOffset = ((col.exposure + midNodeFrame.exposureDelta) * 0.25f + flashBoost * 0.35f).coerceIn(-0.9f, 0.9f)
    if (abs(brightnessOffset) > 0.01f) {
      effects += Brightness(brightnessOffset)
    }

    val contrastOffset = ((col.contrast * midNodeFrame.contrastMult) - 1.0f).coerceIn(-0.8f, 0.95f)
    if (abs(contrastOffset) > 0.01f) {
      effects += Contrast(contrastOffset)
    }

    val satDelta = (((col.saturation * midNodeFrame.saturationMult) - 1.0f) * 100f + col.vibrance * 40f).coerceIn(-100f, 100f)
    val hueDelta = col.hueShift.coerceIn(-180f, 180f)
    if (abs(satDelta) > 0.5f || abs(hueDelta) > 0.5f) {
      effects += HslAdjustment.Builder()
        .adjustSaturation(satDelta)
        .adjustHue(hueDelta)
        .build()
    }

    // 3. Grayscale / Film fallback if saturation is 0
    if (col.saturation * midNodeFrame.saturationMult <= 0.02f) {
      effects += RgbFilter.createGrayscaleFilter()
    }

    return effects
  }
}
