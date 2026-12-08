package com.example.vanta.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SecurityUpdateWarning
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.data.update.AppUpdateInfo
import com.example.vanta.data.update.GitHubUpdateChecker
import com.example.vanta.data.update.UpdateCheckState
import com.example.vanta.data.update.WhatsNewCategory
import com.example.vanta.data.update.WhatsNewHighlight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class ConfettiParticle(
  val xFraction: Float,
  val yBase: Float,
  val speed: Float,
  val radiusDp: Float,
  val phase: Float,
  val color: Color,
  val isRibbon: Boolean,
)

@Composable
fun WhatsNewDialog(
  title: String,
  bullets: List<String>,
  highlights: List<WhatsNewHighlight> = emptyList(),
  onDismiss: () -> Unit,
  onCheckRepoUpdates: () -> Unit,
) {
  val displayHighlights = remember(bullets, highlights) {
    highlights.ifEmpty { GitHubUpdateChecker.parseWhatsNewHighlights(bullets) }
  }
  var revealed by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { revealed = true }

  val infinite = rememberInfiniteTransition(label = "whats_new_celebration")
  val driftState = infinite.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 5200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "confetti_drift",
  )
  val pulseState = infinite.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.06f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "emblem_pulse",
  )

  val particles = remember {
    listOf(
      ConfettiParticle(0.10f, 0.25f, 1.0f, 5f, 0.2f, VantaColors.SavedGreen, true),
      ConfettiParticle(0.22f, 0.70f, 1.3f, 4f, 1.4f, VantaColors.AccentBlue, false),
      ConfettiParticle(0.35f, 0.18f, 0.9f, 5.5f, 2.1f, VantaColors.KeyframeDiamond, true),
      ConfettiParticle(0.50f, 0.45f, 1.2f, 3.5f, 0.7f, VantaColors.NodeProcedural, false),
      ConfettiParticle(0.68f, 0.22f, 1.1f, 5f, 2.8f, VantaColors.NodeFx, true),
      ConfettiParticle(0.80f, 0.65f, 1.4f, 4f, 1.1f, VantaColors.SavedGreen, false),
      ConfettiParticle(0.90f, 0.30f, 0.85f, 5f, 3.6f, VantaColors.MarkerAmber, true),
      ConfettiParticle(0.16f, 0.50f, 1.15f, 3.2f, 4.0f, VantaColors.NodeFx, false),
      ConfettiParticle(0.75f, 0.42f, 0.95f, 4.5f, 2.4f, VantaColors.AccentBlue, true),
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 20.dp)
        .widthIn(max = 520.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .border(
          1.dp,
          Brush.linearGradient(
            listOf(
              VantaColors.AccentBlue.copy(alpha = 0.7f),
              VantaColors.SavedGreen.copy(alpha = 0.5f),
              VantaColors.HairlineBorder,
            ),
          ),
          RoundedCornerShape(24.dp),
        )
        .testTag("whats_new_celebration_dialog"),
      color = VantaColors.PanelHeader,
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
      ) {
        // Celebratory Hero Banner with live Confetti & Starlight Canvas
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(
                  VantaColors.AccentBlueMuted.copy(alpha = 0.92f),
                  VantaColors.PanelHeader,
                ),
              ),
            )
            .padding(horizontal = 20.dp, vertical = 20.dp),
        ) {
          Canvas(modifier = Modifier.matchParentSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            val drift = driftState.value
            val safeBandH = (size.height * 0.95f).coerceAtLeast(1f)
            particles.forEach { p ->
              val angle = (drift * 2f * PI.toFloat() * p.speed) + p.phase
              val cx = size.width * p.xFraction + cos(angle) * 8.dp.toPx()
              val cy = ((size.height * p.yBase + drift * size.height * 0.45f) % safeBandH)
              val r = p.radiusDp.dp.toPx()
              if (p.isRibbon) {
                rotate(degrees = (drift * 360f * p.speed + p.phase * 40f), pivot = Offset(cx, cy)) {
                  drawRect(
                    color = p.color.copy(alpha = 0.72f),
                    topLeft = Offset(cx - r * 1.1f, cy - r * 0.45f),
                    size = Size(r * 2.2f, r * 0.9f),
                  )
                }
              } else {
                // 4-point sparkle
                val path = Path().apply {
                  moveTo(cx, cy - r * 1.4f)
                  lineTo(cx + r * 0.45f, cy - r * 0.45f)
                  lineTo(cx + r * 1.4f, cy)
                  lineTo(cx + r * 0.45f, cy + r * 0.45f)
                  lineTo(cx, cy + r * 1.4f)
                  lineTo(cx - r * 0.45f, cy + r * 0.45f)
                  lineTo(cx - r * 1.4f, cy)
                  lineTo(cx - r * 0.45f, cy - r * 0.45f)
                  close()
                }
                drawPath(path = path, color = p.color.copy(alpha = 0.85f))
              }
            }
          }

          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Box(
              modifier = Modifier
                .size(60.dp)
                .graphicsLayer {
                  val s = pulseState.value
                  scaleX = s
                  scaleY = s
                }
                .clip(RoundedCornerShape(18.dp))
                .background(
                  Brush.linearGradient(
                    listOf(VantaColors.AccentBlue, VantaColors.SavedGreen),
                  ),
                )
                .border(1.5.dp, VantaColors.SilverPrimary.copy(alpha = 0.65f), RoundedCornerShape(18.dp)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = "New Nerd Motion Release",
                tint = VantaColors.DeepInk,
                modifier = Modifier.size(30.dp),
              )
            }

            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(20.dp))
                  .background(VantaColors.SavedGreen.copy(alpha = 0.22f))
                  .border(1.dp, VantaColors.SavedGreen, RoundedCornerShape(20.dp))
                  .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = "NEWLY UPGRADED",
                  style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
                  color = VantaColors.SavedGreen,
                )
              }
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(20.dp))
                  .background(VantaColors.ControlSurface)
                  .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(20.dp))
                  .padding(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = "Build #${BuildConfig.VERSION_CODE} · v${BuildConfig.VERSION_NAME}",
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverPrimary,
                )
              }
            }

            Text(
              text = title,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
              textAlign = TextAlign.Center,
            )

            Text(
              text = "Everything is unlocked & tuned for smooth anime edits, crisp velocity ramps, and effortless mobile workflows.",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverSecondary,
              textAlign = TextAlign.Center,
            )

            // Studio capability pills
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StudioPerkPill("1-Engine Studio", VantaColors.AccentBlue)
              StudioPerkPill("60fps Smooth", VantaColors.SavedGreen)
              StudioPerkPill("Offline Ready", VantaColors.KeyframeDiamond)
            }
          }
        }

        // Scrollable Highlight Cards
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 310.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          displayHighlights.forEachIndexed { idx, item ->
            AnimatedVisibility(
              visible = revealed,
              enter = fadeIn(tween(240, delayMillis = (idx * 55).coerceAtMost(240))) +
                slideInVertically(
                  animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                  initialOffsetY = { it / 3 },
                ) +
                scaleIn(initialScale = 0.96f, animationSpec = tween(220)),
            ) {
              WhatsNewHighlightCard(item)
            }
          }
        }

        // Celebratory Bottom Actions
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(VantaColors.StudioCanvas.copy(alpha = 0.72f))
            .padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(
              containerColor = VantaColors.AccentBlue,
              contentColor = VantaColors.DeepInk,
            ),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("whats_new_dismiss_button"),
          ) {
            Icon(
              imageVector = Icons.Default.RocketLaunch,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Let's Create!",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
          ) {
            TextButton(
              onClick = onCheckRepoUpdates,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("whats_new_sync_updates_button"),
            ) {
              Icon(
                imageVector = Icons.Default.SystemUpdate,
                contentDescription = null,
                tint = VantaColors.SilverSecondary,
                modifier = Modifier.size(15.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Check for Newer Builds & Packs",
                style = MaterialTheme.typography.labelMedium,
                color = VantaColors.SilverSecondary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StudioPerkPill(label: String, accent: Color) {
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(accent.copy(alpha = 0.14f))
      .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Icon(
      imageVector = Icons.Default.CheckCircle,
      contentDescription = null,
      tint = accent,
      modifier = Modifier.size(11.dp),
    )
    Text(
      text = label,
      style = VantaMonoSmallStyle,
      color = accent,
    )
  }
}

@Composable
private fun WhatsNewHighlightCard(item: WhatsNewHighlight) {
  val (accent, icon) = when (item.category) {
    WhatsNewCategory.NEW -> VantaColors.SavedGreen to Icons.Default.NewReleases
    WhatsNewCategory.ENGINE -> VantaColors.AccentBlue to Icons.Default.Bolt
    WhatsNewCategory.FX -> VantaColors.NodeFx to Icons.Default.AutoAwesome
    WhatsNewCategory.PERFORMANCE -> VantaColors.KeyframeDiamond to Icons.Default.Speed
    WhatsNewCategory.POLISH -> VantaColors.NodeProcedural to Icons.Default.Verified
  }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
      .padding(12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Box(
      modifier = Modifier
        .size(36.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(accent.copy(alpha = 0.16f))
        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = item.category.badge,
        tint = accent,
        modifier = Modifier.size(19.dp),
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.16f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            text = item.category.badge,
            style = VantaMonoSmallStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = accent,
          )
        }
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
          color = VantaColors.SilverPrimary,
        )
      }
      if (item.description != item.title) {
        Text(
          text = item.description,
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverSecondary,
        )
      }
    }
  }
}

@Composable
fun NewUpdateAvailableDialog(
  info: AppUpdateInfo,
  onUpdateNow: (String) -> Unit,
  onOpenDetails: () -> Unit,
  onLater: () -> Unit,
) {
  val infinite = rememberInfiniteTransition(label = "update_popup_pulse")
  val badgeScaleState = infinite.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.07f,
    animationSpec = infiniteRepeatable(
      animation = tween(1000, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "update_badge_scale",
  )

  Dialog(
    onDismissRequest = onLater,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .padding(horizontal = 20.dp)
        .widthIn(max = 460.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .border(
          1.2.dp,
          Brush.linearGradient(
            listOf(VantaColors.SavedGreen, VantaColors.AccentBlue),
          ),
          RoundedCornerShape(22.dp),
        )
        .testTag("new_update_available_popup"),
      color = VantaColors.PanelHeader,
      tonalElevation = 10.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .graphicsLayer {
                val s = badgeScaleState.value
                scaleX = s
                scaleY = s
              }
              .clip(RoundedCornerShape(14.dp))
              .background(VantaColors.SavedGreen.copy(alpha = 0.2f))
              .border(1.2.dp, VantaColors.SavedGreen, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Default.SystemUpdate,
              contentDescription = "New Update Available",
              tint = VantaColors.SavedGreen,
              modifier = Modifier.size(26.dp),
            )
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = "NEW UPDATE AVAILABLE",
              style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SavedGreen,
            )
            Text(
              text = info.releaseTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
            )
          }
        }

        // Version Comparison Strip
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Build #${info.currentBuildNumber}",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
            )
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              tint = VantaColors.SavedGreen,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "Build #${info.latestBuildNumber}",
              style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SavedGreen,
            )
          }
          if (info.apkSizeLabel.isNotBlank()) {
            Text(
              text = info.apkSizeLabel,
              style = VantaMonoSmallStyle,
              color = VantaColors.AccentBlue,
            )
          }
        }

        if (info.syncedPresetsCount > 0) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(VantaColors.AccentBlueMuted.copy(alpha = 0.55f))
              .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = VantaColors.AccentBlue,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "${info.syncedPresetsCount} studio preset pack(s) already synced in-app!",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverPrimary,
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 175.dp)
            .verticalScroll(rememberScrollState())
            .clip(RoundedCornerShape(12.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          Text(
            text = "What's included in this release:",
            style = MaterialTheme.typography.labelMedium,
            color = VantaColors.SilverSecondary,
          )
          info.changelogBullets.take(5).forEach { bullet ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Box(
                modifier = Modifier
                  .padding(top = 6.dp)
                  .size(5.dp)
                  .clip(CircleShape)
                  .background(VantaColors.SavedGreen),
              )
              Text(
                text = bullet,
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverPrimary,
              )
            }
          }
        }

        Button(
          onClick = { onUpdateNow(info.downloadUrl) },
          colors = ButtonDefaults.buttonColors(
            containerColor = VantaColors.SavedGreen,
            contentColor = VantaColors.DeepInk,
          ),
          shape = RoundedCornerShape(13.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("update_popup_install_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Download,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Update Now",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          TextButton(
            onClick = onOpenDetails,
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text("Sync & Repo Settings", color = VantaColors.AccentBlue)
          }
          TextButton(
            onClick = onLater,
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("update_popup_later_button"),
          ) {
            Text("Later", color = VantaColors.SilverSecondary)
          }
        }
      }
    }
  }
}

