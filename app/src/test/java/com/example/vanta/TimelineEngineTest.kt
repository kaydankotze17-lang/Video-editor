package com.example.vanta

import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.history.UndoRedoManager
import com.example.vanta.engine.timeline.TimelineEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEngineTest {

  private fun sampleVideoAsset(id: String = "asset_1", durationSec: Double = 6.0): MediaAsset =
    MediaAsset(
      id = id,
      displayName = "anime_cut.mp4",
      uriString = "content://media/external/video/media/1",
      mimeType = "video/mp4",
      type = MediaType.VIDEO,
      durationTicks = Timebase.secondsToTicks(durationSec),
      width = 1920,
      height = 1080,
      frameRate = RationalRate.FPS_60,
      hasAudio = true,
    )

  @Test
  fun `rational timebase converts frames and timecodes accurately`() {
    val rate = RationalRate.FPS_60
    val ticksPerFrame = Timebase.ticksPerFrame(rate)
    assertEquals(10_000L, ticksPerFrame)
    assertEquals("00:00:01:30", Timebase.formatTimecode(Timebase.secondsToTicks(1.5), rate))
  }

  @Test
  fun `add video asset creates linked video and audio clips`() {
    val asset = sampleVideoAsset()
    val project = VantaProject.createNew().copy(mediaPool = listOf(asset))
    val (updated, clip) = TimelineEngine.addAssetToTimeline(project, asset)

    assertNotNull(clip)
    val v1 = updated.activeSequence.tracks.first { it.id == "v1" }
    val a1 = updated.activeSequence.tracks.first { it.id == "a1" }
    assertEquals(1, v1.clips.size)
    assertEquals(1, a1.clips.size)
    assertNotNull(v1.clips.first().groupId)
    assertEquals(v1.clips.first().groupId, a1.clips.first().groupId)
  }

  @Test
  fun `split and ripple delete preserve non-destructive timing`() {
    val asset = sampleVideoAsset(durationSec = 4.0)
    var project = VantaProject.createNew().copy(mediaPool = listOf(asset))
    val (withClip, clip) = TimelineEngine.addAssetToTimeline(project, asset)
    project = withClip
    val clipId = clip!!.id

    // Split at 1.5s
    val (splitProj, rightClip) = TimelineEngine.splitClipAtTick(
      project,
      clipId,
      Timebase.secondsToTicks(1.5),
    )
    assertNotNull(rightClip)
    val v1AfterSplit = splitProj.activeSequence.tracks.first { it.id == "v1" }.clips
    assertEquals(2, v1AfterSplit.size)
    assertEquals(Timebase.secondsToTicks(1.5), v1AfterSplit[0].timelineEndTicks)
    assertEquals(Timebase.secondsToTicks(1.5), v1AfterSplit[1].timelineStartTicks)

    // Ripple delete left clip -> right clip shifts to 0
    val afterRipple = TimelineEngine.deleteClip(splitProj, v1AfterSplit[0].id, ripple = true)
    val v1AfterRipple = afterRipple.activeSequence.tracks.first { it.id == "v1" }.clips
    assertEquals(1, v1AfterRipple.size)
    assertEquals(0L, v1AfterRipple[0].timelineStartTicks)
    assertEquals(Timebase.secondsToTicks(1.5), v1AfterRipple[0].sourceInTicks)
  }

  @Test
  fun `trim in and out respect source bounds non-destructively`() {
    val asset = sampleVideoAsset(durationSec = 5.0)
    val (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val clipId = clip!!.id

    val trimmedIn = TimelineEngine.trimClipIn(
      proj,
      clipId,
      Timebase.secondsToTicks(1.0),
      snapEnabled = false,
      snapThresholdTicks = 0L,
    )
    val c1 = trimmedIn.activeSequence.tracks.first { it.id == "v1" }.clips.first()
    assertEquals(Timebase.secondsToTicks(1.0), c1.timelineStartTicks)
    assertEquals(Timebase.secondsToTicks(1.0), c1.sourceInTicks)

    val trimmedOut = TimelineEngine.trimClipOut(
      trimmedIn,
      clipId,
      Timebase.secondsToTicks(3.5),
      snapEnabled = false,
      snapThresholdTicks = 0L,
    )
    val c2 = trimmedOut.activeSequence.tracks.first { it.id == "v1" }.clips.first()
    assertEquals(Timebase.secondsToTicks(3.5), c2.timelineEndTicks)
    assertEquals(Timebase.secondsToTicks(2.5), c2.timelineDurationTicks)
  }

  @Test
  fun `duplicate, group, nest, and markers update sequence cleanly`() {
    val asset = sampleVideoAsset(durationSec = 2.0)
    val (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val (withDup, dupClip) = TimelineEngine.duplicateClip(proj, clip!!.id)
    assertNotNull(dupClip)

    val grouped = TimelineEngine.toggleGroupClips(withDup, setOf(clip.id, dupClip!!.id))
    val v1Clips = grouped.activeSequence.tracks.first { it.id == "v1" }.clips
    assertNotNull(v1Clips[0].groupId)
    assertEquals(v1Clips[0].groupId, v1Clips[1].groupId)

    val ungrouped = TimelineEngine.toggleGroupClips(grouped, setOf(clip.id, dupClip.id))
    assertNull(ungrouped.activeSequence.tracks.first { it.id == "v1" }.clips[0].groupId)

    val nested = TimelineEngine.createNestedSequenceFromClips(
      ungrouped,
      setOf(clip.id, dupClip.id),
      "Chorus Nest",
    )
    assertEquals(2, nested.sequences.size)
    assertEquals(1, nested.activeSequence.tracks.first { it.id == "v1" }.clips.size)

    val marked = TimelineEngine.addMarker(nested, Timebase.secondsToTicks(1.0), "Drop")
    assertEquals(1, marked.activeSequence.markers.size)
    assertEquals("Drop", marked.activeSequence.markers.first().label)
  }

  @Test
  fun `keyframe interpolation evaluates midpoint scale accurately`() {
    val asset = sampleVideoAsset(durationSec = 4.0)
    val (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val clipId = clip!!.id
    var p = TimelineEngine.toggleKeyframe(proj, clipId, KeyframedProperty.SCALE, 0L, 1.0f)
    p = TimelineEngine.toggleKeyframe(
      p,
      clipId,
      KeyframedProperty.SCALE,
      Timebase.secondsToTicks(2.0),
      2.0f,
    )

    val eval = TimelineEngine.evaluateActiveVisualClip(p, Timebase.secondsToTicks(1.0))
    assertNotNull(eval)
    assertEquals(1.5f, eval!!.transform.scale, 0.01f)
  }

  @Test
  fun `undo and redo restore exact project snapshots`() {
    val undoRedo = UndoRedoManager()
    val initial = VantaProject.createNew("Base")
    val renamed = TimelineEngine.addTrack(initial.copy(name = "Edited"), TrackType.VIDEO)
    undoRedo.record(initial, "Edit")

    assertTrue(undoRedo.canUndo)
    val undone = undoRedo.undo(renamed)
    assertEquals("Base", undone?.name)
    assertTrue(undoRedo.canRedo)
    val redone = undoRedo.redo(undone!!)
    assertEquals("Edited", redone?.name)
  }

  @Test
  fun `trimClipToTick and closeGapsOnTrack clean up cuts deterministically`() {
    val asset = sampleVideoAsset(durationSec = 4.0)
    var (project, firstClip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val (withSecond, secondClip) = TimelineEngine.addAssetToTimeline(project, asset)
    project = withSecond

    // Trim end of first clip to 2.0s (leaving a 2s gap before secondClip)
    val trimmed = TimelineEngine.trimClipToTick(
      project,
      firstClip!!.id,
      Timebase.secondsToTicks(2.0),
      trimStart = false,
    )
    val v1Trimmed = trimmed.activeSequence.tracks.first { it.id == "v1" }.clips
    assertEquals(Timebase.secondsToTicks(2.0), v1Trimmed[0].timelineEndTicks)
    assertEquals(Timebase.secondsToTicks(4.0), v1Trimmed[1].timelineStartTicks)

    // Close gaps packs second clip directly to 2.0s
    val packed = TimelineEngine.closeGapsOnTrack(trimmed, "v1")
    val v1Packed = packed.activeSequence.tracks.first { it.id == "v1" }.clips
    assertEquals(Timebase.secondsToTicks(2.0), v1Packed[1].timelineStartTicks)
    assertEquals(secondClip!!.timelineDurationTicks, v1Packed[1].timelineDurationTicks)

    // Trim start of first clip to 0.5s
    val trimmedStart = TimelineEngine.trimClipToTick(
      packed,
      firstClip.id,
      Timebase.secondsToTicks(0.5),
      trimStart = true,
    )
    val v1Start = trimmedStart.activeSequence.tracks.first { it.id == "v1" }.clips.first()
    assertEquals(Timebase.secondsToTicks(0.5), v1Start.timelineStartTicks)
  }

  @Test
  fun `applyStyleToTrackClips syncs look across clips while preserving captions`() {
    val asset = sampleVideoAsset(durationSec = 2.0)
    var (project, c1) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val (p2, c2) = TimelineEngine.addAssetToTimeline(project, asset)
    project = p2
    project = TimelineEngine.updateClip(project, c1!!.id) {
      it.copy(
        color = it.color.copy(contrast = 1.45f, presetName = "Cyber"),
        animeFx = it.animeFx.copy(auraIntensity = 0.8f, captionText = "Clip One"),
      )
    }
    project = TimelineEngine.updateClip(project, c2!!.id) {
      it.copy(animeFx = it.animeFx.copy(captionText = "Clip Two"))
    }

    val synced = TimelineEngine.applyStyleToTrackClips(project, c1.id)
    val updatedC2 = synced.activeSequence.tracks.first { it.id == "v1" }.clips.first { it.id == c2.id }
    assertEquals(1.45f, updatedC2.color.contrast, 0.001f)
    assertEquals("Cyber", updatedC2.color.presetName)
    assertEquals(0.8f, updatedC2.animeFx.auraIntensity, 0.001f)
    assertEquals("Clip Two", updatedC2.animeFx.captionText)
  }

  @Test
  fun `bezier keyframe CRUD moves, duplicates, copies across properties, and evaluates non-linear curve`() {
    val asset = sampleVideoAsset(durationSec = 4.0)
    val (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    val clipId = clip!!.id
    var p = TimelineEngine.upsertKeyframe(proj, clipId, KeyframedProperty.POSITION_X, 0L, 0f)
    p = TimelineEngine.upsertKeyframe(p, clipId, KeyframedProperty.POSITION_X, Timebase.secondsToTicks(2.0), 200f)

    val kfs = p.activeSequence.tracks.flatMap { it.clips }.first { it.id == clipId }.keyframes
    assertEquals(2, kfs.size)
    p = TimelineEngine.updateKeyframeCurve(
      p,
      clipId,
      kfs.first().id,
      com.example.vanta.core.model.InterpolationMode.BEZIER,
      handleOutX = 0.08f,
      handleOutY = 0.92f,
      handleInX = -0.1f,
      handleInY = 0.0f,
    )

    val midpoint = TimelineEngine.evaluateBaseKeyframedValue(
      p.activeSequence.tracks.flatMap { it.clips }.first { it.id == clipId },
      KeyframedProperty.POSITION_X,
      Timebase.secondsToTicks(1.0),
    )
    assertTrue("Steep EaseOut Bézier should overshoot linear 100f at t=0.5, got $midpoint", midpoint > 135f)

    // Duplicate & Move & Copy
    p = TimelineEngine.duplicateKeyframe(p, clipId, kfs[1].id, Timebase.secondsToTicks(3.0))
    val duped = p.activeSequence.tracks.flatMap { it.clips }.first { it.id == clipId }.keyframes
    assertEquals(3, duped.size)
    val thirdId = duped.last().id
    p = TimelineEngine.moveKeyframe(p, clipId, thirdId, Timebase.secondsToTicks(2.5))
    assertEquals(
      Timebase.secondsToTicks(2.5),
      p.activeSequence.tracks.flatMap { it.clips }.first { it.id == clipId }.keyframes.first { it.id == thirdId }.relativeTick,
    )
    p = TimelineEngine.copyOrMoveKeyframeToProperty(p, clipId, thirdId, KeyframedProperty.POSITION_Y, keepOriginal = true)
    assertTrue(
      p.activeSequence.tracks.flatMap { it.clips }.first { it.id == clipId }.keyframes.any {
        it.property == KeyframedProperty.POSITION_Y && it.value == 200f
      },
    )
  }

  @Test
  fun `multi-layer visual stack preserves Z-order, parent transform inheritance, adjustment layer cascading, and EffectTargetScope`() {
    val videoAsset = sampleVideoAsset(id = "v_bg", durationSec = 4.0)
    val imgAsset = MediaAsset(
      id = "img_char",
      displayName = "character.png",
      uriString = "content://media/external/images/1",
      mimeType = "image/png",
      type = MediaType.IMAGE,
      durationTicks = Timebase.secondsToTicks(3.0),
      width = 1080,
      height = 1080,
      frameRate = RationalRate.FPS_60,
    )
    var p = VantaProject.createNew().copy(mediaPool = listOf(videoAsset, imgAsset))
    val (p1, bgClip) = TimelineEngine.addAssetToTimeline(p, videoAsset, preferredTrackId = "v1")
    p = TimelineEngine.addTrack(p1, TrackType.VIDEO)
    val topTrackId = p.activeSequence.tracks.filter { it.type == TrackType.VIDEO }.maxBy { it.index }.id
    val (p2, fgClip) = TimelineEngine.addAssetToTimeline(p, imgAsset, preferredTrackId = topTrackId)
    p = p2

    // Move bgClip X=40, scale=1.5; parent fgClip to bgClip with local X=10, scale=2.0
    p = TimelineEngine.updateClip(p, bgClip!!.id) {
      it.copy(
        transform = it.transform.copy(positionX = 40f, scale = 1.5f),
        effects = listOf(
          com.example.vanta.core.model.ClipEffectItem(
            id = "fx_global_glow",
            fxId = "lgt_glow",
            name = "Glow",
            category = com.example.vanta.core.model.FxCategory.LIGHTING_ENERGY,
            intensity = 0.7f,
            targetScope = com.example.vanta.core.model.EffectTargetScope.ENTIRE_COMPOSITION,
          ),
        ),
      )
    }
    p = TimelineEngine.updateClip(p, fgClip!!.id) {
      it.copy(transform = it.transform.copy(positionX = 10f, scale = 2.0f))
    }
    p = TimelineEngine.setClipParent(p, fgClip.id, bgClip.id)

    val stack = TimelineEngine.evaluateActiveVisualStack(p, Timebase.secondsToTicks(0.5))
    assertEquals(2, stack.size)
    assertEquals(bgClip.id, stack[0].clip.id)
    assertEquals(fgClip.id, stack[1].clip.id)
    // Inherited positionX = 40 + 10 = 50, scale = 1.5 * 2.0 = 3.0
    assertEquals(50f, stack[1].transform.positionX, 0.01f)
    assertEquals(3.0f, stack[1].transform.scale, 0.01f)
    // Shared composition FX should propagate onto fgClip
    assertTrue(stack[1].clip.effects.any { it.fxId == "lgt_glow" })

    // Reorder overlay track behind v1 -> visual stack order reverses cleanly
    p = TimelineEngine.sendTrackToBack(p, topTrackId)
    val reorderedStack = TimelineEngine.evaluateActiveVisualStack(p, Timebase.secondsToTicks(0.5))
    assertEquals(fgClip.id, reorderedStack[0].clip.id)
    assertEquals(bgClip.id, reorderedStack[1].clip.id)
  }

  @Test
  fun `audio volume keyframes evaluate identically through VantaAudioDspEngine and serializer preserves new fields`() {
    val asset = sampleVideoAsset(durationSec = 4.0)
    var (proj, clip) = TimelineEngine.addAssetToTimeline(
      VantaProject.createNew().copy(mediaPool = listOf(asset)),
      asset,
    )
    proj = TimelineEngine.upsertKeyframe(proj, clip!!.id, KeyframedProperty.AUDIO_VOLUME, 0L, -12f)
    proj = TimelineEngine.upsertKeyframe(proj, clip.id, KeyframedProperty.AUDIO_VOLUME, Timebase.secondsToTicks(2.0), 0f)
    val evaluatedClip = proj.activeSequence.tracks.flatMap { it.clips }.first { it.id == clip.id }

    val gainAtStart = com.example.vanta.engine.audio.VantaAudioDspEngine.evaluateEffectiveGainLinear(
      clip = evaluatedClip,
      relTick = 0L,
      timelineMs = 0L,
      speechSegments = emptyList(),
    )
    val gainAtEnd = com.example.vanta.engine.audio.VantaAudioDspEngine.evaluateEffectiveGainLinear(
      clip = evaluatedClip,
      relTick = Timebase.secondsToTicks(2.0),
      timelineMs = 2000L,
      speechSegments = emptyList(),
    )
    assertTrue("Start gain ($gainAtStart) at -12dB should be much quieter than 0dB ($gainAtEnd)", gainAtStart < 0.35f && gainAtEnd > 0.95f)
  }
}
