package com.example.vanta.engine.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.vanta.core.model.EffectTargetScope
import com.example.vanta.core.model.ExportCodec
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.ExportFormat
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.gl.VantaMedia3EffectPipeline
import com.example.vanta.engine.velocity.VelocityEngine
import com.example.vanta.engine.video.ReverseVideoCacheEngine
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

    val sharedEffects = rawVisualClips.flatMap { it.effects }.filter {
      it.isEnabled && (it.targetScope == EffectTargetScope.ENTIRE_COMPOSITION ||
        it.targetScope == EffectTargetScope.MULTI_SELECTED ||
        it.targetScope == EffectTargetScope.GROUP)
    }
    val reverseCache = ReverseVideoCacheEngine(context)

    progressJob?.cancel()
    progressJob = scope.launch {
      if (config.format == ExportFormat.GIF) {
        val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "nerd_motion_edit" }
        val gifFile = File(exportDir, "${safeName}_${System.currentTimeMillis()}.gif")
        onProgress(ExportUiProgress(isExporting = true, progressPercent = 5))
        val res = VantaGifExporter.exportProjectToGif(
          context = context,
          project = project,
          clips = primaryVideoClips,
          config = config,
          outputFile = gifFile,
          onPercent = { pct ->
            onProgress(ExportUiProgress(isExporting = pct < 100, progressPercent = pct))
          },
        )
        res.onSuccess { out ->
          onProgress(
            ExportUiProgress(
              isExporting = false,
              progressPercent = 100,
              lastOutputPath = out.absolutePath,
            ),
          )
        }.onFailure { err ->
          onProgress(
            ExportUiProgress(
              isExporting = false,
              progressPercent = 0,
              errorMessage = err.localizedMessage ?: "GIF export failed",
            ),
          )
        }
        return@launch
      }

      val resolvedReverseUris = mutableMapOf<String, String>()
      for (clip in primaryVideoClips) {
        if (!isActive) return@launch
        if (clip.velocity.isReversed) {
          if (ReverseVideoCacheEngine.hasValidProxy(clip)) {
            resolvedReverseUris[clip.id] = clip.reversedVideoProxyUri!!
          } else {
            val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId }
            if (asset != null && asset.type == MediaType.VIDEO) {
              onProgress(ExportUiProgress(isExporting = true, progressPercent = 2))
              val built = reverseCache.getOrBuildReversedVideo(asset, clip)
              if (built != null) {
                resolvedReverseUris[clip.id] = built
              }
            }
          }
        }
      }

      val videoItems = primaryVideoClips.mapNotNull { rawClip ->
        val overlappingAdj = adjustmentClips.firstOrNull {
          rawClip.timelineStartTicks < it.timelineEndTicks && rawClip.timelineEndTicks > it.timelineStartTicks
        }
        val targetedShared = sharedEffects.filter { fx ->
          when (fx.targetScope) {
            EffectTargetScope.ENTIRE_COMPOSITION -> true
            EffectTargetScope.MULTI_SELECTED -> rawClip.id in fx.targetClipIds
            EffectTargetScope.GROUP -> fx.targetGroupId != null && rawClip.groupId == fx.targetGroupId
            else -> false
          }
        }
        val clip = rawClip.copy(
          color = overlappingAdj?.color ?: rawClip.color,
          effects = (rawClip.effects + overlappingAdj?.effects.orEmpty() + targetedShared).distinctBy { it.id },
        )
        val asset = project.mediaPool.firstOrNull { it.id == clip.mediaAssetId } ?: return@mapNotNull null
        val revProxyUri = resolvedReverseUris[clip.id]
        val useRevProxy = clip.velocity.isReversed && revProxyUri != null && asset.type == MediaType.VIDEO
        val effectiveUri = if (useRevProxy) revProxyUri!! else asset.uriString
        val startMs = if (useRevProxy) 0L else Timebase.ticksToMillis(clip.sourceInTicks)
        val endMs = if (useRevProxy) {
          Timebase.ticksToMillis(clip.sourceDurationTicks).coerceAtLeast(100L)
        } else {
          Timebase.ticksToMillis(clip.sourceOutTicks).coerceAtLeast(startMs + 100L)
        }

        val mediaItemBuilder = MediaItem.Builder().setUri(effectiveUri.toUri())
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
        if (config.qualityEnhanceEnabled) {
          clipEffects += Contrast(0.08f)
          clipEffects += HslAdjustment.Builder().adjustSaturation(8f).build()
        }
        if (config.includeWatermark) {
          clipEffects += buildWatermarkOverlayEffect()
        }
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
        return@launch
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
      onProgress(ExportUiProgress(isExporting = true, progressPercent = 5))
      transformer.start(compositionBuilder.build(), outFile.absolutePath)

      val holder = ProgressHolder()
      while (isActive && activeTransformer != null) {
        delay(200L)
        val state = transformer.getProgress(holder)
        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
          onProgress(
            ExportUiProgress(
              isExporting = true,
              progressPercent = holder.progress.coerceIn(5, 99),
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

  private fun buildWatermarkOverlayEffect(): OverlayEffect {
    val bmp = Bitmap.createBitmap(260, 56, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 14, 18, 26) }
    val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.argb(235, 0, 229, 240)
      textSize = 24f
      isFakeBoldText = true
      textAlign = Paint.Align.CENTER
    }
    c.drawRoundRect(RectF(4f, 4f, 256f, 52f), 14f, 14f, bgPaint)
    c.drawText("NERD MOTION", 130f, 36f, txtPaint)
    val settings = StaticOverlaySettings.Builder()
      .setOverlayFrameAnchor(1f, -1f)
      .setBackgroundFrameAnchor(0.92f, -0.90f)
      .build()
    return OverlayEffect(listOf(BitmapOverlay.createStaticBitmapOverlay(bmp, settings)))
  }
}