/**
 * Full-screen, non-dismissible lockout gate rendered when the installed app version
 * is strictly older than the minimum required build. Makes outdated builds completely unusable.
 */
@Composable
fun OutdatedVersionLockoutScreen(
  info: AppUpdateInfo,
  isRechecking: Boolean,
  onDownloadUpdate: (String) -> Unit,
  onRecheckVersion: () -> Unit,
  modifier: Modifier = Modifier,
) {
  // Consume system back navigation so the user cannot back out of the outdated gate
  BackHandler(enabled = true) { /* Intentionally blocked for outdated builds */ }

  val pulseTransition = rememberInfiniteTransition(label = "lockout_shield_pulse")
  val ringAlpha by pulseTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 0.95f,
    animationSpec = infiniteRepeatable(
      animation = tween(1200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "lockout_ring_alpha",
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.radialGradient(
          colors = listOf(
            VantaColors.WarningRed.copy(alpha = 0.18f),
            VantaColors.StudioCanvas,
            VantaColors.AppBackground,
          ),
        ),
      )
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(24.dp)
      .testTag("outdated_version_lockout_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier = Modifier
        .widthIn(max = 480.dp)
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(VantaColors.PanelHeader)
        .border(
          1.5.dp,
          Brush.linearGradient(
            listOf(
              VantaColors.WarningRed.copy(alpha = ringAlpha),
              VantaColors.MarkerAmber.copy(alpha = 0.65f),
            ),
          ),
          RoundedCornerShape(24.dp),
        )
        .verticalScroll(rememberScrollState())
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Box(
        modifier = Modifier
          .size(72.dp)
          .clip(RoundedCornerShape(20.dp))
          .background(VantaColors.WarningRed.copy(alpha = 0.16f))
          .border(1.5.dp, VantaColors.WarningRed.copy(alpha = ringAlpha), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Default.SecurityUpdateWarning,
          contentDescription = "Update Required",
          tint = VantaColors.WarningRed,
          modifier = Modifier.size(38.dp),
        )
      }

      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(VantaColors.WarningRed.copy(alpha = 0.18f))
            .border(1.dp, VantaColors.WarningRed, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
          Text(
            text = "VERSION DISABLED · UPDATE REQUIRED",
            style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
            color = VantaColors.WarningRed,
          )
        }

        Text(
          text = "This Version of Nerd Motion Is Too Outdated",
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.SilverPrimary,
          textAlign = TextAlign.Center,
        )

        Text(
          text = info.lockoutReason.ifBlank {
            "Installed Build #${info.currentBuildNumber} is no longer compatible with current Nerd Motion studio projects and updates. Please install Build #${info.minSupportedBuildNumber} or newer to continue."
          },
          style = MaterialTheme.typography.bodyMedium,
          color = VantaColors.SilverSecondary,
          textAlign = TextAlign.Center,
        )
      }

      // Telemetry Summary
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.StudioCanvas)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        LockoutMetric("YOUR BUILD", "#${info.currentBuildNumber}", VantaColors.WarningRed)
        LockoutMetric("MINIMUM", "#${info.minSupportedBuildNumber}", VantaColors.MarkerAmber)
        LockoutMetric("LATEST", "#${info.latestBuildNumber}", VantaColors.SavedGreen)
      }

      if (info.changelogBullets.isNotEmpty()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Included in ${info.releaseTitle}:",
            style = MaterialTheme.typography.labelMedium,
            color = VantaColors.SilverSecondary,
          )
          info.changelogBullets.take(4).forEach { bullet ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(7.dp),
              verticalAlignment = Alignment.Top,
            ) {
              Box(
                modifier = Modifier
                  .padding(top = 6.dp)
                  .size(5.dp)
                  .clip(CircleShape)
                  .background(VantaColors.AccentBlue),
              )
              Text(
                text = bullet,
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverPrimary,
              )
            }
          }
        }
      }

      Button(
        onClick = { onDownloadUpdate(info.downloadUrl) },
        colors = ButtonDefaults.buttonColors(
          containerColor = VantaColors.WarningRed,
          contentColor = VantaColors.DeepInk,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 50.dp)
          .testTag("lockout_update_now_button"),
      ) {
        Icon(
          imageVector = Icons.Default.Download,
          contentDescription = null,
          modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = if (info.apkSizeLabel.isNotBlank()) {
            "Download Required Update (${info.apkSizeLabel})"
          } else {
            "Download Required Update"
          },
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        )
      }

      OutlinedButton(
        onClick = onRecheckVersion,
        enabled = !isRechecking,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
          .testTag("lockout_recheck_button"),
      ) {
        if (isRechecking) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = VantaColors.AccentBlue,
          )
          Spacer(Modifier.width(8.dp))
          Text("Checking latest version...", color = VantaColors.SilverSecondary)
        } else {
          Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            tint = VantaColors.SilverSecondary,
            modifier = Modifier.size(17.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("Re-check Version Status", color = VantaColors.SilverSecondary)
        }
      }
    }
  }
}

