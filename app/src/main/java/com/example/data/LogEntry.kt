package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class Choice(val label: String, val shortCode: String) {
    BIG("BIG", "B"),
    SMALL("SMALL", "S");

    companion object {
        fun fromRaw(raw: String?): Choice =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BIG
    }
}

@Keep
@IgnoreExtraProperties
data class LogEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sequenceIndex: Long = 0L,
    val choice: String = Choice.BIG.name,
    val numberValue: Long? = null,
    val predictedChoice: String? = null,
    val matchedPrediction: Boolean? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun resolvedChoice(): Choice = Choice.fromRaw(choice)

    fun resolvedPredictedChoice(): Choice? =
        predictedChoice?.let { raw ->
            Choice.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
        }
}

data class BatchLogInput(
    val choice: Choice,
    val numberValue: Long?
)

data class PredictionResult(
    val predictedChoice: Choice,
    val confidencePercent: Int,
    val patternLabel: String,
    val reasoning: String,
    val keySignals: List<String>,
    val suggestedNumberHint: String,
    val analyzedLogCount: Int
)

data class PatternStats(
    val totalCount: Int = 0,
    val bigCount: Int = 0,
    val smallCount: Int = 0,
    val bigPercent: Float = 0f,
    val smallPercent: Float = 0f,
    val currentStreakChoice: Choice? = null,
    val currentStreakLength: Int = 0,
    val longestBigStreak: Int = 0,
    val longestSmallStreak: Int = 0,
    val bigAfterBigPercent: Float = 50f,
    val bigAfterSmallPercent: Float = 50f,
    val alternationPercent: Float = 50f,
    val predictionTotalCount: Int = 0,
    val predictionCorrectCount: Int = 0,
    val predictionAccuracyPercent: Float = 0f,
    val averageNumber: Double? = null,
    val minNumber: Long? = null,
    val maxNumber: Long? = null,
    val bigAverageNumber: Double? = null,
    val smallAverageNumber: Double? = null,
    val recent30Choices: List<Choice> = emptyList(),
    val trigramInsights: List<String> = emptyList()
)
