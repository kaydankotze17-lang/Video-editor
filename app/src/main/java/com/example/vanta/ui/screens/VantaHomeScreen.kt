package com.example.vanta.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.SavedProjectSummary
import com.example.vanta.data.update.UpdateCheckState
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class HomeShortcutItem(
  val title: String,
  val icon: ImageVector,
  val targetPane: BottomDockPane,
  val accent: Color,
)

private val HomeShortcuts = listOf(
  HomeShortcutItem("Studio FX", Icons.Default.AutoAwesome, BottomDockPane.EFFECTS, VantaColors.AccentBlue),
  HomeShortcutItem("Node Studio", Icons.Default.Hub, BottomDockPane.NODES, VantaColors.NodeFx),
  HomeShortcutItem("Customize", Icons.Default.Palette, BottomDockPane.CC_STUDIO, VantaColors.MarkerAmber),
  HomeShortcutItem("Audio", Icons.Default.MusicNote, BottomDockPane.AUDIO_LIB, VantaColors.AudioClipBorder),
  HomeShortcutItem("Export", Icons.Default.MovieCreation, BottomDockPane.EXPORT, VantaColors.SilverPrimary),
)

@Composable
fun VantaHomeScreen(
  state: VantaStudioUiState,
  snackbarHostState: SnackbarHostState,
  onContinueActiveProject: () -> Unit,
  onNewProject: () -> Unit,
  onQuickImportMedia: () -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onDeleteProject: (String) -> Unit,
  onLaunchTool: (BottomDockPane) -> Unit,
  onOpenRoadmap: () -> Unit,
  onOpenUpdates: () -> Unit = {},
  onOpenWhatsNew: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var searchQuery by remember { mutableStateOf("") }
  var projectPendingDelete by remember { mutableStateOf<SavedProjectSummary?>(null) }

  val filteredProjects = remember(state.savedProjects, searchQuery) {
    if (searchQuery.isBlank()) {
      state.savedProjects
    } else {
      state.savedProjects.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = VantaColors.AppBackground,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(VantaColors.StudioCanvas, VantaColors.AppBackground),
          ),
        )
        .padding(innerPadding),
    ) {
      // Minimal CapCut-style Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .size(30.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(
                Brush.linearGradient(
                  listOf(VantaColors.ControlSurfaceHover, VantaColors.PanelSurface),
                ),
              )
              .border(
                1.dp,
                Brush.linearGradient(
                  listOf(VantaColors.SilverPrimary.copy(alpha = 0.42f), VantaColors.HairlineBorder),
                ),
                RoundedCornerShape(9.dp),
              ),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "V",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
            )
          }
          Text(
            text = "VANTA",
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 1.6.sp,
            ),
            color = VantaColors.SilverPrimary,
          )
        }

        val updateReady = (state.updateCheckState as? UpdateCheckState.Ready)
          ?.info?.isUpdateAvailable == true
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Box(
            modifier = Modifier
              .height(34.dp)
              .clip(RoundedCornerShape(17.dp))
              .background(VantaColors.PanelSurface)
              .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(17.dp))
              .clickable(onClick = onOpenWhatsNew)
              .padding(horizontal = 11.dp)
              .testTag("home_whats_new_button"),
            contentAlignment = Alignment.Center,
          ) {
            Text("What's New", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverSecondary)
          }
          Row(
            modifier = Modifier
              .height(34.dp)
              .clip(RoundedCornerShape(17.dp))
              .background(if (updateReady) VantaColors.SavedGreen.copy(alpha = 0.18f) else VantaColors.PanelSurface)
              .border(
                1.dp,
                if (updateReady) VantaColors.SavedGreen else VantaColors.HairlineBorder,
                RoundedCornerShape(17.dp),
              )
              .clickable(onClick = onOpenUpdates)
              .padding(horizontal = 12.dp)
              .testTag("home_updates_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              Icons.Default.SystemUpdate,
              contentDescription = "Updates",
              tint = if (updateReady) VantaColors.SavedGreen else VantaColors.SilverSecondary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = if (updateReady) "Update" else "Sync",
              style = MaterialTheme.typography.labelMedium,
              color = if (updateReady) VantaColors.SavedGreen else VantaColors.SilverSecondary,
            )
          }
        }
      }

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 16.dp),
      ) {
        val isWide = maxWidth >= 680.dp

        if (isWide) {
          Row(
            modifier = Modifier.fillMaxSize().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Column(
              modifier = Modifier.weight(0.45f).fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              HeroNewProjectCard(onNewProject = onNewProject, onQuickImportMedia = onQuickImportMedia)
              ContinueSessionCard(state = state, onContinueActiveProject = onContinueActiveProject)
              QuickShortcutsRow(onLaunchTool = onLaunchTool)
            }

            ProjectsListSection(
              activeProjectId = state.project.id,
              filteredProjects = filteredProjects,
              searchQuery = searchQuery,
              onSearchChange = { searchQuery = it },
              onOpenProject = onOpenProject,
              onDuplicateProject = onDuplicateProject,
              onRequestDelete = { projectPendingDelete = it },
              useLazyList = true,
              modifier = Modifier.weight(0.55f).fillMaxHeight(),
            )
          }
        } else {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            HeroNewProjectCard(onNewProject = onNewProject, onQuickImportMedia = onQuickImportMedia)

            ContinueSessionCard(state = state, onContinueActiveProject = onContinueActiveProject)

            QuickShortcutsRow(onLaunchTool = onLaunchTool)

            ProjectsListSection(
              activeProjectId = state.project.id,
              filteredProjects = filteredProjects,
              searchQuery = searchQuery,
              onSearchChange = { searchQuery = it },
              onOpenProject = onOpenProject,
              onDuplicateProject = onDuplicateProject,
              onRequestDelete = { projectPendingDelete = it },
              useLazyList = false,
              modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(14.dp))
          }
        }
      }
    }
  }

  projectPendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { projectPendingDelete = null },
      containerColor = VantaColors.PanelSurface,
      title = {
        Text("Delete project?", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
      },
      text = {
        Text(
          text = "Remove '${target.name}' from VANTA? Your original videos and photos stay safe on your device.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverSecondary,
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onDeleteProject(target.id)
          projectPendingDelete = null
        }) {
          Text("Delete", color = VantaColors.WarningRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { projectPendingDelete = null }) {
          Text("Cancel", color = VantaColors.SilverSecondary)
        }
      },
    )
  }
}

