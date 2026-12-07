package com.example.vanta.data.media

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Inspects user-selected media URIs without modifying source files.
 * Extracts real metadata, cached low-res thumbnails, and lightweight audio envelope peaks.
 */
class MediaInspector(private val context: Context) {

  private val thumbsDir = File(context.filesDir, "vanta_thumbs").apply { mkdirs() }

  suspend fun inspectUri(uri: Uri, forcedType: MediaType? = null): MediaAsset? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    tryTakePersistablePermission(resolver, uri)

    val mimeType = resolver.getType(uri) ?: when (forcedType) {
      MediaType.AUDIO -> "audio/*"
      MediaType.IMAGE -> "image/*"
      else -> "video/mp4"
    }

    val mediaType = forcedType ?: when {
      mimeType.startsWith("audio/") -> MediaType.AUDIO
      mimeType.startsWith("image/") -> MediaType.IMAGE
      else -> MediaType.VIDEO
    }

    val (displayName, fileSize) = queryDisplayNameAndSize(resolver, uri)
    val assetId = UUID.randomUUID().toString()

    return@withContext when (mediaType) {
      MediaType.IMAGE -> inspectImage(resolver, uri, assetId, displayName, mimeType, fileSize)
      MediaType.VIDEO -> inspectVideo(uri, assetId, displayName, mimeType, fileSize)
      MediaType.AUDIO -> inspectAudio(uri, assetId, displayName, mimeType, fileSize)
    }
  }

  suspend fun relinkAsset(existing: MediaAsset, newUri: Uri): MediaAsset? {
    val inspected = inspectUri(newUri, forcedType = existing.type) ?: return null
    return inspected.copy(id = existing.id)
  }

  suspend fun findMissingAssetIds(assets: List<MediaAsset>): Set<String> = withContext(Dispatchers.IO) {
    if (assets.isEmpty()) return@withContext emptySet()
    val resolver = context.contentResolver
    val missing = mutableSetOf<String>()
    for (asset in assets) {
      val uri = runCatching { Uri.parse(asset.uriString) }.getOrNull()
      val accessible = if (uri == null) {
        false
      } else if (uri.scheme == "file") {
        val path = uri.path
        !path.isNullOrBlank() && File(path).exists()
      } else {
        runCatching {
          resolver.openAssetFileDescriptor(uri, "r")?.use { true }
            ?: resolver.openInputStream(uri)?.use { true }
            ?: false
        }.getOrDefault(false)
      }
      if (!accessible) {
        missing += asset.id
      }
    }
    missing
  }

  private fun tryTakePersistablePermission(resolver: ContentResolver, uri: Uri) {
    try {
      resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) {
      // Photo Picker URIs may already carry long-lived grants without needing persistable permission.
    } catch (_: IllegalArgumentException) {
      // Non-document URIs do not support persistable permissions.
    }
  }

  private fun queryDisplayNameAndSize(resolver: ContentResolver, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment ?: "Untitled Media"
    var size = 0L
    runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
            if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
          }
        }
    }
    return name to size
  }

  private fun inspectImage(
    resolver: ContentResolver,
    uri: Uri,
    assetId: String,
    displayName: String,
    mimeType: String,
    fileSize: Long,
  ): MediaAsset? {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    val width = opts.outWidth.coerceAtLeast(0)
    val height = opts.outHeight.coerceAtLeast(0)
    if (width == 0 || height == 0) return null

    val thumbPath = createScaledImageThumbnail(resolver, uri, assetId, width, height)

    return MediaAsset(
      id = assetId,
      displayName = displayName,
      uriString = uri.toString(),
      mimeType = mimeType,
      type = MediaType.IMAGE,
      durationTicks = Timebase.secondsToTicks(4.0),
      width = width,
      height = height,
      hasAudio = false,
      fileSizeBytes = fileSize,
      thumbnailPath = thumbPath,
    )
  }

  private fun inspectVideo(
    uri: Uri,
    assetId: String,
    displayName: String,
    mimeType: String,
    fileSize: Long,
  ): MediaAsset? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        ?.toLongOrNull()?.coerceAtLeast(100L) ?: 1000L
      val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
        ?.toIntOrNull() ?: 1920
      val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
        ?.toIntOrNull() ?: 1080
      val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"

      val fpsFloat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toFloatOrNull()
      } else {
        null
      }
      val rate = fpsFloat?.let {
        val rounded = it.roundToInt().coerceIn(12, 240)
        RationalRate(rounded, 1, "$rounded fps")
      } ?: RationalRate.FPS_30

      val thumbBitmap = runCatching {
        val sampleUs = (durationMs * 250L).coerceAtMost(1_000_000L)
        retriever.getFrameAtTime(sampleUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
      }.getOrNull()

      val thumbPath = thumbBitmap?.let { saveThumbnailBitmap(it, assetId) }
      thumbBitmap?.recycle()

      val peaks = if (hasAudio) extractWaveformEnvelope(uri, 48) else emptyList()

      MediaAsset(
        id = assetId,
        displayName = displayName,
        uriString = uri.toString(),
        mimeType = mimeType,
        type = MediaType.VIDEO,
        durationTicks = Timebase.millisToTicks(durationMs),
        width = width,
        height = height,
        frameRate = rate,
        hasAudio = hasAudio,
        fileSizeBytes = fileSize,
        thumbnailPath = thumbPath,
        waveformPeaks = peaks,
      )
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun inspectAudio(
    uri: Uri,
    assetId: String,
    displayName: String,
    mimeType: String,
    fileSize: Long,
  ): MediaAsset? {
    val retriever = MediaMetadataRetriever()
    var durationMs = 1000L
    runCatching {
      retriever.setDataSource(context, uri)
      durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
        ?.toLongOrNull()?.coerceAtLeast(100L) ?: 1000L
    }.also {
      runCatching { retriever.release() }
    }

    var sampleRate = 44100
    var channels = 2
    val extractor = MediaExtractor()
    runCatching {
      extractor.setDataSource(context, uri, null)
      for (i in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
        if (mime.startsWith("audio/")) {
          sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
          } else {
            44100
          }
          channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
          } else {
            2
          }
          break
        }
      }
    }.also {
      runCatching { extractor.release() }
    }

    val peaks = extractWaveformEnvelope(uri, 64)

    return MediaAsset(
      id = assetId,
      displayName = displayName,
      uriString = uri.toString(),
      mimeType = mimeType,
      type = MediaType.AUDIO,
      durationTicks = Timebase.millisToTicks(durationMs),
      hasAudio = true,
      sampleRateHz = sampleRate,
      channelCount = channels,
      fileSizeBytes = fileSize,
      waveformPeaks = peaks,
    )
  }

  private fun createScaledImageThumbnail(
    resolver: ContentResolver,
    uri: Uri,
    assetId: String,
    srcWidth: Int,
    srcHeight: Int,
  ): String? {
    val maxDim = max(srcWidth, srcHeight)
    val sampleSize = (maxDim / 320).coerceAtLeast(1)
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
    val path = saveThumbnailBitmap(bmp, assetId)
    bmp.recycle()
    return path
  }

  private fun saveThumbnailBitmap(bitmap: Bitmap, assetId: String): String? {
    val targetW = 240
    val targetH = ((bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)) * targetW)
      .roundToInt()
      .coerceIn(60, 240)
    val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    val outFile = File(thumbsDir, "$assetId.jpg")
    return runCatching {
      FileOutputStream(outFile).use { fos ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, fos)
      }
      if (scaled !== bitmap) scaled.recycle()
      outFile.absolutePath
    }.getOrNull()
  }

  /**
   * Samples encoded audio packet sizes across the duration via MediaExtractor
   * to generate a fast, low-memory amplitude envelope without decoding full audio into RAM.
   */
  private fun extractWaveformEnvelope(uri: Uri, buckets: Int): List<Float> {
    val extractor = MediaExtractor()
    return try {
      extractor.setDataSource(context, uri, null)
      var audioTrackIdx = -1
      var durationUs = 0L
      for (i in 0 until extractor.trackCount) {
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
        if (mime.startsWith("audio/")) {
          audioTrackIdx = i
          durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION)
          } else {
            0L
          }
          break
        }
      }
      if (audioTrackIdx < 0 || durationUs <= 0L) return emptyList()
      extractor.selectTrack(audioTrackIdx)

      val buf = ByteBuffer.allocate(8192)
      val raw = FloatArray(buckets)
      val stepUs = (durationUs / buckets).coerceAtLeast(1_000L)

      for (b in 0 until buckets) {
        extractor.seekTo(b * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
        val read = extractor.readSampleData(buf, 0)
        if (read > 0) {
          var energy = 0f
          val limit = read.coerceAtMost(256)
          for (j in 0 until limit) {
            energy += abs(buf.get(j).toInt())
          }
          raw[b] = energy / limit.toFloat()
        }
      }
      val peakMax = raw.maxOrNull()?.takeIf { it > 0f } ?: 1f
      raw.map { (it / peakMax).coerceIn(0.12f, 1.0f) }
    } catch (_: Throwable) {
      emptyList()
    } finally {
      runCatching { extractor.release() }
    }
  }
}
