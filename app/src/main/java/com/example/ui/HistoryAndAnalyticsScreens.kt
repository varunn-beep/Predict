package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.HighlightOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Choice
import com.example.data.LogEntry
import com.example.data.PatternStats
import com.example.ui.theme.LocalBigSmallColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HistoryFilter { ALL, BIG, SMALL }

@Composable
fun LogRowItem(
    entry: LogEntry,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalBigSmallColors.current
    val choice = entry.resolvedChoice()
    val isBig = choice == Choice.BIG
    val badgeBg = if (isBig) semantic.bigContainer else semantic.smallContainer
    val badgeFg = if (isBig) semantic.onBigContainer else semantic.onSmallContainer
    val accent = if (isBig) semantic.big else semantic.small

    val formattedTime = remember(entry.createdAt) {
        val millis = entry.createdAt?.toDate()?.time
        if (millis != null) {
            SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(millis))
        } else {
            "Just now"
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "#${entry.sequenceIndex}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(56.dp)
                )

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = choice.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeFg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    if (entry.numberValue != null) {
                        Text(
                            text = "Num: ${entry.numberValue}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "No number",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val pred = entry.resolvedPredictedChoice()
                val matched = entry.matchedPrediction
                if (pred != null && matched != null) {
                    Icon(
                        imageVector = if (matched) Icons.Rounded.CheckCircle else Icons.Rounded.HighlightOff,
                        contentDescription = if (matched) "Matched AI prediction" else "Missed AI prediction",
                        tint = if (matched) semantic.big else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }

                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_log_${entry.sequenceIndex}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete log entry",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryTabContent(
    logs: List<LogEntry>,
    isBusy: Boolean,
    onDeleteLog: (String) -> Unit,
    onOpenImportDialog: () -> Unit,
    onClearAllLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filteredLogs = remember(logs, filter, searchQuery) {
        val q = searchQuery.trim()
        logs.filter { entry ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.BIG -> entry.resolvedChoice() == Choice.BIG
                HistoryFilter.SMALL -> entry.resolvedChoice() == Choice.SMALL
            }
            val matchesQuery = if (q.isEmpty()) {
                true
            } else {
                entry.numberValue?.toString()?.contains(q) == true ||
                    entry.sequenceIndex.toString().contains(q)
            }
            matchesFilter && matchesQuery
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenImportDialog,
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("bulk_import_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Bulk Import")
            }

            OutlinedButton(
                onClick = { showClearConfirm = true },
                enabled = !isBusy && logs.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("clear_all_button")
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear All")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            placeholder = { Text("Filter by number or #index") },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("history_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HistoryFilter.entries.forEach { option ->
                FilterChip(
                    selected = filter == option,
                    onClick = { filter = option },
                    label = {
                        val count = when (option) {
                            HistoryFilter.ALL -> logs.size
                            HistoryFilter.BIG -> logs.count { it.resolvedChoice() == Choice.BIG }
                            HistoryFilter.SMALL -> logs.count { it.resolvedChoice() == Choice.SMALL }
                        }
                        Text("${option.name} ($count)")
                    }
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (logs.isEmpty()) "No logs recorded yet." else "No entries match this filter.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = filteredLogs,
                    key = { it.id.ifBlank { it.sequenceIndex } }
                ) { entry ->
                    LogRowItem(
                        entry = entry,
                        onDeleteClick = { onDeleteLog(entry.id) }
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all ${logs.size} logs?") },
            text = { Text("This removes your entire logged history from cloud storage. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAllLogs()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun PatternLabTabContent(
    stats: PatternStats,
    modifier: Modifier = Modifier
) {
    val semantic = LocalBigSmallColors.current

    if (stats.totalCount == 0) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Analytics,
                    contentDescription = null,
                    tint = semantic.aiAccent,
                    modifier = Modifier.size(52.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Pattern Lab Ready",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Start logging BIG and SMALL entries (or bulk import past logs) to inspect Markov transitions, streaks, and number correlations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Full-History Distribution (${stats.totalCount} logs)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "BIG: ${stats.bigCount} (${"%.1f".format(stats.bigPercent)}%)",
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.big
                        )
                        Text(
                            text = "SMALL: ${stats.smallCount} (${"%.1f".format(stats.smallPercent)}%)",
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.small
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (stats.bigPercent / 100f).coerceIn(0f, 1f) },
                        color = semantic.big,
                        trackColor = semantic.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Max BIG streak: ${stats.longestBigStreak}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Max SMALL streak: ${stats.longestSmallStreak}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Markov Transition Probabilities",
                        style = MaterialTheme.typography.titleMedium
                    )
                    TransitionRow(
                        label = "After BIG → BIG vs SMALL",
                        bigPct = stats.bigAfterBigPercent
                    )
                    TransitionRow(
                        label = "After SMALL → BIG vs SMALL",
                        bigPct = stats.bigAfterSmallPercent
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Text(
                        text = "Alternation Rate (B ↔ S flips): ${"%.1f".format(stats.alternationPercent)}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.aiAccent
                    )
                }
            }
        }

        if (stats.trigramInsights.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "3-Step Sequence Patterns",
                            style = MaterialTheme.typography.titleMedium
                        )
                        stats.trigramInsights.forEach { insight ->
                            Text(
                                text = "• $insight",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (stats.averageNumber != null) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Number Telemetry",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Range: ${stats.minNumber} to ${stats.maxNumber} • Overall Avg: ${"%.2f".format(stats.averageNumber)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (stats.bigAverageNumber != null) {
                            Text(
                                text = "BIG Avg Number: ${"%.2f".format(stats.bigAverageNumber)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.big
                            )
                        }
                        if (stats.smallAverageNumber != null) {
                            Text(
                                text = "SMALL Avg Number: ${"%.2f".format(stats.smallAverageNumber)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.small
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransitionRow(
    label: String,
    bigPct: Float
) {
    val semantic = LocalBigSmallColors.current
    val smallPct = (100f - bigPct).coerceIn(0f, 100f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = "${"%.0f".format(bigPct)}% B / ${"%.0f".format(smallPct)}% S",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LinearProgressIndicator(
            progress = { (bigPct / 100f).coerceIn(0f, 1f) },
            color = semantic.big,
            trackColor = semantic.small,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
fun BulkImportDialog(
    onDismiss: () -> Unit,
    onImport: (rawText: String, threshold: Long) -> Unit
) {
    var rawText by remember { mutableStateOf("") }
    var thresholdText by remember { mutableStateOf("5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bulk Import Logs") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste historical numbers or choices (e.g. \"8 B, 2 S, 9 BIG\" or \"8 2 7 1\"). Plain numbers classify as BIG if ≥ threshold.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { v -> thresholdText = v.filter { it.isDigit() }.take(6) },
                    singleLine = true,
                    label = { Text("Auto BIG threshold (for plain numbers)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    label = { Text("Paste entries") },
                    placeholder = { Text("e.g. 9 B, 2 S, 7 B, 1 S, 8 B") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_import_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val threshold = thresholdText.toLongOrNull() ?: 5L
                    onImport(rawText, threshold)
                    onDismiss()
                },
                enabled = rawText.isNotBlank(),
                modifier = Modifier.testTag("confirm_bulk_import_button")
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
