package com.example.vanta.data.project

import com.example.vanta.core.model.AnimeAuraColor
import com.example.vanta.core.model.AnimeCaptionStyle
import com.example.vanta.core.model.AnimeParticleTheme
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.AudioAdjustments
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.CameraRigSettings
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ClipTransform
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.CompositorNode
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.FrameInterpolationMode
import com.example.vanta.core.model.FxCategory
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.NodeCompositorGraph
import com.example.vanta.core.model.NodeConnection
import com.example.vanta.core.model.NodeGroupDefinition
import com.example.vanta.core.model.NodeParamKeyframe
import com.example.vanta.core.model.NodeStudioMode
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.QualityEnhancementSettings
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.model.RippleStyle
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.TimelineTrack
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VANTA_PROJECT_SCHEMA_VERSION
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VantaSequence
import com.example.vanta.core.model.VelocityKeyframePoint
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.model.VelocityProfile
import com.example.vanta.core.time.RationalRate
import org.json.JSONArray
import org.json.JSONObject

/**
 * Versioned JSON serializer/deserializer for VANTA projects.
 * Preserves exact integer timeline ticks and rational frame rates.
 */
object VantaProjectSerializer {

  private val knownProjectKeys = setOf(
    "schemaVersion", "id", "name", "createdAtEpochMs", "updatedAtEpochMs",
    "activeSequenceId", "sequenceStack", "playheadTicks", "mediaPool", "sequences",
    "referenceMedia", "effectChains", "historyCheckpoints", "motionDna",
    "creatorMeta", "multiCamGroups", "sandboxBranches", "audioTrackLicenses",
  )

  private val knownSequenceKeys = setOf(
    "id", "name", "width", "height", "frameRate", "tracks", "markers", "beatGrid",
  )

  private val knownClipKeys = setOf(
    "id", "mediaAssetId", "label", "trackType", "timelineStartTicks", "sourceInTicks",
    "sourceOutTicks", "speed", "groupId", "parentClipId", "nestedSequenceId", "isEnabled", "isLocked",
    "clipRole", "isFreezeFrame", "freezeHoldSourceTick", "reversedVideoProxyUri",
    "transform", "color", "audio",
    "audioPro", "camera", "velocity", "ripple", "quality", "effects", "keyframes",
    "animeFx", "nodeGraph", "maskPolygon", "perspectiveWarp", "creativeFx",
    "relighting", "objectRemoval",
    "clipNote", "jlCut", "visualComp", "animeExt", "typography", "physics", "colorExt", "audioProExt",
    "overlayPresetId", "overlayTintArgb", "characterImpact",
  )

  fun toJsonString(project: VantaProject, pretty: Boolean = true): String {
    val root = JSONObject().apply {
      put("schemaVersion", project.schemaVersion.coerceAtLeast(VANTA_PROJECT_SCHEMA_VERSION))
      put("id", project.id)
      put("name", project.name)
      put("createdAtEpochMs", project.createdAtEpochMs)
      put("updatedAtEpochMs", project.updatedAtEpochMs)
      put("activeSequenceId", project.activeSequenceId)
      put("sequenceStack", JSONArray(project.sequenceStack))
      put("playheadTicks", project.playheadTicks)
      put("mediaPool", JSONArray().apply {
        project.mediaPool.forEach { put(assetToJson(it)) }
      })
      put("sequences", JSONArray().apply {
        project.sequences.forEach { put(sequenceToJson(it)) }
      })
      put("referenceMedia", VantaExpansionJsonCodec.referenceMediaToJson(project.referenceMedia))
      put("effectChains", JSONArray().apply {
        project.effectChains.forEach { put(VantaExpansionJsonCodec.effectChainToJson(it)) }
      })
      put("historyCheckpoints", VantaExpansionJsonCodec.checkpointsToJson(project.historyCheckpoints))
      project.motionDna?.let { put("motionDna", VantaExpansionJsonCodec.motionDnaToJson(it)) }
      put("creatorMeta", NerdMotionSuiteJsonCodec.creatorMetaToJson(project.creatorMeta))
      put("multiCamGroups", NerdMotionSuiteJsonCodec.multiCamToJson(project.multiCamGroups))
      put("sandboxBranches", NerdMotionSuiteJsonCodec.sandboxToJson(project.sandboxBranches))
      if (project.audioTrackLicenses.isNotEmpty()) {
        put("audioTrackLicenses", JSONObject().apply {
          project.audioTrackLicenses.forEach { (assetId, lic) ->
            put(assetId, JSONObject().apply {
              put("assetId", lic.assetId)
              put("trackId", lic.trackId)
              put("title", lic.title)
              put("artistName", lic.artistName)
              put("artistId", lic.artistId)
              put("personalNonCommercialAllowed", lic.personalNonCommercialAllowed)
              put("commercialAllowed", lic.commercialAllowed)
              put("nerdMotionExportAllowed", lic.nerdMotionExportAllowed)
              put("externalPlatformNotes", lic.externalPlatformNotes)
              put("attributionRequired", lic.attributionRequired)
              put("attributionText", lic.attributionText)
              put("licenceSummary", lic.licenceSummary)
              put("copyrightOwnershipStatement", lic.copyrightOwnershipStatement)
              put("status", lic.status)
              lic.expiresAtEpochMs?.let { put("expiresAtEpochMs", it) }
            })
          }
        })
      }
      VantaExpansionJsonCodec.mergeUnknownFields(this, project.unknownFieldsJson)
    }
    return if (pretty) root.toString(2) else root.toString()
  }