@Composable
private fun HeroNewProjectCard(
  onNewProject: () -> Unit,
  onQuickImportMedia: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(94.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(
          Brush.linearGradient(
            listOf(VantaColors.AccentBlueMuted.copy(alpha = 0.85f), VantaColors.PanelSurface),
          ),
        )
        .border(
          1.dp,
          Brush.verticalGradient(
            listOf(VantaColors.AccentBlue.copy(alpha = 0.55f), VantaColors.HairlineBorder),
          ),
          RoundedCornerShape(16.dp),
        )
        .clickable(onClick = onQuickImportMedia)
        .padding(horizontal = 18.dp)
        .testTag("home_quick_import_button"),
      contentAlignment = Alignment.CenterStart,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(VantaColors.AccentBlue),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            Icons.Default.Add,
            contentDescription = "New Project",
            tint = VantaColors.DeepInk,
            modifier = Modifier.size(24.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = "New project",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = VantaColors.SilverPrimary,
          )
          Text(
            text = "Import videos or photos into studio",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverSecondary,
          )
        }
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.ControlSurface)
            .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
          Text("IMPORT", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        }
      }
    }

    // Secondary blank project button
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(42.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(VantaColors.PanelSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
        .clickable(onClick = onNewProject)
        .testTag("home_new_project_button"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(Icons.Default.Add, contentDescription = null, tint = VantaColors.SilverSecondary, modifier = Modifier.size(16.dp))
      Spacer(Modifier.width(6.dp))
      Text("Create blank sequence", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverSecondary)
    }
  }
}

@Composable
private fun ContinueSessionCard(
  state: VantaStudioUiState,
  onContinueActiveProject: () -> Unit,
) {
  val seq = state.project.activeSequence
  val totalClips = state.project.sequences.sumOf { s -> s.tracks.sumOf { it.clips.size } }

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(VantaColors.PanelSurface)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
      .clickable(onClick = onContinueActiveProject)
      .padding(12.dp)
      .testTag("home_continue_button"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(RoundedCornerShape(11.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(11.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = VantaColors.SilverPrimary, modifier = Modifier.size(22.dp))
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = state.project.name,
        style = MaterialTheme.typography.titleSmall,
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${Timebase.formatCompactDuration(seq.durationTicks)} · $totalClips clip(s)",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }

    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(16.dp))
        .background(VantaColors.SilverPrimary)
        .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Text("Resume", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = VantaColors.DeepInk)
    }
  }
}

@Composable
private fun QuickShortcutsRow(
  onLaunchTool: (BottomDockPane) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    HomeShortcuts.forEach { item ->
      Column(
        modifier = Modifier
          .clip(RoundedCornerShape(12.dp))
          .clickable { onLaunchTool(item.targetPane) }
          .padding(horizontal = 4.dp, vertical = 4.dp)
          .testTag("home_tool_${item.targetPane.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(item.accent.copy(alpha = 0.14f))
            .border(1.dp, item.accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = item.icon,
            contentDescription = item.title,
            tint = item.accent,
            modifier = Modifier.size(20.dp),
          )
        }
        Text(
          text = item.title,
          style = MaterialTheme.typography.labelSmall,
          color = VantaColors.SilverSecondary,
        )
      }
    }
  }
}

