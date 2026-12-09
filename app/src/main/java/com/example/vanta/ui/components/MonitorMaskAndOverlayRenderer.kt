package com.example.vanta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.vanta.core.model.BlendMode
import com.example.vanta.core.model.MaskPoint2D
import com.example.vanta.core.model.MaskPolygonConfig
import com.example.vanta.core.model.MaskShapeMode
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.engine.fx.MaskEvaluator
import com.example.vanta.engine.fx.OverlayLibraryCategory
import com.example.vanta.engine.fx.VantaOverlayLibraryCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class DynamicMaskPolygonShape(
  private val cfg: MaskPolygonConfig,
  private val clipStartTicks: Long,
  private val currentTickProvider: () -> Long,
) : Shape {
  override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
    val relTick = (currentTickProvider() - clipStartTicks).coerceAtLeast(0L)
    val eval = MaskEvaluator.evaluateMask(cfg, relTick)
    val w = size.width.coerceAtLeast(1f)
    val h = size.height.coerceAtLeast(1f)

    val shapePath = Path().apply {
      if (eval.shapeMode == MaskShapeMode.ELLIPSE || eval.backgroundRemovalEnabled) {
        addOval(
          Rect(
            left = (eval.centerX - eval.halfWidth) * w,
            top = (eval.centerY - eval.halfHeight) * h,
            right = (eval.centerX + eval.halfWidth) * w,
            bottom = (eval.centerY + eval.halfHeight) * h,
          ),
        )
      } else if (eval.shapeMode == MaskShapeMode.RECTANGLE) {
        addRect(
          Rect(
            left = (eval.centerX - eval.halfWidth) * w,
            top = (eval.centerY - eval.halfHeight) * h,
            right = (eval.centerX + eval.halfWidth) * w,
            bottom = (eval.centerY + eval.halfHeight) * h,
          ),
        )
      } else if (eval.points.size >= 3) {
        eval.points.forEachIndexed { i, p ->
          if (i == 0) moveTo(p.x * w, p.y * h) else lineTo(p.x * w, p.y * h)
        }
        close()
      } else {
        addRect(Rect(0f, 0f, w, h))
      }
    }

    if (!eval.inverted) {
      return Outline.Generic(shapePath)
    }
    val outer = Path().apply { addRect(Rect(0f, 0f, w, h)) }
    val diff = Path.combine(PathOperation.Difference, outer, shapePath)
    return Outline.Generic(diff)
  }
}

