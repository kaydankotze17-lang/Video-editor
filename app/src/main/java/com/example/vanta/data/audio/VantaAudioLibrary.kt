package com.example.vanta.data.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.vanta.core.model.ExportLicenceAuditResult
import com.example.vanta.core.model.MAX_AUDIO_SUBMISSION_BYTES
import com.example.vanta.core.model.MAX_COVER_IMAGE_BYTES
import com.example.vanta.core.model.MediaAsset
import com.example.vanta.core.model.MediaType
import com.example.vanta.core.model.MusicSubmissionStatus
import com.example.vanta.core.model.MusicTrackView
import com.example.vanta.core.model.NERD_MOTION_COPYRIGHT_EMAIL
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

enum class VantaAudioCategory(val label: String) {
  ALL("All"),
  PHONK("Phonk"),
  TRAP("Trap"),
  CINEMATIC("Cinematic"),
  SFX_IMPACTS("Impacts"),
  SFX_WHOOSHES("Whooshes"),
  SFX_RISERS("Risers"),
  SFX_GLITCH("Glitch"),
  AMBIENT("Ambient"),
}

data class VantaLibraryTrack(
  val id: String,
  val title: String,
  val artist: String,
  val category: VantaAudioCategory,
  val bpm: Int,
  val durationMs: Long,
  val licenseNotice: String,
  val isSfx: Boolean,
  val fileName: String,
  val audioUrl: String = "",
  val isFavorite: Boolean = false,
)

data class ValidatedSubmissionMedia(
  val isValid: Boolean,
  val displayName: String = "",
  val mimeType: String = "",
  val sizeBytes: Long = 0L,
  val durationMs: Long = 0L,
  val errorMessage: String? = null,
)

/**
 * Manages verified music assets, local audio submission validation, cover art validation,
 * remote caching for timeline editing, and pre-export licensing audits.
 *
 * Does not ship fabricated built-in music tracks or fake royalty-free placeholders.
 */
class VantaAudioLibrary(private val context: Context) {

  private val musicCacheDir = File(context.filesDir, "vanta_music_cache").apply { mkdirs() }

  // Strictly empty by default: all music tracks come from verified Firestore artist submissions
  // or audio explicitly imported by the user from their own device.
  val builtInCatalog: List<VantaLibraryTrack> = emptyList()

  suspend fun materializeAsset(track: VantaLibraryTrack): MediaAsset = withContext(Dispatchers.IO) {
    val cachedFile = File(musicCacheDir, track.fileName.ifBlank { "${track.id}.audio" })
    if (track.audioUrl.startsWith("https://", ignoreCase = true) && !cachedFile.exists()) {
      downloadToCache(track.audioUrl, cachedFile)
    }
    val uriStr = if (cachedFile.exists() && cachedFile.length() > 0L) {
      Uri.fromFile(cachedFile).toString()
    } else {
      track.audioUrl
    }
    MediaAsset(
      id = "music_${track.id}",
      displayName = track.title,
      uriString = uriStr,
      mimeType = "audio/mpeg",
      type = MediaType.AUDIO,
      durationTicks = Timebase.millisToTicks(track.durationMs.coerceAtLeast(1000L)),
      hasAudio = true,
      fileSizeBytes = if (cachedFile.exists()) cachedFile.length() else 0L,
    )
  }

  suspend fun materializeApprovedMusicTrack(track: MusicTrackView): Result<MediaAsset> =
    withContext(Dispatchers.IO) {
      if (track.status != MusicSubmissionStatus.APPROVED || !track.nerdMotionExportAllowed) {
        return@withContext Result.failure(
          IllegalStateException("Track '${track.title}' is not currently permitted for timeline use."),
        )
      }
      val urlStr = track.audioUrl.trim()
      if (urlStr.isBlank()) {
        return@withContext Result.failure(IllegalStateException("Audio source URL is missing for '${track.title}'."))
      }

      val resolvedUri: String
      var fileSize = 0L
      if (urlStr.startsWith("content://", ignoreCase = true) || urlStr.startsWith("file://", ignoreCase = true)) {
        resolvedUri = urlStr
      } else {
        val ext = guessExtensionFromUrl(urlStr)
        val safeName = track.trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_") + "." + ext
        val cachedFile = File(musicCacheDir, safeName)
        if (!cachedFile.exists() || cachedFile.length() == 0L) {
          val ok = downloadToCache(urlStr, cachedFile)
          if (!ok) {
            // Fall back to direct HTTPS URI for Media3 playback if offline cache fetch fails
            return@withContext Result.success(
              MediaAsset(
                id = "music_${track.trackId}",
                displayName = "${track.title} — ${track.artistName}",
                uriString = urlStr,
                mimeType = mimeForExt(ext),
                type = MediaType.AUDIO,
                durationTicks = Timebase.millisToTicks(track.durationMs.coerceAtLeast(1000L)),
                hasAudio = true,
                fileSizeBytes = 0L,
              ),
            )
          }
        }
        fileSize = cachedFile.length()
        resolvedUri = Uri.fromFile(cachedFile).toString()
      }

      Result.success(
        MediaAsset(
          id = "music_${track.trackId}",
          displayName = "${track.title} — ${track.artistName}",
          uriString = resolvedUri,
          mimeType = mimeForExt(guessExtensionFromUrl(urlStr)),
          type = MediaType.AUDIO,
          durationTicks = Timebase.millisToTicks(track.durationMs.coerceAtLeast(1000L)),
          hasAudio = true,
          fileSizeBytes = fileSize,
        ),
      )
    }

