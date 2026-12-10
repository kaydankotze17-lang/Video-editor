package com.example.vanta.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.ui.theme.VantaMonoTimecodeStyle
import com.example.vanta.core.model.AnimeCaptionStyle
import com.example.vanta.core.model.AnimeParticleTheme
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.ColorAdjustments
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.PreviewResolution
import com.example.vanta.core.model.RippleSettings
import com.example.vanta.core.time.Timebase
import com.example.vanta.engine.anime.EvaluatedAnimeFrame
import com.example.vanta.engine.camera.CameraEngine
import com.example.vanta.engine.camera.EvaluatedCameraFrame
import com.example.vanta.engine.nodes.NodeCompositorEngine
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.CameraMovementPreset
import com.example.vanta.core.model.ClipEffectItem
import com.example.vanta.core.model.ClipTransform
import com.example.vanta.core.model.EvaluatedClipState
import com.example.vanta.core.model.KeyframedProperty
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TimelineMarker
import com.example.vanta.core.model.TimelineTrack
import com.example.vanta.core.time.RationalRate
import com.example.vanta.engine.anime.TikTokAnimeEngine
import com.example.vanta.engine.fx.VantaFxStackEvaluator
import com.example.vanta.engine.timeline.TimelineEngine
import kotlinx.coroutines.flow.StateFlow

