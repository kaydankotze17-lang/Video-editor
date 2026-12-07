package com.example.vanta.ui.viewmodel

import android.app.Application
import com.example.vanta.core.model.AnimeStudioExtConfig
import com.example.vanta.core.model.AssetMetadataOverride
import com.example.vanta.core.model.AudioProExtConfig
import com.example.vanta.core.model.BatchClipEditSpec
import com.example.vanta.core.model.ColorFinishingExtConfig
import com.example.vanta.core.model.ColorScopeMode
import com.example.vanta.core.model.CutOverhangMode
import com.example.vanta.core.model.FilmStockPreset
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.PhysicsPreset
import com.example.vanta.core.model.PhysicsSimConfig
import com.example.vanta.core.model.SandboxBranch
import com.example.vanta.core.model.SceneAssemblyMode
import com.example.vanta.core.model.ShortcutProfile
import com.example.vanta.core.model.ShotListItem
import com.example.vanta.core.model.SourceMonitorState
import com.example.vanta.core.model.StoryboardCard
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TypographySuiteConfig
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VisualCompositionExtConfig
import com.example.vanta.core.model.WorkflowMacro
import com.example.vanta.engine.ai.NerdMotionAiToolsService
import com.example.vanta.engine.audio.AudioProExtEngine
import com.example.vanta.engine.exclusives.CreatorHealthSandboxEngine
import com.example.vanta.engine.fx.ColorScopesEngine
import com.example.vanta.engine.fx.VisualCompositionEngine
import com.example.vanta.engine.workflow.WorkflowProEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Modular coordinator for all Nerd Motion 100-Feature Expansion tools.
 * Attached onto VantaProExtensionController so controller code stays well-structured (<500 lines).
 */
