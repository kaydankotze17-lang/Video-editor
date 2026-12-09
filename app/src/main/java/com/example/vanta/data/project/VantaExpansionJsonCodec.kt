package com.example.vanta.data.project

import com.example.vanta.core.model.AdjustmentLayerPreset
import com.example.vanta.core.model.AudioFadeCurve
import com.example.vanta.core.model.AudioProConfig
import com.example.vanta.core.model.AudioScalarKeyframe
import com.example.vanta.core.model.AudioTimeRange
import com.example.vanta.core.model.AutoParallaxConfig
import com.example.vanta.core.model.AutoShakeConfig
import com.example.vanta.core.model.AutoShakeStyle
import com.example.vanta.core.model.BeatEventMarker
import com.example.vanta.core.model.BeatTempoGrid
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.CharacterImpactTransitionConfig
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CreativeFxConfig
import com.example.vanta.core.model.DynamicBorderConfig
import com.example.vanta.core.model.DynamicBorderStyle
import com.example.vanta.core.model.EditHistoryCheckpoint
import com.example.vanta.core.model.EffectChainPreset
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.GlitchDesignerConfig
import com.example.vanta.core.model.ImpactFrameConfig
import com.example.vanta.core.model.ImpactFrameStyle
import com.example.vanta.core.model.ImpactSequencePreset
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.LightLeakConfig
import com.example.vanta.core.model.LiquidShape
import com.example.vanta.core.model.LiquidTransitionConfig
import com.example.vanta.core.model.LookProfile
import com.example.vanta.core.model.MaskKeyframe
import com.example.vanta.core.model.MaskPoint2D
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MaskShapeMode
import com.example.vanta.core.model.MotionDnaSignature
import com.example.vanta.core.model.MotionTrailsConfig
import com.example.vanta.core.model.ObjectRemovalConfig
import com.example.vanta.core.model.PerspectiveWarpConfig
import com.example.vanta.core.model.PerspectiveWarpKeyframe
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.ReferenceMediaConfig
import com.example.vanta.core.model.ReferenceViewMode
import com.example.vanta.core.model.RelightingSettings
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.Zoom3DConfig
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Modular JSON codecs for VANTA v2 schema extensions + unknown JSON property preservation.
 */
object VantaExpansionJsonCodec {

  fun extractUnknownFields(obj: JSONObject, knownKeys: Set<String>): Map<String, String> {
    val map = linkedMapOf<String, String>()
    val iter = obj.keys()
    while (iter.hasNext()) {
      val k = iter.next()
      if (k !in knownKeys && !obj.isNull(k)) {
        val raw = obj.get(k)
        map[k] = when (raw) {
          is String -> JSONObject.quote(raw)
          else -> raw.toString()
        }
      }
    }
    return map
  }

  fun mergeUnknownFields(target: JSONObject, unknownFields: Map<String, String>) {
    unknownFields.forEach { (k, rawJson) ->
      if (!target.has(k)) {
        val parsed = runCatching { JSONTokener(rawJson).nextValue() }.getOrElse { rawJson }
        target.put(k, parsed)
      }
    }
  }

  fun maskPolygonToJson(cfg: MaskPolygonConfig): JSONObject = JSONObject().apply {
    put("enabled", cfg.enabled)
    put("label", cfg.label)
    put("shapeMode", cfg.shapeMode.name)
    put("feather", cfg.feather.toDouble())
    put("expansion", cfg.expansion.toDouble())
    put("brushRadiusNorm", cfg.brushRadiusNorm.toDouble())
    put("inverted", cfg.inverted)
    put("backgroundRemovalEnabled", cfg.backgroundRemovalEnabled)
    put("backgroundSoftness", cfg.backgroundSoftness.toDouble())
    put("motionTrackingEnabled", cfg.motionTrackingEnabled)
    if (cfg.subjectTrackId != null) put("subjectTrackId", cfg.subjectTrackId)
    put("points", JSONArray().apply {
      cfg.points.forEach { pt ->
        put(JSONObject().apply {
          put("x", pt.x.toDouble())
          put("y", pt.y.toDouble())
        })
      }
    })
    put("keyframes", JSONArray().apply {
      cfg.keyframes.forEach { kf ->
        put(JSONObject().apply {
          put("id", kf.id)
          put("relativeTick", kf.relativeTick)
          put("expansion", kf.expansion.toDouble())
          put("feather", kf.feather.toDouble())
          put("points", JSONArray().apply {
            kf.points.forEach { pt ->
              put(JSONObject().apply { put("x", pt.x.toDouble()); put("y", pt.y.toDouble()) })
            }
          })
        })
      }
    })
  }

