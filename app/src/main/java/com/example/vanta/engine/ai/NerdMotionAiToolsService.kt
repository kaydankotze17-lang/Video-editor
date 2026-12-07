package com.example.vanta.engine.ai

import android.util.Log
import com.example.vanta.core.model.AiSuiteAnalysisState
import com.example.vanta.core.model.CutOverhangMode
import com.example.vanta.core.model.SubtitleCue
import com.example.vanta.core.model.TrackType
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Nerd Motion AI Suite Service (Features 71..80 + #40 Translation):
 * Pairs real deterministic timeline/CV signal audits with Firebase AI Logic Gemini analysis
 * (gemini-4-hydrogen LOW -> gemini-3.5-flash-lite MINIMAL failover, split timeouts, streaming JSON).
 */
object NerdMotionAiToolsService {

  private const val TAG = "NerdMotionAiTools"
  private const val PRIMARY_TIMEOUT_MS = 25_000L
  private const val FALLBACK_TIMEOUT_MS = 35_000L

  private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
  private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
  private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded",
  )

  private val aiSuiteSchema = Schema.obj(
    properties = mapOf(
      "referenceBreakdown" to Schema.string("Technical breakdown of pacing, color mood, and rhythmic transitions"),
      "styleConsistencyNotes" to Schema.string("Assessment of look, color, and motion consistency across cuts"),
      "compositionNotes" to Schema.string("Framing, rule-of-thirds balance, and focal contrast recommendation"),
      "suggestedTransitions" to Schema.array(Schema.string(), "List of 3 recommended transition styles"),
      "audioCleanupRecommendations" to Schema.array(Schema.string(), "List of 2 concrete audio mix / noise recommendations"),
      "shotClassifications" to Schema.array(Schema.string(), "List of shot tags matching the timeline pacing"),
    ),
  )

  private val translationSchema = Schema.obj(
    properties = mapOf(
      "translatedLines" to Schema.array(Schema.string(), "Translated subtitle lines preserving exact order and concise timing"),
    ),
  )

  private fun createSuiteModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        temperature = 0.25f
        responseMimeType = "application/json"
        responseSchema = aiSuiteSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
      },
    )

  private fun createTranslationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        temperature = 0.2f
        responseMimeType = "application/json"
        responseSchema = translationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
      },
    )

  private val primarySuiteModel by lazy { createSuiteModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
  private val fallbackSuiteModel by lazy { createSuiteModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }
  private val primaryTranslateModel by lazy { createTranslationModel("gemini-4-hydrogen", ThinkingLevel.LOW) }
  private val fallbackTranslateModel by lazy { createTranslationModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL) }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) return true
    if (e is ServerException) {
      val msg = e.message.orEmpty().lowercase()
      if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
      return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out, failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) throw e
      Log.w(TAG, "Primary model transient failure, failing over", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  /** Run deterministic continuity/consistency/technique audit + Gemini AI semantic suite analysis (Features 71..80). */
  suspend fun runFullAiSuiteAudit(project: VantaProject): AiSuiteAnalysisState = withContext(Dispatchers.IO) {
    val baseline = computeDeterministicAudit(project)
    val seq = project.activeSequence
    val videoClips = seq.tracks.filter { it.type == TrackType.VIDEO }.flatMap { it.clips }.sortedBy { it.timelineStartTicks }
    val avgDurMs = if (videoClips.isEmpty()) 0L else {
      videoClips.map { Timebase.ticksToMillis(it.timelineDurationTicks) }.average().roundToInt().toLong()
    }
    val prompt = """
      Evaluate this Nerd Motion mobile timeline for Features 71-80 (concise studio telemetry output, no chat):
      - Resolution: ${seq.width}x${seq.height} @ ${seq.frameRate.label}, BPM: ${seq.beatGrid.estimatedBpm}
      - Video clips: ${videoClips.size}, avg cut length: ${avgDurMs}ms
      - Detected continuity warnings: ${baseline.continuityWarnings.joinToString("; ").ifEmpty { "None" }}
      - Detected techniques: ${baseline.detectedTechniques.joinToString(", ").ifEmpty { "Standard Cut" }}
      - Style consistency metric: ${baseline.styleConsistencyScore}/100, Composition balance metric: ${baseline.compositionScore}/100
      Provide sharp, actionable creative analysis for Anime/AMV/Velocity/Cinematic mobile post-production.
    """.trimIndent()

    try {
      val jsonStr = runWithFallback(primarySuiteModel, fallbackSuiteModel) { model ->
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          chunk.text?.let { sb.append(it) }
        }
        sb.toString()
      }
      if (jsonStr.isBlank()) {
        return@withContext baseline.copy(errorMessage = "Gemini returned an empty response; showing local telemetry.")
      }
      val obj = JSONObject(jsonStr)
      val transitionsArr = obj.optJSONArray("suggestedTransitions") ?: JSONArray()
      val audioArr = obj.optJSONArray("audioCleanupRecommendations") ?: JSONArray()
      val shotsArr = obj.optJSONArray("shotClassifications") ?: JSONArray()

      baseline.copy(
        isBusy = false,
        referenceBreakdown = obj.optString("referenceBreakdown", baseline.referenceBreakdown),
        styleConsistencyNotes = obj.optString("styleConsistencyNotes", baseline.styleConsistencyNotes),
        compositionNotes = obj.optString("compositionNotes", baseline.compositionNotes),
        suggestedTransitions = buildList {
          for (i in 0 until transitionsArr.length()) add(transitionsArr.optString(i))
        }.ifEmpty { baseline.suggestedTransitions },
        audioCleanupRecommendations = buildList {
          for (i in 0 until audioArr.length()) add(audioArr.optString(i))
        }.ifEmpty { baseline.audioCleanupRecommendations },
        shotClassifications = buildList {
          for (i in 0 until shotsArr.length()) add(shotsArr.optString(i))
        }.ifEmpty { baseline.shotClassifications },
        errorMessage = null,
      )
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "AI suite timed out", e)
      baseline.copy(errorMessage = "AI request timed out; showing local signal telemetry.")
    } catch (e: Exception) {
      Log.e(TAG, "AI suite request failed", e)
      baseline.copy(errorMessage = e.localizedMessage ?: "AI service unavailable; showing local signal telemetry.")
    }
  }

  /** Feature #40 & #77: Translate subtitle cues via Firebase AI Logic Gemini. */
  suspend fun translateSubtitleCues(
    cues: List<SubtitleCue>,
    targetLanguage: String,
  ): Result<List<SubtitleCue>> = withContext(Dispatchers.IO) {
    if (cues.isEmpty()) return@withContext Result.success(emptyList())
    val prompt = buildString {
      appendLine("Translate the following subtitle lines cleanly into $targetLanguage preserving punchy edit rhythm:")
      cues.forEachIndexed { idx, cue -> appendLine("${idx + 1}. ${cue.text}") }
    }
    try {
      val jsonStr = runWithFallback(primaryTranslateModel, fallbackTranslateModel) { model ->
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk -> chunk.text?.let { sb.append(it) } }
        sb.toString()
      }
      val obj = JSONObject(jsonStr)
      val arr = obj.optJSONArray("translatedLines") ?: JSONArray()
      val translated = cues.mapIndexed { idx, cue ->
        val tr = if (idx < arr.length()) arr.optString(idx, cue.text) else cue.text
        cue.copy(translatedText = tr)
      }
      Result.success(translated)
    } catch (ce: CancellationException) {
      throw ce
    } catch (e: Exception) {
      Log.e(TAG, "Subtitle translation failed", e)
      Result.failure(e)
    }
  }

  /** Pure deterministic CV/Signal telemetry computation for continuity, style consistency, composition & techniques. */
  fun computeDeterministicAudit(project: VantaProject): AiSuiteAnalysisState {
    val seq = project.activeSequence
    val videoClips = seq.tracks.filter { it.type == TrackType.VIDEO }.flatMap { it.clips }.sortedBy { it.timelineStartTicks }
    val audioClips = seq.tracks.filter { it.type == TrackType.AUDIO }.flatMap { it.clips }

    val continuityWarnings = mutableListOf<String>()
    var styleDeviationSum = 0f
    for (i in 0 until videoClips.size - 1) {
      val a = videoClips[i]
      val b = videoClips[i + 1]
      val expDiff = abs(a.color.exposure - b.color.exposure)
      val tempDiff = abs(a.color.temperature - b.color.temperature)
      val satDiff = abs(a.color.saturation - b.color.saturation)
      styleDeviationSum += expDiff + tempDiff + satDiff
      if (expDiff > 0.65f) {
        continuityWarnings += "Exposure jump (${"%.2f".format(expDiff)} stops) between '${a.label}' and '${b.label}'"
      }
      if (tempDiff > 0.55f) {
        continuityWarnings += "White balance shift between '${a.label}' and '${b.label}'"
      }
      val gap = b.timelineStartTicks - a.timelineEndTicks
      if (gap in 1L..Timebase.millisToTicks(65L)) {
        continuityWarnings += "Possible 1-2 frame flash gap before '${b.label}'"
      }
    }

    val consistencyScore = if (videoClips.size < 2) 96 else {
      val avgDev = styleDeviationSum / (videoClips.size - 1).toFloat()
      (100f - avgDev * 32f).roundToInt().coerceIn(35, 100)
    }

    val firstClip = videoClips.firstOrNull()
    val framingCentered = firstClip == null || (abs(firstClip.transform.positionX) <= 0.35f && abs(firstClip.transform.positionY) <= 0.35f)
    val compScore = buildString {
      if (framingCentered) append("Subject framing aligned to center/thirds safe zone.")
      else append("Off-axis framing detected — verify rule-of-thirds anchor.")
    }
    val compValue = if (firstClip == null) 84 else {
      val distPenalty = ((abs(firstClip.transform.positionX) + abs(firstClip.transform.positionY)) * 35f).roundToInt()
      (92 - distPenalty).coerceIn(48, 98)
    }

    val techniques = linkedSetOf<String>()
    videoClips.forEach { c ->
      if (c.velocity.points.any { it.speedMultiplier > 1.35f || it.speedMultiplier < 0.65f }) techniques += "Velocity Speed Ramps"
      if (c.creativeFx.impactStudio.enabled || c.animeExt.celShadingEnabled) techniques += "Anime Sakuga / Impact"
      if (c.creativeFx.autoShake.enabled) techniques += "Beat-Synced Phonk Shake"
      if (c.jlCut.mode != CutOverhangMode.NONE) techniques += "J/L Dialogue Overhangs"
      if (c.creativeFx.autoParallax.enabled || c.creativeFx.zoom3d.enabled) techniques += "3D Parallax Camera"
      if (c.keyframes.isNotEmpty()) techniques += "Keyframed Motion"
    }
    if (techniques.isEmpty() && videoClips.isNotEmpty()) techniques += "Clean Straight Cuts"

    val shotTags = videoClips.take(6).mapIndexed { idx, c ->
      val ms = Timebase.ticksToMillis(c.timelineDurationTicks)
      val paceTag = when {
        ms < 450L -> "Flash Cut (${ms}ms)"
        ms < 1400L -> "Action Beat (${ms}ms)"
        else -> "Establishing Shot (${"%.1f".format(ms / 1000f)}s)"
      }
      "${idx + 1}. ${c.label}: $paceTag"
    }

    val audioRecs = mutableListOf<String>()
    if (audioClips.any { it.audio.volumeDb > 2f }) {
      audioRecs += "Lower hot clips above +2 dB to prevent master limiter clipping."
    }
    if (audioClips.none { it.audioPro.duckingEnabled } && audioClips.size >= 2) {
      audioRecs += "Enable auto-ducking on music bed for cleaner dialogue presence."
    }
    if (audioRecs.isEmpty()) {
      audioRecs += "Target -14 LUFS loudness match on active music & dialogue stems."
    }

    return AiSuiteAnalysisState(
      isBusy = false,
      referenceBreakdown = "${videoClips.size} video clips, ${seq.beatGrid.estimatedBpm} BPM grid, ${techniques.joinToString(" + ")}.",
      styleConsistencyScore = consistencyScore,
      styleConsistencyNotes = if (consistencyScore >= 80) "Grade and contrast sit consistently across cuts." else "Detected tonal drift across adjacent clips; match exposure & temp.",
      shotClassifications = shotTags,
      compositionScore = compValue,
      compositionNotes = compScore,
      suggestedTransitions = listOf("Liquid Whip Cut", "Whip Pan Zoom Blur", "Flash Sakuga Cut"),
      continuityWarnings = continuityWarnings,
      audioCleanupRecommendations = audioRecs,
      detectedTechniques = techniques.toList(),
    )
  }
}
