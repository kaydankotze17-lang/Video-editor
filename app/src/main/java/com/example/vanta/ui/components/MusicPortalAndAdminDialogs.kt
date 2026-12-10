package com.example.vanta.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.DEFAULT_EXTERNAL_PLATFORM_NOTICE
import com.example.vanta.core.model.MusicDiscoverySection
import com.example.vanta.core.model.MusicEnergy
import com.example.vanta.core.model.MusicGenre
import com.example.vanta.core.model.MusicMood
import com.example.vanta.core.model.MusicSubmissionStatus
import com.example.vanta.core.model.MusicTrackView
import com.example.vanta.core.model.NERD_MOTION_COPYRIGHT_EMAIL
import com.example.vanta.data.audio.VantaAudioLibrary
import com.example.vanta.data.firebase.CopyrightComplaintDoc
import com.example.vanta.data.firebase.MusicArtistProfileDoc
import com.example.vanta.data.firebase.MusicAuditLogDoc
import com.example.vanta.data.firebase.MusicNotificationDoc
import com.example.vanta.data.firebase.MusicSubmissionDoc
import com.example.vanta.ui.viewmodel.VantaStudioUiState

@Composable
fun TrackLicenceReviewDialog(
  track: MusicTrackView,
  onConfirmAddToTimeline: () -> Unit,
  onReportCopyright: () -> Unit,
  onDismiss: () -> Unit,
) {
  val previewLic = remember(track) { track.toProjectLicense("music_${track.trackId}") }
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "Track Licence & Export Terms",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "${track.title} — ${track.artistName}",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.CyanAccent,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 380.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LicenceFactRow("Personal / Non-Commercial", if (track.personalNonCommercialAllowed) "Allowed" else "Not permitted")
        LicenceFactRow("Commercial Edits", if (track.commercialAllowed) "Allowed" else "Restricted")
        LicenceFactRow("Nerd Motion Export", if (track.nerdMotionExportAllowed) "Permitted" else "Blocked")
        LicenceFactRow("Attribution", if (track.attributionRequired) "Required" else "Optional")

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text("Credit / Attribution", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
          Text(previewLic.attributionText, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.MarkerAmber.copy(alpha = 0.12f))
            .border(1.dp, VantaColors.MarkerAmber.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text("External Platform Notice", style = MaterialTheme.typography.labelMedium, color = VantaColors.MarkerAmber)
          Text(previewLic.externalPlatformNotes, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary)
        }

        Text(
          text = previewLic.copyrightOwnershipStatement,
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverMuted,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirmAddToTimeline,
        enabled = track.nerdMotionExportAllowed && track.status == MusicSubmissionStatus.APPROVED,
        colors = ButtonDefaults.buttonColors(
          containerColor = VantaColors.CyanAccent,
          contentColor = VantaColors.OnCyanAccent,
        ),
        modifier = Modifier.testTag("licence_confirm_add_button"),
      ) {
        Text("Add to Timeline", fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = onReportCopyright) {
          Text("Copyright Inquiry", color = VantaColors.WarningRed)
        }
        TextButton(onClick = onDismiss) {
          Text("Cancel", color = VantaColors.SilverSecondary)
        }
      }
    },
  )
}

@Composable
private fun LicenceFactRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    Text(value, style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
  }
}