  fun maskPolygonFromJson(obj: JSONObject): MaskPolygonConfig {
    val ptsArr = obj.optJSONArray("points") ?: JSONArray()
    val pts = buildList {
      for (i in 0 until ptsArr.length()) {
        val p = ptsArr.getJSONObject(i)
        add(MaskPoint2D(p.optDouble("x", 0.5).toFloat(), p.optDouble("y", 0.5).toFloat()))
      }
    }.ifEmpty { MaskPolygonConfig().points }
    val kfsArr = obj.optJSONArray("keyframes") ?: JSONArray()
    val kfs = buildList {
      for (i in 0 until kfsArr.length()) {
        val k = kfsArr.getJSONObject(i)
        val kpArr = k.optJSONArray("points") ?: JSONArray()
        val kPts = buildList {
          for (j in 0 until kpArr.length()) {
            val pt = kpArr.getJSONObject(j)
            add(MaskPoint2D(pt.optDouble("x", 0.5).toFloat(), pt.optDouble("y", 0.5).toFloat()))
          }
        }
        add(
          MaskKeyframe(
            id = k.optString("id", "mkf_$i"),
            relativeTick = k.optLong("relativeTick", 0L),
            points = kPts.ifEmpty { pts },
            expansion = k.optDouble("expansion", 0.0).toFloat(),
            feather = k.optDouble("feather", 0.08).toFloat(),
          ),
        )
      }
    }
    return MaskPolygonConfig(
      enabled = obj.optBoolean("enabled", false),
      label = obj.optString("label", "Subject Mask"),
      shapeMode = runCatching { MaskShapeMode.valueOf(obj.optString("shapeMode", "RECTANGLE")) }
        .getOrDefault(MaskShapeMode.RECTANGLE),
      points = pts,
      feather = obj.optDouble("feather", 0.08).toFloat(),
      expansion = obj.optDouble("expansion", 0.0).toFloat(),
      brushRadiusNorm = obj.optDouble("brushRadiusNorm", 0.06).toFloat(),
      inverted = obj.optBoolean("inverted", false),
      backgroundRemovalEnabled = obj.optBoolean("backgroundRemovalEnabled", false),
      backgroundSoftness = obj.optDouble("backgroundSoftness", 0.18).toFloat(),
      motionTrackingEnabled = obj.optBoolean("motionTrackingEnabled", false),
      keyframes = kfs,
      subjectTrackId = if (obj.has("subjectTrackId") && !obj.isNull("subjectTrackId")) obj.optString("subjectTrackId") else null,
    )
  }

  fun characterImpactToJson(cfg: CharacterImpactTransitionConfig): JSONObject = JSONObject().apply {
    put("enabled", cfg.enabled)
    put("presetName", cfg.presetName)
    put("durationMs", cfg.durationMs)
    put("strength", cfg.strength.toDouble())
    put("scaleBoost", cfg.scaleBoost.toDouble())
    put("rotationDeg", cfg.rotationDeg.toDouble())
    put("slideAngleDeg", cfg.slideAngleDeg.toDouble())
    put("slideDistance", cfg.slideDistance.toDouble())
    put("shockwave", cfg.shockwave.toDouble())
    put("ripple", cfg.ripple.toDouble())
    put("flash", cfg.flash.toDouble())
    put("glow", cfg.glow.toDouble())
    put("particles", cfg.particles.toDouble())
    put("cameraShake", cfg.cameraShake.toDouble())
    put("motionBlur", cfg.motionBlur.toDouble())
  }

  fun characterImpactFromJson(obj: JSONObject): CharacterImpactTransitionConfig = CharacterImpactTransitionConfig(
    enabled = obj.optBoolean("enabled", false),
    presetName = obj.optString("presetName", "Anime Hero Slam"),
    durationMs = obj.optLong("durationMs", 420L),
    strength = obj.optDouble("strength", 0.78).toFloat(),
    scaleBoost = obj.optDouble("scaleBoost", 0.36).toFloat(),
    rotationDeg = obj.optDouble("rotationDeg", -6.0).toFloat(),
    slideAngleDeg = obj.optDouble("slideAngleDeg", 180.0).toFloat(),
    slideDistance = obj.optDouble("slideDistance", 0.22).toFloat(),
    shockwave = obj.optDouble("shockwave", 0.65).toFloat(),
    ripple = obj.optDouble("ripple", 0.35).toFloat(),
    flash = obj.optDouble("flash", 0.72).toFloat(),
    glow = obj.optDouble("glow", 0.55).toFloat(),
    particles = obj.optDouble("particles", 0.62).toFloat(),
    cameraShake = obj.optDouble("cameraShake", 0.48).toFloat(),
    motionBlur = obj.optDouble("motionBlur", 0.45).toFloat(),
  )

  fun perspectiveWarpToJson(cfg: PerspectiveWarpConfig): JSONObject = JSONObject().apply {
    put("enabled", cfg.enabled)
    put("tlx", cfg.topLeftX.toDouble())
    put("tly", cfg.topLeftY.toDouble())
    put("trx", cfg.topRightX.toDouble())
    put("try", cfg.topRightY.toDouble())
    put("blx", cfg.bottomLeftX.toDouble())
    put("bly", cfg.bottomLeftY.toDouble())
    put("brx", cfg.bottomRightX.toDouble())
    put("bry", cfg.bottomRightY.toDouble())
    put("showGrid", cfg.showAlignmentGrid)
    put("kfs", JSONArray().apply {
      cfg.animateKeyframes.forEach { kf ->
        put(JSONObject().apply {
          put("id", kf.id)
          put("t", kf.normalizedTime.toDouble())
          put("tlx", kf.topLeftX.toDouble()); put("tly", kf.topLeftY.toDouble())
          put("trx", kf.topRightX.toDouble()); put("try", kf.topRightY.toDouble())
          put("blx", kf.bottomLeftX.toDouble()); put("bly", kf.bottomLeftY.toDouble())
          put("brx", kf.bottomRightX.toDouble()); put("bry", kf.bottomRightY.toDouble())
          put("interp", kf.interpolation.name)
        })
      }
    })
  }

