package com.example.vanta.data.project

import com.example.vanta.core.model.AnimeStudioExtConfig
import com.example.vanta.core.model.AssetMetadataOverride
import com.example.vanta.core.model.AudioProExtConfig
import com.example.vanta.core.model.AudioStemBus
import com.example.vanta.core.model.ColorFinishingExtConfig
import com.example.vanta.core.model.ColorScopeMode
import com.example.vanta.core.model.CreatorWorkflowMeta
import com.example.vanta.core.model.CutOverhangMode
import com.example.vanta.core.model.FilmStockPreset
import com.example.vanta.core.model.JLCutConfig
import com.example.vanta.core.model.KineticTypographyTemplate
import com.example.vanta.core.model.MultiCamSyncGroup
import com.example.vanta.core.model.PhysicsPreset
import com.example.vanta.core.model.PhysicsSimConfig
import com.example.vanta.core.model.SandboxBranch
import com.example.vanta.core.model.ShortcutProfile
import com.example.vanta.core.model.ShotListItem
import com.example.vanta.core.model.StoryboardCard
import com.example.vanta.core.model.SubtitleCue
import com.example.vanta.core.model.SubtitlePresetStyle
import com.example.vanta.core.model.TrackMatteMode
import com.example.vanta.core.model.TypographySuiteConfig
import com.example.vanta.core.model.VisualCompositionExtConfig
import com.example.vanta.core.model.WorkflowMacro
import com.example.vanta.core.model.WorkflowMacroStep
import org.json.JSONArray
import org.json.JSONObject

/**
 * Modular JSON serialization helpers for Nerd Motion 100-feature suite fields.
 * All keys are optional with safe defaults so existing .vanta.json v1/v2 projects remain 100% compatible.
 */
object NerdMotionSuiteJsonCodec {

  fun jlCutToJson(c: JLCutConfig): JSONObject = JSONObject().apply {
    put("mode", c.mode.name)
    put("lead", c.audioLeadTicks)
    put("trail", c.audioTrailTicks)
  }

  fun jlCutFromJson(o: JSONObject?): JLCutConfig = if (o == null) JLCutConfig() else JLCutConfig(
    mode = runCatching { CutOverhangMode.valueOf(o.optString("mode", "NONE")) }.getOrDefault(CutOverhangMode.NONE),
    audioLeadTicks = o.optLong("lead", 0L),
    audioTrailTicks = o.optLong("trail", 0L),
  )

  fun visualCompToJson(v: VisualCompositionExtConfig): JSONObject = JSONObject().apply {
    put("ssr", v.ssrEnabled); put("ssrInt", v.ssrIntensity.toDouble())
    put("fog", v.volumetricFogEnabled); put("fogDen", v.fogDensity.toDouble()); put("fogCol", v.fogColorArgb)
    put("godRays", v.godRaysEnabled); put("godInt", v.godRayIntensity.toDouble())
    put("godX", v.godRayOriginX.toDouble()); put("godY", v.godRayOriginY.toDouble())
    put("ana", v.anamorphicFlareEnabled); put("anaInt", v.anamorphicIntensity.toDouble())
    put("lens", v.lensFlareEnabled); put("lensInt", v.lensFlareIntensity.toDouble())
    put("weave", v.filmGateWeaveEnabled); put("weaveAmp", v.gateWeaveAmplitudePx.toDouble())
    put("chrom", v.chromaticLightingEnabled); put("chromInt", v.chromaticLightIntensity.toDouble())
    put("shad", v.shadowCastingEnabled); put("shadAng", v.shadowAngleDeg.toDouble()); put("shadOp", v.shadowOpacity.toDouble())
    put("refl", v.reflectionMapEnabled); put("reflAmt", v.reflectionMapAmount.toDouble())
    put("matte", v.trackMatteMode.name)
  }

