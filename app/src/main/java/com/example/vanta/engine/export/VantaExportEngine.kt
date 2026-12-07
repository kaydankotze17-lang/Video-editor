package com.example.vanta.engine.export

import android.content.Context
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.vanta.core.model.ExportCodec
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.gl.VantaMedia3EffectPipeline
import com.example.vanta.engine.velocity.VelocityEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class ExportUiProgress(
  val isExporting: Boolean = false,
  val progressPercent: Int = 0,
  val lastOutputPath: String? = null,
  val errorMessage: String? = null,
)

/**
 * Hardware-accelerated Media3 Transformer export engine.
 * Compiles timeline tracks, non-destructive trims, speed ramps, camera transforms,
 * color adjustments, and audio tracks into MP4 output.
 */
@OptIn(UnstableApi::class)
class VantaExportEngine(private val context: Context) {

  private val exportDir = File(context.filesDir, "vanta_exports").apply { mkdirs() }
  private var activeTransformer: Transformer? = null
  private var progressJob: Job? = null

  fun startExport(
    project: VantaProject,
    config: ExportConfig,
    scope: CoroutineScope,
    onProgress: (ExportUiProgress) -> Unit,
  ) {
    val seq = project.activeSequence
    val activeSpeechSegments = seq.tracks
      .flatMap { it.clips }
      .flatMap { it.audioPro.speechSegments }

    val rawVisualClips = com.example.vanta.engine.timeline.VantaCompoundFreezeReverseEngine
      .flattenSequenceClips(project, seq, TrackType.VIDEO)
    val adjustmentClips = rawVisualClips.filter {
      it.clipRole == com.example.vanta.core.model.ClipRole.ADJUSTMENT_LAYER
    }
    val primaryVideoClips = rawVisualClips.filter {
      it.clipRole != com.example.vanta.core.model.ClipRole.ADJUSTMENT_LAYER
    }

    if (primaryVideoClips.isEmpty()) {
      onProgress(ExportUiProgress(errorMessage = "Add at least one video or image clip before exporting."))
      return
    }

    val videoItems = primaryVideoClips.mapNotNull { rawClip ->
      val overlappingAdj = adjustmentClips.firstOrNull {
        rawClip.timelineStartTicks < it.timelineEndTicks && rawClip.timelineEndTicks > it.timelineStartTicks
      }
      val clip = if (overlappingAdj != null) {
        rawClip.copy(
          color = overlappingAdj.color,
          effects = rawClip.effects + overlappingAdj.effects,
        )
      } else {
        rawClip
      }
      val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return@mapNotNull null
      val startMs = Timebase.ticksToMillis(clip.sourceInTicks)
      val endMs = Timebase.ticksToMillis(clip.sourceOutTicks).coerceAtLeast(startMs + 100L)

      val mediaItemBuilder = MediaItem.Builder().setUri(asset.uriString.toUri())
      if (asset.type == MediaType.IMAGE || clip.isFreezeFrame) {
        mediaItemBuilder.setImageDurationMs(Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L))
      } else {
        mediaItemBuilder.setClippingConfiguration(
          MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build(),
        )
      }

      val clipEffects = VantaMedia3EffectPipeline.buildEffectsForClip(clip).toMutableList()
      clipEffects += Presentation.createForWidthAndHeight(
        config.width,
        config.height,
        Presentation.LAYOUT_SCALE_TO_FIT,
      )
      val avgSpeed = VelocityEngine.averageSpeed(clip.velocity) * clip.speed
      if (kotlin.math.abs(avgSpeed - 1.0f) > 0.02f) {
        clipEffects += SpeedChangeEffect(avgSpeed.coerceIn(0.25f, 4.0f))
      }

      val audioProcessors = if (!clip.audio.isMuted && !clip.isFreezeFrame && asset.type == MediaType.VIDEO) {
        listOf<AudioProcessor>(
          com.example.vanta.engine.audio.VantaExportAudioProcessor(clip, activeSpeechSegments),
        )
      } else {
        emptyList()
      }
      EditedMediaItem.Builder(mediaItemBuilder.build())
        .setEffects(Effects(audioProcessors, clipEffects))
        .setFrameRate(config.fps)
        .build()
    }

