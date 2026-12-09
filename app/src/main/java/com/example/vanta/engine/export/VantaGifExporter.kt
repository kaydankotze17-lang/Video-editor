package com.example.vanta.engine.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import com.example.vanta.core.model.ExportConfig
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Self-contained native Android animated GIF89a exporter for timeline compositions.
 * Uses a deterministic 256-color RGB+grayscale palette and streaming LZW compression
 * so export remains fast and memory-safe across both 32-bit and 64-bit hardware.
 */
object VantaGifExporter {

  /**
   * Computes a realistic live estimated output size in megabytes for Video & GIF presets.
   */
  fun estimateOutputSizeMb(
    durationTicks: Long,
    config: ExportConfig,
  ): Double {
    val sec = (Timebase.ticksToMillis(durationTicks).coerceAtLeast(1_000L)) / 1000.0
    val enhanceMult = if (config.qualityEnhanceEnabled) 1.15 else 1.0
    return if (config.format == com.example.vanta.core.model.ExportFormat.GIF) {
      val targetFps = config.fps.coerceIn(6, 20)
      val frames = (sec * targetFps).coerceAtLeast(1.0)
      val scaleFactor = (min(config.width, config.height).toDouble() / 480.0).coerceIn(0.6, 1.4)
      // Approx compressed GIF bytes per frame ~ 42 KB at 480p base
      val mb = (frames * 42_000.0 * scaleFactor * enhanceMult) / (1024.0 * 1024.0)
      mb.coerceAtLeast(0.4)
    } else {
      val fpsFactor = (config.fps.toDouble() / 30.0).coerceIn(0.8, 1.35)
      val mb = ((config.bitrateMbps.toDouble() * 1_000_000.0 / 8.0) * sec * fpsFactor * enhanceMult) / (1024.0 * 1024.0)
      mb.coerceAtLeast(0.5)
    }
  }