  fun visualCompFromJson(o: JSONObject?): VisualCompositionExtConfig = if (o == null) VisualCompositionExtConfig() else VisualCompositionExtConfig(
    ssrEnabled = o.optBoolean("ssr", false),
    ssrIntensity = o.optDouble("ssrInt", 0.42).toFloat(),
    volumetricFogEnabled = o.optBoolean("fog", false),
    fogDensity = o.optDouble("fogDen", 0.35).toFloat(),
    fogColorArgb = o.optLong("fogCol", 0xFF9FB8D8L),
    godRaysEnabled = o.optBoolean("godRays", false),
    godRayIntensity = o.optDouble("godInt", 0.55).toFloat(),
    godRayOriginX = o.optDouble("godX", 0.72).toFloat(),
    godRayOriginY = o.optDouble("godY", 0.14).toFloat(),
    anamorphicFlareEnabled = o.optBoolean("ana", false),
    anamorphicIntensity = o.optDouble("anaInt", 0.6).toFloat(),
    lensFlareEnabled = o.optBoolean("lens", false),
    lensFlareIntensity = o.optDouble("lensInt", 0.5).toFloat(),
    filmGateWeaveEnabled = o.optBoolean("weave", false),
    gateWeaveAmplitudePx = o.optDouble("weaveAmp", 2.4).toFloat(),
    chromaticLightingEnabled = o.optBoolean("chrom", false),
    chromaticLightIntensity = o.optDouble("chromInt", 0.45).toFloat(),
    shadowCastingEnabled = o.optBoolean("shad", false),
    shadowAngleDeg = o.optDouble("shadAng", 135.0).toFloat(),
    shadowOpacity = o.optDouble("shadOp", 0.48).toFloat(),
    reflectionMapEnabled = o.optBoolean("refl", false),
    reflectionMapAmount = o.optDouble("reflAmt", 0.35).toFloat(),
    trackMatteMode = runCatching { TrackMatteMode.valueOf(o.optString("matte", "NONE")) }.getOrDefault(TrackMatteMode.NONE),
  )

  fun animeExtToJson(a: AnimeStudioExtConfig): JSONObject = JSONObject().apply {
    put("outline", a.characterOutlineEnabled); put("outThk", a.outlineThicknessPx.toDouble()); put("outCol", a.outlineColorArgb)
    put("cel", a.celShadingEnabled); put("celBands", a.celBands)
    put("spot", a.spotlightEnabled); put("spotX", a.spotlightCenterX.toDouble()); put("spotY", a.spotlightCenterY.toDouble()); put("spotR", a.spotlightRadius.toDouble())
    put("eye", a.eyeHighlightEnabled); put("eyeInt", a.eyeSparkleIntensity.toDouble())
    put("hair", a.hairHighlightEnabled); put("hairAng", a.hairSheenAngleDeg.toDouble())
    put("sil", a.silhouetteModeEnabled); put("manga", a.mangaPanelModeEnabled); put("mangaCols", a.mangaPanelColumns)
    put("spdBlur", a.animeSpeedBlurEnabled); put("spdStr", a.speedBlurStrength.toDouble())
    put("edgeGlow", a.edgeGlowEnabled); put("edgeCol", a.edgeGlowColorArgb); put("styliser", a.realtimeStyliserEnabled)
  }

  fun animeExtFromJson(o: JSONObject?): AnimeStudioExtConfig = if (o == null) AnimeStudioExtConfig() else AnimeStudioExtConfig(
    characterOutlineEnabled = o.optBoolean("outline", false),
    outlineThicknessPx = o.optDouble("outThk", 2.5).toFloat(),
    outlineColorArgb = o.optLong("outCol", 0xFF0A0C12L),
    celShadingEnabled = o.optBoolean("cel", false),
    celBands = o.optInt("celBands", 4),
    spotlightEnabled = o.optBoolean("spot", false),
    spotlightCenterX = o.optDouble("spotX", 0.5).toFloat(),
    spotlightCenterY = o.optDouble("spotY", 0.44).toFloat(),
    spotlightRadius = o.optDouble("spotR", 0.36).toFloat(),
    eyeHighlightEnabled = o.optBoolean("eye", false),
    eyeSparkleIntensity = o.optDouble("eyeInt", 0.65).toFloat(),
    hairHighlightEnabled = o.optBoolean("hair", false),
    hairSheenAngleDeg = o.optDouble("hairAng", 28.0).toFloat(),
    silhouetteModeEnabled = o.optBoolean("sil", false),
    mangaPanelModeEnabled = o.optBoolean("manga", false),
    mangaPanelColumns = o.optInt("mangaCols", 2),
    animeSpeedBlurEnabled = o.optBoolean("spdBlur", false),
    speedBlurStrength = o.optDouble("spdStr", 0.55).toFloat(),
    edgeGlowEnabled = o.optBoolean("edgeGlow", false),
    edgeGlowColorArgb = o.optLong("edgeCol", 0xFF38BDF8L),
    realtimeStyliserEnabled = o.optBoolean("styliser", false),
  )

