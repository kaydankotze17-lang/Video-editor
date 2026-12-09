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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.PreviewResolution
import com.example.vanta.core.model.StudioDifficultyMode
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
  onOpenInspector: () -> Unit = {},
  onCycleThemeMode: () -> Unit = {},
  onCycleDifficultyMode: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var studioMenuOpen by remember { mutableStateOf(false) }
  val hasUpdate = (state.updateCheckState as? UpdateCheckState.Ready)?.info?.isUpdateAvailable == true

  Column(modifier = modifier.fillMaxWidth().background(VantaColors.AppBackground)) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Close -> Back to Home (Screenshot 3 top-left X)
      IconButton(
        onClick = onOpenHome,
        modifier = Modifier
          .size(38.dp)
          .testTag("top_home_button"),
      ) {
        Icon(
          imageVector = Icons.Default.Close,
          contentDescription = "Back to Home",
          tint = VantaColors.SilverPrimary,
          modifier = Modifier.size(22.dp),
        )
      }

      // Search Timeline / Beat Finder (Screenshot 3 magnifying glass next to X)
      IconButton(
        onClick = onOpenSearch,
        modifier = Modifier
          .size(36.dp)
          .testTag("top_search_button"),
      ) {
        Icon(
          imageVector = Icons.Default.Search,
          contentDescription = "Timeline Search",
          tint = VantaColors.SilverPrimary,
          modifier = Modifier.size(20.dp),
        )
      }

      Spacer(modifier = Modifier.weight(1f))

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
        }
      }

      if (state.project.sequenceStack.size > 1) {
        Row(
          modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VantaColors.MarkerAmber.copy(alpha = 0.22f))
            .border(1.dp, VantaColors.MarkerAmber, RoundedCornerShape(14.dp))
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

      // Overflow Studio Menu (contains Rename, Save, Inspector, Sequence, Tracks, Difficulty Mode, Theme, History)
      Box {
        IconButton(
          onClick = { studioMenuOpen = true },
          modifier = Modifier
            .size(32.dp)
            .testTag("top_studio_menu_button"),
        ) {
          Icon(
            imageVector = Icons.Default.MoreHoriz,
            contentDescription = "More Studio Options",
            tint = VantaColors.SilverSecondary,
            modifier = Modifier.size(19.dp),
          )
        }
        DropdownMenu(
          expanded = studioMenuOpen,
          onDismissRequest = { studioMenuOpen = false },
          modifier = Modifier
            .background(VantaColors.PanelHeader)
            .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(10.dp)),
        ) {
          StudioMenuItem("Save Project (${state.saveStatus.name.lowercase()})", { studioMenuOpen = false; onSaveProject() })
          StudioMenuItem("Rename \"${state.project.name}\"...", { studioMenuOpen = false; onRenameProject() })
          StudioMenuItem("New Project...", { studioMenuOpen = false; onNewProject() })
          StudioMenuItem("Open Project...", { studioMenuOpen = false; onOpenProject() })
          HorizontalDivider(color = VantaColors.HairlineBorder)
          StudioMenuItem("Import Video / Image...", { studioMenuOpen = false; onImportVisualMedia() })
          StudioMenuItem("Import Audio...", { studioMenuOpen = false; onImportAudioMedia() })
          HorizontalDivider(color = VantaColors.HairlineBorder)
          StudioMenuItem("Workspace Mode: ${state.difficultyMode.label}", { studioMenuOpen = false; onCycleDifficultyMode() })
          StudioMenuItem("Preview Quality (${state.previewResolution.label})", {
            studioMenuOpen = false
            val entries = PreviewResolution.entries
            val next = entries[(entries.indexOf(state.previewResolution) + 1) % entries.size]
            onSelectPreviewResolution(next)
          })
          StudioMenuItem("Add Video Track", { studioMenuOpen = false; onAddVideoTrack() })
          StudioMenuItem("Add Audio Track", { studioMenuOpen = false; onAddAudioTrack() })
          StudioMenuItem("Add Marker at Playhead", { studioMenuOpen = false; onAddMarker() })
          StudioMenuItem("Clip Inspector & Graph...", { studioMenuOpen = false; onOpenInspector() })
          StudioMenuItem("Pro Studio & Communities...", { studioMenuOpen = false; onOpenProHub() })
          StudioMenuItem("Edit History & Backups...", { studioMenuOpen = false; onOpenHistory() })
          StudioMenuItem(if (state.beforeAfterEnabled) "Compare Raw: ON" else "Compare Raw: OFF", { studioMenuOpen = false; onToggleBeforeAfter() })
          StudioMenuItem(if (state.showSafeGuides) "Safe Guides: ON" else "Safe Guides: OFF", { studioMenuOpen = false; onToggleSafeGuides() })
          StudioMenuItem("Appearance: ${state.themeMode.label}", { studioMenuOpen = false; onCycleThemeMode() })
          HorizontalDivider(color = VantaColors.HairlineBorder)
          StudioMenuItem("Sync In-App Updates...", { studioMenuOpen = false; onOpenUpdates() })
          StudioMenuItem("What's New...", { studioMenuOpen = false; onOpenWhatsNew() })
          StudioMenuItem("Project JSON...", { studioMenuOpen = false; onExportJson() })
          StudioMenuItem("Engine Info...", { studioMenuOpen = false; onOpenRoadmap() })
        }
      }

      // Clean Resolution / Frame Rate Selector Pill (Screenshot 3 AI UHD / 1080p dropdown style)
      val seq = state.project.activeSequence
      val specLabel = if (seq.height >= 2160) "4K" else "${seq.height}p"
      Row(
        modifier = Modifier
          .height(32.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.PanelHeader)
          .clickable(onClick = onSequenceSettings)
          .padding(horizontal = 10.dp)
          .testTag("sequence_spec_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = specLabel,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.SilverPrimary,
        )
        Icon(
          imageVector = Icons.Default.KeyboardArrowDown,
          contentDescription = "Sequence Resolution & FPS",
          tint = VantaColors.SilverPrimary,
          modifier = Modifier.size(15.dp),
        )
      }

      // Signature Vibrant Cyan Export Pill CTA (Screenshot 3 top-right Export)
      val exportActive = state.bottomPane == BottomDockPane.EXPORT || state.exportProgress.isExporting
      Box(
        modifier = Modifier
          .height(32.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(if (exportActive) VantaColors.AccentBlue else VantaColors.CyanAccent)
          .clickable(onClick = onOpenExport)
          .padding(horizontal = 14.dp)
          .testTag("top_export_button"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (state.exportProgress.isExporting) "${state.exportProgress.progressPercent}%" else "Export",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.OnCyanAccent,
        )
      }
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
