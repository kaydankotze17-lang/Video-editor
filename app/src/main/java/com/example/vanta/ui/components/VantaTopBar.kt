package com.example.vanta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Save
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
import com.example.vanta.core.model.WorkspaceMode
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
  onSplit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onRippleDelete: () -> Unit,
  onToggleGroup: () -> Unit,
  onNestSequence: () -> Unit,
  onToggleSnap: () -> Unit,
  onToggleBeforeAfter: () -> Unit,
  onToggleSafeGuides: () -> Unit,
  onZoomIn: () -> Unit,
  onZoomOut: () -> Unit,
  onFitSequence: () -> Unit,
  onSequenceSettings: () -> Unit,
  onAddVideoTrack: () -> Unit,
  onAddAudioTrack: () -> Unit,
  onAddMarker: () -> Unit,
  onSelectWorkspace: (WorkspaceMode) -> Unit,
  onSelectBottomPane: (BottomDockPane) -> Unit,
  onOpenRoadmap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(40.dp)
      .background(VantaColors.PanelHeader)
      .padding(horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    // Brand mark / Home launcher
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier
        .clip(RoundedCornerShape(2.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(2.dp))
        .clickable(onClick = onOpenHome)
        .padding(horizontal = 7.dp, vertical = 4.dp)
        .testTag("top_home_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Home,
        contentDescription = "Home Screen",
        tint = VantaColors.AccentBlue,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = "VANTA",
        style = MaterialTheme.typography.titleSmall,
        color = VantaColors.SilverPrimary,
      )
    }

    // Classic Premiere-style menus
    Row(
      modifier = Modifier
        .weight(1f)
        .horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      MenuAnchor("File", "menu_file") { close ->
        StudioMenuItem("Studio Home & Projects...", { close(); onOpenHome() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("New Project...", { close(); onNewProject() })
        StudioMenuItem("Open Project...", { close(); onOpenProject() })
        StudioMenuItem("Save Now", { close(); onSaveProject() })
        StudioMenuItem("Export Project JSON...", { close(); onExportJson() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Import Video / Image...", { close(); onImportVisualMedia() })
        StudioMenuItem("Import Audio...", { close(); onImportAudioMedia() })
      }

      MenuAnchor("Edit", "menu_edit") { close ->
        StudioMenuItem(
          text = state.undoLabel?.let { "Undo ($it)" } ?: "Undo",
          enabled = state.canUndo,
          onClick = { close(); onUndo() },
        )
        StudioMenuItem(
          text = state.redoLabel?.let { "Redo ($it)" } ?: "Redo",
          enabled = state.canRedo,
          onClick = { close(); onRedo() },
        )
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Split at Playhead", { close(); onSplit() })
        StudioMenuItem("Duplicate Clip", { close(); onDuplicate() }, enabled = state.selectedClipIds.isNotEmpty())
        StudioMenuItem("Delete", { close(); onDelete() }, enabled = state.selectedClipIds.isNotEmpty())
        StudioMenuItem("Ripple Delete", { close(); onRippleDelete() }, enabled = state.selectedClipIds.isNotEmpty())
        StudioMenuItem("Group / Ungroup", { close(); onToggleGroup() }, enabled = state.selectedClipIds.size >= 2)
        StudioMenuItem("Nest Sequence", { close(); onNestSequence() }, enabled = state.selectedClipIds.isNotEmpty())
      }

      MenuAnchor("View", "menu_view") { close ->
        StudioMenuItem(
          if (state.snapEnabled) "Snap: ON" else "Snap: OFF",
          { close(); onToggleSnap() },
        )
        StudioMenuItem(
          if (state.beforeAfterEnabled) "Before/After: ON" else "Before/After: OFF",
          { close(); onToggleBeforeAfter() },
        )
        StudioMenuItem(
          if (state.showSafeGuides) "Safe Guides: ON" else "Safe Guides: OFF",
          { close(); onToggleSafeGuides() },
        )
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Timeline Zoom In", { close(); onZoomIn() })
        StudioMenuItem("Timeline Zoom Out", { close(); onZoomOut() })
        StudioMenuItem("Fit Sequence", { close(); onFitSequence() })
      }

      MenuAnchor("Sequence", "menu_sequence") { close ->
        StudioMenuItem("Sequence Settings...", { close(); onSequenceSettings() })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Add Video Track", { close(); onAddVideoTrack() })
        StudioMenuItem("Add Audio Track", { close(); onAddAudioTrack() })
        StudioMenuItem("Add Marker at Playhead", { close(); onAddMarker() })
      }

      MenuAnchor("Effects", "menu_effects") { close ->
        StudioMenuItem("FX Browser (60 Effects)", { close(); onSelectBottomPane(BottomDockPane.FX_BROWSER) })
        StudioMenuItem("Camera Engine (2D/3D)", { close(); onSelectBottomPane(BottomDockPane.CAMERA) })
        StudioMenuItem("Velocity & Speed Graph", { close(); onSelectBottomPane(BottomDockPane.VELOCITY) })
        StudioMenuItem("Ripple Distortion", { close(); onSelectBottomPane(BottomDockPane.RIPPLE) })
        StudioMenuItem("CC Studio & LUTs", { close(); onSelectBottomPane(BottomDockPane.CC_STUDIO) })
        StudioMenuItem("Node Compositor", { close(); onSelectBottomPane(BottomDockPane.NODES) })
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("VANTA Audio Pack", { close(); onSelectBottomPane(BottomDockPane.AUDIO_LIB) })
        StudioMenuItem("VANTA On-Device AI", { close(); onSelectBottomPane(BottomDockPane.AI_TOOLS) })
      }

      MenuAnchor("Window", "menu_window") { close ->
        WorkspaceMode.entries.forEach { mode ->
          val prefix = if (state.workspaceMode == mode) "• " else ""
          StudioMenuItem("$prefix${mode.label} Workspace", { close(); onSelectWorkspace(mode) })
        }
        HorizontalDivider(color = VantaColors.HairlineBorder)
        StudioMenuItem("Media Pool...", { close(); onSelectBottomPane(BottomDockPane.MEDIA_POOL) })
        StudioMenuItem("Timeline...", { close(); onSelectBottomPane(BottomDockPane.TIMELINE) })
        StudioMenuItem("Engine Status & Roadmap...", { close(); onOpenRoadmap() })
      }

      Spacer(Modifier.width(8.dp))

      // Project name + Save status pill
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(3.dp))
          .clickable(onClick = onRenameProject)
          .padding(horizontal = 6.dp, vertical = 4.dp)
          .testTag("project_name_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = state.project.name,
          style = MaterialTheme.typography.titleSmall,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val statusColor = when (state.saveStatus) {
          SaveStatus.SAVED -> VantaColors.SavedGreen
          SaveStatus.UNSAVED -> VantaColors.UnsavedAmber
          SaveStatus.SAVING -> VantaColors.AccentBlue
          SaveStatus.RECOVERED -> VantaColors.MarkerAmber
        }
        Text(
          text = state.saveStatus.label,
          style = VantaMonoSmallStyle,
          color = statusColor,
          modifier = Modifier
            .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
        )
      }

      Spacer(Modifier.width(6.dp))

      // Workspace switcher pills
      Row(
        modifier = Modifier
          .background(VantaColors.StudioCanvas, RoundedCornerShape(3.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(3.dp))
          .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        WorkspaceMode.entries.forEach { mode ->
          val active = state.workspaceMode == mode
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(2.dp))
              .background(if (active) VantaColors.AccentBlueMuted else VantaColors.StudioCanvas)
              .clickable { onSelectWorkspace(mode) }
              .padding(horizontal = 7.dp, vertical = 3.dp)
              .testTag("workspace_${mode.name.lowercase()}"),
          ) {
            Text(
              text = mode.label,
              style = MaterialTheme.typography.labelMedium,
              color = if (active) VantaColors.SilverPrimary else VantaColors.SilverMuted,
            )
          }
        }
      }
    }

    // Quick Undo / Redo / Save actions
    IconButton(
      onClick = onUndo,
      enabled = state.canUndo,
      modifier = Modifier
        .size(32.dp)
        .testTag("top_undo_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Undo,
        contentDescription = "Undo",
        tint = if (state.canUndo) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.4f),
        modifier = Modifier.size(16.dp),
      )
    }

    IconButton(
      onClick = onRedo,
      enabled = state.canRedo,
      modifier = Modifier
        .size(32.dp)
        .testTag("top_redo_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Redo,
        contentDescription = "Redo",
        tint = if (state.canRedo) VantaColors.SilverPrimary else VantaColors.SilverMuted.copy(alpha = 0.4f),
        modifier = Modifier.size(16.dp),
      )
    }

    IconButton(
      onClick = onSaveProject,
      modifier = Modifier
        .size(32.dp)
        .testTag("top_save_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Save,
        contentDescription = "Save Project",
        tint = if (state.saveStatus == SaveStatus.UNSAVED) VantaColors.UnsavedAmber else VantaColors.SilverSecondary,
        modifier = Modifier.size(16.dp),
      )
    }

    // Sequence spec badge
    val seq = state.project.activeSequence
    Text(
      text = "${seq.height}p·${seq.frameRate.nominalFps}",
      style = VantaMonoSmallStyle,
      color = VantaColors.SilverSecondary,
      modifier = Modifier
        .clip(RoundedCornerShape(2.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
        .clickable(onClick = onSequenceSettings)
        .padding(horizontal = 6.dp, vertical = 4.dp)
        .testTag("sequence_spec_badge"),
    )

    // Compact Export button
    val exportActive = state.bottomPane == BottomDockPane.EXPORT || state.exportProgress.isExporting
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(2.dp))
        .background(if (exportActive) VantaColors.AccentBlue else VantaColors.ControlSurface)
        .border(1.dp, if (exportActive) VantaColors.AccentBlue else VantaColors.ActiveBorder, RoundedCornerShape(2.dp))
        .clickable(onClick = onOpenExport)
        .padding(horizontal = 8.dp, vertical = 4.dp)
        .testTag("top_export_button"),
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
private fun MenuAnchor(
  label: String,
  tag: String,
  content: @Composable (close: () -> Unit) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  Box {
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(2.dp))
        .clickable { expanded = true }
        .padding(horizontal = 7.dp, vertical = 5.dp)
        .testTag(tag),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = VantaColors.SilverSecondary,
      )
    }
    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      modifier = Modifier
        .background(VantaColors.PanelHeader)
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(3.dp)),
    ) {
      content { expanded = false }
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
