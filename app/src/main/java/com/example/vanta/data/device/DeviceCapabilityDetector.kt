package com.example.vanta.data.device

import android.app.ActivityManager
import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import com.example.vanta.core.model.DeviceCapabilities
import com.example.vanta.core.model.PreviewResolution

/**
 * Detects real hardware video codec, OpenGL ES, CPU, and RAM capabilities
 * so VANTA adapts preview scaling and future render targets safely on low-end devices.
 */
object DeviceCapabilityDetector {

  fun detect(context: Context): DeviceCapabilities {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    am?.getMemoryInfo(memInfo)
    val totalRamMb = memInfo.totalMem / (1024L * 1024L)
    val glEsVersion = am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0x20000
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

    val recommended = when {
      totalRamMb <= 3072L -> PreviewResolution.QUARTER
      totalRamMb <= 6144L -> PreviewResolution.HALF
      else -> PreviewResolution.FULL
    }

    return DeviceCapabilities(
      deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
      androidApiLevel = Build.VERSION.SDK_INT,
      cpuCores = Runtime.getRuntime().availableProcessors(),
      totalRamMb = totalRamMb,
      supportsOpenGlEs3 = supportsGl3,
      hardwareVideoDecoders = decoders.take(6),
      hardwareVideoEncoders = encoders.take(6),
      supportsHevcEncode = supportsHevcEncode,
      maxRecommendedPreviewResolution = recommended,
    )
  }
}