  fun fromJsonString(raw: String): VantaProject {
    val root = JSONObject(raw)
    val schemaVersion = root.optInt("schemaVersion", 1)
    require(schemaVersion in 1..VANTA_PROJECT_SCHEMA_VERSION) {
      "Unsupported VANTA project schema version: $schemaVersion"
    }

    val mediaArray = root.optJSONArray("mediaPool") ?: JSONArray()
    val mediaPool = buildList {
      for (i in 0 until mediaArray.length()) {
        add(assetFromJson(mediaArray.getJSONObject(i)))
      }
    }

    val seqArray = root.optJSONArray("sequences") ?: JSONArray()
    val sequences = buildList {
      for (i in 0 until seqArray.length()) {
        add(sequenceFromJson(seqArray.getJSONObject(i)))
      }
    }.ifEmpty { listOf(VantaSequence(id = "main_seq", name = "Main Sequence")) }

    val activeSeqId = root.optString("activeSequenceId", sequences.first().id)
    val stackArr = root.optJSONArray("sequenceStack")
    val sequenceStack = if (stackArr != null && stackArr.length() > 0) {
      buildList { for (i in 0 until stackArr.length()) add(stackArr.getString(i)) }
    } else {
      listOf(activeSeqId)
    }

    val chainsArr = root.optJSONArray("effectChains") ?: JSONArray()
    val effectChains = buildList {
      for (i in 0 until chainsArr.length()) {
        add(VantaExpansionJsonCodec.effectChainFromJson(chainsArr.getJSONObject(i)))
      }
    }

    return VantaProject(
      schemaVersion = schemaVersion,
      id = root.getString("id"),
      name = root.optString("name", "Untitled Edit"),
      createdAtEpochMs = root.optLong("createdAtEpochMs", System.currentTimeMillis()),
      updatedAtEpochMs = root.optLong("updatedAtEpochMs", System.currentTimeMillis()),
      activeSequenceId = activeSeqId,
      sequenceStack = sequenceStack,
      sequences = sequences,
      mediaPool = mediaPool,
      playheadTicks = root.optLong("playheadTicks", 0L),
      referenceMedia = root.optJSONObject("referenceMedia")
        ?.let { VantaExpansionJsonCodec.referenceMediaFromJson(it) }
        ?: com.example.vanta.core.model.ReferenceMediaConfig(),
      effectChains = effectChains,
      motionDna = root.optJSONObject("motionDna")?.let { VantaExpansionJsonCodec.motionDnaFromJson(it) },
      historyCheckpoints = VantaExpansionJsonCodec.checkpointsFromJson(root.optJSONArray("historyCheckpoints")),
      creatorMeta = NerdMotionSuiteJsonCodec.creatorMetaFromJson(root.optJSONObject("creatorMeta")),
      multiCamGroups = NerdMotionSuiteJsonCodec.multiCamFromJson(root.optJSONArray("multiCamGroups")),
      sandboxBranches = NerdMotionSuiteJsonCodec.sandboxFromJson(root.optJSONArray("sandboxBranches")),
      audioTrackLicenses = parseAudioTrackLicenses(root.optJSONObject("audioTrackLicenses")),
      unknownFieldsJson = VantaExpansionJsonCodec.extractUnknownFields(root, knownProjectKeys),
    )
  }