@OptIn(UnstableApi::class)
@Composable
fun ProgramMonitorPanel(
  state: VantaStudioUiState,
  livePlayheadFlow: StateFlow<Long>,
  videoPlayer: Player,
  onTogglePlayPause: () -> Unit,
  onStepFrames: (Int) -> Unit,
  onJumpEditPoint: (Boolean) -> Unit = {},
  onToggleLoop: () -> Unit = {},
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onToggleMonitorExpanded: () -> Unit,
  onUpdateCompareSplit: (Float) -> Unit = {},
  onUpdatePerspectiveWarp: ((com.example.vanta.core.model.PerspectiveWarpConfig) -> com.example.vanta.core.model.PerspectiveWarpConfig) -> Unit = {},
  onBeginGestureTransform: () -> Unit = {},
  onGestureTransform: (deltaX: Float, deltaY: Float, scaleFactor: Float, rotationDeltaDeg: Float) -> Unit = { _, _, _, _ -> },
  onEndGestureTransform: () -> Unit = {},
  onToggleQuickKeyframeMain: () -> Unit = {},
  onToggleQuickKeyframePosition: () -> Unit = {},
  onToggleQuickKeyframeProperty: (KeyframedProperty) -> Unit = {},
  onJumpAdjacentKeyframe: (Boolean) -> Unit = {},
  onCancelReverseBuild: () -> Unit = {},
  onUpdateMask: ((com.example.vanta.core.model.MaskPolygonConfig) -> com.example.vanta.core.model.MaskPolygonConfig) -> Unit = {},
  showInteractiveMaskHandles: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val seq = state.project.activeSequence
  val visualStack = state.activeVisualStack
  val visualState = state.activeVisualState
  val primaryVideoClipId = visualStack.lastOrNull { it.asset?.type == MediaType.VIDEO }?.clip?.id
  val aspectRatio = (seq.width.toFloat() / seq.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.4f)
  val liveTickState = livePlayheadFlow.collectAsStateWithLifecycle()
  var showQuickKeyframeBar by remember { mutableStateOf(false) }
  var isMonitorGesturing by remember { mutableStateOf(false) }
  val latestOnBeginGesture by rememberUpdatedState(onBeginGestureTransform)
  val latestOnGesture by rememberUpdatedState(onGestureTransform)
  val latestOnEndGesture by rememberUpdatedState(onEndGestureTransform)

  Column(
    modifier = modifier.background(VantaColors.AppBackground),
  ) {
    // Large Unobstructed Studio Video Viewport
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(VantaColors.AppBackground)
        .padding(horizontal = 4.dp, vertical = 0.dp),
      contentAlignment = Alignment.Center,
    ) {
      val viewportShape = RoundedCornerShape(2.dp)
      Box(
        modifier = Modifier
          .aspectRatio(aspectRatio)
          .fillMaxSize()
          .clip(viewportShape)
          .background(VantaColors.MonitorBackdrop)
          .then(
            if (state.primarySelectedClip != null) {
              Modifier.border(
                width = if (isMonitorGesturing) 1.6.dp else 1.dp,
                color = VantaColors.CyanAccent.copy(alpha = if (isMonitorGesturing) 0.95f else 0.72f),
                shape = viewportShape,
              )
            } else {
              Modifier
            },
          )
          .clipToBounds(),
        contentAlignment = Alignment.Center,
      ) {
        if (visualStack.isNotEmpty()) {
          val applyFx = !state.beforeAfterEnabled && state.pro.compareMode != com.example.vanta.core.model.BeforeAfterMode.TOGGLE
          val resScale = state.previewResolution.scaleFactor
          val topLayerId = visualStack.last().clip.id
          val canGestureSelected = state.primarySelectedClip != null &&
            !showInteractiveMaskHandles &&
            !state.pro.showPerspectiveHandles

          if (canGestureSelected) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .testTag("monitor_transform_gesture_surface")
                .pointerInput(state.primarySelectedClip?.id) {
                  awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = true)
                    var started = false
                    val touchSlop = viewConfiguration.touchSlop
                    var totalTravel = 0f
                    var lastCentroid = firstDown.position
                    do {
                      val event = awaitPointerEvent()
                      val anyConsumed = event.changes.any { it.isConsumed }
                      if (anyConsumed) break
                      val pressed = event.changes.filter { it.pressed }
                      if (pressed.isEmpty()) break
                      val pan = event.calculatePan()
                      val zoom = event.calculateZoom()
                      val rot = event.calculateRotation()
                      val curCentroid = pressed.fold(Offset.Zero) { acc, c -> acc + c.position } / pressed.size.toFloat()
                      totalTravel += (curCentroid - lastCentroid).getDistance() + abs(zoom - 1f) * 120f + abs(rot) * 2f
                      lastCentroid = curCentroid
                      if (!started && (pressed.size >= 2 || totalTravel > touchSlop)) {
                        started = true
                        isMonitorGesturing = true
                        latestOnBeginGesture()
                      }
                      if (started) {
                        event.changes.forEach { it.consume() }
                        if (abs(pan.x) > 0.05f || abs(pan.y) > 0.05f || abs(zoom - 1f) > 0.001f || abs(rot) > 0.05f) {
                          latestOnGesture(pan.x, pan.y, zoom, rot)
                        }
                      }
                    } while (event.changes.any { it.pressed })
                    if (started) {
                      isMonitorGesturing = false
                      latestOnEndGesture()
                    }
                  }
                },
            )
          }

          visualStack.forEach { layerState ->
            androidx.compose.runtime.key(layerState.clip.id) {
              MonitorCompositeLayer(
                state = state,
                layerState = layerState,
                isPrimaryVideoSurface = layerState.clip.id == primaryVideoClipId,
                isTopmostLayer = layerState.clip.id == topLayerId,
                applyFx = applyFx,
                videoPlayer = videoPlayer,
                liveTickState = liveTickState,
                livePlayheadFlow = livePlayheadFlow,
                onUpdateCompareSplit = onUpdateCompareSplit,
                onUpdatePerspectiveWarp = onUpdatePerspectiveWarp,
                onUpdateMask = onUpdateMask,
                showInteractiveMaskHandles = showInteractiveMaskHandles,
              )
            }
          }

          if (isMonitorGesturing && state.primarySelectedClip != null) {
            val selClip = state.primarySelectedClip!!
            val tick = liveTickState.value
            val curX = TimelineEngine.evaluateBaseKeyframedValue(selClip, KeyframedProperty.POSITION_X, tick)
            val curY = TimelineEngine.evaluateBaseKeyframedValue(selClip, KeyframedProperty.POSITION_Y, tick)
            val curScale = TimelineEngine.evaluateBaseKeyframedValue(selClip, KeyframedProperty.SCALE, tick)
            val curRot = TimelineEngine.evaluateBaseKeyframedValue(selClip, KeyframedProperty.ROTATION, tick)
            Canvas(modifier = Modifier.fillMaxSize()) {
              if (abs(curX) < 12f) {
                drawLine(
                  color = VantaColors.CyanAccent.copy(alpha = 0.85f),
                  start = Offset(size.width / 2f, 0f),
                  end = Offset(size.width / 2f, size.height),
                  strokeWidth = 1.dp.toPx(),
                )
              }
              if (abs(curY) < 12f) {
                drawLine(
                  color = VantaColors.CyanAccent.copy(alpha = 0.85f),
                  start = Offset(0f, size.height / 2f),
                  end = Offset(size.width, size.height / 2f),
                  strokeWidth = 1.dp.toPx(),
                )
              }
            }
            Text(
              text = "X:${curX.toInt()} Y:${curY.toInt()} · ${"%.2f".format(curScale)}x · ${curRot.toInt()}°",
              style = VantaMonoSmallStyle,
              color = Color.White,
              modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 6.dp)
                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                .border(0.8.dp, VantaColors.CyanAccent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("monitor_transform_hud"),
            )
          }

          if (resScale < 1.0f) {
            Text(
              text = "PROXY ${state.previewResolution.label}",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(VantaColors.AppBackground.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                .padding(horizontal = 4.dp, vertical = 2.dp),
            )
          }

          if (state.beforeAfterEnabled) {
            Text(
              text = "BEFORE (BYPASS)",
              style = VantaMonoSmallStyle,
              color = VantaColors.MarkerAmber,
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .background(VantaColors.AppBackground.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                .border(1.dp, VantaColors.MarkerAmber.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp),
            )
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = if (state.project.mediaPool.isEmpty()) "No media yet" else "Empty gap",
              style = MaterialTheme.typography.titleSmall,
              color = VantaColors.SilverSecondary,
            )
            Text(
              text = if (state.project.mediaPool.isEmpty()) {
                "Tap + below to add a video or photo"
              } else {
                "Scrub to a clip on the timeline"
              },
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverMuted,
            )
          }
        }

        if (state.isBuildingReverseVideo) {
          val pct = (state.reverseBuildProgress * 100f).toInt().coerceIn(0, 100)
          Row(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 6.dp)
              .background(VantaColors.AppBackground.copy(alpha = 0.9f), RoundedCornerShape(999.dp))
              .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.7f), RoundedCornerShape(999.dp))
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("reverse_proxy_progress_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Building smooth reverse… $pct%",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverPrimary,
            )
            Text(
              text = "Cancel",
              style = VantaMonoSmallStyle,
              color = VantaColors.MarkerAmber,
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onCancelReverseBuild)
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .testTag("reverse_proxy_cancel"),
            )
          }
        }

        if (state.showSafeGuides) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas
            // 90% Action Safe & 80% Title Safe
            drawRect(
              color = Color.White.copy(alpha = 0.25f),
              topLeft = Offset(w * 0.05f, h * 0.05f),
              size = Size(w * 0.9f, h * 0.9f),
              style = Stroke(1.dp.toPx()),
            )
            drawRect(
              color = VantaColors.AccentBlue.copy(alpha = 0.35f),
              topLeft = Offset(w * 0.1f, h * 0.1f),
              size = Size(w * 0.8f, h * 0.8f),
              style = Stroke(1.dp.toPx()),
            )
            drawLine(
              color = Color.White.copy(alpha = 0.2f),
              start = Offset(w / 2f, 0f),
              end = Offset(w / 2f, h),
              strokeWidth = 1f,
            )
            drawLine(
              color = Color.White.copy(alpha = 0.2f),
              start = Offset(0f, h / 2f),
              end = Offset(w, h / 2f),
              strokeWidth = 1f,
            )
          }
        }
      }
    }

    // Clean CapCut Transport Row ([Expand] · Play/Pause · [◇+] [Compare] [Undo] [Redo])
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
        .background(VantaColors.AppBackground)
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      // Left: Expand toggle only (timecode sits cleanly in the ruler below)
      IconButton(
        onClick = onToggleMonitorExpanded,
        modifier = Modifier.size(34.dp).testTag("monitor_expand_toggle"),
      ) {
        Icon(
          if (state.isMonitorExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
          contentDescription = if (state.isMonitorExpanded) "Shrink Monitor" else "Expand Monitor",
          tint = if (state.isMonitorExpanded) VantaColors.CyanAccent else VantaColors.SilverPrimary,
          modifier = Modifier.size(18.dp),
        )
      }

      // Center: Clean Play/Pause (with frame steps shown in Advanced mode)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (state.difficultyMode == com.example.vanta.core.model.StudioDifficultyMode.ADVANCED) {
          IconButton(
            onClick = { onStepFrames(-1) },
            modifier = Modifier.size(28.dp).testTag("transport_step_back"),
          ) {
            Icon(Icons.Default.ChevronLeft, contentDescription = "Previous Frame", tint = VantaColors.SilverSecondary, modifier = Modifier.size(18.dp))
          }
        }

        val playTint by animateColorAsState(
          targetValue = if (state.isPlaying) VantaColors.CyanAccent else VantaColors.SilverPrimary,
          animationSpec = tween(150),
          label = "play_btn_tint",
        )
        val playScale by animateFloatAsState(
          targetValue = if (state.isPlaying) 1.08f else 1.0f,
          animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
          label = "play_btn_scale",
        )
        IconButton(
          onClick = onTogglePlayPause,
          modifier = Modifier
            .size(36.dp)
            .scale(playScale)
            .testTag("transport_play_pause"),
        ) {
          AnimatedContent(
            targetState = state.isPlaying,
            transitionSpec = {
              (fadeIn(tween(120)) + scaleIn(initialScale = 0.85f)) togetherWith
                (fadeOut(tween(100)) + scaleOut(targetScale = 0.85f))
            },
            label = "play_pause_icon",
          ) { playing ->
            Icon(
              imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
              contentDescription = if (playing) "Pause" else "Play",
              tint = playTint,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        if (state.difficultyMode == com.example.vanta.core.model.StudioDifficultyMode.ADVANCED) {
          IconButton(
            onClick = { onStepFrames(1) },
            modifier = Modifier.size(28.dp).testTag("transport_step_fwd"),
          ) {
            Icon(Icons.Default.ChevronRight, contentDescription = "Next Frame", tint = VantaColors.SilverSecondary, modifier = Modifier.size(18.dp))
          }
        }
      }

      // Right: [◇+] Keyframe toggle · Compare · Undo · Redo
      val selectedClip = state.primarySelectedClip
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (selectedClip != null) {
          val hasKfHere = TimelineEngine.hasAnyKeyframeAtTick(
            selectedClip,
            liveTickState.value,
            seq.frameRate,
          )
          IconButton(
            onClick = {
              onToggleQuickKeyframeMain()
              showQuickKeyframeBar = true
            },
            modifier = Modifier.size(34.dp).testTag("qk_strip_toggle"),
          ) {
            KeyframePlusTransportGlyph(
              active = showQuickKeyframeBar,
              hasKeyframesHere = hasKfHere,
            )
          }
        } else {
          IconButton(
            onClick = onToggleBeforeAfter,
            modifier = Modifier.size(32.dp).testTag("before_after_toggle"),
          ) {
            Icon(
              Icons.Default.Compare,
              contentDescription = "Compare Raw vs FX",
              tint = if (state.beforeAfterEnabled) VantaColors.CyanAccent else VantaColors.SilverSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        if (selectedClip != null && state.difficultyMode != com.example.vanta.core.model.StudioDifficultyMode.EASY) {
          IconButton(
            onClick = onToggleBeforeAfter,
            modifier = Modifier.size(28.dp).testTag("before_after_toggle"),
          ) {
            Icon(
              Icons.Default.Compare,
              contentDescription = "Compare Raw vs FX",
              tint = if (state.beforeAfterEnabled) VantaColors.CyanAccent else VantaColors.SilverMuted,
              modifier = Modifier.size(15.dp),
            )
          }
        }

        IconButton(
          onClick = onUndo,
          enabled = state.canUndo,
          modifier = Modifier.size(32.dp).testTag("top_undo_button"),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Undo,
            contentDescription = "Undo",
            tint = if (state.canUndo) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.3f),
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(
          onClick = onRedo,
          enabled = state.canRedo,
          modifier = Modifier.size(32.dp).testTag("top_redo_button"),
        ) {
          Icon(
            Icons.AutoMirrored.Filled.Redo,
            contentDescription = "Redo",
            tint = if (state.canRedo) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.3f),
            modifier = Modifier.size(18.dp),
          )
        }
        if (state.difficultyMode == com.example.vanta.core.model.StudioDifficultyMode.ADVANCED) {
          IconButton(
            onClick = onToggleLoop,
            modifier = Modifier.size(28.dp).testTag("transport_loop_toggle"),
          ) {
            Icon(
              Icons.Default.Repeat,
              contentDescription = "Loop Sequence",
              tint = if (state.isLoopEnabled) VantaColors.CyanAccent else VantaColors.SilverMuted,
              modifier = Modifier.size(15.dp),
            )
          }
        }
      }
    }

    // Collapsible Quick Keyframe Strip (hidden by default to maximize viewport & timeline like CapCut)
    if (state.primarySelectedClip != null &&
      (showQuickKeyframeBar || state.difficultyMode == com.example.vanta.core.model.StudioDifficultyMode.ADVANCED)
    ) {
      HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)
      QuickKeyframeToolbar(
        targetClip = state.primarySelectedClip,
        liveTickState = liveTickState,
        frameRate = seq.frameRate,
        onToggleMain = onToggleQuickKeyframeMain,
        onTogglePosition = onToggleQuickKeyframePosition,
        onToggleProperty = onToggleQuickKeyframeProperty,
        onJumpAdjacent = onJumpAdjacentKeyframe,
      )
    }
  }
}