  fun perspectiveWarpFromJson(obj: JSONObject): PerspectiveWarpConfig {
    val arr = obj.optJSONArray("kfs") ?: JSONArray()
    val kfs = buildList {
      for (i in 0 until arr.length()) {
        val k = arr.getJSONObject(i)
        add(
          PerspectiveWarpKeyframe(
            id = k.optString("id", "pw_$i"),
            normalizedTime = k.optDouble("t", 0.0).toFloat(),
            topLeftX = k.optDouble("tlx", 0.0).toFloat(),
            topLeftY = k.optDouble("tly", 0.0).toFloat(),
            topRightX = k.optDouble("trx", 1.0).toFloat(),
            topRightY = k.optDouble("try", 0.0).toFloat(),
            bottomLeftX = k.optDouble("blx", 0.0).toFloat(),
            bottomLeftY = k.optDouble("bly", 1.0).toFloat(),
            bottomRightX = k.optDouble("brx", 1.0).toFloat(),
            bottomRightY = k.optDouble("bry", 1.0).toFloat(),
            interpolation = runCatching { InterpolationMode.valueOf(k.optString("interp", "EASE_IN_OUT")) }
              .getOrDefault(InterpolationMode.EASE_IN_OUT),
          ),
        )
      }
    }
    return PerspectiveWarpConfig(
      enabled = obj.optBoolean("enabled", false),
      topLeftX = obj.optDouble("tlx", 0.0).toFloat(),
      topLeftY = obj.optDouble("tly", 0.0).toFloat(),
      topRightX = obj.optDouble("trx", 1.0).toFloat(),
      topRightY = obj.optDouble("try", 0.0).toFloat(),
      bottomLeftX = obj.optDouble("blx", 0.0).toFloat(),
      bottomLeftY = obj.optDouble("bly", 1.0).toFloat(),
      bottomRightX = obj.optDouble("brx", 1.0).toFloat(),
      bottomRightY = obj.optDouble("bry", 1.0).toFloat(),
      showAlignmentGrid = obj.optBoolean("showGrid", true),
      animateKeyframes = kfs,
    )
  }

  fun creativeFxToJson(cfg: CreativeFxConfig): JSONObject = JSONObject().apply {
    put("zoom3d", JSONObject().apply {
      put("enabled", cfg.zoom3d.enabled)
      put("fgScale", cfg.zoom3d.foregroundScale.toDouble())
      put("bgScale", cfg.zoom3d.backgroundScale.toDouble())
      put("parallax", cfg.zoom3d.parallaxDepth.toDouble())
      put("focal", cfg.zoom3d.focalDistance.toDouble())
      put("dof", cfg.zoom3d.dofBlur.toDouble())
      put("pitch", cfg.zoom3d.pitchDeg.toDouble())
      put("yaw", cfg.zoom3d.yawDeg.toDouble())
      put("zStart", cfg.zoom3d.zoomStart.toDouble())
      put("zEnd", cfg.zoom3d.zoomEnd.toDouble())
    })
    put("trails", JSONObject().apply {
      put("enabled", cfg.motionTrails.enabled)
      put("len", cfg.motionTrails.trailLength)
      put("opacity", cfg.motionTrails.opacity.toDouble())
      put("color", cfg.motionTrails.colorArgb)
      put("dir", cfg.motionTrails.directionDeg.toDouble())
      put("persist", cfg.motionTrails.persistence.toDouble())
      put("beatSync", cfg.motionTrails.beatSync)
    })
    put("shake", JSONObject().apply {
      put("enabled", cfg.autoShake.enabled)
      put("style", cfg.autoShake.style.name)
      put("freq", cfg.autoShake.frequencyHz.toDouble())
      put("intensity", cfg.autoShake.intensity.toDouble())
      put("decay", cfg.autoShake.decay.toDouble())
      put("rot", cfg.autoShake.rotationDeg.toDouble())
      put("zoom", cfg.autoShake.zoomResponse.toDouble())
      put("curve", cfg.autoShake.curveMode.name)
      put("beatSync", cfg.autoShake.beatSynced)
    })
    put("leak", JSONObject().apply {
      put("enabled", cfg.lightLeak.enabled)
      put("sx", cfg.lightLeak.sourceX.toDouble())
      put("sy", cfg.lightLeak.sourceY.toDouble())
      put("angle", cfg.lightLeak.angleDeg.toDouble())
      put("speed", cfg.lightLeak.movementSpeed.toDouble())
      put("intensity", cfg.lightLeak.intensity.toDouble())
      put("color", cfg.lightLeak.colorArgb)
      put("blend", cfg.lightLeak.blendMode.name)
      put("opacity", cfg.lightLeak.opacity.toDouble())
      put("preset", cfg.lightLeak.presetName)
    })
    put("impact", JSONObject().apply {
      put("enabled", cfg.impactStudio.enabled)
      put("style", cfg.impactStudio.style.name)
      put("frames", cfg.impactStudio.sequenceFrames)
      put("speedLines", cfg.impactStudio.speedLinesIntensity.toDouble())
      put("dist", cfg.impactStudio.distortion.toDouble())
      put("shake", cfg.impactStudio.shakeBoost.toDouble())
      put("windowMs", cfg.impactStudio.timingWindowMs)
      put("beatSync", cfg.impactStudio.beatSync)
      put("preset", cfg.impactStudio.presetName)
    })
    put("glitch", JSONObject().apply {
      put("enabled", cfg.glitchStudio.enabled)
      put("rgb", cfg.glitchStudio.rgbSeparation.toDouble())
      put("disp", cfg.glitchStudio.digitalDisplacement.toDouble())
      put("scan", cfg.glitchStudio.scanlines.toDouble())
      put("px", cfg.glitchStudio.pixelDistortion.toDouble())
      put("noise", cfg.glitchStudio.digitalNoise.toDouble())
      put("sig", cfg.glitchStudio.signalInterference.toDouble())
      put("frame", cfg.glitchStudio.frameDisplacement.toDouble())
      put("tear", cfg.glitchStudio.horizontalTear.toDouble())
      put("anim", cfg.glitchStudio.animateIntensity)
    })
    put("liquid", JSONObject().apply {
      put("enabled", cfg.liquidTransition.enabled)
      put("dur", cfg.liquidTransition.durationMs)
      put("dir", cfg.liquidTransition.directionDeg.toDouble())
      put("dist", cfg.liquidTransition.distortionIntensity.toDouble())
      put("shape", cfg.liquidTransition.morphShape.name)
      put("feather", cfg.liquidTransition.smoothFeather.toDouble())
    })
    put("border", JSONObject().apply {
      put("enabled", cfg.dynamicBorder.enabled)
      put("style", cfg.dynamicBorder.style.name)
      put("thick", cfg.dynamicBorder.thicknessPx.toDouble())
      put("c1", cfg.dynamicBorder.primaryColorArgb)
      put("c2", cfg.dynamicBorder.secondaryColorArgb)
      put("speed", cfg.dynamicBorder.animateColorSpeed.toDouble())
      put("mask", cfg.dynamicBorder.useMaskContour)
    })
    put("parallax", JSONObject().apply {
      put("enabled", cfg.autoParallax.enabled)
      put("depth", cfg.autoParallax.depthSeparation.toDouble())
      put("tx", cfg.autoParallax.cameraTravelX.toDouble())
      put("ty", cfg.autoParallax.cameraTravelY.toDouble())
      put("zoom", cfg.autoParallax.cameraZoom.toDouble())
      put("bias", cfg.autoParallax.depthBias.toDouble())
      put("anim", cfg.autoParallax.animateCamera)
    })
  }

