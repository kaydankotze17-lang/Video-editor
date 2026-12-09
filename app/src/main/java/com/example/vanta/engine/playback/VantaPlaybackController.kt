package com.example.vanta.engine.playback

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.upstream.DefaultAllocator
import com.example.vanta.core.model.EvaluatedClipState
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.model.VelocityPreset
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.device.DeviceCapabilityDetector
import android.os.SystemClock
import com.example.vanta.engine.timeline.TimelineEngine
import com.example.vanta.engine.velocity.VelocityEngine
import com.example.vanta.engine.video.ReverseVideoCacheEngine
import java.lang.reflect.Proxy
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Coordinates Media3 ExoPlayer instances for smooth hardware-accelerated timeline playback.
 * Initializes players lazily with bounded buffer allocations for 32-bit & low-RAM devices
 * and guards every player operation so codec/HAL failures never crash startup.
 */
@OptIn(UnstableApi::class)
class VantaPlaybackController(context: Context) {

  private val appContext = context.applicationContext
  private val constrainedMemory: Boolean by lazy { DeviceCapabilityDetector.is32BitOrLowRam(appContext) }

  private var videoPlayerInstance: ExoPlayer? = null
  private var audioPlayerInstance: ExoPlayer? = null
  private var videoInitAttempted = false
  private var audioInitAttempted = false

  private val fallbackPlayer: Player by lazy { createNoOpFallbackPlayer() }

  private fun buildSmoothLoadControl(isAudioOnly: Boolean): DefaultLoadControl {
    val segmentBytes = if (constrainedMemory) 32 * 1024 else C.DEFAULT_BUFFER_SEGMENT_SIZE
    val targetBytes = when {
      isAudioOnly && constrainedMemory -> 2 * 1024 * 1024
      isAudioOnly -> 4 * 1024 * 1024
      constrainedMemory -> 8 * 1024 * 1024
      else -> 24 * 1024 * 1024
    }
    val minBufferMs = if (constrainedMemory) 500 else 750
    val maxBufferMs = if (constrainedMemory) 1800 else 3000
    return DefaultLoadControl.Builder()
      .setAllocator(DefaultAllocator(true, segmentBytes))
      .setBufferDurationsMs(
        /* minBufferMs = */ minBufferMs,
        /* maxBufferMs = */ maxBufferMs,
        /* bufferForPlaybackMs = */ 80,
        /* bufferForPlaybackAfterRebufferMs = */ 200,
      )
      .setTargetBufferBytes(targetBytes)
      .setBackBuffer(if (constrainedMemory) 200 else 400, false)
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()
  }

