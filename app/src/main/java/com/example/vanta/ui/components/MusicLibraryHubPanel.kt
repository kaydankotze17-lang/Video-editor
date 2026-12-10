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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.ui.theme.VantaColors
import com.example.ui.theme.VantaMonoSmallStyle
import com.example.vanta.core.model.MusicDiscoveryEngine
import com.example.vanta.core.model.MusicDiscoverySection
import com.example.vanta.core.model.MusicEnergy
import com.example.vanta.core.model.MusicFilterQuery
import com.example.vanta.core.model.MusicGenre
import com.example.vanta.core.model.MusicMood
import com.example.vanta.core.model.MusicSubmissionStatus
import com.example.vanta.core.model.MusicTrackView
import com.example.vanta.core.model.NERD_MOTION_COPYRIGHT_EMAIL
import com.example.vanta.data.audio.MusicPreviewPlayerController
import com.example.vanta.data.audio.MusicPreviewPlayerState
import com.example.vanta.data.audio.MusicPreviewStatus
import com.example.vanta.data.firebase.CopyrightComplaintDoc
import com.example.vanta.data.firebase.MusicSubmissionDoc
import com.example.vanta.ui.viewmodel.VantaStudioUiState

private enum class MusicHubTab(val label: String) {
  DISCOVER("Discover"),
  LIBRARY("Saved & History"),
  ARTIST_PORTAL("Artist Portal"),
  ADMIN("Admin"),
}