  suspend fun exportProjectToGif(
    context: Context,
    project: VantaProject,
    clips: List<TimelineClip>,
    config: ExportConfig,
    outputFile: File,
    onPercent: (Int) -> Unit,
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      val totalDurationMs = Timebase.ticksToMillis(project.activeSequence.durationTicks).coerceAtLeast(1_000L)
      val gifFps = config.fps.coerceIn(8, 20)
      val delayCs = (100f / gifFps.toFloat()).roundToInt().coerceIn(4, 25)
      val frameCount = ((totalDurationMs / 1000.0) * gifFps).roundToInt().coerceIn(4, 180)

      val aspect = config.width.toFloat() / config.height.coerceAtLeast(1).toFloat()
      val outH = min(config.height, 480).coerceAtLeast(240)
      val outW = (outH * aspect).roundToInt().coerceIn(240, 540)

      val retrievers = mutableMapOf<String, MediaMetadataRetriever>()
      val imageCache = mutableMapOf<String, Bitmap>()
      val canvasBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(canvasBitmap)

      val enhancePaint = if (config.qualityEnhanceEnabled) {
        val c = 1.12f
        val t = (1f - c) * 128f
        val cm = ColorMatrix(
          floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f,
          ),
        )
        Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(cm) }
      } else {
        Paint(Paint.FILTER_BITMAP_FLAG)
      }

      val watermarkTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = (outH * 0.042f).coerceAtLeast(14f)
        isFakeBoldText = true
      }
      val watermarkBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 16, 20, 28)
      }

      try {
        FileOutputStream(outputFile).buffered().use { out ->
          val writer = Gif89aStreamWriter(out, outW, outH, delayCs)
          writer.writeHeader()

          val pixels = IntArray(outW * outH)
          for (idx in 0 until frameCount) {
            if (!currentCoroutineContext().isActive) {
              throw InterruptedException("GIF export cancelled")
            }
            val progress = 6 + ((idx.toFloat() / frameCount.toFloat()) * 90f).roundToInt()
            onPercent(progress.coerceIn(6, 97))

            val tMs = ((idx.toFloat() / frameCount.toFloat()) * totalDurationMs.toFloat()).toLong()
            val tick = Timebase.millisToTicks(tMs)
            canvas.drawColor(Color.BLACK)

            val activeClip = clips.firstOrNull { tick >= it.timelineStartTicks && tick <= it.timelineEndTicks }
              ?: clips.firstOrNull()
            if (activeClip != null) {
              val asset = project.mediaPool.firstOrNull { it.id == activeClip.mediaAssetId }
              if (asset != null) {
                val frameBmp = when (asset.type) {
                  MediaType.IMAGE -> imageCache.getOrPut(asset.id) {
                    decodeUriBitmap(context, asset.uriString.toUri(), outW, outH)
                      ?: Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
                  }
                  MediaType.VIDEO -> {
                    val retriever = retrievers.getOrPut(asset.id) {
                      MediaMetadataRetriever().apply { setDataSource(context, asset.uriString.toUri()) }
                    }
                    val localProgress = if (activeClip.timelineDurationTicks > 0L) {
                      (tick - activeClip.timelineStartTicks).toFloat() / activeClip.timelineDurationTicks.toFloat()
                    } else 0f
                    val effRatio = if (activeClip.velocity.isReversed) 1f - localProgress else localProgress
                    val srcUs = (Timebase.ticksToMillis(activeClip.sourceInTicks) +
                      (effRatio.coerceIn(0f, 1f) * Timebase.ticksToMillis(activeClip.sourceDurationTicks)).toLong()) * 1000L
                    retriever.getFrameAtTime(srcUs.coerceAtLeast(0L), MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                  }
                  else -> null
                }
                if (frameBmp != null) {
                  val dst = computeFitRect(frameBmp.width, frameBmp.height, outW, outH)
                  canvas.drawBitmap(frameBmp, null, dst, enhancePaint)
                  if (asset.type == MediaType.VIDEO) {
                    frameBmp.recycle()
                  }
                }
              }
            }

            if (config.includeWatermark) {
              val label = "NERD MOTION"
              val tw = watermarkTextPaint.measureText(label)
              val pad = 8f
              val left = outW - tw - pad * 3f
              val top = outH - watermarkTextPaint.textSize - pad * 2.5f
              canvas.drawRoundRect(left, top, outW - pad, outH - pad, 8f, 8f, watermarkBgPaint)
              canvas.drawText(label, left + pad, outH - pad * 1.8f, watermarkTextPaint)
            }

            canvasBitmap.getPixels(pixels, 0, outW, 0, 0, outW, outH)
            writer.writeFrame(pixels)
          }
          writer.finish()
        }
        onPercent(100)
        outputFile
      } finally {
        retrievers.values.forEach { runCatching { it.release() } }
        imageCache.values.forEach { if (!it.isRecycled) it.recycle() }
        if (!canvasBitmap.isRecycled) canvasBitmap.recycle()
      }
    }
  }

  /**
   * Direct bitmap-sequence helper (exposed for deterministic unit testing without MediaMetadataRetriever).
   */
  fun encodeBitmapsToGifBytes(
    frames: List<Bitmap>,
    delayCs: Int = 8,
  ): ByteArray {
    if (frames.isEmpty()) return ByteArray(0)
    val w = frames.first().width.coerceAtLeast(1)
    val h = frames.first().height.coerceAtLeast(1)
    val out = ByteArrayOutputStream()
    val writer = Gif89aStreamWriter(out, w, h, delayCs)
    writer.writeHeader()
    val pixels = IntArray(w * h)
    for (bmp in frames) {
      val scaled = if (bmp.width == w && bmp.height == h) bmp else Bitmap.createScaledBitmap(bmp, w, h, true)
      scaled.getPixels(pixels, 0, w, 0, 0, w, h)
      writer.writeFrame(pixels)
      if (scaled !== bmp) scaled.recycle()
    }
    writer.finish()
    return out.toByteArray()
  }

  private fun computeFitRect(srcW: Int, srcH: Int, dstW: Int, dstH: Int): Rect {
    val scale = min(dstW.toFloat() / max(1, srcW), dstH.toFloat() / max(1, srcH))
    val rw = (srcW * scale).roundToInt()
    val rh = (srcH * scale).roundToInt()
    val left = (dstW - rw) / 2
    val top = (dstH - rh) / 2
    return Rect(left, top, left + rw, top + rh)
  }

  private fun decodeUriBitmap(context: Context, uri: Uri, maxW: Int, maxH: Int): Bitmap? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { stream ->
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeStream(stream, null, opts)
      var sample = 1
      while (opts.outWidth / sample > maxW * 2 || opts.outHeight / sample > maxH * 2) {
        sample *= 2
      }
      context.contentResolver.openInputStream(uri)?.use { stream2 ->
        BitmapFactory.decodeStream(stream2, null, BitmapFactory.Options().apply { inSampleSize = sample })
      }
    }
  }.getOrNull()
}

