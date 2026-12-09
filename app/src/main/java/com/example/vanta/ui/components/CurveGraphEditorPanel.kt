package com.example.vanta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.InterpolationMode
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.PropertyKeyframe
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.engine.timeline.TimelineEngine
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class CurvePropertySpec(
  val prop: KeyframedProperty,
  val shortLabel: String,
  val minVal: Float,
  val maxVal: Float,
  val unit: String,
)

private val CurveProperties = listOf(
  CurvePropertySpec(KeyframedProperty.SCALE, "Scale", 0.2f, 3.0f, "x"),
  CurvePropertySpec(KeyframedProperty.POSITION_X, "Pos X", -400f, 400f, "px"),
  CurvePropertySpec(KeyframedProperty.POSITION_Y, "Pos Y", -400f, 400f, "px"),
  CurvePropertySpec(KeyframedProperty.ROTATION, "Rot", -180f, 180f, "°"),
  CurvePropertySpec(KeyframedProperty.OPACITY, "Opacity", 0f, 1f, ""),
  CurvePropertySpec(KeyframedProperty.EFFECT_INTENSITY, "FX Int", 0f, 1.5f, ""),
  CurvePropertySpec(KeyframedProperty.EXPOSURE, "Exp", -2f, 2f, "EV"),
  CurvePropertySpec(KeyframedProperty.CONTRAST, "Con", 0.2f, 2f, "x"),
  CurvePropertySpec(KeyframedProperty.SATURATION, "Sat", 0f, 2f, "x"),
  CurvePropertySpec(KeyframedProperty.CAMERA_ZOOM, "Cam Z", 0.4f, 3.0f, "x"),
  CurvePropertySpec(KeyframedProperty.CAMERA_PAN_X, "Cam X", -320f, 320f, "px"),
  CurvePropertySpec(KeyframedProperty.CAMERA_ROLL, "Cam Roll", -45f, 45f, "°"),
  CurvePropertySpec(KeyframedProperty.AUDIO_VOLUME, "Volume", -36f, 12f, "dB"),
)

private enum class GraphDragTarget { NONE, KEYFRAME, HANDLE_OUT, HANDLE_IN }

