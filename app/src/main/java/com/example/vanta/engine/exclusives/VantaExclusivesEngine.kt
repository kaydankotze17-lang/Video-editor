package com.example.vanta.engine.exclusives

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.os.Environment
import android.os.StatFs
import com.example.vanta.core.model.AutoShakeConfig
import com.example.vanta.core.model.AutoShakeStyle
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.ExportCodec
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.ExportIntelligenceReport
import com.example.vanta.core.model.ImpactFrameConfig
import com.example.vanta.core.model.ImpactFrameStyle
import com.example.vanta.core.model.ImpactSequencePreset
import com.example.vanta.core.model.LightLeakConfig
import com.example.vanta.core.model.LookProfile
import com.example.vanta.core.model.MotionDnaSignature
import com.example.vanta.core.model.PreviewResolution
import com.example.vanta.core.model.SmartPreviewStatus
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VantaBlueprint
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.VantaProjectSerializer
import com.example.vanta.engine.timeline.TimelineEngine
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Implements Part 6 VANTA Exclusive Systems (Items 47..54):
 * - 47: VANTA Impact Sequencer (pre-built & custom multi-layer impact burst + audio SFX)
 * - 48: VANTA Motion Match (extract & transfer motion/velocity curves across clips)
 * - 49: VANTA Look Developer (Color + Halation + Grain + Light Leak LookProfiles)
 * - 50: VANTA Project Blueprints (reusable stripped structure templates without personal media URIs)
 * - 51: VANTA Motion DNA (quantitative rhythm/motion/color fingerprint extraction & transfer)
 * - 52: VANTA Smart Preview (resolution proxy + frame cache + simplified-FX toggle)
 * - 54: VANTA Export Intelligence (real MediaCodec + RAM + StatFs analysis without silent downgrade)
 */
object VantaExclusivesEngine {

  // --- 47. VANTA IMPACT SEQUENCER ---

  val builtInImpactSequences: List<ImpactSequencePreset> = listOf(
    ImpactSequencePreset(
      id = "imp_sakuga_bw",
      name = "Sakuga Black & White",
      config = ImpactFrameConfig(
        enabled = true,
        style = ImpactFrameStyle.BW_INVERT,
        sequenceFrames = 5,
        speedLinesIntensity = 0.85f,
        distortion = 0.45f,
        shakeBoost = 0.65f,
        timingWindowMs = 200L,
        beatSync = true,
        presetName = "Sakuga Black & White",
      ),
      sfxTrackId = "sfx_anime_boom",
      cameraShake = AutoShakeConfig(enabled = true, style = AutoShakeStyle.IMPACT, intensity = 0.7f, zoomResponse = 0.16f),
    ),
    ImpactSequencePreset(
      id = "imp_phonk_overdrive",
      name = "Phonk Overdrive Hit",
      config = ImpactFrameConfig(
        enabled = true,
        style = ImpactFrameStyle.HIGH_CONTRAST,
        sequenceFrames = 4,
        speedLinesIntensity = 0.55f,
        distortion = 0.6f,
        shakeBoost = 0.78f,
        timingWindowMs = 180L,
        beatSync = true,
        presetName = "Phonk Overdrive Hit",
      ),
      sfxTrackId = "sfx_impact_sub",
      cameraShake = AutoShakeConfig(enabled = true, style = AutoShakeStyle.DIRECTIONAL, intensity = 0.75f, rotationDeg = 4.5f),
    ),
    ImpactSequencePreset(
      id = "imp_chromatic_shatter",
      name = "Chromatic Shatter",
      config = ImpactFrameConfig(
        enabled = true,
        style = ImpactFrameStyle.CHROMATIC_SHATTER,
        sequenceFrames = 6,
        speedLinesIntensity = 0.7f,
        distortion = 0.75f,
        shakeBoost = 0.6f,
        timingWindowMs = 220L,
        beatSync = true,
        presetName = "Chromatic Shatter",
      ),
      sfxTrackId = "sfx_glitch_zap",
      cameraShake = AutoShakeConfig(enabled = true, style = AutoShakeStyle.RANDOM, intensity = 0.6f),
    ),
  )

