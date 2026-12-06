package com.example.vanta.engine.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.example.vanta.core.model.EvaluatedClipState
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.velocity.VelocityEngine
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Coordinates Media3 ExoPlayer instances for smooth hardware-accelerated timeline playback.
 * Uses ExoPlayer's hardware clock as master during linear playback, low-latency buffering,
 * and adaptive SeekParameters so scrubbing feels instant while playback remains uninterrupted.
 */
@OptIn(UnstableApi::class)
class VantaPlaybackController(context: Context) {

  private val appContext = context.applicationContext

  private fun buildSmoothLoadControl(): DefaultLoadControl = DefaultLoadControl.Builder()
    .setBufferDurationsMs(
      /* minBufferMs = */ 750,
      /* maxBufferMs = */ 3000,
      /* bufferForPlaybackMs = */ 80,
      /* bufferForPlaybackAfterRebufferMs = */ 200,
    )
    .setBackBuffer(400, false)
    .setPrioritizeTimeOverSizeThresholds(true)
    .build()

  val videoPlayer: ExoPlayer = ExoPlayer.Builder(
    appContext,
    DefaultRenderersFactory(appContext).setEnableDecoderFallback(true),
  )
    .setLoadControl(buildSmoothLoadControl())
    .build()
    .apply {
      repeatMode = Player.REPEAT_MODE_OFF
      videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
    }

  val audioPlayer: ExoPlayer = ExoPlayer.Builder(
    appContext,
    DefaultRenderersFactory(appContext).setEnableDecoderFallback(true),
  )
    .setLoadControl(buildSmoothLoadControl())
    .build()
    .apply {
      repeatMode = Player.REPEAT_MODE_OFF
    }

  private var loadedVideoUri: String? = null
  private var loadedAudioUri: String? = null
  private var activeVideoClipId: String? = null
  private var activeAudioClipId: String? = null
  private var lastVideoSpeed: Float = 1f
  private var lastVideoPitch: Float = 1f
  private var lastAudioSpeed: Float = 1f
  private var lastAudioPitch: Float = 1f
  private var lastUseClosestSync: Boolean? = null

  fun syncState(
    project: VantaProject,
    playheadTicks: Long,
    isPlaying: Boolean,
    forceSeek: Boolean = false,
    useExactSeek: Boolean = false,
  ) {
    val wantClosest = !useExactSeek
    if (lastUseClosestSync != wantClosest) {
      lastUseClosestSync = wantClosest
      val params = if (wantClosest) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT
      videoPlayer.setSeekParameters(params)
      audioPlayer.setSeekParameters(params)
    }

    val visualState = TimelineEngine.evaluateActiveVisualClip(project, playheadTicks)
    val audioStates = TimelineEngine.evaluateActiveAudioClips(project, playheadTicks)
    val speechSegments = project.activeSequence.tracks
      .flatMap { it.clips }
      .flatMap { it.audioPro.speechSegments }

    syncVideoPlayer(visualState, audioStates, isPlaying, forceSeek)
    syncAudioPlayer(audioStates, speechSegments, playheadTicks, isPlaying, forceSeek)
  }