@Composable
private fun LockoutMetric(label: String, value: String, color: Color) {
  Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(label, style = VantaMonoSmallStyle.copy(fontSize = 10.sp), color = VantaColors.SilverMuted)
    Text(value, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = color)
  }
}

@Composable
fun AppUpdateDialog(
  repoSlug: String,
  updateState: UpdateCheckState,
  onSaveAndCheckRepo: (String) -> Unit,
  onCheckNow: () -> Unit,
  onDownloadApk: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var repoInput by remember(repoSlug) { mutableStateOf(repoSlug) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.SystemUpdate,
          contentDescription = null,
          tint = VantaColors.AccentBlue,
          modifier = Modifier.size(20.dp),
        )
        Text("Nerd Motion Auto-Updater", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Installed Build: #${BuildConfig.VERSION_CODE} (${BuildConfig.VERSION_NAME})",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverSecondary,
        )
        OutlinedTextField(
          value = repoInput,
          onValueChange = { repoInput = it },
          label = { Text("GitHub Repo (owner/repo)", style = MaterialTheme.typography.bodySmall) },
          placeholder = { Text("username/nerd-motion", style = MaterialTheme.typography.bodySmall) },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )

        when (updateState) {
          is UpdateCheckState.Idle -> {
            Text(
              text = "Tap Sync & Check to inspect the latest GitHub release, sync studio preset packs in-app, and get alerted whenever a new build is ready.",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverMuted,
            )
          }
          is UpdateCheckState.Checking -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("Checking GitHub releases & syncing packs...", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp), color = VantaColors.AccentBlue)
            }
          }
          is UpdateCheckState.Error -> {
            Text(updateState.message, style = MaterialTheme.typography.bodySmall, color = VantaColors.MarkerAmber)
          }
          is UpdateCheckState.Ready -> {
            val info = updateState.info
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState())
                .background(VantaColors.StudioCanvas, RoundedCornerShape(10.dp))
                .border(
                  1.dp,
                  if (info.isUpdateAvailable) VantaColors.SavedGreen else VantaColors.AccentBlue.copy(alpha = 0.6f),
                  RoundedCornerShape(10.dp),
                )
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = when {
                  info.isUpdateAvailable -> "UPDATE READY · #${info.latestBuildNumber} (${info.releaseTitle})"
                  info.syncedPresetsCount > 0 -> "SYNCED ${info.syncedPresetsCount} PACK(S) · ${info.releaseTitle}"
                  else -> "UP TO DATE · ${info.releaseTitle}"
                },
                style = VantaMonoSmallStyle,
                color = if (info.isUpdateAvailable || info.syncedPresetsCount > 0) VantaColors.SavedGreen else VantaColors.AccentBlue,
              )
              if (info.minSupportedBuildNumber > 1) {
                Text(
                  text = "Minimum Supported Build: #${info.minSupportedBuildNumber}",
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                )
              }
              info.changelogBullets.forEach { bullet ->
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.Top,
                ) {
                  Box(
                    modifier = Modifier
                      .padding(top = 5.dp)
                      .size(5.dp)
                      .clip(CircleShape)
                      .background(VantaColors.AccentBlue),
                  )
                  Text(
                    text = bullet,
                    style = MaterialTheme.typography.bodySmall,
                    color = VantaColors.SilverSecondary,
                  )
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      val ready = updateState as? UpdateCheckState.Ready
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (ready != null && ready.info.isUpdateAvailable) {
          Button(
            onClick = { onDownloadApk(ready.info.downloadUrl) },
            colors = ButtonDefaults.buttonColors(
              containerColor = VantaColors.SavedGreen,
              contentColor = VantaColors.DeepInk,
            ),
            modifier = Modifier
              .heightIn(min = 40.dp)
              .testTag("update_download_apk_button"),
          ) {
            Text("Install Update", fontWeight = FontWeight.Bold)
          }
        }
        TextButton(
          onClick = {
            if (repoInput.trim() != repoSlug.trim()) {
              onSaveAndCheckRepo(repoInput)
            } else {
              onCheckNow()
            }
          },
          modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag("update_sync_now_button"),
        ) {
          Text(
            text = if (updateState is UpdateCheckState.Checking) "Checking..." else "Sync & Check",
            color = VantaColors.AccentBlue,
          )
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.SilverSecondary)
      }
    },
  )
}
