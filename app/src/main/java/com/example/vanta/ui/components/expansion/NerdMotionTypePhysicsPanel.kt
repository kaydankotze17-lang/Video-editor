package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.KineticTypographyTemplate
import com.example.vanta.core.model.PhysicsPreset
import com.example.vanta.core.model.SubtitlePresetStyle
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Nerd Motion Typography (31..40) & Motion/Physics Simulation (41..50) Panel.
 */
@Composable
fun NerdMotionTypePhysicsPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val suite = proCtrl.suite
  val clip = state.primarySelectedClip
  val pro = state.pro

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (clip == null) {
      ProSectionCard(
        title = "Select a Timeline Clip",
        subtitle = "Typography (31-40) and Motion/Physics Simulation (41-50) operate directly on selected clips.",
      ) {
        Text("Tap a clip on the timeline to configure kinetic captions or physics simulations.", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
      }
      return@Column
    }

    val typ = clip.typography
    val phys = clip.physics

    var scriptDraft by remember(clip.id) {
      mutableStateOf(typ.cues.joinToString(" ") { it.text }.ifBlank { "${clip.label} Nerd Motion edit" })
    }
    var morphDraft by remember(clip.id) { mutableStateOf(typ.morphTargetText) }

    // Features 31..40: Typography & Subtitles
    ProSectionCard(
      title = "31-40. Kinetic Typography & Auto Subtitles",
      subtitle = "${typ.cues.size} cue(s) · Template: ${typ.template.label} · Lang: ${typ.translationLanguage}",
      trailing = {
        ProActionChip(
          label = if (typ.enabled) "Overlay: ON" else "Enable Text",
          active = typ.enabled,
          onClick = { suite.updateTypography { it.copy(enabled = !it.enabled) } },
          tag = "nm_type_enable_btn",
        )
      },
    ) {
      OutlinedTextField(
        value = scriptDraft,
        onValueChange = { scriptDraft = it },
        label = { Text("31. Subtitle Script / Speech Transcript") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("nm_subtitle_script_input"),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Generate Beat Cues",
          onClick = { suite.generateSubtitlesForSelectedClip(scriptDraft) },
          tag = "nm_generate_cues_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "32. Word Highlight",
          active = typ.wordHighlightEnabled,
          onClick = { suite.updateTypography { it.copy(enabled = true, wordHighlightEnabled = !it.wordHighlightEnabled) } },
          modifier = Modifier.weight(1f),
        )
      }
      Text("33 & 39. Kinetic Template & Subtitle Style Preset", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      ProChoiceStrip(KineticTypographyTemplate.entries, typ.template, { it.label }) { tpl ->
        suite.updateTypography { it.copy(enabled = true, template = tpl) }
      }
      ProChoiceStrip(SubtitlePresetStyle.entries, typ.stylePreset, { it.label }) { st ->
        suite.updateTypography { it.copy(enabled = true, stylePreset = st) }
      }
      ProSliderRow("34. Tracking", typ.trackingPx, 0f..14f, "${"%.1f".format(typ.trackingPx)} px") { v ->
        suite.updateTypography { it.copy(trackingPx = v) }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "Animate Tracking",
          active = typ.trackingAnimated,
          onClick = { suite.updateTypography { it.copy(trackingAnimated = !it.trackingAnimated) } },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "35. 3D Perspective",
          active = typ.perspective3dEnabled,
          onClick = { suite.updateTypography { it.copy(perspective3dEnabled = !it.perspective3dEnabled) } },
          modifier = Modifier.weight(1f),
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "36. Safe Collision Avoid",
          active = typ.collisionAvoidanceEnabled,
          onClick = { suite.updateTypography { it.copy(collisionAvoidanceEnabled = !it.collisionAvoidanceEnabled) } },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "38. Letter Physics",
          active = typ.letterPhysicsEnabled,
          onClick = { suite.updateTypography { it.copy(letterPhysicsEnabled = !it.letterPhysicsEnabled) } },
          modifier = Modifier.weight(1f),
        )
      }
      OutlinedTextField(
        value = morphDraft,
        onValueChange = {
          morphDraft = it
          suite.updateTypography { t -> t.copy(morphEnabled = it.isNotBlank(), morphTargetText = it) }
        },
        label = { Text("37. Dynamic Morph Target Phrase (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Text("40. AI Multi-Language Subtitle Translation", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("JA", "ES", "KO", "FR").forEach { lang ->
          ProActionChip(
            label = if (pro.isTranslatingSubtitles) "..." else "-> $lang",
            enabled = !pro.isTranslatingSubtitles,
            active = typ.translationLanguage == lang,
            onClick = { suite.translateSelectedClipSubtitles(lang) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Features 41..50: Bounded Physics & Motion Simulation Engine
    ProSectionCard(
      title = "41-50. Physics & Motion Simulation",
      subtitle = "Fixed 1/60s deterministic physics (${phys.preset.label}) rendered live in monitor",
    ) {
      ProChoiceStrip(PhysicsPreset.entries, phys.preset, { it.label }) { preset ->
        suite.applyPhysicsPreset(preset)
      }
      ProToggleRow("41 & 44. Rigid Body Bounce & Floor Collision", phys.rigidBodyEnabled, tag = "nm_rigid_toggle") { on ->
        suite.updatePhysics { it.copy(rigidBodyEnabled = on, collisionDetectionEnabled = on) }
      }
      ProToggleRow("44. Collision & Floor Boundary Detection", phys.collisionDetectionEnabled) { on ->
        suite.updatePhysics { it.copy(collisionDetectionEnabled = on) }
      }
      if (phys.rigidBodyEnabled || phys.collisionDetectionEnabled) {
        ProSliderRow("Bounce Restitution", phys.restitutionBounce, 0.1f..0.9f, "${(phys.restitutionBounce * 100).toInt()}%") { v ->
          suite.updatePhysics { it.copy(restitutionBounce = v) }
        }
      }
      ProToggleRow("42. Cloth Ribbon Wind Simulation", phys.clothSimEnabled) { on ->
        suite.updatePhysics { it.copy(clothSimEnabled = on) }
      }
      ProToggleRow("43. Hooke Spring & Damping", phys.springEnabled) { on ->
        suite.updatePhysics { it.copy(springEnabled = on) }
      }
      if (phys.springEnabled) {
        ProSliderRow("Spring Stiffness", phys.springStiffness, 40f..400f, "${phys.springStiffness.toInt()}") { v ->
          suite.updatePhysics { it.copy(springStiffness = v) }
        }
      }
      ProToggleRow("45. Bouncing Particle Collision (<=24)", phys.particleCollisionEnabled) { on ->
        suite.updatePhysics { it.copy(particleCollisionEnabled = on) }
      }
      ProToggleRow("46. Motion Path Curve Deform", phys.pathDeformEnabled) { on ->
        suite.updatePhysics { it.copy(pathDeformEnabled = on) }
      }
      if (phys.pathDeformEnabled) {
        ProSliderRow("Arc Bend", phys.pathBendAmount, -1f..1f, "${"%.2f".format(phys.pathBendAmount)}") { v ->
          suite.updatePhysics { it.copy(pathBendAmount = v) }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ProActionChip(
          label = "47. 4x4 Mesh Warp",
          active = phys.meshWarpEnabled,
          onClick = {
            suite.updatePhysics { cur ->
              val nextEnable = !cur.meshWarpEnabled
              val nextGrid = if (nextEnable && cur.meshWarpOffsetNorm.all { it == 0f }) {
                List(16) { idx -> if (idx in listOf(5, 6, 9, 10)) 0.18f else 0f }
              } else cur.meshWarpOffsetNorm
              cur.copy(meshWarpEnabled = nextEnable, meshWarpOffsetNorm = nextGrid)
            }
          },
          tag = "nm_mesh_warp_toggle_btn",
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "48. Liquid Morph",
          active = phys.liquidMorphEnabled,
          onClick = { suite.updatePhysics { it.copy(liquidMorphEnabled = !it.liquidMorphEnabled) } },
          modifier = Modifier.weight(1f),
        )
        ProActionChip(
          label = "49. Fracture",
          active = phys.fractureEnabled,
          onClick = { suite.updatePhysics { it.copy(fractureEnabled = !it.fractureEnabled) } },
          modifier = Modifier.weight(1f),
        )
      }
      if (phys.meshWarpEnabled) {
        val grid = if (phys.meshWarpOffsetNorm.size == 16) phys.meshWarpOffsetNorm else List(16) { 0f }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("4x4 Lattice Nodes (tap to deform)", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
          ProActionChip(
            label = "Reset Grid",
            onClick = { suite.updatePhysics { it.copy(meshWarpOffsetNorm = List(16) { 0f }) } },
            tag = "nm_mesh_warp_reset_btn",
          )
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          for (rowIdx in 0 until 4) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
              for (colIdx in 0 until 4) {
                val cellIdx = rowIdx * 4 + colIdx
                val curVal = grid[cellIdx]
                val nextVal = when {
                  curVal < 0.05f && curVal > -0.05f -> 0.18f
                  curVal >= 0.05f -> -0.18f
                  else -> 0f
                }
                ProActionChip(
                  label = "${"%+.2f".format(curVal)}",
                  active = kotlin.math.abs(curVal) > 0.02f,
                  onClick = {
                    suite.updatePhysics { cur ->
                      val mutable = (if (cur.meshWarpOffsetNorm.size == 16) cur.meshWarpOffsetNorm else List(16) { 0f }).toMutableList()
                      mutable[cellIdx] = nextVal
                      cur.copy(meshWarpEnabled = true, meshWarpOffsetNorm = mutable)
                    }
                  },
                  tag = "nm_mesh_node_$cellIdx",
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }
      }
      Text(
        text = "Physics active: rigid=${phys.rigidBodyEnabled}, spring=${phys.springEnabled}, cloth=${phys.clothSimEnabled}, warp=${phys.meshWarpEnabled}",
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
      )
    }
  }
}
