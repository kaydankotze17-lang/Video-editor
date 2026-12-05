package com.example.vanta.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.CompositorNodeType
import com.example.vanta.core.model.NodeCategory
import com.example.vanta.core.model.NodeGraphPreset

@Composable
fun NodeCatalogDialog(
  onDismiss: () -> Unit,
  onSelectType: (CompositorNodeType) -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var selectedCat by remember { mutableStateOf<NodeCategory?>(null) }

  val filtered = remember(query, selectedCat) {
    CompositorNodeType.entries.filter { type ->
      val catMatch = selectedCat == null || type.nodeCategory == selectedCat
      val qMatch = query.isBlank() ||
        type.label.contains(query, ignoreCase = true) ||
        type.nodeCategory.label.contains(query, ignoreCase = true)
      catMatch && qMatch && type != CompositorNodeType.GROUP_CONTAINER
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text(
        "ADD NODE (${filtered.size})",
        style = MaterialTheme.typography.titleMedium,
        color = VantaColors.SilverPrimary,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Search motion, anim, FX, audio...", style = MaterialTheme.typography.bodySmall) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(14.dp)) },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.ActiveBorder,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedContainerColor = VantaColors.StudioCanvas,
            unfocusedContainerColor = VantaColors.StudioCanvas,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("node_catalog_search"),
        )

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          StudioChoiceChip("All", selectedCat == null) { selectedCat = null }
          NodeCategory.entries.forEach { cat ->
            StudioChoiceChip(cat.label, selectedCat == cat) { selectedCat = cat }
          }
        }

        Column(
          modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          filtered.forEach { type ->
            val catColor = when (type.nodeCategory) {
              NodeCategory.MOTION -> VantaColors.NodeMotion
              NodeCategory.ANIMATION -> VantaColors.NodeAnimation
              NodeCategory.VISUAL_FX -> VantaColors.NodeFx
              NodeCategory.COMPOSITING -> VantaColors.NodeComposite
              NodeCategory.PROCEDURAL -> VantaColors.NodeProcedural
              NodeCategory.ROUTING -> VantaColors.NodeRouting
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
                .clickable {
                  onSelectType(type)
                  onDismiss()
                }
                .padding(horizontal = 8.dp, vertical = 7.dp)
                .testTag("add_node_item_${type.name.lowercase()}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier = Modifier
                  .width(3.dp)
                  .height(24.dp)
                  .background(catColor, RoundedCornerShape(1.dp)),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
                Text(
                  text = "${type.nodeCategory.label.uppercase()} · ${type.inputSockets().size} IN / ${type.outputSockets().size} OUT",
                  style = VantaMonoSmallStyle,
                  color = catColor,
                )
              }
              Icon(Icons.Default.Add, contentDescription = "Add", tint = VantaColors.AccentBlue, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun NodePresetsDialog(
  presets: List<NodeGraphPreset>,
  activePresetName: String?,
  onDismiss: () -> Unit,
  onApplyPreset: (NodeGraphPreset) -> Unit,
  onSaveCurrentPreset: (String, String) -> Unit,
  onRenamePreset: (String, String) -> Unit,
  onDeletePreset: (String) -> Unit,
  onExportCurrentJson: () -> Unit,
  onImportPresetJson: (String) -> Unit,
) {
  var saveName by remember { mutableStateOf("") }
  var importJsonText by remember { mutableStateOf("") }
  var showImportBox by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<NodeGraphPreset?>(null) }
  var renameText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("NODE MOTION PRESETS & RIGS", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary)
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedTextField(
            value = saveName,
            onValueChange = { saveName = it },
            placeholder = { Text("Save current rig name...", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.ActiveBorder,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedContainerColor = VantaColors.StudioCanvas,
              unfocusedContainerColor = VantaColors.StudioCanvas,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f).height(46.dp),
          )
          StudioChoiceChip("Save", false) {
            onSaveCurrentPreset(saveName, "Custom Node Motion Rig")
            saveName = ""
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          StudioChoiceChip("Export JSON", false) { onExportCurrentJson() }
          StudioChoiceChip(if (showImportBox) "Hide Import" else "Import JSON", showImportBox) {
            showImportBox = !showImportBox
          }
        }

        if (showImportBox) {
          OutlinedTextField(
            value = importJsonText,
            onValueChange = { importJsonText = it },
            placeholder = { Text("Paste node preset JSON...", style = MaterialTheme.typography.bodySmall) },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
          StudioChoiceChip("Load JSON Rig", false) {
            onImportPresetJson(importJsonText)
            importJsonText = ""
            showImportBox = false
            onDismiss()
          }
        }

        Column(
          modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          presets.forEach { preset ->
            val isActive = preset.name == activePresetName
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(if (isActive) VantaColors.ControlSurfaceHover else VantaColors.StudioCanvas)
                .border(
                  1.dp,
                  if (isActive) VantaColors.SilverPrimary else VantaColors.HairlineBorder,
                  RoundedCornerShape(8.dp),
                )
                .clickable {
                  onApplyPreset(preset)
                  onDismiss()
                }
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("node_preset_${preset.id}"),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(preset.name, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
                Text(
                  text = "${preset.category} · ${preset.description}",
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              if (!preset.isBuiltIn) {
                IconButton(onClick = {
                  renameTarget = preset
                  renameText = preset.name
                }, modifier = Modifier.size(26.dp)) {
                  Icon(Icons.Default.Edit, contentDescription = "Rename Preset", tint = VantaColors.SilverSecondary, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = { onDeletePreset(preset.id) }, modifier = Modifier.size(26.dp)) {
                  Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Preset", tint = VantaColors.SilverMuted, modifier = Modifier.size(14.dp))
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Done", color = VantaColors.SilverSecondary)
      }
    },
  )

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = VantaColors.PanelHeader,
      title = { Text("Rename Preset", color = VantaColors.SilverPrimary) },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
        )
      },
      confirmButton = {
        TextButton(onClick = {
          onRenamePreset(target.id, renameText)
          renameTarget = null
        }) {
          Text("Save", color = VantaColors.SilverPrimary)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) {
          Text("Cancel", color = VantaColors.SilverMuted)
        }
      },
    )
  }
}

@Composable
fun RenameOrGroupDialog(
  title: String,
  initialValue: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var value by remember(initialValue) { mutableStateOf(initialValue) }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = { Text(title, style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = VantaColors.ActiveBorder,
          unfocusedBorderColor = VantaColors.HairlineBorder,
          focusedContainerColor = VantaColors.StudioCanvas,
          unfocusedContainerColor = VantaColors.StudioCanvas,
          focusedTextColor = VantaColors.SilverPrimary,
          unfocusedTextColor = VantaColors.SilverPrimary,
        ),
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(value) }) {
        Text("Apply", color = VantaColors.SilverPrimary)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = VantaColors.SilverMuted)
      }
    },
  )
}