  fun creativeFxFromJson(obj: JSONObject): CreativeFxConfig {
    val z = obj.optJSONObject("zoom3d")
    val tr = obj.optJSONObject("trails")
    val sh = obj.optJSONObject("shake")
    val lk = obj.optJSONObject("leak")
    val im = obj.optJSONObject("impact")
    val gl = obj.optJSONObject("glitch")
    val lq = obj.optJSONObject("liquid")
    val bd = obj.optJSONObject("border")
    val px = obj.optJSONObject("parallax")
    return CreativeFxConfig(
      zoom3d = if (z != null) Zoom3DConfig(
        enabled = z.optBoolean("enabled", false),
        foregroundScale = z.optDouble("fgScale", 1.25).toFloat(),
        backgroundScale = z.optDouble("bgScale", 1.06).toFloat(),
        parallaxDepth = z.optDouble("parallax", 0.45).toFloat(),
        focalDistance = z.optDouble("focal", 0.5).toFloat(),
        dofBlur = z.optDouble("dof", 0.25).toFloat(),
        pitchDeg = z.optDouble("pitch", 0.0).toFloat(),
        yawDeg = z.optDouble("yaw", 0.0).toFloat(),
        zoomStart = z.optDouble("zStart", 1.0).toFloat(),
        zoomEnd = z.optDouble("zEnd", 1.35).toFloat(),
      ) else Zoom3DConfig(),
      motionTrails = if (tr != null) MotionTrailsConfig(
        enabled = tr.optBoolean("enabled", false),
        trailLength = tr.optInt("len", 5),
        opacity = tr.optDouble("opacity", 0.55).toFloat(),
        colorArgb = tr.optLong("color", 0xFF4C8EFFL),
        directionDeg = tr.optDouble("dir", 180.0).toFloat(),
        persistence = tr.optDouble("persist", 0.7).toFloat(),
        beatSync = tr.optBoolean("beatSync", true),
      ) else MotionTrailsConfig(),
      autoShake = if (sh != null) AutoShakeConfig(
        enabled = sh.optBoolean("enabled", false),
        style = runCatching { AutoShakeStyle.valueOf(sh.optString("style", "IMPACT")) }.getOrDefault(AutoShakeStyle.IMPACT),
        frequencyHz = sh.optDouble("freq", 14.0).toFloat(),
        intensity = sh.optDouble("intensity", 0.55).toFloat(),
        decay = sh.optDouble("decay", 0.65).toFloat(),
        rotationDeg = sh.optDouble("rot", 3.5).toFloat(),
        zoomResponse = sh.optDouble("zoom", 0.12).toFloat(),
        curveMode = runCatching { InterpolationMode.valueOf(sh.optString("curve", "EASE_OUT")) }.getOrDefault(InterpolationMode.EASE_OUT),
        beatSynced = sh.optBoolean("beatSync", true),
      ) else AutoShakeConfig(),
      lightLeak = if (lk != null) LightLeakConfig(
        enabled = lk.optBoolean("enabled", false),
        sourceX = lk.optDouble("sx", 0.85).toFloat(),
        sourceY = lk.optDouble("sy", 0.15).toFloat(),
        angleDeg = lk.optDouble("angle", 38.0).toFloat(),
        movementSpeed = lk.optDouble("speed", 0.5).toFloat(),
        intensity = lk.optDouble("intensity", 0.65).toFloat(),
        colorArgb = lk.optLong("color", 0xFFFF8A3DL),
        blendMode = runCatching { BlendMode.valueOf(lk.optString("blend", "SCREEN")) }.getOrDefault(BlendMode.SCREEN),
        opacity = lk.optDouble("opacity", 0.72).toFloat(),
        presetName = lk.optString("preset", "Solar Amber"),
      ) else LightLeakConfig(),
      impactStudio = if (im != null) ImpactFrameConfig(
        enabled = im.optBoolean("enabled", false),
        style = runCatching { ImpactFrameStyle.valueOf(im.optString("style", "BW_INVERT")) }.getOrDefault(ImpactFrameStyle.BW_INVERT),
        sequenceFrames = im.optInt("frames", 4),
        speedLinesIntensity = im.optDouble("speedLines", 0.65).toFloat(),
        distortion = im.optDouble("dist", 0.35).toFloat(),
        shakeBoost = im.optDouble("shake", 0.5).toFloat(),
        timingWindowMs = im.optLong("windowMs", 160L),
        beatSync = im.optBoolean("beatSync", true),
        presetName = im.optString("preset", "Sakuga Flash"),
      ) else ImpactFrameConfig(),
      glitchStudio = if (gl != null) GlitchDesignerConfig(
        enabled = gl.optBoolean("enabled", false),
        rgbSeparation = gl.optDouble("rgb", 0.45).toFloat(),
        digitalDisplacement = gl.optDouble("disp", 0.35).toFloat(),
        scanlines = gl.optDouble("scan", 0.4).toFloat(),
        pixelDistortion = gl.optDouble("px", 0.25).toFloat(),
        digitalNoise = gl.optDouble("noise", 0.22).toFloat(),
        signalInterference = gl.optDouble("sig", 0.3).toFloat(),
        frameDisplacement = gl.optDouble("frame", 0.2).toFloat(),
        horizontalTear = gl.optDouble("tear", 0.38).toFloat(),
        animateIntensity = gl.optBoolean("anim", true),
      ) else GlitchDesignerConfig(),
      liquidTransition = if (lq != null) LiquidTransitionConfig(
        enabled = lq.optBoolean("enabled", false),
        durationMs = lq.optLong("dur", 450L),
        directionDeg = lq.optDouble("dir", 0.0).toFloat(),
        distortionIntensity = lq.optDouble("dist", 0.6).toFloat(),
        morphShape = runCatching { LiquidShape.valueOf(lq.optString("shape", "WAVE")) }.getOrDefault(LiquidShape.WAVE),
        smoothFeather = lq.optDouble("feather", 0.5).toFloat(),
      ) else LiquidTransitionConfig(),
      dynamicBorder = if (bd != null) DynamicBorderConfig(
        enabled = bd.optBoolean("enabled", false),
        style = runCatching { DynamicBorderStyle.valueOf(bd.optString("style", "GLOWING")) }.getOrDefault(DynamicBorderStyle.GLOWING),
        thicknessPx = bd.optDouble("thick", 8.0).toFloat(),
        primaryColorArgb = bd.optLong("c1", 0xFF4C8EFFL),
        secondaryColorArgb = bd.optLong("c2", 0xFF8B5CF6L),
        animateColorSpeed = bd.optDouble("speed", 1.2).toFloat(),
        useMaskContour = bd.optBoolean("mask", false),
      ) else DynamicBorderConfig(),
      autoParallax = if (px != null) AutoParallaxConfig(
        enabled = px.optBoolean("enabled", false),
        depthSeparation = px.optDouble("depth", 0.55).toFloat(),
        cameraTravelX = px.optDouble("tx", 0.14).toFloat(),
        cameraTravelY = px.optDouble("ty", 0.06).toFloat(),
        cameraZoom = px.optDouble("zoom", 1.12).toFloat(),
        depthBias = px.optDouble("bias", 0.5).toFloat(),
        animateCamera = px.optBoolean("anim", true),
      ) else AutoParallaxConfig(),
    )
  }