@Composable
fun MusicLibraryHubPanel(
  state: VantaStudioUiState,
  musicPlayer: MusicPreviewPlayerController?,
  onToggleFavorite: (String) -> Unit,
  onPreviewTrack: (MusicTrackView) -> Unit,
  onTogglePreviewPlayPause: () -> Unit,
  onSeekPreview: (Long) -> Unit,
  onSetPreviewVolume: (Float) -> Unit,
  onStopPreview: () -> Unit,
  onAddApprovedTrack: (MusicTrackView) -> Unit,
  onImportDeviceAudio: () -> Unit,
  onSignIn: () -> Unit,
  onSignOut: () -> Unit,
  onLaunchSubmissionAudioPicker: () -> Unit,
  onLaunchSubmissionCoverPicker: () -> Unit,
  onClearSubmissionPickedFiles: () -> Unit,
  onSaveArtistProfile: (String, String, String?, List<String>, List<String>) -> Unit,
  onSubmitOrResubmitMusic: (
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
  onSubmitCopyrightComplaint: (MusicTrackView, String, String, String, String) -> Unit,
  onMarkNotificationRead: (String) -> Unit,
  onReviewSubmissionAsAdmin: (MusicSubmissionDoc, MusicSubmissionStatus, String, Boolean, List<String>) -> Unit,
  onUpdateTrackAsAdmin: (String, Map<String, Any?>, String, String) -> Unit,
  onSetArtistModerationAsAdmin: (String, Boolean, Boolean) -> Unit,
  onResolveComplaintAsAdmin: (CopyrightComplaintDoc, Boolean, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val playerState = musicPlayer?.state?.collectAsStateWithLifecycle()?.value
    ?: MusicPreviewPlayerState()

  var activeTab by remember { mutableStateOf(MusicHubTab.DISCOVER) }
  var searchText by remember { mutableStateOf("") }
  var selectedGenre by remember { mutableStateOf<MusicGenre?>(null) }
  var selectedMood by remember { mutableStateOf(MusicMood.ALL) }
  var selectedEnergy by remember { mutableStateOf(MusicEnergy.ALL) }
  var bpmFilterBand by remember { mutableIntStateOf(0) } // 0=Any, 1=<100, 2=100-130, 3=130+
  var commercialOnly by remember { mutableStateOf(false) }
  var noAttributionOnly by remember { mutableStateOf(false) }
  var selectedSection by remember { mutableStateOf(MusicDiscoverySection.TRENDING) }
  var moodMenuOpen by remember { mutableStateOf(false) }
  var energyMenuOpen by remember { mutableStateOf(false) }

  var pendingLicenceTrack by remember { mutableStateOf<MusicTrackView?>(null) }
  var activeArtistTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
  var complaintTrack by remember { mutableStateOf<MusicTrackView?>(null) }

  val unreadNotifications = remember(state.musicNotifications) {
    state.musicNotifications.count { !it.read }
  }

  val filterQuery = remember(
    searchText,
    selectedGenre,
    selectedMood,
    selectedEnergy,
    bpmFilterBand,
    commercialOnly,
    noAttributionOnly,
  ) {
    val (minBpm, maxBpm) = when (bpmFilterBand) {
      1 -> null to 99
      2 -> 100 to 130
      3 -> 131 to null
      else -> null to null
    }
    MusicFilterQuery(
      searchText = searchText,
      genre = selectedGenre,
      mood = selectedMood,
      energy = selectedEnergy,
      minBpm = minBpm,
      maxBpm = maxBpm,
      commercialOnly = commercialOnly,
      noAttributionOnly = noAttributionOnly,
    )
  }

  val hasActiveFilter = remember(filterQuery) {
    filterQuery.searchText.isNotBlank() ||
      filterQuery.genre != null ||
      filterQuery.mood != MusicMood.ALL ||
      filterQuery.energy != MusicEnergy.ALL ||
      filterQuery.minBpm != null ||
      filterQuery.maxBpm != null ||
      filterQuery.commercialOnly ||
      filterQuery.noAttributionOnly
  }

  val filteredTracks = remember(state.publishedMusicTracks, filterQuery) {
    state.publishedMusicTracks.filter { it.matches(filterQuery) }
  }

  val sectionTracks = remember(state.publishedMusicTracks, selectedSection, selectedGenre, state.recentlyPlayedMusicIds) {
    MusicDiscoveryEngine.tracksForSection(
      section = selectedSection,
      tracks = state.publishedMusicTracks,
      preferredGenre = selectedGenre,
      recentlyPlayedIds = state.recentlyPlayedMusicIds,
    )
  }

  Column(
    modifier = modifier.fillMaxSize(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Hub sub-navigation bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      MusicHubTab.entries.forEach { tab ->
        if (tab == MusicHubTab.ADMIN && !state.isMusicAdmin) return@forEach
        val label = if (tab == MusicHubTab.ARTIST_PORTAL && unreadNotifications > 0) {
          "${tab.label} ($unreadNotifications)"
        } else {
          tab.label
        }
        StudioChoiceChip(
          label = label,
          selected = activeTab == tab,
          modifier = Modifier.testTag("music_hub_tab_${tab.name.lowercase()}"),
        ) { activeTab = tab }
      }
    }

    // Persistent Functional Preview Player Bar (whenever a track is loaded)
    if (playerState.currentTrack != null) {
      MusicPreviewPlayerBar(
        playerState = playerState,
        onTogglePlayPause = onTogglePreviewPlayPause,
        onSeekTo = onSeekPreview,
        onVolumeChange = onSetPreviewVolume,
        onClose = onStopPreview,
      )
    }

    when (activeTab) {
      MusicHubTab.DISCOVER -> {
        OutlinedTextField(
          value = searchText,
          onValueChange = { searchText = it },
          placeholder = {
            Text(
              "Search track, artist, producer, genre, mood, energy, BPM…",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Music", tint = VantaColors.SilverMuted) },
          trailingIcon = {
            if (searchText.isNotEmpty()) {
              IconButton(onClick = { searchText = "" }, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Close, contentDescription = "Clear Search", tint = VantaColors.SilverMuted)
              }
            }
          },
          singleLine = true,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("music_search_input"),
        )

        // Filter Strip: Mood, Energy, BPM band, Commercial OK, No Attribution
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box {
            StudioChoiceChip(
              label = if (selectedMood == MusicMood.ALL) "Mood" else "Mood: ${selectedMood.label}",
              selected = selectedMood != MusicMood.ALL,
            ) { moodMenuOpen = true }
            DropdownMenu(
              expanded = moodMenuOpen,
              onDismissRequest = { moodMenuOpen = false },
              modifier = Modifier.background(VantaColors.PanelHeader),
            ) {
              MusicMood.entries.forEach { m ->
                DropdownMenuItem(
                  text = { Text(m.label, color = VantaColors.SilverPrimary) },
                  onClick = { selectedMood = m; moodMenuOpen = false },
                )
              }
            }
          }

          Box {
            StudioChoiceChip(
              label = if (selectedEnergy == MusicEnergy.ALL) "Energy" else "Energy: ${selectedEnergy.label}",
              selected = selectedEnergy != MusicEnergy.ALL,
            ) { energyMenuOpen = true }
            DropdownMenu(
              expanded = energyMenuOpen,
              onDismissRequest = { energyMenuOpen = false },
              modifier = Modifier.background(VantaColors.PanelHeader),
            ) {
              MusicEnergy.entries.forEach { e ->
                DropdownMenuItem(
                  text = { Text(e.label, color = VantaColors.SilverPrimary) },
                  onClick = { selectedEnergy = e; energyMenuOpen = false },
                )
              }
            }
          }

          StudioChoiceChip(
            label = when (bpmFilterBand) {
              1 -> "BPM <100"
              2 -> "BPM 100-130"
              3 -> "BPM 130+"
              else -> "Tempo / BPM"
            },
            selected = bpmFilterBand != 0,
          ) { bpmFilterBand = (bpmFilterBand + 1) % 4 }

          StudioChoiceChip("Commercial OK", commercialOnly) { commercialOnly = !commercialOnly }
          StudioChoiceChip("No Credit", noAttributionOnly) { noAttributionOnly = !noAttributionOnly }
          if (hasActiveFilter) {
            StudioChoiceChip("Reset", false) {
              searchText = ""
              selectedGenre = null
              selectedMood = MusicMood.ALL
              selectedEnergy = MusicEnergy.ALL
              bpmFilterBand = 0
              commercialOnly = false
              noAttributionOnly = false
            }
          }
        }

        // All 29 Supported Genres
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          StudioChoiceChip(
            label = "All Genres",
            selected = selectedGenre == null,
            modifier = Modifier.testTag("music_genre_chip_all"),
          ) { selectedGenre = null }
          MusicGenre.entries.forEach { genre ->
            StudioChoiceChip(
              label = genre.label,
              selected = selectedGenre == genre,
              modifier = Modifier.testTag("music_genre_chip_${genre.name.lowercase()}"),
            ) { selectedGenre = if (selectedGenre == genre) null else genre }
          }
        }

        if (!hasActiveFilter) {
          // 12 Discovery Sections
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            MusicDiscoverySection.entries.forEach { sec ->
              StudioChoiceChip(
                label = sec.label,
                selected = selectedSection == sec,
                modifier = Modifier.testTag("music_section_chip_${sec.name.lowercase()}"),
              ) { selectedSection = sec }
            }
          }
        }

        val displayedTracks = if (hasActiveFilter) filteredTracks else sectionTracks

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!hasActiveFilter) {
            item(key = "section_header") {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = selectedSection.label,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = VantaColors.SilverPrimary,
                )
                Text(
                  text = selectedSection.subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = VantaColors.SilverMuted,
                )
              }
            }
          } else {
            item(key = "search_header") {
              Text(
                text = "${displayedTracks.size} matching track(s)",
                style = VantaMonoSmallStyle,
                color = VantaColors.SilverMuted,
              )
            }
          }

          if (displayedTracks.isEmpty()) {
            item(key = "empty_catalog_card") {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(VantaColors.StudioCanvas)
                  .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
                  .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text = if (state.publishedMusicTracks.isEmpty()) {
                    "No Published Artist Tracks Yet"
                  } else {
                    "No Tracks Match Current Filters"
                  },
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = VantaColors.SilverPrimary,
                )
                Text(
                  text = if (state.publishedMusicTracks.isEmpty()) {
                    "Approved independent tracks across all 29 genres appear here once reviewed. Submit original music in the Artist Portal or import audio from your device."
                  } else {
                    "Try clearing genre, mood, energy, or tempo filters to browse all verified tracks."
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = VantaColors.SilverMuted,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  OutlinedButton(
                    onClick = { activeTab = MusicHubTab.ARTIST_PORTAL },
                    modifier = Modifier.height(44.dp),
                  ) {
                    Text("Open Artist Portal")
                  }
                  OutlinedButton(
                    onClick = onImportDeviceAudio,
                    modifier = Modifier.height(44.dp),
                  ) {
                    Text("+ Device Audio")
                  }
                }
                Text(
                  text = "Copyright & licensing support: $NERD_MOTION_COPYRIGHT_EMAIL",
                  style = VantaMonoSmallStyle,
                  color = VantaColors.SilverMuted,
                )
              }
            }
          } else {
            items(displayedTracks, key = { it.trackId }) { track ->
              val isPlayingThis = playerState.currentTrack?.trackId == track.trackId &&
                (playerState.status == MusicPreviewStatus.PLAYING || playerState.status == MusicPreviewStatus.LOADING)
              MusicTrackCard(
                track = track,
                isFavorite = track.trackId in state.favoriteAudioIds,
                isPreviewActive = isPlayingThis,
                onPreviewClick = { onPreviewTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.trackId) },
                onArtistClick = { activeArtistTarget = track.artistId to track.artistName },
                onAddClick = { pendingLicenceTrack = track },
                onReportCopyrightClick = { complaintTrack = track },
              )
            }
          }
        }
      }

      MusicHubTab.LIBRARY -> {
        val favoriteTracks = remember(state.publishedMusicTracks, state.favoriteAudioIds) {
          state.publishedMusicTracks.filter { it.trackId in state.favoriteAudioIds }
        }
        val recentTracks = remember(state.publishedMusicTracks, state.recentlyPlayedMusicIds) {
          val byId = state.publishedMusicTracks.associateBy { it.trackId }
          state.recentlyPlayedMusicIds.mapNotNull { byId[it] }
        }
        val projectLicences = state.project.audioTrackLicenses.values.toList()

        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          item(key = "fav_header") {
            Text(
              text = "Favourites (${favoriteTracks.size})",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
            )
          }
          if (favoriteTracks.isEmpty()) {
            item(key = "fav_empty") {
              EmptyMusicNoticeCard(
                title = "No Favourite Tracks",
                subtitle = "Tap the heart icon on any track in Discover to save it here.",
              )
            }
          } else {
            items(favoriteTracks, key = { "fav_${it.trackId}" }) { track ->
              MusicTrackCard(
                track = track,
                isFavorite = true,
                isPreviewActive = playerState.currentTrack?.trackId == track.trackId && playerState.status == MusicPreviewStatus.PLAYING,
                onPreviewClick = { onPreviewTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.trackId) },
                onArtistClick = { activeArtistTarget = track.artistId to track.artistName },
                onAddClick = { pendingLicenceTrack = track },
                onReportCopyrightClick = { complaintTrack = track },
              )
            }
          }

          item(key = "recent_header") {
            Text(
              text = "Recently Played (${recentTracks.size})",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
            )
          }
          if (recentTracks.isEmpty()) {
            item(key = "recent_empty") {
              EmptyMusicNoticeCard(
                title = "No Recently Played Tracks",
                subtitle = "Tracks you preview in the Music Hub appear here for quick replay.",
              )
            }
          } else {
            items(recentTracks, key = { "rec_${it.trackId}" }) { track ->
              MusicTrackCard(
                track = track,
                isFavorite = track.trackId in state.favoriteAudioIds,
                isPreviewActive = playerState.currentTrack?.trackId == track.trackId && playerState.status == MusicPreviewStatus.PLAYING,
                onPreviewClick = { onPreviewTrack(track) },
                onToggleFavorite = { onToggleFavorite(track.trackId) },
                onArtistClick = { activeArtistTarget = track.artistId to track.artistName },
                onAddClick = { pendingLicenceTrack = track },
                onReportCopyrightClick = { complaintTrack = track },
              )
            }
          }

          item(key = "lic_header") {
            Text(
              text = "Project Audio Licences (${projectLicences.size})",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = VantaColors.SilverPrimary,
            )
          }
          if (projectLicences.isEmpty()) {
            item(key = "lic_empty") {
              EmptyMusicNoticeCard(
                title = "No Library Music in Active Project",
                subtitle = "Music tracks added from the Nerd Motion Music Hub attach verified licence permissions and attribution notes here.",
              )
            }
          } else {
            items(projectLicences, key = { "lic_${it.assetId}" }) { lic ->
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(10.dp))
                  .background(VantaColors.StudioCanvas)
                  .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(10.dp))
                  .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text("${lic.title} — ${lic.artistName}", style = MaterialTheme.typography.titleSmall, color = VantaColors.SilverPrimary)
                Text(lic.licenceSummary, style = VantaMonoSmallStyle, color = VantaColors.CyanAccent)
                if (lic.attributionRequired && lic.attributionText.isNotBlank()) {
                  Text("Credit: ${lic.attributionText}", style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverSecondary)
                }
                Text(lic.externalPlatformNotes, style = MaterialTheme.typography.bodySmall, color = VantaColors.SilverMuted)
              }
            }
          }
        }
      }

      MusicHubTab.ARTIST_PORTAL -> ArtistPortalContent(
        state = state,
        onSignIn = onSignIn,
        onSignOut = onSignOut,
        onLaunchAudioSubmissionPicker = onLaunchSubmissionAudioPicker,
        onLaunchCoverSubmissionPicker = onLaunchSubmissionCoverPicker,
        onClearPickedMedia = onClearSubmissionPickedFiles,
        onSaveProfile = onSaveArtistProfile,
        onSubmitTrack = onSubmitOrResubmitMusic,
        onMarkNotificationRead = onMarkNotificationRead,
      )

      MusicHubTab.ADMIN -> AdminMusicModerationContent(
        state = state,
        onPreviewTrack = onPreviewTrack,
        onReviewSubmission = onReviewSubmissionAsAdmin,
        onUpdateTrack = onUpdateTrackAsAdmin,
        onSetArtistModeration = onSetArtistModerationAsAdmin,
        onResolveComplaint = onResolveComplaintAsAdmin,
      )
    }
  }

  pendingLicenceTrack?.let { tr ->
    TrackLicenceReviewDialog(
      track = tr,
      onConfirmAddToTimeline = {
        pendingLicenceTrack = null
        onAddApprovedTrack(tr)
      },
      onReportCopyright = {
        pendingLicenceTrack = null
        complaintTrack = tr
      },
      onDismiss = { pendingLicenceTrack = null },
    )
  }

  activeArtistTarget?.let { (uid, name) ->
    val profile = state.artistProfiles.firstOrNull { it.uid == uid }
    val tracksByArtist = state.publishedMusicTracks.filter {
      (uid.isNotBlank() && it.artistId == uid) || it.artistName.equals(name, ignoreCase = true)
    }
    ArtistProfileSheetDialog(
      artistUid = uid,
      artistName = name,
      profile = profile,
      artistTracks = tracksByArtist,
      onPreviewTrack = onPreviewTrack,
      onSelectTrackForTimeline = { tr ->
        activeArtistTarget = null
        pendingLicenceTrack = tr
      },
      onDismiss = { activeArtistTarget = null },
    )
  }

  complaintTrack?.let { tr ->
    CopyrightComplaintDialog(
      track = tr,
      isSignedIn = state.pro.authState.isSignedIn,
      defaultEmail = state.pro.authState.email.orEmpty(),
      defaultName = state.pro.authState.displayName.orEmpty(),
      onSubmitComplaint = { cName, cEmail, reason, evidence ->
        onSubmitCopyrightComplaint(tr, cName, cEmail, reason, evidence)
        complaintTrack = null
      },
      onDismiss = { complaintTrack = null },
    )
  }
}