@OptIn(UnstableApi::class)
@Composable
private fun MonitorCompositeLayer(
  state: VantaStudioUiState,
  layerState: EvaluatedClipState,
  isPrimaryVideoSurface: Boolean,
  isTopmostLayer: Boolean,
  applyFx: Boolean,
  videoPlayer: Player,
  liveTickState: State<Long>,
  livePlayheadFlow: StateFlow<Long>,
  onUpdateCompareSplit: (Float) -> Unit,
  onUpdatePerspectiveWarp: ((com.example.vanta.core.model.PerspectiveWarpConfig) -> com.example.vanta.core.model.PerspectiveWarpConfig) -> Unit,
  onUpdateMask: ((com.example.vanta.core.model.MaskPolygonConfig) -> com.example.vanta.core.model.MaskPolygonConfig) -> Unit,
  showInteractiveMaskHandles: Boolean,
) {
  val seq = state.project.activeSequence
  val clip = layerState.clip
  val asset = layerState.asset ?: return
  val compiledFx = remember(clip.id, clip.effects, clip.nodeGraph) {
    if (applyFx) NodeCompositorEngine.compileGraphToEffects(clip) else emptyList()
  }
  val hasParent = clip.parentClipId != null
  val hasDynamicAnim = remember(
    clip.id, clip.keyframes, clip.camera, clip.animeFx, clip.nodeGraph,
    clip.creativeFx, clip.visualComp, clip.physics, compiledFx, hasParent,
  ) {
    hasParent ||
      clip.keyframes.isNotEmpty() ||
      clip.camera.preset != CameraMovementPreset.NONE ||
      clip.camera.shakeIntensity > 0f ||
      clip.animeFx.introTransition != AnimeTransitionStyle.NONE ||
      clip.animeFx.beatPulseStrength > 0f ||
      clip.animeFx.impactInvert > 0f ||
      clip.creativeFx.zoom3d.enabled ||
      clip.creativeFx.autoShake.enabled ||
      clip.creativeFx.autoParallax.enabled ||
      clip.creativeFx.impactStudio.enabled ||
      clip.visualComp.filmGateWeaveEnabled ||
      clip.physics.rigidBodyEnabled ||
      clip.physics.springEnabled ||
      clip.physics.pathDeformEnabled ||
      clip.physics.meshWarpEnabled ||
      clip.physics.liquidMorphEnabled ||
      clip.physics.preset != com.example.vanta.core.model.PhysicsPreset.NONE ||
      clip.characterImpact.enabled ||
      !clip.overlayPresetId.isNullOrBlank() ||
      clip.maskPolygon.keyframes.isNotEmpty() ||
      compiledFx.any { it.isEnabled } ||
      clip.nodeGraph.nodes.size > 2
  }
  val density = LocalDensity.current.density
  val staticTr = if (applyFx) layerState.transform else ClipTransform()
  val staticCam = if (applyFx) {
    CameraEngine.evaluate(
      clip.camera,
      ((state.playheadTicks - clip.timelineStartTicks).toFloat() /
        clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
      clip.speed,
    )
  } else {
    EvaluatedCameraFrame()
  }
  val staticNode = if (applyFx) layerState.nodeFrame else com.example.vanta.engine.nodes.EvaluatedNodeFrame()
  val col = if (applyFx) layerState.color else ColorAdjustments()

  val hasMaskClip = applyFx && (clip.maskPolygon.enabled || clip.maskPolygon.backgroundRemovalEnabled)
  val maskShape = remember(clip.id, clip.maskPolygon, hasMaskClip) {
    if (hasMaskClip) {
      DynamicMaskPolygonShape(clip.maskPolygon, clip.timelineStartTicks) { liveTickState.value }
    } else {
      null
    }
  }
  val layerMod = Modifier
    .fillMaxSize()
    .then(if (maskShape != null) Modifier.clip(maskShape) else Modifier)
    .graphicsLayer {
      if (!applyFx) {
        translationX = 0f
        translationY = 0f
        scaleX = 1f
        scaleY = 1f
        rotationZ = 0f
        rotationX = 0f
        rotationY = 0f
        alpha = 1f
      } else if (!hasDynamicAnim) {
        transformOrigin = TransformOrigin(staticNode.anchorX, staticNode.anchorY)
        translationX = staticTr.positionX
        translationY = staticTr.positionY
        scaleX = staticTr.scale
        scaleY = staticTr.scale
        rotationZ = staticTr.rotationDeg
        rotationX = (staticCam.pitchXDeg + staticNode.pitchXDeg).coerceIn(-65f, 65f)
        rotationY = (staticCam.yawYDeg + staticNode.yawYDeg).coerceIn(-65f, 65f)
        cameraDistance = (14f / staticNode.perspectiveScale.coerceIn(0.4f, 2.2f)) * density
        alpha = staticTr.opacity
      } else {
        val tick = liveTickState.value
        val eval = if (hasParent) {
          TimelineEngine.evaluateActiveVisualStack(state.project, tick)
            .firstOrNull { it.clip.id == clip.id }
            ?: TimelineEngine.evaluateClip(clip, asset, layerState.track, tick, asset.waveformPeaks, seq.markers)
        } else {
          TimelineEngine.evaluateClip(
            clip = clip,
            asset = asset,
            track = layerState.track,
            timelineTick = tick,
            waveformPeaks = asset.waveformPeaks,
            markers = seq.markers,
          )
        }
        val normT = ((tick - clip.timelineStartTicks).toFloat() /
          clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val cam = CameraEngine.evaluate(clip.camera, normT, clip.speed)
        val cfx = com.example.vanta.engine.fx.CreativeFxEngine.evaluate(clip, normT, seq.markers)
        val nmComp = com.example.vanta.engine.fx.VisualCompositionEngine.evaluateFrame(clip, tick)
        val phys = nmComp.physics
        val nf = eval.nodeFrame
        val tr = eval.transform
        transformOrigin = TransformOrigin(nf.anchorX, nf.anchorY)
        translationX = tr.positionX + cfx.translateX + nmComp.gateWeaveOffsetX + phys.offsetXNorm * size.width
        translationY = tr.positionY + cfx.translateY + nmComp.gateWeaveOffsetY + phys.offsetYNorm * size.height
        scaleX = (tr.scale * cfx.scaleX * phys.scaleX).coerceIn(0.1f, 6f)
        scaleY = (tr.scale * cfx.scaleY * phys.scaleY).coerceIn(0.1f, 6f)
        rotationZ = tr.rotationDeg + cfx.rotationDeg + nmComp.gateWeaveRollDeg + phys.rotationDeg
        rotationX = (cam.pitchXDeg + nf.pitchXDeg + (if (clip.creativeFx.zoom3d.enabled) clip.creativeFx.zoom3d.pitchDeg else 0f)).coerceIn(-65f, 65f)
        rotationY = (cam.yawYDeg + nf.yawYDeg + (if (clip.creativeFx.zoom3d.enabled) clip.creativeFx.zoom3d.yawDeg else 0f)).coerceIn(-65f, 65f)
        cameraDistance = (14f / nf.perspectiveScale.coerceIn(0.4f, 2.2f)) * density
        alpha = tr.opacity
      }
    }

  val hasDynamicColor = remember(clip.id, clip.keyframes, clip.effects, clip.nodeGraph) {
    clip.keyframes.any {
      it.property == KeyframedProperty.EXPOSURE ||
        it.property == KeyframedProperty.CONTRAST ||
        it.property == KeyframedProperty.SATURATION
    } || clip.effects.any { it.isEnabled } || clip.nodeGraph.nodes.size > 2
  }

  Box(modifier = Modifier.fillMaxSize()) {
    when (asset.type) {
      MediaType.VIDEO -> {
        if (isPrimaryVideoSurface) {
          PlayerSurface(
            player = videoPlayer,
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            modifier = layerMod,
          )
        } else {
          // Underlying secondary video track renders a proxy thumbnail beneath the active hardware player layer
          AsyncImage(
            model = asset.uriString.toUri(),
            contentDescription = clip.label,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.colorMatrix(buildColorMatrix(col)),
            modifier = layerMod,
          )
        }
        if (applyFx && isPrimaryVideoSurface) {
          LiveVideoColorPreviewOverlay(
            clip = clip,
            asset = asset,
            track = layerState.track,
            markers = seq.markers,
            fallbackColor = col,
            isDynamic = hasDynamicColor,
            liveTickState = liveTickState,
          )
        }
      }
      MediaType.IMAGE -> {
        if (!clip.overlayPresetId.isNullOrBlank()) {
          AnimatedOverlayClipLayer(
            clip = clip,
            liveTickState = liveTickState,
            modifier = layerMod,
          )
        } else {
          val dynamicColor = if (applyFx && hasDynamicColor) {
            val tick = liveTickState.value
            TimelineEngine.evaluateClip(clip, asset, layerState.track, tick, asset.waveformPeaks, seq.markers).color
          } else {
            col
          }
          AsyncImage(
            model = asset.uriString.toUri(),
            contentDescription = clip.label,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.colorMatrix(buildColorMatrix(dynamicColor)),
            modifier = layerMod,
          )
        }
      }
      MediaType.AUDIO -> Unit
    }

    // Distinct 3D Geometry Layer Floor Shadow & Reflection when enabled
    if (applyFx && clip.camera.geometry3dEnabled && (clip.camera.shadowEnabled3d || clip.camera.reflectionEnabled3d)) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w > 1f && h > 1f) {
          if (clip.camera.shadowEnabled3d) {
            drawOval(
              brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.88f),
                radius = w * 0.36f,
              ),
              topLeft = Offset(w * 0.16f, h * 0.8f),
              size = Size(w * 0.68f, h * 0.16f),
            )
          }
          if (clip.camera.reflectionEnabled3d) {
            drawRect(
              brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = (clip.camera.reflectionOpacity3d * 0.22f).coerceIn(0f, 0.35f))),
                startY = h * 0.72f,
                endY = h,
              ),
            )
          }
        }
      }
    }

    if (asset.id in state.missingMediaAssetIds) {
      Row(
        modifier = Modifier
          .align(Alignment.Center)
          .background(VantaColors.AppBackground.copy(alpha = 0.88f), RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.MarkerAmber, RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(Icons.Default.WarningAmber, contentDescription = "Missing Media", tint = VantaColors.MarkerAmber, modifier = Modifier.size(16.dp))
        Text(
          text = "Media offline — relink in Files",
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.MarkerAmber,
        )
      }
    }

    if (applyFx) {
      val animeFx = clip.animeFx
      val needsFxOverlay = remember(clip.id, clip.ripple, compiledFx, animeFx, clip.nodeGraph) {
        clip.ripple.enabled ||
          compiledFx.any { it.isEnabled } ||
          animeFx.auraIntensity > 0.02f ||
          animeFx.speedLines > 0.02f ||
          animeFx.letterboxRatio > 0.01f ||
          animeFx.vhsRetro > 0.04f ||
          animeFx.mangaInk > 0.04f ||
          animeFx.particleTheme != AnimeParticleTheme.NONE ||
          animeFx.impactInvert > 0.04f ||
          animeFx.introTransition != AnimeTransitionStyle.NONE ||
          clip.characterImpact.enabled ||
          clip.nodeGraph.nodes.size > 2
      }
      if (needsFxOverlay) {
        VantaPreviewFxOverlay(
          clip = clip,
          asset = asset,
          track = layerState.track,
          markers = seq.markers,
          compiledEffects = compiledFx,
          liveTickState = liveTickState,
        )
      }
      if (isTopmostLayer) {
        com.example.vanta.ui.components.expansion.CreativeFxAndCompareOverlay(
          clip = clip,
          markers = seq.markers,
          liveTickState = liveTickState,
          applyFx = applyFx,
          showPerspectiveHandles = state.pro.showPerspectiveHandles,
          compareMode = state.pro.compareMode,
          compareSplitRatio = state.pro.compareSplitRatio,
          referenceMedia = state.project.referenceMedia,
          showReferenceOverlay = state.pro.showReferenceOverlay,
          onUpdateCompareSplit = onUpdateCompareSplit,
          onUpdatePerspectiveWarp = onUpdatePerspectiveWarp,
        )
        com.example.vanta.ui.components.expansion.NerdMotionMonitorOverlay(
          clip = clip,
          liveTickState = liveTickState,
          applyFx = applyFx,
        )
        if (showInteractiveMaskHandles && (clip.id == state.primarySelectedClip?.id)) {
          MonitorInteractiveMaskOverlay(
            clip = clip,
            liveTickState = liveTickState,
            onUpdateMask = onUpdateMask,
          )
        }
      }

      if (animeFx.vhsRetro > 0.25f) {
        Text(
          text = "PLAY ▸ 1998  SP",
          style = VantaMonoSmallStyle,
          color = Color(0xFFFDE68A).copy(alpha = (0.55f + animeFx.vhsRetro * 0.4f).coerceIn(0f, 0.95f)),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp)
            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        )
      }
      if ((animeFx.captionStyle != AnimeCaptionStyle.NONE && animeFx.captionText.isNotBlank()) ||
        staticNode.overlayText != null
      ) {
        MonitorAnimatedTextOverlays(
          visualState = layerState,
          markers = seq.markers,
          livePlayheadFlow = livePlayheadFlow,
          modifier = Modifier.fillMaxSize(),
        )
      }
    }
  }
}