  fun audioProToJson(cfg: AudioProConfig): JSONObject = JSONObject().apply {
    put("duckEnabled", cfg.duckingEnabled)
    put("duckIntensity", cfg.duckingIntensity.toDouble())
    put("duckAttack", cfg.duckingAttackMs)
    put("duckRelease", cfg.duckingReleaseMs)
    put("fadeCurve", cfg.fadeCurve.name)
    put("crossfadeMs", cfg.crossfadeWithAdjacentMs)
    put("isReversed", cfg.isAudioReversed)
    if (cfg.reversedAudioUri != null) put("reversedUri", cfg.reversedAudioUri)
    put("syncOffsetTicks", cfg.syncOffsetTicks)
    put("pitchKfs", scalarKeyframesToJson(cfg.pitchKeyframes))
    put("volKfs", scalarKeyframesToJson(cfg.volumeKeyframes))
    put("speechRanges", JSONArray().apply {
      cfg.speechSegments.forEach { r ->
        put(JSONObject().apply { put("s", r.startMs); put("e", r.endMs) })
      }
    })
  }

  fun audioProFromJson(obj: JSONObject): AudioProConfig {
    val spArr = obj.optJSONArray("speechRanges") ?: JSONArray()
    val ranges = buildList {
      for (i in 0 until spArr.length()) {
        val o = spArr.getJSONObject(i)
        add(AudioTimeRange(o.optLong("s", 0L), o.optLong("e", 0L)))
      }
    }
    return AudioProConfig(
      duckingEnabled = obj.optBoolean("duckEnabled", false),
      duckingIntensity = obj.optDouble("duckIntensity", 0.55).toFloat(),
      duckingAttackMs = obj.optLong("duckAttack", 60L),
      duckingReleaseMs = obj.optLong("duckRelease", 260L),
      fadeCurve = runCatching { AudioFadeCurve.valueOf(obj.optString("fadeCurve", "S_CURVE")) }.getOrDefault(AudioFadeCurve.S_CURVE),
      crossfadeWithAdjacentMs = obj.optLong("crossfadeMs", 0L),
      pitchKeyframes = scalarKeyframesFromJson(obj.optJSONArray("pitchKfs")),
      volumeKeyframes = scalarKeyframesFromJson(obj.optJSONArray("volKfs")),
      speechSegments = ranges,
      isAudioReversed = obj.optBoolean("isReversed", false),
      reversedAudioUri = if (obj.has("reversedUri") && !obj.isNull("reversedUri")) obj.optString("reversedUri") else null,
      syncOffsetTicks = obj.optLong("syncOffsetTicks", 0L),
    )
  }

