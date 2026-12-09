package com.example.vanta.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.StudioDifficultyMode
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.firebase.CommunityPresetDoc
import com.example.vanta.data.project.SavedProjectSummary
import com.example.vanta.ui.components.LogoColorVariant
import com.example.vanta.ui.components.LogoSurfaceTone
import com.example.vanta.ui.components.NerdMotionMonogramMark
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.StudioProjectTemplate
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class HomeQuickTool(
  val label: String,
  val icon: ImageVector,
  val testTag: String,
  val onClickAction: () -> Unit,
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
  onSelectThemeMode: (AppThemeMode) -> Unit = {},
  onSelectDifficultyMode: (StudioDifficultyMode) -> Unit = {},
  onCreateFromTemplate: (StudioProjectTemplate) -> Unit = {},
  onOpenCommunityHub: () -> Unit = {},
  onToggleJoinCommunityGroup: (String) -> Unit = {},
  onApplyCommunityPreset: (CommunityPresetDoc) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var activeTab by remember { mutableStateOf(HomeNavTab.EDIT) }
  var searchQuery by remember { mutableStateOf("") }
  var projectPendingDelete by remember { mutableStateOf<SavedProjectSummary?>(null) }
  var themeMenuOpen by remember { mutableStateOf(false) }
  var communityTabIdx by remember { mutableIntStateOf(0) }
  var expandedTutorialId by remember { mutableStateOf<String?>(null) }

  BackHandler(enabled = activeTab != HomeNavTab.EDIT) {
    activeTab = HomeNavTab.EDIT
  }

  val resolvedDark = when (state.themeMode) {
    AppThemeMode.DARK -> true
    AppThemeMode.LIGHT -> false
    AppThemeMode.SYSTEM -> isSystemInDarkTheme()
  }

  val recentProjects = remember(state.savedProjects) {
    state.savedProjects.sortedByDescending { it.updatedAtEpochMs }.take(6)
  }
  val editScrollState = rememberScrollState()
  val showStickyQuickBar = activeTab == HomeNavTab.EDIT && editScrollState.value > 220

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = VantaColors.AppBackground,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      HomeBottomNavBar(
        activeTab = activeTab,
        onSelectTab = { activeTab = it },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(VantaColors.AppBackground)
        .padding(bottom = innerPadding.calculateBottomPadding()),
    ) {
      when (activeTab) {
        HomeNavTab.EDIT -> {
          val quickTools = remember(onLaunchTool) {
            listOf(
              HomeQuickTool("AutoCut", Icons.Default.AutoFixHigh, "home_tool_autocut") { onLaunchTool(BottomDockPane.AI_TOOLS) },
              HomeQuickTool("Effects", Icons.Default.AutoAwesome, "home_tool_effects") { onLaunchTool(BottomDockPane.FX_BROWSER) },
              HomeQuickTool("AI Lab", Icons.Default.Tune, "home_tool_ai_lab") { activeTab = HomeNavTab.AI_LAB },
              HomeQuickTool("Mask & Cutout", Icons.Default.FaceRetouchingNatural, "home_tool_mask") { onLaunchTool(BottomDockPane.INSPECTOR) },
              HomeQuickTool("Shoot & Voice", Icons.Default.Mic, "home_tool_audio") { onLaunchTool(BottomDockPane.AUDIO_LIB) },
              HomeQuickTool("Auto Enhance", Icons.Default.Tune, "home_tool_color") { onLaunchTool(BottomDockPane.CC_STUDIO) },
              HomeQuickTool("Text & Captions", Icons.Default.Title, "home_tool_text") { onLaunchTool(BottomDockPane.ANIME_LAB) },
              HomeQuickTool("Overlays", Icons.Default.Layers, "home_tool_overlays") { onLaunchTool(BottomDockPane.MEDIA_POOL) },
              HomeQuickTool("Velocity", Icons.Default.Speed, "home_tool_velocity") { onLaunchTool(BottomDockPane.VELOCITY) },
              HomeQuickTool("3D & Camera", Icons.Default.ViewInAr, "home_tool_camera") { onLaunchTool(BottomDockPane.CAMERA) },
              HomeQuickTool("Node Studio", Icons.Default.Hub, "home_tool_nodes") { onLaunchTool(BottomDockPane.NODES) },
              HomeQuickTool("All Tools", Icons.Default.Apps, "home_tool_all") { onLaunchTool(BottomDockPane.EFFECTS) },
            )
          }

          Column(
            modifier = Modifier
              .fillMaxSize()
              .verticalScroll(editScrollState),
          ) {
            // 1. Atmospheric Full-Bleed Hero Banner with Smooth Surface Blend
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(232.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_hero_banner_1796827655546),
                contentDescription = "Nerd Motion Studio Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )

              // Bottom fade smoothly dissolving into AppBackground (clean white in Light, charcoal in Dark)
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .background(
                    Brush.verticalGradient(
                      colorStops = arrayOf(
                        0.0f to Color.Black.copy(alpha = 0.28f),
                        0.52f to Color.Black.copy(alpha = 0.25f),
                        0.82f to VantaColors.AppBackground.copy(alpha = 0.72f),
                        1.0f to VantaColors.AppBackground,
                      ),
                    ),
                  ),
              )

              // Top Status Bar Overlay (NM Badge + Theme Mode Pill + Search Circle)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .statusBarsPadding()
                  .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Row(
                    modifier = Modifier
                      .height(34.dp)
                      .clip(RoundedCornerShape(17.dp))
                      .background(Color.Black.copy(alpha = 0.42f))
                      .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    NerdMotionMonogramMark(
                      size = 18.dp,
                      surfaceTone = LogoSurfaceTone.TRANSPARENT,
                      variant = LogoColorVariant.ACCENT,
                    )
                    Text(
                      text = "Nerd Motion",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = Color.White,
                    )
                  }

                  Box {
                    val themeIcon = when (state.themeMode) {
                      AppThemeMode.DARK -> Icons.Default.DarkMode
                      AppThemeMode.LIGHT -> Icons.Default.LightMode
                      AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                    }
                    Row(
                      modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable { themeMenuOpen = true }
                        .padding(horizontal = 10.dp)
                        .testTag("home_theme_switcher"),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(themeIcon, contentDescription = "Appearance Theme", tint = VantaColors.CyanAccent, modifier = Modifier.size(14.dp))
                      Text(
                        text = when (state.themeMode) {
                          AppThemeMode.DARK -> "Dark"
                          AppThemeMode.LIGHT -> "Light"
                          AppThemeMode.SYSTEM -> "Auto"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                      )
                    }
                    DropdownMenu(
                      expanded = themeMenuOpen,
                      onDismissRequest = { themeMenuOpen = false },
                      modifier = Modifier
                        .background(VantaColors.PanelHeader)
                        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(10.dp)),
                    ) {
                      AppThemeMode.entries.forEach { mode ->
                        val active = state.themeMode == mode
                        DropdownMenuItem(
                          text = {
                            Text(
                              text = mode.label,
                              style = MaterialTheme.typography.bodyMedium,
                              fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                              color = if (active) VantaColors.AccentBlue else VantaColors.SilverPrimary,
                            )
                          },
                          onClick = {
                            themeMenuOpen = false
                            onSelectThemeMode(mode)
                          },
                          modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}"),
                        )
                      }
                    }
                  }
                }

                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.42f))
                    .clickable { activeTab = HomeNavTab.LIBRARY }
                    .testTag("home_search_trigger"),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Default.Search, contentDescription = "Search Projects", tint = Color.White, modifier = Modifier.size(18.dp))
                }
              }

              // Bottom Hero Callout Headline
              Column(
                modifier = Modifier
                  .align(Alignment.BottomStart)
                  .fillMaxWidth()
                  .clickable { activeTab = HomeNavTab.AI_LAB }
                  .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Text(
                  text = "Try AI trends in AI Lab",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = Color.White.copy(alpha = 0.92f),
                )
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "Create your next motion edit",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (resolvedDark) Color.White else Color.White,
                  )
                  Box(
                    modifier = Modifier
                      .size(22.dp)
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }

            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
              verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
              // 2. Dual Side-by-Side Soft Sky-Cyan Hero Tiles (Screenshot 1 & 2)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // Left Primary Tile: New video (Visual Picker)
                Box(
                  modifier = Modifier
                    .weight(1.38f)
                    .height(104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VantaColors.CyanTintSurface)
                    .clickable(onClick = onQuickImportMedia)
                    .testTag("home_quick_import_button"),
                  contentAlignment = Alignment.Center,
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(VantaColors.SilverPrimary),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New video",
                        tint = VantaColors.AppBackground,
                        modifier = Modifier.size(19.dp),
                      )
                    }
                    Text(
                      text = "New video",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = VantaColors.SilverPrimary,
                    )
                  }
                }

                // Right Tile: Blank Sequence / Photo Edit (home_new_project_button)
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .height(104.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VantaColors.CyanTintSurface)
                    .clickable(onClick = onNewProject)
                    .testTag("home_new_project_button"),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(8.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(VantaColors.AppBackground.copy(alpha = 0.88f))
                      .padding(horizontal = 7.dp, vertical = 2.dp),
                  ) {
                    Text(
                      text = state.difficultyMode.label,
                      style = VantaMonoSmallStyle.copy(fontSize = 9.sp),
                      color = VantaColors.SilverPrimary,
                    )
                  }
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Box(
                      modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(VantaColors.SilverPrimary),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "New sequence or photo edit",
                        tint = VantaColors.AppBackground,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    Text(
                      text = "Blank / Photo",
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = VantaColors.SilverPrimary,
                    )
                  }
                }
              }

              // Compact Continue Active Edit Pill Row
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(VantaColors.PanelSurface)
                  .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                  .clickable(onClick = onContinueActiveProject)
                  .padding(horizontal = 12.dp)
                  .testTag("home_continue_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Resume", tint = VantaColors.AccentBlue, modifier = Modifier.size(18.dp))
                Text(
                  text = "Continue: ${state.project.name}",
                  style = MaterialTheme.typography.titleSmall,
                  color = VantaColors.SilverPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Text(
                  text = Timebase.formatCompactDuration(state.project.activeSequence.durationTicks),
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                )
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(16.dp))
              }

              // 3. Recent Projects Visual Strip (Screenshot 1)
              val dateFmt = remember { SimpleDateFormat("MM-dd", Locale.getDefault()) }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                recentProjects.forEach { item ->
                  RecentProjectThumbCard(
                    item = item,
                    isActive = item.id == state.project.id,
                    dateText = dateFmt.format(Date(item.updatedAtEpochMs)),
                    onClick = { onOpenProject(item.id) },
                  )
                }
                if (recentProjects.size < 4) {
                  repeat(4 - recentProjects.size) {
                    Box(
                      modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VantaColors.PanelSurface.copy(alpha = 0.55f)),
                    )
                  }
                }
              }

              // 4. Minimalist 3-Column Monochrome Quick-Tool Icon Grid (Screenshots 1 & 2)
              BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val cols = if (maxWidth >= 600.dp) 4 else 3
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  quickTools.chunked(cols).forEach { rowTools ->
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                      rowTools.forEach { tool ->
                        Column(
                          modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = tool.onClickAction)
                            .padding(vertical = 10.dp, horizontal = 4.dp)
                            .testTag(tool.testTag),
                          horizontalAlignment = Alignment.CenterHorizontally,
                          verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                          Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.label,
                            tint = VantaColors.SilverPrimary,
                            modifier = Modifier.size(23.dp),
                          )
                          Text(
                            text = tool.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = VantaColors.SilverPrimary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      repeat(cols - rowTools.size) {
                        Spacer(modifier = Modifier.weight(1f))
                      }
                    }
                  }
                }
              }

              // 5. Communities Discovery Section (Clearly visible on Home Edit tab per Master Prompt)
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Communities",
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = VantaColors.SilverPrimary,
                    )
                    Text(
                      text = "Anime editing groups, AMV creators & challenges",
                      style = MaterialTheme.typography.bodySmall,
                      color = VantaColors.SilverMuted,
                    )
                  }
                  Text(
                    text = "Open Hub",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = VantaColors.AccentBlue,
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .clickable(onClick = onOpenCommunityHub)
                      .padding(horizontal = 8.dp, vertical = 6.dp)
                      .testTag("home_open_community_hub"),
                  )
                }

                HomeCommunitiesSection(
                  state = state,
                  activeTabIdx = communityTabIdx,
                  onSelectTab = { communityTabIdx = it },
                  onToggleJoinGroup = onToggleJoinCommunityGroup,
                  onApplyPreset = onApplyCommunityPreset,
                  onOpenCommunityHub = onOpenCommunityHub,
                )
              }

              // 6. Templates Carousel Preview
              Column(
                modifier = Modifier.padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Templates",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = VantaColors.SilverPrimary,
                  )
                  Text(
                    text = "See all",
                    style = MaterialTheme.typography.labelMedium,
                    color = VantaColors.AccentBlue,
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .clickable { activeTab = HomeNavTab.TEMPLATES }
                      .padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                TemplatesCarousel(
                  templates = BuiltInTemplates,
                  onCreateFromTemplate = onCreateFromTemplate,
                )
              }
            }
          }

          // Sticky Scrolled Quick Action Pills Bar (Screenshot 2 behavior)
          AnimatedVisibility(
            visible = showStickyQuickBar,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.TopCenter),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .background(VantaColors.AppBackground.copy(alpha = 0.96f))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier = Modifier
                  .weight(1.38f)
                  .height(46.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(VantaColors.CyanTintSurface)
                  .clickable(onClick = onQuickImportMedia),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(VantaColors.SilverPrimary),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Default.Add, contentDescription = "New video", tint = VantaColors.AppBackground, modifier = Modifier.size(16.dp))
                }
              }
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(46.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(VantaColors.CyanTintSurface)
                  .clickable(onClick = onNewProject),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(VantaColors.SilverPrimary),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Default.Image, contentDescription = "Blank or Photo", tint = VantaColors.AppBackground, modifier = Modifier.size(14.dp))
                }
              }
            }
          }
        }

        HomeNavTab.TEMPLATES -> {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 14.dp),
          ) {
            TemplatesFullTabView(
              templates = BuiltInTemplates,
              onCreateFromTemplate = onCreateFromTemplate,
            )
          }
        }

        HomeNavTab.AI_LAB -> {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 14.dp),
          ) {
            AiLabFullTabView(
              state = state,
              onLaunchTool = onLaunchTool,
              onQuickImportMedia = onQuickImportMedia,
            )
          }
        }

        HomeNavTab.LIBRARY -> {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 14.dp),
          ) {
            LibraryFullTabView(
              state = state,
              searchQuery = searchQuery,
              onSearchChange = { searchQuery = it },
              onOpenProject = onOpenProject,
              onDuplicateProject = onDuplicateProject,
              onRequestDelete = { projectPendingDelete = it },
              onLaunchTool = onLaunchTool,
            )
          }
        }

        HomeNavTab.ME -> {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 14.dp),
          ) {
            MeSettingsTabView(
              state = state,
              expandedTutorialId = expandedTutorialId,
              onToggleTutorial = { id -> expandedTutorialId = if (expandedTutorialId == id) null else id },
              onSelectThemeMode = onSelectThemeMode,
              onSelectDifficultyMode = onSelectDifficultyMode,
              onLaunchTool = onLaunchTool,
              onOpenUpdates = onOpenUpdates,
              onOpenWhatsNew = onOpenWhatsNew,
              onOpenRoadmap = onOpenRoadmap,
            )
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
          text = "Remove '${target.name}' from Nerd Motion? Your original videos and photos stay safe on your device.",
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
private fun HomeBottomNavBar(
  activeTab: HomeNavTab,
  onSelectTab: (HomeNavTab) -> Unit,
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .background(VantaColors.AppBackground)
      .navigationBarsPadding(),
  ) {
    HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(58.dp)
        .padding(horizontal = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val items = listOf(
        Triple(HomeNavTab.EDIT, Icons.Default.ContentCut, "home_nav_edit"),
        Triple(HomeNavTab.TEMPLATES, Icons.Default.VideoLibrary, "home_nav_templates"),
        Triple(HomeNavTab.AI_LAB, Icons.Default.AutoAwesome, "home_nav_ai_lab"),
        Triple(HomeNavTab.LIBRARY, Icons.Default.FolderOpen, "home_nav_library"),
        Triple(HomeNavTab.ME, Icons.Default.Person, "home_nav_me"),
      )
      items.forEach { (tab, icon, tag) ->
        val selected = activeTab == tab
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable { onSelectTab(tab) }
            .testTag(tag),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = tab.label,
            tint = if (selected) VantaColors.SilverPrimary else VantaColors.SilverMuted,
            modifier = Modifier.size(21.dp),
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = tab.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) VantaColors.SilverPrimary else VantaColors.SilverMuted,
            maxLines = 1,
          )
        }
      }
    }
  }
}