class NerdMotionSuiteController(
  private val app: Application,
  private val scope: CoroutineScope,
  private val stateFlow: MutableStateFlow<VantaStudioUiState>,
  private val livePlayheadFlow: MutableStateFlow<Long>,
  private val mutateProject: (String, (VantaProject) -> VantaProject) -> Unit,
  private val syncPlayer: (Boolean) -> Unit,
  private val replaceProjectDirect: (VantaProject, String) -> Unit,
) {

  private fun updatePro(block: (VantaProState) -> VantaProState) {
    stateFlow.update { s -> s.copy(pro = block(s.pro)) }
  }

  private fun updatePrimaryClip(actionLabel: String, transform: (TimelineClip) -> TimelineClip) {
    val targetId = stateFlow.value.primarySelectedClip?.id
      ?: stateFlow.value.activeVisualState?.clip?.id
      ?: return
    mutateProject(actionLabel) { proj ->
      proj.updateActiveSequence { seq ->
        seq.copy(
          tracks = seq.tracks.map { track ->
            if (track.isLocked) track
            else track.copy(
              clips = track.clips.map { clip ->
                if (clip.id == targetId && !clip.isLocked) transform(clip) else clip
              },
            )
          },
        )
      }
    }
    syncPlayer(true)
  }

  // --- WORKFLOW SUITE (Features 1..10) ---

  fun syncSelectedMultiCam() {
    val s = stateFlow.value
    val ids = s.selectedClipIds
    if (ids.size < 2) {
      stateFlow.update { it.copy(statusMessage = "Select 2+ clips to run Multi-Cam Audio Sync") }
      return
    }
    var confPct = 0
    mutateProject("Multi-Cam Sync") { proj ->
      val (next, grp) = WorkflowProEngine.syncMultiCamClips(proj, ids)
      confPct = ((grp?.syncConfidence ?: 0f) * 100f).toInt()
      next
    }
    stateFlow.update { it.copy(statusMessage = "Multi-Cam synced ($confPct% correlation)") }
    syncPlayer(true)
  }

  fun switchMultiCamAngle(groupId: String, activeClipId: String) {
    mutateProject("Switch Camera Angle") { proj ->
      WorkflowProEngine.switchMultiCamAngle(proj, groupId, activeClipId)
    }
    syncPlayer(true)
  }

  fun applyJlCut(mode: CutOverhangMode, leadMs: Long = 500L, trailMs: Long = 500L) {
    val clipId = stateFlow.value.primarySelectedClip?.id ?: return
    mutateProject("Apply ${mode.label}") { proj ->
      WorkflowProEngine.applyJlCut(proj, clipId, mode, leadMs, trailMs)
    }
    stateFlow.update { it.copy(statusMessage = "Applied ${mode.label}") }
    syncPlayer(true)
  }

  fun runSceneAssembly(mode: SceneAssemblyMode) {
    var count = 0
    mutateProject("Scene Assembly (${mode.label})") { proj ->
      val (next, assembled) = WorkflowProEngine.assembleScene(proj, mode)
      count = assembled
      next
    }
    stateFlow.update { it.copy(statusMessage = "Assembled $count clip(s) using ${mode.label}") }
    syncPlayer(true)
  }

  fun updateSourceMonitor(transform: (SourceMonitorState) -> SourceMonitorState) {
    updatePro { it.copy(sourceMonitor = transform(it.sourceMonitor)) }
  }

  fun commitSourceMonitorToTimeline() {
    val src = stateFlow.value.pro.sourceMonitor
    val playhead = livePlayheadFlow.value
    mutateProject(if (src.insertOverwrite) "Source Overwrite" else "Source Insert") { proj ->
      WorkflowProEngine.commitSourceMonitorRange(proj, src, playhead).first
    }
    syncPlayer(true)
  }

  fun flattenSelectedNestedClip() {
    val clip = stateFlow.value.primarySelectedClip ?: return
    if (clip.nestedSequenceId == null) {
      stateFlow.update { it.copy(statusMessage = "Select a Compound/Nested clip to flatten") }
      return
    }
    mutateProject("Flatten Compound Clip") { proj ->
      WorkflowProEngine.flattenNestedClip(proj, clip.id)
    }
    syncPlayer(true)
  }

  fun replaceSelectedClipMedia(replacementAsset: MediaAsset) {
    val clipId = stateFlow.value.primarySelectedClip?.id ?: return
    mutateProject("Replace Clip Media") { proj ->
      WorkflowProEngine.replaceClipMediaPreservingProperties(proj, clipId, replacementAsset)
    }
    stateFlow.update { it.copy(statusMessage = "Replaced media with '${replacementAsset.displayName}' (FX preserved)") }
    syncPlayer(true)
  }

  fun applyBatchEdit(spec: BatchClipEditSpec) {
    val s = stateFlow.value
    val ids = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    var touched = 0
    mutateProject("Batch Edit Clips") { proj ->
      val (next, count) = WorkflowProEngine.applyBatchEdit(proj, ids, spec)
      touched = count
      next
    }
    stateFlow.update { it.copy(statusMessage = "Batch edited $touched clip(s)") }
    syncPlayer(true)
  }

  fun applyDualRollingTrim(deltaMs: Long) {
    val clipId = stateFlow.value.primarySelectedClip?.id ?: return
    mutateProject("Dual Rolling Trim") { proj ->
      WorkflowProEngine.applyDualRollingTrim(proj, clipId, deltaMs)
    }
    syncPlayer(true)
  }

  fun setHistorySearchQuery(query: String) {
    updatePro { it.copy(historySearchQuery = query) }
  }

  // --- VISUAL COMPOSITION (11..20), ANIME (21..30), TYPOGRAPHY (31..40), PHYSICS (41..50) ---

  fun updateVisualComp(block: (VisualCompositionExtConfig) -> VisualCompositionExtConfig) {
    updatePrimaryClip("Visual Composition") { clip -> clip.copy(visualComp = block(clip.visualComp)) }
  }

  fun updateAnimeExt(block: (AnimeStudioExtConfig) -> AnimeStudioExtConfig) {
    updatePrimaryClip("Anime Studio") { clip -> clip.copy(animeExt = block(clip.animeExt)) }
  }

  fun toggleMasterAnimeStyliser(enable: Boolean) {
    updatePrimaryClip("Anime Master Styliser") { clip ->
      clip.copy(animeExt = VisualCompositionEngine.applyRealtimeAnimeStyliser(clip.animeExt, enable))
    }
  }

  fun updateTypography(block: (TypographySuiteConfig) -> TypographySuiteConfig) {
    updatePrimaryClip("Typography Studio") { clip -> clip.copy(typography = block(clip.typography)) }
  }

  fun generateSubtitlesForSelectedClip(scriptText: String) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val cues = VisualCompositionEngine.generateAutoSubtitles(clip, scriptText)
    updateTypography { it.copy(enabled = true, cues = cues) }
    stateFlow.update { it.copy(statusMessage = "Generated ${cues.size} synchronized subtitle cue(s)") }
  }

  fun translateSelectedClipSubtitles(targetLanguage: String) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val cues = clip.typography.cues.ifEmpty {
      VisualCompositionEngine.generateAutoSubtitles(clip, clip.label)
    }
    updatePro { it.copy(isTranslatingSubtitles = true) }
    scope.launch {
      val result = NerdMotionAiToolsService.translateSubtitleCues(cues, targetLanguage)
      result.fold(
        onSuccess = { translated ->
          updatePrimaryClip("Translate Subtitles ($targetLanguage)") { cur ->
            cur.copy(
              typography = cur.typography.copy(
                enabled = true,
                translationLanguage = targetLanguage,
                cues = translated,
              ),
            )
          }
          updatePro { it.copy(isTranslatingSubtitles = false) }
          stateFlow.update { it.copy(statusMessage = "Translated ${translated.size} subtitle(s) to $targetLanguage") }
        },
        onFailure = { err ->
          updatePro { it.copy(isTranslatingSubtitles = false) }
          stateFlow.update { it.copy(statusMessage = "Translation error: ${err.localizedMessage ?: "Unavailable"}") }
        },
      )
    }
  }

  fun updatePhysics(block: (PhysicsSimConfig) -> PhysicsSimConfig) {
    updatePrimaryClip("Motion & Physics") { clip -> clip.copy(physics = block(clip.physics)) }
  }

  fun applyPhysicsPreset(preset: PhysicsPreset) {
    updatePhysics { cfg ->
      when (preset) {
        PhysicsPreset.NONE -> cfg.copy(
          preset = PhysicsPreset.NONE,
          rigidBodyEnabled = false,
          springEnabled = false,
          fractureEnabled = false,
        )
        PhysicsPreset.SLAM_DROP -> cfg.copy(preset = preset, rigidBodyEnabled = true, gravityAccel = 14f, restitutionBounce = 0.62f)
        PhysicsPreset.ELASTIC_SNAP -> cfg.copy(preset = preset, springEnabled = true, springStiffness = 240f, springDamping = 12f)
        PhysicsPreset.ZERO_G_DRIFT -> cfg.copy(preset = preset, clothSimEnabled = true, clothWindForce = 0.4f)
        PhysicsPreset.GLASS_SHATTER -> cfg.copy(preset = preset, fractureEnabled = true, particleCollisionEnabled = true, particleCount = 16)
      }
    }
  }

  // --- COLOR & SCOPES (51..60) ---

  fun updateColorExt(block: (ColorFinishingExtConfig) -> ColorFinishingExtConfig) {
    updatePrimaryClip("Color Scopes & Finish") { clip ->
      val nextExt = block(clip.colorExt)
      val nextColor = ColorScopesEngine.applyFilmStockPreset(clip.color, nextExt.filmStock, nextExt.broadcastSafeRec709)
      clip.copy(colorExt = nextExt, color = nextColor)
    }
    refreshScopesSnapshot()
  }

  fun selectColorScopeMode(mode: ColorScopeMode) {
    updateColorExt { it.copy(scopeMode = mode) }
  }

  fun selectFilmStock(stock: FilmStockPreset) {
    updateColorExt { it.copy(filmStock = stock) }
  }

  fun refreshScopesSnapshot() {
    val clip = stateFlow.value.primarySelectedClip ?: stateFlow.value.activeVisualState?.clip
    val color = clip?.color ?: com.example.vanta.core.model.ColorAdjustments()
    val ext = clip?.colorExt ?: ColorFinishingExtConfig()
    val scopes = ColorScopesEngine.synthesizeFromClipColor(color, ext)
    updatePro { it.copy(scopesData = scopes) }
  }

  // --- AUDIO PRO DSP (61..70) ---

  fun updateAudioProExt(block: (AudioProExtConfig) -> AudioProExtConfig) {
    updatePrimaryClip("Audio DSP") { clip -> clip.copy(audioProExt = block(clip.audioProExt)) }
    refreshAudioDspTelemetry()
  }

  fun refreshAudioDspTelemetry() {
    val clip = stateFlow.value.primarySelectedClip ?: stateFlow.value.activeVisualState?.clip
    val asset = clip?.let { c -> stateFlow.value.project.mediaPool.firstOrNull { it.id == c.mediaAssetId } }
    val cfg = clip?.audioProExt ?: AudioProExtConfig()
    val telemetry = AudioProExtEngine.analyzeAssetOrClip(asset, clip, cfg)
    updatePro { it.copy(audioDspTelemetry = telemetry) }
  }

  fun applyLoudnessMatch(targetLufs: Float) {
    val clip = stateFlow.value.primarySelectedClip ?: return
    val asset = stateFlow.value.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
    val (currentLufs, deltaDb) = AudioProExtEngine.estimateLufsAndMatchGain(asset?.waveformPeaks.orEmpty(), targetLufs)
    updatePrimaryClip("LUFS Loudness Match") { c ->
      c.copy(
        audio = c.audio.copy(volumeDb = (c.audio.volumeDb + deltaDb).coerceIn(-24f, 12f)),
        audioProExt = c.audioProExt.copy(targetLufs = targetLufs),
      )
    }
    refreshAudioDspTelemetry()
    stateFlow.update {
      it.copy(statusMessage = "Matched ${"%.1f".format(currentLufs)} LUFS -> ${"%.1f".format(targetLufs)} LUFS (${"%+.1f".format(deltaDb)} dB)")
    }
  }

  fun addSoundDesignLayer(layerType: String) {
    val tick = livePlayheadFlow.value
    mutateProject("Layer $layerType SFX") { proj ->
      AudioProExtEngine.addSoundDesignLayer(proj, layerType, tick)
    }
    stateFlow.update { it.copy(statusMessage = "Added $layerType SFX layer at playhead") }
    syncPlayer(true)
  }

  // --- AI SUITE (71..80) ---

  fun runFullAiSuiteAudit() {
    updatePro { it.copy(aiSuiteState = it.aiSuiteState.copy(isBusy = true, errorMessage = null)) }
    scope.launch {
      val report = NerdMotionAiToolsService.runFullAiSuiteAudit(stateFlow.value.project)
      updatePro { it.copy(aiSuiteState = report) }
    }
  }

  // --- CREATOR WORKFLOW & NERD MOTION EXCLUSIVES (81..100) ---

  fun updateProjectNotes(notes: String) {
    mutateProject("Edit Project Notes") { proj ->
      proj.copy(creatorMeta = proj.creatorMeta.copy(projectNotes = notes))
    }
  }

  fun updateSelectedClipNote(note: String) {
    updatePrimaryClip("Edit Clip Note") { clip -> clip.copy(clipNote = note) }
  }

  fun addStoryboardCard(title: String, note: String) {
    val clipId = stateFlow.value.primarySelectedClip?.id
    val cleanTitle = title.trim().ifEmpty { "Scene ${stateFlow.value.project.creatorMeta.storyboard.size + 1}" }
    mutateProject("Add Storyboard Card") { proj ->
      proj.copy(
        creatorMeta = proj.creatorMeta.copy(
          storyboard = proj.creatorMeta.storyboard + StoryboardCard(clipId = clipId, title = cleanTitle, sceneNote = note.trim()),
        ),
      )
    }
  }

  fun syncStoryboardFromTimeline() {
    mutateProject("Sync Storyboard") { proj ->
      proj.copy(
        creatorMeta = proj.creatorMeta.copy(
          storyboard = CreatorHealthSandboxEngine.syncStoryboardFromTimeline(proj),
        ),
      )
    }
  }

  fun addShotListItem(code: String, description: String, shotType: String = "MS") {
    mutateProject("Add Shot Item") { proj ->
      val list = proj.creatorMeta.shotList
      val cleanCode = code.trim().ifEmpty { "S${list.size + 1}" }
      proj.copy(
        creatorMeta = proj.creatorMeta.copy(
          shotList = list + ShotListItem(
            shotCode = cleanCode,
            description = description.trim().ifEmpty { "Action beat cut" },
            shotType = shotType,
            linkedClipId = stateFlow.value.primarySelectedClip?.id,
          ),
        ),
      )
    }
  }

  fun toggleShotCompleted(shotId: String) {
    mutateProject("Toggle Shot Completed") { proj ->
      proj.copy(
        creatorMeta = proj.creatorMeta.copy(
          shotList = proj.creatorMeta.shotList.map { s ->
            if (s.id == shotId) s.copy(completed = !s.completed) else s
          },
        ),
      )
    }
  }

  fun setAssetMetadataOverride(assetId: String, reel: String, tagsCsv: String, note: String) {
    val tags = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    mutateProject("Edit Asset Metadata") { proj ->
      val nextMap = proj.creatorMeta.assetMetaOverrides.toMutableMap()
      nextMap[assetId] = AssetMetadataOverride(assetId = assetId, reelName = reel.trim(), tags = tags, note = note.trim())
      proj.copy(creatorMeta = proj.creatorMeta.copy(assetMetaOverrides = nextMap))
    }
  }

  fun selectShortcutProfile(profile: ShortcutProfile) {
    mutateProject("Shortcut Profile (${profile.label})") { proj ->
      proj.copy(creatorMeta = proj.creatorMeta.copy(shortcutProfile = profile))
    }
    stateFlow.update { it.copy(statusMessage = "Shortcut Profile: ${profile.label}") }
  }

  fun runWorkflowMacro(macro: WorkflowMacro) {
    val s = stateFlow.value
    val ids = s.selectedClipIds.ifEmpty { s.primarySelectedClip?.let { setOf(it.id) } ?: emptySet() }
    if (ids.isEmpty()) {
      stateFlow.update { it.copy(statusMessage = "Select 1+ clip(s) before running macro '${macro.name}'") }
      return
    }
    var count = 0
    mutateProject("Macro: ${macro.name}") { proj ->
      val (next, n) = CreatorHealthSandboxEngine.runMacroOnClips(proj, ids, macro)
      count = n
      next
    }
    stateFlow.update { it.copy(statusMessage = "Macro '${macro.name}' applied to $count clip(s)") }
    syncPlayer(true)
  }

  fun refreshHealthReport() {
    val report = CreatorHealthSandboxEngine.analyzeProjectHealth(stateFlow.value.project)
    updatePro { it.copy(healthReport = report) }
  }

  fun purgeUnusedMedia() {
    var removed = 0
    mutateProject("Purge Unused Media") { proj ->
      val (cleaned, count) = CreatorHealthSandboxEngine.purgeUnusedMedia(proj)
      removed = count
      cleaned
    }
    refreshHealthReport()
    stateFlow.update { it.copy(statusMessage = "Removed $removed unused media item(s)") }
  }

  fun toggleLearningMode() {
    updatePro { it.copy(learningModeEnabled = !it.learningModeEnabled) }
  }

  fun createSandboxBranch(name: String) {
    val branch = CreatorHealthSandboxEngine.createSandboxBranch(stateFlow.value.project, name)
    mutateProject("Create Sandbox '${branch.name}'") { proj ->
      proj.copy(sandboxBranches = (proj.sandboxBranches + branch).takeLast(8))
    }
    stateFlow.update { it.copy(statusMessage = "Created sandbox branch '${branch.name}'") }
  }

  fun switchToSandboxBranch(branch: SandboxBranch) {
    val restored = CreatorHealthSandboxEngine.switchToSandboxBranch(stateFlow.value.project, branch) ?: return
    replaceProjectDirect(restored, "Switched to sandbox '${branch.name}'")
    syncPlayer(true)
  }

  fun deleteSandboxBranch(branchId: String) {
    mutateProject("Delete Sandbox Branch") { proj ->
      proj.copy(sandboxBranches = proj.sandboxBranches.filterNot { it.id == branchId })
    }
  }

  fun saveSessionSnapshot() {
    val s = stateFlow.value
    CreatorHealthSandboxEngine.saveWorkspaceSession(
      context = app,
      projectId = s.project.id,
      playheadTicks = livePlayheadFlow.value,
      activeProTabName = s.pro.activeProTab.name,
      pixelsPerSecond = s.pixelsPerSecond,
    )
    stateFlow.update { it.copy(statusMessage = "Saved workspace session state") }
  }

  /** Feature #93: Extract & apply Style DNA across all unlocked visual clips. */
  fun applyStyleDnaToTimeline(dnaName: String = "Nerd Motion Style DNA") {
    var appliedCount = 0
    mutateProject("Apply Style DNA") { proj ->
      val dna = proj.motionDna ?: com.example.vanta.engine.exclusives.VantaExclusivesEngine.extractMotionDna(proj, dnaName)
      var next = proj.copy(motionDna = dna)
      next.activeSequence.tracks.flatMap { it.clips }.forEach { c ->
        if (!c.isLocked && c.trackType == com.example.vanta.core.model.TrackType.VIDEO) {
          next = com.example.vanta.engine.exclusives.VantaExclusivesEngine.applyMotionDnaToClip(next, c.id, dna)
          appliedCount++
        }
      }
      next
    }
    stateFlow.update { it.copy(statusMessage = "Applied Style DNA across $appliedCount clip(s)") }
    syncPlayer(true)
  }

  /** Feature #94: Smart Scene Builder from Shot List / Storyboard & Media Pool. */
  fun smartBuildSceneFromShots() {
    val hasVisualMedia = stateFlow.value.project.mediaPool.any {
      it.type == com.example.vanta.core.model.MediaType.VIDEO || it.type == com.example.vanta.core.model.MediaType.IMAGE
    }
    if (!hasVisualMedia) {
      stateFlow.update { it.copy(statusMessage = "Import video/image clips to assemble scene") }
      return
    }
    val mode = if (stateFlow.value.project.creatorMeta.storyboard.isNotEmpty() ||
      stateFlow.value.project.creatorMeta.shotList.isNotEmpty()
    ) {
      SceneAssemblyMode.STORYBOARD_ORDER
    } else {
      SceneAssemblyMode.BEAT_PACED
    }
    var count = 0
    mutateProject("Smart Scene Builder") { proj ->
      val (next, n) = WorkflowProEngine.assembleScene(proj, mode, gapMs = 0L)
      count = n
      next
    }
    stateFlow.update { it.copy(statusMessage = "Smart Scene Builder assembled $count clip(s) (${mode.label})") }
    syncPlayer(true)
  }

  /** Feature #96: Asset Extraction Lab — extract still PNG frame from selected clip into app export cache. */
  fun extractSelectedClipStillFrame() {
    val s = stateFlow.value
    val clip = s.primarySelectedClip ?: run {
      stateFlow.update { it.copy(statusMessage = "Select a clip to extract a still frame") }
      return
    }
    val asset = s.project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: run {
      stateFlow.update { it.copy(statusMessage = "Selected clip has no linked media asset") }
      return
    }
    val relTick = (livePlayheadFlow.value - clip.timelineStartTicks).coerceIn(0L, clip.timelineDurationTicks)
    val srcUs = (clip.sourceInTicks + (relTick * clip.speed).toLong()).coerceAtLeast(0L)
    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
      val outDir = java.io.File(app.cacheDir, "nerd_motion_exports").apply { mkdirs() }
      val outFile = java.io.File(outDir, "${clip.label.replace(Regex("[^A-Za-z0-9._-]"), "_")}_${srcUs / 1000L}ms.png")
      val extracted = runCatching {
        val uri = android.net.Uri.parse(asset.uriString)
        val bmp = if (asset.type == com.example.vanta.core.model.MediaType.IMAGE) {
          app.contentResolver.openInputStream(uri)?.use { stream ->
            android.graphics.BitmapFactory.decodeStream(stream)
          }
        } else {
          val retriever = android.media.MediaMetadataRetriever()
          try {
            retriever.setDataSource(app, uri)
            retriever.getFrameAtTime(srcUs, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          } finally {
            runCatching { retriever.release() }
          }
        }
        if (bmp != null) {
          java.io.FileOutputStream(outFile).use { fos ->
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, fos)
          }
          bmp.recycle()
          true
        } else {
          false
        }
      }.getOrDefault(false)

      if (extracted) {
        val sizeKb = (outFile.length() / 1024L).coerceAtLeast(1L)
        val msg = "Extracted PNG (${sizeKb} KB): ${outFile.name}"
        updatePro { it.copy(extractedAssetMessage = outFile.absolutePath) }
        stateFlow.update { it.copy(statusMessage = msg) }
      } else {
        updatePro { it.copy(extractedAssetMessage = "Could not decode readable frame from ${asset.displayName}") }
        stateFlow.update { it.copy(statusMessage = "No readable local video/image stream for '${asset.displayName}'") }
      }
    }
  }
}