@Composable
fun AnimatedOverlayClipLayer(
  clip: TimelineClip,
  liveTickState: State<Long>,
  modifier: Modifier = Modifier,
) {
  val preset = remember(clip.overlayPresetId) {
    VantaOverlayLibraryCatalog.findById(clip.overlayPresetId)
  } ?: return
  val tint = Color(clip.overlayTintArgb)
  val composeBlend = when (clip.transform.blendMode) {
    BlendMode.ADD -> ComposeBlendMode.Plus
    BlendMode.SCREEN -> ComposeBlendMode.Screen
    BlendMode.MULTIPLY -> ComposeBlendMode.Multiply
    BlendMode.OVERLAY -> ComposeBlendMode.Overlay
    BlendMode.NORMAL -> ComposeBlendMode.SrcOver
  }

  Canvas(modifier = modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas
    val dur = clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()
    val normT = (((liveTickState.value - clip.timelineStartTicks).toFloat() / dur) * clip.speed).coerceIn(0f, 4f)
    val op = clip.transform.opacity.coerceIn(0f, 1f)

    when (preset.category) {
      OverlayLibraryCategory.SMOKE -> {
        for (i in 0..3) {
          val cx = w * ((0.2f + i * 0.22f + sin(normT * 2.2 + i) * 0.08f).toFloat())
          val cy = h * ((0.75f - (normT * 0.25f + i * 0.12f) % 0.65f))
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(tint.copy(alpha = 0.36f * op), Color.Transparent),
              center = Offset(cx, cy),
              radius = w * 0.34f,
            ),
            radius = w * 0.34f,
            center = Offset(cx, cy),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.FIRE, OverlayLibraryCategory.SPARKS -> {
        val count = if (preset.category == OverlayLibraryCategory.FIRE) 26 else 36
        for (i in 0 until count) {
          val seed = i * 97 + 19
          val x = (((seed * 31 % 1000) / 1000f + sin(normT * 6f + i) * 0.05f + 1f) % 1f) * w
          val y = (((seed * 73 % 1000) / 1000f - normT * (0.55f + (i % 4) * 0.14f) + 4f) % 1f) * h
          val radius = if (preset.category == OverlayLibraryCategory.FIRE) (3.2f + (i % 4) * 1.4f).dp.toPx() else (1.8f + (i % 3) * 0.9f).dp.toPx()
          drawCircle(
            color = tint.copy(alpha = (0.85f * op).coerceIn(0f, 1f)),
            radius = radius,
            center = Offset(x, y),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.LIGHTNING -> {
        for (b in 0..2) {
          val bx = w * (0.2f + b * 0.3f + sin(normT * 20f + b) * 0.05f)
          val x1 = bx + (if (b % 2 == 0) 16f else -16f).dp.toPx()
          val x2 = bx - (if (b % 2 == 0) 12f else -12f).dp.toPx()
          val x3 = bx + (if (b % 2 == 0) 18f else -18f).dp.toPx()
          val glowStroke = 4.5.dp.toPx()
          val coreStroke = 1.6.dp.toPx()
          val glowCol = tint.copy(alpha = 0.65f * op)
          val coreCol = Color.White.copy(alpha = 0.9f * op)
          drawLine(glowCol, Offset(bx, 0f), Offset(x1, h * 0.32f), strokeWidth = glowStroke, blendMode = composeBlend)
          drawLine(glowCol, Offset(x1, h * 0.32f), Offset(x2, h * 0.64f), strokeWidth = glowStroke, blendMode = composeBlend)
          drawLine(glowCol, Offset(x2, h * 0.64f), Offset(x3, h), strokeWidth = glowStroke, blendMode = composeBlend)
          drawLine(coreCol, Offset(bx, 0f), Offset(x1, h * 0.32f), strokeWidth = coreStroke, blendMode = composeBlend)
          drawLine(coreCol, Offset(x1, h * 0.32f), Offset(x2, h * 0.64f), strokeWidth = coreStroke, blendMode = composeBlend)
          drawLine(coreCol, Offset(x2, h * 0.64f), Offset(x3, h), strokeWidth = coreStroke, blendMode = composeBlend)
        }
      }
      OverlayLibraryCategory.DUST, OverlayLibraryCategory.PARTICLES, OverlayLibraryCategory.SNOW -> {
        val driftY = if (preset.category == OverlayLibraryCategory.SNOW) 0.4f else -0.14f
        for (i in 0 until 32) {
          val seed = i * 53 + 11
          val x = (((seed * 41 % 1000) / 1000f + sin(normT * 3f + i) * 0.04f + 1f) % 1f) * w
          val y = (((seed * 89 % 1000) / 1000f + normT * driftY + 4f) % 1f) * h
          val rad = (1.5f + (i % 4) * 1.0f).dp.toPx()
          drawCircle(
            color = tint.copy(alpha = (0.5f + (i % 3) * 0.15f) * op),
            radius = rad,
            center = Offset(x, y),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.RAIN -> {
        for (i in 0 until 36) {
          val seed = i * 61 + 7
          val x = ((seed * 37 % 1000) / 1000f) * w
          val y = (((seed * 83 % 1000) / 1000f + normT * 1.4f) % 1f) * h
          drawLine(
            color = tint.copy(alpha = 0.55f * op),
            start = Offset(x, y),
            end = Offset(x - 8.dp.toPx(), y + 26.dp.toPx()),
            strokeWidth = 1.4.dp.toPx(),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.ENERGY_AURAS -> {
        val pulse = 0.5f + 0.5f * sin(normT * 8f)
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(Color.Transparent, tint.copy(alpha = (0.45f + pulse * 0.25f) * op), Color.Transparent),
            center = Offset(w * 0.5f, h * 0.5f),
            radius = minOf(w, h) * 0.52f,
          ),
          radius = minOf(w, h) * 0.52f,
          center = Offset(w * 0.5f, h * 0.5f),
          blendMode = composeBlend,
        )
      }
      OverlayLibraryCategory.LENS_FLARES, OverlayLibraryCategory.LIGHT_LEAKS -> {
        val lx = w * (0.2f + 0.6f * ((normT * 0.4f) % 1f))
        val ly = h * 0.22f
        drawRect(
          brush = Brush.radialGradient(
            colors = listOf(tint.copy(alpha = 0.65f * op), Color.Transparent),
            center = Offset(lx, ly),
            radius = maxOf(w, h) * 0.68f,
          ),
          blendMode = composeBlend,
        )
        if (preset.category == OverlayLibraryCategory.LENS_FLARES) {
          drawRect(
            color = tint.copy(alpha = 0.45f * op),
            topLeft = Offset(0f, ly - 3.dp.toPx()),
            size = Size(w, 6.dp.toPx()),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.GLITCHES -> {
        for (band in 0..4) {
          val ty = h * (((0.12f + band * 0.19f + normT * 0.5f) % 0.92f))
          drawRect(
            color = tint.copy(alpha = 0.36f * op),
            topLeft = Offset(0f, ty),
            size = Size(w, (4 + band % 3 * 3).dp.toPx()),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.FILM_GRAIN -> {
        for (i in 0 until 45) {
          val rx = ((i * 71 + (normT * 1000).toInt()) % 997) / 997f * w
          val ry = ((i * 113 + (normT * 1300).toInt()) % 991) / 991f * h
          drawRect(
            color = tint.copy(alpha = 0.28f * op),
            topLeft = Offset(rx, ry),
            size = Size(2.dp.toPx(), 2.dp.toPx()),
            blendMode = composeBlend,
          )
        }
      }
      OverlayLibraryCategory.ANIME_EFFECTS -> {
        val cx = w * 0.5f
        val cy = h * 0.5f
        for (i in 0 until 28) {
          val angle = (i.toFloat() / 28f) * 2.0 * PI + normT * 0.7
          drawLine(
            color = tint.copy(alpha = 0.68f * op),
            start = Offset(cx + cos(angle).toFloat() * minOf(w, h) * 0.25f, cy + sin(angle).toFloat() * minOf(w, h) * 0.25f),
            end = Offset(cx + cos(angle).toFloat() * maxOf(w, h) * 0.85f, cy + sin(angle).toFloat() * maxOf(w, h) * 0.85f),
            strokeWidth = 2.dp.toPx(),
            blendMode = composeBlend,
          )
        }
      }
    }
  }
}

@Composable
fun MonitorInteractiveMaskOverlay(
  clip: TimelineClip,
  liveTickState: State<Long>,
  onUpdateMask: ((MaskPolygonConfig) -> MaskPolygonConfig) -> Unit,
  modifier: Modifier = Modifier,
) {
  val mask = clip.maskPolygon
  if (!mask.enabled && !mask.backgroundRemovalEnabled) return
  val relTick = (liveTickState.value - clip.timelineStartTicks).coerceAtLeast(0L)
  val eval = MaskEvaluator.evaluateMask(mask, relTick)

  var dragVertexIdx by remember { mutableIntStateOf(-1) }
  var boxStartNorm by remember { mutableStateOf<MaskPoint2D?>(null) }
  val outlinePath = remember { Path() }

  Canvas(
    modifier = modifier
      .fillMaxSize()
      .pointerInput(clip.id, mask.shapeMode) {
        detectTapGestures { pos ->
          val nx = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
          val ny = (pos.y / size.height.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
          if (mask.shapeMode == MaskShapeMode.PEN_BEZIER) {
            onUpdateMask { it.copy(enabled = true, points = it.points + MaskPoint2D(nx, ny)) }
          }
        }
      }
      .pointerInput(clip.id, mask.shapeMode) {
        detectDragGestures(
          onDragStart = { start ->
            val nx = (start.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
            val ny = (start.y / size.height.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
            when (mask.shapeMode) {
              MaskShapeMode.FREEHAND, MaskShapeMode.BRUSH -> {
                onUpdateMask { it.copy(enabled = true, points = listOf(MaskPoint2D(nx, ny))) }
              }
              MaskShapeMode.RECTANGLE, MaskShapeMode.ELLIPSE -> {
                dragVertexIdx = MaskEvaluator.nearestPointIndex(mask.points, nx, ny, 0.1f)
                boxStartNorm = MaskPoint2D(nx, ny)
              }
              MaskShapeMode.PEN_BEZIER -> {
                dragVertexIdx = MaskEvaluator.nearestPointIndex(mask.points, nx, ny, 0.1f)
              }
            }
          },
          onDrag = { change, _ ->
            change.consume()
            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.02f, 0.98f)
            when (mask.shapeMode) {
              MaskShapeMode.FREEHAND, MaskShapeMode.BRUSH -> {
                onUpdateMask {
                  val last = it.points.lastOrNull()
                  if (last == null || kotlin.math.hypot(last.x - nx, last.y - ny) > 0.02f) {
                    it.copy(points = (it.points + MaskPoint2D(nx, ny)).takeLast(48))
                  } else {
                    it
                  }
                }
              }
              MaskShapeMode.RECTANGLE, MaskShapeMode.ELLIPSE -> {
                val idx = dragVertexIdx
                if (idx >= 0) {
                  onUpdateMask { cfg ->
                    cfg.copy(points = cfg.points.mapIndexed { i, p -> if (i == idx) MaskPoint2D(nx, ny) else p })
                  }
                } else if (boxStartNorm != null) {
                  val pts = MaskEvaluator.boundingRectFromCornerDrag(
                    boxStartNorm!!,
                    MaskPoint2D(nx, ny),
                    mask.shapeMode == MaskShapeMode.ELLIPSE,
                  )
                  onUpdateMask { it.copy(points = pts) }
                }
              }
              MaskShapeMode.PEN_BEZIER -> {
                val idx = dragVertexIdx
                if (idx >= 0) {
                  onUpdateMask { cfg ->
                    cfg.copy(points = cfg.points.mapIndexed { i, p -> if (i == idx) MaskPoint2D(nx, ny) else p })
                  }
                }
              }
            }
          },
          onDragEnd = {
            dragVertexIdx = -1
            boxStartNorm = null
          },
        )
      },
  ) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas
    if (eval.points.size >= 3) {
      outlinePath.reset()
      eval.points.forEachIndexed { idx, p ->
        if (idx == 0) outlinePath.moveTo(p.x * w, p.y * h) else outlinePath.lineTo(p.x * w, p.y * h)
      }
      outlinePath.close()
      drawPath(outlinePath, color = VantaColors.AccentBlue.copy(alpha = 0.85f), style = Stroke(width = 2.dp.toPx()))
    }
    eval.points.forEach { p ->
      drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(p.x * w, p.y * h))
      drawCircle(color = VantaColors.AccentBlue, radius = 3.5.dp.toPx(), center = Offset(p.x * w, p.y * h))
    }
  }
}
