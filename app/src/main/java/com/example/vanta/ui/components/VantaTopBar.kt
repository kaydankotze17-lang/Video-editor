package com.example.vanta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.PreviewResolution
import com.example.vanta.core.model.SaveStatus
import com.example.vanta.data.update.UpdateCheckState
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.VantaStudioUiState

@Composable
fun VantaTopBar(
  state: VantaStudioUiState,
  onOpenHome: () -> Unit,
  onNewProject: () -> Unit,
  onOpenProject: () -> Unit,
  onSaveProject: () -> Unit,
  onExportJson: () -> Unit,
  onOpenExport: () -> Unit,
  onImportVisualMedia: () -> Unit,
  onImportAudioMedia: () -> Unit,
  onRenameProject: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onToggleSafeGuides: () -> Unit,
  onSequenceSettings: () -> Unit,
  onSelectPreviewResolution: (PreviewResolution) -> Unit,
  onAddVideoTrack: () -> Unit,
  onAddAudioTrack: () -> Unit,
  onAddMarker: () -> Unit,
  onOpenRoadmap: () -> Unit,
  onOpenUpdates: () -> Unit,
  onOpenWhatsNew: () -> Unit = {},
  onExitCompound: () -> Unit = {},
  onOpenSearch: () -> Unit = {},
  onOpenHistory: () -> Unit = {},
  onOpenProHub: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var studioMenuOpen by remember { mutableStateOf(false) }
  val hasUpdate = (state.updateCheckState as? UpdateCheckState.Ready)?.info?.isUpdateAvailable == true
  val statusColor = when (state.saveStatus) {
    SaveStatus.SAVED -> VantaColors.SavedGreen
    SaveStatus.UNSAVED -> VantaColors.UnsavedAmber
    SaveStatus.SAVING -> VantaColors.AccentBlue
    SaveStatus.RECOVERED -> VantaColors.MarkerAmber
  }

  Column(modifier = modifier.fillMaxWidth().background(VantaColors.PanelSurface)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
    // Clean Close / Back to Home Icon (CapCut style)
    IconButton(
      onClick = onOpenHome,
      modifier = Modifier
        .size(34.dp)
        .testTag("top_home_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Close,
        contentDescription = "Back to Home",
        tint = VantaColors.SilverPrimary,
        modifier = Modifier.size(19.dp),
      )
    }

    // Project Title + Subtle Save Dot
    Row(
      modifier = Modifier
        .weight(1f)
        .clip(RoundedCornerShape(6.dp))
        .clickable(onClick = onRenameProject)
        .padding(horizontal = 6.dp, vertical = 6.dp)
        .testTag("project_name_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(statusColor),
      )
      Text(
        text = state.project.name,
        style = MaterialTheme.typography.titleSmall,
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    // Repo Update pill (only when an update is actually ready)
    if (hasUpdate) {
      Row(
        modifier = Modifier
          .height(26.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(VantaColors.SavedGreen.copy(alpha = 0.2f))
          .border(1.dp, VantaColors.SavedGreen, RoundedCornerShape(13.dp))
          .clickable(onClick = onOpenUpdates)
          .padding(horizontal = 8.dp)
          .testTag("top_update_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(Icons.Default.SystemUpdate, contentDescription = "Update Ready", tint = VantaColors.SavedGreen, modifier = Modifier.size(13.dp))
        Text("Update", style = VantaMonoSmallStyle, color = VantaColors.SavedGreen)
      }
    }

    if (state.project.sequenceStack.size > 1) {
      Row(
        modifier = Modifier
          .height(26.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(VantaColors.MarkerAmber.copy(alpha = 0.22f))
          .border(1.dp, VantaColors.MarkerAmber, RoundedCornerShape(13.dp))
          .clickable(onClick = onExitCompound)
          .padding(horizontal = 8.dp)
          .testTag("top_exit_compound_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Compound", tint = VantaColors.MarkerAmber, modifier = Modifier.size(13.dp))
        Text("Comp", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
      }
    }

    IconButton(
      onClick = onOpenSearch,
      modifier = Modifier
        .size(30.dp)
        .testTag("top_search_button"),
    ) {
      Icon(Icons.Default.Search, contentDescription = "Timeline Search", tint = VantaColors.SilverSecondary, modifier = Modifier.size(17.dp))
    }

    Row(
      modifier = Modifier
        .height(28.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(VantaColors.AccentBlueMuted)
        .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
        .clickable(onClick = onOpenProHub)
        .padding(horizontal = 9.dp)
        .testTag("top_pro_hub_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(Icons.Default.AutoAwesome, contentDescription = "Pro Studio Hub", tint = VantaColors.AccentBlue, modifier = Modifier.size(13.dp))
      Text("Pro", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
    }

    // Clean Resolution/Aspect Pill
    val seq = state.project.activeSequence
    val ratioText = when {
      seq.width == 1080 && seq.height == 1920 -> "9:16"
      seq.width == seq.height -> "1:1"
      else -> "${seq.height}p"
    }
    Text(
      text = ratioText,
      style = VantaMonoSmallStyle,
      color = VantaColors.SilverSecondary,
      modifier = Modifier
        .clip(RoundedCornerShape(12.dp))
        .background(VantaColors.ControlSurface)
        .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
        .clickable(onClick = onSequenceSettings)
        .padding(horizontal = 9.dp, vertical = 5.dp)
        .testTag("sequence_spec_badge"),
    )

    // Overflow Studio Menu
    Box {
      IconButton(
        onClick = { studioMenuOpen = true },
        modifier = Modifier
          .size(32.dp)
          .testTag("top_studio_menu_button"),
      ) {
        Icon(
          imageVector = Icons.Default.MoreHoriz,
          contentDescription = "More Options",
          tint = VantaColors.SilverPrimary,
          modifier = Modifier.size(18.dp),
        )
      }
      DropdownMenu(
        expanded = studioMenuOpen,
        onDismissRequest = { studioMenuOpen = false },
        modifier = Modifier
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
      ) {
        StudioMenuItem("Save Project", { studioMenuOpen = false; onSaveProject() })
        StudioMenuItem("New Project...", { studioMenuOpen = false; onNewProject() })
        StudioMenuItem("Open Project...", { studioMenuOpen = false; onOpenProject() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Import Video / Image...", { studioMenuOpen = false; onImportVisualMedia() })
        StudioMenuItem("Import Audio...", { studioMenuOpen = false; onImportAudioMedia() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Sequence & FPS Settings...", { studioMenuOpen = false; onSequenceSettings() })
        StudioMenuItem("Preview Quality (${state.previewResolution.label})", {
          studioMenuOpen = false
          val entries = PreviewResolution.entries
          val next = entries[(entries.indexOf(state.previewResolution) + 1) % entries.size]
          onSelectPreviewResolution(next)
        })
        StudioMenuItem("Add Video Track", { studioMenuOpen = false; onAddVideoTrack() })
        StudioMenuItem("Add Audio Track", { studioMenuOpen = false; onAddAudioTrack() })
        StudioMenuItem("Add Marker at Playhead", { studioMenuOpen = false; onAddMarker() })
        StudioMenuItem("Pro Studio & AI Hub...", { studioMenuOpen = false; onOpenProHub() })
        StudioMenuItem("Edit History & Backups...", { studioMenuOpen = false; onOpenHistory() })
        StudioMenuItem(if (state.beforeAfterEnabled) "Compare Raw: ON" else "Compare Raw: OFF", { studioMenuOpen = false; onToggleBeforeAfter() })
        StudioMenuItem(if (state.showSafeGuides) "Safe Guides: ON" else "Safe Guides: OFF", { studioMenuOpen = false; onToggleSafeGuides() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Sync In-App Updates...", { studioMenuOpen = false; onOpenUpdates() })
        StudioMenuItem("What's New...", { studioMenuOpen = false; onOpenWhatsNew() })
        StudioMenuItem("Project JSON...", { studioMenuOpen = false; onExportJson() })
        StudioMenuItem("Engine Info...", { studioMenuOpen = false; onOpenRoadmap() })
      }
    }

    // Crisp Pro-Studio Export Pill
    val exportActive = state.bottomPane == BottomDockPane.EXPORT || state.exportProgress.isExporting
    Box(
      modifier = Modifier
        .height(30.dp)
        .clip(RoundedCornerShape(15.dp))
        .background(if (exportActive) VantaColors.AccentBlue else VantaColors.SilverPrimary)
        .clickable(onClick = onOpenExport)
        .padding(horizontal = 13.dp)
        .testTag("top_export_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = if (state.exportProgress.isExporting) "${state.exportProgress.progressPercent}%" else "Export",
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.DeepInk,
      )
    }
  }
    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)
  }
}

@Composable
private fun StudioMenuItem(
  text: String,
  onClick: () -> Unit,
  enabled: Boolean = true,
) {
  DropdownMenuItem(
    text = {
      Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (enabled) VantaColors.SilverPrimary else VantaColors.SilverMuted,
      )
    },
    onClick = onClick,
    enabled = enabled,
  )
}
