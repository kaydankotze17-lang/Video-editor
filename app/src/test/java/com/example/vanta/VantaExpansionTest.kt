package com.example.vanta

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.vanta.core.model.AudioFadeCurve
import com.example.vanta.core.model.ObjectRemovalConfig
import com.example.vanta.core.model.RelightingSettings
import com.example.vanta.engine.ai.VantaAiVisionEngine
import com.example.vanta.core.model.AudioProConfig
import com.example.vanta.core.model.AudioScalarKeyframe
import com.example.vanta.core.model.AudioTimeRange
import com.example.vanta.core.model.BeatCutCadence
import com.example.vanta.core.model.ClipRole
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.PerspectiveWarpConfig
import com.example.vanta.core.model.PerspectiveWarpKeyframe
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VANTA_PROJECT_SCHEMA_VERSION
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.VantaProjectSerializer
import com.example.vanta.engine.audio.VantaAudioDspEngine
import com.example.vanta.engine.exclusives.VantaExclusivesEngine
import com.example.vanta.engine.fx.CreativeFxEngine
import com.example.vanta.engine.fx.VantaFxCatalog
import com.example.vanta.engine.history.VantaEditHistoryManager
import com.example.vanta.engine.timeline.ClipAlignMode
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.timeline.TimelineMultiClipEngine
import com.example.vanta.engine.timeline.TimelineSearchEngine
import com.example.vanta.engine.timeline.VantaBeatEngine
import com.example.vanta.engine.timeline.VantaCompoundFreezeReverseEngine
import com.example.vanta.engine.workflow.VantaWorkflowEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaExpansionTest {

  private fun buildTwoClipProject(): VantaProject {
    val asset1 = MediaAsset(
      id = "a1",
      displayName = "sakuga_cut1.mp4",
      uriString = "content://media/video/1",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
      frameRate = RationalRate.FPS_60,
    )
    val asset2 = MediaAsset(
      id = "a2",
      displayName = "sakuga_cut2.mp4",
      uriString = "content://media/video/2",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(4.0),
      frameRate = RationalRate.FPS_60,
    )
    val audio = MediaAsset(
      id = "au1",
      displayName = "phonk_beat.wav",
      uriString = "content://media/audio/1",
      mimeType = "audio/wav",
      type = MediaType.AUDIO,
      durationTicks = Timebase.secondsToTicks(8.0),
    )
    var proj = VantaProject.createNew("Vanta Test").copy(mediaPool = listOf(asset1, asset2, audio))
    proj = TimelineEngine.addAssetToTimeline(proj, asset1).first
    proj = TimelineEngine.addAssetToTimeline(proj, asset2).first
    proj = TimelineEngine.addAssetToTimeline(proj, audio).first
    return proj
  }

  @Test
  fun `schema v1 migrates cleanly and unknown fields roundtrip`() {
    val legacyJson = """
      {
        "schemaVersion": 1,
        "id": "legacy_01",
        "name": "Legacy V1 Edit",
        "customPluginMeta": {"version": 99, "author": "editor"},
        "sequences": [
          {
            "id": "main_seq",
            "name": "Main Sequence",
            "width": 1080,
            "height": 1920,
            "tracks": []
          }
        ]
      }
    """.trimIndent()
    val parsed = VantaProjectSerializer.fromJsonString(legacyJson)
    assertEquals("legacy_01", parsed.id)
    assertEquals("Legacy V1 Edit", parsed.name)
    assertTrue(parsed.unknownFieldsJson.contains("customPluginMeta"))

    val reEncoded = VantaProjectSerializer.toJsonString(parsed, pretty = false)
    assertTrue(reEncoded.contains("\"schemaVersion\":$VANTA_PROJECT_SCHEMA_VERSION"))
    assertTrue(reEncoded.contains("customPluginMeta"))
  }

  @Test
  fun `multi clip engine moves duplicates locks aligns distributes and batch edits`() {
    val proj = buildTwoClipProject()
    val vClips = proj.activeSequence.tracks.first { it.id == "v1" }.clips
    val aClips = proj.activeSequence.tracks.first { it.id == "a1" }.clips
    val crossSelection = setOf(vClips[0].id, vClips[1].id, aClips[0].id)

    val moved = TimelineMultiClipEngine.moveSelectedClipsByDelta(
      proj,
      crossSelection,
      Timebase.secondsToTicks(1.0),
    )
    assertEquals(
      vClips[0].timelineStartTicks + Timebase.secondsToTicks(1.0),
      moved.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == vClips[0].id }.timelineStartTicks,
    )
    assertEquals(
      aClips[0].timelineStartTicks + Timebase.secondsToTicks(1.0),
      moved.activeSequence.tracks.first { it.id == "a1" }.clips.first().timelineStartTicks,
    )

    val (duped, dupIds) = TimelineMultiClipEngine.duplicateSelectedClips(moved, setOf(vClips[0].id))
    assertEquals(1, dupIds.size)
    assertEquals(3, duped.activeSequence.tracks.first { it.id == "v1" }.clips.size)

    // Lock protection prevents move and deletion of locked clip
    val locked = TimelineMultiClipEngine.toggleLockSelected(duped, setOf(vClips[0].id))
    val afterLockedMove = TimelineMultiClipEngine.moveSelectedClipsByDelta(
      locked,
      setOf(vClips[0].id),
      Timebase.secondsToTicks(2.0),
    )
    assertEquals(
      locked.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == vClips[0].id }.timelineStartTicks,
      afterLockedMove.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == vClips[0].id }.timelineStartTicks,
    )

    val fxTemplate = VantaFxCatalog.instantiateEffect(VantaFxCatalog.allEffects.first { it.fxId == "lit_deep_glow" })
    val batchedFx = TimelineMultiClipEngine.applyEffectToSelected(duped, setOf(vClips[0].id, vClips[1].id), fxTemplate)
    assertTrue(batchedFx.activeSequence.tracks.first { it.id == "v1" }.clips.filter { it.id in setOf(vClips[0].id, vClips[1].id) }.all { it.effects.isNotEmpty() })

    val distributed = TimelineMultiClipEngine.distributeSelectedClipsEvenly(
      duped,
      duped.activeSequence.tracks.first { it.id == "v1" }.clips.map { it.id }.toSet(),
    )
    assertEquals(3, distributed.activeSequence.tracks.first { it.id == "v1" }.clips.size)

    val aligned = TimelineMultiClipEngine.alignSelectedClips(
      duped,
      setOf(vClips[0].id, vClips[1].id),
      ClipAlignMode.LEFT_EDGE,
    )
    val alignedClips = aligned.activeSequence.tracks.first { it.id == "v1" }.clips.filter { it.id in setOf(vClips[0].id, vClips[1].id) }
    assertEquals(alignedClips[0].timelineStartTicks, alignedClips[1].timelineStartTicks)
  }

  @Test
  fun `beat engine respects cadence and splits clips non destructively`() {
    val proj = buildTwoClipProject()
    val clip = proj.activeSequence.tracks.first { it.id == "v1" }.clips.first()
    val beats = (1..8).map { i -> Timebase.millisToTicks(i * 450L) }
    val grid = VantaBeatEngine.buildGridFromPeaks(beats, estimatedBpm = 133, energyCurve = listOf(0.95f, 0.4f, 0.5f, 0.45f, 0.98f, 0.35f, 0.5f, 0.4f))

    val downbeatsOnly = VantaBeatEngine.suggestCuts(grid, BeatCutCadence.DOWNBEAT_ONLY)
    val everyBeat = VantaBeatEngine.suggestCuts(grid, BeatCutCadence.QUARTER_BEAT)
    assertTrue(downbeatsOnly.size < everyBeat.size)

    val cutProj = VantaBeatEngine.applyBeatCutsToClip(proj, clip.id, downbeatsOnly)
    assertTrue(cutProj.activeSequence.tracks.first { it.id == "v1" }.clips.size > proj.activeSequence.tracks.first { it.id == "v1" }.clips.size)
    assertTrue(cutProj.activeSequence.markers.isNotEmpty())
  }

  @Test
  fun `freeze frame reverse editing and compound clip workflows preserve timing`() {
    val proj = buildTwoClipProject()
    val firstClip = proj.activeSequence.tracks.first { it.id == "v1" }.clips.first()

    val (withFreeze, freezeClip) = VantaCompoundFreezeReverseEngine.createFreezeFrameAtPlayhead(
      project = proj,
      clipId = firstClip.id,
      playheadTicks = Timebase.secondsToTicks(1.5),
      freezeDurationMs = 1500L,
    )
    assertNotNull(freezeClip)
    assertTrue(freezeClip!!.isFreezeFrame)
    assertEquals(ClipRole.FREEZE_FRAME, freezeClip.clipRole)

    val resized = VantaCompoundFreezeReverseEngine.resizeFreezeFrame(withFreeze, freezeClip.id, 2500L)
    val updatedFreeze = resized.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == freezeClip.id }
    assertTrue(abs(Timebase.ticksToMillis(updatedFreeze.timelineDurationTicks) - 2500L) <= 40L)

    // Independent video vs audio reverse
    val revVideo = VantaCompoundFreezeReverseEngine.toggleVideoReverseIndependent(proj, firstClip.id)
    val vReversedClip = revVideo.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == firstClip.id }
    assertTrue(vReversedClip.velocity.isReversed)
    assertFalse(vReversedClip.audioPro.isAudioReversed)

    val revAudio = VantaCompoundFreezeReverseEngine.toggleAudioReverseIndependent(revVideo, firstClip.id, "file:///tmp/rev.wav")
    val vaReversedClip = revAudio.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == firstClip.id }
    assertTrue(vaReversedClip.audioPro.isAudioReversed)
    assertEquals("file:///tmp/rev.wav", vaReversedClip.audioPro.reversedAudioUri)

    // Compound clip creation, open, exit & flatten
    val secondClip = proj.activeSequence.tracks.first { it.id == "v1" }.clips[1]
    val (withCompound, compClip) = VantaCompoundFreezeReverseEngine.createCompoundClip(
      proj,
      setOf(firstClip.id, secondClip.id),
      "Sakuga Combo",
    )
    assertNotNull(compClip)
    assertEquals(ClipRole.COMPOUND, compClip!!.clipRole)
    assertEquals(2, withCompound.sequences.size)

    val opened = VantaCompoundFreezeReverseEngine.openCompoundClip(withCompound, compClip.id)
    assertEquals(compClip.nestedSequenceId, opened.activeSequenceId)
    val flattened = VantaCompoundFreezeReverseEngine.flattenSequenceClips(withCompound, withCompound.activeSequence, TrackType.VIDEO)
    assertEquals(2, flattened.size)

    val exited = VantaCompoundFreezeReverseEngine.exitCompoundClip(opened)
    assertEquals("main_seq", exited.activeSequenceId)
  }

  @Test
  fun `audio dsp evaluates ducking sync cross correlation fades and pcm reverse`() {
    val segs = listOf(AudioTimeRange(startMs = 1000L, endMs = 2500L))
    val cfg = AudioProConfig(duckingEnabled = true, duckingIntensity = 0.7f, duckingAttackMs = 100L, duckingReleaseMs = 200L)
    assertEquals(1f, VantaAudioDspEngine.evaluateDuckingGain(cfg, segs, 500L), 0.01f)
    assertTrue(VantaAudioDspEngine.evaluateDuckingGain(cfg, segs, 1500L) < 0.4f)
    assertTrue(VantaAudioDspEngine.evaluateDuckingGain(cfg, segs, 2600L) in 0.35f..0.85f)

    // Cross-correlation lag recovery
    val ref = listOf(0.1f, 0.2f, 0.9f, 0.4f, 0.1f, 0.05f, 0.1f, 0.1f)
    val shifted = listOf(0.05f, 0.05f, 0.1f, 0.2f, 0.9f, 0.4f, 0.1f, 0.05f)
    val offset = VantaAudioDspEngine.computeSyncOffsetTicks(
      targetPeaks = shifted,
      referencePeaks = ref,
      targetDurationTicks = Timebase.secondsToTicks(4.0),
      referenceDurationTicks = Timebase.secondsToTicks(4.0),
    )
    assertTrue(offset > 0L)

    val sCurve = VantaAudioDspEngine.shapeCurve(0.5f, AudioFadeCurve.S_CURVE)
    val logCurve = VantaAudioDspEngine.shapeCurve(0.5f, AudioFadeCurve.LOGARITHMIC)
    assertEquals(0.5f, sCurve, 0.01f)
    assertTrue(logCurve > 0.7f)

    val interp = VantaAudioDspEngine.evaluateScalarKeyframes(
      listOf(
        AudioScalarKeyframe(relativeTick = 0L, value = 1.0f),
        AudioScalarKeyframe(relativeTick = 1000L, value = 2.0f),
      ),
      relativeTick = 500L,
      defaultValue = 1.0f,
    )
    assertEquals(1.5f, interp, 0.01f)

    val stereo = shortArrayOf(10, 20, 30, 40, 50, 60)
    val rev = VantaAudioDspEngine.reversePcm16Interleaved(stereo, channels = 2)
    assertTrue(rev.contentEquals(shortArrayOf(50, 60, 30, 40, 10, 20)))
  }

  @Test
  fun `creative fx and keyframed perspective warp evaluate accurately`() {
    val proj = buildTwoClipProject()
    val clip = proj.activeSequence.tracks.first { it.id == "v1" }.clips.first().copy(
      perspectiveWarp = PerspectiveWarpConfig(
        enabled = true,
        animateKeyframes = listOf(
          PerspectiveWarpKeyframe(normalizedTime = 0f, topLeftX = 0f, topLeftY = 0f),
          PerspectiveWarpKeyframe(normalizedTime = 1f, topLeftX = 0.2f, topLeftY = 0.4f),
        ),
      ),
    )
    val mid = CreativeFxEngine.evaluate(clip, normT = 0.5f)
    assertTrue(mid.perspectiveCorners.topLeftX in 0.05f..0.15f)
    assertTrue(mid.perspectiveCorners.topLeftY in 0.15f..0.25f)
  }

  @Test
  fun `timeline search diagnostics blueprints motion dna and history checkpoints work end to end`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val proj = buildTwoClipProject()

    val searchHits = TimelineSearchEngine.search(proj, "sakuga")
    assertTrue(searchHits.size >= 2)

    val diagnostics = VantaWorkflowEngine.runDiagnostics(context, proj)
    assertTrue(diagnostics.isNotEmpty())

    val exportIntel = VantaExclusivesEngine.analyzeExportReadiness(context, proj, ExportConfig())
    assertTrue(exportIntel.readinessLabel.isNotBlank())
    assertTrue(exportIntel.estimatedFileSizeMb >= 1L)

    // Blueprint strips private URIs by default
    val bp = VantaExclusivesEngine.exportProjectBlueprint(proj, "Sakuga Blueprint", includePrivateMediaUris = false)
    assertFalse(bp.serializedProjectJson.contains("content://media/video/1"))
    val instantiated = VantaExclusivesEngine.instantiateFromBlueprint(bp)
    assertNotNull(instantiated)

    // Motion DNA extract & apply
    val dna = VantaExclusivesEngine.extractMotionDna(proj, "Test DNA")
    val clipId = proj.activeSequence.tracks.first { it.id == "v1" }.clips.first().id
    val withDna = VantaExclusivesEngine.applyMotionDnaToClip(proj, clipId, dna.copy(contrastBias = 1.42f))
    assertEquals(1.42f, withDna.activeSequence.tracks.first { it.id == "v1" }.clips.first().color.contrast, 0.01f)

    // History checkpoint + restore
    val withCp = VantaEditHistoryManager.createCheckpoint(proj, "Baseline")
    val edited = TimelineEngine.updateClip(withCp, clipId) { c ->
      c.copy(color = ColorAdjustments(contrast = 1.75f))
    }
    val cpId = withCp.historyCheckpoints.first().id
    val restored = VantaEditHistoryManager.restoreCheckpoint(edited.copy(historyCheckpoints = withCp.historyCheckpoints), cpId)
    assertNotNull(restored)
    assertEquals(1.0f, restored!!.activeSequence.tracks.first { it.id == "v1" }.clips.first().color.contrast, 0.01f)
  }

  @Test
  fun `ai vision algorithms detect subjects nudge masks interpolate frames relight and reconstruct patches`() {
    val bmpA = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    val bmpB = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
    for (y in 0 until 48) {
      for (x in 0 until 48) {
        val isSubjectA = x in 14..32 && y in 10..38
        val isSubjectB = x in 16..34 && y in 10..38
        bmpA.setPixel(x, y, if (isSubjectA) Color.rgb(220, 210, 240) else Color.rgb(20, 22, 30))
        bmpB.setPixel(x, y, if (isSubjectB) Color.rgb(220, 210, 240) else Color.rgb(20, 22, 30))
      }
    }

    val subjects = VantaAiVisionEngine.extractSubjectsFromBitmap(bmpA)
    assertTrue(subjects.isNotEmpty())
    val nudged = VantaAiVisionEngine.nudgeMaskPolygon(subjects.first().maskPolygon, dx = 0.05f, dy = -0.02f, scaleFactor = 1.05f)
    assertTrue(nudged.points.isNotEmpty())

    val interp = VantaAiVisionEngine.interpolateFramePair(bmpA, bmpB, 0.5f)
    assertEquals(48, interp.width)

    val relit = VantaAiVisionEngine.applyRelightToBitmap(bmpA, RelightingSettings(enabled = true, exposureBoost = 0.4f, keyLightIntensity = 0.6f))
    assertTrue(Color.red(relit.getPixel(24, 24)) >= Color.red(bmpA.getPixel(24, 24)) - 10)

    val removed = VantaAiVisionEngine.reconstructMaskedRegion(
      bmpA,
      ObjectRemovalConfig(enabled = true, roiCenterX = 0.5f, roiCenterY = 0.5f, roiWidth = 0.2f, roiHeight = 0.2f),
    )
    assertEquals(48, removed.width)
  }
}
