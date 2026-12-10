package com.example.vanta.data.update

import android.content.Context
import com.example.BuildConfig
import com.example.vanta.core.model.NodeGraphPreset
import com.example.vanta.data.nodes.NodePresetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

enum class WhatsNewCategory(val badge: String) {
  NEW("NEW"),
  ENGINE("ENGINE"),
  FX("FX & LOOKS"),
  PERFORMANCE("60FPS SPEED"),
  POLISH("POLISH"),
}

data class WhatsNewHighlight(
  val title: String,
  val description: String,
  val category: WhatsNewCategory,
)

data class AppUpdateInfo(
  val repoSlug: String,
  val currentBuildNumber: Int,
  val latestBuildNumber: Int,
  val minSupportedBuildNumber: Int = 1,
  val releaseTitle: String,
  val releaseNotes: String,
  val changelogBullets: List<String>,
  val highlights: List<WhatsNewHighlight> = emptyList(),
  val downloadUrl: String,
  val releasePageUrl: String = downloadUrl,
  val apkSizeLabel: String = "",
  val publishedAtLabel: String = "",
  val syncedPresetsCount: Int = 0,
  val isUpdateAvailable: Boolean,
  val isVersionTooOutdated: Boolean = false,
  val lockoutReason: String = "",
)

sealed class UpdateCheckState {
  data object Idle : UpdateCheckState()
  data object Checking : UpdateCheckState()
  data class Ready(val info: AppUpdateInfo) : UpdateCheckState()
  data class Error(val message: String, val repoSlug: String) : UpdateCheckState()
}

data class InAppUpdateSyncOutcome(
  val checkState: UpdateCheckState,
  val syncedPresets: List<NodeGraphPreset> = emptyList(),
)

data class RemoteManifestMeta(
  val presets: List<NodeGraphPreset> = emptyList(),
  val minSupportedBuildNumber: Int? = null,
  val forceUpdate: Boolean = false,
  val lockoutReason: String? = null,
  val highlights: List<WhatsNewHighlight> = emptyList(),
)

data class VersionRequirementResult(
  val effectiveMinBuildNumber: Int,
  val isVersionTooOutdated: Boolean,
  val reason: String,
)

class GitHubUpdateChecker(context: Context) {

  private val prefs = context.getSharedPreferences("vanta_update_prefs", Context.MODE_PRIVATE)

  fun getConfiguredRepo(): String {
    val saved = prefs.getString(KEY_REPO_SLUG, null)?.trim().orEmpty()
    if (saved.isNotEmpty()) return saved
    return BuildConfig.GITHUB_REPO.trim()
  }

  fun saveConfiguredRepo(rawInput: String): String {
    val normalized = normalizeRepoSlug(rawInput)
    prefs.edit().putString(KEY_REPO_SLUG, normalized).apply()
    return normalized
  }

  fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

  fun shouldShowWhatsNewOnLaunch(): Boolean {
    val lastSeen = prefs.getInt(KEY_LAST_SEEN_BUILD, 0)
    return BuildConfig.VERSION_CODE > lastSeen
  }

  fun markWhatsNewSeen(buildNumber: Int = BuildConfig.VERSION_CODE) {
    prefs.edit().putInt(KEY_LAST_SEEN_BUILD, buildNumber).apply()
  }

  fun shouldPromptForUpdateBuild(latestBuildNumber: Int): Boolean {
    if (latestBuildNumber <= currentVersionCode()) return false
    val dismissedBuild = prefs.getInt(KEY_DISMISSED_UPDATE_BUILD, 0)
    return latestBuildNumber > dismissedBuild
  }

  fun dismissUpdatePromptForBuild(latestBuildNumber: Int) {
    prefs.edit().putInt(KEY_DISMISSED_UPDATE_BUILD, latestBuildNumber).apply()
  }

  fun saveLatestFetchedNotes(notes: List<String>) {
    if (notes.isEmpty()) return
    val arr = JSONArray()
    notes.forEach { arr.put(it) }
    prefs.edit().putString(KEY_LAST_RELEASE_NOTES, arr.toString()).apply()
  }

