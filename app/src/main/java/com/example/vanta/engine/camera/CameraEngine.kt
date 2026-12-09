package com.example.vanta.engine.camera

import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

data class EvaluatedCameraFrame(
  val translateX: Float = 0f,
  val translateY: Float = 0f,
  val scale: Float = 1f,
  val rollDeg: Float = 0f,
  val pitchXDeg: Float = 0f,
  val yawYDeg: Float = 0f,
  val rgbSplitAmount: Float = 0f,
  val dofBlur: Float = 0f,
)

/**
 * Evaluates hybrid 2D & 3D camera movement curves, trauma-based shake,
 * and focal-length perspective scaling at any normalized clip time (0..1).
 */
object CameraEngine {

  fun presetDefaults(preset: CameraMovementPreset): CameraRigSettings = when (preset) {
    CameraMovementPreset.NONE -> CameraRigSettings(preset = preset)
    CameraMovementPreset.SMOOTH_ZOOM -> CameraRigSettings(preset = preset, zoom = 1.28f)
    CameraMovementPreset.IMPACT_ZOOM -> CameraRigSettings(preset = preset, zoom = 1.45f, shakeIntensity = 0.25f)
    CameraMovementPreset.WHIP_PAN -> CameraRigSettings(preset = preset, panX = 180f, rollDeg = 4f)
    CameraMovementPreset.CAMERA_SHAKE -> CameraRigSettings(preset = preset, shakeIntensity = 0.45f, shakeFrequency = 16f)
    CameraMovementPreset.RGB_IMPACT_SHAKE -> CameraRigSettings(preset = preset, zoom = 1.12f, shakeIntensity = 0.65f, shakeFrequency = 22f)
    CameraMovementPreset.DOLLY_IN -> CameraRigSettings(preset = preset, posZ = 0.45f, focalLengthMm = 50f)
    CameraMovementPreset.DOLLY_OUT -> CameraRigSettings(preset = preset, posZ = -0.35f, focalLengthMm = 24f)
    CameraMovementPreset.ORBIT -> CameraRigSettings(preset = preset, yawYDeg = 18f, pitchXDeg = 6f, zoom = 1.15f)
    CameraMovementPreset.PARALLAX_3D -> CameraRigSettings(preset = preset, posZ = 0.35f, yawYDeg = 14f, panX = 40f, dofBlur = 0.25f)
    CameraMovementPreset.VELOCITY_CAMERA -> CameraRigSettings(preset = preset, zoom = 1.32f, rollDeg = -6f, shakeIntensity = 0.3f)
  }

  fun evaluate(
    rig: CameraRigSettings,
    normalizedTime: Float,
    clipSpeed: Float = 1.0f,
  ): EvaluatedCameraFrame {
    val t = normalizedTime.coerceIn(0f, 1f)
    val focalScale = (rig.focalLengthMm / 35f).coerceIn(0.6f, 2.2f)
    val zScale = (1f + rig.posZ * 0.45f).coerceIn(0.6f, 1.8f)

    var tx = rig.panX
    var ty = rig.panY
    var zoom = rig.zoom * (0.7f + 0.3f * focalScale) * zScale
    var roll = rig.rollDeg
    var pitch = rig.pitchXDeg
    var yaw = rig.yawYDeg
    var rgbSplit = 0f

    when (rig.preset) {
      CameraMovementPreset.NONE -> Unit
      CameraMovementPreset.SMOOTH_ZOOM -> {
        val ease = 1f - (1f - t).pow(3f)
        zoom = 1f + (rig.zoom - 1f) * ease
      }
      CameraMovementPreset.IMPACT_ZOOM -> {
        val burst = exp(-t * 6.5f)
        zoom = rig.zoom - (rig.zoom - 1f) * (1f - burst)
        rgbSplit = burst * 0.45f
      }
      CameraMovementPreset.WHIP_PAN -> {
        val whip = sin(t * PI.toFloat())
        tx += rig.panX * whip
        roll += rig.rollDeg * whip
      }
      CameraMovementPreset.CAMERA_SHAKE -> {
        zoom = maxOf(zoom, 1.06f) // Overscan so edges don't black-border during shake
      }
      CameraMovementPreset.RGB_IMPACT_SHAKE -> {
        val decay = exp(-t * 4.5f)
        zoom = 1.08f + (rig.zoom - 1f) * decay
        rgbSplit = rig.shakeIntensity * decay
      }
      CameraMovementPreset.DOLLY_IN -> {
        val ease = t * t * (3f - 2f * t)
        zoom = 1f + (rig.posZ.coerceAtLeast(0.1f) * 0.7f) * ease
      }
      CameraMovementPreset.DOLLY_OUT -> {
        val ease = t * t * (3f - 2f * t)
        zoom = (1.35f - ease * 0.35f).coerceAtLeast(0.85f)
      }
      CameraMovementPreset.ORBIT -> {
        val angle = sin(t * 2f * PI.toFloat())
        yaw = rig.yawYDeg * angle
        pitch = rig.pitchXDeg * cos(t * 2f * PI.toFloat())
      }
      CameraMovementPreset.PARALLAX_3D -> {
        val wave = (t - 0.5f) * 2f
        tx = rig.panX * wave
        yaw = rig.yawYDeg * wave
        zoom = 1.08f + rig.posZ.coerceAtLeast(0f) * 0.35f * t
      }
      CameraMovementPreset.VELOCITY_CAMERA -> {
        val surge = (clipSpeed - 1f).coerceIn(-0.5f, 2f)
        val bell = sin(t * PI.toFloat())
        zoom = 1f + (rig.zoom - 1f + surge * 0.15f) * bell
        roll = rig.rollDeg * bell
      }
    }

    // Distinct 2.5D Depth Parallax layer separation offset & shallow DOF push
    if (rig.depthParallaxEnabled) {
      val depthShift = if (rig.depthForegroundLayer) 1f else -0.45f
      val wave = sin(t * PI.toFloat())
      tx += rig.depthParallaxStrength * 42f * depthShift * wave
      zoom *= (1f + rig.depthParallaxStrength * 0.14f * depthShift)
    }

    // Distinct 3D Geometry orbit / perspective push amplification
    if (rig.geometry3dEnabled) {
      val posFactor = 1f + rig.posZ * 0.25f
      zoom *= posFactor.coerceIn(0.6f, 1.8f)
    }

    // Multi-octave deterministic trauma shake
    if (rig.shakeIntensity > 0.001f) {
      val decay = if (rig.preset == CameraMovementPreset.IMPACT_ZOOM ||
        rig.preset == CameraMovementPreset.RGB_IMPACT_SHAKE
      ) {
        exp(-t * 4.2f)
      } else {
        1f
      }
      val amp = rig.shakeIntensity * 28f * decay
      val f = rig.shakeFrequency
      tx += (sin(t * f * 6.283f) * 0.7f + sin(t * f * 13.7f) * 0.3f) * amp
      ty += (cos(t * f * 5.41f) * 0.7f + cos(t * f * 11.3f) * 0.3f) * amp
      roll += sin(t * f * 4.1f) * rig.shakeIntensity * 4.5f * decay
    }

    return EvaluatedCameraFrame(
      translateX = tx,
      translateY = ty,
      scale = zoom.coerceIn(0.25f, 4.0f),
      rollDeg = roll,
      pitchXDeg = pitch,
      yawYDeg = yaw,
      rgbSplitAmount = rgbSplit,
      dofBlur = if (rig.depthParallaxEnabled && !rig.depthForegroundLayer) maxOf(rig.dofBlur, rig.depthParallaxStrength * 0.45f) else rig.dofBlur,
    )
  }
}