  /**
   * Returns the hardware clock timeline tick using zero-allocation clip lookup when playing
   * a linear-speed video or audio clip, or null when wall-clock handles progression (images,
   * gaps, velocity curves, reverse, or freeze frames).
   */
  fun readMasterTimelineTicks(project: VantaProject, currentPlayheadTicks: Long): Long? {
    val activeVisual = TimelineEngine.findActiveVisualClip(project, currentPlayheadTicks)
    if (activeVisual != null) {
      val clip = activeVisual.second
      val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
      if (asset?.type == MediaType.VIDEO) {
        if (activeVideoClipId != clip.id) return currentPlayheadTicks
        if (clip.velocity.preset != VelocityPreset.NORMAL ||
          clip.velocity.isReversed ||
          clip.velocity.isTimeFreeze ||
          clip.velocity.points.size > 2
        ) {
          return null
        }
        return when (videoPlayer.playbackState) {
          Player.STATE_BUFFERING, Player.STATE_IDLE -> currentPlayheadTicks
          Player.STATE_ENDED -> clip.timelineEndTicks + 1L
          Player.STATE_READY -> {
            if (!videoPlayer.isPlaying) return currentPlayheadTicks
            val posMs = videoPlayer.currentPosition.coerceAtLeast(0L)
            val srcTicks = Timebase.millisToTicks(posMs)
            val speed = clip.speed.coerceIn(0.1f, 8.0f)
            val relSrc = (srcTicks - clip.sourceInTicks).coerceAtLeast(0L)
            val computed = clip.timelineStartTicks + (relSrc.toDouble() / speed.toDouble()).roundToLong()
            if (srcTicks >= clip.sourceOutTicks) {
              clip.timelineEndTicks + 1L
            } else {
              computed.coerceIn(clip.timelineStartTicks, clip.timelineEndTicks)
            }
          }
          else -> currentPlayheadTicks
        }
      }
    }

    val activeAudio = TimelineEngine.findActiveAudioClip(project, currentPlayheadTicks)
    if (activeAudio != null) {
      val clip = activeAudio.second
      val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
      if (asset != null) {
        if (activeAudioClipId != clip.id) return currentPlayheadTicks
        if (clip.audioPro.isAudioReversed) {
          // Reversed WAV plays from 0..duration matching timeline ticks directly
          return when (audioPlayer.playbackState) {
            Player.STATE_READY -> {
              if (!audioPlayer.isPlaying) currentPlayheadTicks
              else (clip.timelineStartTicks + Timebase.millisToTicks(audioPlayer.currentPosition.coerceAtLeast(0L)))
                .coerceIn(clip.timelineStartTicks, clip.timelineEndTicks)
            }
            Player.STATE_ENDED -> clip.timelineEndTicks + 1L
            else -> currentPlayheadTicks
          }
        }
        return when (audioPlayer.playbackState) {
          Player.STATE_BUFFERING, Player.STATE_IDLE -> currentPlayheadTicks
          Player.STATE_ENDED -> clip.timelineEndTicks + 1L
          Player.STATE_READY -> {
            if (!audioPlayer.isPlaying) return currentPlayheadTicks
            val posMs = audioPlayer.currentPosition.coerceAtLeast(0L)
            val srcTicks = Timebase.millisToTicks(posMs)
            val speed = clip.speed.coerceIn(0.1f, 8.0f)
            val relSrc = (srcTicks - clip.sourceInTicks).coerceAtLeast(0L)
            val computed = clip.timelineStartTicks + (relSrc.toDouble() / speed.toDouble()).roundToLong()
            if (srcTicks >= clip.sourceOutTicks) {
              clip.timelineEndTicks + 1L
            } else {
              computed.coerceIn(clip.timelineStartTicks, clip.timelineEndTicks)
            }
          }
          else -> currentPlayheadTicks
        }
      }
    }

    return null
  }