  fun typographyToJson(t: TypographySuiteConfig): JSONObject = JSONObject().apply {
    put("en", t.enabled)
    put("tpl", t.template.name)
    put("style", t.stylePreset.name)
    put("wordHi", t.wordHighlightEnabled)
    put("trk", t.trackingPx.toDouble()); put("trkAnim", t.trackingAnimated)
    put("p3d", t.perspective3dEnabled); put("pitch", t.perspectivePitchDeg.toDouble()); put("yaw", t.perspectiveYawDeg.toDouble())
    put("avoid", t.collisionAvoidanceEnabled)
    put("morph", t.morphEnabled); put("morphTxt", t.morphTargetText)
    put("lPhys", t.letterPhysicsEnabled); put("lGrav", t.letterGravity.toDouble())
    put("lang", t.translationLanguage)
    put("cues", JSONArray().apply {
      t.cues.forEach { c ->
        put(JSONObject().apply {
          put("id", c.id); put("s", c.startTick); put("e", c.endTick); put("t", c.text)
          if (c.translatedText != null) put("tr", c.translatedText)
        })
      }
    })
  }

  fun typographyFromJson(o: JSONObject?): TypographySuiteConfig {
    if (o == null) return TypographySuiteConfig()
    val arr = o.optJSONArray("cues") ?: JSONArray()
    val cues = buildList {
      for (i in 0 until arr.length()) {
        val c = arr.getJSONObject(i)
        add(
          SubtitleCue(
            id = c.optString("id", "cue_$i"),
            startTick = c.optLong("s", 0L),
            endTick = c.optLong("e", 1000L),
            text = c.optString("t", ""),
            translatedText = if (c.has("tr") && !c.isNull("tr")) c.optString("tr") else null,
          ),
        )
      }
    }
    return TypographySuiteConfig(
      enabled = o.optBoolean("en", false),
      template = runCatching { KineticTypographyTemplate.valueOf(o.optString("tpl", "PUNCH_BOUNCE")) }
        .getOrDefault(KineticTypographyTemplate.PUNCH_BOUNCE),
      stylePreset = runCatching { SubtitlePresetStyle.valueOf(o.optString("style", "CLEAN_CINEMA")) }
        .getOrDefault(SubtitlePresetStyle.CLEAN_CINEMA),
      wordHighlightEnabled = o.optBoolean("wordHi", false),
      trackingPx = o.optDouble("trk", 2.0).toFloat(),
      trackingAnimated = o.optBoolean("trkAnim", false),
      perspective3dEnabled = o.optBoolean("p3d", false),
      perspectivePitchDeg = o.optDouble("pitch", 12.0).toFloat(),
      perspectiveYawDeg = o.optDouble("yaw", -10.0).toFloat(),
      collisionAvoidanceEnabled = o.optBoolean("avoid", true),
      morphEnabled = o.optBoolean("morph", false),
      morphTargetText = o.optString("morphTxt", ""),
      letterPhysicsEnabled = o.optBoolean("lPhys", false),
      letterGravity = o.optDouble("lGrav", 0.45).toFloat(),
      translationLanguage = o.optString("lang", "EN"),
      cues = cues,
    )
  }

  fun physicsToJson(p: PhysicsSimConfig): JSONObject = JSONObject().apply {
    put("preset", p.preset.name)
    put("rigid", p.rigidBodyEnabled); put("grav", p.gravityAccel.toDouble()); put("bounce", p.restitutionBounce.toDouble())
    put("cloth", p.clothSimEnabled); put("wind", p.clothWindForce.toDouble())
    put("spring", p.springEnabled); put("stiff", p.springStiffness.toDouble()); put("damp", p.springDamping.toDouble())
    put("coll", p.collisionDetectionEnabled); put("pColl", p.particleCollisionEnabled); put("pCount", p.particleCount)
    put("path", p.pathDeformEnabled); put("bend", p.pathBendAmount.toDouble())
    put("warp", p.meshWarpEnabled); put("warpGrid", JSONArray(p.meshWarpOffsetNorm.map { it.toDouble() }))
    put("liq", p.liquidMorphEnabled); put("visc", p.liquidViscosity.toDouble())
    put("frac", p.fractureEnabled); put("shards", p.fractureShards)
  }

