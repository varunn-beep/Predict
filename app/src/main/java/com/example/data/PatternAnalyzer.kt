package com.example.data

import kotlin.math.roundToInt

object PatternAnalyzer {

    /**
     * Computes full-history statistical pattern summaries across thousands of entries.
     * Input [descendingLogs] is expected ordered by sequenceIndex descending (newest first).
     */
    fun computeStats(descendingLogs: List<LogEntry>): PatternStats {
        if (descendingLogs.isEmpty()) return PatternStats()

        val chronological = descendingLogs.asReversed()
        val total = chronological.size
        var bigCount = 0
        var smallCount = 0

        var longestBig = 0
        var longestSmall = 0
        var runningChoice: Choice? = null
        var runningLength = 0

        var afterBigTotal = 0
        var bigAfterBig = 0
        var afterSmallTotal = 0
        var bigAfterSmall = 0
        var alternations = 0

        var predTotal = 0
        var predCorrect = 0

        var numSum = 0.0
        var numCount = 0
        var minNum: Long? = null
        var maxNum: Long? = null
        var bigNumSum = 0.0
        var bigNumCount = 0
        var smallNumSum = 0.0
        var smallNumCount = 0

        // Track 3-gram context -> (nextBigCount, nextSmallCount)
        val trigramCounts = HashMap<String, IntArray>()

        for (i in chronological.indices) {
            val entry = chronological[i]
            val c = entry.resolvedChoice()
            if (c == Choice.BIG) bigCount++ else smallCount++

            if (c == runningChoice) {
                runningLength++
            } else {
                runningChoice = c
                runningLength = 1
            }
            if (c == Choice.BIG && runningLength > longestBig) longestBig = runningLength
            if (c == Choice.SMALL && runningLength > longestSmall) longestSmall = runningLength

            if (i > 0) {
                val prev = chronological[i - 1].resolvedChoice()
                if (prev != c) alternations++
                if (prev == Choice.BIG) {
                    afterBigTotal++
                    if (c == Choice.BIG) bigAfterBig++
                } else {
                    afterSmallTotal++
                    if (c == Choice.BIG) bigAfterSmall++
                }
            }

            if (i >= 3) {
                val key = "${chronological[i - 3].resolvedChoice().shortCode}-" +
                    "${chronological[i - 2].resolvedChoice().shortCode}-" +
                    chronological[i - 1].resolvedChoice().shortCode
                val counts = trigramCounts.getOrPut(key) { intArrayOf(0, 0) }
                if (c == Choice.BIG) counts[0]++ else counts[1]++
            }

            if (entry.matchedPrediction != null) {
                predTotal++
                if (entry.matchedPrediction) predCorrect++
            }

            val num = entry.numberValue
            if (num != null) {
                numSum += num.toDouble()
                numCount++
                if (minNum == null || num < minNum) minNum = num
                if (maxNum == null || num > maxNum) maxNum = num
                if (c == Choice.BIG) {
                    bigNumSum += num.toDouble()
                    bigNumCount++
                } else {
                    smallNumSum += num.toDouble()
                    smallNumCount++
                }
            }
        }

        val currentStreakChoice = runningChoice
        val currentStreakLength = runningLength

        val bigPct = (bigCount * 100f) / total
        val smallPct = (smallCount * 100f) / total
        val bigAfterBigPct = if (afterBigTotal > 0) (bigAfterBig * 100f) / afterBigTotal else 50f
        val bigAfterSmallPct = if (afterSmallTotal > 0) (bigAfterSmall * 100f) / afterSmallTotal else 50f
        val altPct = if (total > 1) (alternations * 100f) / (total - 1) else 50f
        val predAcc = if (predTotal > 0) (predCorrect * 100f) / predTotal else 0f

        val trigramInsights = buildList {
            if (chronological.size >= 3) {
                val lastKey = "${chronological[total - 3].resolvedChoice().shortCode}-" +
                    "${chronological[total - 2].resolvedChoice().shortCode}-" +
                    chronological[total - 1].resolvedChoice().shortCode
                val match = trigramCounts[lastKey]
                if (match != null && (match[0] + match[1]) > 0) {
                    val sum = match[0] + match[1]
                    val bPct = ((match[0] * 100f) / sum).roundToInt()
                    val sPct = 100 - bPct
                    add("Current 3-step ($lastKey): BIG $bPct% (${match[0]}) vs SMALL $sPct% (${match[1]})")
                }
            }
            trigramCounts.entries
                .filter { (_, counts) -> counts[0] + counts[1] >= 3 }
                .sortedByDescending { (_, counts) -> counts[0] + counts[1] }
                .take(4)
                .forEach { (key, counts) ->
                    val sum = counts[0] + counts[1]
                    val bPct = ((counts[0] * 100f) / sum).roundToInt()
                    val sPct = 100 - bPct
                    add("After [$key]: BIG $bPct% / SMALL $sPct% ($sum samples)")
                }
        }

        return PatternStats(
            totalCount = total,
            bigCount = bigCount,
            smallCount = smallCount,
            bigPercent = bigPct,
            smallPercent = smallPct,
            currentStreakChoice = currentStreakChoice,
            currentStreakLength = currentStreakLength,
            longestBigStreak = longestBig,
            longestSmallStreak = longestSmall,
            bigAfterBigPercent = bigAfterBigPct,
            bigAfterSmallPercent = bigAfterSmallPct,
            alternationPercent = altPct,
            predictionTotalCount = predTotal,
            predictionCorrectCount = predCorrect,
            predictionAccuracyPercent = predAcc,
            averageNumber = if (numCount > 0) numSum / numCount else null,
            minNumber = minNum,
            maxNumber = maxNum,
            bigAverageNumber = if (bigNumCount > 0) bigNumSum / bigNumCount else null,
            smallAverageNumber = if (smallNumCount > 0) smallNumSum / smallNumCount else null,
            recent30Choices = descendingLogs.take(30).map { it.resolvedChoice() }.asReversed(),
            trigramInsights = trigramInsights
        )
    }

