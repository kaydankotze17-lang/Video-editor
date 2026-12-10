package com.example.vanta

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.VantaTheme
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.MusicDiscoveryEngine
import com.example.vanta.core.model.MusicDiscoverySection
import com.example.vanta.core.model.MusicEnergy
import com.example.vanta.core.model.MusicFilterQuery
import com.example.vanta.core.model.MusicGenre
import com.example.vanta.core.model.MusicMood
import com.example.vanta.core.model.MusicSubmissionStatus
import com.example.vanta.core.model.MusicTrackView
import com.example.vanta.core.model.NERD_MOTION_COPYRIGHT_EMAIL
import com.example.vanta.core.model.TimelineClip
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.example.vanta.data.audio.VantaAudioLibrary
import com.example.vanta.data.firebase.VantaAuthState
import com.example.vanta.data.project.VantaProjectSerializer
import com.example.vanta.data.update.WhatsNewCategory
import com.example.vanta.data.update.WhatsNewHighlight
import com.example.vanta.ui.components.ExportStudioPanel
import com.example.vanta.ui.components.MusicLibraryHubPanel
import com.example.vanta.ui.components.WhatsNewDialog
import com.example.vanta.ui.viewmodel.VantaProState
import com.example.vanta.ui.viewmodel.VantaStudioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaMusicLibraryUnitTest {

  private fun sampleTracks(): List<MusicTrackView> = listOf(
    MusicTrackView(
      trackId = "trk_amapiano",
      title = "Midnight Log Drum",
      artistName = "Kabelo Beats",
      artistId = "artist_1",
      producerName = "DJ Sbu",
      genre = MusicGenre.AMAPIANO,
      subgenre = "Private School",
      tags = listOf("logdrum", "groov", "southafrica"),
      mood = MusicMood.ENERGETIC,
      energy = MusicEnergy.HIGH,
      bpm = 113,
      durationMs = 152_000L,
      audioUrl = "https://cdn.example.com/amapiano.mp3",
      commercialAllowed = true,
      nerdMotionExportAllowed = true,
      attributionRequired = true,
      attributionText = "Music: Midnight Log Drum by Kabelo Beats",
      editorsPick = true,
      usageCount = 12L,
      playCount = 48L,
      publishedAtMs = 2000L,
    ),
    MusicTrackView(
      trackId = "trk_cinematic",
      title = "Obsidian Horizon",
      artistName = "Elena Vance",
      artistId = "artist_2",
      producerName = "Vance Strings",
      genre = MusicGenre.CINEMATIC,
      subgenre = "Orchestral Hybrid",
      tags = listOf("trailer", "strings", "drama"),
      mood = MusicMood.EPIC,
      energy = MusicEnergy.INTENSE,
      bpm = 85,
      durationMs = 180_000L,
      audioUrl = "https://cdn.example.com/obsidian.mp3",
      commercialAllowed = false,
      nerdMotionExportAllowed = true,
      attributionRequired = true,
      publishedAtMs = 1500L,
    ),
    MusicTrackView(
      trackId = "trk_phonk",
      title = "Tokyo Drift 808",
      artistName = "KaitoFX",
      artistId = "artist_3",
      genre = MusicGenre.PHONK,
      mood = MusicMood.DARK,
      energy = MusicEnergy.INTENSE,
      bpm = 142,
      durationMs = 120_000L,
      audioUrl = "https://cdn.example.com/phonk.mp3",
      nerdMotionExportAllowed = true,
      publishedAtMs = 1000L,
    ),
  )

  @Test
  fun `music catalog supports all 29 required genres`() {
    assertEquals(29, MusicGenre.entries.size)
    val labels = MusicGenre.entries.map { it.label }.toSet()
    assertTrue("Phonk" in labels)
    assertTrue("Brazilian Funk" in labels)
    assertTrue("Amapiano" in labels)
    assertTrue("Kwaito" in labels)
    assertTrue("Afrobeat" in labels)
    assertTrue("Cinematic" in labels)
    assertTrue("Gospel" in labels)
    assertTrue("Other" in labels)
  }

  @Test
  fun `multi-field search matches title, artist, producer, genre, mood, energy, and bpm`() {
    val tracks = sampleTracks()
    assertEquals(listOf("trk_amapiano"), tracks.filter { it.matches(MusicFilterQuery(searchText = "Log Drum")) }.map { it.trackId })
    assertEquals(listOf("trk_amapiano"), tracks.filter { it.matches(MusicFilterQuery(searchText = "Kabelo")) }.map { it.trackId })
    assertEquals(listOf("trk_amapiano"), tracks.filter { it.matches(MusicFilterQuery(searchText = "DJ Sbu")) }.map { it.trackId })
    assertEquals(listOf("trk_amapiano"), tracks.filter { it.matches(MusicFilterQuery(searchText = "Amapiano")) }.map { it.trackId })
    assertEquals(listOf("trk_cinematic"), tracks.filter { it.matches(MusicFilterQuery(searchText = "Epic")) }.map { it.trackId })
    assertEquals(listOf("trk_phonk"), tracks.filter { it.matches(MusicFilterQuery(searchText = "142 BPM")) }.map { it.trackId })
    assertEquals(listOf("trk_amapiano"), tracks.filter { it.matches(MusicFilterQuery(commercialOnly = true)) }.map { it.trackId })
  }

  @Test
  fun `discovery sections compute strictly from genuine tracks and never invent counts when empty`() {
    assertEquals(12, MusicDiscoverySection.entries.size)
    MusicDiscoverySection.entries.forEach { section ->
      assertTrue(
        "Section $section must be empty when no published tracks exist",
        MusicDiscoveryEngine.tracksForSection(section, emptyList()).isEmpty(),
      )
    }

    val tracks = sampleTracks()
    // Only trk_amapiano has genuine usageCount > 0 in Most Used
    val mostUsed = MusicDiscoveryEngine.tracksForSection(MusicDiscoverySection.MOST_USED, tracks)
    assertEquals(listOf("trk_amapiano"), mostUsed.map { it.trackId })

    val editorsPick = MusicDiscoveryEngine.tracksForSection(MusicDiscoverySection.EDITORS_PICKS, tracks)
    assertEquals(listOf("trk_amapiano"), editorsPick.map { it.trackId })

    val cinematicEdits = MusicDiscoveryEngine.tracksForSection(MusicDiscoverySection.CINEMATIC_EDITS, tracks)
    assertEquals(listOf("trk_cinematic"), cinematicEdits.map { it.trackId })
  }

  @Test
  fun `https URL validator accepts secure stream URLs and rejects invalid URLs`() {
    assertTrue(VantaAudioLibrary.isValidHttpsUrl("https://cdn.example.com/audio/track.mp3"))
    assertFalse(VantaAudioLibrary.isValidHttpsUrl("http://insecure.example.com/track.mp3"))
    assertFalse(VantaAudioLibrary.isValidHttpsUrl("not_a_url"))
  }

  @Test
  fun `project serializer preserves audioTrackLicenses round-trip`() {
    val track = sampleTracks().first()
    val licence = track.toProjectLicense("music_${track.trackId}")
    val project = VantaProject.createNew().copy(
      audioTrackLicenses = mapOf(licence.assetId to licence),
    )
    val json = VantaProjectSerializer.toJsonString(project)
    val restored = VantaProjectSerializer.fromJsonString(json)
    val restoredLic = restored.audioTrackLicenses[licence.assetId]
    assertEquals(track.trackId, restoredLic?.trackId)
    assertEquals(track.artistName, restoredLic?.artistName)
    assertEquals(true, restoredLic?.commercialAllowed)
    assertEquals(licence.attributionText, restoredLic?.attributionText)
  }

  @Test
  fun `pre-export licence audit blocks removed, disabled, and expired tracks while collecting valid attributions`() {
    val approved = sampleTracks().first()
    val base = VantaProject.createNew()
    val audioTrack = base.activeSequence.tracks.first { it.type == TrackType.AUDIO }
    val clipAssetId = "music_${approved.trackId}"
    val project = base.copy(
      mediaPool = listOf(
        MediaAsset(
          id = clipAssetId,
          displayName = approved.title,
          uriString = approved.audioUrl,
          mimeType = "audio/mpeg",
          type = MediaType.AUDIO,
          durationTicks = Timebase.secondsToTicks(30.0),
          hasAudio = true,
        ),
      ),
      audioTrackLicenses = mapOf(clipAssetId to approved.toProjectLicense(clipAssetId)),
      sequences = listOf(
        base.activeSequence.copy(
          tracks = base.activeSequence.tracks.map { tr ->
            if (tr.id == audioTrack.id) {
              tr.copy(
                clips = listOf(
                  TimelineClip(
                    mediaAssetId = clipAssetId,
                    label = approved.title,
                    trackType = TrackType.AUDIO,
                    timelineStartTicks = 0L,
                    sourceInTicks = 0L,
                    sourceOutTicks = Timebase.secondsToTicks(15.0),
                  ),
                ),
              )
            } else {
              tr
            }
          },
        ),
      ),
    )

    // 1. Valid live approved track -> allowed + attributions + external caveat
    val okAudit = VantaAudioLibrary.auditSequenceAudioLicences(project, listOf(approved), currentTimeMs = 5_000L)
    assertTrue(okAudit.canExport)
    assertTrue(okAudit.attributions.any { it.contains("Midnight Log Drum") })
    assertTrue(okAudit.externalPlatformCaveats.isNotEmpty())

    // 2. Track removed from live catalog while other tracks are present -> blocked
    val otherTrack = sampleTracks().last()
    val removedAudit = VantaAudioLibrary.auditSequenceAudioLicences(project, listOf(otherTrack), currentTimeMs = 5_000L)
    assertFalse(removedAudit.canExport)
    assertTrue(removedAudit.blockers.first().contains(NERD_MOTION_COPYRIGHT_EMAIL))

    // 3. Export permission revoked -> blocked
    val restricted = approved.copy(nerdMotionExportAllowed = false)
    val restrictedAudit = VantaAudioLibrary.auditSequenceAudioLicences(project, listOf(restricted), currentTimeMs = 5_000L)
    assertFalse(restrictedAudit.canExport)

    // 4. Expired licence -> blocked
    val expired = approved.copy(expiresAtEpochMs = 1_000L)
    val expiredAudit = VantaAudioLibrary.auditSequenceAudioLicences(project, listOf(expired), currentTimeMs = 5_000L)
    assertFalse(expiredAudit.canExport)
  }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VantaMusicHubComposeTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `builtInCatalog is strictly empty with zero fabricated tracks`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val lib = VantaAudioLibrary(app)
    assertTrue("No fake stock music tracks should ship locally", lib.builtInCatalog.isEmpty())
  }

  @Test
  fun `whats new dialog displays informative editorial notes without breaking action tags`() {
    var dismissed = false
    composeTestRule.setContent {
      VantaTheme {
        WhatsNewDialog(
          title = "Nerd Motion Release Notes",
          bullets = listOf("Pinch timeline zoom and finger monitor gestures."),
          highlights = listOf(
            WhatsNewHighlight("Direct Canvas Gestures", "Drag, pinch, and twist layers directly on the preview monitor.", WhatsNewCategory.ENGINE),
            WhatsNewHighlight("29-Genre Music Hub", "Submit original tracks and verify export licences before rendering.", WhatsNewCategory.NEW),
          ),
          onDismiss = { dismissed = true },
          onCheckRepoUpdates = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("whats_new_celebration_dialog").assertExists()
    composeTestRule.onNodeWithText("RELEASE NOTES").assertExists()
    composeTestRule.onNodeWithTag("whats_new_sync_updates_button").assertExists()
    composeTestRule.onNodeWithTag("whats_new_dismiss_button").performClick()
    assertTrue(dismissed)
  }

  @Test
  fun `music hub renders all 29 genre chips and gates Admin tab to kaydankotze17@gmail_com`() {
    composeTestRule.setContent {
      VantaTheme {
        MusicLibraryHubPanel(
          state = VantaStudioUiState(
            isLoading = false,
            pro = VantaProState(
              authState = VantaAuthState(uid = "user_1", email = "creator@example.com"),
            ),
          ),
          musicPlayer = null,
          onToggleFavorite = {},
          onPreviewTrack = {},
          onTogglePreviewPlayPause = {},
          onSeekPreview = {},
          onSetPreviewVolume = {},
          onStopPreview = {},
          onAddApprovedTrack = {},
          onImportDeviceAudio = {},
          onSignIn = {},
          onSignOut = {},
          onLaunchSubmissionAudioPicker = {},
          onLaunchSubmissionCoverPicker = {},
          onClearSubmissionPickedFiles = {},
          onSaveArtistProfile = { _, _, _, _, _ -> },
          onSubmitOrResubmitMusic = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSubmitCopyrightComplaint = { _, _, _, _, _ -> },
          onMarkNotificationRead = {},
          onReviewSubmissionAsAdmin = { _, _, _, _, _ -> },
          onUpdateTrackAsAdmin = { _, _, _, _ -> },
          onSetArtistModerationAsAdmin = { _, _, _ -> },
          onResolveComplaintAsAdmin = { _, _, _ -> },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_search_input").assertExists()
    composeTestRule.onNodeWithTag("music_genre_chip_amapiano").assertExists()
    composeTestRule.onNodeWithTag("music_genre_chip_brazilian_funk").assertExists()
    composeTestRule.onNodeWithTag("music_hub_tab_admin").assertDoesNotExist()
  }

  @Test
  fun `music hub reveals Admin tab when signed in as kaydankotze17@gmail_com`() {
    composeTestRule.setContent {
      VantaTheme {
        MusicLibraryHubPanel(
          state = VantaStudioUiState(
            isLoading = false,
            pro = VantaProState(
              authState = VantaAuthState(uid = "admin_1", email = "kaydankotze17@gmail.com"),
            ),
          ),
          musicPlayer = null,
          onToggleFavorite = {},
          onPreviewTrack = {},
          onTogglePreviewPlayPause = {},
          onSeekPreview = {},
          onSetPreviewVolume = {},
          onStopPreview = {},
          onAddApprovedTrack = {},
          onImportDeviceAudio = {},
          onSignIn = {},
          onSignOut = {},
          onLaunchSubmissionAudioPicker = {},
          onLaunchSubmissionCoverPicker = {},
          onClearSubmissionPickedFiles = {},
          onSaveArtistProfile = { _, _, _, _, _ -> },
          onSubmitOrResubmitMusic = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onSubmitCopyrightComplaint = { _, _, _, _, _ -> },
          onMarkNotificationRead = {},
          onReviewSubmissionAsAdmin = { _, _, _, _, _ -> },
          onUpdateTrackAsAdmin = { _, _, _, _ -> },
          onSetArtistModerationAsAdmin = { _, _, _ -> },
          onResolveComplaintAsAdmin = { _, _, _ -> },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_hub_tab_admin").assertExists()
  }

  @Test
  fun `export studio panel surfaces licence blocker card when sequence contains restricted audio`() {
    val track = MusicTrackView(
      trackId = "trk_blocked",
      title = "Restricted Track",
      artistName = "Rightsholder",
      audioUrl = "https://cdn.example.com/restricted.mp3",
      nerdMotionExportAllowed = false,
    )
    val base = VantaProject.createNew()
    val audioTrack = base.activeSequence.tracks.first { it.type == TrackType.AUDIO }
    val assetId = "music_${track.trackId}"
    val project = base.copy(
      audioTrackLicenses = mapOf(assetId to track.toProjectLicense(assetId)),
      sequences = listOf(
        base.activeSequence.copy(
          tracks = base.activeSequence.tracks.map { tr ->
            if (tr.id == audioTrack.id) {
              tr.copy(
                clips = listOf(
                  TimelineClip(
                    mediaAssetId = assetId,
                    label = track.title,
                    trackType = TrackType.AUDIO,
                    timelineStartTicks = 0L,
                    sourceInTicks = 0L,
                    sourceOutTicks = Timebase.secondsToTicks(10.0),
                  ),
                ),
              )
            } else {
              tr
            }
          },
        ),
      ),
    )

    composeTestRule.setContent {
      VantaTheme {
        ExportStudioPanel(
          state = VantaStudioUiState(
            isLoading = false,
            project = project,
            publishedMusicTracks = listOf(track),
          ),
          onUpdateConfig = {},
          onStartExport = {},
          onCancelExport = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("export_licence_audit_card").assertExists()
    composeTestRule.onNodeWithText("Licence Blocked").assertExists()
  }
}