@Composable
fun CurveGraphEditorPanel(
  clip: TimelineClip?,
  playheadTicks: Long,
  selectedKeyframeId: String?,
  onSelectKeyframe: (String?) -> Unit,
  onToggleOrAddKeyframeAt: (KeyframedProperty, Long, Float) -> Unit,
  onMoveKeyframe: (String, Long, Float?) -> Unit,
  onUpdateKeyframeCurve: (
    keyframeId: String,
    interpolation: InterpolationMode?,
    handleInX: Float?,
    handleInY: Float?,
    handleOutX: Float?,
    handleOutY: Float?,
  ) -> Unit,
  onDuplicateKeyframe: (String) -> Unit,
  onDeleteKeyframe: (String) -> Unit,
  onCopyOrMoveKeyframeToProperty: (String, KeyframedProperty, Boolean) -> Unit,
  onOpenVelocitySpeedGraph: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  if (clip == null) {
    EmptyClipToolPrompt("Nerd Motion Curve Graph")
    return
  }

  var activeProperty by remember(clip.id) {
    val firstWithKf = CurveProperties.firstOrNull { spec ->
      clip.keyframes.any { it.property == spec.prop }
    }?.prop ?: KeyframedProperty.SCALE
    mutableStateOf(firstWithKf)
  }
  val spec = CurveProperties.firstOrNull { it.prop == activeProperty } ?: CurveProperties.first()
  val propKeyframes = remember(clip.id, clip.keyframes, activeProperty) {
    clip.keyframes.filter { it.property == activeProperty }.sortedBy { it.relativeTick }
  }
  val selectedKf = remember(propKeyframes, selectedKeyframeId) {
    propKeyframes.firstOrNull { it.id == selectedKeyframeId } ?: propKeyframes.firstOrNull()
  }

  var graphZoom by remember { mutableFloatStateOf(1f) }
  var graphPanNorm by remember { mutableFloatStateOf(0f) }
  var copyMenuOpen by remember { mutableStateOf(false) }

  val clipDur = clip.timelineDurationTicks.coerceAtLeast(1L)
  val maxPan = (1f - 1f / graphZoom).coerceAtLeast(0f)
  val viewStartNorm = graphPanNorm.coerceIn(0f, maxPan)
  val viewSpanNorm = (1f / graphZoom).coerceIn(0.25f, 1f)
  val playheadNorm = ((playheadTicks - clip.timelineStartTicks).toFloat() / clipDur.toFloat()).coerceIn(0f, 1f)
  val valRange = (spec.maxVal - spec.minVal).coerceAtLeast(0.01f)

  fun normToScreenX(norm: Float, width: Float): Float =
    ((norm - viewStartNorm) / viewSpanNorm) * width

  fun screenXToNorm(sx: Float, width: Float): Float =
    (viewStartNorm + (sx / width.coerceAtLeast(1f)) * viewSpanNorm).coerceIn(0f, 1f)

  fun valToScreenY(v: Float, height: Float): Float =
    height - (((v - spec.minVal) / valRange).coerceIn(0.02f, 0.98f) * height)

  fun screenYToVal(sy: Float, height: Float): Float =
    (spec.minVal + (1f - (sy / height.coerceAtLeast(1f))).coerceIn(0f, 1f) * valRange)

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(VantaColors.PanelSurface)
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Header Row + Property Zoom / Speed Graph Shortcut
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text(
          text = "CURVE GRAPH · ${spec.shortLabel.uppercase()}",
          style = VantaMonoSmallStyle,
          color = VantaColors.AccentBlue,
        )
        Text(
          text = "${propKeyframes.size} keyframes · Drag diamonds or Bézier handles",
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.SilverMuted,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onOpenVelocitySpeedGraph != null) {
          StudioChoiceChip("Speed Curve", false, onClick = onOpenVelocitySpeedGraph)
        }
        Row(
          modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.AccentBlue)
            .clickable {
              val currVal = TimelineEngine.evaluateBaseKeyframedValue(clip, activeProperty, playheadTicks)
              onToggleOrAddKeyframeAt(activeProperty, playheadTicks, currVal)
            }
            .padding(horizontal = 10.dp)
            .testTag("curve_graph_add_kf_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Toggle Keyframe at Playhead", tint = VantaColors.DeepInk, modifier = Modifier.size(14.dp))
          Text("KF", style = VantaMonoSmallStyle, color = VantaColors.DeepInk, fontWeight = FontWeight.Bold)
        }
      }
    }

    // Property Selector Chips
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      CurveProperties.forEach { pSpec ->
        val count = clip.keyframes.count { it.property == pSpec.prop }
        val active = pSpec.prop == activeProperty
        Row(
          modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) VantaColors.AccentBlue else VantaColors.ControlSurface)
            .border(1.dp, if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .clickable {
              activeProperty = pSpec.prop
              val firstKf = clip.keyframes.firstOrNull { it.property == pSpec.prop }
              onSelectKeyframe(firstKf?.id)
            }
            .padding(horizontal = 10.dp)
            .testTag("curve_prop_${pSpec.prop.name.lowercase()}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          if (count > 0) {
            Box(
              modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (active) VantaColors.DeepInk else VantaColors.KeyframeDiamond),
            )
          }
          Text(
            text = if (count > 0) "${pSpec.shortLabel} ($count)" else pSpec.shortLabel,
            style = VantaMonoSmallStyle,
            color = if (active) VantaColors.DeepInk else VantaColors.SilverPrimary,
          )
        }
      }
    }

    // Zoom & Pan controls
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Default.ZoomIn, contentDescription = "Graph Zoom", tint = VantaColors.SilverMuted, modifier = Modifier.size(16.dp))
      Slider(
        value = graphZoom,
        onValueChange = { z ->
          graphZoom = z
          graphPanNorm = graphPanNorm.coerceIn(0f, (1f - 1f / z).coerceAtLeast(0f))
        },
        valueRange = 1f..4f,
        modifier = Modifier.weight(1f).height(24.dp),
        colors = SliderDefaults.colors(
          thumbColor = VantaColors.AccentBlue,
          activeTrackColor = VantaColors.AccentBlue,
          inactiveTrackColor = VantaColors.ControlSurface,
        ),
      )
      Text("${(graphZoom * 100).roundToInt()}%", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      if (maxPan > 0.01f) {
        Slider(
          value = graphPanNorm,
          onValueChange = { graphPanNorm = it },
          valueRange = 0f..maxPan,
          modifier = Modifier.weight(0.75f).height(24.dp),
          colors = SliderDefaults.colors(
            thumbColor = VantaColors.SilverPrimary,
            activeTrackColor = VantaColors.SilverSecondary,
            inactiveTrackColor = VantaColors.ControlSurface,
          ),
        )
      }
    }

    // Interactive Curve Graph Canvas
    var dragTarget by remember { mutableStateOf(GraphDragTarget.NONE) }
    var dragKfId by remember { mutableStateOf<String?>(null) }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(176.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(VantaColors.AppBackground)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
        .pointerInput(clip.id, activeProperty, propKeyframes, viewStartNorm, viewSpanNorm) {
          detectTapGestures { offset ->
            val w = size.width.toFloat().coerceAtLeast(1f)
            val h = size.height.toFloat().coerceAtLeast(1f)
            val hit = propKeyframes.minByOrNull { kf ->
              val kx = normToScreenX(kf.relativeTick.toFloat() / clipDur.toFloat(), w)
              val ky = valToScreenY(kf.value, h)
              hypot(offset.x - kx, offset.y - ky)
            }
            val hitDist = hit?.let {
              val kx = normToScreenX(it.relativeTick.toFloat() / clipDur.toFloat(), w)
              val ky = valToScreenY(it.value, h)
              hypot(offset.x - kx, offset.y - ky)
            } ?: Float.MAX_VALUE

            if (hit != null && hitDist < 26.dp.toPx()) {
              onSelectKeyframe(hit.id)
            } else {
              val tapNorm = screenXToNorm(offset.x, w)
              val tapTick = clip.timelineStartTicks + (tapNorm * clipDur).toLong()
              val tapVal = screenYToVal(offset.y, h)
              onToggleOrAddKeyframeAt(activeProperty, tapTick, tapVal)
            }
          }
        }
        .pointerInput(clip.id, activeProperty, propKeyframes, selectedKf, viewStartNorm, viewSpanNorm) {
          detectDragGestures(
            onDragStart = { startOffset ->
              val w = size.width.toFloat().coerceAtLeast(1f)
              val h = size.height.toFloat().coerceAtLeast(1f)
              val tol = 28.dp.toPx()

              if (selectedKf != null) {
                val kx = normToScreenX(selectedKf.relativeTick.toFloat() / clipDur.toFloat(), w)
                val ky = valToScreenY(selectedKf.value, h)
                val outHx = normToScreenX((selectedKf.relativeTick.toFloat() / clipDur.toFloat()) + selectedKf.handleOutX * 0.25f, w)
                val outHy = (ky - selectedKf.handleOutY * h * 0.35f).coerceIn(4f, h - 4f)
                val inHx = normToScreenX((selectedKf.relativeTick.toFloat() / clipDur.toFloat()) - selectedKf.handleInX * 0.25f, w)
                val inHy = (ky - selectedKf.handleInY * h * 0.35f).coerceIn(4f, h - 4f)

                when {
                  hypot(startOffset.x - outHx, startOffset.y - outHy) < tol -> {
                    dragTarget = GraphDragTarget.HANDLE_OUT
                    dragKfId = selectedKf.id
                    return@detectDragGestures
                  }
                  hypot(startOffset.x - inHx, startOffset.y - inHy) < tol -> {
                    dragTarget = GraphDragTarget.HANDLE_IN
                    dragKfId = selectedKf.id
                    return@detectDragGestures
                  }
                }
              }

              val hit = propKeyframes.minByOrNull { kf ->
                val kx = normToScreenX(kf.relativeTick.toFloat() / clipDur.toFloat(), w)
                val ky = valToScreenY(kf.value, h)
                hypot(startOffset.x - kx, startOffset.y - ky)
              }
              if (hit != null) {
                val kx = normToScreenX(hit.relativeTick.toFloat() / clipDur.toFloat(), w)
                val ky = valToScreenY(hit.value, h)
                if (hypot(startOffset.x - kx, startOffset.y - ky) < tol) {
                  dragTarget = GraphDragTarget.KEYFRAME
                  dragKfId = hit.id
                  onSelectKeyframe(hit.id)
                  return@detectDragGestures
                }
              }
              dragTarget = GraphDragTarget.NONE
              dragKfId = null
            },
            onDrag = { change, _ ->
              val targetId = dragKfId ?: return@detectDragGestures
              val kf = propKeyframes.firstOrNull { it.id == targetId } ?: return@detectDragGestures
              change.consume()
              val w = size.width.toFloat().coerceAtLeast(1f)
              val h = size.height.toFloat().coerceAtLeast(1f)
              when (dragTarget) {
                GraphDragTarget.KEYFRAME -> {
                  val newNorm = screenXToNorm(change.position.x, w)
                  val newTick = (newNorm * clipDur).toLong().coerceIn(0L, clipDur)
                  val newVal = screenYToVal(change.position.y, h)
                  onMoveKeyframe(kf.id, newTick, newVal)
                }
                GraphDragTarget.HANDLE_OUT -> {
                  val kxNorm = kf.relativeTick.toFloat() / clipDur.toFloat()
                  val ky = valToScreenY(kf.value, h)
                  val hxNorm = screenXToNorm(change.position.x, w)
                  val outX = ((hxNorm - kxNorm) / 0.25f).coerceIn(0.05f, 1f)
                  val outY = ((ky - change.position.y) / (h * 0.35f)).coerceIn(-1.5f, 1.5f)
                  onUpdateKeyframeCurve(kf.id, InterpolationMode.BEZIER, null, null, outX, outY)
                }
                GraphDragTarget.HANDLE_IN -> {
                  val kxNorm = kf.relativeTick.toFloat() / clipDur.toFloat()
                  val ky = valToScreenY(kf.value, h)
                  val hxNorm = screenXToNorm(change.position.x, w)
                  val inX = ((kxNorm - hxNorm) / 0.25f).coerceIn(0.05f, 1f)
                  val inY = ((ky - change.position.y) / (h * 0.35f)).coerceIn(-1.5f, 1.5f)
                  onUpdateKeyframeCurve(kf.id, InterpolationMode.BEZIER, inX, inY, null, null)
                }
                GraphDragTarget.NONE -> Unit
              }
            },
            onDragEnd = { dragTarget = GraphDragTarget.NONE },
            onDragCancel = { dragTarget = GraphDragTarget.NONE },
          )
        }
        .testTag("curve_graph_canvas"),
    ) {
      Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@Canvas

        // Background Grid (4 horizontal, 5 vertical lines)
        for (i in 1..3) {
          val gy = h * (i / 4f)
          drawLine(VantaColors.HairlineBorder.copy(alpha = 0.45f), Offset(0f, gy), Offset(w, gy), strokeWidth = 0.8.dp.toPx())
        }
        for (i in 1..4) {
          val gx = w * (i / 5f)
          drawLine(VantaColors.HairlineBorder.copy(alpha = 0.35f), Offset(gx, 0f), Offset(gx, h), strokeWidth = 0.8.dp.toPx())
        }

        // Playhead vertical needle
        if (playheadNorm in viewStartNorm..(viewStartNorm + viewSpanNorm)) {
          val px = normToScreenX(playheadNorm, w)
          drawLine(VantaColors.PlayheadNeedle, Offset(px, 0f), Offset(px, h), strokeWidth = 1.6.dp.toPx())
        }

        // Sampled mathematical animation curve (exact match with TimelineEngine preview & export)
        val path = Path()
        val segments = 72
        for (i in 0..segments) {
          val frac = i.toFloat() / segments.toFloat()
          val sampleNorm = (viewStartNorm + frac * viewSpanNorm).coerceIn(0f, 1f)
          val sampleTick = clip.timelineStartTicks + (sampleNorm * clipDur).toLong()
          val v = TimelineEngine.evaluateBaseKeyframedValue(clip, activeProperty, sampleTick)
          val sx = frac * w
          val sy = valToScreenY(v, h)
          if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
        }
        drawPath(path, color = VantaColors.AccentBlue, style = Stroke(width = 2.4.dp.toPx()))

        // Keyframe diamonds & interactive Bezier handles
        propKeyframes.forEach { kf ->
          val kNorm = kf.relativeTick.toFloat() / clipDur.toFloat()
          if (kNorm in (viewStartNorm - 0.05f)..(viewStartNorm + viewSpanNorm + 0.05f)) {
            val kx = normToScreenX(kNorm, w)
            val ky = valToScreenY(kf.value, h)
            val isSel = selectedKf?.id == kf.id

            if (isSel) {
              val outHx = normToScreenX(kNorm + kf.handleOutX * 0.25f, w).coerceIn(0f, w)
              val outHy = (ky - kf.handleOutY * h * 0.35f).coerceIn(4f, h - 4f)
              val inHx = normToScreenX(kNorm - kf.handleInX * 0.25f, w).coerceIn(0f, w)
              val inHy = (ky - kf.handleInY * h * 0.35f).coerceIn(4f, h - 4f)

              drawLine(VantaColors.SilverSecondary.copy(alpha = 0.7f), Offset(kx, ky), Offset(outHx, outHy), strokeWidth = 1.2.dp.toPx())
              drawLine(VantaColors.SilverSecondary.copy(alpha = 0.7f), Offset(kx, ky), Offset(inHx, inHy), strokeWidth = 1.2.dp.toPx())
              drawCircle(VantaColors.SavedGreen, radius = 5.dp.toPx(), center = Offset(outHx, outHy))
              drawCircle(VantaColors.MarkerAmber, radius = 5.dp.toPx(), center = Offset(inHx, inHy))
            }

            val r = (if (isSel) 7f else 5.5f).dp.toPx()
            val diamond = Path().apply {
              moveTo(kx, ky - r)
              lineTo(kx + r, ky)
              lineTo(kx, ky + r)
              lineTo(kx - r, ky)
              close()
            }
            drawPath(diamond, color = if (isSel) VantaColors.AccentBlue else VantaColors.KeyframeDiamond)
            drawPath(diamond, color = Color.White, style = Stroke(width = 1.2.dp.toPx()))
          }
        }
      }

      Text(
        text = "%.2f..%.2f %s".format(spec.minVal, spec.maxVal, spec.unit).trim(),
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
      )
    }

    // Selected Keyframe Easing & Actions
    if (selectedKf != null) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.StudioCanvas)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "KF · %.2f%s @ ${selectedKf.relativeTick / 1000}ms".format(selectedKf.value, spec.unit),
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverPrimary,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box {
              IconButton(onClick = { copyMenuOpen = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate or Copy Keyframe", tint = VantaColors.AccentBlue, modifier = Modifier.size(16.dp))
              }
              DropdownMenu(
                expanded = copyMenuOpen,
                onDismissRequest = { copyMenuOpen = false },
                modifier = Modifier.background(VantaColors.PanelHeader).border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
              ) {
                DropdownMenuItem(
                  text = { Text("Duplicate Keyframe (+1 frame)", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
                  onClick = { copyMenuOpen = false; onDuplicateKeyframe(selectedKf.id) },
                )
                CurveProperties.filter { it.prop != activeProperty }.take(5).forEach { target ->
                  DropdownMenuItem(
                    text = { Text("Copy Curve to ${target.shortLabel}", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary) },
                    onClick = {
                      copyMenuOpen = false
                      onCopyOrMoveKeyframeToProperty(selectedKf.id, target.prop, true)
                    },
                  )
                }
              }
            }
            IconButton(
              onClick = { onDeleteKeyframe(selectedKf.id) },
              modifier = Modifier.size(34.dp).testTag("curve_delete_kf_button"),
            ) {
              Icon(Icons.Default.Delete, contentDescription = "Delete Keyframe", tint = VantaColors.WarningRed, modifier = Modifier.size(16.dp))
            }
          }
        }

        // Interpolation Modes (Linear, Ease In, Ease Out, Ease In-Out, Hold, Custom Bezier)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          InterpolationMode.entries.forEach { mode ->
            StudioChoiceChip(
              label = mode.label,
              selected = selectedKf.interpolation == mode,
              modifier = Modifier.testTag("curve_easing_${mode.name.lowercase()}"),
              onClick = { onUpdateKeyframeCurve(selectedKf.id, mode, null, null, null, null) },
            )
          }
        }

        // Quick Custom Bezier Tangents
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          StudioChoiceChip("Snap In", false) {
            onUpdateKeyframeCurve(selectedKf.id, InterpolationMode.BEZIER, 0.25f, 0.0f, 0.12f, 1.0f)
          }
          StudioChoiceChip("Silk Out", false) {
            onUpdateKeyframeCurve(selectedKf.id, InterpolationMode.BEZIER, 0.15f, 1.0f, 0.85f, 1.0f)
          }
          StudioChoiceChip("Elastic Punch", false) {
            onUpdateKeyframeCurve(selectedKf.id, InterpolationMode.BEZIER, 0.25f, 1.35f, 0.35f, 0.0f)
          }
        }
      }
    }
  }
}