@Composable
private fun ProjectsListSection(
  activeProjectId: String,
  filteredProjects: List<SavedProjectSummary>,
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onRequestDelete: (SavedProjectSummary) -> Unit,
  useLazyList: Boolean,
  modifier: Modifier = Modifier,
) {
  val dateFmt = remember { SimpleDateFormat("MMM dd", Locale.getDefault()) }

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Projects",
        style = MaterialTheme.typography.titleMedium,
        color = VantaColors.SilverPrimary,
      )
      Text(
        text = "${filteredProjects.size} saved",
        style = MaterialTheme.typography.labelMedium,
        color = VantaColors.SilverMuted,
      )
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      placeholder = { Text("Search projects", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(16.dp)) },
      singleLine = true,
      shape = RoundedCornerShape(12.dp),
      colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VantaColors.ActiveBorder,
        unfocusedBorderColor = VantaColors.HairlineBorder,
        focusedContainerColor = VantaColors.PanelSurface,
        unfocusedContainerColor = VantaColors.PanelSurface,
        focusedTextColor = VantaColors.SilverPrimary,
        unfocusedTextColor = VantaColors.SilverPrimary,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .testTag("home_projects_search"),
    )

    if (filteredProjects.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.PanelSurface)
          .padding(vertical = 28.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (searchQuery.isBlank()) "No saved projects yet. Tap New project above." else "No projects matching '$searchQuery'.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
    } else if (useLazyList) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filteredProjects, key = { it.id }) { item ->
          ProjectSummaryRow(
            item = item,
            isActive = item.id == activeProjectId,
            dateText = dateFmt.format(Date(item.updatedAtEpochMs)),
            onOpen = { onOpenProject(item.id) },
            onDuplicate = { onDuplicateProject(item.id) },
            onDelete = { onRequestDelete(item) },
          )
        }
      }
    } else {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        filteredProjects.forEach { item ->
          ProjectSummaryRow(
            item = item,
            isActive = item.id == activeProjectId,
            dateText = dateFmt.format(Date(item.updatedAtEpochMs)),
            onOpen = { onOpenProject(item.id) },
            onDuplicate = { onDuplicateProject(item.id) },
            onDelete = { onRequestDelete(item) },
          )
        }
      }
    }
  }
}

@Composable
private fun ProjectSummaryRow(
  item: SavedProjectSummary,
  isActive: Boolean,
  dateText: String,
  onOpen: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuOpen by remember { mutableStateOf(false) }
  val ratioBadge = when {
    item.width == 1080 && item.height == 1920 -> "9:16"
    item.width == item.height -> "1:1"
    else -> "16:9"
  }

  val rowBorder by animateColorAsState(
    if (isActive) VantaColors.AccentBlue.copy(alpha = 0.7f) else VantaColors.HairlineBorder,
    animationSpec = tween(150),
    label = "proj_row_border",
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(VantaColors.PanelSurface)
      .border(1.dp, rowBorder, RoundedCornerShape(12.dp))
      .clickable(onClick = onOpen)
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("home_project_${item.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier = Modifier
        .size(width = 44.dp, height = 44.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(VantaColors.ControlSurface),
      contentAlignment = Alignment.Center,
    ) {
      Text(ratioBadge, style = VantaMonoSmallStyle, color = if (isActive) VantaColors.AccentBlue else VantaColors.SilverSecondary)
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = item.name,
        style = MaterialTheme.typography.titleSmall,
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = "${item.clipCount} clips · ${item.fpsLabel} · $dateText",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Box {
      IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
        Icon(Icons.Default.MoreVert, contentDescription = "Project Actions", tint = VantaColors.SilverSecondary, modifier = Modifier.size(18.dp))
      }
      DropdownMenu(
        expanded = menuOpen,
        onDismissRequest = { menuOpen = false },
        modifier = Modifier
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(8.dp)),
      ) {
        DropdownMenuItem(
          text = { Text("Open", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
          onClick = { menuOpen = false; onOpen() },
        )
        DropdownMenuItem(
          text = { Text("Duplicate", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary) },
          onClick = { menuOpen = false; onDuplicate() },
        )
        DropdownMenuItem(
          text = { Text("Delete", style = MaterialTheme.typography.bodySmall, color = VantaColors.WarningRed) },
          onClick = { menuOpen = false; onDelete() },
        )
      }
    }
  }
}
