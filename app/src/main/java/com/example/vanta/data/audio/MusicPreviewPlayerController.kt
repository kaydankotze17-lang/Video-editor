package com.example.vanta.data.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.vanta.core.model.MusicTrackView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MusicPreviewStatus {
  IDLE,
  LOADING,
  PLAYING,
  PAUSED,
  ERROR,
}

data class MusicPreviewPlayerState(
  val currentTrack: MusicTrackView? = null,
  val status: MusicPreviewStatus = MusicPreviewStatus.IDLE,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val volume: Float = 0.85f,
  val errorMessage: String? = null,
)

/**
 * Dedicated Media3 ExoPlayer controller for streaming and local track preview inside
 * the Music Library & Artist Hub without disturbing the main video timeline player.
 */
class MusicPreviewPlayerController(
  private val context: Context,
  private val scope: CoroutineScope,
  private val onTrackPlaybackStarted: (MusicTrackView) -> Unit = {},
) {

  private var exoPlayer: ExoPlayer? = null
  private var progressJob: Job? = null

  private val _state = MutableStateFlow(MusicPreviewPlayerState())
  val state: StateFlow<MusicPreviewPlayerState> = _state.asStateFlow()

  private val listener = object : Player.Listener {
    override fun onPlaybackStateChanged(playbackState: Int) {
      val player = exoPlayer ?: return
      when (playbackState) {
        Player.STATE_BUFFERING -> {
          _state.update { it.copy(status = MusicPreviewStatus.LOADING, errorMessage = null) }
        }
        Player.STATE_READY -> {
          val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: _state.value.currentTrack?.durationMs
            ?: 0L
          _state.update {
            it.copy(
              status = if (player.isPlaying) MusicPreviewStatus.PLAYING else MusicPreviewStatus.PAUSED,
              durationMs = dur,
              errorMessage = null,
            )
          }
        }
        Player.STATE_ENDED -> {
          player.seekTo(0L)
          player.pause()
          _state.update {
            it.copy(status = MusicPreviewStatus.PAUSED, positionMs = 0L)
          }
        }
        Player.STATE_IDLE -> {
          if (_state.value.status != MusicPreviewStatus.ERROR) {
            _state.update { it.copy(status = MusicPreviewStatus.IDLE) }
          }
        }
      }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
      val currentStatus = _state.value.status
      if (currentStatus == MusicPreviewStatus.ERROR || currentStatus == MusicPreviewStatus.IDLE) return
      _state.update {
        it.copy(status = if (isPlaying) MusicPreviewStatus.PLAYING else MusicPreviewStatus.PAUSED)
      }
      if (isPlaying) startProgressPolling() else stopProgressPolling()
    }

    override fun onPlayerError(error: PlaybackException) {
      stopProgressPolling()
      _state.update {
        it.copy(
          status = MusicPreviewStatus.ERROR,
          errorMessage = error.localizedMessage?.takeIf { m -> m.isNotBlank() }
            ?: "Unable to load audio preview. Check your connection or audio URL.",
        )
      }
    }
  }

  private fun ensurePlayer(): ExoPlayer? {
    if (exoPlayer != null) return exoPlayer
    return runCatching {
      ExoPlayer.Builder(context.applicationContext)
        .build()
        .apply {
          setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(C.USAGE_MEDIA)
              .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
              .build(),
            true,
          )
          volume = _state.value.volume
          addListener(listener)
        }
    }.onSuccess { player ->
      exoPlayer = player
    }.onFailure { err ->
      _state.update {
        it.copy(
          status = MusicPreviewStatus.ERROR,
          errorMessage = err.localizedMessage ?: "Audio preview player unavailable on this device.",
        )
      }
    }.getOrNull()
  }

  fun playTrack(track: MusicTrackView) {
    val cur = _state.value.currentTrack
    if (cur?.trackId == track.trackId &&
      (_state.value.status == MusicPreviewStatus.PLAYING || _state.value.status == MusicPreviewStatus.PAUSED)
    ) {
      togglePlayPause()
      return
    }
    val url = track.audioUrl.trim()
    if (url.isBlank()) {
      _state.update {
        it.copy(
          currentTrack = track,
          status = MusicPreviewStatus.ERROR,
          positionMs = 0L,
          durationMs = track.durationMs,
          errorMessage = "This track does not have a playable audio source URL.",
        )
      }
      return
    }

    _state.update {
      it.copy(
        currentTrack = track,
        status = MusicPreviewStatus.LOADING,
        positionMs = 0L,
        durationMs = track.durationMs,
        errorMessage = null,
      )
    }

    val player = ensurePlayer() ?: return
    runCatching {
      player.setMediaItem(MediaItem.fromUri(Uri.parse(url)))
      player.prepare()
      player.playWhenReady = true
      onTrackPlaybackStarted(track)
    }.onFailure { err ->
      _state.update {
        it.copy(
          status = MusicPreviewStatus.ERROR,
          errorMessage = err.localizedMessage ?: "Could not start preview playback.",
        )
      }
    }
  }

  fun togglePlayPause() {
    val player = exoPlayer ?: run {
      _state.value.currentTrack?.let { playTrack(it) }
      return
    }
    if (player.isPlaying) {
      player.pause()
      _state.update { it.copy(status = MusicPreviewStatus.PAUSED) }
    } else {
      if (player.playbackState == Player.STATE_ENDED) {
        player.seekTo(0L)
      }
      player.play()
    }
  }

  fun seekTo(positionMs: Long) {
    val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(1L))
    exoPlayer?.seekTo(clamped)
    _state.update { it.copy(positionMs = clamped) }
  }

  fun setVolume(volume: Float) {
    val clamped = volume.coerceIn(0f, 1f)
    exoPlayer?.volume = clamped
    _state.update { it.copy(volume = clamped) }
  }

  fun stop() {
    stopProgressPolling()
    exoPlayer?.stop()
    _state.update {
      MusicPreviewPlayerState(volume = it.volume)
    }
  }

  fun release() {
    stopProgressPolling()
    exoPlayer?.removeListener(listener)
    exoPlayer?.release()
    exoPlayer = null
  }

  private fun startProgressPolling() {
    if (progressJob?.isActive == true) return
    progressJob = scope.launch {
      while (isActive) {
        val player = exoPlayer ?: break
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
          ?: _state.value.durationMs
        _state.update { it.copy(positionMs = pos, durationMs = dur) }
        if (!player.isPlaying) break
        delay(200L)
      }
    }
  }

  private fun stopProgressPolling() {
    progressJob?.cancel()
    progressJob = null
  }
}