  suspend fun validateAudioSubmissionUri(uri: Uri): ValidatedSubmissionMedia = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri).orEmpty()
    var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "audio_track"
    var sizeBytes = 0L

    runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
          val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0 && !c.isNull(nameIdx)) displayName = c.getString(nameIdx)
          if (sizeIdx >= 0 && !c.isNull(sizeIdx)) sizeBytes = c.getLong(sizeIdx)
        }
      }
    }

    val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
    val allowedExtensions = setOf("mp3", "wav", "m4a", "aac", "flac", "ogg", "opus")
    val mimeOk = mime.startsWith("audio/", ignoreCase = true) || ext in allowedExtensions
    if (!mimeOk) {
      return@withContext ValidatedSubmissionMedia(
        isValid = false,
        displayName = displayName,
        mimeType = mime,
        errorMessage = "Unsupported file type. Select an audio file (MP3, WAV, M4A, AAC, FLAC, OGG, or OPUS).",
      )
    }
    if (sizeBytes <= 0L) {
      sizeBytes = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
      }.getOrDefault(0L)
    }
    if (sizeBytes <= 0L) {
      return@withContext ValidatedSubmissionMedia(
        isValid = false,
        displayName = displayName,
        mimeType = mime,
        errorMessage = "Selected audio file is empty or unreadable.",
      )
    }
    if (sizeBytes > MAX_AUDIO_SUBMISSION_BYTES) {
      return@withContext ValidatedSubmissionMedia(
        isValid = false,
        displayName = displayName,
        mimeType = mime,
        sizeBytes = sizeBytes,
        errorMessage = "Audio file exceeds the 25 MB submission limit.",
      )
    }

    var durationMs = 0L
    runCatching {
      val mmr = MediaMetadataRetriever()
      mmr.setDataSource(context, uri)
      durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
      mmr.release()
    }

    ValidatedSubmissionMedia(
      isValid = true,
      displayName = displayName,
      mimeType = mime.ifBlank { mimeForExt(ext) },
      sizeBytes = sizeBytes,
      durationMs = durationMs,
    )
  }

  suspend fun validateCoverImageUri(uri: Uri): ValidatedSubmissionMedia = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri).orEmpty()
    var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "cover_art"
    var sizeBytes = 0L

    runCatching {
      resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
          val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0 && !c.isNull(nameIdx)) displayName = c.getString(nameIdx)
          if (sizeIdx >= 0 && !c.isNull(sizeIdx)) sizeBytes = c.getLong(sizeIdx)
        }
      }
    }

    val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
    val imageOk = mime.startsWith("image/", ignoreCase = true) || ext in setOf("jpg", "jpeg", "png", "webp")
    if (!imageOk) {
      return@withContext ValidatedSubmissionMedia(
        isValid = false,
        displayName = displayName,
        mimeType = mime,
        errorMessage = "Cover artwork must be a JPG, PNG, or WebP image.",
      )
    }
    if (sizeBytes > MAX_COVER_IMAGE_BYTES) {
      return@withContext ValidatedSubmissionMedia(
        isValid = false,
        displayName = displayName,
        mimeType = mime,
        sizeBytes = sizeBytes,
        errorMessage = "Cover image exceeds the 5 MB limit.",
      )
    }
    ValidatedSubmissionMedia(
      isValid = true,
      displayName = displayName,
      mimeType = mime,
      sizeBytes = sizeBytes,
    )
  }

  private fun downloadToCache(urlString: String, target: File): Boolean {
    return runCatching {
      val url = URL(urlString)
      val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 15000
        instanceFollowRedirects = true
      }
      if (conn.responseCode !in 200..299) {
        conn.disconnect()
        return false
      }
      val temp = File(target.parentFile, "${target.name}.part")
      conn.inputStream.use { input ->
        FileOutputStream(temp).use { output ->
          val buffer = ByteArray(16 * 1024)
          var total = 0L
          while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_AUDIO_SUBMISSION_BYTES) {
              temp.delete()
              conn.disconnect()
              return false
            }
            output.write(buffer, 0, read)
          }
        }
      }
      conn.disconnect()
      if (temp.length() > 0L) {
        temp.renameTo(target)
        true
      } else {
        temp.delete()
        false
      }
    }.getOrDefault(false)
  }

  companion object {
    fun isValidHttpsUrl(url: String): Boolean {
      val trimmed = url.trim()
      if (!trimmed.startsWith("https://", ignoreCase = true) || trimmed.length > 512) return false
      val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
      return parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
    }

    /**
     * Audits every audio clip present in the active sequence against stored project licences
     * and the latest live catalog state from Firestore. Blocks export cleanly when a track is
     * removed, copyright-restricted, expired, or lacks Nerd Motion export permission.
     */
    fun auditSequenceAudioLicences(
      project: VantaProject,
      liveTracks: List<MusicTrackView>,
      currentTimeMs: Long = System.currentTimeMillis(),
    ): ExportLicenceAuditResult {
      val activeClips = project.activeSequence.tracks
        .filter { !it.isMuted }
        .flatMap { it.clips }
        .filter { it.isEnabled }

      if (activeClips.isEmpty()) {
        return ExportLicenceAuditResult(canExport = true)
      }

      val liveById = liveTracks.associateBy { it.trackId }
      val usedAssetIds = activeClips.map { it.mediaAssetId }.distinct()
      val blockers = mutableListOf<String>()
      val attributions = mutableListOf<String>()
      val caveats = mutableListOf<String>()

      usedAssetIds.forEach { assetId ->
        val storedLic = project.audioTrackLicenses[assetId]
        val inferredTrackId = storedLic?.trackId
          ?: if (assetId.startsWith("music_")) assetId.removePrefix("music_") else ""
        if (storedLic == null && inferredTrackId.isBlank()) return@forEach

        val liveTrack = if (inferredTrackId.isNotBlank()) liveById[inferredTrackId] else null
        val trackTitle = liveTrack?.title ?: storedLic?.title ?: assetId
        val artistName = liveTrack?.artistName ?: storedLic?.artistName.orEmpty()

        // If live catalog has loaded tracks and this track was removed/rejected/disabled, block export.
        if (liveById.isNotEmpty() && inferredTrackId.isNotBlank()) {
          if (liveTrack == null) {
            blockers += "'$trackTitle' is no longer published or was removed under copyright review. Replace or mute this audio before exporting (Support: $NERD_MOTION_COPYRIGHT_EMAIL)."
            return@forEach
          }
          if (liveTrack.status != MusicSubmissionStatus.APPROVED) {
            blockers += "'$trackTitle' is currently ${liveTrack.status.label} and cannot be exported."
            return@forEach
          }
        }

        val exportAllowed = liveTrack?.nerdMotionExportAllowed ?: storedLic?.nerdMotionExportAllowed ?: false
        val expiresAt = liveTrack?.expiresAtEpochMs ?: storedLic?.expiresAtEpochMs
        val statusStr = liveTrack?.status?.name ?: storedLic?.status ?: MusicSubmissionStatus.APPROVED.name

        if (statusStr != MusicSubmissionStatus.APPROVED.name) {
          blockers += "'$trackTitle' has status $statusStr and is blocked from export."
        } else if (!exportAllowed) {
          blockers += "'$trackTitle' by $artistName does not permit Nerd Motion video export under its current licence."
        } else if (expiresAt != null && expiresAt < currentTimeMs) {
          blockers += "Licence for '$trackTitle' by $artistName has expired. Remove or replace the track to export."
        } else {
          val attrRequired = liveTrack?.attributionRequired ?: storedLic?.attributionRequired ?: false
          val attrText = (liveTrack?.attributionText ?: storedLic?.attributionText).orEmpty()
            .ifBlank { "Music: \"$trackTitle\" by $artistName" }
          if (attrRequired) {
            attributions += attrText
          }
          val extNote = (liveTrack?.externalPlatformNotes ?: storedLic?.externalPlatformNotes).orEmpty()
          if (extNote.isNotBlank() && extNote !in caveats) {
            caveats += extNote
          }
        }
      }

      return ExportLicenceAuditResult(
        canExport = blockers.isEmpty(),
        blockers = blockers.distinct(),
        attributions = attributions.distinct(),
        externalPlatformCaveats = caveats.distinct(),
      )
    }

    private fun guessExtensionFromUrl(url: String): String {
      val path = url.substringBefore('?').lowercase(Locale.US)
      return when {
        path.endsWith(".wav") -> "wav"
        path.endsWith(".m4a") -> "m4a"
        path.endsWith(".aac") -> "aac"
        path.endsWith(".flac") -> "flac"
        path.endsWith(".ogg") -> "ogg"
        path.endsWith(".opus") -> "opus"
        else -> "mp3"
      }
    }

    private fun mimeForExt(ext: String): String = when (ext) {
      "wav" -> "audio/wav"
      "m4a" -> "audio/mp4"
      "aac" -> "audio/aac"
      "flac" -> "audio/flac"
      "ogg" -> "audio/ogg"
      "opus" -> "audio/opus"
      else -> "audio/mpeg"
    }
  }
}
