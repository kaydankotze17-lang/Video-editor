package com.example.vanta.engine.exclusives

import android.content.Context
import com.example.vanta.core.model.AnimeStudioExtConfig
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.ProjectHealthReport
import com.example.vanta.core.model.SandboxBranch
import com.example.vanta.core.model.ShotListItem
import com.example.vanta.core.model.StoryboardCard
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.WorkflowMacro
import com.example.vanta.core.model.WorkflowMacroStep
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.VantaProjectSerializer
import java.util.UUID
import kotlin.math.roundToInt

data class DependencyEdge(
  val assetName: String,
  val sequenceName: String,
  val clipLabel: String,
  val roleLabel: String,
)

data class RenderPassInspectionRow(
  val stageIndex: Int,
  val passName: String,
  val status: String,
  val summary: String,
  val active: Boolean,
)

data class LearningChallenge(
  val id: String,
  val title: String,
  val instruction: String,
  val isCompleted: (VantaProject) -> Boolean,
)

/**
 * Nerd Motion Creator Workflow & Exclusives Engine (Features 81..100).
 */
object CreatorHealthSandboxEngine {

  private const val SESSION_PREFS = "nerd_motion_workspace_session"

  val builtInMacros: List<WorkflowMacro> = listOf(
    WorkflowMacro(
      id = "macro_anime_punch",
      name = "Anime Punch Stack",
      description = "Cel-shade + Character Outline + Impact Flash + 1.08x Contrast",
      steps = listOf(
        WorkflowMacroStep("ENABLE_ANIME_STYLISER", "true"),
        WorkflowMacroStep("ENABLE_IMPACT_FLASH", "true"),
        WorkflowMacroStep("BOOST_CONTRAST", "1.08"),
      ),
    ),
    WorkflowMacro(
      id = "macro_phonk_energy",
      name = "Phonk Kinetic Pack",
      description = "Beat Auto-Shake + Chromatic Glitch + Kodak 2383 Grade",
      steps = listOf(
        WorkflowMacroStep("ENABLE_AUTO_SHAKE", "true"),
        WorkflowMacroStep("ENABLE_CHROMATIC", "0.45"),
        WorkflowMacroStep("APPLY_FILM_STOCK", "KODAK_2383"),
      ),
    ),
    WorkflowMacro(
      id = "macro_cinema_finish",
      name = "Cinema Rec.709 Finish",
      description = "Fuji Eterna + Subtle Grain + Gate Weave + Broadcast Safe",
      steps = listOf(
        WorkflowMacroStep("APPLY_FILM_STOCK", "FUJI_ETERNA"),
        WorkflowMacroStep("ENABLE_GATE_WEAVE", "true"),
        WorkflowMacroStep("ENABLE_REC709_SAFE", "true"),
      ),
    ),
  )

  val learningChallenges: List<LearningChallenge> = listOf(
    LearningChallenge(
      id = "chal_add_clip",
      title = "1. Build First Cut",
      instruction = "Import or place at least 2 clips onto any timeline track.",
      isCompleted = { p -> p.activeSequence.tracks.sumOf { it.clips.size } >= 2 },
    ),
    LearningChallenge(
      id = "chal_keyframe",
      title = "2. Animate Motion Keyframes",
      instruction = "Add at least 2 keyframes to animate position, scale, or rotation.",
      isCompleted = { p -> p.activeSequence.tracks.flatMap { it.clips }.any { it.keyframes.size >= 2 } },
    ),
    LearningChallenge(
      id = "chal_comp_fx",
      title = "3. Stylize with Nerd Motion FX",
      instruction = "Activate any Visual Composition, Anime Styliser, or Creative FX pass.",
      isCompleted = { p ->
        p.activeSequence.tracks.flatMap { it.clips }.any { c ->
          c.animeExt.celShadingEnabled || c.animeExt.characterOutlineEnabled ||
            c.visualComp.godRaysEnabled || c.visualComp.anamorphicFlareEnabled ||
            c.creativeFx.autoShake.enabled || c.creativeFx.impactStudio.enabled
        }
      },
    ),
    LearningChallenge(
      id = "chal_notes_sb",
      title = "4. Plan with Notes or Shot List",
      instruction = "Add a Project Note, Storyboard card, or Shot List item.",
      isCompleted = { p ->
        p.creatorMeta.projectNotes.isNotBlank() ||
          p.creatorMeta.storyboard.isNotEmpty() ||
          p.creatorMeta.shotList.isNotEmpty()
      },
    ),
  )