  fun applyImpactSequenceToClip(
    project: VantaProject,
    clipId: String,
    preset: ImpactSequencePreset,
  ): VantaProject {
    return TimelineEngine.updateClip(project, clipId) { clip ->
      if (clip.isLocked) clip else {
        clip.copy(
          creativeFx = clip.creativeFx.copy(
            impactStudio = preset.config,
            autoShake = preset.cameraShake,
          ),
        )
      }
    }
  }

  // --- 48. VANTA MOTION MATCH ---

  fun matchMotionBetweenClips(
    project: VantaProject,
    sourceClipId: String,
    targetClipId: String,
  ): VantaProject {
    val all = project.activeSequence.tracks.flatMap { it.clips }
    val source = all.firstOrNull { it.id == sourceClipId } ?: return project
    return TimelineEngine.updateClip(project, targetClipId) { target ->
      if (target.isLocked) {
        target
      } else {
        val ratio = (target.timelineDurationTicks.toFloat() / source.timelineDurationTicks.coerceAtLeast(1L).toFloat())
        val scaledKfs = source.keyframes.map { kf ->
          kf.copy(
            id = UUID.randomUUID().toString(),
            relativeTick = (kf.relativeTick * ratio).roundToLong().coerceIn(0L, target.timelineDurationTicks),
          )
        }
        target.copy(
          camera = source.camera,
          velocity = source.velocity.copy(
            points = source.velocity.points.map { it.copy(id = UUID.randomUUID().toString()) },
          ),
          creativeFx = target.creativeFx.copy(
            autoShake = source.creativeFx.autoShake,
            zoom3d = source.creativeFx.zoom3d,
          ),
          keyframes = scaledKfs,
        )
      }
    }
  }

  // --- 49. VANTA LOOK DEVELOPER ---

  val builtInLookProfiles: List<LookProfile> = listOf(
    LookProfile(
      id = "look_teal_amber",
      name = "Teal & Amber Cinema",
      color = ColorAdjustments(exposure = 0.05f, contrast = 1.24f, saturation = 1.12f, temperature = 0.14f, tint = -0.12f, presetName = "Teal & Amber Cinema"),
      lightLeak = LightLeakConfig(enabled = true, colorArgb = 0xFFFF9248L, intensity = 0.42f, presetName = "Golden Edge"),
      vignetteStrength = 0.35f,
      grainStrength = 0.18f,
      halationStrength = 0.25f,
    ),
    LookProfile(
      id = "look_sakuga_ink",
      name = "Sakuga Ink Contrast",
      color = ColorAdjustments(exposure = -0.08f, contrast = 1.44f, saturation = 0.94f, blacks = -0.25f, presetName = "Sakuga Ink Contrast"),
      vignetteStrength = 0.42f,
      grainStrength = 0.22f,
      halationStrength = 0.32f,
    ),
    LookProfile(
      id = "look_midnight_cobalt",
      name = "Midnight Cobalt",
      color = ColorAdjustments(exposure = -0.12f, contrast = 1.3f, saturation = 1.05f, temperature = -0.35f, tint = 0.12f, presetName = "Midnight Cobalt"),
      lightLeak = LightLeakConfig(enabled = true, colorArgb = 0xFF4C8EFFL, intensity = 0.35f, presetName = "Cobalt Rim"),
      vignetteStrength = 0.38f,
    ),
  )

  fun applyLookProfileToClip(
    project: VantaProject,
    clipId: String,
    look: LookProfile,
  ): VantaProject {
    return TimelineEngine.updateClip(project, clipId) { clip ->
      if (clip.isLocked) clip else {
        clip.copy(
          color = look.color,
          creativeFx = clip.creativeFx.copy(lightLeak = look.lightLeak),
          animeFx = clip.animeFx.copy(
            auraIntensity = maxOf(clip.animeFx.auraIntensity, look.halationStrength * 0.5f),
          ),
        )
      }
    }
  }

  // --- 50. VANTA PROJECT BLUEPRINTS ---

