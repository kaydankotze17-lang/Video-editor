package com.example.vanta.core.model

import java.util.Locale

const val MAX_AUDIO_SUBMISSION_BYTES: Long = 25L * 1024L * 1024L
const val MAX_COVER_IMAGE_BYTES: Long = 5L * 1024L * 1024L
const val NERD_MOTION_COPYRIGHT_EMAIL: String = "nerds.team11@gmail.com"
const val DEFAULT_EXTERNAL_PLATFORM_NOTICE: String =
  "Permission to export inside Nerd Motion does NOT automatically authorize monetized uploads or third-party claims on YouTube, TikTok, Instagram, or paid advertisements unless explicitly granted by the rights holder."

enum class MusicGenre(val label: String) {
  PHONK("Phonk"),
  BRAZILIAN_FUNK("Brazilian Funk"),
  HIP_HOP("Hip-Hop"),
  RAP("Rap"),
  TRAP("Trap"),
  DRILL("Drill"),
  RNB("R&B"),
  POP("Pop"),
  ELECTRONIC("Electronic"),
  EDM("EDM"),
  HOUSE("House"),
  TECHNO("Techno"),
  DUBSTEP("Dubstep"),
  DNB("DnB"),
  ROCK("Rock"),
  METAL("Metal"),
  INDIE("Indie"),
  LO_FI("Lo-fi"),
  JAZZ("Jazz"),
  CLASSICAL("Classical"),
  CINEMATIC("Cinematic"),
  AMBIENT("Ambient"),
  AFROBEAT("Afrobeat"),
  AMAPIANO("Amapiano"),
  KWAITO("Kwaito"),
  GOSPEL("Gospel"),
  REGGAE("Reggae"),
  DANCEHALL("Dancehall"),
  OTHER("Other");

  companion object {
    fun fromKey(raw: String?): MusicGenre {
      if (raw.isNullOrBlank()) return OTHER
      val normalized = raw.trim().lowercase(Locale.US)
      return entries.firstOrNull {
        it.name.lowercase(Locale.US) == normalized ||
          it.label.lowercase(Locale.US) == normalized
      } ?: OTHER
    }
  }
}

enum class MusicMood(val label: String) {
  ALL("All Moods"),
  ENERGETIC("Energetic"),
  DARK("Dark"),
  CHILL("Chill"),
  EPIC("Epic"),
  MELANCHOLIC("Melancholic"),
  UPLIFTING("Uplifting"),
  AGGRESSIVE("Aggressive"),
  ROMANTIC("Romantic"),
  DREAMY("Dreamy");

  companion object {
    fun fromKey(raw: String?): MusicMood {
      if (raw.isNullOrBlank()) return ALL
      val normalized = raw.trim().lowercase(Locale.US)
      return entries.firstOrNull {
        it.name.lowercase(Locale.US) == normalized ||
          it.label.lowercase(Locale.US) == normalized
      } ?: ALL
    }
  }
}

enum class MusicEnergy(val label: String) {
  ALL("Any Energy"),
  LOW("Low"),
  MEDIUM("Medium"),
  HIGH("High"),
  INTENSE("Intense");

  companion object {
    fun fromKey(raw: String?): MusicEnergy {
      if (raw.isNullOrBlank()) return ALL
      val normalized = raw.trim().lowercase(Locale.US)
      return entries.firstOrNull {
        it.name.lowercase(Locale.US) == normalized ||
          it.label.lowercase(Locale.US) == normalized
      } ?: ALL
    }
  }
}

enum class MusicDiscoverySection(val label: String, val subtitle: String) {
  TRENDING("Trending", "Tracks gaining verified listener plays and saves"),
  RECENTLY_ADDED("Recently Added", "Latest approved releases in the library"),
  MOST_USED("Most Used", "Sorted by genuine timeline additions"),
  FEATURED_ARTISTS("Featured Artists", "Verified independent creators and labels"),
  RECOMMENDED("Recommended", "Matched to your selected genre and energy"),
  NEW_RELEASES("New Releases", "Recently published tracks"),
  EDITORS_PICKS("Editor's Picks", "Curated by the Nerd Motion team"),
  GENRE_COLLECTIONS("Genre Collections", "Browse across all 29 supported styles"),
  GAMING_EDITS("Music for Gaming Edits", "High-energy beats, phonk, drum & bass, and EDM"),
  CINEMATIC_EDITS("Music for Cinematic Edits", "Orchestral, ambient, and atmospheric scores"),
  AMVS("Music for AMVs", "Fast tempo cuts, rock, metal, electronic, and phonk"),
  SOCIAL_MEDIA("Music for Social Media Videos", "Short-form loops, pop, hip-hop, R&B, and lo-fi"),
}

