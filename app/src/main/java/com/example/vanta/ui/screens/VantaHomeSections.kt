package com.example.vanta.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.StudioDifficultyMode
import com.example.vanta.core.time.RationalRate
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.firebase.CommunityPresetDoc
import com.example.vanta.data.project.SavedProjectSummary
import com.example.vanta.data.update.UpdateCheckState
import com.example.vanta.ui.viewmodel.BottomDockPane
import com.example.vanta.ui.viewmodel.StudioProjectTemplate
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal enum class HomeNavTab(val label: String) {
  EDIT("Edit"),
  TEMPLATES("Templates"),
  AI_LAB("AI Lab"),
  LIBRARY("Library"),
  ME("Me"),
}

internal val BuiltInTemplates = listOf(
  StudioProjectTemplate(
    id = "tpl_amv_9_16",
    title = "AMV Impact Vertical",
    subtitle = "9:16 · 60fps · Dual Layer",
    category = "AMV & Edits",
    width = 1080,
    height = 1920,
    frameRate = RationalRate.FPS_60,
    extraVideoTracks = 1,
    bpmHint = 140,
  ),
  StudioProjectTemplate(
    id = "tpl_velocity_16_9",
    title = "Velocity Widescreen",
    subtitle = "16:9 · 60fps · Time Ramp Ready",
    category = "Velocity",
    width = 1920,
    height = 1080,
    frameRate = RationalRate.FPS_60,
    extraVideoTracks = 1,
    bpmHint = 128,
  ),
  StudioProjectTemplate(
    id = "tpl_sakuga_24",
    title = "Sakuga Cinema Cut",
    subtitle = "16:9 · 24fps · 3 Layers",
    category = "Anime Cinema",
    width = 1920,
    height = 1080,
    frameRate = RationalRate.FPS_24,
    extraVideoTracks = 2,
    bpmHint = 112,
  ),
  StudioProjectTemplate(
    id = "tpl_square_loop",
    title = "Motion Graphics Loop",
    subtitle = "1:1 · 30fps · Multi-Layer",
    category = "Motion Design",
    width = 1080,
    height = 1080,
    frameRate = RationalRate.FPS_30,
    extraVideoTracks = 2,
    bpmHint = 120,
  ),
)

internal data class HomeCommunityGroup(
  val id: String,
  val name: String,
  val focus: String,
  val membersLabel: String,
)

internal val CommunityGroups = listOf(
  HomeCommunityGroup("grp_anime", "Anime Editing Lab", "Sakuga cuts, manga ink, aura compositing", "4.8k editors"),
  HomeCommunityGroup("grp_amv", "AMV Creators Collective", "Beat sync transitions, impact frames & shakes", "6.2k editors"),
  HomeCommunityGroup("grp_velocity", "Velocity & Time Remap", "Smooth reverse curves, optical slow-mo graphs", "3.9k editors"),
)

internal data class HomeTutorialGuide(
  val id: String,
  val title: String,
  val durationLabel: String,
  val summary: String,
  val steps: List<String>,
  val tryPane: BottomDockPane,
)

internal val BuiltInTutorials = listOf(
  HomeTutorialGuide(
    id = "tut_curves",
    title = "Keyframe Curves & Custom Bézier",
    durationLabel = "2 min read",
    summary = "Animate position, scale, rotation, and opacity with smooth Ease In/Out or draggable Bézier tangents.",
    steps = listOf(
      "Select any clip on the timeline and use the Quick Keyframe bar below the preview.",
      "Move the playhead, tap a diamond button, then adjust Transform sliders.",
      "Drag diamonds directly on the timeline track or refine tangents in Curve Graph.",
    ),
    tryPane = BottomDockPane.INSPECTOR,
  ),
  HomeTutorialGuide(
    id = "tut_layers",
    title = "Multi-Layer Compositing & Parenting",
    durationLabel = "3 min read",
    summary = "Stack character PNGs, overlays, and Adjustment Layers and link child motion to parent clips.",
    steps = listOf(
      "Use Add Track to stack multiple visual layers; reorder layers from any track header menu.",
      "Select an upper clip and assign a Parent Clip inside Layers → Clip tab.",
      "Toggle Adjustment Layer on an upper clip to cascade grades & FX across underlying layers.",
    ),
    tryPane = BottomDockPane.TIMELINE,
  ),
  HomeTutorialGuide(
    id = "tut_velocity",
    title = "Smooth Reverse & Velocity Sync",
    durationLabel = "2 min read",
    summary = "Build cached intra-frame reversed proxies so scrubbed and exported reverse cuts stay responsive.",
    steps = listOf(
      "Select a video clip and open Effects → Slow-Mo & Rev.",
      "Toggle Smooth Reverse to generate the cached local proxy with live progress.",
      "Combine with Velocity curve presets and Beat Markers.",
    ),
    tryPane = BottomDockPane.EFFECTS,
  ),
)