@Composable
fun ArtistProfileSheetDialog(
  artistUid: String,
  artistName: String,
  profile: MusicArtistProfileDoc?,
  artistTracks: List<MusicTrackView>,
  onPreviewTrack: (MusicTrackView) -> Unit,
  onSelectTrackForTimeline: (MusicTrackView) -> Unit,
  onDismiss: () -> Unit,
) {
  val uriHandler = LocalUriHandler.current
  val displayName = profile?.artistName?.takeIf { it.isNotBlank() } ?: artistName
  val totalUsage = artistTracks.sumOf { it.usageCount }
  val genreList = (profile?.genres.orEmpty() + artistTracks.map { it.genre.label })
    .filter { it.isNotBlank() }
    .distinct()

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!profile?.avatarUrl.isNullOrBlank()) {
          AsyncImage(
            model = profile?.avatarUrl,
            contentDescription = "$displayName avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .border(1.dp, VantaColors.HairlineBorder, CircleShape),
          )
        } else {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(VantaColors.ControlSurface)
              .border(1.dp, VantaColors.HairlineBorder, CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(Icons.Default.Person, contentDescription = null, tint = VantaColors.CyanAccent)
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = displayName,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (profile?.verified == true) {
              Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = "Verified Artist",
                tint = VantaColors.CyanAccent,
                modifier = Modifier.size(16.dp),
              )
            }
          }
          Text(
            text = buildString {
              append("${artistTracks.size} published track(s)")
              if (totalUsage > 0L) append(" · $totalUsage project uses")
            },
            style = VantaMonoSmallStyle,
            color = VantaColors.SilverMuted,
          )
        }
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!profile?.bio.isNullOrBlank()) {
          Text(profile!!.bio, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
        } else {
          Text(
            text = "Independent creator on Nerd Motion. Attribution and rights remain solely with $displayName.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
        }

        if (genreList.isNotEmpty()) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            genreList.forEach { g ->
              Text(
                text = g,
                style = MaterialTheme.typography.labelSmall,
                color = VantaColors.CyanAccent,
                modifier = Modifier
                  .clip(RoundedCornerShape(8.dp))
                  .background(VantaColors.CyanAccent.copy(alpha = 0.12f))
                  .padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
        }

        if (!profile?.socialLinks.isNullOrEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Links", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            profile!!.socialLinks.forEach { link ->
              Text(
                text = link,
                style = MaterialTheme.typography.bodySmall,
                color = VantaColors.AccentBlue,
                modifier = Modifier.clickable {
                  if (link.startsWith("https://", ignoreCase = true) || link.startsWith("http://", ignoreCase = true)) {
                    runCatching { uriHandler.openUri(link) }
                  }
                },
              )
            }
          }
        }

        HorizontalDivider(color = VantaColors.HairlineBorder, thickness = 0.5.dp)
        Text("Published Tracks", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
        if (artistTracks.isEmpty()) {
          Text(
            text = "No approved tracks published under this profile yet.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.SilverMuted,
          )
        } else {
          artistTracks.forEach { tr ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              IconButton(
                onClick = { onPreviewTrack(tr) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Preview ${tr.title}", tint = VantaColors.CyanAccent)
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(tr.title, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                  text = buildString {
                    append(tr.genre.label)
                    tr.bpm?.let { append(" · $it BPM") }
                    if (tr.attributionRequired) append(" · Credit Req.")
                  },
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                )
              }
              StudioChoiceChip("Use", false) { onSelectTrackForTimeline(tr) }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.CyanAccent)
      }
    },
  )
}