enum class MusicSubmissionStatus(val label: String, val badgeText: String) {
  RECEIVED("Received", "Received"),
  UNDER_REVIEW("Under Review", "Under Review"),
  NEEDS_CHANGES("Needs Changes", "Needs Changes"),
  APPROVED("Approved", "Approved"),
  REJECTED("Rejected", "Rejected"),
  REMOVED("Removed", "Removed");

  companion object {
    fun fromKey(raw: String?): MusicSubmissionStatus {
      if (raw.isNullOrBlank()) return RECEIVED
      val normalized = raw.trim().lowercase(Locale.US)
      return entries.firstOrNull {
        it.name.lowercase(Locale.US) == normalized ||
          it.label.lowercase(Locale.US) == normalized
      } ?: RECEIVED
    }
  }
}

data class ProjectAudioLicenseInfo(
  val assetId: String,
  val trackId: String,
  val title: String,
  val artistName: String,
  val artistId: String = "",
  val personalNonCommercialAllowed: Boolean = true,
  val commercialAllowed: Boolean = false,
  val nerdMotionExportAllowed: Boolean = true,
  val externalPlatformNotes: String = DEFAULT_EXTERNAL_PLATFORM_NOTICE,
  val attributionRequired: Boolean = true,
  val attributionText: String = "",
  val licenceSummary: String = "",
  val copyrightOwnershipStatement: String =
    "Copyright remains solely with the artist or rights holder. Adding to Nerd Motion does not transfer ownership.",
  val status: String = MusicSubmissionStatus.APPROVED.name,
  val expiresAtEpochMs: Long? = null,
)

data class ExportLicenceAuditResult(
  val canExport: Boolean,
  val blockers: List<String> = emptyList(),
  val attributions: List<String> = emptyList(),
  val externalPlatformCaveats: List<String> = emptyList(),
)

data class MusicFilterQuery(
  val searchText: String = "",
  val genre: MusicGenre? = null,
  val mood: MusicMood = MusicMood.ALL,
  val energy: MusicEnergy = MusicEnergy.ALL,
  val minBpm: Int? = null,
  val maxBpm: Int? = null,
  val commercialOnly: Boolean = false,
  val noAttributionOnly: Boolean = false,
)

data class MusicTrackView(
  val trackId: String,
  val title: String,
  val artistName: String,
  val artistId: String = "",
  val producerName: String = "",
  val genre: MusicGenre = MusicGenre.OTHER,
  val subgenre: String = "",
  val tags: List<String> = emptyList(),
  val mood: MusicMood = MusicMood.ALL,
  val energy: MusicEnergy = MusicEnergy.MEDIUM,
  val bpm: Int? = null,
  val durationMs: Long = 0L,
  val audioUrl: String = "",
  val coverArtUrl: String = "",
  val description: String = "",
  val status: MusicSubmissionStatus = MusicSubmissionStatus.APPROVED,
  val personalNonCommercialAllowed: Boolean = true,
  val commercialAllowed: Boolean = false,
  val nerdMotionExportAllowed: Boolean = true,
  val externalPlatformNotes: String = DEFAULT_EXTERNAL_PLATFORM_NOTICE,
  val attributionRequired: Boolean = true,
  val attributionText: String = "",
  val licenceSummary: String = "",
  val expiresAtEpochMs: Long? = null,
  val editorsPick: Boolean = false,
  val discoveryCollections: List<String> = emptyList(),
  val playCount: Long = 0L,
  val usageCount: Long = 0L,
  val favoriteCount: Long = 0L,
  val publishedAtMs: Long = 0L,
) {
  fun matches(query: MusicFilterQuery): Boolean {
    if (status != MusicSubmissionStatus.APPROVED) return false
    if (query.genre != null && genre != query.genre) return false
    if (query.mood != MusicMood.ALL && mood != query.mood) return false
    if (query.energy != MusicEnergy.ALL && energy != query.energy) return false
    if (query.commercialOnly && !commercialAllowed) return false
    if (query.noAttributionOnly && attributionRequired) return false
    if (query.minBpm != null && (bpm == null || bpm < query.minBpm)) return false
    if (query.maxBpm != null && (bpm == null || bpm > query.maxBpm)) return false

    val q = query.searchText.trim().lowercase(Locale.US)
    if (q.isEmpty()) return true
    val bpmDigits = bpm?.toString().orEmpty()
    val searchableFields = listOf(
      title,
      artistName,
      producerName,
      genre.label,
      subgenre,
      mood.label,
      energy.label,
      bpmDigits,
      if (bpmDigits.isNotEmpty()) "$bpmDigits bpm" else "",
    ) + tags
    return searchableFields.any { it.lowercase(Locale.US).contains(q) }
  }

  fun toProjectLicense(assetId: String): ProjectAudioLicenseInfo {
    val credit = attributionText.ifBlank {
      buildString {
        append("Music: \"$title\" by $artistName")
        if (producerName.isNotBlank() && !producerName.equals(artistName, ignoreCase = true)) {
          append(" (Prod. $producerName)")
        }
      }
    }
    val summary = licenceSummary.ifBlank {
      buildString {
        if (personalNonCommercialAllowed) append("Personal/Non-commercial edits allowed. ")
        append(if (commercialAllowed) "Commercial edits allowed. " else "Commercial use restricted. ")
        append(if (attributionRequired) "Credit required." else "No attribution required.")
      }.trim()
    }
    return ProjectAudioLicenseInfo(
      assetId = assetId,
      trackId = trackId,
      title = title,
      artistName = artistName,
      artistId = artistId,
      personalNonCommercialAllowed = personalNonCommercialAllowed,
      commercialAllowed = commercialAllowed,
      nerdMotionExportAllowed = nerdMotionExportAllowed,
      externalPlatformNotes = externalPlatformNotes.ifBlank { DEFAULT_EXTERNAL_PLATFORM_NOTICE },
      attributionRequired = attributionRequired,
      attributionText = credit,
      licenceSummary = summary,
      status = status.name,
      expiresAtEpochMs = expiresAtEpochMs,
    )
  }
}