  private fun syncVideoPlayer(
    visualState: EvaluatedClipState?,
    audioStates: List<EvaluatedClipState>,
    isPlaying: Boolean,
    forceSeek: Boolean,
  ) {
    val asset = visualState?.asset
    if (visualState == null || asset == null || asset.type != MediaType.VIDEO) {
      activeVideoClipId = null
      if (videoPlayer.isPlaying) videoPlayer.pause()
      return
    }

    val clipChanged = activeVideoClipId != visualState.clip.id
    activeVideoClipId = visualState.clip.id

    if (loadedVideoUri != asset.uriString) {
      loadedVideoUri = asset.uriString
      videoPlayer.setMediaItem(MediaItem.fromUri(asset.uriString.toUri()))
      videoPlayer.prepare()
    }

    val isFrameSteppedMode = visualState.clip.velocity.isReversed || visualState.clip.velocity.isTimeFreeze
    val relNorm = ((visualState.sourcePositionTicks - visualState.clip.sourceInTicks).toFloat() /
      visualState.clip.sourceDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val curveSpeed = VelocityEngine.evaluateSpeedAt(visualState.clip.velocity, relNorm)
    val speed = (visualState.clip.speed * curveSpeed).coerceIn(0.25f, 4.0f)
    val pitch = visualState.audio.pitch.coerceIn(0.5f, 2.0f)
    if (!isFrameSteppedMode && (abs(lastVideoSpeed - speed) > 0.04f || abs(lastVideoPitch - pitch) > 0.04f)) {
      lastVideoSpeed = speed
      lastVideoPitch = pitch
      videoPlayer.playbackParameters = PlaybackParameters(speed, pitch)
    }

    val managedByAudioTrack = visualState.clip.groupId != null &&
      projectHasGroupAudio(visualState.clip.groupId, audioStates)
    val allAudioTracksMuted = audioStates.none { it.clip.groupId == visualState.clip.groupId }
    val shouldMuteVideo = visualState.clip.groupId != null && (managedByAudioTrack || allAudioTracksMuted)

    val targetVolume = if (shouldMuteVideo || visualState.audio.isMuted || isFrameSteppedMode) {
      0f
    } else {
      dbToLinear(visualState.audio.volumeDb)
    }
    if (abs(videoPlayer.volume - targetVolume) > 0.015f) {
      videoPlayer.volume = targetVolume
    }

    val targetMs = Timebase.ticksToMillis(visualState.sourcePositionTicks)
    val curPosMs = videoPlayer.currentPosition
    val shouldSeek = when {
      forceSeek || clipChanged -> true
      !isPlaying -> abs(curPosMs - targetMs) > 35L
      isFrameSteppedMode -> abs(curPosMs - targetMs) >= 42L
      else -> false
    }
    if (shouldSeek) {
      videoPlayer.seekTo(targetMs)
    }

    val shouldPlayForward = isPlaying && !isFrameSteppedMode
    if (shouldPlayForward && !videoPlayer.isPlaying && videoPlayer.playbackState != Player.STATE_ENDED) {
      videoPlayer.play()
    } else if (!shouldPlayForward && videoPlayer.isPlaying) {
      videoPlayer.pause()
    }
  }

  private fun syncAudioPlayer(
    audioStates: List<EvaluatedClipState>,
    speechSegments: List<com.example.vanta.core.model.AudioTimeRange>,
    playheadTicks: Long,
    isPlaying: Boolean,
    forceSeek: Boolean,
  ) {
    val activeAudio = audioStates.firstOrNull { it.asset != null }
    val asset = activeAudio?.asset
    if (activeAudio == null || asset == null) {
      activeAudioClipId = null
      if (audioPlayer.isPlaying) audioPlayer.pause()
      return
    }

    val clipChanged = activeAudioClipId != activeAudio.clip.id
    activeAudioClipId = activeAudio.clip.id

    val useReversed = activeAudio.clip.audioPro.isAudioReversed &&
      !activeAudio.clip.audioPro.reversedAudioUri.isNullOrBlank()
    val effectiveUri = if (useReversed) activeAudio.clip.audioPro.reversedAudioUri!! else asset.uriString

    if (loadedAudioUri != effectiveUri) {
      loadedAudioUri = effectiveUri
      audioPlayer.setMediaItem(MediaItem.fromUri(effectiveUri.toUri()))
      audioPlayer.prepare()
    }

    val relTick = (playheadTicks - activeAudio.clip.timelineStartTicks)
      .coerceIn(0L, activeAudio.clip.timelineDurationTicks)
    val speed = activeAudio.clip.speed.coerceIn(0.25f, 4.0f)
    val pitch = com.example.vanta.engine.audio.VantaAudioDspEngine.evaluateScalarKeyframes(
      activeAudio.clip.audioPro.pitchKeyframes,
      relTick,
      activeAudio.audio.pitch,
    ).coerceIn(0.5f, 2.0f)

    if (abs(lastAudioSpeed - speed) > 0.04f || abs(lastAudioPitch - pitch) > 0.03f) {
      lastAudioSpeed = speed
      lastAudioPitch = pitch
      audioPlayer.playbackParameters = PlaybackParameters(speed, pitch)
    }

    val timelineMs = Timebase.ticksToMillis(playheadTicks)
    val targetGain = com.example.vanta.engine.audio.VantaAudioDspEngine.evaluateEffectiveGainLinear(
      clip = activeAudio.clip,
      relTick = relTick,
      timelineMs = timelineMs,
      speechSegments = speechSegments,
    ).coerceIn(0f, 1.5f)
    if (abs(audioPlayer.volume - targetGain) > 0.015f) {
      audioPlayer.volume = targetGain
    }

    val targetMs = if (useReversed) {
      Timebase.ticksToMillis(relTick)
    } else {
      Timebase.ticksToMillis(activeAudio.sourcePositionTicks)
    }
    val shouldSeek = forceSeek || clipChanged || (!isPlaying && abs(audioPlayer.currentPosition - targetMs) > 35L)
    if (shouldSeek) {
      audioPlayer.seekTo(targetMs)
    }

    if (isPlaying && !audioPlayer.isPlaying && audioPlayer.playbackState != Player.STATE_ENDED) {
      audioPlayer.play()
    } else if (!isPlaying && audioPlayer.isPlaying) {
      audioPlayer.pause()
    }
  }

  fun pauseAll() {
    if (videoPlayer.isPlaying) videoPlayer.pause()
    if (audioPlayer.isPlaying) audioPlayer.pause()
  }

  fun release() {
    videoPlayer.release()
    audioPlayer.release()
  }

  private fun projectHasGroupAudio(groupId: String?, audioStates: List<EvaluatedClipState>): Boolean {
    if (groupId == null) return false
    return audioStates.any { it.clip.groupId == groupId }
  }

  private fun dbToLinear(db: Float): Float {
    if (db <= -36f) return 0f
    return 10f.pow(db / 20f).coerceIn(0f, 1.5f)
  }

  private fun computeFadeGain(state: EvaluatedClipState): Float {
    val clip = state.clip
    val relTick = (state.sourcePositionTicks - clip.sourceInTicks).coerceAtLeast(0L)
    val totalSource = clip.sourceDurationTicks.coerceAtLeast(1L)
    var gain = 1f
    if (clip.audio.fadeInTicks > 0L && relTick < clip.audio.fadeInTicks) {
      gain *= (relTick.toFloat() / clip.audio.fadeInTicks.toFloat()).coerceIn(0f, 1f)
    }
    if (clip.audio.fadeOutTicks > 0L && (totalSource - relTick) < clip.audio.fadeOutTicks) {
      gain *= ((totalSource - relTick).toFloat() / clip.audio.fadeOutTicks.toFloat()).coerceIn(0f, 1f)
    }
    return gain
  }
}