  fun physicsFromJson(o: JSONObject?): PhysicsSimConfig {
    if (o == null) return PhysicsSimConfig()
    val wArr = o.optJSONArray("warpGrid") ?: JSONArray()
    val warpGrid = if (wArr.length() == 16) {
      List(16) { idx -> wArr.optDouble(idx, 0.0).toFloat() }
    } else {
      List(16) { 0f }
    }
    return PhysicsSimConfig(
      preset = runCatching { PhysicsPreset.valueOf(o.optString("preset", "NONE")) }.getOrDefault(PhysicsPreset.NONE),
      rigidBodyEnabled = o.optBoolean("rigid", false),
      gravityAccel = o.optDouble("grav", 9.8).toFloat(),
      restitutionBounce = o.optDouble("bounce", 0.58).toFloat(),
      clothSimEnabled = o.optBoolean("cloth", false),
      clothWindForce = o.optDouble("wind", 0.45).toFloat(),
      springEnabled = o.optBoolean("spring", false),
      springStiffness = o.optDouble("stiff", 180.0).toFloat(),
      springDamping = o.optDouble("damp", 14.0).toFloat(),
      collisionDetectionEnabled = o.optBoolean("coll", false),
      particleCollisionEnabled = o.optBoolean("pColl", false),
      particleCount = o.optInt("pCount", 18).coerceIn(1, 24),
      pathDeformEnabled = o.optBoolean("path", false),
      pathBendAmount = o.optDouble("bend", 0.35).toFloat(),
      meshWarpEnabled = o.optBoolean("warp", false),
      meshWarpOffsetNorm = warpGrid,
      liquidMorphEnabled = o.optBoolean("liq", false),
      liquidViscosity = o.optDouble("visc", 0.55).toFloat(),
      fractureEnabled = o.optBoolean("frac", false),
      fractureShards = o.optInt("shards", 12),
    )
  }

  fun colorExtToJson(c: ColorFinishingExtConfig): JSONObject = JSONObject().apply {
    put("scope", c.scopeMode.name); put("skinLine", c.skinToneLineEnabled)
    put("selCol", c.selectiveColorEnabled); put("selHue", c.selectiveHueDeg.toDouble()); put("selW", c.selectiveHueWidthDeg.toDouble())
    put("hsl", c.hslQualifierEnabled); put("hslMatte", c.hslShowMatte)
    put("hMin", c.hslMinHueDeg.toDouble()); put("hMax", c.hslMaxHueDeg.toDouble())
    put("sMin", c.hslMinSat.toDouble()); put("lMin", c.hslMinLuma.toDouble())
    put("stock", c.filmStock.name); put("grain", c.filmGrainIntensity.toDouble()); put("grainSz", c.filmGrainSize.toDouble())
    put("safe", c.broadcastSafeRec709)
  }

  fun colorExtFromJson(o: JSONObject?): ColorFinishingExtConfig = if (o == null) ColorFinishingExtConfig() else ColorFinishingExtConfig(
    scopeMode = runCatching { ColorScopeMode.valueOf(o.optString("scope", "NONE")) }.getOrDefault(ColorScopeMode.NONE),
    skinToneLineEnabled = o.optBoolean("skinLine", false),
    selectiveColorEnabled = o.optBoolean("selCol", false),
    selectiveHueDeg = o.optDouble("selHue", 15.0).toFloat(),
    selectiveHueWidthDeg = o.optDouble("selW", 32.0).toFloat(),
    hslQualifierEnabled = o.optBoolean("hsl", false),
    hslShowMatte = o.optBoolean("hslMatte", false),
    hslMinHueDeg = o.optDouble("hMin", 0.0).toFloat(),
    hslMaxHueDeg = o.optDouble("hMax", 55.0).toFloat(),
    hslMinSat = o.optDouble("sMin", 0.15).toFloat(),
    hslMinLuma = o.optDouble("lMin", 0.12).toFloat(),
    filmStock = runCatching { FilmStockPreset.valueOf(o.optString("stock", "NONE")) }.getOrDefault(FilmStockPreset.NONE),
    filmGrainIntensity = o.optDouble("grain", 0.0).toFloat(),
    filmGrainSize = o.optDouble("grainSz", 1.2).toFloat(),
    broadcastSafeRec709 = o.optBoolean("safe", false),
  )

  fun audioExtToJson(a: AudioProExtConfig): JSONObject = JSONObject().apply {
    put("spec", a.spectrogramEnabled)
    put("voc", a.vocalIsolationEnabled); put("vocMix", a.vocalIsolationMix.toDouble())
    put("bus", a.stemBus.name)
    put("att", a.transientAttack.toDouble()); put("sus", a.transientSustain.toDouble())
    put("width", a.stereoWidth.toDouble())
    put("eqL", a.eqLowDb.toDouble()); put("eqM", a.eqMidDb.toDouble()); put("eqH", a.eqHighDb.toDouble())
    put("lufs", a.targetLufs.toDouble()); put("dist", a.beatDistortionAmount.toDouble())
  }