@Composable
private fun QuickKeyframeToolbar(
  targetClip: TimelineClip?,
  liveTickState: State<Long>,
  frameRate: RationalRate,
  onToggleMain: () -> Unit,
  onTogglePosition: () -> Unit,
  onToggleProperty: (KeyframedProperty) -> Unit,
  onJumpAdjacent: (Boolean) -> Unit,
) {
  val liveTick = liveTickState.value
  val quickProps = remember {
    listOf(
      KeyframedProperty.POSITION_X,
      KeyframedProperty.POSITION_Y,
      KeyframedProperty.SCALE,
      KeyframedProperty.ROTATION,
      KeyframedProperty.OPACITY,
    )
  }
  val hasAnyAtPlayhead = targetClip != null &&
    TimelineEngine.hasAnyKeyframeAtTick(targetClip, liveTick, frameRate, quickProps)
  val hasPosAtPlayhead = targetClip != null && (
    TimelineEngine.hasKeyframeAtTick(targetClip, KeyframedProperty.POSITION_X, liveTick, frameRate) ||
      TimelineEngine.hasKeyframeAtTick(targetClip, KeyframedProperty.POSITION_Y, liveTick, frameRate)
    )
  val hasScaleAtPlayhead = targetClip != null &&
    TimelineEngine.hasKeyframeAtTick(targetClip, KeyframedProperty.SCALE, liveTick, frameRate)
  val hasRotAtPlayhead = targetClip != null &&
    TimelineEngine.hasKeyframeAtTick(targetClip, KeyframedProperty.ROTATION, liveTick, frameRate)
  val hasOpacityAtPlayhead = targetClip != null &&
    TimelineEngine.hasKeyframeAtTick(targetClip, KeyframedProperty.OPACITY, liveTick, frameRate)

  val hasPosTrack = targetClip?.keyframes?.any {
    it.property == KeyframedProperty.POSITION_X || it.property == KeyframedProperty.POSITION_Y
  } == true
  val hasScaleTrack = targetClip?.keyframes?.any { it.property == KeyframedProperty.SCALE } == true
  val hasRotTrack = targetClip?.keyframes?.any { it.property == KeyframedProperty.ROTATION } == true
  val hasOpacityTrack = targetClip?.keyframes?.any { it.property == KeyframedProperty.OPACITY } == true

  val prevTick = targetClip?.let { TimelineEngine.findAdjacentKeyframeTick(it, liveTick, forward = false, frameRate) }
  val nextTick = targetClip?.let { TimelineEngine.findAdjacentKeyframeTick(it, liveTick, forward = true, frameRate) }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(44.dp)
      .background(VantaColors.PanelHeader)
      .horizontalScroll(rememberScrollState())
      .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Prev Keyframe Button (44dp touch target)
    Box(
      modifier = Modifier
        .size(width = 44.dp, height = 38.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(if (prevTick != null) VantaColors.PanelSurface else Color.Transparent)
        .border(
          1.dp,
          if (prevTick != null) VantaColors.HairlineBorder else VantaColors.HairlineBorder.copy(alpha = 0.4f),
          RoundedCornerShape(8.dp),
        )
        .clickable(enabled = prevTick != null) { onJumpAdjacent(false) }
        .testTag("qk_prev_kf"),
      contentAlignment = Alignment.Center,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(
          Icons.Default.ChevronLeft,
          contentDescription = "Previous Keyframe",
          tint = if (prevTick != null) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.35f),
          modifier = Modifier.size(16.dp),
        )
        KeyframeDiamondGlyph(active = prevTick != null, hasAny = prevTick != null, sizeDp = 7f)
      }
    }

    // Main Keyframe Diamond Button (44dp touch target)
    Box(
      modifier = Modifier
        .size(width = 46.dp, height = 38.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(if (hasAnyAtPlayhead) VantaColors.MarkerAmber.copy(alpha = 0.2f) else VantaColors.PanelSurface)
        .border(
          1.dp,
          if (hasAnyAtPlayhead) VantaColors.MarkerAmber else VantaColors.HairlineBorder,
          RoundedCornerShape(8.dp),
        )
        .clickable(enabled = targetClip != null, onClick = onToggleMain)
        .testTag("qk_main_diamond"),
      contentAlignment = Alignment.Center,
    ) {
      KeyframeDiamondGlyph(
        active = hasAnyAtPlayhead,
        hasAny = targetClip?.keyframes?.isNotEmpty() == true,
        sizeDp = 11f,
      )
    }

    // Position Shortcut
    QuickKeyframeChip(
      label = "Pos",
      activeAtPlayhead = hasPosAtPlayhead,
      hasTrackKeyframes = hasPosTrack,
      enabled = targetClip != null,
      tag = "qk_position",
      onClick = onTogglePosition,
    )
    // Scale Shortcut
    QuickKeyframeChip(
      label = "Scale",
      activeAtPlayhead = hasScaleAtPlayhead,
      hasTrackKeyframes = hasScaleTrack,
      enabled = targetClip != null,
      tag = "qk_scale",
      onClick = { onToggleProperty(KeyframedProperty.SCALE) },
    )
    // Rotation Shortcut
    QuickKeyframeChip(
      label = "Rot",
      activeAtPlayhead = hasRotAtPlayhead,
      hasTrackKeyframes = hasRotTrack,
      enabled = targetClip != null,
      tag = "qk_rotation",
      onClick = { onToggleProperty(KeyframedProperty.ROTATION) },
    )
    // Opacity Shortcut
    QuickKeyframeChip(
      label = "Opacity",
      activeAtPlayhead = hasOpacityAtPlayhead,
      hasTrackKeyframes = hasOpacityTrack,
      enabled = targetClip != null,
      tag = "qk_opacity",
      onClick = { onToggleProperty(KeyframedProperty.OPACITY) },
    )

    // Next Keyframe Button
    Box(
      modifier = Modifier
        .size(width = 44.dp, height = 38.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(if (nextTick != null) VantaColors.PanelSurface else Color.Transparent)
        .border(
          1.dp,
          if (nextTick != null) VantaColors.HairlineBorder else VantaColors.HairlineBorder.copy(alpha = 0.4f),
          RoundedCornerShape(8.dp),
        )
        .clickable(enabled = nextTick != null) { onJumpAdjacent(true) }
        .testTag("qk_next_kf"),
      contentAlignment = Alignment.Center,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        KeyframeDiamondGlyph(active = nextTick != null, hasAny = nextTick != null, sizeDp = 7f)
        Icon(
          Icons.Default.ChevronRight,
          contentDescription = "Next Keyframe",
          tint = if (nextTick != null) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.35f),
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun QuickKeyframeChip(
  label: String,
  activeAtPlayhead: Boolean,
  hasTrackKeyframes: Boolean,
  enabled: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  val bg = when {
    activeAtPlayhead -> VantaColors.MarkerAmber.copy(alpha = 0.18f)
    hasTrackKeyframes -> VantaColors.AccentBlue.copy(alpha = 0.12f)
    else -> VantaColors.PanelSurface
  }
  val border = when {
    activeAtPlayhead -> VantaColors.MarkerAmber
    hasTrackKeyframes -> VantaColors.AccentBlue.copy(alpha = 0.55f)
    else -> VantaColors.HairlineBorder
  }
  val textColor = when {
    !enabled -> VantaColors.SilverMuted.copy(alpha = 0.4f)
    activeAtPlayhead -> VantaColors.MarkerAmber
    else -> VantaColors.SilverPrimary
  }

  Row(
    modifier = Modifier
      .height(38.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .border(1.dp, border, RoundedCornerShape(8.dp))
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 10.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    KeyframeDiamondGlyph(active = activeAtPlayhead, hasAny = hasTrackKeyframes, sizeDp = 7f)
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = if (activeAtPlayhead) FontWeight.Bold else FontWeight.Medium,
      color = textColor,
    )
  }
}

@Composable
private fun KeyframeDiamondGlyph(active: Boolean, hasAny: Boolean, sizeDp: Float) {
  val fillColor = when {
    active -> VantaColors.MarkerAmber
    hasAny -> VantaColors.AccentBlue
    else -> Color.Transparent
  }
  val strokeColor = when {
    active -> VantaColors.MarkerAmber
    hasAny -> VantaColors.AccentBlue
    else -> VantaColors.SilverSecondary
  }
  Canvas(modifier = Modifier.size(sizeDp.dp)) {
    val halfW = size.width / 2f
    val halfH = size.height / 2f
    val path = androidx.compose.ui.graphics.Path().apply {
      moveTo(halfW, 0f)
      lineTo(size.width, halfH)
      lineTo(halfW, size.height)
      lineTo(0f, halfH)
      close()
    }
    if (fillColor != Color.Transparent) {
      drawPath(path, color = fillColor)
    } else {
      drawPath(path, color = strokeColor, style = Stroke(width = 1.4.dp.toPx()))
    }
  }
}

@Composable
private fun KeyframePlusTransportGlyph(
  active: Boolean,
  hasKeyframesHere: Boolean,
) {
  val strokeColor = when {
    hasKeyframesHere -> VantaColors.MarkerAmber
    active -> VantaColors.CyanAccent
    else -> VantaColors.SilverPrimary
  }
  Canvas(modifier = Modifier.size(18.dp)) {
    val w = size.width
    val h = size.height
    val cx = w * 0.56f
    val cy = h * 0.54f
    val r = w * 0.32f
    val path = Path().apply {
      moveTo(cx, cy - r)
      lineTo(cx + r, cy)
      lineTo(cx, cy + r)
      lineTo(cx - r, cy)
      close()
    }
    if (hasKeyframesHere) {
      drawPath(path, color = strokeColor)
    } else {
      drawPath(path, color = strokeColor, style = Stroke(width = 1.6.dp.toPx()))
    }
    // Stacked subtle diamond shadow behind + mini '+' at top-left matching CapCut icon
    val plusLen = w * 0.24f
    val px = w * 0.16f
    val py = h * 0.22f
    drawLine(
      color = strokeColor,
      start = Offset(px - plusLen / 2f, py),
      end = Offset(px + plusLen / 2f, py),
      strokeWidth = 1.5.dp.toPx(),
    )
    drawLine(
      color = strokeColor,
      start = Offset(px, py - plusLen / 2f),
      end = Offset(px, py + plusLen / 2f),
      strokeWidth = 1.5.dp.toPx(),
    )
  }
}

@Composable
private fun MonitorAnimatedTextOverlays(
  visualState: EvaluatedClipState,
  markers: List<TimelineMarker>,
  livePlayheadFlow: StateFlow<Long>,
  modifier: Modifier = Modifier,
) {
  val liveTicks by livePlayheadFlow.collectAsStateWithLifecycle()
  val clip = visualState.clip
  val asset = visualState.asset ?: return
  val animeFx = clip.animeFx
  val normT = ((liveTicks - clip.timelineStartTicks).toFloat() /
    clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
  val eval = TimelineEngine.evaluateClip(
    clip = clip,
    asset = asset,
    track = visualState.track,
    timelineTick = liveTicks,
    waveformPeaks = asset.waveformPeaks,
    markers = markers,
  )
  val animeFrame = eval.animeFrame
  val nodeFrame = eval.nodeFrame
  val opacity = eval.transform.opacity

  Box(modifier = modifier) {
    if (animeFx.captionStyle != AnimeCaptionStyle.NONE && animeFx.captionText.isNotBlank()) {
      AnimeCaptionOverlay(
        animeFx = animeFx,
        animeFrame = animeFrame,
        opacity = opacity,
        modifier = Modifier
          .align(
            when {
              animeFx.captionPositionY < 0.34f -> Alignment.TopCenter
              animeFx.captionPositionY > 0.66f -> Alignment.BottomCenter
              else -> Alignment.Center
            },
          )
          .padding(horizontal = 12.dp, vertical = 14.dp),
      )
    }
    nodeFrame.overlayText?.let { txt ->
      Text(
        text = txt,
        style = MaterialTheme.typography.titleLarge,
        color = Color.White.copy(alpha = opacity),
        modifier = Modifier
          .align(Alignment.Center)
          .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
          .padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
  }
}

@Composable
private fun AnimeCaptionOverlay(
  animeFx: AnimeStyleConfig,
  animeFrame: EvaluatedAnimeFrame,
  opacity: Float,
  modifier: Modifier = Modifier,
) {
  val auraTint = Color(animeFx.auraColor.argbHex)
  val capMod = modifier.graphicsLayer {
    scaleX = animeFrame.captionScale
    scaleY = animeFrame.captionScale
    alpha = (animeFrame.captionAlpha * opacity).coerceIn(0f, 1f)
  }
  when (animeFx.captionStyle) {
    AnimeCaptionStyle.NONE -> Unit
    AnimeCaptionStyle.SUBTITLE -> {
      Text(
        text = animeFx.captionText,
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.ExtraBold,
          letterSpacing = 0.8.sp,
        ),
        color = Color(0xFFFEF08A),
        textAlign = TextAlign.Center,
        modifier = capMod
          .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(2.dp))
          .padding(horizontal = 10.dp, vertical = 4.dp),
      )
    }
    AnimeCaptionStyle.MANGA_BOLD -> {
      Text(
        text = animeFx.captionText.uppercase(),
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.Black,
          letterSpacing = 1.4.sp,
        ),
        color = Color.Black,
        textAlign = TextAlign.Center,
        modifier = capMod
          .background(Color.White, RoundedCornerShape(1.dp))
          .border(2.dp, Color.Black, RoundedCornerShape(1.dp))
          .padding(horizontal = 10.dp, vertical = 5.dp),
      )
    }
    AnimeCaptionStyle.NEON_GLOW -> {
      Text(
        text = animeFx.captionText.uppercase(),
        style = MaterialTheme.typography.titleLarge.copy(
          fontWeight = FontWeight.Black,
          letterSpacing = 1.6.sp,
        ),
        color = Color.White,
        textAlign = TextAlign.Center,
        modifier = capMod
          .background(auraTint.copy(alpha = 0.24f), RoundedCornerShape(3.dp))
          .border(1.5.dp, auraTint.copy(alpha = 0.9f), RoundedCornerShape(3.dp))
          .padding(horizontal = 12.dp, vertical = 5.dp),
      )
    }
    AnimeCaptionStyle.WATERMARK -> {
      Text(
        text = animeFx.captionText,
        style = VantaMonoSmallStyle.copy(letterSpacing = 1.4.sp),
        color = Color.White.copy(alpha = 0.58f),
        textAlign = TextAlign.Center,
        modifier = capMod.padding(4.dp),
      )
    }
  }
}

@Composable
private fun VantaPreviewFxOverlay(
  clip: TimelineClip,
  asset: MediaAsset,
  track: TimelineTrack,
  markers: List<TimelineMarker>,
  compiledEffects: List<ClipEffectItem>,
  liveTickState: State<Long>,
) {
  val activeEffects = remember(compiledEffects) { compiledEffects.filter { it.isEnabled } }
  val flashFx = remember(activeEffects) { activeEffects.firstOrNull { it.fxId.contains("flash") } }
  val glowFx = remember(activeEffects) {
    activeEffects.firstOrNull { it.fxId.contains("glow") || it.fxId.contains("bloom") || it.fxId.contains("aura") }
  }
  val vignetteFx = remember(activeEffects) { activeEffects.firstOrNull { it.fxId == "cc_vignette" || it.fxId == "col_vignette" } }
  val rgbFx = remember(activeEffects) { activeEffects.firstOrNull { it.fxId == "dst_rgb_split" } }
  val scanlinesFx = remember(activeEffects) { activeEffects.firstOrNull { it.fxId == "cc_film_grain" || it.fxId == "col_crt_scanlines" } }
  val ripple = clip.ripple
  val animeFx = clip.animeFx
  val auraColor = Color(animeFx.auraColor.argbHex)

  // Reading liveTickState.value inside Canvas.onDraw skips Compose recomposition completely
  Canvas(modifier = Modifier.fillMaxSize()) {
    val tick = liveTickState.value
    val normT = ((tick - clip.timelineStartTicks).toFloat() /
      clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val eval = TimelineEngine.evaluateClip(
      clip = clip,
      asset = asset,
      track = track,
      timelineTick = tick,
      waveformPeaks = asset.waveformPeaks,
      markers = markers,
    )
    val fxStack = VantaFxStackEvaluator.evaluate(clip, normT, activeEffects)
    val camFrame = CameraEngine.evaluate(clip.camera, normT, clip.speed)
    val nodeFrame = eval.nodeFrame
    val animeFrame = eval.animeFrame
    val rgbSplit = maxOf(
      camFrame.rgbSplitAmount,
      rgbFx?.intensity ?: 0f,
      fxStack.rgbSplit,
      nodeFrame.rgbSplit,
      nodeFrame.chromaticAberration,
      animeFrame.glitchTear * 0.85f,
      if (ripple.enabled) ripple.chromaticShift * 0.6f else 0f,
    )

    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas
    val cx = w / 2f
    val cy = h / 2f

    // Color Input overlay wash
    if (nodeFrame.overlayColorStrength > 0.01f) {
      drawRect(Color.White.copy(alpha = (nodeFrame.overlayColorStrength * 0.35f).coerceIn(0f, 0.45f)))
    }

    // Colored Anime Aura / Domain Expansion Energy Rim
    val auraAmt = maxOf(animeFx.auraIntensity, fxStack.animeAura * 0.85f)
    if (auraAmt > 0.02f) {
      val auraAlpha = (auraAmt * (0.28f + 0.18f * animeFrame.beatPulse)).coerceIn(0f, 0.45f)
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color.Transparent, auraColor.copy(alpha = auraAlpha)),
          center = Offset(cx, cy),
          radius = (maxOf(w, h) * 0.62f).coerceAtLeast(1f),
        ),
      )
      drawRect(
        color = auraColor.copy(alpha = (auraAlpha * 1.15f).coerceIn(0f, 0.7f)),
        style = Stroke(width = (3f + auraAmt * 5f).dp.toPx()),
      )
    }

    // Ripple & Node & FX Shockwave concentric wavefront visualization
    val waveStrength = maxOf(
      if (ripple.enabled) ripple.strength else 0f,
      fxStack.ripple,
      fxStack.shockwave,
      fxStack.waveWarp * 0.85f,
      nodeFrame.rippleAmount,
      nodeFrame.shockwaveAmount,
      nodeFrame.waveWarpAmount * 0.8f,
    )
    if (waveStrength > 0.02f) {
      val wcx = (if (ripple.enabled) ripple.centerX else 0.5f) * w
      val wcy = (if (ripple.enabled) ripple.centerY else 0.5f) * h
      val maxR = (if (ripple.enabled) ripple.radius else 0.7f) * maxOf(w, h) * 0.65f
      val phase = (normT * (if (ripple.enabled) ripple.speed else 4f) * 3f) % 1f
      val ringCount = if (maxOf(nodeFrame.shockwaveAmount, fxStack.shockwave) > 0.05f) 3 else 5
      for (i in 0 until ringCount) {
        val frac = ((i.toFloat() / ringCount.toFloat()) + phase) % 1f
        val r = (frac * maxR).coerceAtLeast(4f)
        val alpha = ((1f - frac * 0.5f) * waveStrength * 0.65f).coerceIn(0.04f, 0.7f)
        val strokeColor = if (ripple.enabled && ripple.style == com.example.vanta.core.model.RippleStyle.RGB) {
          if (i % 2 == 0) Color(0xFFEF4444) else Color(0xFF06B6D4)
        } else {
          Color.White
        }
        drawCircle(
          color = strokeColor.copy(alpha = alpha),
          radius = r,
          center = Offset(wcx, wcy),
          style = Stroke(width = (2.5f + waveStrength * 3f).dp.toPx()),
        )
      }
    }

    // Anime Radial Speed Lines
    val effectiveSpeedLines = maxOf(animeFx.speedLines, fxStack.speedLines)
    if (effectiveSpeedLines > 0.02f) {
      val lineBoost = effectiveSpeedLines * (0.72f + 0.35f * animeFrame.beatPulse)
      val count = (18 + lineBoost * 20).toInt()
      val outerR = maxOf(w, h) * 0.85f
      val innerR = minOf(w, h) * (0.34f - 0.12f * effectiveSpeedLines).coerceAtLeast(0.16f)
      for (i in 0 until count) {
        val jitter = ((i * 37 % 17) - 8) * 0.01f
        val angle = (i.toFloat() / count.toFloat()) * (Math.PI * 2.0) + jitter + normT * 0.35f
        val rIn = innerR * (0.85f + ((i * 53 % 10) / 30f))
        val sx = cx + cos(angle).toFloat() * rIn
        val sy = cy + sin(angle).toFloat() * rIn
        val ex = cx + cos(angle).toFloat() * outerR
        val ey = cy + sin(angle).toFloat() * outerR
        val lineCol = if (i % 4 == 0 && animeFx.auraIntensity > 0.15f) auraColor else Color.White
        drawLine(
          color = lineCol.copy(alpha = (lineBoost * 0.45f).coerceIn(0f, 0.65f)),
          start = Offset(sx, sy),
          end = Offset(ex, ey),
          strokeWidth = (1.2f + (i % 3) * 0.7f).dp.toPx(),
        )
      }
    }

    // RGB chromatic aberration & glitch tear edge bars
    if (rgbSplit > 0.05f) {
      val edgeW = (rgbSplit * 11f).dp.toPx()
      drawRect(Color(0xFFEF4444).copy(alpha = (rgbSplit * 0.25f).coerceIn(0f, 0.4f)), topLeft = Offset.Zero, size = Size(edgeW, h))
      drawRect(Color(0xFF06B6D4).copy(alpha = (rgbSplit * 0.25f).coerceIn(0f, 0.4f)), topLeft = Offset(w - edgeW, 0f), size = Size(edgeW, h))
    }

    val tearStrength = maxOf(animeFrame.glitchTear, fxStack.glitchTear)
    if (tearStrength > 0.05f) {
      for (g in 0..3) {
        val gy = h * (0.14f + g * 0.22f)
        val gh = (5f + g * 3f).dp.toPx()
        drawRect(
          color = (if (g % 2 == 0) Color(0xFF22D3EE) else Color(0xFFEF4444))
            .copy(alpha = (tearStrength * 0.38f).coerceIn(0f, 0.48f)),
          topLeft = Offset(0f, gy),
          size = Size(w, gh),
        )
      }
    }

    if (animeFrame.shutterSplit > 0.05f) {
      drawLine(
        color = Color.White.copy(alpha = (animeFrame.shutterSplit * 0.85f).coerceIn(0f, 0.9f)),
        start = Offset(0f, h * 0.72f),
        end = Offset(w, h * 0.24f),
        strokeWidth = (5f * animeFrame.shutterSplit).dp.toPx(),
      )
    }

    // Echo Trails & Feedback Tunnel motion frame brackets
    val echoStrength = maxOf(nodeFrame.echoTrailsAmount, fxStack.echoTrails, fxStack.feedbackTunnel)
    if (echoStrength > 0.05f) {
      val ghostShift = echoStrength * 14.dp.toPx()
      drawRect(
        color = Color.White.copy(alpha = (echoStrength * 0.28f).coerceIn(0f, 0.38f)),
        topLeft = Offset(ghostShift, ghostShift * 0.5f),
        size = Size((w - ghostShift * 2f).coerceAtLeast(10f), (h - ghostShift).coerceAtLeast(10f)),
        style = Stroke(width = 1.5.dp.toPx()),
      )
    }

    // Anime Particle Themes + Procedural Particle Generator
    val totalParticles = maxOf(
      if (nodeFrame.particleIntensity > 0.05f) (10 + nodeFrame.particleIntensity * 22).toInt() else 0,
      if (animeFx.particleTheme != AnimeParticleTheme.NONE) (10 + animeFx.particleDensity * 24).toInt() else 0,
    )
    if (totalParticles > 0) {
      for (i in 0 until totalParticles) {
        val seed = i * 197 + 13
        when (animeFx.particleTheme) {
          AnimeParticleTheme.RAIN -> {
            val px = (((seed * 41 % 1000) / 1000f + normT * 0.25f) % 1f) * w
            val py = (((seed * 83 % 1000) / 1000f + normT * 1.4f) % 1f) * h
            drawLine(
              color = Color(0xFFBAE6FD).copy(alpha = 0.55f),
              start = Offset(px, py),
              end = Offset(px - 6.dp.toPx(), py + 16.dp.toPx()),
              strokeWidth = 1.3.dp.toPx(),
            )
          }
          AnimeParticleTheme.SAKURA -> {
            val px = (((seed * 37 % 1000) / 1000f + normT * 0.45f) % 1f) * w
            val py = (((seed * 73 % 1000) / 1000f + normT * 0.55f) % 1f) * h
            val col = if (i % 2 == 0) Color(0xFFF9A8D4) else Color(0xFFFCE7F3)
            drawOval(
              color = col.copy(alpha = 0.8f),
              topLeft = Offset(px, py),
              size = Size(5.5.dp.toPx(), 3.2.dp.toPx()),
            )
          }
          AnimeParticleTheme.SNOW -> {
            val px = (((seed * 29 % 1000) / 1000f + sin(normT * 6f + i) * 0.04f + 1f) % 1f) * w
            val py = (((seed * 67 % 1000) / 1000f + normT * 0.35f) % 1f) * h
            val col = if (i % 3 == 0) Color(0xFFFDBA74) else Color(0xFFE5E7EB)
            drawCircle(
              color = col.copy(alpha = 0.72f),
              radius = (1.6f + (i % 3) * 0.7f).dp.toPx(),
              center = Offset(px, py),
            )
          }
          AnimeParticleTheme.SPARKS, AnimeParticleTheme.NONE -> {
            val px = (((seed * 37 % 1000) / 1000f + normT * (0.25f + (i % 3) * 0.15f)) % 1f) * w
            val py = (((seed * 73 % 1000) / 1000f - normT * 0.45f * maxOf(1f, nodeFrame.particleSpread) + 2f) % 1f) * h
            val rad = (1.5f + (i % 4) * 0.85f) * maxOf(nodeFrame.particleIntensity, animeFx.particleDensity, 0.5f)
            val pCol = if (animeFx.particleTheme == AnimeParticleTheme.SPARKS && i % 2 == 0) auraColor else Color.White
            drawCircle(
              color = pCol.copy(alpha = 0.78f),
              radius = rad.dp.toPx(),
              center = Offset(px, py),
            )
          }
        }
      }
    }

    // Smoke & Atmospheric Fog Veil
    if (fxStack.smokeFog > 0.04f) {
      val smokeAlpha = (fxStack.smokeFog * 0.38f).coerceIn(0f, 0.45f)
      drawRect(
        brush = Brush.verticalGradient(
          colors = listOf(Color.Transparent, Color(0xFFB8C7D9).copy(alpha = smokeAlpha), Color(0xFF94A3B8).copy(alpha = smokeAlpha * 1.1f)),
          startY = h * 0.25f,
          endY = h,
        ),
      )
    }

    // Fire & Rising Embers + Particles from FX Catalog
    val fxSparkCount = maxOf(
      if (fxStack.particles > 0.05f) (12 + fxStack.particles * 18).toInt() else 0,
      if (fxStack.fireSparks > 0.05f) (14 + fxStack.fireSparks * 20).toInt() else 0,
    )
    if (fxSparkCount > 0) {
      val isFire = fxStack.fireSparks >= fxStack.particles
      for (i in 0 until fxSparkCount) {
        val seed = i * 131 + 29
        val px = (((seed * 47 % 1000) / 1000f + sin(normT * 5f + i) * 0.04f + 1f) % 1f) * w
        val py = (((seed * 79 % 1000) / 1000f - normT * (0.4f + (i % 3) * 0.2f) + 2f) % 1f) * h
        val col = if (isFire) {
          if (i % 2 == 0) Color(0xFFF97316) else Color(0xFFFACC15)
        } else {
          Color(0xFFE2E8F0)
        }
        drawCircle(
          color = col.copy(alpha = 0.78f),
          radius = (1.6f + (i % 3) * 0.8f).dp.toPx(),
          center = Offset(px, py),
        )
      }
    }

    // Electric Lightning Arcs
    if (fxStack.lightningBolts > 0.05f) {
      val boltAlpha = (fxStack.lightningBolts * 0.85f).coerceIn(0f, 0.95f)
      for (b in 0..1) {
        val bx = w * (0.28f + b * 0.44f + sin(normT * 24f + b) * 0.05f)
        val path = Path().apply {
          moveTo(bx, 0f)
          lineTo(bx + (if (b == 0) 14f else -14f).dp.toPx(), h * 0.3f)
          lineTo(bx - (if (b == 0) 10f else -12f).dp.toPx(), h * 0.62f)
          lineTo(bx + (if (b == 0) 18f else -16f).dp.toPx(), h)
        }
        drawPath(path, color = Color(0xFF60A5FA).copy(alpha = boltAlpha * 0.6f), style = Stroke(width = 4.5.dp.toPx()))
        drawPath(path, color = Color.White.copy(alpha = boltAlpha), style = Stroke(width = 1.6.dp.toPx()))
      }
    }

    // Light Rays & Optical / Anamorphic Lens Flare Ring
    val raysStrength = maxOf(nodeFrame.lightRays, fxStack.lightRays, fxStack.opticalFlare)
    if (raysStrength > 0.05f) {
      for (r in 0..3) {
        val rx = w * (0.15f + r * 0.22f + normT * 0.08f)
        drawLine(
          color = Color.White.copy(alpha = (raysStrength * 0.18f).coerceIn(0f, 0.3f)),
          start = Offset(rx, 0f),
          end = Offset(rx - w * 0.25f, h),
          strokeWidth = (18f * raysStrength).dp.toPx(),
        )
      }
    }
    if (fxStack.lensFlareRing > 0.05f) {
      drawLine(
        color = Color(0xFF60A5FA).copy(alpha = (fxStack.lensFlareRing * 0.42f).coerceIn(0f, 0.55f)),
        start = Offset(0f, cy),
        end = Offset(w, cy),
        strokeWidth = (6f * fxStack.lensFlareRing).dp.toPx(),
      )
    }
    if (fxStack.blurAmount > 0.05f) {
      drawRect(Color.White.copy(alpha = (fxStack.blurAmount * 0.14f).coerceIn(0f, 0.2f)))
    }

    // Deep Glow / Bloom / Diffusion
    val glowStrength = maxOf(glowFx?.intensity ?: 0f, fxStack.glow, fxStack.deepGlow, fxStack.diffusion * 0.55f, nodeFrame.glowAmount, nodeFrame.deepGlowAmount)
    if (glowStrength > 0.02f) {
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color.White.copy(alpha = (glowStrength * 0.28f).coerceIn(0f, 0.4f)), Color.Transparent),
          center = Offset(cx, cy),
          radius = (maxOf(w, h) * 0.68f).coerceAtLeast(1f),
        ),
      )
    }

    // Impact Frame Invert Burst & White / RGB Impact Flash pulse
    if (animeFrame.invertPulse > 0.05f) {
      drawRect(
        color = Color.White.copy(alpha = (animeFrame.invertPulse * 0.58f).coerceIn(0f, 0.65f)),
      )
      drawRect(
        color = Color.Black.copy(alpha = (animeFrame.invertPulse * 0.7f).coerceIn(0f, 0.8f)),
        style = Stroke(width = 8.dp.toPx()),
      )
    }

    val flashStrength = maxOf(
      if (flashFx != null) flashFx.intensity * exp(-normT * 5.5f) else 0f,
      fxStack.whiteFlash,
      fxStack.rgbFlash,
      nodeFrame.whiteFlash,
      nodeFrame.rgbFlash,
      animeFrame.flashBoost,
    )
    if (flashStrength > 0.02f) {
      val flashColor = when {
        maxOf(nodeFrame.rgbFlash, fxStack.rgbFlash) > maxOf(nodeFrame.whiteFlash, fxStack.whiteFlash, animeFrame.flashBoost) -> Color(0xFF93C5FD)
        flashFx?.fxId?.contains("black") == true -> Color.Black
        else -> Color.White
      }
      drawRect(color = flashColor.copy(alpha = (flashStrength * 0.78f).coerceIn(0f, 0.85f)))
    }

    // Halftone dot grid capped for smooth 60fps mobile drawing
    val halftoneAmt = maxOf(fxStack.halftone, nodeFrame.halftoneAmount, animeFx.mangaInk * 0.55f)
    if (halftoneAmt > 0.05f) {
      val step = maxOf(18.dp.toPx(), maxOf(w, h) / 14f)
      var hx = step / 2f
      while (hx < w) {
        var hy = step / 2f
        while (hy < h) {
          drawCircle(
            color = Color.Black.copy(alpha = (halftoneAmt * 0.42f).coerceIn(0f, 0.55f)),
            radius = (2.4f * halftoneAmt).dp.toPx(),
            center = Offset(hx, hy),
          )
          hy += step
        }
        hx += step
      }
    }

    // CRT Scanlines / 90s VHS Retro Tracking / Film Grain
    val grainAmt = maxOf(scanlinesFx?.intensity ?: 0f, fxStack.filmGrain, nodeFrame.filmGrain, animeFx.vhsRetro * 0.85f)
    if (grainAmt > 0.04f) {
      var y = 0f
      val step = 6.dp.toPx()
      while (y < h) {
        drawLine(Color.Black.copy(alpha = 0.24f * grainAmt), Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
        y += step
      }
      if (animeFx.vhsRetro > 0.1f) {
        val trackY = ((normT * 1.8f) % 1f) * h
        drawRect(
          color = Color.White.copy(alpha = (animeFx.vhsRetro * 0.22f).coerceIn(0f, 0.28f)),
          topLeft = Offset(0f, trackY),
          size = Size(w, 4.dp.toPx()),
        )
      }
    }

    // Vignette / Mask
    val vigStrength = maxOf(
      vignetteFx?.intensity ?: 0f,
      fxStack.vignette,
      nodeFrame.vignette,
      nodeFrame.maskAmount * 0.85f,
      animeFx.mangaInk * 0.45f,
    )
    if (vigStrength > 0.02f) {
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color.Transparent, Color.Black.copy(alpha = (vigStrength * 0.78f).coerceIn(0f, 0.88f))),
          center = Offset(cx, cy),
          radius = (maxOf(w, h) * 0.68f).coerceAtLeast(1f),
        ),
      )
    }

    // Jaws Transition / Mask Reveal / 2.39:1 Cinema Letterbox Bars
    val jawsBar = if (fxStack.jawsAmount > 0.02f) (h * 0.5f * fxStack.jawsAmount) else 0f
    val letterboxBar = if (animeFx.letterboxRatio > 0.01f) (h * animeFx.letterboxRatio * 0.16f).coerceIn(0f, h * 0.22f) else 0f
    val topBar = maxOf(jawsBar, letterboxBar)
    if (topBar > 0.5f) {
      drawRect(color = Color.Black, topLeft = Offset.Zero, size = Size(w, topBar))
      drawRect(color = Color.Black, topLeft = Offset(0f, h - topBar), size = Size(w, topBar))
    }
    if (fxStack.maskRevealProgress < 0.99f) {
      val hiddenW = w * (1f - fxStack.maskRevealProgress).coerceIn(0f, 1f)
      drawRect(color = Color.Black, topLeft = Offset(w - hiddenW, 0f), size = Size(hiddenW, h))
    }
  }
}