  fun exportProjectBlueprint(
    project: VantaProject,
    title: String,
    includePrivateMediaUris: Boolean = false,
  ): VantaBlueprint {
    val sanitizedPool = if (includePrivateMediaUris) {
      project.mediaPool
    } else {
      project.mediaPool.mapIndexed { idx, asset ->
        asset.copy(
          displayName = "Slot ${idx + 1} (${asset.type.name})",
          uriString = "blueprint://slot/${idx + 1}",
          thumbnailPath = null,
        )
      }
    }
    val blueprintProject = project.copy(
      name = title.ifBlank { "${project.name} Blueprint" },
      mediaPool = sanitizedPool,
      historyCheckpoints = emptyList(),
    )
    val json = VantaProjectSerializer.toJsonString(blueprintProject, pretty = false)
    val clipCount = project.activeSequence.tracks.sumOf { it.clips.size }
    return VantaBlueprint(
      title = blueprintProject.name,
      description = "${project.activeSequence.width}x${project.activeSequence.height} · $clipCount editable slots",
      slotCount = sanitizedPool.size.coerceAtLeast(1),
      durationTicks = project.activeSequence.durationTicks,
      includesPrivateMedia = includePrivateMediaUris,
      tags = listOf("Blueprint", "${project.activeSequence.beatGrid.estimatedBpm} BPM"),
      serializedProjectJson = json,
    )
  }