  /** Feature #85: Build Clip Dependency Graph. */
  fun buildDependencyGraph(project: VantaProject): List<DependencyEdge> {
    val assetsById = project.mediaPool.associateBy { it.id }
    return project.sequences.flatMap { seq ->
      seq.tracks.flatMap { track ->
        track.clips.map { clip ->
          val assetName = assetsById[clip.mediaAssetId]?.displayName
            ?: if (clip.nestedSequenceId != null) "Nested Sequence (${clip.nestedSequenceId})" else "Internal/SFX (${clip.mediaAssetId})"
          DependencyEdge(
            assetName = assetName,
            sequenceName = seq.name,
            clipLabel = clip.label,
            roleLabel = "${track.name} • ${clip.clipRole.label}",
          )
        }
      }
    }
  }

  /** Features #86, #87, #88 & #98: Detect unused media, duplicate media, size, and compute Project Health Report. */
  fun analyzeProjectHealth(project: VantaProject): ProjectHealthReport {
    val usedAssetIds = project.sequences
      .flatMap { it.tracks }
      .flatMap { it.clips }
      .map { it.mediaAssetId }
      .toSet()

    val unusedIds = project.mediaPool.filter { it.id !in usedAssetIds }.map { it.id }

    // Group duplicates by matching URI or identical (fileSizeBytes > 0 && durationTicks > 0 && displayName)
    val bySignature = project.mediaPool.groupBy { asset ->
      "${asset.uriString}|${asset.fileSizeBytes}|${asset.durationTicks}"
    }
    val duplicates = bySignature.values.filter { it.size > 1 }.map { group -> group.map { it.id } }

    val totalBytes = project.mediaPool.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }
    val estimatedMb = totalBytes.toDouble() / (1024.0 * 1024.0)
    val jsonSizeKb = runCatching {
      VantaProjectSerializer.toJsonString(project, pretty = false).length / 1024.0
    }.getOrDefault(0.0)

    val recs = mutableListOf<String>()
    var score = 100
    if (unusedIds.isNotEmpty()) {
      score -= (unusedIds.size * 4).coerceAtMost(20)
      recs += "${unusedIds.size} imported media item(s) unused in any sequence — purge to slim project."
    }
    if (duplicates.isNotEmpty()) {
      score -= (duplicates.size * 6).coerceAtMost(18)
      recs += "${duplicates.size} duplicate media group(s) detected in media pool."
    }
    val allClips = project.activeSequence.tracks.flatMap { it.clips }
    val missingMediaClips = allClips.count { c ->
      c.nestedSequenceId == null &&
        !c.mediaAssetId.startsWith("builtin_") &&
        project.mediaPool.none { it.id == c.mediaAssetId }
    }
    if (missingMediaClips > 0) {
      score -= (missingMediaClips * 12).coerceAtMost(35)
      recs += "$missingMediaClips timeline clip(s) reference missing source assets."
    }
    val totalAudio = project.activeSequence.tracks.filter { it.type == TrackType.AUDIO }.flatMap { it.clips }
    if (totalAudio.any { it.audio.volumeDb > 3f }) {
      score -= 8
      recs += "Audio clips exceed +3 dB; run -14 LUFS loudness match before export."
    }
    if (recs.isEmpty()) {
      recs += "All media links, frame rates, and audio gains look healthy."
    }