object MusicDiscoveryEngine {
  /**
   * Computes authentic discovery sections strictly from available tracks without
   * fabricating play counts, usages, or placeholder tracks.
   */
  fun tracksForSection(
    section: MusicDiscoverySection,
    tracks: List<MusicTrackView>,
    preferredGenre: MusicGenre? = null,
    recentlyPlayedIds: List<String> = emptyList(),
  ): List<MusicTrackView> {
    val approved = tracks.filter { it.status == MusicSubmissionStatus.APPROVED }
    if (approved.isEmpty()) return emptyList()
    return when (section) {
      MusicDiscoverySection.TRENDING -> approved
        .filter { it.usageCount > 0L || it.favoriteCount > 0L || it.playCount > 0L }
        .sortedByDescending { it.usageCount * 3L + it.favoriteCount * 2L + it.playCount }
      MusicDiscoverySection.RECENTLY_ADDED,
      MusicDiscoverySection.NEW_RELEASES -> approved.sortedByDescending { it.publishedAtMs }
      MusicDiscoverySection.MOST_USED -> approved
        .filter { it.usageCount > 0L }
        .sortedByDescending { it.usageCount }
      MusicDiscoverySection.EDITORS_PICKS -> approved.filter { it.editorsPick }
      MusicDiscoverySection.FEATURED_ARTISTS -> approved
        .filter { it.artistId.isNotBlank() }
        .distinctBy { it.artistId.ifBlank { it.artistName } }
      MusicDiscoverySection.RECOMMENDED -> {
        val recentGenres = approved.filter { it.trackId in recentlyPlayedIds }.map { it.genre }.toSet()
        val targetGenres = buildSet {
          if (preferredGenre != null) add(preferredGenre)
          addAll(recentGenres)
        }
        if (targetGenres.isEmpty()) {
          approved.sortedByDescending { it.publishedAtMs }
        } else {
          val matched = approved.filter { it.genre in targetGenres }
          matched.ifEmpty { approved }.sortedByDescending { it.publishedAtMs }
        }
      }
      MusicDiscoverySection.GENRE_COLLECTIONS -> approved.sortedBy { it.genre.label }
      MusicDiscoverySection.GAMING_EDITS -> approved.filter {
        "GAMING_EDITS" in it.discoveryCollections ||
          it.genre in setOf(
            MusicGenre.PHONK, MusicGenre.EDM, MusicGenre.DUBSTEP,
            MusicGenre.DNB, MusicGenre.TRAP, MusicGenre.BRAZILIAN_FUNK,
          ) || it.energy in setOf(MusicEnergy.HIGH, MusicEnergy.INTENSE)
      }
      MusicDiscoverySection.CINEMATIC_EDITS -> approved.filter {
        "CINEMATIC_EDITS" in it.discoveryCollections ||
          it.genre in setOf(MusicGenre.CINEMATIC, MusicGenre.AMBIENT, MusicGenre.CLASSICAL) ||
          it.mood == MusicMood.EPIC
      }
      MusicDiscoverySection.AMVS -> approved.filter {
        "AMVS" in it.discoveryCollections ||
          it.genre in setOf(
            MusicGenre.PHONK, MusicGenre.ROCK, MusicGenre.METAL,
            MusicGenre.ELECTRONIC, MusicGenre.DRILL, MusicGenre.TRAP,
          )
      }
      MusicDiscoverySection.SOCIAL_MEDIA -> approved.filter {
        "SOCIAL_MEDIA" in it.discoveryCollections ||
          it.genre in setOf(
            MusicGenre.POP, MusicGenre.HIP_HOP, MusicGenre.RNB,
            MusicGenre.LO_FI, MusicGenre.AFROBEAT, MusicGenre.AMAPIANO,
            MusicGenre.DANCEHALL, MusicGenre.BRAZILIAN_FUNK,
          )
      }
    }
  }
}
