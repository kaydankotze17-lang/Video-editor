package com.example.vanta.data.update

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
  val repoSlug: String,
  val currentBuildNumber: Int,
  val latestBuildNumber: Int,
  val releaseTitle: String,
  val releaseNotes: String,
  val downloadUrl: String,
  val isUpdateAvailable: Boolean,
)

sealed class UpdateCheckState {
  data object Idle : UpdateCheckState()
  data object Checking : UpdateCheckState()
  data class Ready(val info: AppUpdateInfo) : UpdateCheckState()
  data class Error(val message: String, val repoSlug: String) : UpdateCheckState()
}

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

  suspend fun checkLatestRelease(overrideRepo: String? = null): UpdateCheckState = withContext(Dispatchers.IO) {
    val slug = normalizeRepoSlug(overrideRepo ?: getConfiguredRepo())
    if (slug.isEmpty() || !slug.contains("/")) {
      return@withContext UpdateCheckState.Error(
        message = "Set your GitHub repo (e.g. username/vanta) or build via GitHub Actions to enable automatic update checks.",
        repoSlug = slug,
      )
    }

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
        return@withContext UpdateCheckState.Error(
          message = "No GitHub Release published yet for $slug. Push a commit so GitHub Actions publishes VANTA-latest.apk.",
          repoSlug = slug,
        )
      }
      if (code !in 200..299) {
        return@withContext UpdateCheckState.Error(
          message = "GitHub returned HTTP $code for $slug.",
          repoSlug = slug,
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

      UpdateCheckState.Ready(
        AppUpdateInfo(
          repoSlug = slug,
          currentBuildNumber = currentBuild,
          latestBuildNumber = parsedBuild ?: currentBuild,
          releaseTitle = title,
          releaseNotes = body.ifBlank { "Latest automated APK build from GitHub." },
          downloadUrl = apkUrl ?: htmlUrl,
          isUpdateAvailable = isNewer,
        ),
      )
    }.getOrElse { err ->
      UpdateCheckState.Error(
        message = err.localizedMessage ?: "Network error while checking updates",
        repoSlug = slug,
      )
    }
  }

  companion object {
    private const val KEY_REPO_SLUG = "github_repo_slug"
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
  }
}