    /**
     * Builds a compact, information-dense prompt digest for Gemini AI covering
     * full-history statistics (even across thousands of logs) plus the last 140 entries.
     */
    fun buildAiAnalysisPrompt(descendingLogs: List<LogEntry>, stats: PatternStats): String {
        val chronological = descendingLogs.asReversed()
        val recentWindow = chronological.takeLast(140)

        val sb = StringBuilder()
        sb.appendLine("You are a statistical sequence and pattern analyst for a user's personal BIG/SMALL number log.")
        sb.appendLine("Analyze the historical statistics (covering ALL ${stats.totalCount} logged entries) and the recent chronological sequence to predict whether the NEXT entry is more likely to be BIG or SMALL.")
        sb.appendLine()
        sb.appendLine("=== FULL HISTORY DIGEST (${stats.totalCount} total entries) ===")
        sb.appendLine("- Distribution: BIG=${stats.bigCount} (${"%.1f".format(stats.bigPercent)}%), SMALL=${stats.smallCount} (${"%.1f".format(stats.smallPercent)}%)")
        sb.appendLine("- Current streak: ${stats.currentStreakChoice?.name ?: "NONE"} x${stats.currentStreakLength}")
        sb.appendLine("- Longest streaks: BIG max=${stats.longestBigStreak}, SMALL max=${stats.longestSmallStreak}")
        sb.appendLine("- 1-step Markov transitions:")
        sb.appendLine("  * After BIG -> BIG: ${"%.1f".format(stats.bigAfterBigPercent)}% | SMALL: ${"%.1f".format(100f - stats.bigAfterBigPercent)}%")
        sb.appendLine("  * After SMALL -> BIG: ${"%.1f".format(stats.bigAfterSmallPercent)}% | SMALL: ${"%.1f".format(100f - stats.bigAfterSmallPercent)}%")
        sb.appendLine("- Overall alternation rate (B<->S switches): ${"%.1f".format(stats.alternationPercent)}%")
        if (stats.averageNumber != null) {
            sb.appendLine("- Entered numbers: avg=${"%.2f".format(stats.averageNumber)}, min=${stats.minNumber}, max=${stats.maxNumber}")
            if (stats.bigAverageNumber != null) {
                sb.appendLine("  * BIG avg number: ${"%.2f".format(stats.bigAverageNumber)}")
            }
            if (stats.smallAverageNumber != null) {
                sb.appendLine("  * SMALL avg number: ${"%.2f".format(stats.smallAverageNumber)}")
            }
        }
        if (stats.trigramInsights.isNotEmpty()) {
            sb.appendLine("- 3-step sequence matches across full history:")
            stats.trigramInsights.forEach { sb.appendLine("  * $it") }
        }
        if (stats.predictionTotalCount > 0) {
            sb.appendLine("- Past AI prediction track record: ${stats.predictionCorrectCount}/${stats.predictionTotalCount} (${"%.1f".format(stats.predictionAccuracyPercent)}%)")
        }

        sb.appendLine()
        sb.appendLine("=== RECENT CHRONOLOGICAL LOGS (oldest -> newest, last ${recentWindow.size} entries) ===")
        val compactSeq = recentWindow.joinToString(" ") { entry ->
            val code = entry.resolvedChoice().shortCode
            if (entry.numberValue != null) "${entry.sequenceIndex}:$code(${entry.numberValue})"
            else "${entry.sequenceIndex}:$code"
        }
        sb.appendLine(compactSeq)
        sb.appendLine()
        sb.appendLine("Predict the NEXT entry (#${(descendingLogs.firstOrNull()?.sequenceIndex ?: 0L) + 1L}). Look for repeating cycles, streak exhaustion/continuation, Markov bias, alternating rhythms, and number momentum.")
        return sb.toString()
    }

    /**
     * Parses bulk pasted text like "12 B, 3 S, 9 BIG, 1 SMALL" or "84 12 65 2" (with optional threshold).
     */
    fun parseBulkImport(rawText: String, bigThreshold: Long = 5L): List<BatchLogInput> {
        val tokens = rawText
            .replace(",", " ")
            .replace(";", " ")
            .replace("\n", " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val results = mutableListOf<BatchLogInput>()
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i].trim()
            val num = token.toLongOrNull()
            if (num != null) {
                val next = tokens.getOrNull(i + 1)
                val nextChoice = parseChoiceToken(next)
                if (nextChoice != null) {
                    results.add(BatchLogInput(choice = nextChoice, numberValue = num))
                    i += 2
                    continue
                } else {
                    val inferred = if (num >= bigThreshold) Choice.BIG else Choice.SMALL
                    results.add(BatchLogInput(choice = inferred, numberValue = num))
                    i += 1
                    continue
                }
            }
            val choice = parseChoiceToken(token)
            if (choice != null) {
                val nextNum = tokens.getOrNull(i + 1)?.toLongOrNull()
                if (nextNum != null) {
                    results.add(BatchLogInput(choice = choice, numberValue = nextNum))
                    i += 2
                    continue
                } else {
                    results.add(BatchLogInput(choice = choice, numberValue = null))
                    i += 1
                    continue
                }
            }
            i += 1
        }
        return results
    }

    private fun parseChoiceToken(token: String?): Choice? {
        if (token == null) return null
        return when (token.uppercase()) {
            "B", "BIG" -> Choice.BIG
            "S", "SMALL" -> Choice.SMALL
            else -> null
        }
    }
}