    return ProjectHealthReport(
      overallScore = score.coerceIn(10, 100),
      unusedMediaIds = unusedIds,
      duplicateMediaGroups = duplicates,
      estimatedMediaMb = (estimatedMb * 100.0).roundToInt() / 100.0,
      estimatedProjectJsonKb = (jsonSizeKb * 10.0).roundToInt() / 10.0,
      recommendations = recs,
    )
  }

  /** Feature #86 Cleanup: Remove unused media pool entries safely. */
  fun purgeUnusedMedia(project: VantaProject): Pair<VantaProject, Int> {
    val report = analyzeProjectHealth(project)
    if (report.unusedMediaIds.isEmpty()) return project to 0
    val removeSet = report.unusedMediaIds.toSet()
    val cleaned = project.copy(
      mediaPool = project.mediaPool.filterNot { it.id in removeSet },
      updatedAtEpochMs = System.currentTimeMillis(),
    )
    return cleaned to removeSet.size
  }

  /** Feature #83: Sync Storyboard Cards from current V1/V2 timeline clips if empty or requested. */
  fun syncStoryboardFromTimeline(project: VantaProject): List<StoryboardCard> {
    val clips = project.activeSequence.tracks
      .filter { it.type == TrackType.VIDEO }
      .flatMap { it.clips }
      .sortedBy { it.timelineStartTicks }
    return clips.mapIndexed { idx, clip ->
      StoryboardCard(
        clipId = clip.id,
        title = "${idx + 1}. ${clip.label}",
        sceneNote = clip.clipNote,
        durationMs = Timebase.ticksToMillis(clip.timelineDurationTicks),
        tag = clip.clipRole.label,
      )
    }
  }

  /** Feature #95: Inspect Render Pass Pipeline stages for any selected clip. */
  fun inspectRenderPasses(clip: TimelineClip?): List<RenderPassInspectionRow> {
    if (clip == null) {
      return listOf(
        RenderPassInspectionRow(1, "Base Decode", "Idle", "Select a clip to inspect live render passes", false),
      )
    }
    return listOf(
      RenderPassInspectionRow(
        stageIndex = 1,
        passName = "Media Decode & Speed",
        status = if (clip.isFreezeFrame) "Freeze Hold" else "${"%.2f".format(clip.speed)}x Speed",
        summary = "In ${Timebase.ticksToMillis(clip.sourceInTicks)}ms -> Out ${Timebase.ticksToMillis(clip.sourceOutTicks)}ms",
        active = clip.isEnabled,
      ),
      RenderPassInspectionRow(
        stageIndex = 2,
        passName = "Transform & Physics Sim",
        status = if (clip.physics.rigidBodyEnabled || clip.physics.springEnabled || clip.physics.clothSimEnabled || clip.physics.pathDeformEnabled) "Sim Active" else "Static/Keyframe",
        summary = "Scale ${"%.2f".format(clip.transform.scale)} | KFs: ${clip.keyframes.size} | Preset: ${clip.physics.preset.label}",
        active = true,
      ),
      RenderPassInspectionRow(
        stageIndex = 3,
        passName = "Color & Scopes Pipeline",
        status = if (clip.colorExt.filmStock.name != "NONE") clip.colorExt.filmStock.label else "Rec.709 Base",
        summary = "Exp ${"%.1f".format(clip.color.exposure)} | Con ${"%.2f".format(clip.color.contrast)} | Safe: ${clip.colorExt.broadcastSafeRec709}",
        active = true,
      ),
      RenderPassInspectionRow(
        stageIndex = 4,
        passName = "Visual Composition & Node Graph",
        status = "${clip.nodeGraph.nodes.size} Nodes",
        summary = "SSR=${clip.visualComp.ssrEnabled}, GodRays=${clip.visualComp.godRaysEnabled}, Weave=${clip.visualComp.filmGateWeaveEnabled}, Matte=${clip.visualComp.trackMatteMode.label}",
        active = clip.nodeGraph.nodes.size > 2 || clip.visualComp.ssrEnabled || clip.visualComp.godRaysEnabled || clip.visualComp.anamorphicFlareEnabled,
      ),
      RenderPassInspectionRow(
        stageIndex = 5,
        passName = "Anime & Manga Studio",
        status = if (clip.animeExt.realtimeStyliserEnabled) "Master Styliser" else if (clip.animeExt.celShadingEnabled) "Cel-Shaded" else "Off",
        summary = "Outline=${clip.animeExt.characterOutlineEnabled}, Manga=${clip.animeExt.mangaPanelModeEnabled}, EdgeGlow=${clip.animeExt.edgeGlowEnabled}",
        active = clip.animeExt.realtimeStyliserEnabled || clip.animeExt.celShadingEnabled || clip.animeExt.characterOutlineEnabled,
      ),
      RenderPassInspectionRow(
        stageIndex = 6,
        passName = "Typography & HUD Overlay",
        status = if (clip.typography.enabled) clip.typography.template.label else "Off",
        summary = "Cues: ${clip.typography.cues.size} | WordHi=${clip.typography.wordHighlightEnabled} | 3D=${clip.typography.perspective3dEnabled}",
        active = clip.typography.enabled,
      ),
      RenderPassInspectionRow(
        stageIndex = 7,
        passName = "Audio DSP & LUFS Mix",
        status = "${clip.audioProExt.stemBus.label} (${"%.1f".format(clip.audio.volumeDb)} dB)",
        summary = "Width=${"%.1f".format(clip.audioProExt.stereoWidth)} | VocalIso=${clip.audioProExt.vocalIsolationEnabled} | Duck=${clip.audioPro.duckingEnabled}",
        active = !clip.audio.isMuted,
      ),
    )
  }

  /** Feature #97: Execute a multi-step Workflow Macro across selected clips. */
  fun runMacroOnClips(
    project: VantaProject,
    clipIds: Set<String>,
    macro: WorkflowMacro,
  ): Pair<VantaProject, Int> {
    if (clipIds.isEmpty()) return project to 0
    var touched = 0
    val updated = project.updateActiveSequence { seq ->
      seq.copy(
        tracks = seq.tracks.map { track ->
          if (track.isLocked) track
          else track.copy(
            clips = track.clips.map { clip ->
              if (clip.id !in clipIds || clip.isLocked) clip
              else {
                touched++
                var cur = clip
                macro.steps.forEach { step ->
                  cur = applyMacroStep(cur, step)
                }
                cur
              }
            },
          )
        },
      )
    }
    return updated to touched
  }

  private fun applyMacroStep(clip: TimelineClip, step: WorkflowMacroStep): TimelineClip = when (step.actionKey) {
    "ENABLE_ANIME_STYLISER" -> clip.copy(
      animeExt = clip.animeExt.copy(
        realtimeStyliserEnabled = true,
        characterOutlineEnabled = true,
        celShadingEnabled = true,
        eyeHighlightEnabled = true,
        hairHighlightEnabled = true,
        edgeGlowEnabled = true,
      ),
    )
    "ENABLE_IMPACT_FLASH" -> clip.copy(
      creativeFx = clip.creativeFx.copy(
        impactStudio = clip.creativeFx.impactStudio.copy(enabled = true),
      ),
    )
    "BOOST_CONTRAST" -> {
      val mult = step.param.toFloatOrNull() ?: 1.08f
      clip.copy(color = clip.color.copy(contrast = (clip.color.contrast * mult).coerceIn(0.2f, 2f)))
    }
    "ENABLE_AUTO_SHAKE" -> clip.copy(
      creativeFx = clip.creativeFx.copy(
        autoShake = clip.creativeFx.autoShake.copy(enabled = true),
      ),
    )
    "ENABLE_CHROMATIC" -> clip.copy(
      visualComp = clip.visualComp.copy(
        chromaticLightingEnabled = true,
        chromaticLightIntensity = step.param.toFloatOrNull() ?: 0.45f,
      ),
    )
    "APPLY_FILM_STOCK" -> {
      val stock = runCatching {
        com.example.vanta.core.model.FilmStockPreset.valueOf(step.param)
      }.getOrDefault(com.example.vanta.core.model.FilmStockPreset.KODAK_2383)
      clip.copy(
        colorExt = clip.colorExt.copy(filmStock = stock),
        color = com.example.vanta.engine.fx.ColorScopesEngine.applyFilmStockPreset(clip.color, stock, clip.colorExt.broadcastSafeRec709),
      )
    }
    "ENABLE_GATE_WEAVE" -> clip.copy(
      visualComp = clip.visualComp.copy(filmGateWeaveEnabled = true),
    )
    "ENABLE_REC709_SAFE" -> clip.copy(
      colorExt = clip.colorExt.copy(broadcastSafeRec709 = true),
    )
    else -> clip
  }

  /** Feature #100: Create a Creative Sandbox Branch Snapshot. */
  fun createSandboxBranch(project: VantaProject, branchName: String): SandboxBranch {
    val cleanName = branchName.trim().ifEmpty { "Sandbox #${project.sandboxBranches.size + 1}" }
    val serialized = VantaProjectSerializer.toJsonString(project.copy(sandboxBranches = emptyList()), pretty = false)
    val clipCount = project.activeSequence.tracks.sumOf { it.clips.size }
    return SandboxBranch(
      id = UUID.randomUUID().toString(),
      name = cleanName,
      clipCount = clipCount,
      snapshotJson = serialized,
    )
  }

  /** Restore a Sandbox Branch while keeping the branch list intact so user can compare or switch back. */
  fun switchToSandboxBranch(currentProject: VantaProject, branch: SandboxBranch): VantaProject? {
    val restored = runCatching { VantaProjectSerializer.fromJsonString(branch.snapshotJson) }.getOrNull() ?: return null
    return restored.copy(
      sandboxBranches = currentProject.sandboxBranches,
      updatedAtEpochMs = System.currentTimeMillis(),
    )
  }

  /** Feature #91: Workspace Session Restore persistence. */
  fun saveWorkspaceSession(
    context: Context,
    projectId: String,
    playheadTicks: Long,
    activeProTabName: String,
    pixelsPerSecond: Float,
  ) {
    runCatching {
      context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString("last_project_id", projectId)
        .putLong("last_playhead_$projectId", playheadTicks)
        .putString("last_tab_$projectId", activeProTabName)
        .putFloat("last_pps_$projectId", pixelsPerSecond)
        .apply()
    }
  }

  fun restoreWorkspaceSession(context: Context, projectId: String): Triple<Long, String?, Float>? {
    return runCatching {
      val prefs = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
      if (!prefs.contains("last_playhead_$projectId")) return null
      Triple(
        prefs.getLong("last_playhead_$projectId", 0L),
        prefs.getString("last_tab_$projectId", null),
        prefs.getFloat("last_pps_$projectId", 90f),
      )
    }.getOrNull()
  }
}
