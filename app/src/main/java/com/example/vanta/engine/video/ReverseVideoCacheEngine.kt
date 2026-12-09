package com.example.vanta.engine.video

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.net.toUri
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.device.DeviceCapabilityDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Bounded-memory hardware/software AVC reverse proxy generator.
 * Converts backwards-seeking segments into forward-playable intra-friendly MP4 proxies
 * so Smooth Reverse plays back smoothly even on 32-bit and low-RAM Android devices.
 */
class ReverseVideoCacheEngine(context: Context) {

  private val appContext = context.applicationContext
  private val cacheDir = File(appContext.filesDir, "vanta_reversed_video").apply { mkdirs() }
  private val lowRamDevice: Boolean by lazy { DeviceCapabilityDetector.is32BitOrLowRam(appContext) }

  fun cacheFileFor(asset: MediaAsset, clip: TimelineClip): File {
    val key = "${asset.id}_${clip.sourceInTicks}_${clip.sourceOutTicks}"
      .replace(Regex("[^a-zA-Z0-9_-]"), "_")
    return File(cacheDir, "$key.mp4")
  }

  suspend fun getOrBuildReversedVideo(
    asset: MediaAsset,
    clip: TimelineClip,
    onProgress: (Float) -> Unit = {},
  ): String? = withContext(Dispatchers.IO) {
    val outFile = cacheFileFor(asset, clip)
    if (outFile.exists() && outFile.length() > 2048L) {
      onProgress(1f)
      return@withContext Uri.fromFile(outFile).toString()
    }

    val tmpFile = File(cacheDir, "${outFile.name}.tmp")
    runCatching { if (tmpFile.exists()) tmpFile.delete() }

    val retriever = MediaMetadataRetriever()
    var encoder: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var muxerStarted = false

    try {
      retriever.setDataSource(appContext, asset.uriString.toUri())
      val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
        ?: asset.width.takeIf { it > 0 } ?: 720
      val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
        ?: asset.height.takeIf { it > 0 } ?: 1280

      val maxDim = if (lowRamDevice) 640 else 960
      val scale = minOf(1f, maxDim.toFloat() / maxOf(rawW, rawH).coerceAtLeast(1).toFloat())
      val targetW = (((rawW * scale).roundToInt().coerceAtLeast(160)) / 16) * 16
      val targetH = (((rawH * scale).roundToInt().coerceAtLeast(160)) / 16) * 16

      val sourceInMs = Timebase.ticksToMillis(clip.sourceInTicks).coerceAtLeast(0L)
      val sourceOutMs = Timebase.ticksToMillis(clip.sourceOutTicks).coerceAtLeast(sourceInMs + 200L)
      val spanMs = (sourceOutMs - sourceInMs).coerceAtMost(45_000L) // Safety cap on mobile RAM/time
      val targetFps = if (lowRamDevice) 18 else 24
      val frameIntervalUs = 1_000_000L / targetFps
      val totalFrames = ((spanMs * targetFps) / 1000L).toInt().coerceIn(2, if (lowRamDevice) 450 else 720)

      val bitrate = (targetW * targetH * 3).coerceIn(750_000, if (lowRamDevice) 2_200_000 else 4_500_000)
      val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, targetW, targetH).apply {
        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
        setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
        // Dense I-frame interval makes scrubbing & timeline seeks instantaneous
        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
      }

      val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
        configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        start()
      }
      encoder = codec
      val mp4Muxer = MediaMuxer(tmpFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      muxer = mp4Muxer

      val bufInfo = MediaCodec.BufferInfo()
      var videoTrackIndex = -1
      val argbPixels = IntArray(targetW * targetH)
      val yPlane = ByteArray(targetW * targetH)
      val uPlane = ByteArray((targetW / 2) * (targetH / 2))
      val vPlane = ByteArray((targetW / 2) * (targetH / 2))

      fun drainEncoder(endOfStream: Boolean) {
        if (endOfStream) {
          val inIdx = codec.dequeueInputBuffer(10_000L)
          if (inIdx >= 0) {
            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
          }
        }
        while (true) {
          val outIdx = codec.dequeueOutputBuffer(bufInfo, if (endOfStream) 10_000L else 0L)
          when {
            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
              if (!muxerStarted) {
                videoTrackIndex = mp4Muxer.addTrack(codec.outputFormat)
                mp4Muxer.start()
                muxerStarted = true
              }
            }
            outIdx >= 0 -> {
              val encoded = codec.getOutputBuffer(outIdx)
              if (encoded != null && bufInfo.size > 0 && (bufInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                if (muxerStarted && videoTrackIndex >= 0) {
                  encoded.position(bufInfo.offset)
                  encoded.limit(bufInfo.offset + bufInfo.size)
                  mp4Muxer.writeSampleData(videoTrackIndex, encoded, bufInfo)
                }
              }
              val eos = (bufInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
              codec.releaseOutputBuffer(outIdx, false)
              if (eos) break
            }
          }
        }
      }

      for (frameIdx in 0 until totalFrames) {
        coroutineContext.ensureActive()

        val progressFrac = frameIdx.toFloat() / (totalFrames - 1).coerceAtLeast(1).toFloat()
        // Walk backwards from sourceOutMs down to sourceInMs
        val sampleMs = (sourceInMs + ((1f - progressFrac) * spanMs).roundToLong())
          .coerceIn(sourceInMs, sourceOutMs)
        val rawBmp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
          retriever.getScaledFrameAtTime(
            sampleMs * 1000L,
            MediaMetadataRetriever.OPTION_CLOSEST,
            targetW,
            targetH,
          )
        } else {
          retriever.getFrameAtTime(sampleMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
        }
        val frameBmp = if (rawBmp != null && (rawBmp.width != targetW || rawBmp.height != targetH)) {
          val scaled = Bitmap.createScaledBitmap(rawBmp, targetW, targetH, true)
          rawBmp.recycle()
          scaled
        } else {
          rawBmp
        } ?: continue

        frameBmp.getPixels(argbPixels, 0, targetW, 0, 0, targetW, targetH)
        frameBmp.recycle()
        rgbToYuv420Planes(argbPixels, targetW, targetH, yPlane, uPlane, vPlane)

        var queued = false
        var attempts = 0
        while (!queued && attempts < 20) {
          coroutineContext.ensureActive()
          val inIdx = codec.dequeueInputBuffer(8_000L)
          if (inIdx >= 0) {
            val ptsUs = frameIdx * frameIntervalUs
            val writtenBytes = writeYuvPlanesToCodecInput(
              encoder = codec,
              inputIndex = inIdx,
              width = targetW,
              height = targetH,
              yPlane = yPlane,
              uPlane = uPlane,
              vPlane = vPlane,
            )
            codec.queueInputBuffer(inIdx, 0, writtenBytes, ptsUs, 0)
            queued = true
          } else {
            drainEncoder(false)
          }
          attempts++
        }
        drainEncoder(false)
        onProgress(((frameIdx + 1).toFloat() / totalFrames.toFloat()).coerceIn(0f, 0.96f))
      }

      drainEncoder(true)
      runCatching { codec.stop(); codec.release() }.also { encoder = null }
      if (muxerStarted) {
        runCatching { mp4Muxer.stop() }
        muxerStarted = false
      }
      runCatching { mp4Muxer.release() }.also { muxer = null }

      if (tmpFile.exists() && tmpFile.length() > 2048L) {
        if (outFile.exists()) outFile.delete()
        if (tmpFile.renameTo(outFile)) {
          onProgress(1f)
          return@withContext Uri.fromFile(outFile).toString()
        }
      }
      null
    } catch (t: Throwable) {
      Log.w("ReverseVideoCache", "Reverse video proxy unavailable or cancelled; falling back to keyframe scrubbing", t)
      runCatching { if (tmpFile.exists()) tmpFile.delete() }
      null
    } finally {
      runCatching { encoder?.stop(); encoder?.release() }
      if (muxerStarted) runCatching { muxer?.stop() }
      runCatching { muxer?.release() }
      runCatching { retriever.release() }
    }
  }