  fun relightingToJson(cfg: RelightingSettings): JSONObject = JSONObject().apply {
    put("enabled", cfg.enabled)
    put("exp", cfg.exposureBoost.toDouble())
    put("shadow", cfg.shadowRecovery.toDouble())
    put("highlight", cfg.highlightRollOff.toDouble())
    put("fg", cfg.foregroundLightBoost.toDouble())
    put("bg", cfg.backgroundDim.toDouble())
    put("dir", cfg.lightDirectionDeg.toDouble())
    put("color", cfg.keyLightColorArgb)
    put("intensity", cfg.keyLightIntensity.toDouble())
  }

  fun relightingFromJson(obj: JSONObject): RelightingSettings = RelightingSettings(
    enabled = obj.optBoolean("enabled", false),
    exposureBoost = obj.optDouble("exp", 0.15).toFloat(),
    shadowRecovery = obj.optDouble("shadow", 0.35).toFloat(),
    highlightRollOff = obj.optDouble("highlight", 0.2).toFloat(),
    foregroundLightBoost = obj.optDouble("fg", 0.25).toFloat(),
    backgroundDim = obj.optDouble("bg", -0.15).toFloat(),
    lightDirectionDeg = obj.optDouble("dir", 45.0).toFloat(),
    keyLightColorArgb = obj.optLong("color", 0xFFFFD8A8L),
    keyLightIntensity = obj.optDouble("intensity", 0.45).toFloat(),
  )

  fun objectRemovalToJson(cfg: ObjectRemovalConfig): JSONObject = JSONObject().apply {
    put("enabled", cfg.enabled)
    put("label", cfg.maskLabel)
    put("cx", cfg.roiCenterX.toDouble())
    put("cy", cfg.roiCenterY.toDouble())
    put("w", cfg.roiWidth.toDouble())
    put("h", cfg.roiHeight.toDouble())
    put("smooth", cfg.temporalSmoothing.toDouble())
    put("ready", cfg.previewReady)
  }

  fun objectRemovalFromJson(obj: JSONObject): ObjectRemovalConfig = ObjectRemovalConfig(
    enabled = obj.optBoolean("enabled", false),
    maskLabel = obj.optString("label", "Object Mask"),
    roiCenterX = obj.optDouble("cx", 0.5).toFloat(),
    roiCenterY = obj.optDouble("cy", 0.5).toFloat(),
    roiWidth = obj.optDouble("w", 0.18).toFloat(),
    roiHeight = obj.optDouble("h", 0.18).toFloat(),
    temporalSmoothing = obj.optDouble("smooth", 0.7).toFloat(),
    previewReady = obj.optBoolean("ready", false),
  )

  fun beatGridToJson(grid: BeatTempoGrid): JSONObject = JSONObject().apply {
    put("bpm", grid.estimatedBpm)
    put("tsNum", grid.timeSignatureNumerator)
    put("changes", JSONArray().apply {
      grid.tempoChanges.forEach { (tick, bpm) ->
        put(JSONObject().apply { put("t", tick); put("b", bpm) })
      }
    })
    put("events", JSONArray().apply {
      grid.events.forEach { e ->
        put(JSONObject().apply {
          put("id", e.id)
          put("t", e.tick)
          put("s", e.strength.toDouble())
          put("down", e.isDownbeat)
          put("drop", e.isDropAccent)
          put("m", e.measureIndex)
          put("bm", e.beatInMeasure)
          put("bpm", e.bpmAtEvent)
        })
      }
    })
    put("energy", JSONArray(grid.energyCurve.map { it.toDouble() }))
  }

  fun beatGridFromJson(obj: JSONObject): BeatTempoGrid {
    val chArr = obj.optJSONArray("changes") ?: JSONArray()
    val changes = buildList {
      for (i in 0 until chArr.length()) {
        val c = chArr.getJSONObject(i)
        add(c.optLong("t", 0L) to c.optInt("b", 128))
      }
    }
    val evArr = obj.optJSONArray("events") ?: JSONArray()
    val events = buildList {
      for (i in 0 until evArr.length()) {
        val e = evArr.getJSONObject(i)
        add(
          BeatEventMarker(
            id = e.optString("id", "be_$i"),
            tick = e.optLong("t", 0L),
            strength = e.optDouble("s", 0.5).toFloat(),
            isDownbeat = e.optBoolean("down", false),
            isDropAccent = e.optBoolean("drop", false),
            measureIndex = e.optInt("m", 0),
            beatInMeasure = e.optInt("bm", 1),
            bpmAtEvent = e.optInt("bpm", 128),
          ),
        )
      }
    }
    val enArr = obj.optJSONArray("energy") ?: JSONArray()
    val energy = buildList {
      for (i in 0 until enArr.length()) add(enArr.optDouble(i, 0.0).toFloat())
    }
    return BeatTempoGrid(
      estimatedBpm = obj.optInt("bpm", 128),
      timeSignatureNumerator = obj.optInt("tsNum", 4),
      tempoChanges = changes,
      events = events,
      energyCurve = energy,
    )
  }

  fun referenceMediaToJson(ref: ReferenceMediaConfig): JSONObject = JSONObject().apply {
    if (ref.assetId != null) put("assetId", ref.assetId)
    if (ref.uriString != null) put("uri", ref.uriString)
    put("name", ref.displayName)
    put("offset", ref.syncOffsetTicks)
    put("mode", ref.viewMode.name)
    put("alpha", ref.overlayOpacity.toDouble())
    put("markers", JSONArray().apply {
      ref.markers.forEach { m ->
        put(JSONObject().apply { put("id", m.id); put("t", m.tick); put("l", m.label); put("n", m.note) })
      }
    })
  }

