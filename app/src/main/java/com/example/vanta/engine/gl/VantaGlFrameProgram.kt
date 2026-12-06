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
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.fx.CreativeFxEngine

/**
 * Custom OpenGL ES 2.0 Shader Program for Media3 Transformer export so Creative Effects
 * (RGB split / Glitch tears / Ripple distortion / Light leaks / Impact Invert & Flash / Dynamic Borders / Relighting)
 * render inside exported MP4 frames cleanly matching the live Compose preview.
 */
@OptIn(UnstableApi::class)
class VantaGlFrameEffect(
  private val clip: TimelineClip,
) : GlEffect {

  override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
    return VantaGlFrameShaderProgram(clip, useHdr)
  }

  override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
    val c = clip.creativeFx
    val anyActive = c.glitchStudio.enabled ||
      c.lightLeak.enabled ||
      c.impactStudio.enabled ||
      c.liquidTransition.enabled ||
      c.dynamicBorder.enabled ||
      clip.ripple.enabled ||
      clip.relighting.enabled ||
      clip.animeFx.impactInvert > 0.01f
    return !anyActive
  }
}

@OptIn(UnstableApi::class)
private class VantaGlFrameShaderProgram(
  private val clip: TimelineClip,
  useHdr: Boolean,
) : BaseGlShaderProgram(useHdr, 1) {

  private val durationUs = Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L) * 1000L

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
    val eval = CreativeFxEngine.evaluate(clip, normT)

    glProgram.use()
    glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
    glProgram.setFloatUniform("uTime", normT)
    glProgram.setFloatUniform("uRgbSplit", (eval.rgbSplitPx / 540f).coerceIn(0f, 0.05f))
    glProgram.setFloatUniform("uScanlines", eval.scanlineAlpha.coerceIn(0f, 0.8f))
    glProgram.setFloatUniform("uTear", (eval.horizontalTearAmount * 0.03f).coerceIn(0f, 0.05f))
    glProgram.setFloatUniform(
      "uRipple",
      if (clip.ripple.enabled) clip.ripple.strength.coerceIn(0f, 1f) else (eval.liquidDistortion * eval.liquidMorphProgress),
    )
    glProgram.setFloatUniform("uLeakAlpha", eval.lightLeakAlpha)
    glProgram.setFloatsUniform("uLeakOrigin", floatArrayOf(eval.lightLeakSourceX, eval.lightLeakSourceY))
    glProgram.setFloatUniform("uInvert", maxOf(eval.impactInvertAmount, clip.animeFx.impactInvert).coerceIn(0f, 1f))
    glProgram.setFloatUniform("uFlash", eval.impactFlashAlpha.coerceIn(0f, 1f))
    glProgram.setFloatUniform("uBorder", if (clip.creativeFx.dynamicBorder.enabled) eval.dynamicBorderAlpha else 0f)
    glProgram.setFloatUniform("uRelight", if (clip.relighting.enabled) clip.relighting.foregroundLightBoost else 0f)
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
      uniform float uRgbSplit;
      uniform float uScanlines;
      uniform float uTear;
      uniform float uRipple;
      uniform float uLeakAlpha;
      uniform vec2 uLeakOrigin;
      uniform float uInvert;
      uniform float uFlash;
      uniform float uBorder;
      uniform float uRelight;

      void main() {
        vec2 uv = vTexSamplingCoord;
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
        if (uBorder > 0.01) {
          float edge = min(min(uv.x, 1.0 - uv.x), min(uv.y, 1.0 - uv.y));
          float glow = 1.0 - smoothstep(0.0, 0.025, edge);
          col = mix(col, vec3(0.30, 0.56, 1.0), glow * uBorder);
        }
        gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
      }
    """
  }
}
