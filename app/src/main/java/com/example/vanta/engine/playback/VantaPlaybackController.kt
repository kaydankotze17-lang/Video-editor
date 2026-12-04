package com.example.vanta.engine.playback

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.vanta.core.model.EvaluatedClipState
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.velocity.VelocityEngine
import kotlin.math.abs
import kotlin.math.pow

/**
 * Coordinates Media3 ExoPlayer instances for simultaneous timeline video and audio playback.
 * Runs exclusively on the main thread per Media3 threading requirements.
 */
class VantaPlaybackController(context: Context) {

  val videoPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build().apply {
    repeatMode = Player.REPEAT_MODE_OFF
  }

  val audioPlayer: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build().apply {
    repeatMode = Player.REPEAT_MODE_OFF
  }

  private var loadedVideoUri: String? = null
  private var loadedAudioUri: String? = null

  fun syncState(
    project: VantaProject,
    playheadTicks: Long,
    isPlaying: Boolean,
    forceSeek: Boolean = false,
  ) {
    val visualState = TimelineEngine.evaluateActiveVisualClip(project, playheadTicks)
    val audioStates = TimelineEngine.evaluateActiveAudioClips(project, playheadTicks)

    syncVideoPlayer(visualState, audioStates, isPlaying, forceSeek)
    syncAudioPlayer(visualState, audioStates, isPlaying, forceSeek)
  }

  private fun syncVideoPlayer(
    visualState: EvaluatedClipState?,
    audioStates: List<EvaluatedClipState>,
    isPlaying: Boolean,
    forceSeek: Boolean,
  ) {
    val asset = visualState?.asset
    if (visualState == null || asset == null || asset.type != MediaType.VIDEO) {
      if (videoPlayer.isPlaying) videoPlayer.pause()
      return
    }

    if (loadedVideoUri != asset.uriString) {
      loadedVideoUri = asset.uriString
      videoPlayer.setMediaItem(MediaItem.fromUri(asset.uriString.toUri()))
      videoPlayer.prepare()
    }

    val relNorm = ((visualState.sourcePositionTicks - visualState.clip.sourceInTicks).toFloat() /
      visualState.clip.sourceDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val curveSpeed = VelocityEngine.evaluateSpeedAt(visualState.clip.velocity, relNorm)
    val speed = (visualState.clip.speed * curveSpeed).coerceIn(0.25f, 4.0f)
    val pitch = visualState.audio.pitch.coerceIn(0.5f, 2.0f)
    if (abs(videoPlayer.playbackParameters.speed - speed) > 0.02f ||
      abs(videoPlayer.playbackParameters.pitch - pitch) > 0.02f
    ) {
      videoPlayer.playbackParameters = PlaybackParameters(speed, pitch)
    }

    // If a linked audio clip on an Audio track is managing this asset's audio, mute videoPlayer
    // so track Mute/Solo/Volume on the Audio track controls output without double-audio echo.
    val managedByAudioTrack = visualState.clip.groupId != null &&
      projectHasGroupAudio(visualState.clip.groupId, audioStates)
    val allAudioTracksMuted = audioStates.none { it.clip.groupId == visualState.clip.groupId }
    val shouldMuteVideo = visualState.clip.groupId != null && (managedByAudioTrack || allAudioTracksMuted)

    videoPlayer.volume = if (shouldMuteVideo || visualState.audio.isMuted) {
      0f
    } else {
      dbToLinear(visualState.audio.volumeDb)
    }

    val targetMs = Timebase.ticksToMillis(visualState.sourcePositionTicks)
    val driftMs = abs(videoPlayer.currentPosition - targetMs)
    if (forceSeek || !isPlaying || driftMs > 160L) {
      videoPlayer.seekTo(targetMs)
    }

    if (isPlaying && !videoPlayer.isPlaying) {
      videoPlayer.play()
    } else if (!isPlaying && videoPlayer.isPlaying) {
      videoPlayer.pause()
    }
  }

  private fun syncAudioPlayer(
    visualState: EvaluatedClipState?,
    audioStates: List<EvaluatedClipState>,
    isPlaying: Boolean,
    forceSeek: Boolean,
  ) {
    val activeAudio = audioStates.firstOrNull { it.asset != null }
    val asset = activeAudio?.asset
    if (activeAudio == null || asset == null) {
      if (audioPlayer.isPlaying) audioPlayer.pause()
      return
    }

    // If the active audio clip is the exact linked clip of the currently playing video,
    // and both are at the same source position, audioPlayer plays it cleanly while videoPlayer is muted.
    if (loadedAudioUri != asset.uriString) {
      loadedAudioUri = asset.uriString
      audioPlayer.setMediaItem(MediaItem.fromUri(asset.uriString.toUri()))
      audioPlayer.prepare()
    }

    val speed = activeAudio.clip.speed.coerceIn(0.25f, 4.0f)
    val pitch = activeAudio.audio.pitch.coerceIn(0.5f, 2.0f)
    if (abs(audioPlayer.playbackParameters.speed - speed) > 0.02f ||
      abs(audioPlayer.playbackParameters.pitch - pitch) > 0.02f
    ) {
      audioPlayer.playbackParameters = PlaybackParameters(speed, pitch)
    }

    val fadeGain = computeFadeGain(activeAudio)
    val targetGain = if (activeAudio.audio.isMuted) 0f else dbToLinear(activeAudio.audio.volumeDb) * fadeGain
    audioPlayer.volume = targetGain.coerceIn(0f, 1.5f)

    val targetMs = Timebase.ticksToMillis(activeAudio.sourcePositionTicks)
    val driftMs = abs(audioPlayer.currentPosition - targetMs)
    if (forceSeek || !isPlaying || driftMs > 160L) {
      audioPlayer.seekTo(targetMs)
    }

    if (isPlaying && !audioPlayer.isPlaying) {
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
