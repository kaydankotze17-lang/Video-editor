package com.example.vanta.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.AnimeAuraColor
import com.example.vanta.core.model.AnimeCaptionStyle
import com.example.vanta.core.model.AnimeParticleTheme
import com.example.vanta.core.model.AnimePresetCategory
import com.example.vanta.core.model.AnimeStyleConfig
import com.example.vanta.core.model.AnimeTransitionStyle
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.engine.anime.AnimeStylePreset
import com.example.vanta.engine.anime.TikTokAnimeEngine

@Composable
fun AnimeLabPanel(
  clip: TimelineClip?,
  seqWidth: Int,
  seqHeight: Int,
  onApplyPreset: (AnimeStylePreset) -> Unit,
  onUpdateAnimeFx: ((AnimeStyleConfig) -> AnimeStyleConfig) -> Unit,
  onRunBeatSync: (Int) -> Unit,
  onTriggerImpactFrame: () -> Unit,
  onConvertTikTok9x16: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedCategory by remember { mutableStateOf(AnimePresetCategory.ALL) }
  var selectedBpm by remember { mutableIntStateOf(135) }

  val filteredPresets = remember(selectedCategory) {
    if (selectedCategory == AnimePresetCategory.ALL) {
      TikTokAnimeEngine.stylePresets
    } else {
      TikTokAnimeEngine.stylePresets.filter { it.category == selectedCategory }
    }
  }

  Column(
    modifier = modifier
      .background(VantaColors.PanelSurface)
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Header + One-Tap TikTok 9:16 Action
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column {
        Text("ANIME & PHONK EDIT LAB", style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
        Text(
          text = "32 Viral AMV Styles · Impact Frames · Speed Lines · Beat Sync",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
        )
      }
      val isVertical = seqWidth == 1080 && seqHeight == 1920
      Row(
        modifier = Modifier
          .height(30.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(if (isVertical) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
          .border(1.dp, if (isVertical) VantaColors.AccentBlue else VantaColors.ActiveBorder, RoundedCornerShape(8.dp))
          .clickable(onClick = onConvertTikTok9x16)
          .padding(horizontal = 8.dp)
          .testTag("anime_9x16_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(Icons.Default.AspectRatio, contentDescription = "Convert to 9:16", tint = VantaColors.AccentBlue, modifier = Modifier.size(14.dp))
        Text(if (isVertical) "9:16 60FPS ✓" else "Set 9:16 TikTok", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
      }
    }

    if (clip == null) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Select a video or photo clip on the timeline to apply Anime / Phonk presets, speed lines, beat-sync velocity, impact frames, or kinetic captions.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
      return
    }

    val anime = clip.animeFx
    Column(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // 1. One-Tap AMV Action Bar (Beat Sync + Impact Frame + BPM)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("ONE-TAP AMV GENERATORS", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(120, 135, 150, 170).forEach { bpm ->
              val sel = selectedBpm == bpm
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(if (sel) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                  .border(1.dp, if (sel) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                  .clickable { selectedBpm = bpm }
                  .padding(horizontal = 6.dp, vertical = 2.dp),
              ) {
                Text("$bpm BPM", style = VantaMonoSmallStyle, color = if (sel) VantaColors.AccentBlue else VantaColors.SilverMuted)
              }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .height(34.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(VantaColors.ControlSurface)
              .border(1.dp, VantaColors.AccentBlue.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
              .clickable { onRunBeatSync(selectedBpm) }
              .testTag("anime_beat_sync_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(Icons.Default.GraphicEq, contentDescription = "Beat Sync Velocity", tint = VantaColors.AccentBlue, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Auto Beat Sync", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
          }
          Row(
            modifier = Modifier
              .weight(1f)
              .height(34.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(VantaColors.ControlSurface)
              .border(1.dp, VantaColors.PlayheadNeedle.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
              .clickable(onClick = onTriggerImpactFrame)
              .testTag("anime_impact_frame_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(Icons.Default.Bolt, contentDescription = "Punch Impact Frame", tint = VantaColors.PlayheadNeedle, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text("Impact Frame @ Head", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
          }
        }
      }

      // 2. 32 Curated Anime / Phonk Presets
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AnimePresetCategory.entries.forEach { cat ->
          val active = selectedCategory == cat
          val catBg by animateColorAsState(if (active) VantaColors.AccentBlueMuted else VantaColors.ControlSurface, tween(140), label = "anm_cat_bg")
          val catBorder by animateColorAsState(if (active) VantaColors.AccentBlue else VantaColors.HairlineBorder, tween(140), label = "anm_cat_border")
          Box(
            modifier = Modifier
              .height(28.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(catBg)
              .border(1.dp, catBorder, RoundedCornerShape(10.dp))
              .clickable { selectedCategory = cat }
              .padding(horizontal = 9.dp)
              .testTag("anime_cat_${cat.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(cat.label, style = VantaMonoSmallStyle, color = if (active) VantaColors.SilverPrimary else VantaColors.SilverSecondary)
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        filteredPresets.forEach { preset ->
          val isActive = anime.activePresetId == preset.id
          val cardBg by animateColorAsState(if (isActive) VantaColors.AccentBlueMuted else VantaColors.StudioCanvas, tween(150), label = "anm_card_bg")
          val cardBorder by animateColorAsState(if (isActive) VantaColors.AccentBlue else VantaColors.HairlineBorder, tween(150), label = "anm_card_border")
          Column(
            modifier = Modifier
              .width(152.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(cardBg)
              .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
              .clickable { onApplyPreset(preset) }
              .padding(8.dp)
              .testTag("anime_preset_${preset.id}"),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = preset.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) VantaColors.AccentBlue else VantaColors.SilverPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .background(Color(preset.animeFx.auraColor.argbHex), RoundedCornerShape(4.dp)),
              )
            }
            Text(
              text = preset.summary,
              style = VantaMonoSmallStyle,
              color = VantaColors.SilverMuted,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      // 3. Intro Transition & Aura Swatches
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text("VIRAL INTRO TRANSITION", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AnimeTransitionStyle.entries.forEach { tr ->
            val sel = anime.introTransition == tr
            Box(
              modifier = Modifier
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                .border(1.dp, if (sel) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable { onUpdateAnimeFx { it.copy(introTransition = tr) } }
                .padding(horizontal = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(tr.label, style = VantaMonoSmallStyle, color = if (sel) VantaColors.SilverPrimary else VantaColors.SilverMuted)
            }
          }
        }

        Text("DOMAIN AURA COLOR & PARTICLE THEME", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          AnimeAuraColor.entries.forEach { col ->
            val sel = anime.auraColor == col
            Row(
              modifier = Modifier
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) VantaColors.ControlSurfaceHover else VantaColors.ControlSurface)
                .border(1.dp, if (sel) Color(col.argbHex) else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable {
                  onUpdateAnimeFx {
                    it.copy(auraColor = col, auraIntensity = if (it.auraIntensity < 0.1f) 0.65f else it.auraIntensity)
                  }
                }
                .padding(horizontal = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(modifier = Modifier.size(9.dp).background(Color(col.argbHex), RoundedCornerShape(5.dp)))
              Text(col.label, style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
            }
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AnimeParticleTheme.entries.forEach { pt ->
            val sel = anime.particleTheme == pt
            Box(
              modifier = Modifier
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                .border(1.dp, if (sel) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable { onUpdateAnimeFx { it.copy(particleTheme = pt) } }
                .padding(horizontal = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(pt.label, style = VantaMonoSmallStyle, color = if (sel) VantaColors.SilverPrimary else VantaColors.SilverMuted)
            }
          }
        }
      }

      // 4. Stylized Anime Sliders
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        AnimeSliderRow("Anime Speed Lines", anime.speedLines) { v -> onUpdateAnimeFx { it.copy(speedLines = v) } }
        AnimeSliderRow("Domain Aura Bloom", anime.auraIntensity) { v -> onUpdateAnimeFx { it.copy(auraIntensity = v) } }
        AnimeSliderRow("Beat Pulse Pump", anime.beatPulseStrength) { v -> onUpdateAnimeFx { it.copy(beatPulseStrength = v) } }
        AnimeSliderRow("Impact Invert Flash", anime.impactInvert) { v -> onUpdateAnimeFx { it.copy(impactInvert = v) } }
        AnimeSliderRow("2.39:1 Cinema Letterbox", anime.letterboxRatio) { v -> onUpdateAnimeFx { it.copy(letterboxRatio = v) } }
        AnimeSliderRow("90s VHS Retro", anime.vhsRetro) { v -> onUpdateAnimeFx { it.copy(vhsRetro = v) } }
        AnimeSliderRow("Manga Ink Halftone", anime.mangaInk) { v -> onUpdateAnimeFx { it.copy(mangaInk = v) } }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Mirror / Overscan Edges", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text("Prevents black borders during heavy shake & whip spin", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
          }
          Switch(
            checked = anime.mirrorEdges,
            onCheckedChange = { checked -> onUpdateAnimeFx { it.copy(mirrorEdges = checked) } },
            colors = SwitchDefaults.colors(checkedThumbColor = VantaColors.AccentBlue),
          )
        }
      }

      // 5. Kinetic Anime Caption & Watermark Studio
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(VantaColors.StudioCanvas, RoundedCornerShape(8.dp))
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text("KINETIC ANIME CAPTIONS & WATERMARK", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
        OutlinedTextField(
          value = anime.captionText,
          onValueChange = { txt ->
            onUpdateAnimeFx {
              val nextStyle = if (it.captionStyle == AnimeCaptionStyle.NONE && txt.isNotBlank()) {
                AnimeCaptionStyle.NEON_GLOW
              } else {
                it.captionStyle
              }
              it.copy(captionText = txt, captionStyle = nextStyle)
            }
          },
          placeholder = { Text("Enter dialogue, lyric, or @handle...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedContainerColor = VantaColors.PanelSurface,
            unfocusedContainerColor = VantaColors.PanelSurface,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("anime_caption_input"),
        )

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          TikTokAnimeEngine.quickCaptionTags.forEach { tag ->
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(VantaColors.ControlSurface)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable {
                  onUpdateAnimeFx {
                    it.copy(
                      captionText = tag,
                      captionStyle = if (it.captionStyle == AnimeCaptionStyle.NONE) AnimeCaptionStyle.MANGA_BOLD else it.captionStyle,
                    )
                  }
                }
                .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
              Text(tag, style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
            }
          }
        }

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AnimeCaptionStyle.entries.forEach { st ->
            val sel = anime.captionStyle == st
            Box(
              modifier = Modifier
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                .border(1.dp, if (sel) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable { onUpdateAnimeFx { it.copy(captionStyle = st) } }
                .padding(horizontal = 8.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(st.label, style = VantaMonoSmallStyle, color = if (sel) VantaColors.SilverPrimary else VantaColors.SilverMuted)
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          listOf("Top" to 0.16f, "Center" to 0.50f, "Bottom" to 0.82f).forEach { (posLabel, posY) ->
            val sel = kotlin.math.abs(anime.captionPositionY - posY) < 0.14f
            Box(
              modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (sel) VantaColors.AccentBlueMuted else VantaColors.ControlSurface)
                .border(1.dp, if (sel) VantaColors.AccentBlue else VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable { onUpdateAnimeFx { it.copy(captionPositionY = posY) } },
              contentAlignment = Alignment.Center,
            ) {
              Text(posLabel, style = VantaMonoSmallStyle, color = if (sel) VantaColors.SilverPrimary else VantaColors.SilverMuted)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AnimeSliderRow(
  label: String,
  value: Float,
  onValueChange: (Float) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(label, style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
      Text("${(value * 100).toInt()}%", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
    }
    Slider(
      value = value.coerceIn(0f, 1f),
      onValueChange = onValueChange,
      valueRange = 0f..1f,
      colors = SliderDefaults.colors(
        thumbColor = VantaColors.AccentBlue,
        activeTrackColor = VantaColors.AccentBlue,
        inactiveTrackColor = VantaColors.HairlineBorder,
      ),
      modifier = Modifier.height(26.dp),
    )
  }
}