@Composable
internal fun RecentProjectThumbCard(
  item: SavedProjectSummary,
  isActive: Boolean,
  dateText: String,
  onClick: () -> Unit,
) {
  val thumbModel = remember(item.thumbnailPath) {
    val raw = item.thumbnailPath ?: return@remember null
    if (raw.startsWith("/")) File(raw) else raw
  }
  val ratioBadge = when {
    item.width == 1080 && item.height == 1920 -> "9:16"
    item.width == item.height -> "1:1"
    else -> "16:9"
  }

  Column(
    modifier = Modifier
      .width(88.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .testTag("home_recent_${item.id}"),
    verticalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier = Modifier
        .size(88.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(VantaColors.PanelSurface)
        .border(
          width = if (isActive) 1.5.dp else 1.dp,
          color = if (isActive) VantaColors.CyanAccent else VantaColors.HairlineBorder,
          shape = RoundedCornerShape(12.dp),
        ),
    ) {
      if (thumbModel != null) {
        AsyncImage(
          model = thumbModel,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.linearGradient(
                listOf(VantaColors.PanelSurface, VantaColors.PanelHeader),
              ),
            ),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = ratioBadge,
            style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
            color = if (isActive) VantaColors.AccentBlue else VantaColors.SilverMuted,
          )
        }
      }

      // Subtle bottom scrim + date label matching reference screenshot
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .align(Alignment.BottomCenter)
          .background(
            Brush.verticalGradient(
              listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)),
            ),
          )
          .padding(horizontal = 6.dp, vertical = 4.dp),
      ) {
        Text(
          text = dateText,
          style = VantaMonoSmallStyle,
          color = Color.White.copy(alpha = 0.92f),
          maxLines = 1,
        )
      }
    }

    Text(
      text = item.name,
      style = MaterialTheme.typography.labelSmall,
      color = VantaColors.SilverPrimary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 2.dp),
    )
  }
}

