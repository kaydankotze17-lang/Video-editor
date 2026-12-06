package com.example.vanta.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.time.RationalRate
import com.example.vanta.data.project.SavedProjectSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ResolutionPresets = listOf(
  Triple("1080p HD (16:9)", 1920, 1080),
  Triple("9:16 Vertical (Reels/Shorts)", 1080, 1920),
  Triple("1:1 Square", 1080, 1080),
  Triple("720p Proxy (16:9)", 1280, 720),
  Triple("4K UHD (16:9)", 3840, 2160),
)

@Composable
fun NewProjectDialog(
  onDismiss: () -> Unit,
  onCreate: (name: String, width: Int, height: Int, rate: RationalRate) -> Unit,
) {
  var name by remember { mutableStateOf("AMV Project") }
  var selectedResIdx by remember { mutableIntStateOf(0) }
  var selectedRate by remember { mutableStateOf(RationalRate.FPS_60) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("New VANTA Project", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Project Name", style = MaterialTheme.typography.bodySmall) },
          singleLine = true,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )

        Text("Sequence Resolution", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          ResolutionPresets.forEachIndexed { idx, (label, _, _) ->
            SelectableOptionRow(label = label, selected = selectedResIdx == idx) {
              selectedResIdx = idx
            }
          }
        }

        Text("Frame Rate (Rational)", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(RationalRate.FPS_24, RationalRate.FPS_30, RationalRate.FPS_60, RationalRate.FPS_120).forEach { rate ->
            val selected = selectedRate == rate
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                .border(1.dp, if (selected) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable { selectedRate = rate }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
              Text(rate.label, style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val (_, w, h) = ResolutionPresets[selectedResIdx]
        onCreate(name, w, h, selectedRate)
      }) {
        Text("Create", color = VantaColors.AccentBlue)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun SequenceSettingsDialog(
  currentWidth: Int,
  currentHeight: Int,
  currentRate: RationalRate,
  onDismiss: () -> Unit,
  onApply: (width: Int, height: Int, rate: RationalRate) -> Unit,
) {
  val initialIdx = ResolutionPresets.indexOfFirst { it.second == currentWidth && it.third == currentHeight }
    .takeIf { it >= 0 } ?: 0
  var selectedResIdx by remember { mutableIntStateOf(initialIdx) }
  var selectedRate by remember { mutableStateOf(currentRate) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("Sequence Settings", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Canvas Aspect & Resolution", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          ResolutionPresets.forEachIndexed { idx, (label, _, _) ->
            SelectableOptionRow(label = label, selected = selectedResIdx == idx) {
              selectedResIdx = idx
            }
          }
        }
        Text("Rational Timebase", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          RationalRate.Presets.forEach { rate ->
            SelectableOptionRow(label = rate.label, selected = selectedRate == rate) {
              selectedRate = rate
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = {
        val (_, w, h) = ResolutionPresets[selectedResIdx]
        onApply(w, h, selectedRate)
      }) {
        Text("Apply", color = VantaColors.AccentBlue)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun RenameProjectDialog(
  currentName: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var text by remember { mutableStateOf(currentName) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("Rename Project", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.AccentBlue,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedTextColor = VantaColors.SilverPrimary,
          unfocusedTextColor = VantaColors.SilverPrimary,
        ),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(text) }) {
        Text("Rename", color = VantaColors.AccentBlue)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun OpenProjectDialog(
  projects: List<SavedProjectSummary>,
  onDismiss: () -> Unit,
  onOpen: (String) -> Unit,
) {
  val dateFmt = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("Local VANTA Projects", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      if (projects.isEmpty()) {
        Text("No saved projects yet.", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 260.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(projects, key = { it.id }) { item ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable { onOpen(item.id) }
                .padding(8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(item.name, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
                Text(
                  "${item.clipCount} clip(s) · ${dateFmt.format(Date(item.updatedAtEpochMs))}",
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                )
              }
              Text("OPEN", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun ExportedJsonDialog(
  jsonText: String,
  onDismiss: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("Versioned Project JSON (v1)", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 280.dp)
          .background(VantaColors.AppBackground, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .verticalScroll(rememberScrollState())
          .padding(8.dp),
      ) {
        Text(
          text = jsonText,
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverSecondary,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { clipboard.setText(AnnotatedString(jsonText)) }) {
        Text("Copy JSON", color = VantaColors.AccentBlue)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun CubeLutExportDialog(
  lutText: String,
  onDismiss: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("3D .cube LUT Export", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 260.dp)
          .background(VantaColors.AppBackground, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .verticalScroll(rememberScrollState())
          .padding(8.dp),
      ) {
        Text(
          text = lutText,
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverSecondary,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { clipboard.setText(AnnotatedString(lutText)) }) {
        Text("Copy .cube", color = VantaColors.AccentBlue)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun RoadmapStatusDialog(onDismiss: () -> Unit) {
  val capabilities = listOf(
    "Unified Offline VANTA Studio Engine (All FX + Looks + Nodes)" to true,
    "60fps Decoupled Video Player & Timeline Scrubbing" to true,
    "Multi-Track Timeline, Trim, Split, Ripple & Undo/Redo" to true,
    "Node Motion Studio (Simple & Advanced Graphs)" to true,
    "32 Built-In Anime & Phonk Looks + Kinetic Captions" to true,
    "60 Offline Visual FX + 2D/3D Camera + Velocity Curves" to true,
    "Built-In Color Grading Wheels & .cube LUT Import/Export" to true,
    "Offline Audio & SFX Pack + Media3 Hardware MP4 Export" to true,
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("VANTA Unified Engine", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 320.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        capabilities.forEach { (title, implemented) ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
              .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
              .padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = title,
              style = MaterialTheme.typography.bodySmall,
              color = if (implemented) VantaColors.SilverPrimary else VantaColors.SilverMuted,
              modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = if (implemented) "ACTIVE" else "PLANNED",
              style = VantaMonoSmallStyle,
              color = if (implemented) VantaColors.SavedGreen else VantaColors.SilverMuted,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Done", color = VantaColors.AccentBlue)
      }
    },
  )
}

@Composable
private fun SelectableOptionRow(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(8.dp))
      .background(if (selected) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
      .border(1.dp, if (selected) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(text = label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
    if (selected) {
      Text(text = "ACTIVE", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
    }
  }
}

@Composable
fun VantaLoadingScreen(
  progress: Float,
  stageLabel: String,
  modifier: Modifier = Modifier,
) {
  val animatedProgress by animateFloatAsState(
    targetValue = progress.coerceIn(0f, 1f),
    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
    label = "vanta_splash_progress",
  )
  val pulseTransition = rememberInfiniteTransition(label = "vanta_splash_pulse")
  val pulseScale by pulseTransition.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.05f,
    animationSpec = infiniteRepeatable(
      animation = tween(1100, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_scale",
  )
  val glowAlpha by pulseTransition.animateFloat(
    initialValue = 0.25f,
    targetValue = 0.55f,
    animationSpec = infiniteRepeatable(
      animation = tween(1100, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse,
    ),
    label = "pulse_alpha",
  )

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.radialGradient(
          colors = listOf(
            VantaColors.AccentBlueMuted.copy(alpha = 0.65f),
            VantaColors.StudioCanvas,
            VantaColors.AppBackground,
          ),
        ),
      )
      .testTag("vanta_loading_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp),
      modifier = Modifier.padding(32.dp),
    ) {
      Box(
        modifier = Modifier
          .size(80.dp)
          .scale(pulseScale)
          .clip(RoundedCornerShape(22.dp))
          .background(
            Brush.linearGradient(
              listOf(VantaColors.PanelHeader, VantaColors.PanelSurface),
            ),
          )
          .border(
            1.5.dp,
            Brush.linearGradient(
              listOf(
                VantaColors.AccentBlue.copy(alpha = glowAlpha),
                VantaColors.ActiveBorder,
              ),
            ),
            RoundedCornerShape(22.dp),
          ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "V",
          style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.SilverPrimary,
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = "VANTA",
          style = MaterialTheme.typography.headlineSmall.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 5.sp,
          ),
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "UNIFIED MOTION STUDIO · #${com.example.BuildConfig.VERSION_CODE}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }

      Column(
        modifier = Modifier.width(220.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LinearProgressIndicator(
          progress = { animatedProgress },
          modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape),
          color = VantaColors.AccentBlue,
          trackColor = VantaColors.ControlSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = stageLabel,
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverSecondary,
          )
          Text(
            text = "${(animatedProgress * 100).toInt()}%",
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverPrimary,
          )
        }
      }
    }
  }
}
