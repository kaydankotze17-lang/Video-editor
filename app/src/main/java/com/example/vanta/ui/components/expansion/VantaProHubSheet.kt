package com.example.vanta.ui.components.expansion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VantaColors
import com.example.vanta.ui.components.LogoColorVariant
import com.example.vanta.ui.components.LogoSurfaceTone
import com.example.vanta.ui.components.NerdMotionLogoLockup
import com.example.vanta.ui.viewmodel.CollabConflictBanner
import com.example.vanta.ui.viewmodel.ProHubTab
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VantaProHubSheet(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  onPickReferenceVideo: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = VantaColors.AppBackground,
    contentColor = VantaColors.SilverPrimary,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.84f)
        .testTag("vanta_pro_hub_sheet"),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        NerdMotionLogoLockup(
          markSize = 24.dp,
          wordmarkFontSize = 14.sp,
          subtitle = "PRO STUDIO",
          surfaceTone = LogoSurfaceTone.DARK,
          variant = LogoColorVariant.ACCENT,
        )
        IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp).testTag("pro_hub_close")) {
          Icon(Icons.Default.Close, contentDescription = "Close Pro Hub", tint = VantaColors.SilverSecondary)
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        ProHubTab.entries.forEach { tab ->
          ProActionChip(
            label = tab.label,
            active = state.pro.activeProTab == tab,
            onClick = { proCtrl.selectProTab(tab) },
            tag = "pro_tab_${tab.name.lowercase()}",
          )
        }
      }

      HorizontalDivider(thickness = 0.5.dp, color = VantaColors.HairlineBorder)

      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when (state.pro.activeProTab) {
          ProHubTab.BEAT_EDIT -> BeatFreezeReverseSearchPanel(
            state = state,
            proCtrl = proCtrl,
            onPickReferenceVideo = onPickReferenceVideo,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.WORKFLOW_SUITE -> NerdMotionWorkflowPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.COMP_ANIME -> NerdMotionCompAnimePanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.TYPE_PHYSICS -> NerdMotionTypePhysicsPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.COLOR_SCOPES -> NerdMotionScopesGradePanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.CREATIVE_FX -> CreativeStudiosPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.AI_INTEL -> AiVisionStudioPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.AUDIO_PRO -> AudioProPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.CREATOR_LAB -> NerdMotionCreatorLabPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.WORKFLOW_PRO -> WorkflowExclusivesPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
          ProHubTab.COMMUNITY -> CommunityHubPanel(
            state = state,
            proCtrl = proCtrl,
            modifier = Modifier.fillMaxSize(),
          )
        }
      }
    }
  }
}

@Composable
fun CollabConflictResolutionDialog(
  conflict: CollabConflictBanner,
  onKeepServer: () -> Unit,
  onForcePushMine: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onKeepServer,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text("Collaboration Version Conflict", style = MaterialTheme.typography.titleMedium, color = VantaColors.MarkerAmber)
    },
    text = {
      Text(
        "Server is at v${conflict.serverVersion} (updated by ${conflict.serverEditor}). Choose how to resolve without silent overwrite:",
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.SilverPrimary,
      )
    },
    confirmButton = {
      TextButton(onClick = onForcePushMine) {
        Text("Force Push Mine", color = VantaColors.WarningRed)
      }
    },
    dismissButton = {
      TextButton(onClick = onKeepServer) {
        Text("Load Server v${conflict.serverVersion}", color = VantaColors.AccentBlue)
      }
    },
  )
}
