package com.example.vanta.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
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

@OptIn(UnstableApi::class)
@Composable
fun ProgramMonitorPanel(
  state: VantaStudioUiState,
  videoPlayer: Player,
  onTogglePlayPause: () -> Unit,
  onStepFrames: (Int) -> Unit,
  onJumpToStart: () -> Unit,
  onJumpEditPoint: (Boolean) -> Unit,
  onToggleLoop: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onToggleSafeGuides: () -> Unit,
  onToggleMonitorExpanded: () -> Unit,
  onSelectPreviewResolution: (PreviewResolution) -> Unit,
  modifier: Modifier = Modifier,
) {
  val seq = state.project.activeSequence
  val visualState = state.activeVisualState
  val aspectRatio = (seq.width.toFloat() / seq.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 2.4f)

  Column(
    modifier = modifier
      .background(VantaColors.PanelSurface)
      .border(1.dp, VantaColors.HairlineBorder),
  ) {
    // Compact Program Monitor Header
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(26.dp)
        .background(VantaColors.PanelHeader)
        .border(1.dp, VantaColors.HairlineBorder)
        .padding(horizontal = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.weight(1f),
      ) {
        Text(
          text = visualState?.clip?.label ?: seq.name,
          style = MaterialTheme.typography.labelMedium,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
        )
        Text(
          text = "${seq.width}×${seq.height}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        // Before / After toggle
        MonitorToggleChip(
          active = state.beforeAfterEnabled,
          onClick = onToggleBeforeAfter,
          tag = "before_after_toggle",
        ) {
          Icon(
            imageVector = Icons.Default.Compare,
            contentDescription = "Before/After Comparison",
            tint = if (state.beforeAfterEnabled) VantaColors.AccentBlue else VantaColors.SilverSecondary,
            modifier = Modifier.size(12.dp),
          )
          Spacer(Modifier.width(3.dp))
          Text(
            text = if (state.beforeAfterEnabled) "RAW" else "FX",
            style = VantaMonoSmallStyle,
            color = if (state.beforeAfterEnabled) VantaColors.AccentBlue else VantaColors.SilverSecondary,
          )
        }

        // Safe Guides toggle
        MonitorToggleChip(
          active = state.showSafeGuides,
          onClick = onToggleSafeGuides,
          tag = "safe_guides_toggle",
        ) {
          Icon(
            imageVector = Icons.Default.GridOn,
            contentDescription = "Safe Margin Guides",
            tint = if (state.showSafeGuides) VantaColors.AccentBlue else VantaColors.SilverSecondary,
            modifier = Modifier.size(12.dp),
          )
        }

        // Preview Resolution selector
        PreviewResolutionSelector(
          current = state.previewResolution,
          onSelect = onSelectPreviewResolution,
        )

        // Expand / Shrink monitor toggle
        MonitorToggleChip(
          active = state.isMonitorExpanded,
          onClick = onToggleMonitorExpanded,
          tag = "monitor_expand_toggle",
        ) {
          Icon(
            imageVector = if (state.isMonitorExpanded) Icons.Default.CloseFullscreen else Icons.Default.OpenInFull,
            contentDescription = if (state.isMonitorExpanded) "Shrink Monitor" else "Expand Monitor",
            tint = if (state.isMonitorExpanded) VantaColors.AccentBlue else VantaColors.SilverPrimary,
            modifier = Modifier.size(12.dp),
          )
        }
      }
    }

    // Maximized Video Viewport Canvas
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .background(VantaColors.OledBlack)
        .padding(1.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier = Modifier
          .aspectRatio(aspectRatio)
          .fillMaxSize()
          .background(Color.Black)
          .clipToBounds(),
        contentAlignment = Alignment.Center,
      ) {
        if (visualState != null && visualState.asset != null) {
          val applyFx = !state.beforeAfterEnabled
          val tr = if (applyFx) visualState.transform else com.example.vanta.core.model.ClipTransform()
          val col = if (applyFx) visualState.color else ColorAdjustments()
          val normT = ((state.playheadTicks - visualState.clip.timelineStartTicks).toFloat() /
            visualState.clip.timelineDurationTicks.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
          val camFrame = if (applyFx) {
            CameraEngine.evaluate(visualState.clip.camera, normT, visualState.clip.speed)
          } else {
            EvaluatedCameraFrame()
          }
          val nodeFrame = if (applyFx) {
            visualState.nodeFrame
          } else {
            com.example.vanta.engine.nodes.EvaluatedNodeFrame()
          }
          val compiledFx = if (applyFx) NodeCompositorEngine.compileGraphToEffects(visualState.clip) else emptyList()
          val resScale = state.previewResolution.scaleFactor
          val density = LocalDensity.current.density

          val layerMod = Modifier
            .fillMaxSize()
            .graphicsLayer {
              transformOrigin = TransformOrigin(nodeFrame.anchorX, nodeFrame.anchorY)
              translationX = tr.positionX
              translationY = tr.positionY
              scaleX = tr.scale
              scaleY = tr.scale
              rotationZ = tr.rotationDeg
              rotationX = (camFrame.pitchXDeg + nodeFrame.pitchXDeg).coerceIn(-65f, 65f)
              rotationY = (camFrame.yawYDeg + nodeFrame.yawYDeg).coerceIn(-65f, 65f)
              cameraDistance = (14f / nodeFrame.perspectiveScale.coerceIn(0.4f, 2.2f)) * density
              alpha = tr.opacity
            }

          when (visualState.asset.type) {
            MediaType.VIDEO -> {
              PlayerSurface(
                player = videoPlayer,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = layerMod,
              )
              VideoColorPreviewOverlay(color = col)
            }
            MediaType.IMAGE -> {
              AsyncImage(
                model = visualState.asset.uriString.toUri(),
                contentDescription = visualState.clip.label,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.colorMatrix(buildColorMatrix(col)),
                modifier = layerMod,
              )
            }
            MediaType.AUDIO -> Unit
          }

          if (applyFx) {
            val animeFx = visualState.clip.animeFx
            val animeFrame = visualState.animeFrame
            VantaPreviewFxOverlay(
              ripple = visualState.clip.ripple,
              camFrame = camFrame,
              nodeFrame = nodeFrame,
              animeFx = animeFx,
              animeFrame = animeFrame,
              effects = compiledFx,
              normT = normT,
            )
            if (animeFx.vhsRetro > 0.25f) {
              Text(
                text = "PLAY ▸ 1998  SP",
                style = VantaMonoSmallStyle,
                color = Color(0xFFFDE68A).copy(alpha = (0.55f + animeFx.vhsRetro * 0.4f).coerceIn(0f, 0.95f)),
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(8.dp)
                  .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                  .padding(horizontal = 5.dp, vertical = 2.dp),
              )
            }
            if (animeFx.captionStyle != AnimeCaptionStyle.NONE && animeFx.captionText.isNotBlank()) {
              AnimeCaptionOverlay(
                animeFx = animeFx,
                animeFrame = animeFrame,
                opacity = tr.opacity,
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
                color = Color.White.copy(alpha = tr.opacity),
                modifier = Modifier
                  .align(Alignment.Center)
                  .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                  .padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          if (resScale < 1.0f) {
            Text(
              text = "PROXY ${state.previewResolution.label}",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(VantaColors.OledBlack.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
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
                .background(VantaColors.OledBlack.copy(alpha = 0.78f), RoundedCornerShape(2.dp))
                .border(1.dp, VantaColors.MarkerAmber.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                .padding(horizontal = 5.dp, vertical = 2.dp),
            )
          }
        } else {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = if (state.project.mediaPool.isEmpty()) "VANTA MONITOR" else "BLANK FRAME",
              style = VantaMonoTimecodeStyle,
              color = VantaColors.SilverMuted,
            )
            Text(
              text = if (state.project.mediaPool.isEmpty()) {
                "Import media & add to timeline"
              } else {
                "Move playhead over a video or image clip"
              },
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverMuted.copy(alpha = 0.7f),
            )
          }
        }

        if (state.showSafeGuides) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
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

    // Compact Timecode & Transport Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(34.dp)
        .background(VantaColors.PanelHeader)
        .border(1.dp, VantaColors.HairlineBorder)
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      // Tabular Timecode Readout
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = Timebase.formatTimecode(state.playheadTicks, seq.frameRate),
          style = VantaMonoTimecodeStyle,
          color = VantaColors.AccentBlue,
          modifier = Modifier.testTag("monitor_timecode"),
        )
        Text(
          text = "/ ${Timebase.formatTimecode(seq.durationTicks, seq.frameRate)}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }

      // Transport Controls
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        TransportButton(Icons.Default.SkipPrevious, "Jump to Start", "transport_start", onJumpToStart)
        TransportButton(Icons.Default.FastRewind, "Previous Edit Point", "transport_prev_edit") {
          onJumpEditPoint(false)
        }
        TransportButton(Icons.Default.ChevronLeft, "Step Back 1 Frame", "transport_step_back") {
          onStepFrames(-1)
        }
        Box(
          modifier = Modifier
            .size(30.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(if (state.isPlaying) VantaColors.AccentBlue else VantaColors.ControlSurface)
            .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(3.dp))
            .clickable(onClick = onTogglePlayPause)
            .testTag("transport_play_pause"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = if (state.isPlaying) "Pause" else "Play",
            tint = if (state.isPlaying) VantaColors.OledBlack else VantaColors.SilverPrimary,
            modifier = Modifier.size(18.dp),
          )
        }
        TransportButton(Icons.Default.ChevronRight, "Step Forward 1 Frame", "transport_step_fwd") {
          onStepFrames(1)
        }
        TransportButton(Icons.Default.FastForward, "Next Edit Point", "transport_next_edit") {
          onJumpEditPoint(true)
        }
        IconButton(
          onClick = onToggleLoop,
          modifier = Modifier
            .size(28.dp)
            .testTag("transport_loop"),
        ) {
          Icon(
            imageVector = Icons.Default.Repeat,
            contentDescription = "Toggle Loop",
            tint = if (state.isLoopEnabled) VantaColors.AccentBlue else VantaColors.SilverMuted,
            modifier = Modifier.size(15.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun TransportButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  desc: String,
  tag: String,
  onClick: () -> Unit,
) {
  IconButton(
    onClick = onClick,
    modifier = Modifier
      .size(28.dp)
      .testTag(tag),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = desc,
      tint = VantaColors.SilverSecondary,
      modifier = Modifier.size(17.dp),
    )
  }
}

@Composable
private fun MonitorToggleChip(
  active: Boolean,
  onClick: () -> Unit,
  tag: String,
  content: @Composable () -> Unit,
) {
  Row(
    modifier = Modifier
      .height(22.dp)
      .clip(RoundedCornerShape(2.dp))
      .background(if (active) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
      .border(1.dp, if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 5.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    content()
  }
}

@Composable
private fun PreviewResolutionSelector(
  current: PreviewResolution,
  onSelect: (PreviewResolution) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    Box(
      modifier = Modifier
        .height(22.dp)
        .clip(RoundedCornerShape(2.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
        .clickable { expanded = true }
        .padding(horizontal = 6.dp)
        .testTag("preview_resolution_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = current.label,
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverPrimary,
      )
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      modifier = Modifier
        .background(VantaColors.PanelHeader)
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(3.dp)),
    ) {
      PreviewResolution.entries.forEach { res ->
        DropdownMenuItem(
          text = {
            Text(
              text = "${res.label} (${(res.scaleFactor * 100).toInt()}%)",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverPrimary,
            )
          },
          onClick = {
            expanded = false
            onSelect(res)
          },
        )
      }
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
  ripple: RippleSettings,
  camFrame: EvaluatedCameraFrame,
  nodeFrame: com.example.vanta.engine.nodes.EvaluatedNodeFrame,
  animeFx: AnimeStyleConfig,
  animeFrame: EvaluatedAnimeFrame,
  effects: List<com.example.vanta.core.model.ClipEffectItem>,
  normT: Float,
) {
  val activeEffects = effects.filter { it.isEnabled }
  val flashFx = activeEffects.firstOrNull { it.fxId.contains("flash") }
  val glowFx = activeEffects.firstOrNull { it.fxId.contains("glow") || it.fxId.contains("bloom") || it.fxId.contains("aura") }
  val vignetteFx = activeEffects.firstOrNull { it.fxId == "col_vignette" }
  val rgbFx = activeEffects.firstOrNull { it.fxId == "dst_rgb_split" }
  val scanlinesFx = activeEffects.firstOrNull { it.fxId == "col_crt_scanlines" }
  val rgbSplit = maxOf(
    camFrame.rgbSplitAmount,
    rgbFx?.intensity ?: 0f,
    nodeFrame.rgbSplit,
    nodeFrame.chromaticAberration,
    animeFrame.glitchTear * 0.85f,
    if (ripple.enabled) ripple.chromaticShift * 0.6f else 0f,
  )
  val auraColor = Color(animeFx.auraColor.argbHex)

  Canvas(modifier = Modifier.fillMaxSize()) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = h / 2f

    // Color Input overlay wash
    if (nodeFrame.overlayColorStrength > 0.01f) {
      drawRect(Color.White.copy(alpha = (nodeFrame.overlayColorStrength * 0.35f).coerceIn(0f, 0.45f)))
    }

    // Colored Anime Aura / Domain Expansion Energy Rim
    if (animeFx.auraIntensity > 0.02f) {
      val auraAlpha = (animeFx.auraIntensity * (0.28f + 0.18f * animeFrame.beatPulse)).coerceIn(0f, 0.45f)
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color.Transparent, auraColor.copy(alpha = auraAlpha)),
          center = Offset(cx, cy),
          radius = maxOf(w, h) * 0.62f,
        ),
      )
      drawRect(
        color = auraColor.copy(alpha = (auraAlpha * 1.15f).coerceIn(0f, 0.7f)),
        style = Stroke(width = (3f + animeFx.auraIntensity * 5f).dp.toPx()),
      )
    }

    // Ripple & Node Shockwave concentric wavefront visualization
    val waveStrength = maxOf(
      if (ripple.enabled) ripple.strength else 0f,
      nodeFrame.rippleAmount,
      nodeFrame.shockwaveAmount,
      nodeFrame.waveWarpAmount * 0.8f,
    )
    if (waveStrength > 0.02f) {
      val wcx = (if (ripple.enabled) ripple.centerX else 0.5f) * w
      val wcy = (if (ripple.enabled) ripple.centerY else 0.5f) * h
      val maxR = (if (ripple.enabled) ripple.radius else 0.7f) * maxOf(w, h) * 0.65f
      val phase = (normT * (if (ripple.enabled) ripple.speed else 4f) * 3f) % 1f
      val ringCount = if (nodeFrame.shockwaveAmount > 0.05f) 3 else 5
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
    if (animeFx.speedLines > 0.02f) {
      val lineBoost = animeFx.speedLines * (0.72f + 0.35f * animeFrame.beatPulse)
      val count = (20 + lineBoost * 24).toInt()
      val outerR = maxOf(w, h) * 0.85f
      val innerR = minOf(w, h) * (0.34f - 0.12f * animeFx.speedLines).coerceAtLeast(0.16f)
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

    if (animeFrame.glitchTear > 0.05f) {
      for (g in 0..3) {
        val gy = h * (0.14f + g * 0.22f)
        val gh = (5f + g * 3f).dp.toPx()
        drawRect(
          color = (if (g % 2 == 0) Color(0xFF22D3EE) else Color(0xFFEF4444))
            .copy(alpha = (animeFrame.glitchTear * 0.38f).coerceIn(0f, 0.48f)),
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

    // Echo Trails motion frame brackets
    if (nodeFrame.echoTrailsAmount > 0.05f) {
      val ghostShift = nodeFrame.echoTrailsAmount * 14.dp.toPx()
      drawRect(
        color = Color.White.copy(alpha = (nodeFrame.echoTrailsAmount * 0.28f).coerceIn(0f, 0.35f)),
        topLeft = Offset(ghostShift, ghostShift * 0.5f),
        size = Size((w - ghostShift * 2f).coerceAtLeast(10f), (h - ghostShift).coerceAtLeast(10f)),
        style = Stroke(width = 1.5.dp.toPx()),
      )
    }

    // Anime Particle Themes + Procedural Particle Generator
    val totalParticles = maxOf(
      if (nodeFrame.particleIntensity > 0.05f) (10 + nodeFrame.particleIntensity * 26).toInt() else 0,
      if (animeFx.particleTheme != AnimeParticleTheme.NONE) (12 + animeFx.particleDensity * 28).toInt() else 0,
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

    // Light Rays diagonal sheen
    if (nodeFrame.lightRays > 0.05f) {
      for (r in 0..3) {
        val rx = w * (0.15f + r * 0.22f + normT * 0.08f)
        drawLine(
          color = Color.White.copy(alpha = (nodeFrame.lightRays * 0.16f).coerceIn(0f, 0.28f)),
          start = Offset(rx, 0f),
          end = Offset(rx - w * 0.25f, h),
          strokeWidth = (18f * nodeFrame.lightRays).dp.toPx(),
        )
      }
    }

    // Deep Glow / Bloom
    val glowStrength = maxOf(glowFx?.intensity ?: 0f, nodeFrame.glowAmount, nodeFrame.deepGlowAmount)
    if (glowStrength > 0.02f) {
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color.White.copy(alpha = (glowStrength * 0.26f).coerceIn(0f, 0.38f)), Color.Transparent),
          center = Offset(cx, cy),
          radius = maxOf(w, h) * 0.68f,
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
      nodeFrame.whiteFlash,
      nodeFrame.rgbFlash,
      animeFrame.flashBoost,
    )
    if (flashStrength > 0.02f) {
      val flashColor = when {
        nodeFrame.rgbFlash > maxOf(nodeFrame.whiteFlash, animeFrame.flashBoost) -> Color(0xFF93C5FD)
        flashFx?.fxId?.contains("black") == true -> Color.Black
        else -> Color.White
      }
      drawRect(color = flashColor.copy(alpha = (flashStrength * 0.78f).coerceIn(0f, 0.85f)))
    }

    // Halftone dot grid + Manga Ink emphasis
    val halftoneAmt = maxOf(nodeFrame.halftoneAmount, animeFx.mangaInk * 0.55f)
    if (halftoneAmt > 0.05f) {
      val step = 12.dp.toPx()
      var hx = step / 2f
      while (hx < w) {
        var hy = step / 2f
        while (hy < h) {
          drawCircle(
            color = Color.Black.copy(alpha = (halftoneAmt * 0.42f).coerceIn(0f, 0.55f)),
            radius = (2.2f * halftoneAmt).dp.toPx(),
            center = Offset(hx, hy),
          )
          hy += step
        }
        hx += step
      }
    }

    // CRT Scanlines / 90s VHS Retro Tracking / Film Grain
    val grainAmt = maxOf(scanlinesFx?.intensity ?: 0f, nodeFrame.filmGrain, animeFx.vhsRetro * 0.85f)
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
      nodeFrame.vignette,
      nodeFrame.maskAmount * 0.85f,
      animeFx.mangaInk * 0.45f,
    )
    if (vigStrength > 0.02f) {
      drawRect(
        brush = Brush.radialGradient(
          colors = listOf(Color.Transparent, Color.Black.copy(alpha = (vigStrength * 0.78f).coerceIn(0f, 0.88f))),
          center = Offset(cx, cy),
          radius = maxOf(w, h) * 0.68f,
        ),
      )
    }

    // 2.39:1 / Anamorphic Cinema Letterbox Bars
    if (animeFx.letterboxRatio > 0.01f) {
      val barH = (h * animeFx.letterboxRatio * 0.16f).coerceIn(0f, h * 0.22f)
      drawRect(color = Color.Black, topLeft = Offset.Zero, size = Size(w, barH))
      drawRect(color = Color.Black, topLeft = Offset(0f, h - barH), size = Size(w, barH))
    }
  }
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
