package com.example.vanta.ui.components.expansion

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.time.Timebase
import com.example.vanta.ui.viewmodel.VantaProExtensionController
import com.example.vanta.ui.viewmodel.VantaStudioUiState

/**
 * Part 5 Creator Ecosystem & Item 55 VANTA Creator Identity:
 * Google Sign-In (CredentialManager), Creator Profile & Analytics (29, 34, 55),
 * Public Presets & Remix Attribution (30), Version History (33), Star Reviews & Reports (36),
 * Collections (31), Conflict-Safe Collaboration + Timestamp Comments (32), Challenges (35).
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
  var versionChangelog by remember { mutableStateOf("Refined shake & color curve") }
  var reviewComment by remember { mutableStateOf("") }
  var reviewStars by remember { mutableIntStateOf(5) }
  var collectionName by remember { mutableStateOf("Anime Favorites") }
  var collabTitle by remember { mutableStateOf("${state.project.name} Collab") }
  var inviteUid by remember { mutableStateOf("") }
  var inviteRole by remember { mutableStateOf("EDITOR") }
  var commentBody by remember { mutableStateOf("") }
  var challengeTitle by remember { mutableStateOf("Sakuga Impact Cup") }
  var challengeTheme by remember { mutableStateOf("140 BPM Speed Ramp") }
  var reportTargetId by remember { mutableStateOf<String?>(null) }
  var reportReason by remember { mutableStateOf("") }

  val myUid = auth.uid
  val myPublished = if (myUid != null) pro.communityPresets.filter { it.authorUid == myUid } else emptyList()
  val myRemixesTotal = myPublished.sumOf { it.remixCount } + (pro.creatorProfile?.totalRemixesReceived ?: 0)
  val myAvgRating = myPublished.filter { it.ratingCount > 0 }.map { it.ratingAvg }.takeIf { it.isNotEmpty() }?.average() ?: 0.0

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // 55, 29 & 34. Auth + Creator Identity + Live Analytics
    ProSectionCard(
      title = "55, 29 & 34. Creator Identity & Analytics",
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
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.StudioCanvas)
            .padding(8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Published: ${myPublished.size}", style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          Text("Remixes: $myRemixesTotal", style = VantaMonoSmallStyle, color = VantaColors.SilverPrimary)
          Text("Avg ★ ${"%.1f".format(myAvgRating)}", style = VantaMonoSmallStyle, color = VantaColors.MarkerAmber)
        }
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
        ProActionChip(
          label = "Save Creator Identity",
          active = true,
          onClick = {
            proCtrl.saveCreatorProfile(handleInput, auth.displayName ?: handleInput, bioInput, listOf("AMV", "Velocity", "Phonk"))
          },
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    // 30, 33, 36. Publish, Remix Attribution, Version History & Reviews
    ProSectionCard(
      title = "30, 33 & 36. Presets, Versioning & Reviews",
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
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ProActionChip(label = "Apply", active = true, onClick = { proCtrl.applyCommunityPreset(doc) })
            ProActionChip(
              label = "Remix",
              enabled = auth.isSignedIn && state.primarySelectedClip != null,
              onClick = { proCtrl.publishSelectedChainToCommunity("${doc.title} Remix", "Remixed", doc.category, remixFrom = doc) },
            )
            ProActionChip(label = "Versions/Reviews", onClick = { proCtrl.loadPresetDetails(doc.documentId) })
            if (pro.publicCollections.isNotEmpty() && auth.isSignedIn) {
              ProActionChip(
                label = "+ Collect",
                onClick = { proCtrl.addPresetToCollection(pro.publicCollections.first().documentId, doc.documentId) },
              )
            }
            ProActionChip(
              label = "Report",
              enabled = auth.isSignedIn,
              onClick = { reportTargetId = doc.documentId },
            )
          }
        }
      }

      pro.selectedCommunityPresetId?.let { pid ->
        val selectedDoc = pro.communityPresets.firstOrNull { it.documentId == pid }
        if (pro.selectedPresetVersions.isNotEmpty()) {
          Text("Version History (tap to apply)", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverSecondary)
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            pro.selectedPresetVersions.forEach { ver ->
              ProActionChip(
                label = "v${ver.versionNumber}: ${ver.changelog}",
                onClick = { proCtrl.applyPresetVersion(ver) },
              )
            }
          }
        }
        if (auth.isSignedIn && selectedDoc?.authorUid == myUid && state.primarySelectedClip != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
              value = versionChangelog,
              onValueChange = { versionChangelog = it },
              singleLine = true,
              label = { Text("Publish v${(selectedDoc?.versionNumber ?: 1) + 1} Changelog", style = MaterialTheme.typography.labelSmall) },
              colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = VantaColors.AccentBlue,
                unfocusedBorderColor = VantaColors.HairlineBorder,
                focusedTextColor = VantaColors.SilverPrimary,
                unfocusedTextColor = VantaColors.SilverPrimary,
              ),
              modifier = Modifier.weight(1f),
            )
            ProActionChip(label = "Push v+1", active = true, onClick = { proCtrl.publishNewPresetVersion(pid, versionChangelog) })
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          (1..5).forEach { stars ->
            ProActionChip(
              label = "${stars}★",
              active = reviewStars == stars,
              onClick = { reviewStars = stars },
              modifier = Modifier.weight(1f),
            )
          }
        }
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
        pro.selectedPresetReviews.take(4).forEach { rev ->
          Text(
            text = "@${rev.reviewerHandle} (${rev.rating}★): ${rev.comment}",
            style = MaterialTheme.typography.labelSmall,
            color = VantaColors.SilverMuted,
          )
        }
      }
    }

    // 31. Creator Collections
    ProSectionCard(
      title = "31. Creator Collections (${pro.publicCollections.size})",
      subtitle = "Organize curated preset stacks & shared kits",
    ) {
      if (auth.isSignedIn) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = collectionName,
            onValueChange = { collectionName = it },
            singleLine = true,
            label = { Text("Collection Name", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(label = "+ Create", active = true, onClick = { proCtrl.createCollection(collectionName, "Curated stack") })
        }
      }
      pro.publicCollections.take(4).forEach { col ->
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
            Text(col.name, style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Text("by @${col.ownerHandle} · ${col.presetIds.size} presets", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          }
        }
      }
    }

    // 32 & 35. Collaboration (Sessions, Roles, Comments) & Challenges
    ProSectionCard(
      title = "32 & 35. Collaboration & Challenges",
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
        if (pro.collaborations.isNotEmpty()) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            pro.collaborations.forEach { doc ->
              ProActionChip(
                label = "${doc.title} (v${doc.version})",
                active = doc.documentId == pro.activeCollabId,
                onClick = { proCtrl.selectCollaborationSession(doc) },
              )
            }
          }
        }
        ProActionChip(
          label = "Sync Commit (v${pro.activeCollabExpectedVersion})",
          active = true,
          enabled = pro.collaborations.isNotEmpty() || pro.activeCollabId != null,
          onClick = { proCtrl.commitCurrentProjectToCollaboration() },
          modifier = Modifier.fillMaxWidth(),
        )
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
          ProActionChip(
            label = inviteRole,
            onClick = { inviteRole = if (inviteRole == "EDITOR") "VIEWER" else "EDITOR" },
          )
          ProActionChip(label = "Invite", enabled = inviteUid.isNotBlank(), onClick = { proCtrl.inviteCollaborator(inviteUid, inviteRole) })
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
        pro.collabComments.take(5).forEach { cm ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(6.dp))
              .background(VantaColors.StudioCanvas)
              .clickable { proCtrl.jumpPlayheadToTick(cm.timelineTick) }
              .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("@${cm.authorHandle}: ${cm.body}", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverPrimary, modifier = Modifier.weight(1f))
            Text(Timebase.formatCompactDuration(cm.timelineTick), style = VantaMonoSmallStyle, color = VantaColors.AccentBlue)
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = challengeTitle,
            onValueChange = { challengeTitle = it },
            singleLine = true,
            label = { Text("Launch Community Challenge", style = MaterialTheme.typography.labelSmall) },
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = VantaColors.AccentBlue,
              unfocusedBorderColor = VantaColors.HairlineBorder,
              focusedTextColor = VantaColors.SilverPrimary,
              unfocusedTextColor = VantaColors.SilverPrimary,
            ),
            modifier = Modifier.weight(1f),
          )
          ProActionChip(
            label = "Launch",
            active = true,
            onClick = { proCtrl.createChallenge(challengeTitle, challengeTheme, state.project.activeSequence.beatGrid.estimatedBpm) },
          )
        }
      }
      pro.challenges.take(4).forEach { ch ->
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

  reportTargetId?.let { targetDocId ->
    AlertDialog(
      onDismissRequest = { reportTargetId = null },
      containerColor = VantaColors.PanelHeader,
      title = { Text("Report Content", style = MaterialTheme.typography.titleMedium, color = VantaColors.SilverPrimary) },
      text = {
        OutlinedTextField(
          value = reportReason,
          onValueChange = { reportReason = it },
          label = { Text("Reason (min 3 chars)", style = MaterialTheme.typography.labelSmall) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VantaColors.AccentBlue,
            unfocusedBorderColor = VantaColors.HairlineBorder,
            focusedTextColor = VantaColors.SilverPrimary,
            unfocusedTextColor = VantaColors.SilverPrimary,
          ),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(onClick = {
          if (reportReason.trim().length >= 3) {
            proCtrl.reportCommunityContent("preset", targetDocId, reportReason.trim())
            reportReason = ""
            reportTargetId = null
          }
        }) {
          Text("Submit Report", color = VantaColors.WarningRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { reportTargetId = null }) {
          Text("Cancel", color = VantaColors.SilverSecondary)
        }
      },
    )
  }
}
