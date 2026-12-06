package com.example.vanta.ui.components.expansion

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Part 5 Creator Ecosystem & Item 55 VANTA Creator Identity:
 * Google Sign-In (CredentialManager), Creator Profile, Public Presets & Remix Attribution,
 * Version History, Star Reviews & Reports, Collections, Collaborations (conflict-safe), Challenges.
 */
@Composable
fun CommunityHubPanel(
  state: VantaStudioUiState,
  proCtrl: VantaProExtensionController,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val pro = state.pro
  val auth = pro.authState

  var handleInput by remember(pro.creatorProfile) {
    mutableStateOf(pro.creatorProfile?.handle ?: "vanta_creator")
  }
  var bioInput by remember(pro.creatorProfile) {
    mutableStateOf(pro.creatorProfile?.bio ?: "AMV & Phonk Editor")
  }
  var presetTitle by remember { mutableStateOf("Sakuga Flow Chain") }
  var reviewComment by remember { mutableStateOf("") }
  var reviewStars by remember { mutableIntStateOf(5) }
  var collabTitle by remember { mutableStateOf("${state.project.name} Collab") }
  var inviteUid by remember { mutableStateOf("") }
  var commentBody by remember { mutableStateOf("") }

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 55 & 29. Auth + Creator Identity
    ProSectionCard(
      title = "55 & 29. VANTA Creator Identity",
      subtitle = if (auth.isSignedIn) "Signed in as ${auth.displayName ?: auth.uid}" else "Offline mode active. Sign in with Google to publish, remix & collaborate.",
      trailing = {
        if (auth.isSignedIn) {
          ProActionChip(label = "Sign Out", onClick = { proCtrl.signOut() })
        } else {
          ProActionChip(
            label = if (auth.isSigningIn) "Signing in..." else "Google Sign-In",
            active = true,
            enabled = !auth.isSigningIn,
            onClick = {
              val act = (context as? Activity) ?: context
              proCtrl.signInWithGoogle(act)
            },
            tag = "pro_google_signin_btn",
          )
        }
      },
    ) {
      if (auth.isSignedIn) {
        OutlinedTextField(
          value = handleInput,
          onValueChange = { handleInput = it },
          singleLine = true,
          label = { Text("Creator Handle", style = MaterialTheme.typography.labelSmall) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = bioInput,
          onValueChange = { bioInput = it },
          singleLine = true,
          label = { Text("Bio & Specialties", style = MaterialTheme.typography.labelSmall) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          ProActionChip(
            label = "Save Identity",
            active = true,
            onClick = {
              proCtrl.saveCreatorProfile(handleInput, auth.displayName ?: handleInput, bioInput, listOf("AMV", "Velocity", "Phonk"))
            },
          )
          pro.creatorProfile?.let { cp ->
            Text("Presets: ${cp.totalPresetsPublished} · Remixes: ${cp.totalRemixesReceived}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
          }
        }
      }
    }

    // 30, 33, 36. Publish, Remix, Versioning, Reviews
    ProSectionCard(
      title = "30, 33 & 36. Community Presets, Remix & Reviews",
      subtitle = "${pro.communityPresets.size} published presets in Cloud Feed",
    ) {
      if (auth.isSignedIn && state.primarySelectedClip != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = presetTitle,
            onValueChange = { presetTitle = it },
            singleLine = true,
            label = { Text("Publish Selected Clip FX", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "Publish",
            active = true,
            onClick = { proCtrl.publishSelectedChainToCommunity(presetTitle, "Shared via VANTA Studio", "Anime FX") },
          )
        }
      }
      pro.communityPresets.take(6).forEach { doc ->
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.StudioCanvas)
            .border(0.5.dp, VantaColors.HairlineBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${doc.title} · v${doc.versionNumber}", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text("★ ${"%.1f".format(doc.ratingAvg)} (${doc.ratingCount})", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
          }
          val attribution = doc.remixedFromAuthor?.let { " · Remixed from @$it" }.orEmpty()
          Text("@${doc.authorHandle} · ${doc.remixCount} remixes$attribution", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ProActionChip(label = "Apply", active = true, onClick = { proCtrl.applyCommunityPreset(doc) })
            ProActionChip(
              label = "Remix",
              enabled = auth.isSignedIn && state.primarySelectedClip != null,
              onClick = { proCtrl.publishSelectedChainToCommunity("${doc.title} Remix", "Remixed", doc.category, remixFrom = doc) },
            )
            ProActionChip(label = "Info", onClick = { proCtrl.loadPresetDetails(doc.documentId) })
            ProActionChip(
              label = "Report",
              enabled = auth.isSignedIn,
              onClick = { proCtrl.reportCommunityContent("preset", doc.documentId, "User moderation report") },
            )
          }
        }
      }
      pro.selectedCommunityPresetId?.let { pid ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = reviewComment,
            onValueChange = { reviewComment = it },
            singleLine = true,
            label = { Text("Write $reviewStars★ Review", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "Post",
            enabled = auth.isSignedIn,
            active = true,
            onClick = {
              proCtrl.submitPresetReview(pid, reviewStars, reviewComment.ifBlank { "Clean preset!" })
              reviewComment = ""
            },
          )
        }
        Text("Versions: ${pro.selectedPresetVersions.size} · Reviews: ${pro.selectedPresetReviews.size}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      }
    }

    // 31, 32, 35. Collections, Collaboration & Challenges
    ProSectionCard(
      title = "31, 32 & 35. Collections, Collaboration & Challenges",
      subtitle = "${pro.collaborations.size} active collab(s) · ${pro.challenges.size} challenge(s)",
    ) {
      if (auth.isSignedIn) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = collabTitle,
            onValueChange = { collabTitle = it },
            singleLine = true,
            label = { Text("Collab Session Title", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(label = "Start", active = true, onClick = { proCtrl.createCollaborationFromProject(collabTitle) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ProActionChip(label = "Sync Commit", enabled = pro.collaborations.isNotEmpty() || pro.activeCollabId != null, onClick = { proCtrl.commitCurrentProjectToCollaboration() }, modifier = Modifier.weight(1f))
          ProActionChip(label = "New Collection", onClick = { proCtrl.createCollection("Anime Favorites", "Curated stack") }, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = inviteUid,
            onValueChange = { inviteUid = it },
            singleLine = true,
            label = { Text("Invite UID", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(label = "Invite", enabled = inviteUid.isNotBlank(), onClick = { proCtrl.inviteCollaborator(inviteUid, "EDITOR") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = commentBody,
            onValueChange = { commentBody = it },
            singleLine = true,
            label = { Text("Comment @ Playhead", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(label = "Comment", enabled = commentBody.isNotBlank(), onClick = {
            proCtrl.addCollaborationComment(commentBody)
            commentBody = ""
          })
        }
      }
      pro.challenges.take(3).forEach { ch ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(VantaColors.StudioCanvas)
            .padding(8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(ch.title, style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text("${ch.theme} · ${ch.bpmTarget} BPM · ${ch.entriesCount} entries", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          }
          ProActionChip(label = "Submit", enabled = auth.isSignedIn, onClick = { proCtrl.submitChallengeEntry(ch.documentId) })
        }
      }
    }
  }
}