@Composable
private fun MusicPreviewPlayerBar(
  playerState: MusicPreviewPlayerState,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onVolumeChange: (Float) -> Unit,
  onClose: () -> Unit,
) {
  val track = playerState.currentTrack ?: return
  val dur = playerState.durationMs.coerceAtLeast(1L)
  val pos = playerState.positionMs.coerceIn(0L, dur)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(VantaColors.PanelHeader)
      .border(1.dp, VantaColors.HairlineBorder, RoundedCornerShape(12.dp))
      .padding(10.dp)
      .testTag("music_preview_player_bar"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (track.coverArtUrl.isNotBlank()) {
        AsyncImage(
          model = track.coverArtUrl,
          contentDescription = "${track.title} cover art",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp)),
        )
      } else {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(VantaColors.StudioCanvas),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Default.MusicNote, contentDescription = null, tint = VantaColors.CyanAccent)
        }
      }

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.labelLarge,
          color = VantaColors.SilverPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${track.artistName} · ${track.genre.label}",
          style = VantaMonoSmallStyle,
          color = VantaColors.SilverMuted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onTogglePlayPause,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("music_player_play_pause"),
      ) {
        when (playerState.status) {
          MusicPreviewStatus.LOADING -> CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = VantaColors.CyanAccent,
          )
          MusicPreviewStatus.PLAYING -> Icon(Icons.Default.Pause, contentDescription = "Pause Preview", tint = VantaColors.CyanAccent)
          else -> Icon(Icons.Default.PlayArrow, contentDescription = "Play Preview", tint = VantaColors.CyanAccent)
        }
      }

      IconButton(
        onClick = onClose,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        Icon(Icons.Default.Close, contentDescription = "Close Preview Player", tint = VantaColors.SilverMuted)
      }
    }

    if (playerState.errorMessage != null) {
      Text(
        text = playerState.errorMessage,
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.WarningRed,
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(formatMsAsMinSec(pos), style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
      Slider(
        value = pos.toFloat() / dur.toFloat(),
        onValueChange = { frac -> onSeekTo((frac * dur).toLong()) },
        colors = SliderDefaults.colors(thumbColor = VantaColors.CyanAccent, activeTrackColor = VantaColors.CyanAccent),
        modifier = Modifier.weight(1f).testTag("music_player_seek_slider"),
      )
      Text(formatMsAsMinSec(dur), style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(Icons.Default.VolumeUp, contentDescription = "Preview Volume", tint = VantaColors.SilverMuted, modifier = Modifier.size(16.dp))
      Slider(
        value = playerState.volume,
        onValueChange = onVolumeChange,
        colors = SliderDefaults.colors(thumbColor = VantaColors.SilverPrimary, activeTrackColor = VantaColors.SilverSecondary),
        modifier = Modifier.weight(1f).testTag("music_player_volume_slider"),
      )
      Text("${(playerState.volume * 100).toInt()}%", style = VantaMonoSmallStyle, color = VantaColors.SilverMuted)
    }
  }
}

@Composable
private fun MusicTrackCard(
  track: MusicTrackView,
  isFavorite: Boolean,
  isPreviewActive: Boolean,
  onPreviewClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onArtistClick: () -> Unit,
  onAddClick: () -> Unit,
  onReportCopyrightClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(VantaColors.StudioCanvas)
      .border(
        width = 1.dp,
        color = if (isPreviewActive) VantaColors.CyanAccent else VantaColors.HairlineBorder,
        shape = RoundedCornerShape(12.dp),
      )
      .padding(10.dp)
      .testTag("music_track_card_${track.trackId}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier = Modifier
        .size(46.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(VantaColors.PanelHeader)
        .clickable(onClick = onPreviewClick),
      contentAlignment = Alignment.Center,
    ) {
      if (track.coverArtUrl.isNotBlank()) {
        AsyncImage(
          model = track.coverArtUrl,
          contentDescription = "${track.title} artwork",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = if (isPreviewActive) Icons.Default.Pause else Icons.Default.GraphicEq,
          contentDescription = if (isPreviewActive) "Pause ${track.title}" else "Preview ${track.title}",
          tint = VantaColors.CyanAccent,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = track.title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = VantaColors.SilverPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = buildString {
          append(track.artistName)
          if (track.producerName.isNotBlank() && !track.producerName.equals(track.artistName, ignoreCase = true)) {
            append(" · Prod. ${track.producerName}")
          }
        },
        style = MaterialTheme.typography.bodySmall,
        color = VantaColors.CyanAccent,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickable(onClick = onArtistClick),
      )
      Text(
        text = buildString {
          append(track.genre.label)
          if (track.subgenre.isNotBlank()) append(" (${track.subgenre})")
          track.bpm?.let { append(" · $it BPM") }
          if (track.durationMs > 0L) append(" · ${formatMsAsMinSec(track.durationMs)}")
          append(if (track.commercialAllowed) " · Commercial OK" else " · Personal")
          if (track.usageCount > 0L) append(" · ${track.usageCount} uses")
        },
        style = VantaMonoSmallStyle,
        color = VantaColors.SilverMuted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    IconButton(
      onClick = onPreviewClick,
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Icon(
        imageVector = if (isPreviewActive) Icons.Default.Pause else Icons.Default.PlayArrow,
        contentDescription = if (isPreviewActive) "Pause Preview" else "Play Preview",
        tint = VantaColors.CyanAccent,
      )
    }

    IconButton(
      onClick = onToggleFavorite,
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
        contentDescription = if (isFavorite) "Remove from Favourites" else "Add to Favourites",
        tint = if (isFavorite) VantaColors.PlayheadNeedle else VantaColors.SilverMuted,
      )
    }

    IconButton(
      onClick = onReportCopyrightClick,
      modifier = Modifier.minimumInteractiveComponentSize(),
    ) {
      Icon(
        imageVector = Icons.Default.Flag,
        contentDescription = "Copyright Inquiry",
        tint = VantaColors.SilverMuted,
      )
    }

    StudioChoiceChip("Add +", false, onClick = onAddClick)
  }
}

private fun formatMsAsMinSec(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val m = totalSec / 60L
  val s = totalSec % 60L
  return "%d:%02d".format(m, s)
}