  private fun writeYuvPlanesToCodecInput(
    encoder: MediaCodec,
    inputIndex: Int,
    width: Int,
    height: Int,
    yPlane: ByteArray,
    uPlane: ByteArray,
    vPlane: ByteArray,
  ): Int {
    val img: Image? = runCatching { encoder.getInputImage(inputIndex) }.getOrNull()
    if (img != null && img.planes.size >= 3) {
      copyPlane(yPlane, width, height, img.planes[0])
      copyPlane(uPlane, width / 2, height / 2, img.planes[1])
      copyPlane(vPlane, width / 2, height / 2, img.planes[2])
      return width * height * 3 / 2
    }
    val buf: ByteBuffer = encoder.getInputBuffer(inputIndex) ?: return 0
    buf.clear()
    buf.put(yPlane)
    buf.put(uPlane)
    buf.put(vPlane)
    return yPlane.size + uPlane.size + vPlane.size
  }

  private fun copyPlane(src: ByteArray, width: Int, height: Int, plane: Image.Plane) {
    val dst = plane.buffer
    val rowStride = plane.rowStride
    val pixelStride = plane.pixelStride
    if (pixelStride == 1 && rowStride == width) {
      dst.position(0)
      dst.put(src, 0, width * height)
      return
    }
    for (row in 0 until height) {
      val srcOffset = row * width
      var dstOffset = row * rowStride
      if (pixelStride == 1) {
        dst.position(dstOffset)
        dst.put(src, srcOffset, width)
      } else {
        for (col in 0 until width) {
          dst.put(dstOffset, src[srcOffset + col])
          dstOffset += pixelStride
        }
      }
    }
  }

  private fun rgbToYuv420Planes(
    argb: IntArray,
    width: Int,
    height: Int,
    yOut: ByteArray,
    uOut: ByteArray,
    vOut: ByteArray,
  ) {
    val chromaWidth = width / 2
    var yIdx = 0
    for (j in 0 until height) {
      val rowBase = j * width
      val chromaRow = (j shr 1) * chromaWidth
      val evenRow = (j and 1) == 0
      for (i in 0 until width) {
        val px = argb[rowBase + i]
        val r = (px shr 16) and 0xFF
        val g = (px shr 8) and 0xFF
        val b = px and 0xFF
        val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
        yOut[yIdx++] = y.coerceIn(0, 255).toByte()
        if (evenRow && (i and 1) == 0) {
          val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
          val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
          val uvIdx = chromaRow + (i shr 1)
          if (uvIdx < uOut.size) {
            uOut[uvIdx] = u.coerceIn(0, 255).toByte()
            vOut[uvIdx] = v.coerceIn(0, 255).toByte()
          }
        }
      }
    }
  }

  companion object {
    fun hasValidProxy(clip: TimelineClip): Boolean {
      val uriStr = clip.reversedVideoProxyUri ?: return false
      if (uriStr.isBlank()) return false
      val file = runCatching {
        val parsed = uriStr.toUri()
        if (parsed.scheme == "file") File(parsed.path ?: return false) else File(uriStr)
      }.getOrNull() ?: return false
      return file.exists() && file.length() > 2048L
    }
  }
}