  fun instantiateFromBlueprint(blueprint: VantaBlueprint): VantaProject? = runCatching {
    val loaded = VantaProjectSerializer.fromJsonString(blueprint.serializedProjectJson)
    loaded.copy(
      id = UUID.randomUUID().toString(),
      name = "${blueprint.title} Remix",
      createdAtEpochMs = System.currentTimeMillis(),
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }.getOrNull()

  // --- 51. VANTA MOTION DNA ---

  fun extractMotionDna(project: VantaProject, dnaName: String): MotionDnaSignature {
    val seq = project.activeSequence
    val visualClips = seq.tracks.flatMap { it.clips }.filter { it.trackType == com.example.vanta.core.model.TrackType.VIDEO }
    val avgCutMs = if (visualClips.isNotEmpty()) {
      visualClips.map { Timebase.ticksToMillis(it.timelineDurationTicks) }.average().roundToLong().coerceAtLeast(120L)
    } else 600L

    val velEnergy = if (visualClips.isNotEmpty()) {
      visualClips.map { c ->
        (c.velocity.points.maxOfOrNull { it.speedMultiplier } ?: 1f) / 4f
      }.average().toFloat().coerceIn(0.1f, 1f)
    } else 0.4f

    val shakeIdx = if (visualClips.isNotEmpty()) {
      visualClips.map { maxOf(it.camera.shakeIntensity, if (it.creativeFx.autoShake.enabled) it.creativeFx.autoShake.intensity else 0f) }
        .average().toFloat().coerceIn(0f, 1f)
    } else 0f

    val impactDensity = if (visualClips.isNotEmpty()) {
      visualClips.count { it.creativeFx.impactStudio.enabled || it.animeFx.impactInvert > 0.1f }.toFloat() / visualClips.size.toFloat()
    } else 0f

    val avgContrast = if (visualClips.isNotEmpty()) visualClips.map { it.color.contrast }.average().toFloat() else 1.15f
    val avgSat = if (visualClips.isNotEmpty()) visualClips.map { it.color.saturation }.average().toFloat() else 1.1f
    val topFx = visualClips.flatMap { it.effects }.groupingBy { it.fxId }.eachCount()
      .entries.sortedByDescending { it.value }.take(4).map { it.key }

    return MotionDnaSignature(
      name = dnaName.ifBlank { "${project.name} DNA" },
      bpm = seq.beatGrid.estimatedBpm,
      averageCutDurationMs = avgCutMs,
      velocityEnergy = velEnergy,
      shakeIndex = shakeIdx,
      impactDensity = impactDensity,
      contrastBias = avgContrast,
      saturationBias = avgSat,
      signatureFxIds = topFx,
    )
  }

  fun applyMotionDnaToClip(project: VantaProject, clipId: String, dna: MotionDnaSignature): VantaProject {
    return TimelineEngine.updateClip(project, clipId) { clip ->
      if (clip.isLocked) clip else {
        clip.copy(
          color = clip.color.copy(
            contrast = dna.contrastBias.coerceIn(0.6f, 1.8f),
            saturation = dna.saturationBias.coerceIn(0.2f, 2.0f),
          ),
          creativeFx = clip.creativeFx.copy(
            autoShake = clip.creativeFx.autoShake.copy(
              enabled = dna.shakeIndex > 0.15f,
              intensity = dna.shakeIndex.coerceIn(0.15f, 0.9f),
            ),
            impactStudio = clip.creativeFx.impactStudio.copy(
              enabled = dna.impactDensity > 0.25f,
            ),
          ),
        )
      }
    }
  }

  // --- 52. VANTA SMART PREVIEW ---

  fun buildSmartPreviewStatus(
    enabled: Boolean,
    resolution: PreviewResolution,
    cachedFrames: Int,
    simplifiedFx: Boolean,
  ): SmartPreviewStatus {
    return SmartPreviewStatus(
      enabled = enabled,
      resolutionScale = resolution.scaleFactor,
      cachedFramesCount = cachedFrames,
      simplifiedEffectsActive = simplifiedFx,
      statusLabel = if (enabled) {
        "Smart Preview (${resolution.label}${if (simplifiedFx) " · Lite FX" else ""}) · Export unaffected"
      } else {
        "Standard Preview (${resolution.label})"
      },
    )
  }

  // --- 54. VANTA EXPORT INTELLIGENCE ---

  fun analyzeExportReadiness(
    context: Context,
    project: VantaProject,
    config: ExportConfig,
  ): ExportIntelligenceReport {
    val durSec = (Timebase.ticksToMillis(project.activeSequence.durationTicks) / 1000.0).coerceAtLeast(1.0)
    val estSizeMb = ((config.bitrateMbps * durSec) / 8.0 * 1.08).roundToLong().coerceAtLeast(1L)

    val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
    val availMb = stat?.let { (it.availableBlocksLong * it.blockSizeLong) / (1024L * 1024L) } ?: 2048L

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val ramMb = memInfo.totalMem / (1024L * 1024L)

    val codecs = runCatching {
      MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }
    }.getOrDefault(emptyList())
    val supportsH264 = codecs.any { it.supportedTypes.any { t -> t.equals("video/avc", ignoreCase = true) } }
    val supportsHevc = codecs.any { it.supportedTypes.any { t -> t.equals("video/hevc", ignoreCase = true) } }

    val warnings = mutableListOf<String>()
    if (config.codec == ExportCodec.H265 && !supportsHevc) {
      warnings += "H.265 encoder not reported by device MediaCodecList; consider H.264 if encode errors occur."
    }
    if (estSizeMb + 200L > availMb) {
      warnings += "Low free storage (${availMb}MB free vs ~${estSizeMb}MB output)."
    }
    val is32Bit = System.getProperty("os.arch")?.contains("64") != true
    if ((is32Bit || ramMb < 2500L) && (config.width >= 3840 || config.fps >= 60)) {
      warnings += "32-bit/Low-RAM device: ${config.width}x${config.height} @ ${config.fps}fps may pressure encoder memory."
    }

    val readiness = when {
      warnings.isEmpty() -> "Optimal · Hardware Ready"
      warnings.size == 1 -> "Ready with Advisory"
      else -> "Review Hardware Warnings"
    }
    val recLabel = if (is32Bit || ramMb < 2500L) {
      "Recommended: 1080p @ 30fps H.264 (Your chosen config stays preserved)"
    } else {
      "Recommended: 1080p/1440p @ 60fps ${if (supportsHevc) "H.265" else "H.264"}"
    }

    return ExportIntelligenceReport(
      readinessLabel = readiness,
      hardwareEncoderAvailable = supportsH264 || supportsHevc,
      hevcSupported = supportsHevc,
      estimatedFileSizeMb = estSizeMb,
      availableStorageMb = availMb,
      deviceRamMb = ramMb,
      recommendedPresetLabel = recLabel,
      warnings = warnings,
    )
  }
}