  fun getWhatsNewNotes(): List<String> {
    val saved = prefs.getString(KEY_LAST_RELEASE_NOTES, null)
    if (!saved.isNullOrBlank()) {
      runCatching {
        val arr = JSONArray(saved)
        val list = buildList {
          for (i in 0 until arr.length()) {
            val item = arr.optString(i).trim()
            if (item.isNotEmpty()) add(item)
          }
        }
        if (list.isNotEmpty()) return list
      }
    }
    return defaultChangelogBullets()
  }

  fun getWhatsNewHighlights(overrideBullets: List<String>? = null): List<WhatsNewHighlight> {
    val bullets = overrideBullets?.takeIf { it.isNotEmpty() } ?: getWhatsNewNotes()
    return parseWhatsNewHighlights(bullets)
  }

  fun getCachedLockoutInfoIfOutdated(currentBuild: Int = currentVersionCode()): AppUpdateInfo? {
    val cachedMin = prefs.getInt(KEY_CACHED_MIN_BUILD, 1)
    if (currentBuild >= cachedMin) {
      if (cachedMin > 1) {
        clearCachedLockout()
      }
      return null
    }
    val slug = getConfiguredRepo().ifBlank { "github" }
    val cachedLatest = prefs.getInt(KEY_CACHED_LATEST_BUILD, cachedMin).coerceAtLeast(cachedMin)
    val cachedUrl = prefs.getString(KEY_CACHED_DOWNLOAD_URL, null)
      ?.takeIf { it.isNotBlank() }
      ?: if (slug.contains("/")) "https://github.com/$slug/releases/latest" else "https://github.com"
    val cachedTitle = prefs.getString(KEY_CACHED_RELEASE_TITLE, null)
      ?.takeIf { it.isNotBlank() }
      ?: "Nerd Motion Build #$cachedLatest"
    val cachedReason = prefs.getString(KEY_CACHED_LOCKOUT_REASON, null)
      ?.takeIf { it.isNotBlank() }
      ?: "Installed Build #$currentBuild is below the minimum supported Build #$cachedMin."
    val bullets = getWhatsNewNotes()
    return AppUpdateInfo(
      repoSlug = slug,
      currentBuildNumber = currentBuild,
      latestBuildNumber = cachedLatest,
      minSupportedBuildNumber = cachedMin,
      releaseTitle = cachedTitle,
      releaseNotes = cachedReason,
      changelogBullets = bullets,
      highlights = parseWhatsNewHighlights(bullets),
      downloadUrl = cachedUrl,
      releasePageUrl = if (slug.contains("/")) "https://github.com/$slug/releases/latest" else cachedUrl,
      isUpdateAvailable = true,
      isVersionTooOutdated = true,
      lockoutReason = cachedReason,
    )
  }

  fun cacheLockoutIfNeeded(info: AppUpdateInfo) {
    if (info.isVersionTooOutdated) {
      prefs.edit()
        .putInt(KEY_CACHED_MIN_BUILD, info.minSupportedBuildNumber)
        .putInt(KEY_CACHED_LATEST_BUILD, info.latestBuildNumber)
        .putString(KEY_CACHED_DOWNLOAD_URL, info.downloadUrl)
        .putString(KEY_CACHED_RELEASE_TITLE, info.releaseTitle)
        .putString(KEY_CACHED_LOCKOUT_REASON, info.lockoutReason)
        .apply()
    } else {
      clearCachedLockout()
    }
  }

  fun clearCachedLockout() {
    prefs.edit()
      .remove(KEY_CACHED_MIN_BUILD)
      .remove(KEY_CACHED_LATEST_BUILD)
      .remove(KEY_CACHED_DOWNLOAD_URL)
      .remove(KEY_CACHED_RELEASE_TITLE)
      .remove(KEY_CACHED_LOCKOUT_REASON)
      .apply()
  }

  suspend fun checkLatestRelease(overrideRepo: String? = null): UpdateCheckState =
    syncInAppUpdates(overrideRepo).checkState