@Composable
internal fun HomeCommunitiesSection(
  state: VantaStudioUiState,
  activeTabIdx: Int,
  onSelectTab: (Int) -> Unit,
  onToggleJoinGroup: (String) -> Unit,
  onApplyPreset: (CommunityPresetDoc) -> Unit,
  onOpenCommunityHub: () -> Unit,
) {
  val tabs = listOf(
    "Groups" to Icons.Default.Groups,
    "Challenges" to Icons.Default.EmojiEvents,
    "Shared Edits" to Icons.Default.Share,
    "Discussions" to Icons.Default.Forum,
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(VantaColors.PanelSurface)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(16.dp))
      .padding(14.dp)
      .testTag("home_communities_section"),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      tabs.forEachIndexed { idx, (label, icon) ->
        val selected = idx == activeTabIdx
        Row(
          modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) VantaColors.CyanAccent else VantaColors.ControlSurface)
            .clickable { onSelectTab(idx) }
            .padding(horizontal = 12.dp)
            .testTag("home_community_tab_${label.lowercase().replace(" ", "_")}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) VantaColors.OnCyanAccent else VantaColors.SilverSecondary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) VantaColors.OnCyanAccent else VantaColors.SilverPrimary,
          )
        }
      }
    }

    when (activeTabIdx) {
      0 -> {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          CommunityGroups.forEach { group ->
            val joined = group.id in state.joinedCommunityIds
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VantaColors.AppBackground.copy(alpha = 0.72f))
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = group.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = VantaColors.SilverPrimary,
                )
                Text(
                  text = "${group.focus} · ${group.membersLabel}",
                  style = MaterialTheme.typography.bodySmall,
                  color = VantaColors.SilverMuted,
                )
              }
              Box(
                modifier = Modifier
                  .height(32.dp)
                  .clip(RoundedCornerShape(16.dp))
                  .background(if (joined) VantaColors.SavedGreen.copy(alpha = 0.16f) else VantaColors.ControlSurface)
                  .border(
                    1.dp,
                    if (joined) VantaColors.SavedGreen else VantaColors.ActiveBorder,
                    RoundedCornerShape(16.dp),
                  )
                  .clickable { onToggleJoinGroup(group.id) }
                  .padding(horizontal = 12.dp)
                  .testTag("community_join_${group.id}"),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = if (joined) "Joined" else "Join",
                  style = MaterialTheme.typography.labelMedium,
                  color = if (joined) VantaColors.SavedGreen else VantaColors.SilverPrimary,
                )
              }
            }
          }
        }
      }

      1 -> {
        val challenges = state.pro.challenges
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (challenges.isEmpty()) {
            CommunityInlineCard(
              title = "Weekly AMV 140 BPM Cup",
              subtitle = "Build a 6-second velocity transition edit synced to markers and share your effect chain.",
              actionLabel = "Open Hub",
              onClick = onOpenCommunityHub,
            )
            CommunityInlineCard(
              title = "Clean Character Entrance Showcase",
              subtitle = "Combine multi-layer masking, shockwave ripple, and custom Bézier easing.",
              actionLabel = "Enter",
              onClick = onOpenCommunityHub,
            )
          } else {
            challenges.take(3).forEach { ch ->
              CommunityInlineCard(
                title = ch.title,
                subtitle = "${ch.theme} · ${ch.entriesCount} entries · ${ch.bpmTarget} BPM",
                actionLabel = "Open Hub",
                onClick = onOpenCommunityHub,
              )
            }
          }
        }
      }

      2 -> {
        val presets = state.pro.communityPresets
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (presets.isEmpty()) {
            CommunityInlineCard(
              title = "Share Your First Edit Chain",
              subtitle = "Open Community Hub to sign in and publish effect chains, velocity curves, and LUT grades.",
              actionLabel = "Share Edit",
              onClick = onOpenCommunityHub,
            )
          } else {
            presets.take(3).forEach { doc ->
              CommunityInlineCard(
                title = doc.title,
                subtitle = "by ${doc.authorHandle} · ${doc.category} · ${doc.remixCount} remixes",
                actionLabel = "Apply",
                onClick = { onApplyPreset(doc) },
              )
            }
          }
        }
      }

      else -> {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          CommunityInlineCard(
            title = "Curve Graph Breakdown: Snappy 2-Frame Overshoot",
            subtitle = "Share handle positions for tight velocity ramps and clean anime punches.",
            actionLabel = "Open Hub",
            onClick = onOpenCommunityHub,
          )
          CommunityInlineCard(
            title = "Compositing Tip: Adjustment Layer vs Per-Clip FX",
            subtitle = "When to isolate FX per layer versus cascading an adjustment track.",
            actionLabel = "Discuss",
            onClick = onOpenCommunityHub,
          )
        }
      }
    }
  }
}

@Composable
private fun CommunityInlineCard(
  title: String,
  subtitle: String,
  actionLabel: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(VantaColors.AppBackground.copy(alpha = 0.72f))
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    }
    Box(
      modifier = Modifier
        .height(32.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(VantaColors.ControlSurface)
        .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(16.dp))
        .padding(horizontal = 11.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(actionLabel, style = MaterialTheme.typography.labelMedium, color = VantaColors.AccentBlue)
    }
  }
}