@Composable
fun CopyrightComplaintDialog(
  track: MusicTrackView,
  isSignedIn: Boolean,
  defaultEmail: String,
  defaultName: String,
  onSubmitComplaint: (claimantName: String, claimantEmail: String, reason: String, evidence: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  var claimantName by remember { mutableStateOf(defaultName) }
  var claimantEmail by remember { mutableStateOf(defaultEmail) }
  var reason by remember { mutableStateOf("") }
  var evidence by remember { mutableStateOf("") }
  var copiedNotice by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = VantaColors.PanelHeader,
    title = {
      Text(
        text = "Copyright & Takedown Notice",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = VantaColors.SilverPrimary,
      )
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Track: \"${track.title}\" by ${track.artistName}",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverPrimary,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Direct Copyright & Support Email", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
            Text(NERD_MOTION_COPYRIGHT_EMAIL, style = MaterialTheme.typography.bodyMedium, color = VantaColors.CyanAccent)
          }
          IconButton(
            onClick = {
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
              cm?.setPrimaryClip(ClipData.newPlainText("Nerd Motion Copyright Email", NERD_MOTION_COPYRIGHT_EMAIL))
              copiedNotice = true
            },
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy $NERD_MOTION_COPYRIGHT_EMAIL", tint = VantaColors.SilverPrimary)
          }
        }
        if (copiedNotice) {
          Text("Copied $NERD_MOTION_COPYRIGHT_EMAIL to clipboard.", style = VantaMonoSmallStyle, color = VantaColors.SavedGreen)
        }

        if (!isSignedIn) {
          Text(
            text = "Please sign in with Google in the Artist Portal to file an in-app complaint, or email $NERD_MOTION_COPYRIGHT_EMAIL directly.",
            style = MaterialTheme.typography.bodySmall,
            color = VantaColors.MarkerAmber,
          )
        } else {
          OutlinedTextField(
            value = claimantName,
            onValueChange = { claimantName = it },
            label = { Text("Rights Holder / Claimant Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = claimantEmail,
            onValueChange = { claimantEmail = it },
            label = { Text("Contact Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = reason,
            onValueChange = { reason = it },
            label = { Text("Copyright Concern / Basis (min 5 chars)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = evidence,
            onValueChange = { evidence = it },
            label = { Text("Reference / Registration or Original Release URL") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    },
    confirmButton = {
      if (isSignedIn) {
        Button(
          onClick = { onSubmitComplaint(claimantName, claimantEmail, reason, evidence) },
          enabled = reason.trim().length >= 5 && claimantName.trim().isNotEmpty(),
          colors = ButtonDefaults.buttonColors(containerColor = VantaColors.WarningRed),
          modifier = Modifier.testTag("submit_copyright_complaint_button"),
        ) {
          Text("Send Notice", color = VantaColors.SilverPrimary)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = VantaColors.SilverSecondary)
      }
    },
  )
}

@Composable
fun ArtistPortalContent(
  state: VantaStudioUiState,
  onSignIn: () -> Unit,
  onSignOut: () -> Unit,
  onLaunchAudioSubmissionPicker: () -> Unit,
  onLaunchCoverSubmissionPicker: () -> Unit,
  onClearPickedMedia: () -> Unit,
  onSaveProfile: (name: String, bio: String, avatarUrl: String?, socialLinks: List<String>, genres: List<String>) -> Unit,
  onSubmitTrack: (
    artistName: String,
    producerName: String,
    title: String,
    audioSourceUri: String,
    audioFileName: String,
    audioFileSizeBytes: Long,
    coverArtUri: String?,
    genre: MusicGenre,
    subgenre: String,
    tags: List<String>,
    mood: MusicMood,
    energy: MusicEnergy,
    bpm: Int?,
    durationMs: Long,
    description: String,
    contactInfo: String,
    personalAllowed: Boolean,
    commercialAllowed: Boolean,
    exportAllowed: Boolean,
    externalNotes: String,
    attributionRequired: Boolean,
    attributionText: String,
    ownsRights: Boolean,
    existingSubmissionId: String?,
  ) -> Unit,
  onMarkNotificationRead: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val auth = state.pro.authState
  if (!auth.isSignedIn || auth.uid == null) {
    Column(
      modifier = modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(VantaColors.StudioCanvas)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(14.dp))
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Independent Artist & Producer Portal",
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = VantaColors.SilverPrimary,
        )
        Text(
          text = "Submit original music across any genre for Nerd Motion editors. You keep full copyright ownership of your work and choose exact personal, commercial, and attribution permissions.",
          style = MaterialTheme.typography.bodySmall,
          color = VantaColors.SilverSecondary,
        )
        Button(
          onClick = onSignIn,
          colors = ButtonDefaults.buttonColors(
            containerColor = VantaColors.CyanAccent,
            contentColor = VantaColors.OnCyanAccent,
          ),
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("artist_portal_signin_button"),
        ) {
          Text(if (auth.isSigningIn) "Signing in…" else "Sign In with Google", fontWeight = FontWeight.Bold)
        }
      }
      FutureArtistRoadmapCard()
    }
    return
  }

  val myProfile = remember(state.artistProfiles, auth.uid) {
    state.artistProfiles.firstOrNull { it.uid == auth.uid }
  }
  var portalSection by remember { mutableIntStateOf(0) } // 0=Submit, 1=Submissions, 2=Profile, 3=Roadmap
  var editingSubmissionId by remember { mutableStateOf<String?>(null) }

  // Submission form fields
  var artistName by remember(myProfile?.artistName, auth.displayName) {
    mutableStateOf(myProfile?.artistName?.takeIf { it.isNotBlank() } ?: auth.displayName.orEmpty())
  }
  var producerName by remember { mutableStateOf("") }
  var title by remember { mutableStateOf("") }
  var audioUrlInput by remember { mutableStateOf("") }
  var coverUrlInput by remember { mutableStateOf("") }
  var selectedGenre by remember { mutableStateOf(MusicGenre.ELECTRONIC) }
  var genreMenuOpen by remember { mutableStateOf(false) }
  var subgenre by remember { mutableStateOf("") }
  var tagsInput by remember { mutableStateOf("") }
  var selectedMood by remember { mutableStateOf(MusicMood.ENERGETIC) }
  var selectedEnergy by remember { mutableStateOf(MusicEnergy.MEDIUM) }
  var bpmInput by remember { mutableStateOf("") }
  var description by remember { mutableStateOf("") }
  var contactInfo by remember(auth.email) { mutableStateOf(auth.email.orEmpty()) }
  var personalAllowed by remember { mutableStateOf(true) }
  var commercialAllowed by remember { mutableStateOf(false) }
  var exportAllowed by remember { mutableStateOf(true) }
  var externalNotes by remember { mutableStateOf(DEFAULT_EXTERNAL_PLATFORM_NOTICE) }
  var attributionRequired by remember { mutableStateOf(true) }
  var attributionText by remember { mutableStateOf("") }
  var ownsRightsConfirmed by remember { mutableStateOf(false) }

  // Profile editor fields
  var profName by remember(myProfile?.artistName, auth.displayName) {
    mutableStateOf(myProfile?.artistName?.takeIf { it.isNotBlank() } ?: auth.displayName.orEmpty())
  }
  var profBio by remember(myProfile?.bio) { mutableStateOf(myProfile?.bio.orEmpty()) }
  var profAvatarUrl by remember(myProfile?.avatarUrl, auth.photoUrl) {
    mutableStateOf(myProfile?.avatarUrl ?: auth.photoUrl.orEmpty())
  }
  var profLinks by remember(myProfile?.socialLinks) {
    mutableStateOf(myProfile?.socialLinks?.joinToString("\n").orEmpty())
  }
  var profGenres by remember(myProfile?.genres) {
    mutableStateOf(myProfile?.genres?.joinToString(", ").orEmpty())
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(4.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Signed-in creator bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.StudioCanvas)
        .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(auth.displayName ?: "Creator", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
        Text(auth.email.orEmpty(), style = VantaMonoSmallStyle, color = VantaColors.SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      TextButton(onClick = onSignOut) {
        Text("Sign Out", color = VantaColors.SilverMuted)
      }
    }

    // Notifications Inbox (Status updates & Copyright Notices)
    if (state.musicNotifications.isNotEmpty()) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(VantaColors.PanelHeader)
          .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.Notifications, contentDescription = null, tint = VantaColors.CyanAccent, modifier = Modifier.size(16.dp))
          Text("Creator Notifications", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
        }
        state.musicNotifications.take(5).forEach { notif ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(if (notif.read) VantaColors.StudioCanvas else VantaColors.CyanAccent.copy(alpha = 0.12f))
              .clickable { if (!notif.read) onMarkNotificationRead(notif.documentId) }
              .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(notif.title, style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
              Text(notif.message, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
            }
            if (!notif.read) {
              Text("NEW", style = VantaMonoSmallStyle, color = VantaColors.CyanAccent)
            }
          }
        }
      }
    }

    state.musicPortalStatusMessage?.let { msg ->
      Text(
        text = msg,
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.CyanAccent,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(VantaColors.CyanAccent.copy(alpha = 0.10f))
          .padding(8.dp),
      )
    }

    // Sub-tabs
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      StudioChoiceChip(if (editingSubmissionId != null) "Edit Submission" else "Submit Track", portalSection == 0) { portalSection = 0 }
      StudioChoiceChip("My Submissions (${state.myMusicSubmissions.size})", portalSection == 1) { portalSection = 1 }
      StudioChoiceChip("Artist Profile", portalSection == 2) { portalSection = 2 }
      StudioChoiceChip("Roadmap", portalSection == 3) { portalSection = 3 }
    }

    when (portalSection) {
      0 -> {
        val pickedAudio = state.validatedAudioPick
        val resolvedAudioUri = state.validatedAudioUriString ?: audioUrlInput.trim()
        val resolvedAudioValid = (pickedAudio?.isValid == true && state.validatedAudioUriString != null) ||
          VantaAudioLibrary.isValidHttpsUrl(audioUrlInput)

        val pickedCover = state.validatedCoverPick
        val resolvedCoverUri = state.validatedCoverUriString ?: coverUrlInput.trim().takeIf { VantaAudioLibrary.isValidHttpsUrl(it) }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = if (editingSubmissionId != null) "Edit & Resubmit Track" else "Submit Music for Review",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
            )
            if (editingSubmissionId != null) {
              TextButton(onClick = { editingSubmissionId = null; onClearPickedMedia() }) {
                Text("New Track", color = VantaColors.SilverMuted)
              }
            }
          }

          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Track Title *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("submission_title_input"),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = artistName,
              onValueChange = { artistName = it },
              label = { Text("Artist Name *") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = producerName,
              onValueChange = { producerName = it },
              label = { Text("Producer") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
          }

          // Audio selection (Device SAF <=25MB + HTTPS Stream URL)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Audio File (≤ 25 MB) or Streaming URL *", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedButton(
                onClick = onLaunchAudioSubmissionPicker,
                modifier = Modifier.height(48.dp).testTag("submission_pick_audio_button"),
              ) {
                Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick Audio File")
              }
              if (pickedAudio != null) {
                Text(
                  text = if (pickedAudio.isValid) {
                    "${pickedAudio.displayName} (${(pickedAudio.sizeBytes / 1024L).coerceAtLeast(1L)} KB)"
                  } else {
                    pickedAudio.errorMessage ?: "Invalid file"
                  },
                  style = VantaMonoSmallStyle,
                  color = if (pickedAudio.isValid) VantaColors.SavedGreen else VantaColors.WarningRed,
                  maxLines = 2,
                  modifier = Modifier.weight(1f),
                )
              }
            }
            OutlinedTextField(
              value = audioUrlInput,
              onValueChange = { audioUrlInput = it },
              label = { Text("HTTPS Audio Stream URL (recommended for public catalog playback)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("submission_audio_url_input"),
            )
          }

          // Cover Art (PickVisualMedia <= 5MB or HTTPS URL)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Cover Artwork (Optional)", style = MaterialTheme.typography.labelMedium, color = VantaColors.SilverPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              OutlinedButton(
                onClick = onLaunchCoverSubmissionPicker,
                modifier = Modifier.height(48.dp).testTag("submission_pick_cover_button"),
              ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Pick Cover Image")
              }
              if (pickedCover != null) {
                Text(
                  text = if (pickedCover.isValid) pickedCover.displayName else (pickedCover.errorMessage ?: "Invalid"),
                  style = VantaMonoSmallStyle,
                  color = if (pickedCover.isValid) VantaColors.SavedGreen else VantaColors.WarningRed,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
              }
            }
            OutlinedTextField(
              value = coverUrlInput,
              onValueChange = { coverUrlInput = it },
              label = { Text("HTTPS Cover Artwork URL") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          // Genre & Subgenre & Tags
          Box {
            OutlinedButton(
              onClick = { genreMenuOpen = true },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submission_genre_dropdown"),
            ) {
              Text("Genre: ${selectedGenre.label}", color = VantaColors.SilverPrimary)
            }
            DropdownMenu(
              expanded = genreMenuOpen,
              onDismissRequest = { genreMenuOpen = false },
              modifier = Modifier
                .background(VantaColors.PanelHeader)
                .heightIn(max = 320.dp),
            ) {
              MusicGenre.entries.forEach { genre ->
                DropdownMenuItem(
                  text = { Text(genre.label, color = VantaColors.SilverPrimary) },
                  onClick = { selectedGenre = genre; genreMenuOpen = false },
                )
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = subgenre,
              onValueChange = { subgenre = it },
              label = { Text("Subgenre") },
              singleLine = true,
              modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
              value = bpmInput,
              onValueChange = { ch -> bpmInput = ch.filter { it.isDigit() }.take(3) },
              label = { Text("BPM (optional)") },
              singleLine = true,
              modifier = Modifier.weight(0.7f),
            )
          }

          Text("Mood", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MusicMood.entries.filter { it != MusicMood.ALL }.forEach { m ->
              StudioChoiceChip(m.label, selectedMood == m) { selectedMood = m }
            }
          }
          Text("Energy", style = MaterialTheme.typography.labelSmall, color = VantaColors.SilverMuted)
          Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MusicEnergy.entries.filter { it != MusicEnergy.ALL }.forEach { e ->
              StudioChoiceChip(e.label, selectedEnergy == e) { selectedEnergy = e }
            }
          }

          OutlinedTextField(
            value = tagsInput,
            onValueChange = { tagsInput = it },
            label = { Text("Tags (comma separated, e.g. night, drift, anime)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Track Description & Notes") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = contactInfo,
            onValueChange = { contactInfo = it },
            label = { Text("Contact Info (Email or Label Handle) *") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          // Licensing Permissions
          HorizontalDivider(color = VantaColors.HairlineBorder, thickness = 0.5.dp)
          Text("Licensing Permissions", style = MaterialTheme.typography.labelLarge, color = VantaColors.SilverPrimary)
          SwitchSettingRow("Personal / Non-Commercial Edits", personalAllowed) { personalAllowed = it }
          SwitchSettingRow("Commercial Edits Allowed", commercialAllowed) { commercialAllowed = it }
          SwitchSettingRow("Allow Nerd Motion Export", exportAllowed) { exportAllowed = it }
          SwitchSettingRow("Attribution Required", attributionRequired) { attributionRequired = it }
          if (attributionRequired) {
            OutlinedTextField(
              value = attributionText,
              onValueChange = { attributionText = it },
              label = { Text("Required Credit Text (optional custom wording)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          OutlinedTextField(
            value = externalNotes,
            onValueChange = { externalNotes = it },
            label = { Text("External Platform Permissions / Caveats") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
          )

          // Rights confirmation (keeps copyright with artist)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(VantaColors.PanelHeader)
              .clickable { ownsRightsConfirmed = !ownsRightsConfirmed }
              .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = ownsRightsConfirmed,
              onCheckedChange = { ownsRightsConfirmed = it },
              modifier = Modifier.testTag("submission_rights_checkbox"),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = "I confirm I own or control all necessary rights for this track. Nerd Motion does NOT acquire copyright ownership.",
              style = MaterialTheme.typography.bodySmall,
              color = VantaColors.SilverPrimary,
            )
          }

          Button(
            onClick = {
              val tags = tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
              val bpmVal = bpmInput.toIntOrNull()?.takeIf { it in 30..320 }
              val fileName = pickedAudio?.displayName?.takeIf { it.isNotBlank() }
                ?: resolvedAudioUri.substringAfterLast('/').ifBlank { "submitted_audio" }
              onSubmitTrack(
                artistName,
                producerName,
                title,
                resolvedAudioUri,
                fileName,
                pickedAudio?.sizeBytes ?: 0L,
                resolvedCoverUri,
                selectedGenre,
                subgenre,
                tags,
                selectedMood,
                selectedEnergy,
                bpmVal,
                pickedAudio?.durationMs ?: 0L,
                description,
                contactInfo,
                personalAllowed,
                commercialAllowed,
                exportAllowed,
                externalNotes,
                attributionRequired,
                attributionText,
                ownsRightsConfirmed,
                editingSubmissionId,
              )
            },
            enabled = !state.isSubmittingMusic &&
              ownsRightsConfirmed &&
              title.isNotBlank() &&
              artistName.isNotBlank() &&
              resolvedAudioValid,
            colors = ButtonDefaults.buttonColors(
              containerColor = VantaColors.CyanAccent,
              contentColor = VantaColors.OnCyanAccent,
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("submission_submit_button"),
          ) {
            if (state.isSubmittingMusic) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = VantaColors.OnCyanAccent)
            } else {
              Text(if (editingSubmissionId != null) "Resubmit for Review" else "Submit Music", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      1 -> {
        if (state.myMusicSubmissions.isEmpty()) {
          EmptyMusicNoticeCard(
            title = "No Submissions Yet",
            subtitle = "Tracks you submit for review will show live review status (Received, Under Review, Needs Changes, Approved, Rejected, or Removed) here.",
          )
        } else {
          state.myMusicSubmissions.forEach { sub ->
            val st = MusicSubmissionStatus.fromKey(sub.status)
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(sub.title, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary, modifier = Modifier.weight(1f))
                StatusPill(st)
              }
              Text("${sub.genre}${if (sub.subgenre.isNotBlank()) " · ${sub.subgenre}" else ""}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              if (sub.reviewerNotes.isNotBlank()) {
                Text("Reviewer note: ${sub.reviewerNotes}", style = MaterialTheme.typography.bodySmall, color = VantaColors.MarkerAmber)
              }
              if (st == MusicSubmissionStatus.NEEDS_CHANGES || st == MusicSubmissionStatus.REJECTED || st == MusicSubmissionStatus.RECEIVED) {
                OutlinedButton(
                  onClick = {
                    editingSubmissionId = sub.documentId
                    title = sub.title
                    artistName = sub.artistName
                    producerName = sub.producerName
                    if (sub.audioSourceUri.startsWith("https://", ignoreCase = true)) audioUrlInput = sub.audioSourceUri
                    if (!sub.coverArtUri.isNullOrBlank()) coverUrlInput = sub.coverArtUri
                    selectedGenre = MusicGenre.fromKey(sub.genre)
                    subgenre = sub.subgenre
                    tagsInput = sub.tags.joinToString(", ")
                    selectedMood = MusicMood.fromKey(sub.mood)
                    selectedEnergy = MusicEnergy.fromKey(sub.energy)
                    bpmInput = sub.bpm?.toString().orEmpty()
                    description = sub.description
                    contactInfo = sub.contactInfo
                    personalAllowed = sub.personalNonCommercialAllowed
                    commercialAllowed = sub.commercialAllowed
                    exportAllowed = sub.nerdMotionExportAllowed
                    externalNotes = sub.externalPlatformNotes.ifBlank { DEFAULT_EXTERNAL_PLATFORM_NOTICE }
                    attributionRequired = sub.attributionRequired
                    attributionText = sub.attributionText
                    portalSection = 0
                  },
                  modifier = Modifier.height(40.dp),
                ) {
                  Text("Edit & Resubmit")
                }
              }
            }
          }
        }
      }

      2 -> {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VantaColors.StudioCanvas)
            .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Artist Public Profile", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
          OutlinedTextField(value = profName, onValueChange = { profName = it }, label = { Text("Artist Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profBio, onValueChange = { profBio = it }, label = { Text("Biography") }, minLines = 3, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profAvatarUrl, onValueChange = { profAvatarUrl = it }, label = { Text("Profile Image HTTPS URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profLinks, onValueChange = { profLinks = it }, label = { Text("Social Links (one per line)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = profGenres, onValueChange = { profGenres = it }, label = { Text("Genres (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Button(
            onClick = {
              onSaveProfile(
                profName,
                profBio,
                profAvatarUrl.trim().takeIf { it.isNotBlank() },
                profLinks.lines().map { it.trim() }.filter { it.isNotEmpty() },
                profGenres.split(",").map { it.trim() }.filter { it.isNotEmpty() },
              )
            },
            enabled = !state.isSubmittingMusic && profName.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = VantaColors.CyanAccent, contentColor = VantaColors.OnCyanAccent),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_artist_profile_button"),
          ) {
            Text("Save Artist Profile", fontWeight = FontWeight.Bold)
          }
        }
      }

      else -> FutureArtistRoadmapCard()
    }
  }
}

@Composable
private fun FutureArtistRoadmapCard() {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Icon(Icons.Default.Info, contentDescription = null, tint = VantaColors.CyanAccent, modifier = Modifier.size(18.dp))
      Text("Future Artist Ecosystem Roadmap", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
    }
    Text(
      text = "Upcoming independent creator initiatives (informational only — no active payouts or virtual balances are live):",
      style = MaterialTheme.typography.bodySmall,
      color = VantaColors.SilverSecondary,
    )
    listOf(
      "• Expanded verified label & collective catalogs across global genres",
      "• Optional licensing partnership tiers with transparent creator-set terms",
      "• Detailed timeline usage analytics per release",
      "• Copyright & licensing inquiries: $NERD_MOTION_COPYRIGHT_EMAIL",
    ).forEach { line ->
      Text(line, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
    }
  }
}

@Composable
fun AdminMusicModerationContent(
  state: VantaStudioUiState,
  onPreviewTrack: (MusicTrackView) -> Unit,
  onReviewSubmission: (MusicSubmissionDoc, MusicSubmissionStatus, String, Boolean, List<String>) -> Unit,
  onUpdateTrack: (trackId: String, updates: Map<String, Any?>, action: String, details: String) -> Unit,
  onSetArtistModeration: (artistUid: String, verified: Boolean, suspended: Boolean) -> Unit,
  onResolveComplaint: (CopyrightComplaintDoc, takedown: Boolean, note: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (!state.isMusicAdmin) return
  var adminTab by remember { mutableIntStateOf(0) } // 0=Queue, 1=Tracks, 2=Artists, 3=Complaints, 4=Audit
  var reviewerNoteDraft by remember { mutableStateOf("") }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(4.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .background(VantaColors.CyanAccent.copy(alpha = 0.12f))
        .border(1.dp, VantaColors.CyanAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
        .padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = VantaColors.CyanAccent)
      Column {
        Text("Admin Moderation Console", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = VantaColors.SilverPrimary)
        Text("Signed in as ${state.pro.authState.email}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      }
    }

    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      StudioChoiceChip("Queue (${state.adminMusicSubmissions.size})", adminTab == 0) { adminTab = 0 }
      StudioChoiceChip("Tracks (${state.publishedMusicTracks.size})", adminTab == 1) { adminTab = 1 }
      StudioChoiceChip("Artists (${state.artistProfiles.size})", adminTab == 2) { adminTab = 2 }
      StudioChoiceChip("Complaints (${state.adminCopyrightComplaints.count { it.status == "OPEN" }})", adminTab == 3) { adminTab = 3 }
      StudioChoiceChip("Audit Logs (${state.musicAuditLogs.size})", adminTab == 4) { adminTab = 4 }
    }

    when (adminTab) {
      0 -> {
        OutlinedTextField(
          value = reviewerNoteDraft,
          onValueChange = { reviewerNoteDraft = it },
          label = { Text("Reviewer Notes (sent with next action)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (state.adminMusicSubmissions.isEmpty()) {
          EmptyMusicNoticeCard("No Submissions", "Artist submissions appear here for approval, changes, rejection, or removal.")
        } else {
          state.adminMusicSubmissions.forEach { sub ->
            var editorsPick by remember(sub.documentId) { mutableStateOf(false) }
            var selectedCollections by remember(sub.documentId) { mutableStateOf(emptySet<String>()) }
            val st = MusicSubmissionStatus.fromKey(sub.status)
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${sub.title} — ${sub.artistName}", style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary, modifier = Modifier.weight(1f))
                StatusPill(st)
              }
              Text("${sub.genre} · ${sub.bpm ?: "-"} BPM · Contact: ${sub.contactInfo.ifBlank { "N/A" }}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              Text("Rights confirmed: ${sub.ownsOrControlsRights} · Commercial: ${sub.commercialAllowed} · Export: ${sub.nerdMotionExportAllowed}", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StudioChoiceChip("Preview", false) {
                  onPreviewTrack(
                    MusicTrackView(
                      trackId = sub.documentId,
                      title = sub.title,
                      artistName = sub.artistName,
                      genre = MusicGenre.fromKey(sub.genre),
                      audioUrl = sub.audioSourceUri,
                      durationMs = sub.durationMs,
                    ),
                  )
                }
                StudioChoiceChip("Editor's Pick", editorsPick) { editorsPick = !editorsPick }
              }
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                  "GAMING_EDITS" to "Gaming",
                  "CINEMATIC_EDITS" to "Cinematic",
                  "AMVS" to "AMV",
                  "SOCIAL_MEDIA" to "Social",
                ).forEach { (key, label) ->
                  val active = key in selectedCollections
                  StudioChoiceChip(label, active) {
                    selectedCollections = if (active) selectedCollections - key else selectedCollections + key
                  }
                }
              }
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioChoiceChip("Approve", false) {
                  onReviewSubmission(sub, MusicSubmissionStatus.APPROVED, reviewerNoteDraft, editorsPick, selectedCollections.toList())
                }
                StudioChoiceChip("Needs Changes", false) {
                  onReviewSubmission(sub, MusicSubmissionStatus.NEEDS_CHANGES, reviewerNoteDraft, editorsPick, selectedCollections.toList())
                }
                StudioChoiceChip("Reject", false) {
                  onReviewSubmission(sub, MusicSubmissionStatus.REJECTED, reviewerNoteDraft, false, emptyList())
                }
                StudioChoiceChip("Remove", false) {
                  onReviewSubmission(sub, MusicSubmissionStatus.REMOVED, reviewerNoteDraft, false, emptyList())
                }
              }
            }
          }
        }
      }

      1 -> {
        if (state.publishedMusicTracks.isEmpty()) {
          EmptyMusicNoticeCard("No Published Tracks", "Approved tracks appear here for metadata edits, licence updates, or takedown.")
        } else {
          state.publishedMusicTracks.forEach { tr ->
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("${tr.title} — ${tr.artistName}", style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
              Text("${tr.genre.label} · Commercial=${tr.commercialAllowed} · Export=${tr.nerdMotionExportAllowed} · Plays=${tr.playCount} · Uses=${tr.usageCount}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioChoiceChip("Editor's Pick: ${if (tr.editorsPick) "ON" else "OFF"}", tr.editorsPick) {
                  onUpdateTrack(tr.trackId, mapOf("editorsPick" to !tr.editorsPick), "TOGGLE_EDITORS_PICK", tr.title)
                }
                StudioChoiceChip("Export: ${if (tr.nerdMotionExportAllowed) "OK" else "BLOCKED"}", !tr.nerdMotionExportAllowed) {
                  onUpdateTrack(tr.trackId, mapOf("nerdMotionExportAllowed" to !tr.nerdMotionExportAllowed), "UPDATE_EXPORT_LICENCE", tr.title)
                }
                StudioChoiceChip("Remove Track", false) {
                  onUpdateTrack(tr.trackId, mapOf("status" to "REMOVED", "nerdMotionExportAllowed" to false), "REMOVE_TRACK", tr.title)
                }
              }
            }
          }
        }
      }

      2 -> {
        if (state.artistProfiles.isEmpty()) {
          EmptyMusicNoticeCard("No Artist Profiles", "Creator profiles will appear here for verification or moderation.")
        } else {
          state.artistProfiles.forEach { prof ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(prof.artistName.ifBlank { prof.uid }, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
                Text("Verified=${prof.verified} · Suspended=${prof.suspended}", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioChoiceChip(if (prof.verified) "Verified ✓" else "Verify", prof.verified) {
                  onSetArtistModeration(prof.uid, !prof.verified, prof.suspended)
                }
                StudioChoiceChip(if (prof.suspended) "Suspended" else "Suspend", prof.suspended) {
                  onSetArtistModeration(prof.uid, prof.verified, !prof.suspended)
                }
              }
            }
          }
        }
      }

      3 -> {
        if (state.adminCopyrightComplaints.isEmpty()) {
          EmptyMusicNoticeCard("No Copyright Complaints", "Submitted copyright claims and takedown notices appear here.")
        } else {
          state.adminCopyrightComplaints.forEach { comp ->
            var note by remember(comp.documentId) { mutableStateOf("") }
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text("${comp.trackTitle} (${comp.status})", style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
              Text("Claimant: ${comp.claimantName} (${comp.claimantEmail})", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
              Text(comp.reason, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
              if (comp.status == "OPEN") {
                OutlinedTextField(
                  value = note,
                  onValueChange = { note = it },
                  label = { Text("Resolution Note") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  StudioChoiceChip("Remove Track & Notify", false) {
                    onResolveComplaint(comp, true, note.ifBlank { "Track removed pending copyright resolution via $NERD_MOTION_COPYRIGHT_EMAIL." })
                  }
                  StudioChoiceChip("Dismiss", false) {
                    onResolveComplaint(comp, false, note.ifBlank { "Reviewed and closed." })
                  }
                }
              }
            }
          }
        }
      }

      else -> {
        if (state.musicAuditLogs.isEmpty()) {
          EmptyMusicNoticeCard("No Audit Logs", "Moderation actions are recorded here.")
        } else {
          state.musicAuditLogs.forEach { log ->
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(VantaColors.StudioCanvas)
                .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
                .padding(10.dp),
            ) {
              Text(log.action, style = MaterialTheme.typography.labelMedium, color = VantaColors.CyanAccent)
              Text("${log.targetId} · ${log.details}", style = VantaMonoSmallStyle, color = VantaColors.SilverSecondary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SwitchSettingRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverPrimary, modifier = Modifier.weight(1f))
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
fun StatusPill(status: MusicSubmissionStatus) {
  val bg = when (status) {
    MusicSubmissionStatus.APPROVED -> VantaColors.SavedGreen.copy(alpha = 0.16f)
    MusicSubmissionStatus.NEEDS_CHANGES -> VantaColors.MarkerAmber.copy(alpha = 0.16f)
    MusicSubmissionStatus.REJECTED, MusicSubmissionStatus.REMOVED -> VantaColors.WarningRed.copy(alpha = 0.16f)
    MusicSubmissionStatus.RECEIVED, MusicSubmissionStatus.UNDER_REVIEW -> VantaColors.CyanAccent.copy(alpha = 0.16f)
  }
  val fg = when (status) {
    MusicSubmissionStatus.APPROVED -> VantaColors.SavedGreen
    MusicSubmissionStatus.NEEDS_CHANGES -> VantaColors.MarkerAmber
    MusicSubmissionStatus.REJECTED, MusicSubmissionStatus.REMOVED -> VantaColors.WarningRed
    MusicSubmissionStatus.RECEIVED, MusicSubmissionStatus.UNDER_REVIEW -> VantaColors.CyanAccent
  }
  Text(
    text = status.badgeText,
    style = VantaMonoSmallStyle,
    color = fg,
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .background(bg)
      .padding(horizontal = 8.dp, vertical = 3.dp),
  )
}

@Composable
fun EmptyMusicNoticeCard(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(VantaColors.StudioCanvas)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
      .padding(14.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
  }
}
