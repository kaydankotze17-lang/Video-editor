package com.example.vanta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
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
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                .border(1.dp, if (selected) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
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
                .clip(RoundedCornerShape(2.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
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
          .background(VantaColors.OledBlack, RoundedCornerShape(2.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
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
          .background(VantaColors.OledBlack, RoundedCornerShape(2.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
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
  val phases = listOf(
    "Phase 1: Studio Workspace & Versioned JSON Model" to true,
    "Phase 2: Media Importing & Multi-Track Timeline" to true,
    "Phase 3: Playback, Trim, Split, Ripple & Undo/Redo" to true,
    "Phase 4: VANTA 2D/3D Camera Engine" to true,
    "Phase 5: VANTA Velocity & Bézier Graph Editor" to true,
    "Phase 6: VANTA Ripple Distortion Engine" to true,
    "Phase 7: VANTA CC Studio (Wheels, Sliders, .cube LUT)" to true,
    "Phase 8: VANTA 60-Effect FX Browser & Presets" to true,
    "Phase 9: Node Compositing Graph Engine" to true,
    "Phase 10: VANTA Audio Library & PCM SFX Pack" to true,
    "Phase 11: On-Device AI Beat / Scene / Track / Reframe" to true,
    "Phase 12: Media3 Hardware MP4 Export Pipeline" to true,
  )

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("VANTA Engine Status", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 320.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        phases.forEach { (title, implemented) ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .background(VantaColors.StudioCanvas, RoundedCornerShape(2.dp))
              .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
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
      .clip(RoundedCornerShape(2.dp))
      .background(if (selected) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
      .border(1.dp, if (selected) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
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
fun AppUpdateDialog(
  repoSlug: String,
  updateState: com.example.vanta.data.update.UpdateCheckState,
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
      Text("Repository Auto-Updates", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Installed Build: #${com.example.BuildConfig.VERSION_CODE} (${com.example.BuildConfig.VERSION_NAME})",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverSecondary,
        )
        OutlinedTextField(
          value = repoInput,
          onValueChange = { repoInput = it },
          label = { Text("GitHub Repo (owner/repo)", style = MaterialTheme.typography.bodySmall) },
          placeholder = { Text("username/vanta", style = MaterialTheme.typography.bodySmall) },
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
          is com.example.vanta.data.update.UpdateCheckState.Idle -> {
            Text(
              text = "Every push to your GitHub repo builds & publishes VANTA-latest.apk automatically.",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverMuted,
            )
          }
          is com.example.vanta.data.update.UpdateCheckState.Checking -> {
            Text("Checking GitHub Releases...", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          }
          is com.example.vanta.data.update.UpdateCheckState.Error -> {
            Text(updateState.message, style = MaterialTheme.typography.bodySmall, color = VantaColors.MarkerAmber)
          }
          is com.example.vanta.data.update.UpdateCheckState.Ready -> {
            val info = updateState.info
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .background(VantaColors.StudioCanvas, RoundedCornerShape(3.dp))
                .border(
                  1.dp,
                  if (info.isUpdateAvailable) VantaColors.SavedGreen else VantaColors.HairlineBorder,
                  RoundedCornerShape(3.dp),
                )
                .padding(8.dp),
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = if (info.isUpdateAvailable) {
                  "NEW BUILD AVAILABLE: ${info.releaseTitle}"
                } else {
                  "UP TO DATE (${info.releaseTitle})"
                },
                style = VantaMonoSmallStyle,
                color = if (info.isUpdateAvailable) VantaColors.SavedGreen else VantaColors.AccentBlue,
              )
              Text(
                text = info.releaseNotes,
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverSecondary,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      val ready = updateState as? com.example.vanta.data.update.UpdateCheckState.Ready
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = {
          if (repoInput.trim() != repoSlug.trim()) {
            onSaveAndCheckRepo(repoInput)
          } else {
            onCheckNow()
          }
        }) {
          Text("Check Repo", color = VantaColors.AccentBlue)
        }
        if (ready != null) {
          TextButton(onClick = { onDownloadApk(ready.info.downloadUrl) }) {
            Text(
              text = if (ready.info.isUpdateAvailable) "Download Update" else "Download APK",
              color = if (ready.info.isUpdateAvailable) VantaColors.SavedGreen else VantaColors.SilverPrimary,
            )
          }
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
