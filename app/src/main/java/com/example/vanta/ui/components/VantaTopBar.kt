package com.example.vanta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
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
  onUndo: () -> Unit,
  onRedo: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onToggleSafeGuides: () -> Unit,
  onSequenceSettings: () -> Unit,
  onAddVideoTrack: () -> Unit,
  onAddAudioTrack: () -> Unit,
  onAddMarker: () -> Unit,
  onOpenRoadmap: () -> Unit,
  onOpenUpdates: () -> Unit,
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

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(38.dp)
      .background(VantaColors.PanelHeader)
      .border(0.5.dp, VantaColors.HairlineBorder)
      .padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    // Home Pill
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier
        .height(28.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(4.dp))
        .clickable(onClick = onOpenHome)
        .padding(horizontal = 8.dp)
        .testTag("top_home_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Home,
        contentDescription = "Home Screen",
        tint = VantaColors.AccentBlue,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = "VANTA",
        style = MaterialTheme.typography.titleSmall,
        color = VantaColors.SilverPrimary,
      )
    }

    // Project Title + Live Save Indicator
    Row(
      modifier = Modifier
        .weight(1f)
        .clip(RoundedCornerShape(4.dp))
        .clickable(onClick = onRenameProject)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag("project_name_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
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

    // Repo Update indicator (highlighted when update is ready on GitHub)
    if (hasUpdate) {
      Row(
        modifier = Modifier
          .height(26.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(VantaColors.SavedGreen.copy(alpha = 0.18f))
          .border(1.dp, VantaColors.SavedGreen, RoundedCornerShape(4.dp))
          .clickable(onClick = onOpenUpdates)
          .padding(horizontal = 6.dp)
          .testTag("top_update_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(Icons.Default.SystemUpdate, contentDescription = "Update Ready", tint = VantaColors.SavedGreen, modifier = Modifier.size(13.dp))
        Text("UPD", style = VantaMonoSmallStyle, color = VantaColors.SavedGreen)
      }
    }

    // Quick Undo / Redo
    IconButton(
      onClick = onUndo,
      enabled = state.canUndo,
      modifier = Modifier
        .size(30.dp)
        .testTag("top_undo_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Undo,
        contentDescription = "Undo",
        tint = if (state.canUndo) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.35f),
        modifier = Modifier.size(16.dp),
      )
    }

    IconButton(
      onClick = onRedo,
      enabled = state.canRedo,
      modifier = Modifier
        .size(30.dp)
        .testTag("top_redo_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Redo,
        contentDescription = "Redo",
        tint = if (state.canRedo) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.35f),
        modifier = Modifier.size(16.dp),
      )
    }

    // Compact Resolution Spec Badge
    val seq = state.project.activeSequence
    Text(
      text = if (seq.width == 1080 && seq.height == 1920) "9:16·${seq.frameRate.nominalFps}" else "${seq.height}p·${seq.frameRate.nominalFps}",
      style = VantaMonoSmallStyle,
      color = VantaColors.SilverSecondary,
      modifier = Modifier
        .clip(RoundedCornerShape(4.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(4.dp))
        .clickable(onClick = onSequenceSettings)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag("sequence_spec_badge"),
    )

    // Overflow Studio Menu (File, Tracks, Guides, JSON, Updates)
    Box {
      IconButton(
        onClick = { studioMenuOpen = true },
        modifier = Modifier
          .size(30.dp)
          .testTag("top_studio_menu_button"),
      ) {
        Icon(
          imageVector = Icons.Default.MoreVert,
          contentDescription = "Studio Menu",
          tint = VantaColors.SilverPrimary,
          modifier = Modifier.size(17.dp),
        )
      }
      DropdownMenu(
        expanded = studioMenuOpen,
        onDismissRequest = { studioMenuOpen = false },
        modifier = Modifier
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(4.dp)),
      ) {
        StudioMenuItem("Save Project", { studioMenuOpen = false; onSaveProject() })
        StudioMenuItem("New Project...", { studioMenuOpen = false; onNewProject() })
        StudioMenuItem("Open Project...", { studioMenuOpen = false; onOpenProject() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Import Video / Image...", { studioMenuOpen = false; onImportVisualMedia() })
        StudioMenuItem("Import Audio...", { studioMenuOpen = false; onImportAudioMedia() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Sequence Settings...", { studioMenuOpen = false; onSequenceSettings() })
        StudioMenuItem("Add Video Track", { studioMenuOpen = false; onAddVideoTrack() })
        StudioMenuItem("Add Audio Track", { studioMenuOpen = false; onAddAudioTrack() })
        StudioMenuItem("Add Marker at Playhead", { studioMenuOpen = false; onAddMarker() })
        StudioMenuItem(if (state.beforeAfterEnabled) "Before/After: ON" else "Before/After: OFF", { studioMenuOpen = false; onToggleBeforeAfter() })
        StudioMenuItem(if (state.showSafeGuides) "Safe Guides: ON" else "Safe Guides: OFF", { studioMenuOpen = false; onToggleSafeGuides() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Check Repo Updates...", { studioMenuOpen = false; onOpenUpdates() })
        StudioMenuItem("Project JSON...", { studioMenuOpen = false; onExportJson() })
        StudioMenuItem("Engine Status...", { studioMenuOpen = false; onOpenRoadmap() })
      }
    }

    // Export Action Pill
    val exportActive = state.bottomPane == BottomDockPane.EXPORT || state.exportProgress.isExporting
    Box(
      modifier = Modifier
        .height(28.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(if (exportActive) VantaColors.AccentBlue else VantaColors.AccentBlueMuted)
        .border(1.dp, VantaColors.AccentBlue, RoundedCornerShape(4.dp))
        .clickable(onClick = onOpenExport)
        .padding(horizontal = 9.dp)
        .testTag("top_export_button"),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = if (state.exportProgress.isExporting) "${state.exportProgress.progressPercent}%" else "Export",
        style = VantaMonoSmallStyle,
        color = if (exportActive) VantaColors.OledBlack else VantaColors.SilverPrimary,
      )
    }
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
