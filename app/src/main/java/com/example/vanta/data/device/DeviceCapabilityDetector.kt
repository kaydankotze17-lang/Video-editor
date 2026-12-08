package com.example.vanta.data.device

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecList
import android.os.Build
import android.os.Process
import com.example.vanta.core.model.DeviceCapabilities
import com.example.vanta.core.model.PreviewResolution

/**
 * Detects real hardware video codec, OpenGL ES, CPU, and RAM capabilities
 * so Nerd Motion adapts preview scaling and render targets safely on 32-bit & low-RAM devices.
 */
object DeviceCapabilityDetector {

  fun is32BitOrLowRam(context: Context): Boolean {
    val is32Bit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      runCatching { !Process.is64Bit() }.getOrDefault(Build.SUPPORTED_64_BIT_ABIS.isEmpty())
    } else {
      Build.SUPPORTED_64_BIT_ABIS.isEmpty()
    }
    val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
    val lowRamFlag = runCatching { am?.isLowRamDevice == true }.getOrDefault(false)
    val totalRamMb = runCatching {
      val info = ActivityManager.MemoryInfo()
      am?.getMemoryInfo(info)
      info.totalMem / (1024L * 1024L)
    }.getOrDefault(0L)
    return is32Bit || lowRamFlag || (totalRamMb in 1L..3072L)
  }

  fun detect(context: Context): DeviceCapabilities {
    val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
    val memInfo = ActivityManager.MemoryInfo()
    runCatching { am?.getMemoryInfo(memInfo) }
    val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(0L)
    val glEsVersion = runCatching { am?.deviceConfigurationInfo?.reqGlEsVersion }.getOrNull() ?: 0x20000
    val supportsGl3 = glEsVersion >= 0x30000

    val decoders = mutableListOf<String>()
    val encoders = mutableListOf<String>()
    var supportsHevcEncode = false

    runCatching {
      val codecList = MediaCodecList(MediaCodecList.REGULAR_CODECS)
      for (info in codecList.codecInfos) {
        val isHardware = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          info.isHardwareAccelerated
        } else {
          !info.name.startsWith("OMX.google.", ignoreCase = true) &&
            !info.name.startsWith("c2.android.", ignoreCase = true)
        }
        if (!isHardware) continue

        val videoTypes = info.supportedTypes.filter { it.startsWith("video/") }
        if (videoTypes.isEmpty()) continue

        if (info.isEncoder) {
          encoders += "${info.name} (${videoTypes.joinToString()})"
          if (videoTypes.any { it.equals("video/hevc", ignoreCase = true) }) {
            supportsHevcEncode = true
          }
        } else {
          decoders += "${info.name} (${videoTypes.joinToString()})"
        }
      }
    }

    val lowMemOr32Bit = is32BitOrLowRam(context)
    val recommended = when {
      lowMemOr32Bit || totalRamMb <= 3072L -> PreviewResolution.QUARTER
      totalRamMb <= 6144L -> PreviewResolution.HALF
      else -> PreviewResolution.FULL
    }

    return DeviceCapabilities(
      deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
      androidApiLevel = Build.VERSION.SDK_INT,
      cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
      totalRamMb = totalRamMb,
      supportsOpenGlEs3 = supportsGl3,
      hardwareVideoDecoders = decoders.take(6),
      hardwareVideoEncoders = encoders.take(6),
      supportsHevcEncode = supportsHevcEncode,
      maxRecommendedPreviewResolution = recommended,
    )
  }
}