  private fun createExoPlayerSafe(isAudioOnly: Boolean): ExoPlayer? {
    return runCatching {
      ExoPlayer.Builder(
        appContext,
        DefaultRenderersFactory(appContext).setEnableDecoderFallback(true),
      )
        .setLoadControl(buildSmoothLoadControl(isAudioOnly))
        .setUsePlatformDiagnostics(false)
        .build()
        .apply {
          repeatMode = Player.REPEAT_MODE_OFF
          if (!isAudioOnly) {
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
          }
          addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
              Log.w("VantaPlayback", "Media3 playback error recovered safely: ${error.errorCodeName}", error)
            }
          })
        }
    }.onFailure { t ->
      Log.e("VantaPlayback", "ExoPlayer init failed; using safe fallback", t)
    }.getOrNull()
  }

  private fun ensureVideoPlayer(): ExoPlayer? {
    if (!videoInitAttempted) {
      videoInitAttempted = true
      videoPlayerInstance = createExoPlayerSafe(isAudioOnly = false)
    }
    return videoPlayerInstance
  }

  private fun ensureAudioPlayer(): ExoPlayer? {
    if (!audioInitAttempted) {
      audioInitAttempted = true
      audioPlayerInstance = createExoPlayerSafe(isAudioOnly = true)
    }
    return audioPlayerInstance
  }

  val videoPlayer: Player
    get() = ensureVideoPlayer() ?: fallbackPlayer

  private var loadedVideoUri: String? = null
  private var loadedAudioUri: String? = null
  private var activeVideoClipId: String? = null
  private var activeAudioClipId: String? = null
  private var lastVideoSpeed: Float = 1f
  private var lastVideoPitch: Float = 1f
  private var lastAudioSpeed: Float = 1f
  private var lastAudioPitch: Float = 1f
  private var lastUseClosestSync: Boolean? = null
  private var lastBackwardsSeekWallMs: Long = 0L

  fun syncState(
    project: VantaProject,
    playheadTicks: Long,
    isPlaying: Boolean,
    forceSeek: Boolean = false,
    useExactSeek: Boolean = false,
  ) {
    runCatching {
      val visualStack = TimelineEngine.evaluateActiveVisualStack(project, playheadTicks)
      val visualState = visualStack.lastOrNull { it.asset?.type == MediaType.VIDEO } ?: visualStack.lastOrNull()
      val audioStates = TimelineEngine.evaluateActiveAudioClips(project, playheadTicks)
      if (visualState == null && audioStates.isEmpty() && videoPlayerInstance == null && audioPlayerInstance == null) {
        return
      }

      val wantClosest = !useExactSeek
      if (lastUseClosestSync != wantClosest) {
        lastUseClosestSync = wantClosest
        val params = if (wantClosest) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT
        videoPlayerInstance?.setSeekParameters(params)
        audioPlayerInstance?.setSeekParameters(params)
      }

      val speechSegments = project.activeSequence.tracks
        .flatMap { it.clips }
        .flatMap { it.audioPro.speechSegments }

      syncVideoPlayer(visualState, audioStates, isPlaying, forceSeek)
      syncAudioPlayer(audioStates, speechSegments, playheadTicks, isPlaying, forceSeek)
    }.onFailure { t ->
      Log.w("VantaPlayback", "syncState recovered from error", t)
    }
  }

  /**
   * Returns the hardware clock timeline tick using zero-allocation clip lookup when playing
   * a linear-speed video or audio clip, or null when wall-clock handles progression (images,
   * gaps, velocity curves, reverse, or freeze frames).
   */
  fun readMasterTimelineTicks(project: VantaProject, currentPlayheadTicks: Long): Long? {
    return runCatching {
      val activeVisual = TimelineEngine.findActiveVideoLayer(project, currentPlayheadTicks)
      if (activeVisual != null) {
        val clip = activeVisual.second
        val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
        if (asset?.type == MediaType.VIDEO) {
          if (activeVideoClipId != clip.id) return@runCatching currentPlayheadTicks
          val hasReversedProxy = clip.velocity.isReversed && ReverseVideoCacheEngine.hasValidProxy(clip)
          val isSimpleReverse = hasReversedProxy &&
            (clip.velocity.preset == VelocityPreset.NORMAL || clip.velocity.preset == VelocityPreset.REVERSE_FLOW) &&
            !clip.velocity.isTimeFreeze &&
            clip.velocity.points.size <= 2
          if (!isSimpleReverse && (
              clip.velocity.preset != VelocityPreset.NORMAL ||
                clip.velocity.isReversed ||
                clip.velocity.isTimeFreeze ||
                clip.velocity.points.size > 2
              )
          ) {
            return@runCatching null
          }
          val vp = videoPlayerInstance ?: return@runCatching currentPlayheadTicks
          return@runCatching when (vp.playbackState) {
            Player.STATE_BUFFERING, Player.STATE_IDLE -> currentPlayheadTicks
            Player.STATE_ENDED -> clip.timelineEndTicks + 1L
            Player.STATE_READY -> {
              if (!vp.isPlaying) return@runCatching currentPlayheadTicks
              val posMs = vp.currentPosition.coerceAtLeast(0L)
              val proxyTicks = Timebase.millisToTicks(posMs)
              val speed = clip.speed.coerceIn(0.1f, 8.0f)
              val relSrc = if (isSimpleReverse) {
                proxyTicks.coerceAtLeast(0L)
              } else {
                (proxyTicks - clip.sourceInTicks).coerceAtLeast(0L)
              }
              val computed = clip.timelineStartTicks + (relSrc.toDouble() / speed.toDouble()).roundToLong()
              if ((!isSimpleReverse && proxyTicks >= clip.sourceOutTicks) ||
                (isSimpleReverse && relSrc >= clip.sourceDurationTicks)
              ) {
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
          if (activeAudioClipId != clip.id) return@runCatching currentPlayheadTicks
          val ap = audioPlayerInstance ?: return@runCatching currentPlayheadTicks
          if (clip.audioPro.isAudioReversed) {
            // Reversed WAV plays from 0..duration matching timeline ticks directly
            return@runCatching when (ap.playbackState) {
              Player.STATE_READY -> {
                if (!ap.isPlaying) currentPlayheadTicks
                else (clip.timelineStartTicks + Timebase.millisToTicks(ap.currentPosition.coerceAtLeast(0L)))
                  .coerceIn(clip.timelineStartTicks, clip.timelineEndTicks)
              }
              Player.STATE_ENDED -> clip.timelineEndTicks + 1L
              else -> currentPlayheadTicks
            }
          }
          return@runCatching when (ap.playbackState) {
            Player.STATE_BUFFERING, Player.STATE_IDLE -> currentPlayheadTicks
            Player.STATE_ENDED -> clip.timelineEndTicks + 1L
            Player.STATE_READY -> {
              if (!ap.isPlaying) return@runCatching currentPlayheadTicks
              val posMs = ap.currentPosition.coerceAtLeast(0L)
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

      null
    }.getOrNull()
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
      videoPlayerInstance?.let { if (it.isPlaying) it.pause() }
      return
    }
    val vp = ensureVideoPlayer() ?: return

    val clipChanged = activeVideoClipId != visualState.clip.id
    activeVideoClipId = visualState.clip.id

    val hasReversedProxy = visualState.clip.velocity.isReversed && ReverseVideoCacheEngine.hasValidProxy(visualState.clip)
    val effectiveVideoUri = if (hasReversedProxy) visualState.clip.reversedVideoProxyUri!! else asset.uriString
    if (loadedVideoUri != effectiveVideoUri) {
      loadedVideoUri = effectiveVideoUri
      vp.setMediaItem(MediaItem.fromUri(effectiveVideoUri.toUri()))
      vp.prepare()
    }

    val isFrameSteppedMode = visualState.clip.velocity.isTimeFreeze ||
      (visualState.clip.velocity.isReversed && !hasReversedProxy)
    val relNorm = ((visualState.sourcePositionTicks - visualState.clip.sourceInTicks).toFloat() /
      visualState.clip.sourceDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val curveSpeed = VelocityEngine.evaluateSpeedAt(visualState.clip.velocity, relNorm)
    val speed = (visualState.clip.speed * curveSpeed).coerceIn(0.25f, 4.0f)
    val pitch = visualState.audio.pitch.coerceIn(0.5f, 2.0f)
    if (!isFrameSteppedMode && (abs(lastVideoSpeed - speed) > 0.04f || abs(lastVideoPitch - pitch) > 0.04f)) {
      lastVideoSpeed = speed
      lastVideoPitch = pitch
      vp.playbackParameters = PlaybackParameters(speed, pitch)
    }

    val managedByAudioTrack = visualState.clip.groupId != null &&
      projectHasGroupAudio(visualState.clip.groupId, audioStates)
    val allAudioTracksMuted = audioStates.none { it.clip.groupId == visualState.clip.groupId }
    val shouldMuteVideo = visualState.clip.groupId != null && (managedByAudioTrack || allAudioTracksMuted)

    val targetVolume = if (shouldMuteVideo || visualState.audio.isMuted || isFrameSteppedMode || hasReversedProxy) {
      0f
    } else {
      dbToLinear(visualState.audio.volumeDb)
    }
    if (abs(vp.volume - targetVolume) > 0.015f) {
      vp.volume = targetVolume
    }

    val targetMs = if (hasReversedProxy) {
      val revTicks = (visualState.clip.sourceOutTicks - visualState.sourcePositionTicks)
        .coerceIn(0L, visualState.clip.sourceDurationTicks)
      Timebase.ticksToMillis(revTicks)
    } else {
      Timebase.ticksToMillis(visualState.sourcePositionTicks)
    }
    val curPosMs = vp.currentPosition
    val nowWallMs = SystemClock.elapsedRealtime()
    val shouldSeek = when {
      forceSeek || clipChanged -> true
      !isPlaying -> abs(curPosMs - targetMs) > 35L
      isFrameSteppedMode -> {
        abs(curPosMs - targetMs) >= 180L && (nowWallMs - lastBackwardsSeekWallMs) >= 220L
      }
      hasReversedProxy && visualState.clip.velocity.points.size > 2 -> abs(curPosMs - targetMs) >= 90L
      else -> false
    }
    if (shouldSeek) {
      if (isFrameSteppedMode) {
        lastBackwardsSeekWallMs = nowWallMs
      }
      vp.seekTo(targetMs)
    }

    val shouldPlayForward = isPlaying && !isFrameSteppedMode
    if (shouldPlayForward && !vp.isPlaying && vp.playbackState != Player.STATE_ENDED) {
      vp.play()
    } else if (!shouldPlayForward && vp.isPlaying) {
      vp.pause()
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
      audioPlayerInstance?.let { if (it.isPlaying) it.pause() }
      return
    }
    val ap = ensureAudioPlayer() ?: return

    val clipChanged = activeAudioClipId != activeAudio.clip.id
    activeAudioClipId = activeAudio.clip.id

    val useReversed = activeAudio.clip.audioPro.isAudioReversed &&
      !activeAudio.clip.audioPro.reversedAudioUri.isNullOrBlank()
    val effectiveUri = if (useReversed) activeAudio.clip.audioPro.reversedAudioUri!! else asset.uriString

    if (loadedAudioUri != effectiveUri) {
      loadedAudioUri = effectiveUri
      ap.setMediaItem(MediaItem.fromUri(effectiveUri.toUri()))
      ap.prepare()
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
      ap.playbackParameters = PlaybackParameters(speed, pitch)
    }

    val timelineMs = Timebase.ticksToMillis(playheadTicks)
    val targetGain = com.example.vanta.engine.audio.VantaAudioDspEngine.evaluateEffectiveGainLinear(
      clip = activeAudio.clip,
      relTick = relTick,
      timelineMs = timelineMs,
      speechSegments = speechSegments,
    ).coerceIn(0f, 1.5f)
    if (abs(ap.volume - targetGain) > 0.015f) {
      ap.volume = targetGain
    }

    val targetMs = if (useReversed) {
      Timebase.ticksToMillis(relTick)
    } else {
      Timebase.ticksToMillis(activeAudio.sourcePositionTicks)
    }
    val shouldSeek = forceSeek || clipChanged || (!isPlaying && abs(ap.currentPosition - targetMs) > 35L)
    if (shouldSeek) {
      ap.seekTo(targetMs)
    }

    if (isPlaying && !ap.isPlaying && ap.playbackState != Player.STATE_ENDED) {
      ap.play()
    } else if (!isPlaying && ap.isPlaying) {
      ap.pause()
    }
  }

  fun pauseAll() {
    runCatching { videoPlayerInstance?.let { if (it.isPlaying) it.pause() } }
    runCatching { audioPlayerInstance?.let { if (it.isPlaying) it.pause() } }
  }

  fun release() {
    runCatching { videoPlayerInstance?.release() }
    runCatching { audioPlayerInstance?.release() }
    videoPlayerInstance = null
    audioPlayerInstance = null
  }

  private fun projectHasGroupAudio(groupId: String?, audioStates: List<EvaluatedClipState>): Boolean {
    if (groupId == null) return false
    return audioStates.any { it.clip.groupId == groupId }
  }

  private fun dbToLinear(db: Float): Float {
    if (db <= -36f) return 0f
    return 10f.pow(db / 20f).coerceIn(0f, 1.5f)
  }

  private fun createNoOpFallbackPlayer(): Player {
    return Proxy.newProxyInstance(
      Player::class.java.classLoader,
      arrayOf(Player::class.java),
    ) { _, method, _ ->
      when (method.name) {
        "getPlaybackState" -> Player.STATE_IDLE
        "getCurrentTimeline" -> Timeline.EMPTY
        "getVideoSize" -> VideoSize.UNKNOWN
        "getPlaybackParameters" -> PlaybackParameters.DEFAULT
        "getAvailableCommands" -> Player.Commands.EMPTY
        "getApplicationLooper" -> android.os.Looper.getMainLooper()
        else -> when (method.returnType) {
          java.lang.Boolean.TYPE -> false
          java.lang.Integer.TYPE -> 0
          java.lang.Long.TYPE -> 0L
          java.lang.Float.TYPE -> 0f
          java.lang.Double.TYPE -> 0.0
          else -> null
        }
      }
    } as Player
  }
}