@Composable
internal fun TemplatesCarousel(
  templates: List<StudioProjectTemplate>,
  onCreateFromTemplate: (StudioProjectTemplate) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState())
      .testTag("home_templates_section"),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    templates.forEach { tpl ->
      Column(
        modifier = Modifier
          .width(196.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .clickable { onCreateFromTemplate(tpl) }
          .padding(14.dp)
          .testTag("template_card_${tpl.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = tpl.category.uppercase(),
            style = VantaMonoSmallStyle,
            color = VantaColors.AccentBlue,
          )
          Icon(
            imageVector = Icons.Default.VideoLibrary,
            contentDescription = null,
            tint = VantaColors.SilverMuted,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(
          text = tpl.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = tpl.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
    }
  }
}

@Composable
internal fun TemplatesFullTabView(
  templates: List<StudioProjectTemplate>,
  onCreateFromTemplate: (StudioProjectTemplate) -> Unit,
) {
  var selectedCategory by remember { mutableStateOf("All") }
  val categories = remember(templates) { listOf("All") + templates.map { it.category }.distinct() }
  val shown = remember(templates, selectedCategory) {
    if (selectedCategory == "All") templates else templates.filter { it.category == selectedCategory }
  }

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = "Templates",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.SilverPrimary,
      )
      Text(
        text = "Start with curated frame rates, aspect ratios, and multi-layer tracks",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      categories.forEach { cat ->
        val selected = cat == selectedCategory
        Box(
          modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(if (selected) VantaColors.CyanAccent else VantaColors.PanelSurface)
            .border(1.dp, if (selected) VantaColors.CyanAccent else VantaColors.HairlineBorder, RoundedCornerShape(17.dp))
            .clickable { selectedCategory = cat }
            .padding(horizontal = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = cat,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) VantaColors.OnCyanAccent else VantaColors.SilverPrimary,
          )
        }
      }
    }

    shown.forEach { tpl ->
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .clickable { onCreateFromTemplate(tpl) }
          .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(VantaColors.CyanTintSurface),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "${tpl.width / 120}:${tpl.height / 120}".let {
              if (tpl.width == 1080 && tpl.height == 1920) "9:16"
              else if (tpl.width == tpl.height) "1:1"
              else "16:9"
            },
            style = VantaMonoSmallStyle.copy(fontWeight = FontWeight.Bold),
            color = VantaColors.SilverPrimary,
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(tpl.category.uppercase(), style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          Text(tpl.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
          Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
        }
        Box(
          modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(VantaColors.CyanAccent)
            .padding(horizontal = 14.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text("Use", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VantaColors.OnCyanAccent)
        }
      }
    }
  }
}

@Composable
internal fun AiLabFullTabView(
  state: VantaStudioUiState,
  onLaunchTool: (BottomDockPane) -> Unit,
  onQuickImportMedia: () -> Unit,
) {
  val caps = state.deviceCapabilities
  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = "AI Lab",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.SilverPrimary,
      )
      Text(
        text = "On-device analysis and managed studio tools with no user API key required",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }

    AiToolActionCard(
      icon = Icons.Default.GraphicEq,
      title = "Beat Sync & AutoCut",
      subtitle = "Analyze music rhythm locally and build editable beat-synced cut suggestions on your timeline.",
      badge = "ON-DEVICE",
      onClick = { onLaunchTool(BottomDockPane.AI_TOOLS) },
    )
    AiToolActionCard(
      icon = Icons.Default.FaceRetouchingNatural,
      title = "Subject Cutout & Background Removal",
      subtitle = "Isolate characters or refine manual Bézier masks per layer with feathering and keyframing.",
      badge = "LOCAL MASK",
      onClick = { onLaunchTool(BottomDockPane.INSPECTOR) },
    )
    AiToolActionCard(
      icon = Icons.Default.AutoFixHigh,
      title = "Quality Engine & Smart Sharpen",
      subtitle = "Enhance detail, reduce blocking/banding, and toggle export clarity improvements.",
      badge = "SHADER FX",
      onClick = { onLaunchTool(BottomDockPane.AI_TOOLS) },
    )
    AiToolActionCard(
      icon = Icons.Default.AutoAwesome,
      title = "Import Media for Auto-Edit",
      subtitle = "Pick clips or photos to inspect scenes, motion, and frame rates directly in the editor.",
      badge = "START",
      onClick = onQuickImportMedia,
    )

    // Transparent Device Capability & Local AI Status card
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(VantaColors.PanelSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Default.Memory, contentDescription = null, tint = VantaColors.AccentBlue, modifier = Modifier.size(18.dp))
        Text("Local AI & Hardware Status", style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
      }
      val capLine = if (caps != null) {
        "${caps.deviceModel} · ${caps.cpuCores} cores · ${caps.totalRamMb}MB RAM · Preview: ${caps.maxRecommendedPreviewResolution.label}"
      } else {
        "Detecting device capabilities..."
      }
      Text(capLine, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
      Text(
        text = "On-device beat analysis, scene detection, and mask tools run offline without external keys. Large generative video models are disabled on unsupported devices.",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }
  }
}

@Composable
private fun AiToolActionCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  badge: String,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(VantaColors.PanelSurface)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(14.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(VantaColors.CyanTintSurface),
      contentAlignment = Alignment.Center,
    ) {
      Icon(icon, contentDescription = title, tint = VantaColors.SilverPrimary, modifier = Modifier.size(22.dp))
    }
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
        Text(badge, style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
      }
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    }
    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(18.dp))
  }
}