  /**
   * Syncs latest GitHub release notes, minimum supported build enforcement, and optional
   * pure-JSON preset packs (`vanta-packs.json` / `vanta-update.json`) directly inside VANTA.
   */
  suspend fun syncInAppUpdates(overrideRepo: String? = null): InAppUpdateSyncOutcome = withContext(Dispatchers.IO) {
    val slug = normalizeRepoSlug(overrideRepo ?: getConfiguredRepo())
    if (slug.isEmpty() || !slug.contains("/")) {
      return@withContext InAppUpdateSyncOutcome(
        checkState = UpdateCheckState.Error(
          message = "Set your GitHub repo (owner/repo) once so Nerd Motion can sync updates & release notes automatically.",
          repoSlug = slug,
        ),
      )
    }

    val remoteMeta = fetchOptionalRemoteMeta(slug)
    val syncedPresets = remoteMeta.presets

    runCatching {
      val apiUrl = URL("https://api.github.com/repos/$slug/releases/latest")
      val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "NerdMotion-Android/${BuildConfig.VERSION_NAME}")
      }
      val code = conn.responseCode
      if (code == 404) {
        conn.disconnect()
        return@withContext InAppUpdateSyncOutcome(
          checkState = UpdateCheckState.Error(
            message = "No GitHub Release published yet for $slug. Push a commit so GitHub Actions publishes the latest release.",
            repoSlug = slug,
          ),
          syncedPresets = syncedPresets,
        )
      }
      if (code !in 200..299) {
        conn.disconnect()
        return@withContext InAppUpdateSyncOutcome(
          checkState = UpdateCheckState.Error(
            message = "GitHub returned HTTP $code for $slug.",
            repoSlug = slug,
          ),
          syncedPresets = syncedPresets,
        )
      }

      val raw = conn.inputStream.bufferedReader().use { it.readText() }
      conn.disconnect()

      val json = JSONObject(raw)
      val title = json.optString("name", json.optString("tag_name", "Latest Build"))
      val body = json.optString("body", "")
      val htmlUrl = json.optString("html_url", "https://github.com/$slug/releases")
      val publishedAtRaw = json.optString("published_at", "")

