package com.example.vanta.engine.gl

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.fx.CreativeFxEngine
import com.example.vanta.engine.fx.MaskEvaluator
import com.example.vanta.engine.fx.VantaFxStackEvaluator
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.engine.nodes.NodeMotionEvaluator
import com.example.vanta.engine.timeline.TimelineEngine
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

/**
 * Custom OpenGL ES 2.0 Shader Program for Media3 Transformer export so Creative Effects,
 * Keyframed Opacity/Exposure/Contrast/Saturation, FX Explorer items, and Node Motion
 * Visual FX render inside exported MP4 frames matching the live Compose preview.
 */
@OptIn(UnstableApi::class)
class VantaGlFrameEffect(
  private val clip: TimelineClip,
  private val handleDynamicColorInGl: Boolean = false,
) : GlEffect {

  override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
    return VantaGlFrameShaderProgram(clip, useHdr, handleDynamicColorInGl)
  }

  override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
    val c = clip.creativeFx
    val hasColorOrOpacityKeyframes = clip.keyframes.any {
      it.property == KeyframedProperty.OPACITY ||
        it.property == KeyframedProperty.EXPOSURE ||
        it.property == KeyframedProperty.CONTRAST ||
        it.property == KeyframedProperty.SATURATION
    }
    val hasOpacityFade = clip.transform.opacity < 0.995f
    val hasEnabledFx = clip.effects.any { it.isEnabled }
    val hasVisualNodes = clip.nodeGraph.nodes.any {
      !it.isBypassed && it.type != CompositorNodeType.FOOTAGE_INPUT && it.type != CompositorNodeType.OUTPUT
    }
    val anyActive = handleDynamicColorInGl ||
      hasColorOrOpacityKeyframes ||
      hasOpacityFade ||
      hasEnabledFx ||
      hasVisualNodes ||
      c.glitchStudio.enabled ||
      c.lightLeak.enabled ||
      c.impactStudio.enabled ||
      c.liquidTransition.enabled ||
      c.dynamicBorder.enabled ||
      clip.ripple.enabled ||
      clip.relighting.enabled ||
      clip.animeFx.impactInvert > 0.01f ||
      clip.animeFx.auraIntensity > 0.01f ||
      clip.animeFx.vhsRetro > 0.04f ||
      clip.animeFx.letterboxRatio > 0.01f ||
      clip.animeFx.mangaInk > 0.04f ||
      clip.visualComp.ssrEnabled ||
      clip.visualComp.volumetricFogEnabled ||
      clip.visualComp.godRaysEnabled ||
      clip.visualComp.anamorphicFlareEnabled ||
      clip.visualComp.lensFlareEnabled ||
      clip.visualComp.chromaticLightingEnabled ||
      clip.animeExt.celShadingEnabled ||
      clip.animeExt.silhouetteModeEnabled ||
      clip.animeExt.spotlightEnabled ||
      clip.animeExt.mangaPanelModeEnabled ||
      clip.animeExt.edgeGlowEnabled ||
      clip.animeExt.characterOutlineEnabled ||
      clip.colorExt.filmGrainIntensity > 0.02f ||
      clip.colorExt.broadcastSafeRec709 ||
      clip.maskPolygon.enabled ||
      clip.maskPolygon.backgroundRemovalEnabled ||
      clip.characterImpact.enabled ||
      !clip.overlayPresetId.isNullOrBlank()
    return !anyActive
  }
}