@Composable
internal fun LibraryFullTabView(
  state: VantaStudioUiState,
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onRequestDelete: (SavedProjectSummary) -> Unit,
  onLaunchTool: (BottomDockPane) -> Unit,
) {
  val filtered = remember(state.savedProjects, searchQuery) {
    if (searchQuery.isBlank()) state.savedProjects
    else state.savedProjects.filter { it.name.contains(searchQuery, ignoreCase = true) }
  }

  Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = "Library & Projects",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.SilverPrimary,
      )
      Text(
        text = "${filtered.size} saved project(s) · Clips, Audio & Media Bin",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier
          .weight(1f)
          .height(50.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
          .clickable { onLaunchTool(BottomDockPane.MEDIA_POOL) }
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Default.FolderOpen, contentDescription = null, tint = VantaColors.AccentBlue, modifier = Modifier.size(18.dp))
        Text("Media & Clips", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
      }
      Row(
        modifier = Modifier
          .weight(1f)
          .height(50.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
          .clickable { onLaunchTool(BottomDockPane.AUDIO_LIB) }
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Default.MusicNote, contentDescription = null, tint = VantaColors.AudioWaveCyan, modifier = Modifier.size(18.dp))
        Text("Audio Vault", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
      }
    }

    MyProjectsSection(
      activeProjectId = state.project.id,
      filteredProjects = filtered,
      searchQuery = searchQuery,
      onSearchChange = onSearchChange,
      onOpenProject = onOpenProject,
      onDuplicateProject = onDuplicateProject,
      onRequestDelete = onRequestDelete,
    )
  }
}

