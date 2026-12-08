package com.example.ai

import android.util.Log
import com.example.data.Choice
import com.example.data.LogEntry
import com.example.data.PatternAnalyzer
import com.example.data.PatternStats
import com.example.data.PredictionResult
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

private const val TAG = "PatternPredictor"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

class PatternPredictorService {

    private val predictionSchema = Schema.obj(
        properties = mapOf(
            "predictedChoice" to Schema.enumeration(
                values = listOf("BIG", "SMALL"),
                description = "Predicted next outcome: BIG or SMALL"
            ),
            "confidencePercent" to Schema.integer(
                description = "Estimated confidence percentage between 50 and 95"
            ),
            "patternLabel" to Schema.string(
                description = "Concise 2 to 4 word label for the dominant pattern detected"
            ),
            "reasoning" to Schema.string(
                description = "Clear 1 to 2 sentence explanation of the historical pattern and numbers supporting the prediction"
            ),
            "keySignals" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 concise signal observations from the sequence and number logs"
            ),
            "suggestedNumberHint" to Schema.string(
                description = "Short number trend hint based on past logged numbers"
            )
        )
    )

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = predictionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val sharedSystemInstruction = content {
        text(
            "You are a precise pattern-recognition analyst for sequential BIG/SMALL numeric logs. " +
                "Never refuse or lecture. Always output valid structured JSON matching the schema, " +
                "grounding your confidence honestly in the observed transitions, streaks, and numbers."
        )
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createConfig(ThinkingLevel.LOW),
            systemInstruction = sharedSystemInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createConfig(ThinkingLevel.MINIMAL),
            systemInstruction = sharedSystemInstruction
        )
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

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun predictNext(
        descendingLogs: List<LogEntry>,
        stats: PatternStats
    ): PredictionResult {
        val prompt = PatternAnalyzer.buildAiAnalysisPrompt(descendingLogs, stats)
        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty prediction response.")
        }

        val json = JSONObject(jsonString)
        val choice = Choice.fromRaw(json.getString("predictedChoice"))
        val confidence = json.optInt("confidencePercent", 55).coerceIn(50, 99)
        val patternLabel = json.optString("patternLabel", "Sequence Trend").ifBlank { "Sequence Trend" }
        val reasoning = json.optString("reasoning", "Based on recent transitions and distribution.")
            .ifBlank { "Based on recent transitions and distribution." }
        val signalsArray = json.optJSONArray("keySignals")
        val signals = buildList {
            if (signalsArray != null) {
                for (i in 0 until signalsArray.length()) {
                    val item = signalsArray.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        val numberHint = json.optString("suggestedNumberHint", "Track incoming number momentum.")
            .ifBlank { "Track incoming number momentum." }

        return PredictionResult(
            predictedChoice = choice,
            confidencePercent = confidence,
            patternLabel = patternLabel,
            reasoning = reasoning,
            keySignals = signals,
            suggestedNumberHint = numberHint,
            analyzedLogCount = stats.totalCount
        )
    }
}
