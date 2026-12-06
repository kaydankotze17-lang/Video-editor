package com.example.vanta.engine.ai

import com.example.vanta.core.model.EditIntelligenceSuggestion
import com.example.vanta.core.model.VantaProject
import com.example.vanta.core.time.Timebase
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject
import java.util.UUID

data class EditIntelligenceOutput(
  val sourceLabel: String, // "Gemini AI" or "Offline Signal Engine"
  val summary: String,
  val suggestions: List<EditIntelligenceSuggestion>,
)

/**
 * Embedded non-chatbot Gemini service via Firebase AI Logic (Item 46: VANTA Edit Intelligence).
 * Uses gemini-4-hydrogen with transient failover to gemini-3.5-flash-lite and structured JSON output.
 */
object VantaGeminiAiService {

  private val editIntelligenceSchema = Schema.obj(
    mapOf(
      "summary" to Schema.string("Short 1-sentence technical assessment of current timeline pacing & style"),
      "suggestions" to Schema.array(
        Schema.obj(
          mapOf(
            "title" to Schema.string("Action title, 2-5 words"),
            "category" to Schema.string("Pacing | Impact | Color | Audio"),
            "rationale" to Schema.string("Specific timeline rationale in under 18 words"),
            "actionKey" to Schema.enumeration(
              listOf(
                "BEAT_CUT_DROPS",
                "ADD_IMPACT_BURST",
                "APPLY_SLOW_MO_RAMP",
                "AUTO_DUCK_AUDIO",
                "APPLY_DARK_ANIME_LOOK",
                "ADD_SHAKE_IMPACT",
              ),
            ),
          ),
        ),
      ),
    ),
  )

  private val primaryModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = generationConfig {
        temperature = 0.25f
        responseMimeType = "application/json"
        responseSchema = editIntelligenceSchema
        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
      },
    )
  }

  private val fallbackModel by lazy {
    Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = generationConfig {
        temperature = 0.25f
        responseMimeType = "application/json"
        responseSchema = editIntelligenceSchema
        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
      },
    )
  }

  fun analyzeTimelineIntelligence(
    project: VantaProject,
    selectedClipId: String?,
  ): Flow<EditIntelligenceOutput> = flow {
    val seq = project.activeSequence
    val allClips = seq.tracks.flatMap { it.clips }
    val targetClip = selectedClipId?.let { id -> allClips.firstOrNull { it.id == id } } ?: allClips.firstOrNull()
    val durSec = Timebase.ticksToMillis(seq.durationTicks) / 1000.0
    val bpm = seq.beatGrid.estimatedBpm

    val telemetryPrompt = """
      Analyze this VANTA timeline state and return structured editing recommendations (no conversational chat):
      - Sequence: ${seq.width}x${seq.height} @ ${seq.frameRate.label}, total ${"%.1f".format(durSec)}s
      - Tracks clips count: ${allClips.size}, Markers: ${seq.markers.size}, BPM: $bpm
      - Primary clip: ${targetClip?.label ?: "None"}, speed=${targetClip?.speed ?: 1f}, fxCount=${targetClip?.effects?.size ?: 0}, reversed=${targetClip?.velocity?.isReversed ?: false}
      Provide 3 concrete non-destructive edit actions tailored to anime, AMV, phonk, or velocity editing.
    """.trimIndent()

    val rawJson = try {
      streamCollect(primaryModel, telemetryPrompt)
    } catch (ce: CancellationException) {
      throw ce
    } catch (t: Throwable) {
      if (isTransientOrCapacityError(t)) {
        try {
          streamCollect(fallbackModel, telemetryPrompt)
        } catch (ce2: CancellationException) {
          throw ce2
        } catch (_: Throwable) {
          null
        }
      } else {
        null
      }
    }

    val parsed = rawJson?.let { parseStructuredOutput(it, targetClip?.id) }
    if (parsed != null && parsed.suggestions.isNotEmpty()) {
      emit(parsed)
    } else {
      emit(buildOfflineSignalFallback(project, targetClip?.id))
    }
  }.flowOn(Dispatchers.IO)

  private suspend fun streamCollect(
    model: com.google.firebase.ai.GenerativeModel,
    prompt: String,
  ): String {
    val sb = StringBuilder()
    model.generateContentStream(prompt).collect { chunk ->
      chunk.text?.let { sb.append(it) }
    }
    return sb.toString()
  }

  private fun parseStructuredOutput(rawJson: String, targetClipId: String?): EditIntelligenceOutput? {
    return runCatching {
      val obj = JSONObject(rawJson.trim())
      val summary = obj.optString("summary", "Timeline analyzed for beat & motion optimization.")
      val arr = obj.optJSONArray("suggestions") ?: return null
      val list = buildList {
        for (i in 0 until arr.length()) {
          val item = arr.getJSONObject(i)
          add(
            EditIntelligenceSuggestion(
              id = UUID.randomUUID().toString(),
              title = item.optString("title", "Optimize Edit"),
              category = item.optString("category", "Pacing"),
              rationale = item.optString("rationale", "Improves cut rhythm and visual impact."),
              actionKey = item.optString("actionKey", "ADD_IMPACT_BURST"),
              targetClipId = targetClipId,
            ),
          )
        }
      }
      EditIntelligenceOutput(
        sourceLabel = "Gemini AI",
        summary = summary,
        suggestions = list,
      )
    }.getOrNull()
  }

  fun buildOfflineSignalFallback(project: VantaProject, targetClipId: String?): EditIntelligenceOutput {
    val seq = project.activeSequence
    val bpm = seq.beatGrid.estimatedBpm
    val suggestions = listOf(
      EditIntelligenceSuggestion(
        id = UUID.randomUUID().toString(),
        title = "Cut Drops @ $bpm BPM",
        category = "Pacing",
        rationale = "Align visual cuts onto detected drop accents while keeping source continuity.",
        actionKey = "BEAT_CUT_DROPS",
        targetClipId = targetClipId,
      ),
      EditIntelligenceSuggestion(
        id = UUID.randomUUID().toString(),
        title = "Add Sakuga Impact Burst",
        category = "Impact",
        rationale = "Triggers high-contrast B&W impact sequence and speed lines at clip entry.",
        actionKey = "ADD_IMPACT_BURST",
        targetClipId = targetClipId,
      ),
      EditIntelligenceSuggestion(
        id = UUID.randomUUID().toString(),
        title = "Auto-Duck Music Under Speech",
        category = "Audio",
        rationale = "Lowers background music level during detected vocal transients.",
        actionKey = "AUTO_DUCK_AUDIO",
        targetClipId = targetClipId,
      ),
    )
    return EditIntelligenceOutput(
      sourceLabel = "Offline Signal Engine",
      summary = "Signal telemetry ready (${seq.tracks.sumOf { it.clips.size }} clips, $bpm BPM).",
      suggestions = suggestions,
    )
  }

  private fun isTransientOrCapacityError(t: Throwable): Boolean {
    val msg = t.message.orEmpty()
    return msg.contains("429") || msg.contains("503") || msg.contains("504") ||
      msg.contains("timeout", ignoreCase = true) || msg.contains("UNAVAILABLE", ignoreCase = true)
  }
}