  fun audioExtFromJson(o: JSONObject?): AudioProExtConfig = if (o == null) AudioProExtConfig() else AudioProExtConfig(
    spectrogramEnabled = o.optBoolean("spec", false),
    vocalIsolationEnabled = o.optBoolean("voc", false),
    vocalIsolationMix = o.optDouble("vocMix", 0.8).toFloat(),
    stemBus = runCatching { AudioStemBus.valueOf(o.optString("bus", "MASTER")) }.getOrDefault(AudioStemBus.MASTER),
    transientAttack = o.optDouble("att", 0.0).toFloat(),
    transientSustain = o.optDouble("sus", 0.0).toFloat(),
    stereoWidth = o.optDouble("width", 1.0).toFloat(),
    eqLowDb = o.optDouble("eqL", 0.0).toFloat(),
    eqMidDb = o.optDouble("eqM", 0.0).toFloat(),
    eqHighDb = o.optDouble("eqH", 0.0).toFloat(),
    targetLufs = o.optDouble("lufs", -14.0).toFloat(),
    beatDistortionAmount = o.optDouble("dist", 0.0).toFloat(),
  )

  fun creatorMetaToJson(m: CreatorWorkflowMeta): JSONObject = JSONObject().apply {
    put("notes", m.projectNotes)
    put("profile", m.shortcutProfile.name)
    put("storyboard", JSONArray().apply {
      m.storyboard.forEach { card ->
        put(JSONObject().apply {
          put("id", card.id)
          if (card.clipId != null) put("clipId", card.clipId)
          put("title", card.title); put("note", card.sceneNote); put("dur", card.durationMs); put("tag", card.tag)
        })
      }
    })
    put("shots", JSONArray().apply {
      m.shotList.forEach { s ->
        put(JSONObject().apply {
          put("id", s.id); put("code", s.shotCode); put("desc", s.description)
          put("type", s.shotType); put("done", s.completed)
          if (s.linkedClipId != null) put("clipId", s.linkedClipId)
        })
      }
    })
    put("assetMeta", JSONArray().apply {
      m.assetMetaOverrides.values.forEach { a ->
        put(JSONObject().apply {
          put("assetId", a.assetId); put("reel", a.reelName); put("tags", JSONArray(a.tags))
          put("note", a.note)
          if (a.fpsLabelOverride != null) put("fps", a.fpsLabelOverride)
        })
      }
    })
    put("macros", JSONArray().apply {
      m.macros.forEach { mac ->
        put(JSONObject().apply {
          put("id", mac.id); put("name", mac.name); put("desc", mac.description)
          put("steps", JSONArray().apply {
            mac.steps.forEach { st ->
              put(JSONObject().apply { put("k", st.actionKey); put("p", st.param) })
            }
          })
        })
      }
    })
  }

