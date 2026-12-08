package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AcousticAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

data class SmartEqRecommendation(
  val profileName: String,
  val bandsDb: List<Float>,
  val boostEnabled: Boolean,
  val boostPercent: Int,
  val bassTrimPercent: Int,
  val clarityTrimPercent: Int,
  val explanation: String,
)

class AcousticAiRepository {

  private val eqSchema =
    Schema.obj(
      properties =
        mapOf(
          "profileName" to Schema.string(description = "Short 2-3 word EQ profile title"),
          "band60HzDb" to Schema.double(description = "60 Hz sub-bass gain in dB from -12.0 to 12.0"),
          "band230HzDb" to Schema.double(description = "230 Hz low-mid gain in dB from -12.0 to 12.0"),
          "band910HzDb" to Schema.double(description = "910 Hz midrange gain in dB from -12.0 to 12.0"),
          "band3600HzDb" to Schema.double(description = "3.6 kHz presence gain in dB from -12.0 to 12.0"),
          "band14000HzDb" to Schema.double(description = "14 kHz air/treble gain in dB from -12.0 to 12.0"),
          "boostEnabled" to Schema.boolean(description = "Whether volume booster should be enabled"),
          "boostPercent" to Schema.integer(description = "Volume booster intensity 0 to 100"),
          "bassTrimPercent" to Schema.integer(description = "Sub-bass trim 0 to 100"),
          "clarityTrimPercent" to Schema.integer(description = "Harmonic clarity trim 0 to 100"),
          "explanation" to
            Schema.string(
              description = "Concise 1-2 sentence acoustic rationale tailored to the speakers and room"
            ),
        )
    )

  private val eqSystemInstruction =
    content {
      text(
        "You are an expert acoustic and multi-brand Bluetooth audio engineer for PulseSync. " +
          "Recommend precise 5-band EQ curves (-12 to +12 dB), safe Volume Booster settings, and " +
          "clear explanations tailored to the user's connected speaker brands, room acoustics, and music genre."
      )
    }

  private val coachSystemInstruction =
    content {
      text(
        "You are PulseSync's concise acoustic & Bluetooth hardware advisor. Help users optimize " +
          "multi-brand speaker placement, reduce A2DP/BLE phase echo, preserve battery life, and " +
          "tune EQ/volume boost cleanly. Keep answers practical and under 140 words."
      )
    }

  private fun createEqModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = eqSchema
          maxOutputTokens = 4096
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = eqSystemInstruction,
    )

  private fun createCoachModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = coachSystemInstruction,
    )

  private val primaryEqModel by lazy {
    createEqModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackEqModel by lazy {
    createEqModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private val primaryCoachModel by lazy {
    createCoachModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
  }

  private val fallbackCoachModel by lazy {
    createCoachModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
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
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun generateSmartEqProfile(
    userRequest: String,
    connectedSpeakersSummary: String,
    currentTrackTitle: String,
  ): SmartEqRecommendation {
    val prompt =
      """
      User acoustic request: $userRequest
      Active speakers / routes: $connectedSpeakersSummary
      Current track: $currentTrackTitle
      Generate an optimal 5-band EQ and Volume Booster configuration.
      """
        .trimIndent()

    val jsonString =
      runWithFallback(primary = primaryEqModel, fallback = fallbackEqModel) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
      }

    if (jsonString.isBlank()) {
      throw IllegalStateException("Gemini returned an empty EQ configuration.")
    }

    val json = JSONObject(jsonString)
    val bands =
      listOf(
        json.optDouble("band60HzDb", 0.0).toFloat().coerceIn(-12f, 12f),
        json.optDouble("band230HzDb", 0.0).toFloat().coerceIn(-12f, 12f),
        json.optDouble("band910HzDb", 0.0).toFloat().coerceIn(-12f, 12f),
        json.optDouble("band3600HzDb", 0.0).toFloat().coerceIn(-12f, 12f),
        json.optDouble("band14000HzDb", 0.0).toFloat().coerceIn(-12f, 12f),
      )

    return SmartEqRecommendation(
      profileName = json.optString("profileName", "AI Custom EQ").ifBlank { "AI Custom EQ" },
      bandsDb = bands,
      boostEnabled = json.optBoolean("boostEnabled", false),
      boostPercent = json.optInt("boostPercent", 30).coerceIn(0, 100),
      bassTrimPercent = json.optInt("bassTrimPercent", 55).coerceIn(0, 100),
      clarityTrimPercent = json.optInt("clarityTrimPercent", 60).coerceIn(0, 100),
      explanation =
        json.optString("explanation", "Tuned EQ balance for your active audio setup."),
    )
  }

  suspend fun streamAcousticAdvice(
    question: String,
    hardwareContext: String,
    onPartialText: (String) -> Unit,
  ): String {
    val prompt =
      """
      Hardware context: $hardwareContext
      Question: $question
      """
        .trimIndent()

    val fullText =
      runWithFallback(primary = primaryCoachModel, fallback = fallbackCoachModel) { model ->
        val accumulated = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) {
            accumulated.append(delta)
            onPartialText(accumulated.toString())
          }
        }
        accumulated.toString()
      }

    if (fullText.isBlank()) {
      throw IllegalStateException("Gemini returned an empty response.")
    }
    return fullText
  }
}