@OptIn(UnstableApi::class)
private class VantaGlFrameShaderProgram(
  private val clip: TimelineClip,
  useHdr: Boolean,
  private val handleDynamicColorInGl: Boolean,
) : BaseGlShaderProgram(useHdr, 1) {

  private val durationUs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L) * 1000L
  private val compiledEffects = NodeCompositorEngine.compileGraphToEffects(clip)

  private val glProgram: GlProgram = GlProgram(
    VERTEX_SHADER,
    FRAGMENT_SHADER,
  ).apply {
    setBufferAttribute(
      "aFramePosition",
      GlUtil.getNormalizedCoordinateBounds(),
      GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
    )
  }

  override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

  override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
    val normT = (presentationTimeUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 1f)
    val relTick = (normT * clip.timelineDurationTicks.toFloat()).toLong()
    val timelineTick = clip.timelineStartTicks + relTick

    val eval = CreativeFxEngine.evaluate(clip, normT)
    val nodeFrame = NodeMotionEvaluator.evaluate(clip.nodeGraph, normT)
    val animeFrame = TikTokAnimeEngine.evaluateAnimeFrame(clip, normT)
    val fxStack = VantaFxStackEvaluator.evaluate(clip, normT, compiledEffects)

    val nmEval = com.example.vanta.engine.fx.VisualCompositionEngine.evaluateFrame(clip, timelineTick)

    val opacity = (TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.OPACITY, timelineTick) *
      nodeFrame.opacity * fxStack.opacityMult).coerceIn(0f, 1f)

    val (exposureGain, contrastMult, saturationMult) = if (handleDynamicColorInGl) {
      val expStops = (TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.EXPOSURE, timelineTick) +
        nodeFrame.exposureDelta + fxStack.exposureDelta).coerceIn(-2f, 2f)
      val con = (TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.CONTRAST, timelineTick) *
        nodeFrame.contrastMult * fxStack.contrastMult * nmEval.effectiveContrastBoost *
        (1f + clip.animeFx.mangaInk * 0.25f) + eval.impactContrastBoost).coerceIn(0.2f, 2.4f)
      val sat = (TimelineEngine.evaluateBaseKeyframedValue(clip, KeyframedProperty.SATURATION, timelineTick) *
        nodeFrame.saturationMult * fxStack.saturationMult * nmEval.effectiveSaturationBoost *
        (1f - clip.animeFx.mangaInk * 0.35f)).coerceIn(0f, 2.2f)
      Triple(2f.pow(expStops), con, sat)
    } else {
      Triple(1f, nmEval.effectiveContrastBoost, nmEval.effectiveSaturationBoost)
    }

    val rgbSplit = maxOf(
      eval.rgbSplitPx / 540f,
      fxStack.rgbSplit * 0.025f,
      nodeFrame.rgbSplit * 0.025f,
      nodeFrame.chromaticAberration * 0.02f,
      animeFrame.glitchTear * 0.02f,
      if (clip.visualComp.chromaticLightingEnabled) clip.visualComp.chromaticLightIntensity * 0.02f else 0f,
    ).coerceIn(0f, 0.05f)

    val scanlines = maxOf(
      eval.scanlineAlpha,
      fxStack.filmGrain * 0.6f,
      nodeFrame.filmGrain * 0.6f,
      clip.animeFx.vhsRetro * 0.7f,
    ).coerceIn(0f, 0.85f)

    val tear = maxOf(
      eval.horizontalTearAmount * 0.03f,
      fxStack.glitchTear * 0.025f,
      animeFrame.glitchTear * 0.02f,
    ).coerceIn(0f, 0.05f)

    val rippleVal = maxOf(
      if (clip.ripple.enabled) clip.ripple.strength else 0f,
      eval.liquidDistortion * eval.liquidMorphProgress,
      fxStack.ripple,
      fxStack.shockwave,
      fxStack.waveWarp * 0.8f,
      nodeFrame.rippleAmount,
      nodeFrame.shockwaveAmount,
    ).coerceIn(0f, 1f)

    val flashVal = maxOf(
      eval.impactFlashAlpha,
      fxStack.whiteFlash,
      fxStack.rgbFlash * 0.75f,
      nodeFrame.whiteFlash,
      nodeFrame.rgbFlash * 0.75f,
      animeFrame.flashBoost,
    ).coerceIn(0f, 1f)

    val glowVal = maxOf(
      fxStack.glow,
      fxStack.deepGlow,
      fxStack.diffusion * 0.5f,
      nodeFrame.glowAmount,
      nodeFrame.deepGlowAmount,
      if (clip.visualComp.ssrEnabled) clip.visualComp.ssrIntensity * 0.45f else 0f,
    ).coerceIn(0f, 1f)

    val vignetteVal = maxOf(
      fxStack.vignette,
      nodeFrame.vignette,
      nodeFrame.maskAmount * 0.85f,
      clip.animeFx.mangaInk * 0.45f,
      if (clip.animeExt.spotlightEnabled) 0.58f else 0f,
    ).coerceIn(0f, 1f)

    val halftoneVal = maxOf(
      fxStack.halftone,
      nodeFrame.halftoneAmount,
      clip.animeFx.mangaInk * 0.45f,
      if (clip.animeExt.mangaPanelModeEnabled) 0.35f else 0f,
    ).coerceIn(0f, 1f)

    val raysVal = maxOf(
      fxStack.lightRays,
      fxStack.opticalFlare,
      fxStack.lensFlareRing * 0.7f,
      nodeFrame.lightRays,
      if (clip.visualComp.godRaysEnabled) clip.visualComp.godRayIntensity else 0f,
      if (clip.visualComp.anamorphicFlareEnabled) clip.visualComp.anamorphicIntensity * 0.75f else 0f,
    ).coerceIn(0f, 1f)

    val borderVal = maxOf(
      if (clip.creativeFx.dynamicBorder.enabled) eval.dynamicBorderAlpha else 0f,
      if (clip.animeExt.edgeGlowEnabled || clip.animeExt.characterOutlineEnabled) 0.82f else 0f,
    ).coerceIn(0f, 1f)

    glProgram.use()
    glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
    glProgram.setFloatUniform("uTime", normT)
    glProgram.setFloatUniform("uOpacity", opacity)
    glProgram.setFloatUniform("uExposureGain", exposureGain)
    glProgram.setFloatUniform("uContrast", contrastMult)
    glProgram.setFloatUniform("uSaturation", saturationMult)
    glProgram.setFloatUniform("uRgbSplit", rgbSplit)
    glProgram.setFloatUniform("uScanlines", scanlines)
    glProgram.setFloatUniform("uTear", tear)
    glProgram.setFloatUniform("uRipple", rippleVal)
    glProgram.setFloatUniform(
      "uLeakAlpha",
      maxOf(
        eval.lightLeakAlpha,
        fxStack.fireSparks * 0.45f,
        fxStack.lightningBolts * 0.4f,
        if (clip.visualComp.lensFlareEnabled) clip.visualComp.lensFlareIntensity * 0.55f else 0f,
      ),
    )
    glProgram.setFloatsUniform("uLeakOrigin", floatArrayOf(eval.lightLeakSourceX, eval.lightLeakSourceY))
    glProgram.setFloatUniform("uInvert", maxOf(eval.impactInvertAmount, clip.animeFx.impactInvert, animeFrame.invertPulse).coerceIn(0f, 1f))
    glProgram.setFloatUniform("uFlash", flashVal)
    glProgram.setFloatUniform("uGlow", glowVal)
    glProgram.setFloatUniform("uVignette", vignetteVal)
    glProgram.setFloatUniform("uHalftone", halftoneVal)
    glProgram.setFloatUniform("uLightRays", raysVal)
    glProgram.setFloatUniform("uLetterbox", (clip.animeFx.letterboxRatio * 0.16f).coerceIn(0f, 0.22f))
    glProgram.setFloatUniform("uBorder", borderVal)
    glProgram.setFloatUniform("uRelight", if (clip.relighting.enabled) clip.relighting.foregroundLightBoost else 0f)
    glProgram.setFloatUniform("uGrain", maxOf(clip.colorExt.filmGrainIntensity, fxStack.particles * 0.35f).coerceIn(0f, 1f))
    glProgram.setFloatUniform("uCelBands", if (clip.animeExt.celShadingEnabled) clip.animeExt.celBands.toFloat().coerceIn(2f, 8f) else 0f)
    glProgram.setFloatUniform(
      "uFog",
      maxOf(if (clip.visualComp.volumetricFogEnabled) clip.visualComp.fogDensity else 0f, fxStack.smokeFog).coerceIn(0f, 1f),
    )
    glProgram.setFloatUniform("uRec709Safe", if (clip.colorExt.broadcastSafeRec709) 1f else 0f)
    val evalMask = MaskEvaluator.evaluateMask(clip.maskPolygon, relTick)
    glProgram.setFloatUniform("uMaskEnabled", if (evalMask.enabled) 1f else 0f)
    glProgram.setFloatUniform(
      "uMaskEllipse",
      if (evalMask.shapeMode == com.example.vanta.core.model.MaskShapeMode.ELLIPSE || evalMask.backgroundRemovalEnabled) 1f else 0f,
    )
    glProgram.setFloatsUniform("uMaskCenter", floatArrayOf(evalMask.centerX, evalMask.centerY))
    glProgram.setFloatsUniform("uMaskHalfSize", floatArrayOf(evalMask.halfWidth, evalMask.halfHeight))
    glProgram.setFloatUniform("uMaskFeather", evalMask.feather.coerceIn(0.005f, 0.35f))
    glProgram.setFloatUniform("uMaskInvert", if (evalMask.inverted) 1f else 0f)
    glProgram.bindAttributesAndUniforms()
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    GlUtil.checkGlError()
  }

  override fun release() {
    super.release()
    runCatching { glProgram.delete() }
  }

  companion object {
    private const val VERTEX_SHADER = """
      attribute vec4 aFramePosition;
      varying vec2 vTexSamplingCoord;
      void main() {
        gl_Position = aFramePosition;
        vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
      }
    """

    private const val FRAGMENT_SHADER = """
      precision mediump float;
      uniform sampler2D uTexSampler;
      varying vec2 vTexSamplingCoord;
      uniform float uTime;
      uniform float uOpacity;
      uniform float uExposureGain;
      uniform float uContrast;
      uniform float uSaturation;
      uniform float uRgbSplit;
      uniform float uScanlines;
      uniform float uTear;
      uniform float uRipple;
      uniform float uLeakAlpha;
      uniform vec2 uLeakOrigin;
      uniform float uInvert;
      uniform float uFlash;
      uniform float uGlow;
      uniform float uVignette;
      uniform float uHalftone;
      uniform float uLightRays;
      uniform float uLetterbox;
      uniform float uBorder;
      uniform float uRelight;
      uniform float uGrain;
      uniform float uCelBands;
      uniform float uFog;
      uniform float uRec709Safe;
      uniform float uMaskEnabled;
      uniform float uMaskEllipse;
      uniform vec2 uMaskCenter;
      uniform vec2 uMaskHalfSize;
      uniform float uMaskFeather;
      uniform float uMaskInvert;

      void main() {
        vec2 uv = vTexSamplingCoord;
        if (uLetterbox > 0.002 && (uv.y < uLetterbox || uv.y > 1.0 - uLetterbox)) {
          gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
          return;
        }
        if (uRipple > 0.001) {
          vec2 d = uv - vec2(0.5, 0.5);
          float dist = length(d);
          float wave = sin(dist * 24.0 - uTime * 12.0) * 0.015 * uRipple;
          uv += normalize(d + vec2(0.0001)) * wave;
        }
        if (uTear > 0.0005) {
          float band = step(0.86, sin(uv.y * 42.0 + uTime * 35.0));
          uv.x += band * uTear * sin(uTime * 60.0);
        }
        vec2 cUv = clamp(uv, vec2(0.0), vec2(1.0));
        float r = texture2D(uTexSampler, clamp(cUv + vec2(uRgbSplit, 0.0), 0.0, 1.0)).r;
        float g = texture2D(uTexSampler, cUv).g;
        float b = texture2D(uTexSampler, clamp(cUv - vec2(uRgbSplit, 0.0), 0.0, 1.0)).b;
        vec3 col = vec3(r, g, b);

        // Per-frame keyframed / dynamic exposure, contrast, saturation
        col *= uExposureGain;
        col = (col - vec3(0.5)) * uContrast + vec3(0.5);
        float luma = dot(clamp(col, 0.0, 1.0), vec3(0.299, 0.587, 0.114));
        col = mix(vec3(luma), col, uSaturation);

        if (uGlow > 0.01) {
          float centerMask = 1.0 - smoothstep(0.0, 0.72, length(uv - vec2(0.5)));
          col += col * (uGlow * 0.35) + vec3(1.0) * (uGlow * 0.14 * centerMask);
        }
        if (uLightRays > 0.01) {
          float ray = pow(max(0.0, 1.0 - abs((uv.x + uv.y * 0.3) - (0.35 + uTime * 0.15))), 4.0);
          col += vec3(1.0, 0.96, 0.88) * (ray * uLightRays * 0.32);
        }
        if (uHalftone > 0.01) {
          vec2 cell = fract(uv * 28.0) - vec2(0.5);
          float dotMask = step(0.32 - uHalftone * 0.14, length(cell));
          col *= mix(0.75, 1.0, dotMask);
        }
        if (uScanlines > 0.01) {
          float scan = 1.0 - uScanlines * 0.35 * step(0.5, fract(uv.y * 180.0));
          col *= scan;
        }
        if (uRelight > 0.01) {
          float radial = 1.0 - smoothstep(0.0, 0.75, length(uv - vec2(0.5, 0.45)));
          col += vec3(0.95, 0.88, 0.78) * (uRelight * 0.25 * radial);
        }
        if (uLeakAlpha > 0.01) {
          float ld = 1.0 - smoothstep(0.0, 0.75, length(uv - uLeakOrigin));
          col += vec3(1.0, 0.55, 0.22) * (ld * uLeakAlpha * 0.8);
        }
        if (uInvert > 0.01) {
          col = mix(col, vec3(1.0) - col, uInvert);
        }
        col += vec3(uFlash);
        if (uVignette > 0.01) {
          float vDist = smoothstep(0.35, 0.92, length(uv - vec2(0.5)));
          col *= (1.0 - vDist * uVignette * 0.78);
        }
        if (uBorder > 0.01) {
          float edge = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
          float glow = 1.0 - smoothstep(0.0, 0.025, edge);
          col = mix(col, vec3(0.30, 0.56, 1.0), glow * uBorder);
        }
        if (uCelBands > 1.5) {
          col = floor(clamp(col, 0.0, 1.0) * uCelBands + 0.5) / uCelBands;
        }
        if (uFog > 0.01) {
          float fogFactor = smoothstep(0.15, 1.0, uv.y) * uFog * 0.42;
          col = mix(col, vec3(0.62, 0.72, 0.85), fogFactor);
        }
        if (uGrain > 0.01) {
          float rnd = fract(sin(dot(uv + vec2(uTime), vec2(12.9898, 78.233))) * 43758.5453);
          col += (rnd - 0.5) * (uGrain * 0.14);
        }
        col *= uOpacity;
        if (uMaskEnabled > 0.5) {
          vec2 mNorm = (uv - uMaskCenter) / max(vec2(0.02), uMaskHalfSize);
          float dist = (uMaskEllipse > 0.5) ? length(mNorm) : max(abs(mNorm.x), abs(mNorm.y));
          float edge = 1.0 - smoothstep(1.0 - uMaskFeather, 1.0 + uMaskFeather, dist);
          float maskAlpha = (uMaskInvert > 0.5) ? (1.0 - edge) : edge;
          col *= maskAlpha;
        }
        vec3 clamped = clamp(col, 0.0, 1.0);
        if (uRec709Safe > 0.5) {
          clamped = clamp(clamped, vec3(16.0 / 255.0), vec3(235.0 / 255.0));
        }
        gl_FragColor = vec4(clamped, 1.0);
      }
    """
  }
}