  fun creatorMetaFromJson(o: JSONObject?): CreatorWorkflowMeta {
    if (o == null) return CreatorWorkflowMeta()
    val sbArr = o.optJSONArray("storyboard") ?: JSONArray()
    val storyboard = buildList {
      for (i in 0 until sbArr.length()) {
        val c = sbArr.getJSONObject(i)
        add(
          StoryboardCard(
            id = c.optString("id", "sb_$i"),
            clipId = if (c.has("clipId") && !c.isNull("clipId")) c.optString("clipId") else null,
            title = c.optString("title", "Scene ${i + 1}"),
            sceneNote = c.optString("note", ""),
            durationMs = c.optLong("dur", 1800L),
            tag = c.optString("tag", "Scene"),
          ),
        )
      }
    }
    val shArr = o.optJSONArray("shots") ?: JSONArray()
    val shots = buildList {
      for (i in 0 until shArr.length()) {
        val s = shArr.getJSONObject(i)
        add(
          ShotListItem(
            id = s.optString("id", "sh_$i"),
            shotCode = s.optString("code", "S${i + 1}"),
            description = s.optString("desc", ""),
            shotType = s.optString("type", "MS"),
            completed = s.optBoolean("done", false),
            linkedClipId = if (s.has("clipId") && !s.isNull("clipId")) s.optString("clipId") else null,
          ),
        )
      }
    }
    val amArr = o.optJSONArray("assetMeta") ?: JSONArray()
    val assetMeta = linkedMapOf<String, AssetMetadataOverride>()
    for (i in 0 until amArr.length()) {
      val a = amArr.getJSONObject(i)
      val id = a.optString("assetId", "")
      if (id.isNotBlank()) {
        val tArr = a.optJSONArray("tags") ?: JSONArray()
        val tags = buildList { for (j in 0 until tArr.length()) add(tArr.optString(j)) }
        assetMeta[id] = AssetMetadataOverride(
          assetId = id,
          reelName = a.optString("reel", ""),
          tags = tags,
          note = a.optString("note", ""),
          fpsLabelOverride = if (a.has("fps") && !a.isNull("fps")) a.optString("fps") else null,
        )
      }
    }
    val mcArr = o.optJSONArray("macros") ?: JSONArray()
    val macros = buildList {
      for (i in 0 until mcArr.length()) {
        val m = mcArr.getJSONObject(i)
        val stArr = m.optJSONArray("steps") ?: JSONArray()
        val steps = buildList {
          for (j in 0 until stArr.length()) {
            val st = stArr.getJSONObject(j)
            add(WorkflowMacroStep(st.optString("k", ""), st.optString("p", "")))
          }
        }
        add(
          WorkflowMacro(
            id = m.optString("id", "mc_$i"),
            name = m.optString("name", "Macro"),
            description = m.optString("desc", ""),
            steps = steps,
          ),
        )
      }
    }
    return CreatorWorkflowMeta(
      projectNotes = o.optString("notes", ""),
      storyboard = storyboard,
      shotList = shots,
      assetMetaOverrides = assetMeta,
      shortcutProfile = runCatching { ShortcutProfile.valueOf(o.optString("profile", "NERD_MOTION_PRO")) }
        .getOrDefault(ShortcutProfile.NERD_MOTION_PRO),
      macros = macros,
    )
  }

  fun multiCamToJson(list: List<MultiCamSyncGroup>): JSONArray = JSONArray().apply {
    list.forEach { g ->
      put(JSONObject().apply {
        put("id", g.id); put("name", g.name)
        put("clips", JSONArray(g.clipIds))
        if (g.activeClipId != null) put("active", g.activeClipId)
        put("conf", g.syncConfidence.toDouble())
        put("offsets", JSONObject().apply { g.offsetByClipId.forEach { (k, v) -> put(k, v) } })
      })
    }
  }

  fun multiCamFromJson(arr: JSONArray?): List<MultiCamSyncGroup> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val g = arr.getJSONObject(i)
        val cArr = g.optJSONArray("clips") ?: JSONArray()
        val clipIds = buildList { for (j in 0 until cArr.length()) add(cArr.optString(j)) }
        val offObj = g.optJSONObject("offsets")
        val offsets = linkedMapOf<String, Long>()
        if (offObj != null) {
          val keys = offObj.keys()
          while (keys.hasNext()) {
            val k = keys.next()
            offsets[k] = offObj.optLong(k, 0L)
          }
        }
        add(
          MultiCamSyncGroup(
            id = g.optString("id", "mc_$i"),
            name = g.optString("name", "Multi-Cam Bank"),
            clipIds = clipIds,
            activeClipId = if (g.has("active") && !g.isNull("active")) g.optString("active") else null,
            offsetByClipId = offsets,
            syncConfidence = g.optDouble("conf", 0.0).toFloat(),
          ),
        )
      }
    }
  }

  fun sandboxToJson(list: List<SandboxBranch>): JSONArray = JSONArray().apply {
    list.forEach { b ->
      put(JSONObject().apply {
        put("id", b.id); put("name", b.name); put("ts", b.createdAtEpochMs)
        put("clips", b.clipCount); put("json", b.snapshotJson)
      })
    }
  }

  fun sandboxFromJson(arr: JSONArray?): List<SandboxBranch> {
    if (arr == null) return emptyList()
    return buildList {
      for (i in 0 until arr.length()) {
        val b = arr.getJSONObject(i)
        add(
          SandboxBranch(
            id = b.optString("id", "sbx_$i"),
            name = b.optString("name", "Branch"),
            createdAtEpochMs = b.optLong("ts", 0L),
            clipCount = b.optInt("clips", 0),
            snapshotJson = b.optString("json", ""),
          ),
        )
      }
    }
  }
}