private class Gif89aStreamWriter(
  private val out: OutputStream,
  private val width: Int,
  private val height: Int,
  private val delayCs: Int,
) {
  // 216 RGB 6x6x6 cube + 40 grayscale shades = 256 global palette entries
  private val paletteBytes = ByteArray(256 * 3).apply {
    var idx = 0
    for (r in 0..5) {
      for (g in 0..5) {
        for (b in 0..5) {
          this[idx++] = (r * 51).toByte()
          this[idx++] = (g * 51).toByte()
          this[idx++] = (b * 51).toByte()
        }
      }
    }
    for (gray in 0 until 40) {
      val v = (gray * 255 / 39).toByte()
      this[idx++] = v
      this[idx++] = v
      this[idx++] = v
    }
  }

  fun writeHeader() {
    out.write("GIF89a".toByteArray(Charsets.US_ASCII))
    writeShort(width)
    writeShort(height)
    // Global Color Table Flag (1) + Color Resolution (7 -> 8-bit) + Sort (0) + Size (7 -> 256)
    out.write(0xF7)
    out.write(0) // Background color index
    out.write(0) // Pixel aspect ratio
    out.write(paletteBytes)

    // Netscape 2.0 Application Extension for infinite looping
    out.write(0x21)
    out.write(0xFF)
    out.write(11)
    out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
    out.write(3)
    out.write(1)
    writeShort(0) // Loop forever
    out.write(0)
  }

  fun writeFrame(argbPixels: IntArray) {
    // Graphic Control Extension
    out.write(0x21)
    out.write(0xF9)
    out.write(4)
    out.write(0) // no transparency, disposal = 0
    writeShort(delayCs)
    out.write(0) // transparent index
    out.write(0)

    // Image Descriptor
    out.write(0x2C)
    writeShort(0)
    writeShort(0)
    writeShort(width)
    writeShort(height)
    out.write(0) // Use global color table

    // Quantize pixels to palette indices
    val indexed = ByteArray(argbPixels.size)
    for (i in argbPixels.indices) {
      val c = argbPixels[i]
      val r = (c shr 16) and 0xFF
      val g = (c shr 8) and 0xFF
      val b = c and 0xFF
      val spread = max(max(r, g), b) - min(min(r, g), b)
      indexed[i] = if (spread <= 8) {
        val luma = (r * 77 + g * 150 + b * 29) shr 8
        (216 + (luma * 39 / 255).coerceIn(0, 39)).toByte()
      } else {
        val ri = (r * 5 + 127) / 255
        val gi = (g * 5 + 127) / 255
        val bi = (b * 5 + 127) / 255
        (ri * 36 + gi * 6 + bi).toByte()
      }
    }

    encodeLzw(indexed)
  }

  fun finish() {
    out.write(0x3B) // GIF Trailer
    out.flush()
  }

  private fun encodeLzw(indices: ByteArray) {
    val minCodeSize = 8
    out.write(minCodeSize)
    val clearCode = 1 shl minCodeSize
    val eofCode = clearCode + 1

    val table = HashMap<Int, Int>(4096)
    var nextCode = eofCode + 1
    var codeSize = minCodeSize + 1
    var maxCode = (1 shl codeSize) - 1

    val subBlock = ByteArray(256)
    var subLen = 0
    var bitBuf = 0
    var bitCount = 0

    fun flushSubBlock() {
      if (subLen > 0) {
        out.write(subLen)
        out.write(subBlock, 0, subLen)
        subLen = 0
      }
    }

    fun emitBits(code: Int, bits: Int) {
      bitBuf = bitBuf or (code shl bitCount)
      bitCount += bits
      while (bitCount >= 8) {
        subBlock[subLen++] = (bitBuf and 0xFF).toByte()
        if (subLen == 255) flushSubBlock()
        bitBuf = bitBuf ushr 8
        bitCount -= 8
      }
    }

    fun resetTable() {
      table.clear()
      nextCode = eofCode + 1
      codeSize = minCodeSize + 1
      maxCode = (1 shl codeSize) - 1
    }

    emitBits(clearCode, codeSize)
    if (indices.isEmpty()) {
      emitBits(eofCode, codeSize)
      if (bitCount > 0) {
        subBlock[subLen++] = (bitBuf and 0xFF).toByte()
      }
      flushSubBlock()
      out.write(0)
      return
    }

    var prefix = indices[0].toInt() and 0xFF
    for (i in 1 until indices.size) {
      val ch = indices[i].toInt() and 0xFF
      val key = (prefix shl 8) or ch
      val found = table[key]
      if (found != null) {
        prefix = found
      } else {
        emitBits(prefix, codeSize)
        if (nextCode < 4096) {
          table[key] = nextCode++
          if (nextCode - 1 > maxCode && codeSize < 12) {
            codeSize++
            maxCode = (1 shl codeSize) - 1
          }
        } else {
          emitBits(clearCode, codeSize)
          resetTable()
        }
        prefix = ch
      }
    }
    emitBits(prefix, codeSize)
    emitBits(eofCode, codeSize)
    if (bitCount > 0) {
      subBlock[subLen++] = (bitBuf and 0xFF).toByte()
    }
    flushSubBlock()
    out.write(0) // Block terminator
  }

  private fun writeShort(v: Int) {
    out.write(v and 0xFF)
    out.write((v shr 8) and 0xFF)
  }
}
