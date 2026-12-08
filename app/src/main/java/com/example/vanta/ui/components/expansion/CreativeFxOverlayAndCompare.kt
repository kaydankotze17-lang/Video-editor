package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.BeforeAfterMode
import com.example.vanta.core.model.LiquidShape
import com.example.vanta.core.model.PerspectiveWarpConfig
import com.example.vanta.core.model.ReferenceMediaConfig
import com.example.vanta.core.model.ReferenceViewMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.engine.fx.CreativeFxEngine
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Live Program Monitor overlay rendering Part 3 Creative FX Studios (3D Zoom, Motion Trails,
 * Light Leak, Impact Studio, Glitch Designer, Liquid Transition, Dynamic Borders, Subject Masks),
 * draggable 4-corner Perspective Warp handles, Before/After Split Divider, and Reference Video overlay.
 */
@Composable
fun CreativeFxAndCompareOverlay(
  clip: TimelineClip,
  markers: List<TimelineMarker>,
  liveTickState: State<Long>,
  applyFx: Boolean,
  showPerspectiveHandles: Boolean,
  compareMode: BeforeAfterMode,
  compareSplitRatio: Float,
  referenceMedia: ReferenceMediaConfig,
  showReferenceOverlay: Boolean,
  onUpdateCompareSplit: (Float) -> Unit,
  onUpdatePerspectiveWarp: ((PerspectiveWarpConfig) -> PerspectiveWarpConfig) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
    val heightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }

    if (applyFx) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val tick = liveTickState.value
        val normT = ((tick - clip.timelineStartTicks).toFloat() /
          clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val fx = CreativeFxEngine.evaluate(clip, normT, markers)
        val cfg = clip.creativeFx
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        // Motion Trails Ghost Frames
        if (fx.motionTrailCount > 0 && fx.motionTrailOpacity > 0.02f) {
          val trailColor = Color(cfg.motionTrails.colorArgb)
          for (i in 1..fx.motionTrailCount) {
            val frac = 1f - (i.toFloat() / (fx.motionTrailCount + 1).toFloat())
            val dx = fx.motionTrailDx * i
            val dy = fx.motionTrailDy * i
            drawRect(
              color = trailColor.copy(alpha = (fx.motionTrailOpacity * frac * 0.4f).coerceIn(0.03f, 0.45f)),
              topLeft = Offset(dx.coerceIn(-w * 0.2f, w * 0.2f), dy.coerceIn(-h * 0.2f, h * 0.2f)),
              size = Size(w, h),
              style = Stroke(width = 2.dp.toPx()),
            )
          }
        }

        // Light Leak Radial Flare
        if (fx.lightLeakAlpha > 0.02f) {
          val leakColor = Color(cfg.lightLeak.colorArgb)
          val lx = fx.lightLeakSourceX * w
          val ly = fx.lightLeakSourceY * h
          drawRect(
            brush = Brush.radialGradient(
              colors = listOf(leakColor.copy(alpha = (fx.lightLeakAlpha * 0.72f).coerceIn(0f, 0.85f)), Color.Transparent),
              center = Offset(lx, ly),
              radius = (maxOf(w, h) * 0.75f).coerceAtLeast(1f),
            ),
          )
        }

        // Speed Lines + Impact Frames
        if (fx.speedLinesAmount > 0.03f) {
          val cx = w * 0.5f
          val cy = h * 0.5f
          val count = 24
          for (i in 0 until count) {
            val angle = (i.toFloat() / count) * 2.0 * PI + normT * 0.5
            val rIn = minOf(w, h) * 0.26f
            val rOut = maxOf(w, h) * 0.85f
            drawLine(
              color = Color.White.copy(alpha = (fx.speedLinesAmount * 0.6f).coerceIn(0f, 0.75f)),
              start = Offset(cx + cos(angle).toFloat() * rIn, cy + sin(angle).toFloat() * rIn),
              end = Offset(cx + cos(angle).toFloat() * rOut, cy + sin(angle).toFloat() * rOut),
              strokeWidth = 2.dp.toPx(),
            )
          }
        }

        if (fx.impactInvertAmount > 0.05f) {
          drawRect(color = Color.White.copy(alpha = (fx.impactInvertAmount * 0.52f).coerceIn(0f, 0.7f)))
          drawRect(color = Color.Black.copy(alpha = 0.75f), style = Stroke(width = 10.dp.toPx()))
        }
        if (fx.impactFlashAlpha > 0.04f) {
          drawRect(color = Color.White.copy(alpha = (fx.impactFlashAlpha * 0.7f).coerceIn(0f, 0.85f)))
        }

        // Glitch Designer RGB + Tears + Scanlines
        if (fx.rgbSplitPx > 1f) {
          val barW = fx.rgbSplitPx.dp.toPx().coerceAtMost(w * 0.14f)
          drawRect(Color(0xFFEF4444).copy(alpha = 0.24f), Offset.Zero, Size(barW, h))
          drawRect(Color(0xFF22D3EE).copy(alpha = 0.24f), Offset(w - barW, 0f), Size(barW, h))
        }
        if (fx.horizontalTearAmount > 0.05f) {
          for (band in 0..3) {
            val ty = h * ((0.18f + band * 0.21f + normT * 0.35f) % 0.92f)
            drawRect(
              color = Color(0xFF22D3EE).copy(alpha = (fx.horizontalTearAmount * 0.38f).coerceIn(0f, 0.5f)),
              topLeft = Offset(0f, ty),
              size = Size(w, 6.dp.toPx()),
            )
          }
        }
        if (fx.scanlineAlpha > 0.04f) {
          var sy = 0f
          val step = 6.dp.toPx()
          while (sy < h) {
            drawLine(Color.Black.copy(alpha = fx.scanlineAlpha * 0.35f), Offset(0f, sy), Offset(w, sy), strokeWidth = 1.4f)
            sy += step
          }
        }

        // Liquid Transition Mask Reveal
        if (fx.liquidMorphProgress > 0.01f && fx.liquidMorphProgress < 0.99f) {
          val rad = maxOf(w, h) * 0.65f * fx.liquidMorphProgress
          val colorEdge = Color(0xFF5B9EFF).copy(alpha = 0.45f)
          when (cfg.liquidTransition.morphShape) {
            LiquidShape.WAVE -> {
              val waveX = w * fx.liquidMorphProgress
              drawRect(colorEdge, Offset(waveX - 8.dp.toPx(), 0f), Size(16.dp.toPx(), h))
            }
            else -> {
              drawCircle(colorEdge, radius = rad, center = Offset(w / 2f, h / 2f), style = Stroke(width = 6.dp.toPx()))
            }
          }
        }

        // Dynamic Animated Border
        if (fx.dynamicBorderAlpha > 0.05f && fx.dynamicBorderThickness > 0.5f) {
          val c1 = Color(cfg.dynamicBorder.primaryColorArgb).copy(alpha = fx.dynamicBorderAlpha)
          val c2 = Color(cfg.dynamicBorder.secondaryColorArgb).copy(alpha = fx.dynamicBorderAlpha)
          drawRect(
            brush = Brush.linearGradient(listOf(c1, c2, c1)),
            style = Stroke(width = fx.dynamicBorderThickness.dp.toPx()),
          )
        }

        // AI Relighting Key-Light Wash
        if (clip.relighting.enabled && clip.relighting.keyLightIntensity > 0.04f) {
          val keyCol = Color(clip.relighting.keyLightColorArgb)
          val radDeg = clip.relighting.lightDirectionDeg * (PI / 180.0)
          val lx = (0.5f + cos(radDeg).toFloat() * 0.42f) * w
          val ly = (0.5f - sin(radDeg).toFloat() * 0.42f) * h
          drawRect(
            brush = Brush.radialGradient(
              colors = listOf(keyCol.copy(alpha = (clip.relighting.keyLightIntensity * 0.34f).coerceIn(0f, 0.45f)), Color.Transparent),
              center = Offset(lx, ly),
              radius = (maxOf(w, h) * 0.7f).coerceAtLeast(1f),
            ),
          )
        }

        // Smart Subject Mask Overlay Outline
        if (clip.maskPolygon.enabled && clip.maskPolygon.points.size >= 3) {
          val pts = clip.maskPolygon.points
          val path = Path().apply {
            moveTo(pts.first().x * w, pts.first().y * h)
            pts.drop(1).forEach { lineTo(it.x * w, it.y * h) }
            close()
          }
          drawPath(path, color = VantaColors.AccentBlue.copy(alpha = 0.75f), style = Stroke(width = 2.dp.toPx()))
        }

        // Perspective Alignment Grid
        if (clip.perspectiveWarp.enabled && clip.perspectiveWarp.showAlignmentGrid) {
          val c = fx.perspectiveCorners
          val pTL = Offset(c.topLeftX * w, c.topLeftY * h)
          val pTR = Offset(c.topRightX * w, c.topRightY * h)
          val pBL = Offset(c.bottomLeftX * w, c.bottomLeftY * h)
          val pBR = Offset(c.bottomRightX * w, c.bottomRightY * h)
          val quad = Path().apply {
            moveTo(pTL.x, pTL.y)
            lineTo(pTR.x, pTR.y)
            lineTo(pBR.x, pBR.y)
            lineTo(pBL.x, pBL.y)
            close()
          }
          drawPath(quad, color = VantaColors.MarkerAmber.copy(alpha = 0.78f), style = Stroke(width = 2.dp.toPx()))
        }
      }
    }

    // Draggable 4-Corner Perspective Handles
    if (showPerspectiveHandles && clip.perspectiveWarp.enabled) {
      val pw = clip.perspectiveWarp
      PerspectiveCornerPin(pw.topLeftX, pw.topLeftY, widthPx, heightPx, "warp_tl") { dx, dy ->
        onUpdatePerspectiveWarp { it.copy(topLeftX = (it.topLeftX + dx).coerceIn(0f, 0.85f), topLeftY = (it.topLeftY + dy).coerceIn(0f, 0.85f)) }
      }
      PerspectiveCornerPin(pw.topRightX, pw.topRightY, widthPx, heightPx, "warp_tr") { dx, dy ->
        onUpdatePerspectiveWarp { it.copy(topRightX = (it.topRightX + dx).coerceIn(0.15f, 1f), topRightY = (it.topRightY + dy).coerceIn(0f, 0.85f)) }
      }
      PerspectiveCornerPin(pw.bottomLeftX, pw.bottomLeftY, widthPx, heightPx, "warp_bl") { dx, dy ->
        onUpdatePerspectiveWarp { it.copy(bottomLeftX = (it.bottomLeftX + dx).coerceIn(0f, 0.85f), bottomLeftY = (it.bottomLeftY + dy).coerceIn(0.15f, 1f)) }
      }
      PerspectiveCornerPin(pw.bottomRightX, pw.bottomRightY, widthPx, heightPx, "warp_br") { dx, dy ->
        onUpdatePerspectiveWarp { it.copy(bottomRightX = (it.bottomRightX + dx).coerceIn(0.15f, 1f), bottomRightY = (it.bottomRightY + dy).coerceIn(0.15f, 1f)) }
      }
    }

    // Reference Video Overlay / Side-by-Side
    if (showReferenceOverlay && !referenceMedia.uriString.isNullOrBlank()) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(8.dp)
          .size(width = if (referenceMedia.viewMode == ReferenceViewMode.SIDE_BY_SIDE) 118.dp else 96.dp, height = 74.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(Color.Black.copy(alpha = 0.65f))
          .border(1.dp, VantaColors.AccentBlue, RoundedCornerShape(6.dp)),
      ) {
        AsyncImage(
          model = referenceMedia.uriString,
          contentDescription = "Reference Video Frame",
          alpha = if (referenceMedia.viewMode == ReferenceViewMode.OVERLAY) referenceMedia.overlayOpacity else 0.92f,
          modifier = Modifier.fillMaxSize(),
        )
        Text(
          text = "REF",
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
          modifier = Modifier
            .align(Alignment.TopStart)
            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
      }
    }

    // Draggable Split-Screen Before/After Comparison Divider
    if (compareMode == BeforeAfterMode.SPLIT_SCREEN || compareMode == BeforeAfterMode.SIDE_BY_SIDE) {
      val splitXpx = (compareSplitRatio * widthPx).roundToInt()
      Box(
        modifier = Modifier
          .offset { IntOffset(splitXpx - 10, 0) }
          .width(20.dp)
          .fillMaxHeight()
          .pointerInput(widthPx) {
            detectDragGestures { change, drag ->
              change.consume()
              val nextRatio = (compareSplitRatio + drag.x / widthPx).coerceIn(0.1f, 0.9f)
              onUpdateCompareSplit(nextRatio)
            }
          }
          .testTag("compare_split_handle"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier = Modifier
            .width(2.dp)
            .fillMaxHeight()
            .background(VantaColors.MarkerAmber),
        )
      }
      Row(
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .padding(bottom = 6.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.DeepInk.copy(alpha = 0.8f))
          .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("RAW", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
        Text("|", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
        Text("GRADED", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
      }
    }
  }
}

@Composable
private fun BoxScope.PerspectiveCornerPin(
  normX: Float,
  normY: Float,
  widthPx: Float,
  heightPx: Float,
  tag: String,
  onDragDelta: (Float, Float) -> Unit,
) {
  val px = (normX * widthPx).roundToInt()
  val py = (normY * heightPx).roundToInt()
  Box(
    modifier = Modifier
      .offset { IntOffset((px - 18).coerceAtLeast(0), (py - 18).coerceAtLeast(0)) }
      .size(20.dp)
      .clip(CircleShape)
      .background(VantaColors.MarkerAmber)
      .border(2.dp, VantaColors.DeepInk, CircleShape)
      .pointerInput(widthPx, heightPx) {
        detectDragGestures { change, dragAmount ->
          change.consume()
          onDragDelta(dragAmount.x / widthPx, dragAmount.y / heightPx)
        }
      }
      .testTag(tag),
  )
}