      var apkUrl: String? = null
      var apkSizeBytes: Long = -1L
      val assets = json.optJSONArray("assets")
      if (assets != null) {
        for (i in 0 until assets.length()) {
          val asset = assets.optJSONObject(i) ?: continue
          val name = asset.optString("name", "")
          val dl = asset.optString("browser_download_url", "")
          if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
            apkUrl = dl
            apkSizeBytes = asset.optLong("size", -1L)
            break
          }
        }
      }

      val currentBuild = BuildConfig.VERSION_CODE
      val parsedBuild = parseBuildNumber(title, body)
      val latestBuild = parsedBuild ?: currentBuild
      val isNewer = if (parsedBuild != null) {
        parsedBuild > currentBuild
      } else {
        apkUrl != null && currentBuild <= 1
      }

      val parsedMinBuild = parseMinSupportedBuildNumber(title, body)
      val combinedMinBuild = listOfNotNull(remoteMeta.minSupportedBuildNumber, parsedMinBuild).maxOrNull()
      val forceUpdate = remoteMeta.forceUpdate || hasForceUpdateTag(title, body)

      val reqResult = evaluateVersionRequirement(
        currentBuildNumber = currentBuild,
        latestBuildNumber = latestBuild,
        explicitMinBuild = combinedMinBuild,
        forceUpdateFlag = forceUpdate,
        customReason = remoteMeta.lockoutReason,
      )

      val bullets = parseReleaseNotesBullets(body).ifEmpty { defaultChangelogBullets() }
      saveLatestFetchedNotes(bullets)
      val highlights = remoteMeta.highlights.ifEmpty { parseWhatsNewHighlights(bullets) }

      val info = AppUpdateInfo(
        repoSlug = slug,
        currentBuildNumber = currentBuild,
        latestBuildNumber = latestBuild,
        minSupportedBuildNumber = reqResult.effectiveMinBuildNumber,
        releaseTitle = title,
        releaseNotes = body.ifBlank { "Latest Nerd Motion studio build & preset pack." },
        changelogBullets = bullets,
        highlights = highlights,
        downloadUrl = apkUrl ?: htmlUrl,
        releasePageUrl = htmlUrl,
        apkSizeLabel = formatApkSize(apkSizeBytes),
        publishedAtLabel = publishedAtRaw.take(10),
        syncedPresetsCount = syncedPresets.size,
        isUpdateAvailable = isNewer,
        isVersionTooOutdated = reqResult.isVersionTooOutdated,
        lockoutReason = reqResult.reason,
      )
      cacheLockoutIfNeeded(info)

      InAppUpdateSyncOutcome(
        checkState = UpdateCheckState.Ready(info),
        syncedPresets = syncedPresets,
      )
    }.getOrElse { err ->
      InAppUpdateSyncOutcome(
        checkState = UpdateCheckState.Error(
          message = err.localizedMessage ?: "Network error while checking updates",
          repoSlug = slug,
        ),
        syncedPresets = syncedPresets,
      )
    }
  }

  private fun fetchOptionalRemoteMeta(slug: String): RemoteManifestMeta {
    val packsMeta = fetchManifestFromPath(slug, "vanta-packs.json")
    val updateMeta = fetchManifestFromPath(slug, "vanta-update.json")
    val mergedPresets = (packsMeta.presets + updateMeta.presets).distinctBy { it.id }
    val mergedMin = listOfNotNull(packsMeta.minSupportedBuildNumber, updateMeta.minSupportedBuildNumber).maxOrNull()
    val mergedForce = packsMeta.forceUpdate || updateMeta.forceUpdate
    val mergedReason = updateMeta.lockoutReason ?: packsMeta.lockoutReason
    val mergedHighlights = updateMeta.highlights.ifEmpty { packsMeta.highlights }
    return RemoteManifestMeta(
      presets = mergedPresets,
      minSupportedBuildNumber = mergedMin,
      forceUpdate = mergedForce,
      lockoutReason = mergedReason,
      highlights = mergedHighlights,
    )
  }

  private fun fetchManifestFromPath(slug: String, filePath: String): RemoteManifestMeta {
    return runCatching {
      val packUrl = URL("https://raw.githubusercontent.com/$slug/main/$filePath")
      val conn = (packUrl.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 5000
        readTimeout = 5000
        setRequestProperty("User-Agent", "NerdMotion-Android/${BuildConfig.VERSION_NAME}")
      }
      if (conn.responseCode !in 200..299) {
        conn.disconnect()
        return RemoteManifestMeta()
      }
      val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
      conn.disconnect()
      parseRemoteManifestJson(jsonText)
    }.getOrDefault(RemoteManifestMeta())
  }

  companion object {
    private const val KEY_REPO_SLUG = "github_repo_slug"
    private const val KEY_LAST_SEEN_BUILD = "last_seen_build_number"
    private const val KEY_LAST_RELEASE_NOTES = "last_release_notes_json"
    private const val KEY_DISMISSED_UPDATE_BUILD = "dismissed_update_build_number"
    private const val KEY_CACHED_MIN_BUILD = "cached_min_supported_build"
    private const val KEY_CACHED_LATEST_BUILD = "cached_latest_build"
    private const val KEY_CACHED_DOWNLOAD_URL = "cached_update_download_url"
    private const val KEY_CACHED_RELEASE_TITLE = "cached_update_release_title"
    private const val KEY_CACHED_LOCKOUT_REASON = "cached_lockout_reason"

    const val DEFAULT_MAX_SUPPORTED_BUILD_LAG = 20

    private val BUILD_NUM_REGEX = Regex("""#(\d+)""")
    private val MIN_BUILD_REGEX = Regex(
      """(?i)(?:\[?\s*MIN[_\s-]*(?:BUILD|VERSION)\s*[:=]\s*#?(\d+)\s*\]?|minimum\s+(?:required\s+)?build\s*[:#]?\s*#?(\d+))""",
    )
    private val FORCE_UPDATE_REGEX = Regex("""(?i)\[\s*FORCE[_\s-]*UPDATE\s*\]|force_update\s*[:=]\s*true""")

    fun normalizeRepoSlug(raw: String): String {
      val trimmed = raw.trim()
        .removePrefix("https://github.com/")
        .removePrefix("http://github.com/")
        .removePrefix("github.com/")
        .removeSuffix(".git")
        .trim('/')
      val parts = trimmed.split("/").filter { it.isNotBlank() }
      return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else trimmed
    }

    fun parseBuildNumber(title: String, body: String): Int? {
      BUILD_NUM_REGEX.find(title)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
      BUILD_NUM_REGEX.find(body)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
      return null
    }

    fun parseMinSupportedBuildNumber(title: String, body: String): Int? {
      val combined = "$title\n$body"
      val match = MIN_BUILD_REGEX.find(combined) ?: return null
      val candidate = match.groupValues.drop(1).firstOrNull { it.isNotBlank() }
      return candidate?.toIntOrNull()
    }

    fun hasForceUpdateTag(title: String, body: String): Boolean {
      return FORCE_UPDATE_REGEX.containsMatchIn("$title\n$body")
    }

    fun evaluateVersionRequirement(
      currentBuildNumber: Int,
      latestBuildNumber: Int,
      explicitMinBuild: Int? = null,
      forceUpdateFlag: Boolean = false,
      customReason: String? = null,
      maxSupportedBuildLag: Int = DEFAULT_MAX_SUPPORTED_BUILD_LAG,
    ): VersionRequirementResult {
      val effectiveMin = when {
        explicitMinBuild != null && explicitMinBuild > 1 -> explicitMinBuild
        forceUpdateFlag && latestBuildNumber > currentBuildNumber -> latestBuildNumber
        currentBuildNumber > 1 && latestBuildNumber - currentBuildNumber >= maxSupportedBuildLag ->
          (latestBuildNumber - maxSupportedBuildLag + 1).coerceAtLeast(1)
        else -> 1
      }
      val tooOutdated = currentBuildNumber < effectiveMin
      val reason = when {
        !tooOutdated -> ""
        !customReason.isNullOrBlank() -> customReason
        forceUpdateFlag && latestBuildNumber > currentBuildNumber ->
          "A critical update (Build #$latestBuildNumber) is required before continuing in Nerd Motion."
        else ->
          "Your installed version (Build #$currentBuildNumber) is no longer supported. Update to Build #$effectiveMin or newer to unlock Nerd Motion."
      }
      return VersionRequirementResult(
        effectiveMinBuildNumber = effectiveMin,
        isVersionTooOutdated = tooOutdated,
        reason = reason,
      )
    }

    fun parseRemoteManifestJson(jsonText: String): RemoteManifestMeta {
      val root = JSONObject(jsonText)
      val presets = mutableListOf<NodeGraphPreset>()
      val presetsArr = root.optJSONArray("nodePresets")
      if (presetsArr != null) {
        for (i in 0 until presetsArr.length()) {
          val obj = presetsArr.optJSONObject(i) ?: continue
          NodePresetRepository.presetFromJson(obj.toString())?.let { presets += it }
        }
      }

      val minBuild = listOf(
        root.optInt("minSupportedVersionCode", -1),
        root.optInt("minSupportedBuild", -1),
        root.optInt("minBuild", -1),
        root.optInt("min_supported_version_code", -1),
      ).firstOrNull { it > 0 }

      val force = root.optBoolean("forceUpdate", false) || root.optBoolean("force_update", false)
      val lockoutReason = root.optString("lockoutMessage", root.optString("lockoutReason", "")).trim()
        .takeIf { it.isNotEmpty() }

      val highlights = mutableListOf<WhatsNewHighlight>()
      val highlightsArr = root.optJSONArray("whatsNewHighlights") ?: root.optJSONArray("highlights")
      if (highlightsArr != null) {
        for (i in 0 until highlightsArr.length()) {
          val obj = highlightsArr.optJSONObject(i) ?: continue
          val hTitle = obj.optString("title", "").trim()
          val hDesc = obj.optString("description", "").trim()
          val catRaw = obj.optString("category", "NEW").uppercase(Locale.US)
          val cat = WhatsNewCategory.entries.firstOrNull { it.name == catRaw } ?: WhatsNewCategory.NEW
          if (hTitle.isNotEmpty()) {
            highlights += WhatsNewHighlight(title = hTitle, description = hDesc, category = cat)
          }
        }
      }

      return RemoteManifestMeta(
        presets = presets,
        minSupportedBuildNumber = minBuild,
        forceUpdate = force,
        lockoutReason = lockoutReason,
        highlights = highlights,
      )
    }

    fun parseReleaseNotesBullets(body: String): List<String> {
      return body.lineSequence()
        .map { it.trim() }
        .filter {
          it.isNotEmpty() &&
            !it.startsWith("#") &&
            !it.startsWith("Built from commit", ignoreCase = true) &&
            !MIN_BUILD_REGEX.matches(it) &&
            !FORCE_UPDATE_REGEX.matches(it)
        }
        .map { line -> line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(8)
        .toList()
    }

    fun parseWhatsNewHighlights(bullets: List<String>): List<WhatsNewHighlight> {
      if (bullets.isEmpty()) return defaultWhatsNewHighlights()
      return bullets.map { raw ->
        val trimmed = raw.trim()
        val splitIdx = trimmed.indexOf(':')
        val title = if (splitIdx in 3..42) trimmed.substring(0, splitIdx).trim() else trimmed.take(48)
        val desc = if (splitIdx in 3..42) {
          trimmed.substring(splitIdx + 1).trim().ifEmpty { trimmed }
        } else {
          trimmed
        }
        val lower = trimmed.lowercase(Locale.US)
        val cat = when {
          lower.contains("fx") || lower.contains("anime") || lower.contains("look") || lower.contains("color") -> WhatsNewCategory.FX
          lower.contains("60fps") || lower.contains("smooth") || lower.contains("speed") || lower.contains("render") || lower.contains("stutter") -> WhatsNewCategory.PERFORMANCE
          lower.contains("engine") || lower.contains("node") || lower.contains("beat") || lower.contains("ai") || lower.contains("compound") -> WhatsNewCategory.ENGINE
          lower.contains("fix") || lower.contains("layout") || lower.contains("ui") || lower.contains("polish") -> WhatsNewCategory.POLISH
          else -> WhatsNewCategory.NEW
        }
        WhatsNewHighlight(title = title, description = desc, category = cat)
      }
    }

    fun defaultChangelogBullets(): List<String> = listOf(
      "Editor Touch & Keyframes: Two-finger timeline pinch zoom (in/out), direct preview drag/pinch/rotate with automatic keyframing, and draggable timeline keyframe diamonds.",
      "Music Library & Independent Artist Hub: Search across 29 music genres, stream track previews with seek and volume controls, view artist profiles, and submit original audio.",
      "Licensing & Export Verification: Review personal/commercial usage permissions, attribution rules, and external platform notes before adding tracks or exporting.",
      "Copyright & Admin Moderation: Formal takedown/complaint reporting to nerds.team11@gmail.com, submission review statuses, and project persistence improvements.",
    )

    fun defaultWhatsNewHighlights(): List<WhatsNewHighlight> = listOf(
      WhatsNewHighlight(
        title = "Editor Touch Controls & Keyframes",
        description = "Pinch in and out smoothly on the timeline, drag/pinch/rotate clips directly inside the preview monitor, and slide keyframe diamonds along clips.",
        category = WhatsNewCategory.ENGINE,
      ),
      WhatsNewHighlight(
        title = "Multi-Genre Music Library & Player",
        description = "Browse and filter across 29 genres, preview audio with seek and volume controls, save favourites, and browse recently played tracks.",
        category = WhatsNewCategory.NEW,
      ),
      WhatsNewHighlight(
        title = "Independent Artist Submissions & Profiles",
        description = "Verified sign-in artists can submit tracks with cover art, licensing permissions, and profile links while retaining full copyright ownership.",
        category = WhatsNewCategory.FX,
      ),
      WhatsNewHighlight(
        title = "Licensing Audit & Pre-Export Protection",
        description = "Every published track carries clear Nerd Motion export and external platform terms, checked automatically before export.",
        category = WhatsNewCategory.PERFORMANCE,
      ),
    )

    fun formatApkSize(bytes: Long): String {
      if (bytes <= 0L) return ""
      val mb = bytes / (1024.0 * 1024.0)
      return String.format(Locale.US, "%.1f MB", mb)
    }
  }
}
