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

data class AppUpdateInfo(
  val repoSlug: String,
  val currentBuildNumber: Int,
  val latestBuildNumber: Int,
  val releaseTitle: String,
  val releaseNotes: String,
  val changelogBullets: List<String>,
  val downloadUrl: String,
  val syncedPresetsCount: Int = 0,
  val isUpdateAvailable: Boolean,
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

  suspend fun checkLatestRelease(overrideRepo: String? = null): UpdateCheckState =
    syncInAppUpdates(overrideRepo).checkState

  /**
   * Syncs latest GitHub release notes and optional pure-JSON preset packs (`vanta-packs.json`)
   * directly inside the app without forcing a full APK download.
   */
  suspend fun syncInAppUpdates(overrideRepo: String? = null): InAppUpdateSyncOutcome = withContext(Dispatchers.IO) {
    val slug = normalizeRepoSlug(overrideRepo ?: getConfiguredRepo())
    if (slug.isEmpty() || !slug.contains("/")) {
      return@withContext InAppUpdateSyncOutcome(
        checkState = UpdateCheckState.Error(
          message = "Set your GitHub repo (owner/repo) once so VANTA can sync updates & release notes automatically.",
          repoSlug = slug,
        ),
      )
    }

    val syncedPresets = fetchOptionalJsonPackPresets(slug)

    runCatching {
      val apiUrl = URL("https://api.github.com/repos/$slug/releases/latest")
      val conn = (apiUrl.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "VANTA-Android/${BuildConfig.VERSION_NAME}")
      }
      val code = conn.responseCode
      if (code == 404) {
        return@withContext InAppUpdateSyncOutcome(
          checkState = UpdateCheckState.Error(
            message = "No GitHub Release published yet for $slug. Push a commit so GitHub Actions publishes the latest release.",
            repoSlug = slug,
          ),
          syncedPresets = syncedPresets,
        )
      }
      if (code !in 200..299) {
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

      var apkUrl: String? = null
      val assets = json.optJSONArray("assets")
      if (assets != null) {
        for (i in 0 until assets.length()) {
          val asset = assets.optJSONObject(i) ?: continue
          val name = asset.optString("name", "")
          val dl = asset.optString("browser_download_url", "")
          if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
            apkUrl = dl
            break
          }
        }
      }

      val parsedBuild = parseBuildNumber(title, body)
      val currentBuild = BuildConfig.VERSION_CODE
      val isNewer = if (parsedBuild != null) {
        parsedBuild > currentBuild
      } else {
        apkUrl != null && currentBuild <= 1
      }
      val bullets = parseReleaseNotesBullets(body).ifEmpty { defaultChangelogBullets() }
      saveLatestFetchedNotes(bullets)

      InAppUpdateSyncOutcome(
        checkState = UpdateCheckState.Ready(
          AppUpdateInfo(
            repoSlug = slug,
            currentBuildNumber = currentBuild,
            latestBuildNumber = parsedBuild ?: currentBuild,
            releaseTitle = title,
            releaseNotes = body.ifBlank { "Latest VANTA studio build & preset pack." },
            changelogBullets = bullets,
            downloadUrl = apkUrl ?: htmlUrl,
            syncedPresetsCount = syncedPresets.size,
            isUpdateAvailable = isNewer,
          ),
        ),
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

  private fun fetchOptionalJsonPackPresets(slug: String): List<NodeGraphPreset> {
    return runCatching {
      val packUrl = URL("https://raw.githubusercontent.com/$slug/main/vanta-packs.json")
      val conn = (packUrl.openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 5000
        readTimeout = 5000
        setRequestProperty("User-Agent", "VANTA-Android/${BuildConfig.VERSION_NAME}")
      }
      if (conn.responseCode !in 200..299) {
        conn.disconnect()
        return emptyList()
      }
      val jsonText = conn.inputStream.bufferedReader().use { it.readText() }
      conn.disconnect()
      val root = JSONObject(jsonText)
      val presetsArr = root.optJSONArray("nodePresets") ?: return emptyList()
      val parsed = mutableListOf<NodeGraphPreset>()
      for (i in 0 until presetsArr.length()) {
        val obj = presetsArr.optJSONObject(i) ?: continue
        NodePresetRepository.presetFromJson(obj.toString())?.let { parsed += it }
      }
      parsed
    }.getOrDefault(emptyList())
  }

  companion object {
    private const val KEY_REPO_SLUG = "github_repo_slug"
    private const val KEY_LAST_SEEN_BUILD = "last_seen_build_number"
    private const val KEY_LAST_RELEASE_NOTES = "last_release_notes_json"
    private val BUILD_NUM_REGEX = Regex("""#(\d+)""")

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

    fun parseReleaseNotesBullets(body: String): List<String> {
      return body.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && !it.startsWith("Built from commit", ignoreCase = true) }
        .map { line -> line.removePrefix("- ").removePrefix("* ").removePrefix("• ").trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .take(8)
        .toList()
    }

    fun defaultChangelogBullets(): List<String> = listOf(
      "Unified 1-Engine Studio: All anime looks, 60 FX, speed curves, camera, ripple, color, and node graphs work together inside one offline studio.",
      "60fps Smooth Playback & UI: Decoupled VSync playhead engine eliminates video stutter and full-screen recompositions.",
      "CapCut-Simple Layout: Unobstructed monitor, single Play/Undo transport bar, inline timeline + button, and bottom navigation.",
      "Startup Loading Screen & In-App Update Sync: Smooth studio splash initialization and instant preset/changelog sync.",
    )
  }
}