  fun referenceMediaFromJson(obj: JSONObject): ReferenceMediaConfig {
    val mkArr = obj.optJSONArray("markers") ?: JSONArray()
    val markers = buildList {
      for (i in 0 until mkArr.length()) {
        val m = mkArr.getJSONObject(i)
        add(TimelineMarker(m.optString("id", "rm_$i"), m.optLong("t", 0L), m.optString("l", "Ref"), m.optString("n", "")))
      }
    }
    return ReferenceMediaConfig(
      assetId = if (obj.has("assetId") && !obj.isNull("assetId")) obj.optString("assetId") else null,
      uriString = if (obj.has("uri") && !obj.isNull("uri")) obj.optString("uri") else null,
      displayName = obj.optString("name", ""),
      syncOffsetTicks = obj.optLong("offset", 0L),
      viewMode = runCatching { ReferenceViewMode.valueOf(obj.optString("mode", "SIDE_BY_SIDE")) }
        .getOrDefault(ReferenceViewMode.SIDE_BY_SIDE),
      overlayOpacity = obj.optDouble("alpha", 0.45).toFloat(),
      markers = markers,
    )
  }

  fun effectChainToJson(chain: EffectChainPreset): JSONObject = JSONObject().apply {
    put("id", chain.id)
    put("name", chain.name)
    put("authorName", chain.authorName)
    put("effects", JSONArray().apply {
      chain.effects.forEach { fx ->
        put(JSONObject().apply {
          put("id", fx.id); put("fxId", fx.fxId); put("name", fx.name)
          put("category", fx.category.name); put("intensity", fx.intensity.toDouble())
          put("opacity", fx.opacity.toDouble()); put("blendMode", fx.blendMode.name)
          put("isEnabled", fx.isEnabled)
        })
      }
    })
    put("color", colorToJson(chain.color))
    put("camera", cameraToJson(chain.camera))
    put("creativeFx", creativeFxToJson(chain.creativeFx))
    put("keyframes", JSONArray().apply {
      chain.keyframes.forEach { kf ->
        put(JSONObject().apply {
          put("id", kf.id); put("property", kf.property.name)
          put("relativeTick", kf.relativeTick); put("value", kf.value.toDouble())
          put("interpolation", kf.interpolation.name)
        })
      }
    })
    put("nodeGraph", VantaProjectSerializer.nodeGraphToJson(chain.nodeGraph))
  }

  fun effectChainFromJson(obj: JSONObject): EffectChainPreset {
    val fxArr = obj.optJSONArray("effects") ?: JSONArray()
    val effects = buildList {
      for (i in 0 until fxArr.length()) {
        val f = fxArr.getJSONObject(i)
        add(
          ClipEffectItem(
            id = f.optString("id", "fx_$i"),
            fxId = f.getString("fxId"),
            name = f.optString("name", "Effect"),
            category = runCatching { FxCategory.valueOf(f.optString("category", "LIGHTING_ENERGY")) }.getOrDefault(FxCategory.LIGHTING_ENERGY),
            intensity = f.optDouble("intensity", 0.65).toFloat(),
            opacity = f.optDouble("opacity", 1.0).toFloat(),
            blendMode = runCatching { BlendMode.valueOf(f.optString("blendMode", "NORMAL")) }.getOrDefault(BlendMode.NORMAL),
            isEnabled = f.optBoolean("isEnabled", true),
          ),
        )
      }
    }
    val kfArr = obj.optJSONArray("keyframes") ?: JSONArray()
    val kfs = buildList {
      for (i in 0 until kfArr.length()) {
        val k = kfArr.getJSONObject(i)
        val prop = runCatching { KeyframedProperty.valueOf(k.getString("property")) }.getOrNull() ?: continue
        add(
          PropertyKeyframe(
            id = k.optString("id", "kf_$i"),
            property = prop,
            relativeTick = k.optLong("relativeTick", 0L),
            value = k.optDouble("value", 0.0).toFloat(),
            interpolation = runCatching { InterpolationMode.valueOf(k.optString("interpolation", "LINEAR")) }.getOrDefault(InterpolationMode.LINEAR),
          ),
        )
      }
    }
    return EffectChainPreset(
      id = obj.optString("id", "chain"),
      name = obj.optString("name", "Saved Chain"),
      authorName = obj.optString("authorName", "Local Studio"),
      effects = effects,
      color = obj.optJSONObject("color")?.let { colorFromJson(it) } ?: ColorAdjustments(),
      camera = obj.optJSONObject("camera")?.let { cameraFromJson(it) } ?: CameraRigSettings(),
      creativeFx = obj.optJSONObject("creativeFx")?.let { creativeFxFromJson(it) } ?: CreativeFxConfig(),
      keyframes = kfs,
      nodeGraph = obj.optJSONObject("nodeGraph")?.let { VantaProjectSerializer.nodeGraphFromJson(it) }
        ?: com.example.vanta.core.model.NodeCompositorGraph(),
    )
  }

  fun checkpointsToJson(list: List<EditHistoryCheckpoint>): JSONArray = JSONArray().apply {
    list.forEach { cp ->
      put(JSONObject().apply {
        put("id", cp.id)
        put("label", cp.label)
        put("diff", cp.diffSummary)
        put("ts", cp.createdAtEpochMs)
        put("json", cp.snapshotJson)
      })
    }
  }