@Composable
private fun LiveVideoColorPreviewOverlay(
  clip: TimelineClip,
  asset: MediaAsset,
  track: TimelineTrack,
  markers: List<TimelineMarker>,
  fallbackColor: ColorAdjustments,
  isDynamic: Boolean,
  liveTickState: State<Long>,
) {
  val color = if (isDynamic) {
    TimelineEngine.evaluateClip(
      clip = clip,
      asset = asset,
      track = track,
      timelineTick = liveTickState.value,
      waveformPeaks = asset.waveformPeaks,
      markers = markers,
    ).color
  } else {
    fallbackColor
  }
  VideoColorPreviewOverlay(color = color)
}

@Composable
private fun VideoColorPreviewOverlay(color: ColorAdjustments) {
  val expVal = color.exposure
  val temp = color.temperature
  val tint = color.tint
  val highlights = color.highlights
  val shadows = color.shadows
  val hue = color.hueShift
  if (expVal != 0f || temp != 0f || tint != 0f || highlights != 0f || shadows != 0f || hue != 0f) {
    Box(modifier = Modifier.fillMaxSize()) {
      val lumDelta = expVal + highlights * 0.25f - shadows * 0.2f
      if (lumDelta > 0f) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.White.copy(alpha = (lumDelta * 0.24f).coerceIn(0f, 0.6f))),
        )
      } else if (lumDelta < 0f) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = (-lumDelta * 0.34f).coerceIn(0f, 0.75f))),
        )
      }
      if (temp != 0f) {
        val warmColor = if (temp > 0f) Color(0xFFFFA040) else Color(0xFF4090FF)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(warmColor.copy(alpha = (abs(temp) * 0.2f).coerceIn(0f, 0.28f))),
        )
      }
      if (tint != 0f) {
        val tintColor = if (tint > 0f) Color(0xFFD946EF) else Color(0xFF22C55E)
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(tintColor.copy(alpha = (abs(tint) * 0.16f).coerceIn(0f, 0.24f))),
        )
      }
      if (abs(hue) > 4f) {
        val rad = (hue / 180f) * 3.14159f
        val hueColor = Color(
          red = ((sin(rad) * 0.5f + 0.5f)).coerceIn(0f, 1f),
          green = ((cos(rad) * 0.5f + 0.5f)).coerceIn(0f, 1f),
          blue = ((sin(rad + 2.1f) * 0.5f + 0.5f)).coerceIn(0f, 1f),
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(hueColor.copy(alpha = (abs(hue) / 180f * 0.14f).coerceIn(0f, 0.18f))),
        )
      }
    }
  }
}

private fun buildColorMatrix(color: ColorAdjustments): ColorMatrix {
  val effSat = (color.saturation + color.vibrance * 0.35f).coerceIn(0f, 2.5f)
  val satMatrix = ColorMatrix().apply { setToSaturation(effSat) }
  val exposureGain = 2f.pow(color.exposure + color.highlights * 0.18f) * color.gammaGain.coerceIn(0.5f, 1.8f)
  val c = color.contrast.coerceIn(0.2f, 2f)
  val translate = (1f - c) * 128f + color.shadows * 18f
  val rGain = exposureGain * c * (1f + color.temperature * 0.18f)
  val gGain = exposureGain * c * (1f - color.tint * 0.14f)
  val bGain = exposureGain * c * (1f - color.temperature * 0.18f)

  val contrastMatrix = ColorMatrix(
    floatArrayOf(
      rGain, 0f, 0f, 0f, translate,
      0f, gGain, 0f, 0f, translate,
      0f, 0f, bGain, 0f, translate,
      0f, 0f, 0f, 1f, 0f,
    ),
  )
  contrastMatrix.timesAssign(satMatrix)
  return contrastMatrix
}