  private fun parseAudioTrackLicenses(
    obj: JSONObject?,
  ): Map<String, com.example.vanta.core.model.ProjectAudioLicenseInfo> {
    if (obj == null) return emptyMap()
    val out = linkedMapOf<String, com.example.vanta.core.model.ProjectAudioLicenseInfo>()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val key = keys.next()
      val item = obj.optJSONObject(key) ?: continue
      out[key] = com.example.vanta.core.model.ProjectAudioLicenseInfo(
        assetId = item.optString("assetId", key),
        trackId = item.optString("trackId", ""),
        title = item.optString("title", ""),
        artistName = item.optString("artistName", ""),
        artistId = item.optString("artistId", ""),
        personalNonCommercialAllowed = item.optBoolean("personalNonCommercialAllowed", true),
        commercialAllowed = item.optBoolean("commercialAllowed", false),
        nerdMotionExportAllowed = item.optBoolean("nerdMotionExportAllowed", true),
        externalPlatformNotes = item.optString(
          "externalPlatformNotes",
          com.example.vanta.core.model.DEFAULT_EXTERNAL_PLATFORM_NOTICE,
        ),
        attributionRequired = item.optBoolean("attributionRequired", true),
        attributionText = item.optString("attributionText", ""),
        licenceSummary = item.optString("licenceSummary", ""),
        copyrightOwnershipStatement = item.optString("copyrightOwnershipStatement", ""),
        status = item.optString("status", com.example.vanta.core.model.MusicSubmissionStatus.APPROVED.name),
        expiresAtEpochMs = if (item.has("expiresAtEpochMs") && !item.isNull("expiresAtEpochMs")) {
          item.optLong("expiresAtEpochMs")
        } else {
          null
        },
      )
    }
    return out
  }

  private fun rateToJson(rate: RationalRate): JSONObject = JSONObject().apply {
    put("numerator", rate.numerator)
    put("denominator", rate.denominator)
    put("label", rate.label)
  }

  private fun rateFromJson(obj: JSONObject): RationalRate = RationalRate(
    numerator = obj.optInt("numerator", 60),
    denominator = obj.optInt("denominator", 1),
    label = obj.optString("label", "60 fps"),
  )

  private fun assetToJson(asset: MediaAsset): JSONObject = JSONObject().apply {
    put("id", asset.id)
    put("displayName", asset.displayName)
    put("uriString", asset.uriString)
    put("mimeType", asset.mimeType)
    put("type", asset.type.name)
    put("durationTicks", asset.durationTicks)
    put("width", asset.width)
    put("height", asset.height)
    asset.frameRate?.let { put("frameRate", rateToJson(it)) }
    put("hasAudio", asset.hasAudio)
    put("sampleRateHz", asset.sampleRateHz)
    put("channelCount", asset.channelCount)
    put("fileSizeBytes", asset.fileSizeBytes)
    if (asset.thumbnailPath != null) put("thumbnailPath", asset.thumbnailPath)
    put("waveformPeaks", JSONArray(asset.waveformPeaks.map { it.toDouble() }))
    put("importedAtEpochMs", asset.importedAtEpochMs)
  }

  private fun assetFromJson(obj: JSONObject): MediaAsset {
    val peaksArr = obj.optJSONArray("waveformPeaks") ?: JSONArray()
    val peaks = buildList {
      for (i in 0 until peaksArr.length()) {
        add(peaksArr.optDouble(i, 0.0).toFloat())
      }
    }
    return MediaAsset(
      id = obj.getString("id"),
      displayName = obj.optString("displayName", "Clip"),
      uriString = obj.getString("uriString"),
      mimeType = obj.optString("mimeType", "video/mp4"),
      type = runCatching { MediaType.valueOf(obj.getString("type")) }.getOrDefault(MediaType.VIDEO),
      durationTicks = obj.optLong("durationTicks", 0L),
      width = obj.optInt("width", 0),
      height = obj.optInt("height", 0),
      frameRate = obj.optJSONObject("frameRate")?.let { rateFromJson(it) },
      hasAudio = obj.optBoolean("hasAudio", false),
      sampleRateHz = obj.optInt("sampleRateHz", 0),
      channelCount = obj.optInt("channelCount", 0),
      fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
      thumbnailPath = if (obj.has("thumbnailPath") && !obj.isNull("thumbnailPath")) {
        obj.getString("thumbnailPath")
      } else {
        null
      },
      waveformPeaks = peaks,
      importedAtEpochMs = obj.optLong("importedAtEpochMs", System.currentTimeMillis()),
    )
  }

  private fun sequenceToJson(seq: VantaSequence): JSONObject = JSONObject().apply {
    put("id", seq.id)
    put("name", seq.name)
    put("width", seq.width)
    put("height", seq.height)
    put("frameRate", rateToJson(seq.frameRate))
    put("tracks", JSONArray().apply { seq.tracks.forEach { put(trackToJson(it)) } })
    put("markers", JSONArray().apply { seq.markers.forEach { put(markerToJson(it)) } })
    put("beatGrid", VantaExpansionJsonCodec.beatGridToJson(seq.beatGrid))
    VantaExpansionJsonCodec.mergeUnknownFields(this, seq.unknownFieldsJson)
  }

  private fun sequenceFromJson(obj: JSONObject): VantaSequence {
    val tracksArr = obj.optJSONArray("tracks") ?: JSONArray()
    val tracks = buildList {
      for (i in 0 until tracksArr.length()) {
        add(trackFromJson(tracksArr.getJSONObject(i)))
      }
    }.ifEmpty { VantaSequence.defaultTracks() }

    val markersArr = obj.optJSONArray("markers") ?: JSONArray()
    val markers = buildList {
      for (i in 0 until markersArr.length()) {
        add(markerFromJson(markersArr.getJSONObject(i)))
      }
    }

    return VantaSequence(
      id = obj.getString("id"),
      name = obj.optString("name", "Main Sequence"),
      width = obj.optInt("width", 1920),
      height = obj.optInt("height", 1080),
      frameRate = obj.optJSONObject("frameRate")?.let { rateFromJson(it) } ?: RationalRate.FPS_60,
      tracks = tracks,
      markers = markers,
      beatGrid = obj.optJSONObject("beatGrid")?.let { VantaExpansionJsonCodec.beatGridFromJson(it) }
        ?: com.example.vanta.core.model.BeatTempoGrid(),
      unknownFieldsJson = VantaExpansionJsonCodec.extractUnknownFields(obj, knownSequenceKeys),
    )
  }

  private fun trackToJson(track: TimelineTrack): JSONObject = JSONObject().apply {
    put("id", track.id)
    put("name", track.name)
    put("type", track.type.name)
    put("index", track.index)
    put("heightDp", track.heightDp.toDouble())
    put("isMuted", track.isMuted)
    put("isSolo", track.isSolo)
    put("isLocked", track.isLocked)
    put("isVisible", track.isVisible)
    if (track.folderName != null) put("folderName", track.folderName)
    put("folderCollapsed", track.folderCollapsed)
    put("clips", JSONArray().apply { track.clips.forEach { put(clipToJson(it)) } })
  }

  private fun trackFromJson(obj: JSONObject): TimelineTrack {
    val clipsArr = obj.optJSONArray("clips") ?: JSONArray()
    val clips = buildList {
      for (i in 0 until clipsArr.length()) {
        add(clipFromJson(clipsArr.getJSONObject(i)))
      }
    }
    return TimelineTrack(
      id = obj.getString("id"),
      name = obj.optString("name", "V1"),
      type = runCatching { TrackType.valueOf(obj.getString("type")) }.getOrDefault(TrackType.VIDEO),
      index = obj.optInt("index", 0),
      heightDp = obj.optDouble("heightDp", 56.0).toFloat(),
      isMuted = obj.optBoolean("isMuted", false),
      isSolo = obj.optBoolean("isSolo", false),
      isLocked = obj.optBoolean("isLocked", false),
      isVisible = obj.optBoolean("isVisible", true),
      folderName = if (obj.has("folderName") && !obj.isNull("folderName")) obj.optString("folderName") else null,
      folderCollapsed = obj.optBoolean("folderCollapsed", false),
      clips = clips,
    )
  }

  private fun clipToJson(clip: TimelineClip): JSONObject = JSONObject().apply {
    put("id", clip.id)
    put("mediaAssetId", clip.mediaAssetId)
    put("label", clip.label)
    put("trackType", clip.trackType.name)
    put("timelineStartTicks", clip.timelineStartTicks)
    put("sourceInTicks", clip.sourceInTicks)
    put("sourceOutTicks", clip.sourceOutTicks)
    put("speed", clip.speed.toDouble())
    if (clip.groupId != null) put("groupId", clip.groupId)
    if (clip.parentClipId != null) put("parentClipId", clip.parentClipId)
    if (clip.nestedSequenceId != null) put("nestedSequenceId", clip.nestedSequenceId)
    put("isEnabled", clip.isEnabled)
    put("isLocked", clip.isLocked)
    put("clipRole", clip.clipRole.name)
    put("isFreezeFrame", clip.isFreezeFrame)
    if (clip.freezeHoldSourceTick != null) put("freezeHoldSourceTick", clip.freezeHoldSourceTick)
    if (clip.reversedVideoProxyUri != null) put("reversedVideoProxyUri", clip.reversedVideoProxyUri)
    put("transform", JSONObject().apply {
      put("positionX", clip.transform.positionX.toDouble())
      put("positionY", clip.transform.positionY.toDouble())
      put("scale", clip.transform.scale.toDouble())
      put("rotationDeg", clip.transform.rotationDeg.toDouble())
      put("opacity", clip.transform.opacity.toDouble())
      put("blendMode", clip.transform.blendMode.name)
    })
    put("color", JSONObject().apply {
      put("exposure", clip.color.exposure.toDouble())
      put("contrast", clip.color.contrast.toDouble())
      put("saturation", clip.color.saturation.toDouble())
      put("vibrance", clip.color.vibrance.toDouble())
      put("temperature", clip.color.temperature.toDouble())
      put("tint", clip.color.tint.toDouble())
      put("highlights", clip.color.highlights.toDouble())
      put("shadows", clip.color.shadows.toDouble())
      put("whites", clip.color.whites.toDouble())
      put("blacks", clip.color.blacks.toDouble())
      put("hueShift", clip.color.hueShift.toDouble())
      put("liftGain", clip.color.liftGain.toDouble())
      put("gammaGain", clip.color.gammaGain.toDouble())
      if (clip.color.lutName != null) put("lutName", clip.color.lutName)
      if (clip.color.presetName != null) put("presetName", clip.color.presetName)
    })
    put("audio", JSONObject().apply {
      put("volumeDb", clip.audio.volumeDb.toDouble())
      put("pitch", clip.audio.pitch.toDouble())
      put("fadeInTicks", clip.audio.fadeInTicks)
      put("fadeOutTicks", clip.audio.fadeOutTicks)
      put("noiseGate", clip.audio.noiseGate.toDouble())
      put("isMuted", clip.audio.isMuted)
    })
    put("camera", JSONObject().apply {
      put("preset", clip.camera.preset.name)
      put("panX", clip.camera.panX.toDouble())
      put("panY", clip.camera.panY.toDouble())
      put("zoom", clip.camera.zoom.toDouble())
      put("rollDeg", clip.camera.rollDeg.toDouble())
      put("shakeIntensity", clip.camera.shakeIntensity.toDouble())
      put("shakeFrequency", clip.camera.shakeFrequency.toDouble())
      put("posZ", clip.camera.posZ.toDouble())
      put("pitchXDeg", clip.camera.pitchXDeg.toDouble())
      put("yawYDeg", clip.camera.yawYDeg.toDouble())
      put("focalLengthMm", clip.camera.focalLengthMm.toDouble())
      put("dofBlur", clip.camera.dofBlur.toDouble())
      put("depthParallaxEnabled", clip.camera.depthParallaxEnabled)
      put("depthParallaxStrength", clip.camera.depthParallaxStrength.toDouble())
      put("depthForegroundLayer", clip.camera.depthForegroundLayer)
      put("geometry3dEnabled", clip.camera.geometry3dEnabled)
      put("shadowEnabled3d", clip.camera.shadowEnabled3d)
      put("reflectionEnabled3d", clip.camera.reflectionEnabled3d)
      put("reflectionOpacity3d", clip.camera.reflectionOpacity3d.toDouble())
      put("text3dExtrude", clip.camera.text3dExtrude.toDouble())
    })
    put("velocity", JSONObject().apply {
      put("preset", clip.velocity.preset.name)
      put("isReversed", clip.velocity.isReversed)
      put("isTimeFreeze", clip.velocity.isTimeFreeze)
      put("freezeNormalizedTime", clip.velocity.freezeNormalizedTime.toDouble())
      put("interpolationMode", clip.velocity.interpolationMode.name)
      put("motionBlurAmount", clip.velocity.motionBlurAmount.toDouble())
      put("points", JSONArray().apply {
        clip.velocity.points.forEach { pt ->
          put(JSONObject().apply {
            put("id", pt.id)
            put("t", pt.normalizedTime.toDouble())
            put("s", pt.speedMultiplier.toDouble())
            put("hix", pt.handleInX.toDouble())
            put("hiy", pt.handleInY.toDouble())
            put("hox", pt.handleOutX.toDouble())
            put("hoy", pt.handleOutY.toDouble())
            put("interp", pt.interpolation.name)
          })
        }
      })
    })
    put("ripple", JSONObject().apply {
      put("enabled", clip.ripple.enabled)
      put("style", clip.ripple.style.name)
      put("strength", clip.ripple.strength.toDouble())
      put("radius", clip.ripple.radius.toDouble())
      put("frequency", clip.ripple.frequency.toDouble())
      put("speed", clip.ripple.speed.toDouble())
      put("damping", clip.ripple.damping.toDouble())
      put("directionDeg", clip.ripple.directionDeg.toDouble())
      put("chromaticShift", clip.ripple.chromaticShift.toDouble())
      put("blur", clip.ripple.blur.toDouble())
      put("centerX", clip.ripple.centerX.toDouble())
      put("centerY", clip.ripple.centerY.toDouble())
    })
    put("quality", JSONObject().apply {
      put("smartSharpen", clip.quality.smartSharpen.toDouble())
      put("detailEnhance", clip.quality.detailEnhance.toDouble())
      put("denoise", clip.quality.denoise.toDouble())
      put("deband", clip.quality.deband)
      put("antiAlias", clip.quality.antiAlias)
    })
    put("effects", JSONArray().apply {
      clip.effects.forEach { fx ->
        put(JSONObject().apply {
          put("id", fx.id)
          put("fxId", fx.fxId)
          put("name", fx.name)
          put("category", fx.category.name)
          put("intensity", fx.intensity.toDouble())
          put("opacity", fx.opacity.toDouble())
          put("blendMode", fx.blendMode.name)
          put("isEnabled", fx.isEnabled)
          if (fx.sourceNodeId != null) put("sourceNodeId", fx.sourceNodeId)
          put("targetScope", fx.targetScope.name)
          put("targetClipIds", JSONArray(fx.targetClipIds))
          if (fx.targetGroupId != null) put("targetGroupId", fx.targetGroupId)
          put("maskEnabled", fx.maskEnabled)
          put("maskInverted", fx.maskInverted)
          put("maskFeather", fx.maskFeather.toDouble())
          put("secondaryParam", fx.secondaryParam.toDouble())
        })
      }
    })
    put("keyframes", JSONArray().apply {
      clip.keyframes.forEach { kf ->
        put(JSONObject().apply {
          put("id", kf.id)
          put("property", kf.property.name)
          put("relativeTick", kf.relativeTick)
          put("value", kf.value.toDouble())
          put("interpolation", kf.interpolation.name)
          put("handleInX", kf.handleInX.toDouble())
          put("handleInY", kf.handleInY.toDouble())
          put("handleOutX", kf.handleOutX.toDouble())
          put("handleOutY", kf.handleOutY.toDouble())
          if (kf.targetEffectId != null) put("targetEffectId", kf.targetEffectId)
        })
      }
    })
    put("animeFx", animeStyleToJson(clip.animeFx))
    put("nodeGraph", nodeGraphToJson(clip.nodeGraph))
    put("audioPro", VantaExpansionJsonCodec.audioProToJson(clip.audioPro))
    put("maskPolygon", VantaExpansionJsonCodec.maskPolygonToJson(clip.maskPolygon))
    put("perspectiveWarp", VantaExpansionJsonCodec.perspectiveWarpToJson(clip.perspectiveWarp))
    put("creativeFx", VantaExpansionJsonCodec.creativeFxToJson(clip.creativeFx))
    put("relighting", VantaExpansionJsonCodec.relightingToJson(clip.relighting))
    put("objectRemoval", VantaExpansionJsonCodec.objectRemovalToJson(clip.objectRemoval))
    if (clip.clipNote.isNotEmpty()) put("clipNote", clip.clipNote)
    put("jlCut", NerdMotionSuiteJsonCodec.jlCutToJson(clip.jlCut))
    put("visualComp", NerdMotionSuiteJsonCodec.visualCompToJson(clip.visualComp))
    put("animeExt", NerdMotionSuiteJsonCodec.animeExtToJson(clip.animeExt))
    put("typography", NerdMotionSuiteJsonCodec.typographyToJson(clip.typography))
    put("physics", NerdMotionSuiteJsonCodec.physicsToJson(clip.physics))
    put("colorExt", NerdMotionSuiteJsonCodec.colorExtToJson(clip.colorExt))
    put("audioProExt", NerdMotionSuiteJsonCodec.audioExtToJson(clip.audioProExt))
    if (clip.overlayPresetId != null) put("overlayPresetId", clip.overlayPresetId)
    if (clip.overlayTintArgb != 0xFFFFFFFFL) put("overlayTintArgb", clip.overlayTintArgb)
    put("characterImpact", VantaExpansionJsonCodec.characterImpactToJson(clip.characterImpact))
    VantaExpansionJsonCodec.mergeUnknownFields(this, clip.unknownFieldsJson)
  }

  private fun clipFromJson(obj: JSONObject): TimelineClip {
    val trObj = obj.optJSONObject("transform")
    val transform = if (trObj != null) {
      ClipTransform(
        positionX = trObj.optDouble("positionX", 0.0).toFloat(),
        positionY = trObj.optDouble("positionY", 0.0).toFloat(),
        scale = trObj.optDouble("scale", 1.0).toFloat(),
        rotationDeg = trObj.optDouble("rotationDeg", 0.0).toFloat(),
        opacity = trObj.optDouble("opacity", 1.0).toFloat(),
        blendMode = runCatching { BlendMode.valueOf(trObj.optString("blendMode", "NORMAL")) }
          .getOrDefault(BlendMode.NORMAL),
      )
    } else {
      ClipTransform()
    }

    val colObj = obj.optJSONObject("color")
    val color = if (colObj != null) {
      ColorAdjustments(
        exposure = colObj.optDouble("exposure", 0.0).toFloat(),
        contrast = colObj.optDouble("contrast", 1.0).toFloat(),
        saturation = colObj.optDouble("saturation", 1.0).toFloat(),
        vibrance = colObj.optDouble("vibrance", 0.0).toFloat(),
        temperature = colObj.optDouble("temperature", 0.0).toFloat(),
        tint = colObj.optDouble("tint", 0.0).toFloat(),
        highlights = colObj.optDouble("highlights", 0.0).toFloat(),
        shadows = colObj.optDouble("shadows", 0.0).toFloat(),
        whites = colObj.optDouble("whites", 0.0).toFloat(),
        blacks = colObj.optDouble("blacks", 0.0).toFloat(),
        hueShift = colObj.optDouble("hueShift", 0.0).toFloat(),
        liftGain = colObj.optDouble("liftGain", 0.0).toFloat(),
        gammaGain = colObj.optDouble("gammaGain", 1.0).toFloat(),
        lutName = if (colObj.has("lutName") && !colObj.isNull("lutName")) colObj.getString("lutName") else null,
        presetName = if (colObj.has("presetName") && !colObj.isNull("presetName")) colObj.getString("presetName") else null,
      )
    } else {
      ColorAdjustments()
    }

    val audObj = obj.optJSONObject("audio")
    val audio = if (audObj != null) {
      AudioAdjustments(
        volumeDb = audObj.optDouble("volumeDb", 0.0).toFloat(),
        pitch = audObj.optDouble("pitch", 1.0).toFloat(),
        fadeInTicks = audObj.optLong("fadeInTicks", 0L),
        fadeOutTicks = audObj.optLong("fadeOutTicks", 0L),
        noiseGate = audObj.optDouble("noiseGate", 0.0).toFloat(),
        isMuted = audObj.optBoolean("isMuted", false),
      )
    } else {
      AudioAdjustments()
    }

    val camObj = obj.optJSONObject("camera")
    val camera = if (camObj != null) {
      CameraRigSettings(
        preset = runCatching { CameraMovementPreset.valueOf(camObj.optString("preset", "NONE")) }
          .getOrDefault(CameraMovementPreset.NONE),
        panX = camObj.optDouble("panX", 0.0).toFloat(),
        panY = camObj.optDouble("panY", 0.0).toFloat(),
        zoom = camObj.optDouble("zoom", 1.0).toFloat(),
        rollDeg = camObj.optDouble("rollDeg", 0.0).toFloat(),
        shakeIntensity = camObj.optDouble("shakeIntensity", 0.0).toFloat(),
        shakeFrequency = camObj.optDouble("shakeFrequency", 12.0).toFloat(),
        posZ = camObj.optDouble("posZ", 0.0).toFloat(),
        pitchXDeg = camObj.optDouble("pitchXDeg", 0.0).toFloat(),
        yawYDeg = camObj.optDouble("yawYDeg", 0.0).toFloat(),
        focalLengthMm = camObj.optDouble("focalLengthMm", 35.0).toFloat(),
        dofBlur = camObj.optDouble("dofBlur", 0.0).toFloat(),
        depthParallaxEnabled = camObj.optBoolean("depthParallaxEnabled", false),
        depthParallaxStrength = camObj.optDouble("depthParallaxStrength", 0.45).toFloat(),
        depthForegroundLayer = camObj.optBoolean("depthForegroundLayer", false),
        geometry3dEnabled = camObj.optBoolean("geometry3dEnabled", false),
        shadowEnabled3d = camObj.optBoolean("shadowEnabled3d", false),
        reflectionEnabled3d = camObj.optBoolean("reflectionEnabled3d", false),
        reflectionOpacity3d = camObj.optDouble("reflectionOpacity3d", 0.35).toFloat(),
        text3dExtrude = camObj.optDouble("text3dExtrude", 0.0).toFloat(),
      )
    } else {
      CameraRigSettings()
    }

    val velObj = obj.optJSONObject("velocity")
    val velocity = if (velObj != null) {
      val ptsArr = velObj.optJSONArray("points") ?: JSONArray()
      val pts = buildList {
        for (i in 0 until ptsArr.length()) {
          val p = ptsArr.getJSONObject(i)
          add(
            VelocityKeyframePoint(
              id = p.optString("id", "vp_$i"),
              normalizedTime = p.optDouble("t", i.toDouble()).toFloat(),
              speedMultiplier = p.optDouble("s", 1.0).toFloat(),
              handleInX = p.optDouble("hix", -0.1).toFloat(),
              handleInY = p.optDouble("hiy", 0.0).toFloat(),
              handleOutX = p.optDouble("hox", 0.1).toFloat(),
              handleOutY = p.optDouble("hoy", 0.0).toFloat(),
              interpolation = runCatching { InterpolationMode.valueOf(p.optString("interp", "EASE_IN_OUT")) }
                .getOrDefault(InterpolationMode.EASE_IN_OUT),
            ),
          )
        }
      }
      VelocityProfile(
        preset = runCatching { VelocityPreset.valueOf(velObj.optString("preset", "NORMAL")) }
          .getOrDefault(VelocityPreset.NORMAL),
        points = pts.ifEmpty { VelocityProfile().points },
        isReversed = velObj.optBoolean("isReversed", false),
        isTimeFreeze = velObj.optBoolean("isTimeFreeze", false),
        freezeNormalizedTime = velObj.optDouble("freezeNormalizedTime", 0.5).toFloat(),
        interpolationMode = runCatching {
          FrameInterpolationMode.valueOf(velObj.optString("interpolationMode", "FRAME_BLEND"))
        }.getOrDefault(FrameInterpolationMode.FRAME_BLEND),
        motionBlurAmount = velObj.optDouble("motionBlurAmount", 0.0).toFloat(),
      )
    } else {
      VelocityProfile()
    }

    val ripObj = obj.optJSONObject("ripple")
    val ripple = if (ripObj != null) {
      RippleSettings(
        enabled = ripObj.optBoolean("enabled", false),
        style = runCatching { RippleStyle.valueOf(ripObj.optString("style", "WATER")) }
          .getOrDefault(RippleStyle.WATER),
        strength = ripObj.optDouble("strength", 0.35).toFloat(),
        radius = ripObj.optDouble("radius", 0.6).toFloat(),
        frequency = ripObj.optDouble("frequency", 14.0).toFloat(),
        speed = ripObj.optDouble("speed", 4.0).toFloat(),
        damping = ripObj.optDouble("damping", 0.35).toFloat(),
        directionDeg = ripObj.optDouble("directionDeg", 0.0).toFloat(),
        chromaticShift = ripObj.optDouble("chromaticShift", 0.25).toFloat(),
        blur = ripObj.optDouble("blur", 0.1).toFloat(),
        centerX = ripObj.optDouble("centerX", 0.5).toFloat(),
        centerY = ripObj.optDouble("centerY", 0.5).toFloat(),
      )
    } else {
      RippleSettings()
    }

    val qualObj = obj.optJSONObject("quality")
    val quality = if (qualObj != null) {
      QualityEnhancementSettings(
        smartSharpen = qualObj.optDouble("smartSharpen", 0.0).toFloat(),
        detailEnhance = qualObj.optDouble("detailEnhance", 0.0).toFloat(),
        denoise = qualObj.optDouble("denoise", 0.0).toFloat(),
        deband = qualObj.optBoolean("deband", false),
        antiAlias = qualObj.optBoolean("antiAlias", true),
      )
    } else {
      QualityEnhancementSettings()
    }

    val fxArr = obj.optJSONArray("effects") ?: JSONArray()
    val effects = buildList {
      for (i in 0 until fxArr.length()) {
        val fxObj = fxArr.getJSONObject(i)
        val tIdsArr = fxObj.optJSONArray("targetClipIds") ?: JSONArray()
        val tIds = buildList {
          for (j in 0 until tIdsArr.length()) add(tIdsArr.getString(j))
        }
        add(
          ClipEffectItem(
            id = fxObj.getString("id"),
            fxId = fxObj.getString("fxId"),
            name = fxObj.optString("name", "Effect"),
            category = runCatching { FxCategory.valueOf(fxObj.optString("category", "LIGHTING_ENERGY")) }
              .getOrDefault(FxCategory.LIGHTING_ENERGY),
            intensity = fxObj.optDouble("intensity", 0.65).toFloat(),
            opacity = fxObj.optDouble("opacity", 1.0).toFloat(),
            blendMode = runCatching { BlendMode.valueOf(fxObj.optString("blendMode", "NORMAL")) }
              .getOrDefault(BlendMode.NORMAL),
            isEnabled = fxObj.optBoolean("isEnabled", true),
            sourceNodeId = if (fxObj.has("sourceNodeId") && !fxObj.isNull("sourceNodeId")) {
              fxObj.getString("sourceNodeId")
            } else {
              null
            },
            targetScope = runCatching {
              com.example.vanta.core.model.EffectTargetScope.valueOf(fxObj.optString("targetScope", "SINGLE_LAYER"))
            }.getOrDefault(com.example.vanta.core.model.EffectTargetScope.SINGLE_LAYER),
            targetClipIds = tIds,
            targetGroupId = if (fxObj.has("targetGroupId") && !fxObj.isNull("targetGroupId")) {
              fxObj.getString("targetGroupId")
            } else {
              null
            },
            maskEnabled = fxObj.optBoolean("maskEnabled", false),
            maskInverted = fxObj.optBoolean("maskInverted", false),
            maskFeather = fxObj.optDouble("maskFeather", 0.2).toFloat(),
            secondaryParam = fxObj.optDouble("secondaryParam", 0.5).toFloat(),
          ),
        )
      }
    }

    val kfArr = obj.optJSONArray("keyframes") ?: JSONArray()
    val keyframes = buildList {
      for (i in 0 until kfArr.length()) {
        val kfObj = kfArr.getJSONObject(i)
        val prop = runCatching { KeyframedProperty.valueOf(kfObj.getString("property")) }.getOrNull()
          ?: continue
        val interp = runCatching { InterpolationMode.valueOf(kfObj.optString("interpolation", "LINEAR")) }
          .getOrDefault(InterpolationMode.LINEAR)
        add(
          PropertyKeyframe(
            id = kfObj.getString("id"),
            property = prop,
            relativeTick = kfObj.optLong("relativeTick", 0L),
            value = kfObj.optDouble("value", 0.0).toFloat(),
            interpolation = interp,
            handleInX = kfObj.optDouble("handleInX", -0.25).toFloat(),
            handleInY = kfObj.optDouble("handleInY", 0.0).toFloat(),
            handleOutX = kfObj.optDouble("handleOutX", 0.25).toFloat(),
            handleOutY = kfObj.optDouble("handleOutY", 0.0).toFloat(),
            targetEffectId = if (kfObj.has("targetEffectId") && !kfObj.isNull("targetEffectId")) {
              kfObj.optString("targetEffectId")
            } else {
              null
            },
          ),
        )
      }
    }

    val animeFx = obj.optJSONObject("animeFx")?.let { animeStyleFromJson(it) } ?: AnimeStyleConfig()
    val nodeGraph = obj.optJSONObject("nodeGraph")?.let { nodeGraphFromJson(it) } ?: NodeCompositorGraph()

    return TimelineClip(
      id = obj.getString("id"),
      mediaAssetId = obj.getString("mediaAssetId"),
      label = obj.optString("label", "Clip"),
      trackType = runCatching { TrackType.valueOf(obj.optString("trackType", "VIDEO")) }
        .getOrDefault(TrackType.VIDEO),
      timelineStartTicks = obj.optLong("timelineStartTicks", 0L),
      sourceInTicks = obj.optLong("sourceInTicks", 0L),
      sourceOutTicks = obj.optLong("sourceOutTicks", 600_000L),
      speed = obj.optDouble("speed", 1.0).toFloat(),
      groupId = if (obj.has("groupId") && !obj.isNull("groupId")) obj.getString("groupId") else null,
      parentClipId = if (obj.has("parentClipId") && !obj.isNull("parentClipId")) obj.getString("parentClipId") else null,
      nestedSequenceId = if (obj.has("nestedSequenceId") && !obj.isNull("nestedSequenceId")) {
        obj.getString("nestedSequenceId")
      } else {
        null
      },
      isEnabled = obj.optBoolean("isEnabled", true),
      isLocked = obj.optBoolean("isLocked", false),
      clipRole = runCatching {
        com.example.vanta.core.model.ClipRole.valueOf(obj.optString("clipRole", "STANDARD"))
      }.getOrDefault(com.example.vanta.core.model.ClipRole.STANDARD),
      isFreezeFrame = obj.optBoolean("isFreezeFrame", false),
      freezeHoldSourceTick = if (obj.has("freezeHoldSourceTick") && !obj.isNull("freezeHoldSourceTick")) {
        obj.optLong("freezeHoldSourceTick")
      } else {
        null
      },
      reversedVideoProxyUri = if (obj.has("reversedVideoProxyUri") && !obj.isNull("reversedVideoProxyUri")) {
        obj.optString("reversedVideoProxyUri")
      } else {
        null
      },
      transform = transform,
      color = color,
      audio = audio,
      audioPro = obj.optJSONObject("audioPro")
        ?.let { VantaExpansionJsonCodec.audioProFromJson(it) }
        ?: com.example.vanta.core.model.AudioProConfig(),
      camera = camera,
      velocity = velocity,
      ripple = ripple,
      quality = quality,
      effects = effects,
      animeFx = animeFx,
      nodeGraph = nodeGraph,
      keyframes = keyframes,
      maskPolygon = obj.optJSONObject("maskPolygon")
        ?.let { VantaExpansionJsonCodec.maskPolygonFromJson(it) }
        ?: com.example.vanta.core.model.MaskPolygonConfig(),
      perspectiveWarp = obj.optJSONObject("perspectiveWarp")
        ?.let { VantaExpansionJsonCodec.perspectiveWarpFromJson(it) }
        ?: com.example.vanta.core.model.PerspectiveWarpConfig(),
      creativeFx = obj.optJSONObject("creativeFx")
        ?.let { VantaExpansionJsonCodec.creativeFxFromJson(it) }
        ?: com.example.vanta.core.model.CreativeFxConfig(),
      relighting = obj.optJSONObject("relighting")
        ?.let { VantaExpansionJsonCodec.relightingFromJson(it) }
        ?: com.example.vanta.core.model.RelightingSettings(),
      objectRemoval = obj.optJSONObject("objectRemoval")
        ?.let { VantaExpansionJsonCodec.objectRemovalFromJson(it) }
        ?: com.example.vanta.core.model.ObjectRemovalConfig(),
      clipNote = obj.optString("clipNote", ""),
      jlCut = NerdMotionSuiteJsonCodec.jlCutFromJson(obj.optJSONObject("jlCut")),
      visualComp = NerdMotionSuiteJsonCodec.visualCompFromJson(obj.optJSONObject("visualComp")),
      animeExt = NerdMotionSuiteJsonCodec.animeExtFromJson(obj.optJSONObject("animeExt")),
      typography = NerdMotionSuiteJsonCodec.typographyFromJson(obj.optJSONObject("typography")),
      physics = NerdMotionSuiteJsonCodec.physicsFromJson(obj.optJSONObject("physics")),
      colorExt = NerdMotionSuiteJsonCodec.colorExtFromJson(obj.optJSONObject("colorExt")),
      audioProExt = NerdMotionSuiteJsonCodec.audioExtFromJson(obj.optJSONObject("audioProExt")),
      overlayPresetId = if (obj.has("overlayPresetId") && !obj.isNull("overlayPresetId")) obj.optString("overlayPresetId") else null,
      overlayTintArgb = obj.optLong("overlayTintArgb", 0xFFFFFFFFL),
      characterImpact = obj.optJSONObject("characterImpact")
        ?.let { VantaExpansionJsonCodec.characterImpactFromJson(it) }
        ?: com.example.vanta.core.model.CharacterImpactTransitionConfig(),
      unknownFieldsJson = VantaExpansionJsonCodec.extractUnknownFields(obj, knownClipKeys),
    )
  }

  private fun animeStyleToJson(cfg: AnimeStyleConfig): JSONObject = JSONObject().apply {
    if (cfg.activePresetId != null) put("activePresetId", cfg.activePresetId)
    put("speedLines", cfg.speedLines.toDouble())
    put("letterboxRatio", cfg.letterboxRatio.toDouble())
    put("vhsRetro", cfg.vhsRetro.toDouble())
    put("mangaInk", cfg.mangaInk.toDouble())
    put("impactInvert", cfg.impactInvert.toDouble())
    put("mirrorEdges", cfg.mirrorEdges)
    put("auraColor", cfg.auraColor.name)
    put("auraIntensity", cfg.auraIntensity.toDouble())
    put("particleTheme", cfg.particleTheme.name)
    put("particleDensity", cfg.particleDensity.toDouble())
    put("introTransition", cfg.introTransition.name)
    put("captionText", cfg.captionText)
    put("captionStyle", cfg.captionStyle.name)
    put("captionPositionY", cfg.captionPositionY.toDouble())
    put("captionBounce", cfg.captionBounce)
    put("beatPulseStrength", cfg.beatPulseStrength.toDouble())
  }

  private fun animeStyleFromJson(obj: JSONObject): AnimeStyleConfig = AnimeStyleConfig(
    activePresetId = if (obj.has("activePresetId") && !obj.isNull("activePresetId")) obj.optString("activePresetId") else null,
    speedLines = obj.optDouble("speedLines", 0.0).toFloat(),
    letterboxRatio = obj.optDouble("letterboxRatio", 0.0).toFloat(),
    vhsRetro = obj.optDouble("vhsRetro", 0.0).toFloat(),
    mangaInk = obj.optDouble("mangaInk", 0.0).toFloat(),
    impactInvert = obj.optDouble("impactInvert", 0.0).toFloat(),
    mirrorEdges = obj.optBoolean("mirrorEdges", true),
    auraColor = runCatching { AnimeAuraColor.valueOf(obj.optString("auraColor", "VIOLET")) }
      .getOrDefault(AnimeAuraColor.VIOLET),
    auraIntensity = obj.optDouble("auraIntensity", 0.0).toFloat(),
    particleTheme = runCatching { AnimeParticleTheme.valueOf(obj.optString("particleTheme", "NONE")) }
      .getOrDefault(AnimeParticleTheme.NONE),
    particleDensity = obj.optDouble("particleDensity", 0.55).toFloat(),
    introTransition = runCatching { AnimeTransitionStyle.valueOf(obj.optString("introTransition", "NONE")) }
      .getOrDefault(AnimeTransitionStyle.NONE),
    captionText = obj.optString("captionText", ""),
    captionStyle = runCatching { AnimeCaptionStyle.valueOf(obj.optString("captionStyle", "NONE")) }
      .getOrDefault(AnimeCaptionStyle.NONE),
    captionPositionY = obj.optDouble("captionPositionY", 0.78).toFloat(),
    captionBounce = obj.optBoolean("captionBounce", true),
    beatPulseStrength = obj.optDouble("beatPulseStrength", 0.0).toFloat(),
  )

  fun nodeGraphToJson(graph: NodeCompositorGraph): JSONObject = JSONObject().apply {
    put("schemaVersion", graph.schemaVersion)
    put("mode", graph.mode.name)
    if (graph.activePresetName != null) put("activePresetName", graph.activePresetName)
    put("nodes", JSONArray().apply {
      graph.nodes.forEach { node ->
        put(JSONObject().apply {
          put("id", node.id)
          put("type", node.type.name)
          put("label", node.label)
          put("x", node.x.toDouble())
          put("y", node.y.toDouble())
          put("intensity", node.intensity.toDouble())
          put("secondaryValue", node.secondaryValue.toDouble())
          put("textValue", node.textValue)
          put("targetParam", node.targetParam)
          put("isBypassed", node.isBypassed)
          if (node.groupId != null) put("groupId", node.groupId)
          put("params", JSONObject().apply {
            node.params.forEach { (k, v) -> put(k, v.toDouble()) }
          })
          put("keyframes", JSONArray().apply {
            node.keyframes.forEach { kf ->
              put(JSONObject().apply {
                put("id", kf.id)
                put("paramKey", kf.paramKey)
                put("t", kf.normalizedTime.toDouble())
                put("v", kf.value.toDouble())
                put("interp", kf.interpolation.name)
              })
            }
          })
        })
      }
    })
    put("connections", JSONArray().apply {
      graph.connections.forEach { c ->
        put(JSONObject().apply {
          put("id", c.id)
          put("fromNodeId", c.fromNodeId)
          put("toNodeId", c.toNodeId)
          put("fromSocketId", c.fromSocketId)
          put("toSocketId", c.toSocketId)
        })
      }
    })
    put("groups", JSONArray().apply {
      graph.groups.forEach { g ->
        put(JSONObject().apply {
          put("id", g.id)
          put("name", g.name)
          put("isCollapsed", g.isCollapsed)
          put("nodeIds", JSONArray(g.nodeIds))
        })
      }
    })
  }

  fun nodeGraphFromJson(obj: JSONObject): NodeCompositorGraph {
    val mode = runCatching { NodeStudioMode.valueOf(obj.optString("mode", "SIMPLE")) }
      .getOrDefault(NodeStudioMode.SIMPLE)
    val presetName = if (obj.has("activePresetName") && !obj.isNull("activePresetName")) {
      obj.optString("activePresetName")
    } else {
      null
    }
    val nodesArr = obj.optJSONArray("nodes") ?: JSONArray()
    val nodes = buildList {
      for (i in 0 until nodesArr.length()) {
        val n = nodesArr.getJSONObject(i)
        val type = runCatching { CompositorNodeType.valueOf(n.optString("type", "COLOR_CORRECTION")) }
          .getOrDefault(CompositorNodeType.COLOR_CORRECTION)
        val paramsObj = n.optJSONObject("params")
        val params = buildMap {
          if (paramsObj != null) {
            val keys = paramsObj.keys()
            while (keys.hasNext()) {
              val k = keys.next()
              put(k, paramsObj.optDouble(k, 0.0).toFloat())
            }
          }
        }
        val kfArr = n.optJSONArray("keyframes") ?: JSONArray()
        val kfs = buildList {
          for (j in 0 until kfArr.length()) {
            val kObj = kfArr.getJSONObject(j)
            add(
              NodeParamKeyframe(
                id = kObj.optString("id", "nkf_$j"),
                paramKey = kObj.optString("paramKey", "intensity"),
                normalizedTime = kObj.optDouble("t", 0.0).toFloat(),
                value = kObj.optDouble("v", 0.5).toFloat(),
                interpolation = runCatching { InterpolationMode.valueOf(kObj.optString("interp", "EASE_IN_OUT")) }
                  .getOrDefault(InterpolationMode.EASE_IN_OUT),
              ),
            )
          }
        }
        add(
          CompositorNode(
            id = n.optString("id", "n_$i"),
            type = type,
            label = n.optString("label", type.label),
            x = n.optDouble("x", 60.0).toFloat(),
            y = n.optDouble("y", 90.0).toFloat(),
            intensity = n.optDouble("intensity", 0.6).toFloat(),
            secondaryValue = n.optDouble("secondaryValue", 0.5).toFloat(),
            params = params,
            textValue = n.optString("textValue", ""),
            targetParam = n.optString("targetParam", "intensity"),
            isBypassed = n.optBoolean("isBypassed", false),
            groupId = if (n.has("groupId") && !n.isNull("groupId")) n.optString("groupId") else null,
            keyframes = kfs,
          ),
        )
      }
    }.ifEmpty { NodeCompositorGraph.defaultGraphNodes() }

    val connArr = obj.optJSONArray("connections") ?: JSONArray()
    val connections = buildList {
      for (i in 0 until connArr.length()) {
        val c = connArr.getJSONObject(i)
        add(
          NodeConnection(
            id = c.optString("id", "c_$i"),
            fromNodeId = c.getString("fromNodeId"),
            toNodeId = c.getString("toNodeId"),
            fromSocketId = c.optString("fromSocketId", "media_out"),
            toSocketId = c.optString("toSocketId", "media_in"),
          ),
        )
      }
    }

    val grpArr = obj.optJSONArray("groups") ?: JSONArray()
    val groups = buildList {
      for (i in 0 until grpArr.length()) {
        val g = grpArr.getJSONObject(i)
        val idsArr = g.optJSONArray("nodeIds") ?: JSONArray()
        val ids = buildList {
          for (j in 0 until idsArr.length()) add(idsArr.getString(j))
        }
        add(
          NodeGroupDefinition(
            id = g.optString("id", "grp_$i"),
            name = g.optString("name", "Node Group"),
            nodeIds = ids,
            isCollapsed = g.optBoolean("isCollapsed", false),
          ),
        )
      }
    }

    return NodeCompositorGraph(
      schemaVersion = obj.optInt("schemaVersion", 2),
      mode = mode,
      activePresetName = presetName,
      nodes = nodes,
      connections = connections,
      groups = groups,
    )
  }

  private fun markerToJson(marker: TimelineMarker): JSONObject = JSONObject().apply {
    put("id", marker.id)
    put("tick", marker.tick)
    put("label", marker.label)
    put("note", marker.note)
  }

  private fun markerFromJson(obj: JSONObject): TimelineMarker = TimelineMarker(
    id = obj.getString("id"),
    tick = obj.optLong("tick", 0L),
    label = obj.optString("label", "Marker"),
    note = obj.optString("note", ""),
  )
}
