package com.example

import com.example.data.Choice
import com.example.data.LogEntry
import com.example.data.PatternAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternAnalyzerTest {

    @Test
    fun computeStats_handlesThreeThousandLogsAccurately() {
        val descending = (3000L downTo 1L).map { seq ->
            val choice = if (seq % 2L == 0L) Choice.BIG else Choice.SMALL
            LogEntry(
                id = "doc_$seq",
                userId = "user_1",
                sequenceIndex = seq,
                choice = choice.name,
                numberValue = if (choice == Choice.BIG) 8L else 2L,
                predictedChoice = choice.name,
                matchedPrediction = true
            )
        }

        val stats = PatternAnalyzer.computeStats(descending)

        assertEquals(3000, stats.totalCount)
        assertEquals(1500, stats.bigCount)
        assertEquals(1500, stats.smallCount)
        assertEquals(100f, stats.alternationPercent, 0.1f)
        assertEquals(0f, stats.bigAfterBigPercent, 0.1f)
        assertEquals(100f, stats.bigAfterSmallPercent, 0.1f)
        assertEquals(3000, stats.predictionCorrectCount)
        assertEquals(100f, stats.predictionAccuracyPercent, 0.1f)
        assertEquals(5.0, stats.averageNumber ?: 0.0, 0.01)
    }

    @Test
    fun parseBulkImport_supportsMixedAndPlainFormats() {
        val parsed = PatternAnalyzer.parseBulkImport("9 B, 2 S, 7 BIG, 1 SMALL, 8, 3", bigThreshold = 5L)
        assertEquals(6, parsed.size)
        assertEquals(Choice.BIG to 9L, parsed[0].choice to parsed[0].numberValue)
        assertEquals(Choice.SMALL to 2L, parsed[1].choice to parsed[1].numberValue)
        assertEquals(Choice.BIG to 7L, parsed[2].choice to parsed[2].numberValue)
        assertEquals(Choice.SMALL to 1L, parsed[3].choice to parsed[3].numberValue)
        assertEquals(Choice.BIG to 8L, parsed[4].choice to parsed[4].numberValue)
        assertEquals(Choice.SMALL to 3L, parsed[5].choice to parsed[5].numberValue)

        val prompt = PatternAnalyzer.buildAiAnalysisPrompt(
            listOf(
                LogEntry(id = "2", sequenceIndex = 2, choice = "SMALL", numberValue = 2),
                LogEntry(id = "1", sequenceIndex = 1, choice = "BIG", numberValue = 9)
            ),
            PatternAnalyzer.computeStats(
                listOf(
                    LogEntry(id = "2", sequenceIndex = 2, choice = "SMALL", numberValue = 2),
                    LogEntry(id = "1", sequenceIndex = 1, choice = "BIG", numberValue = 9)
                )
            )
        )
        assertTrue(prompt.contains("1:B(9) 2:S(2)"))
    }
}