@Composable
internal fun MeSettingsTabView(
  state: VantaStudioUiState,
  expandedTutorialId: String?,
  onToggleTutorial: (String) -> Unit,
  onSelectThemeMode: (AppThemeMode) -> Unit,
  onSelectDifficultyMode: (StudioDifficultyMode) -> Unit,
  onLaunchTool: (BottomDockPane) -> Unit,
  onOpenUpdates: () -> Unit,
  onOpenWhatsNew: () -> Unit,
  onOpenRoadmap: () -> Unit,
) {
  val updateReady = (state.updateCheckState as? UpdateCheckState.Ready)?.info?.isUpdateAvailable == true

  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = "Studio & Preferences",
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.SilverPrimary,
      )
      Text(
        text = "Appearance, editor mode, tutorials, and updates",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
    }

    // 1. Appearance Mode (Dark / Light / Follow System)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(VantaColors.PanelSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Appearance", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AppThemeMode.entries.forEach { mode ->
          val active = state.themeMode == mode
          val icon = when (mode) {
            AppThemeMode.DARK -> Icons.Default.DarkMode
            AppThemeMode.LIGHT -> Icons.Default.LightMode
            AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
          }
          Row(
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (active) VantaColors.CyanAccent else VantaColors.ControlSurface)
              .clickable { onSelectThemeMode(mode) }
              .padding(horizontal = 8.dp)
              .testTag("me_theme_option_${mode.name.lowercase()}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              icon,
              contentDescription = mode.label,
              tint = if (active) VantaColors.OnCyanAccent else VantaColors.SilverSecondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
              text = if (mode == AppThemeMode.SYSTEM) "System" else mode.label,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
              color = if (active) VantaColors.OnCyanAccent else VantaColors.SilverPrimary,
              maxLines = 1,
            )
          }
        }
      }
    }

    // 2. Editor Mode (Easy / Normal / Advanced)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(VantaColors.PanelSurface)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text("Workspace Mode", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
      Text(
        text = "Adjust control complexity without affecting saved project data",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverMuted,
      )
      StudioDifficultyMode.entries.forEach { mode ->
        val active = state.difficultyMode == mode
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) VantaColors.CyanTintSurface else VantaColors.AppBackground.copy(alpha = 0.65f))
            .border(1.dp, if (active) VantaColors.CyanAccent else VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .clickable { onSelectDifficultyMode(mode) }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("difficulty_mode_${mode.name.lowercase()}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(mode.label, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
            Text(mode.summary, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
          }
          if (active) {
            Icon(Icons.Default.Check, contentDescription = "Active Mode", tint = VantaColors.AccentBlue, modifier = Modifier.size(18.dp))
          }
        }
      }
    }

    // 3. Learning & Tutorials
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "Learning & Tutorials",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.SilverPrimary,
      )
      LearningTutorialsList(
        guides = BuiltInTutorials,
        expandedId = expandedTutorialId,
        onToggleExpand = onToggleTutorial,
        onTryPane = onLaunchTool,
      )
    }

    // 4. Sync Updates, What's New & Engine Info
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(if (updateReady) VantaColors.SavedGreen.copy(alpha = 0.16f) else VantaColors.PanelSurface)
          .border(1.dp, if (updateReady) VantaColors.SavedGreen else VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
          .clickable(onClick = onOpenUpdates)
          .padding(horizontal = 12.dp)
          .testTag("home_updates_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Default.SystemUpdate, contentDescription = "Updates", tint = if (updateReady) VantaColors.SavedGreen else VantaColors.AccentBlue, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (updateReady) "Update Ready" else "Sync Updates", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
      }
      Row(
        modifier = Modifier
          .weight(1f)
          .height(48.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
          .clickable(onClick = onOpenWhatsNew)
          .padding(horizontal = 12.dp)
          .testTag("home_whats_new_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
      ) {
        Icon(Icons.Default.Tune, contentDescription = null, tint = VantaColors.SilverSecondary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text("What's New", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.Center,
    ) {
      Text(
        text = "Engine Info & Roadmap",
        style = MaterialTheme.typography.labelMedium,
        color = VantaColors.SilverMuted,
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .clickable(onClick = onOpenRoadmap)
          .padding(horizontal = 12.dp, vertical = 8.dp),
      )
    }
  }
}

@Composable
internal fun LearningTutorialsList(
  guides: List<HomeTutorialGuide>,
  expandedId: String?,
  onToggleExpand: (String) -> Unit,
  onTryPane: (BottomDockPane) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().testTag("home_tutorials_section"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    guides.forEach { guide ->
      val expanded = guide.id == expandedId
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .clickable { onToggleExpand(guide.id) }
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.School,
            contentDescription = null,
            tint = VantaColors.AccentBlue,
            modifier = Modifier.size(20.dp),
          )
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(guide.title, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
            Text(guide.durationLabel, style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
          }
          Icon(
            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = VantaColors.SilverSecondary,
            modifier = Modifier.size(20.dp),
          )
        }

        AnimatedVisibility(visible = expanded) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(guide.summary, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
            guide.steps.forEachIndexed { idx, step ->
              Text(
                text = "${idx + 1}. $step",
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.SilverMuted,
              )
            }
            Box(
              modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(VantaColors.CyanAccent)
                .clickable { onTryPane(guide.tryPane) }
                .padding(horizontal = 14.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text("Try in Studio", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = VantaColors.OnCyanAccent)
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun MyProjectsSection(
  activeProjectId: String,
  filteredProjects: List<SavedProjectSummary>,
  searchQuery: String,
  onSearchChange: (String) -> Unit,
  onOpenProject: (String) -> Unit,
  onDuplicateProject: (String) -> Unit,
  onRequestDelete: (SavedProjectSummary) -> Unit,
) {
  val dateFmt = remember { SimpleDateFormat("MMM dd", Locale.getDefault()) }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("home_my_projects_section"),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    OutlinedTextField(
      value = searchQuery,
      onValueChange = onSearchChange,
      placeholder = { Text("Search projects", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
      leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = VantaColors.SilverMuted, modifier = Modifier.size(18.dp)) },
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
        .height(52.dp)
        .testTag("home_projects_search"),
    )

    if (filteredProjects.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.PanelSurface)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .padding(vertical = 28.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = if (searchQuery.isBlank()) "No saved projects yet. Tap New video above." else "No projects matching '$searchQuery'.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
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
  val thumbModel = remember(item.thumbnailPath) {
    val raw = item.thumbnailPath ?: return@remember null
    if (raw.startsWith("/")) File(raw) else raw
  }

  val rowBorder by animateColorAsState(
    if (isActive) VantaColors.CyanAccent.copy(alpha = 0.7f) else VantaColors.HairlineBorder,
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
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier = Modifier
        .size(width = 50.dp, height = 50.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.ControlSurface),
      contentAlignment = Alignment.Center,
    ) {
      if (thumbModel != null) {
        AsyncImage(
          model = thumbModel,
          contentDescription = item.name,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Text(ratioBadge, style = VantaMonoSmallStyle, color = if (isActive) VantaColors.AccentBlue else VantaColors.SilverSecondary)
      }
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
      IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
        Icon(Icons.Default.MoreVert, contentDescription = "Project Actions", tint = VantaColors.SilverSecondary, modifier = Modifier.size(20.dp))
      }
      DropdownMenu(
        expanded = menuOpen,
        onDismissRequest = { menuOpen = false },
        modifier = Modifier
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.ActiveBorder, RoundedCornerShape(10.dp)),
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