    if (videoItems.isEmpty()) {
      onProgress(ExportUiProgress(errorMessage = "No valid media items found for export."))
      return
    }

    val sequences = mutableListOf<EditedMediaItemSequence>()
    sequences += EditedMediaItemSequence.withAudioAndVideoFrom(videoItems)

    val audioClips = com.example.vanta.engine.timeline.VantaCompoundFreezeReverseEngine
      .flattenSequenceClips(project, seq, TrackType.AUDIO)
      .filter { it.groupId == null || it.audioPro.isAudioReversed }

    val audioItems = audioClips.mapNotNull { clip ->
      val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return@mapNotNull null
      val useReversedWav = clip.audioPro.isAudioReversed && !clip.audioPro.reversedAudioUri.isNullOrBlank()
      val effectiveUri = if (useReversedWav) clip.audioPro.reversedAudioUri!! else asset.uriString
      val startMs = if (useReversedWav) 0L else Timebase.ticksToMillis(clip.sourceInTicks)
      val endMs = if (useReversedWav) {
        Timebase.ticksToMillis(clip.timelineDurationTicks).coerceAtLeast(100L)
      } else {
        Timebase.ticksToMillis(clip.sourceOutTicks).coerceAtLeast(startMs + 100L)
      }
      val item = MediaItem.Builder()
        .setUri(effectiveUri.toUri())
        .setClippingConfiguration(
          MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs)
            .setEndPositionMs(endMs)
            .build(),
        )
        .build()
      val processors = listOf<AudioProcessor>(
        com.example.vanta.engine.audio.VantaExportAudioProcessor(clip, activeSpeechSegments),
      )
      EditedMediaItem.Builder(item)
        .setRemoveVideo(true)
        .setEffects(Effects(processors, emptyList()))
        .build()
    }
    if (audioItems.isNotEmpty()) {
      sequences += EditedMediaItemSequence.withAudioFrom(audioItems)
    }

    val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "nerd_motion_edit" }
    val outFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.mp4")
    val videoMime = if (config.codec == ExportCodec.H265) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264

    val compositionBuilder = Composition.Builder(sequences)
    if (!config.hdrEnabled) {
      compositionBuilder.setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
    }

    val transformer = Transformer.Builder(context)
      .setVideoMimeType(videoMime)
      .addListener(object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
          progressJob?.cancel()
          activeTransformer = null
          onProgress(
            ExportUiProgress(
              isExporting = false,
              progressPercent = 100,
              lastOutputPath = outFile.absolutePath,
            ),
          )
        }

        override fun onError(
          composition: Composition,
          exportResult: ExportResult,
          exportException: ExportException,
        ) {
          progressJob?.cancel()
          activeTransformer = null
          onProgress(
            ExportUiProgress(
              isExporting = false,
              progressPercent = 0,
              errorMessage = exportException.localizedMessage ?: "Export failed",
            ),
          )
        }
      })
      .build()

    activeTransformer = transformer
    onProgress(ExportUiProgress(isExporting = true, progressPercent = 0))
    transformer.start(compositionBuilder.build(), outFile.absolutePath)

    progressJob?.cancel()
    progressJob = scope.launch {
      val holder = ProgressHolder()
      while (isActive && activeTransformer != null) {
        delay(200L)
        val state = transformer.getProgress(holder)
        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
          onProgress(
            ExportUiProgress(
              isExporting = true,
              progressPercent = holder.progress.coerceIn(0, 99),
            ),
          )
        }
      }
    }
  }

  fun cancelExport() {
    progressJob?.cancel()
    progressJob = null
    activeTransformer?.cancel()
    activeTransformer = null
  }
}
