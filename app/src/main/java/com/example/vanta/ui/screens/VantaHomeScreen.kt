package com.example.vanta.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.ui.theme.VantaMonoTimecodeStyle
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.project.SavedProjectSummary
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class HomeToolItem(
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val targetPane: BottomDockPane,
  val accent: Color,
)

private val HomeStudioTools = listOf(
  HomeToolItem("Camera Engine", "2D/3D rig, shake, orbit", Icons.Default.Videocam, BottomDockPane.CAMERA, VantaColors.NodeMotion),
  HomeToolItem("Velocity Graph", "Bézier speed & freeze", Icons.Default.Speed, BottomDockPane.VELOCITY, VantaColors.SavedGreen),
  HomeToolItem("Ripple Engine", "10 wave & shockwave FX", Icons.Default.Waves, BottomDockPane.RIPPLE, VantaColors.NodeProcedural),
  HomeToolItem("CC Studio", "Wheels, curves & .cube LUT", Icons.Default.Palette, BottomDockPane.CC_STUDIO, VantaColors.MarkerAmber),
  HomeToolItem("60-FX Browser", "6 categories & 8 combos", Icons.Default.BlurOn, BottomDockPane.FX_BROWSER, VantaColors.NodeFx),
  HomeToolItem("Anime Lab", "32 AMV styles, aura & beat sync", Icons.Default.Bolt, BottomDockPane.ANIME_LAB, VantaColors.PlayheadNeedle),
  HomeToolItem("Node Motion", "Procedural node studio", Icons.Default.Hub, BottomDockPane.NODES, VantaColors.AccentBlue),
  HomeToolItem("Audio & SFX", "PCM stems & device import", Icons.Default.GraphicEq, BottomDockPane.AUDIO_LIB, VantaColors.AudioClipBorder),
  HomeToolItem("VANTA AI", "Beat, cut, track & reframe", Icons.Default.AutoFixHigh, BottomDockPane.AI_TOOLS, VantaColors.ToolRose),
  HomeToolItem("Media Pool", "Import video, photo & audio", Icons.Default.FolderOpen, BottomDockPane.MEDIA_POOL, VantaColors.SilverPrimary),
  HomeToolItem("MP4 Export", "Media3 H.264 / H.265 render", Icons.Default.MovieCreation, BottomDockPane.EXPORT, VantaColors.VideoClipBorder),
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
    containerColor = VantaColors.OledBlack,
    contentWindowInsets = WindowInsets.safeDrawing,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .background(VantaColors.OledBlack),
    ) {
      // Studio Home Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.HairlineBorder)
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "VANTA",
            style = MaterialTheme.typography.titleMedium,
            color = VantaColors.OledBlack,
            modifier = Modifier
              .background(VantaColors.SilverPrimary, RoundedCornerShape(2.dp))
              .padding(horizontal = 8.dp, vertical = 3.dp),
          )
          Column {
            Text(
              text = "STUDIO WORKSPACE",
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverPrimary,
            )
            val caps = state.deviceCapabilities
            val hwLabel = if (caps != null) {
              "${if (caps.supportsOpenGlEs3) "ES3" else "ES2"} · ${if (caps.supportsHevcEncode) "HEVC" else "AVC"}"
            } else {
              "LOCAL ENGINE"
            }
            Text(
              text = hwLabel,
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Box(
            modifier = Modifier
              .height(34.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(VantaColors.ControlSurface)
              .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
              .clickable(onClick = onOpenRoadmap)
              .padding(horizontal = 9.dp)
              .testTag("home_engine_status_button"),
            contentAlignment = Alignment.Center,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Default.Tune, contentDescription = "Engine Status", tint = VantaColors.SilverSecondary, modifier = Modifier.size(14.dp))
              Text("Engines", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
            }
          }

          Box(
            modifier = Modifier
              .height(34.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(VantaColors.AccentBlue)
              .clickable(onClick = onNewProject)
              .padding(horizontal = 10.dp)
              .testTag("home_new_project_button"),
            contentAlignment = Alignment.Center,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              Icon(Icons.Default.Add, contentDescription = "New Project", tint = VantaColors.OledBlack, modifier = Modifier.size(15.dp))
              Text("New Project", style = VantaMonoSmallStyle, color = VantaColors.OledBlack)
            }
          }
        }
      }

      BoxWithConstraints(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(10.dp),
      ) {
        val isWide = maxWidth >= 680.dp

        if (isWide) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ProjectsPane(
              state = state,
              filteredProjects = filteredProjects,
              searchQuery = searchQuery,
              onSearchChange = { searchQuery = it },
              onContinueActiveProject = onContinueActiveProject,
              onQuickImportMedia = onQuickImportMedia,
              onOpenProject = onOpenProject,
              onDuplicateProject = onDuplicateProject,
              onRequestDelete = { projectPendingDelete = it },
              modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight(),
            )

            ToolsPane(
              columns = 2,
              onLaunchTool = onLaunchTool,
              modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
            )
          }
        } else {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            ActiveProjectBanner(
              state = state,
              onContinueActiveProject = onContinueActiveProject,
              onQuickImportMedia = onQuickImportMedia,
            )

            ToolsPane(
              columns = 2,
              onLaunchTool = onLaunchTool,
              scrollable = false,
              modifier = Modifier.fillMaxWidth(),
            )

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
          }
        }
      }
    }
  }

  projectPendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { projectPendingDelete = null },
      containerColor = VantaColors.PanelHeader,
      title = {
        Text("Delete Project?", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
      },
      text = {
        Text(
          text = "Remove '${target.name}' from local VANTA storage? Source videos and audio on your device remain untouched.",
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
private fun ProjectsPane(
  state: VantaStudioUiState,
  filteredProjects: List<SavedProjectSummary>,
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  onContinueActiveProject: () -> Unit,
  onQuickImportMedia: () -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onRequestDelete: (SavedProjectSummary) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    ActiveProjectBanner(
      state = state,
      onContinueActiveProject = onContinueActiveProject,
      onQuickImportMedia = onQuickImportMedia,
    )
    ProjectsListSection(
      activeProjectId = state.project.id,
      filteredProjects = filteredProjects,
      searchQuery = searchQuery,
      onSearchChange = onSearchChange,
      onOpenProject = onOpenProject,
      onDuplicateProject = onDuplicateProject,
      onRequestDelete = onRequestDelete,
      useLazyList = true,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
    )
  }
}

@Composable
private fun ActiveProjectBanner(
  state: VantaStudioUiState,
  onContinueActiveProject: () -> Unit,
  onQuickImportMedia: () -> Unit,
) {
  val seq = state.project.activeSequence
  val totalClips = state.project.sequences.sumOf { s -> s.tracks.sumOf { it.clips.size } }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(VantaColors.PanelSurface, RoundedCornerShape(3.dp))
      .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(3.dp))
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("ACTIVE SESSION", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
        Text(
          text = state.project.name,
          style = MaterialTheme.typography.titleMedium,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = Timebase.formatTimecode(seq.durationTicks, seq.frameRate),
        style = VantaMonoTimecodeStyle,
        color = VantaColors.SilverSecondary,
      )
    }

    Text(
      text = "${seq.width}×${seq.height} · ${seq.frameRate.label} · $totalClips clip(s) · ${state.project.mediaPool.size} asset(s)",
      style = VantaMonoSmallStyle,
      color = VantaColors.SilverMuted,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier
          .weight(1f)
          .height(38.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(VantaColors.AccentBlue)
          .clickable(onClick = onContinueActiveProject)
          .testTag("home_continue_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = VantaColors.OledBlack, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text("Open Timeline", style = MaterialTheme.typography.labelLarge, color = VantaColors.OledBlack)
      }

      Row(
        modifier = Modifier
          .weight(1f)
          .height(38.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(VantaColors.ControlSurface)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(2.dp))
          .clickable(onClick = onQuickImportMedia)
          .testTag("home_quick_import_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Default.Add, contentDescription = null, tint = VantaColors.SilverPrimary, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text("Quick Import", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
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
  val dateFmt = remember { SimpleDateFormat("MMM dd · HH:mm", Locale.getDefault()) }

  Column(
    modifier = modifier
      .background(VantaColors.PanelSurface, RoundedCornerShape(3.dp))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(3.dp))
      .padding(8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("PROJECTS (${filteredProjects.size})", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      Text("LOCAL JSON ARCHIVE", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
    }

    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      placeholder = { Text("Filter saved projects...", style = MaterialTheme.typography.bodySmall) },
      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(14.dp)) },
      singleLine = true,
      colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VantaColors.AccentBlue,
        unfocusedBorderColor = VantaColors.HairlineBorder,
        focusedTextColor = VantaColors.SilverPrimary,
        unfocusedTextColor = VantaColors.SilverPrimary,
      ),
      modifier = Modifier
        .fillMaxWidth()
        .height(46.dp)
        .testTag("home_projects_search"),
    )

    if (filteredProjects.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 20.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (searchQuery.isBlank()) "No saved projects yet. Tap New Project to begin." else "No projects match '$searchQuery'.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
    } else if (useLazyList) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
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
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(2.dp))
      .background(if (isActive) VantaColors.ControlSurfaceHover else VantaColors.StudioCanvas)
      .border(
        1.dp,
        if (isActive) VantaColors.AccentBlue else VantaColors.HairlineBorder,
        RoundedCornerShape(2.dp),
      )
      .clickable(onClick = onOpen)
      .padding(horizontal = 8.dp, vertical = 7.dp)
      .testTag("home_project_${item.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = item.name,
          style = MaterialTheme.typography.titleSmall,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (isActive) {
          Text(
            text = "ACTIVE",
            style = VantaMonoSmallStyle,
            color = VantaColors.AccentBlue,
            modifier = Modifier
              .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
              .padding(horizontal = 4.dp, vertical = 1.dp),
          )
        }
      }
      Text(
        text = "${item.width}×${item.height} · ${item.fpsLabel} · ${item.clipCount} clips · $dateText",
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(onClick = onOpen, modifier = Modifier.size(34.dp)) {
      Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open Project", tint = VantaColors.AccentBlue, modifier = Modifier.size(16.dp))
    }
    IconButton(onClick = onDuplicate, modifier = Modifier.size(34.dp)) {
      Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Project", tint = VantaColors.SilverSecondary, modifier = Modifier.size(15.dp))
    }
    IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
      Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Project", tint = VantaColors.SilverMuted, modifier = Modifier.size(16.dp))
    }
  }
}

@Composable
private fun ToolsPane(
  columns: Int,
  onLaunchTool: (BottomDockPane) -> Unit,
  scrollable: Boolean = true,
  modifier: Modifier = Modifier,
) {
  val colModifier = if (scrollable) {
    modifier
      .background(VantaColors.PanelSurface, RoundedCornerShape(3.dp))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(3.dp))
      .padding(8.dp)
      .verticalScroll(rememberScrollState())
  } else {
    modifier
      .background(VantaColors.PanelSurface, RoundedCornerShape(3.dp))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(3.dp))
      .padding(8.dp)
  }

  Column(
    modifier = colModifier,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("STUDIO TOOLS", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      Text("TAP TO LAUNCH IN EDITOR", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
    }

    val rows = HomeStudioTools.chunked(columns.coerceAtLeast(1))
    rows.forEach { rowTools ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        rowTools.forEach { tool ->
          ToolTile(
            tool = tool,
            onClick = { onLaunchTool(tool.targetPane) },
            modifier = Modifier.weight(1f),
          )
        }
        if (rowTools.size < columns) {
          Spacer(modifier = Modifier.weight((columns - rowTools.size).toFloat()))
        }
      }
    }
  }
}

@Composable
private fun ToolTile(
  tool: HomeToolItem,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier
      .height(58.dp)
      .clip(RoundedCornerShape(2.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(2.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag("home_tool_${tool.targetPane.name.lowercase()}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier
        .size(32.dp)
        .background(tool.accent.copy(alpha = 0.12f), RoundedCornerShape(2.dp))
        .border(1.dp, tool.accent.copy(alpha = 0.45f), RoundedCornerShape(2.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = tool.icon,
        contentDescription = tool.title,
        tint = tool.accent,
        modifier = Modifier.size(17.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = tool.title,
        style = MaterialTheme.typography.titleSmall,
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = tool.subtitle,
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