  fun checkpointsFromJson(arr: JSONArray?): List<EditHistoryCheckpoint> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val c = arr.getJSONObject(i)
        add(
          EditHistoryCheckpoint(
            id = c.optString("id", "cp_$i"),
            label = c.optString("label", "Checkpoint"),
            diffSummary = c.optString("diff", ""),
            createdAtEpochMs = c.optLong("ts", 0L),
            snapshotJson = c.optString("json", ""),
          ),
        )
      }
    }
  }

  fun motionDnaToJson(dna: MotionDnaSignature): JSONObject = JSONObject().apply {
    put("id", dna.id)
    put("name", dna.name)
    put("bpm", dna.bpm)
    put("avgCutMs", dna.averageCutDurationMs)
    put("velEnergy", dna.velocityEnergy.toDouble())
    put("shake", dna.shakeIndex.toDouble())
    put("impact", dna.impactDensity.toDouble())
    put("contrast", dna.contrastBias.toDouble())
    put("sat", dna.saturationBias.toDouble())
    put("fxIds", JSONArray(dna.signatureFxIds))
  }

  fun motionDnaFromJson(obj: JSONObject): MotionDnaSignature {
    val fxArr = obj.optJSONArray("fxIds") ?: JSONArray()
    val ids = buildList { for (i in 0 until fxArr.length()) add(fxArr.getString(i)) }
    return MotionDnaSignature(
      id = obj.optString("id", "dna"),
      name = obj.optString("name", "Motion DNA"),
      bpm = obj.optInt("bpm", 128),
      averageCutDurationMs = obj.optLong("avgCutMs", 600L),
      velocityEnergy = obj.optDouble("velEnergy", 0.5).toFloat(),
      shakeIndex = obj.optDouble("shake", 0.3).toFloat(),
      impactDensity = obj.optDouble("impact", 0.25).toFloat(),
      contrastBias = obj.optDouble("contrast", 1.15).toFloat(),
      saturationBias = obj.optDouble("sat", 1.1).toFloat(),
      signatureFxIds = ids,
    )
  }

  private fun scalarKeyframesToJson(list: List<AudioScalarKeyframe>): JSONArray = JSONArray().apply {
    list.forEach { k ->
      put(JSONObject().apply { put("id", k.id); put("t", k.relativeTick); put("v", k.value.toDouble()) })
    }
  }

  private fun scalarKeyframesFromJson(arr: JSONArray?): List<AudioScalarKeyframe> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val k = arr.getJSONObject(i)
        add(AudioScalarKeyframe(k.optString("id", "ak_$i"), k.optLong("t", 0L), k.optDouble("v", 1.0).toFloat()))
      }
    }
  }

  private fun colorToJson(color: ColorAdjustments): JSONObject = JSONObject().apply {
    put("exposure", color.exposure.toDouble())
    put("contrast", color.contrast.toDouble())
    put("saturation", color.saturation.toDouble())
    put("vibrance", color.vibrance.toDouble())
    put("temperature", color.temperature.toDouble())
    put("tint", color.tint.toDouble())
    put("highlights", color.highlights.toDouble())
    put("shadows", color.shadows.toDouble())
    put("whites", color.whites.toDouble())
    put("blacks", color.blacks.toDouble())
    put("hueShift", color.hueShift.toDouble())
    put("liftGain", color.liftGain.toDouble())
    put("gammaGain", color.gammaGain.toDouble())
    if (color.lutName != null) put("lutName", color.lutName)
    if (color.presetName != null) put("presetName", color.presetName)
  }

  private fun colorFromJson(obj: JSONObject): ColorAdjustments = ColorAdjustments(
    exposure = obj.optDouble("exposure", 0.0).toFloat(),
    contrast = obj.optDouble("contrast", 1.0).toFloat(),
    saturation = obj.optDouble("saturation", 1.0).toFloat(),
    vibrance = obj.optDouble("vibrance", 0.0).toFloat(),
    temperature = obj.optDouble("temperature", 0.0).toFloat(),
    tint = obj.optDouble("tint", 0.0).toFloat(),
    highlights = obj.optDouble("highlights", 0.0).toFloat(),
    shadows = obj.optDouble("shadows", 0.0).toFloat(),
    whites = obj.optDouble("whites", 0.0).toFloat(),
    blacks = obj.optDouble("blacks", 0.0).toFloat(),
    hueShift = obj.optDouble("hueShift", 0.0).toFloat(),
    liftGain = obj.optDouble("liftGain", 0.0).toFloat(),
    gammaGain = obj.optDouble("gammaGain", 1.0).toFloat(),
    lutName = if (obj.has("lutName") && !obj.isNull("lutName")) obj.optString("lutName") else null,
    presetName = if (obj.has("presetName") && !obj.isNull("presetName")) obj.optString("presetName") else null,
  )

  private fun cameraToJson(cam: CameraRigSettings): JSONObject = JSONObject().apply {
    put("preset", cam.preset.name)
    put("panX", cam.panX.toDouble()); put("panY", cam.panY.toDouble())
    put("zoom", cam.zoom.toDouble()); put("rollDeg", cam.rollDeg.toDouble())
    put("shakeIntensity", cam.shakeIntensity.toDouble())
    put("shakeFrequency", cam.shakeFrequency.toDouble())
  }

  private fun cameraFromJson(obj: JSONObject): CameraRigSettings = CameraRigSettings(
    preset = runCatching { CameraMovementPreset.valueOf(obj.optString("preset", "NONE")) }
      .getOrDefault(CameraMovementPreset.NONE),
    panX = obj.optDouble("panX", 0.0).toFloat(),
    panY = obj.optDouble("panY", 0.0).toFloat(),
    zoom = obj.optDouble("zoom", 1.0).toFloat(),
    rollDeg = obj.optDouble("rollDeg", 0.0).toFloat(),
    shakeIntensity = obj.optDouble("shakeIntensity", 0.0).toFloat(),
    shakeFrequency = obj.optDouble("shakeFrequency", 12.0).toFloat(),
  )
}
