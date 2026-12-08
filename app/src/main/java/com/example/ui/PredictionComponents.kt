package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Choice
import com.example.data.LogEntry
import com.example.data.PatternStats
import com.example.ui.theme.LocalBigSmallColors

@Composable
fun UpcomingPredictionBar(
    predictionState: PredictionUiState,
    stats: PatternStats,
    autoPredictEnabled: Boolean,
    onToggleAutoPredict: () -> Unit,
    onAnalyzeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalBigSmallColors.current
    var expanded by remember { mutableStateOf(false) }

    val predictedChoice = (predictionState as? PredictionUiState.Success)?.result?.predictedChoice
    val accentColor by animateColorAsState(
        targetValue = when (predictedChoice) {
            Choice.BIG -> semantic.big
            Choice.SMALL -> semantic.small
            null -> semantic.aiAccent
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "prediction_accent"
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("prediction_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .clickable(enabled = predictionState is PredictionUiState.Success) {
                    expanded = !expanded
                }
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentColor.copy(alpha = 0.18f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (predictionState is PredictionUiState.Loading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = accentColor,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = "AI Prediction",
                                    tint = accentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = stringResource(R.string.upcoming_prediction_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        when (predictionState) {
                            is PredictionUiState.Idle -> {
                                Text(
                                    text = if (stats.totalCount == 0) "LOG TO START" else "READY TO ANALYZE",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            is PredictionUiState.Loading -> {
                                Text(
                                    text = "ANALYZING ${stats.totalCount} LOGS…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = semantic.aiAccent
                                )
                            }
                            is PredictionUiState.Success -> {
                                val result = predictionState.result
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = result.predictedChoice.label,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = accentColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accentColor.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "${result.confidencePercent}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = accentColor,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = result.patternLabel,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            is PredictionUiState.Error -> {
                                Text(
                                    text = "AI UNAVAILABLE",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = autoPredictEnabled,
                        onClick = onToggleAutoPredict,
                        label = {
                            Text(
                                text = "Auto",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = semantic.aiContainer,
                            selectedLabelColor = semantic.onAiContainer
                        ),
                        modifier = Modifier.testTag("auto_predict_chip")
                    )

                    IconButton(
                        onClick = onAnalyzeClick,
                        enabled = predictionState !is PredictionUiState.Loading,
                        modifier = Modifier.testTag("analyze_now_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Analyze pattern now",
                            tint = semantic.aiAccent
                        )
                    }

                    if (predictionState is PredictionUiState.Success) {
                        IconButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier.testTag("expand_prediction_button")
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (expanded) "Collapse AI analysis" else "Expand AI analysis",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (predictionState is PredictionUiState.Error) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = predictionState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (stats.predictionTotalCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "AI Track Record: ${stats.predictionCorrectCount}/${stats.predictionTotalCount} (${"%.0f".format(stats.predictionAccuracyPercent)}%)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (predictionState is PredictionUiState.Success) {
                        Text(
                            text = if (expanded) "Hide details" else "Tap for pattern details",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded && predictionState is PredictionUiState.Success,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                val result = (predictionState as? PredictionUiState.Success)?.result
                if (result != null) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = result.reasoning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (result.keySignals.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            result.keySignals.forEach { signal ->
                                Text(
                                    text = "• $signal",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Number Hint: ${result.suggestedNumberHint}",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.aiAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NumberAndChoiceConsole(
    numberInput: String,
    onNumberChange: (String) -> Unit,
    onAppendDigit: (Int) -> Unit,
    onClearNumber: () -> Unit,
    onBigClick: () -> Unit,
    onSmallClick: () -> Unit,
    stats: PatternStats,
    modifier: Modifier = Modifier
) {
    val semantic = LocalBigSmallColors.current

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = numberInput,
                onValueChange = onNumberChange,
                singleLine = true,
                label = { Text(stringResource(R.string.number_input_hint)) },
                placeholder = { Text("Type a number before tapping BIG or SMALL") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { }),
                trailingIcon = {
                    if (numberInput.isNotEmpty()) {
                        IconButton(
                            onClick = onClearNumber,
                            modifier = Modifier.testTag("clear_number_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear number"
                            )
                        }
                    }
                },
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                ),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = semantic.aiAccent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("number_input")
            )

            // Quick single-tap digit strip 0..9 + backspace for effortless number entry
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items((0..9).toList()) { digit ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAppendDigit(digit) }
                            .testTag("quick_digit_$digit")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = digit.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (numberInput.isNotEmpty()) {
                                    onNumberChange(numberInput.dropLast(1))
                                }
                            }
                            .testTag("backspace_digit_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Backspace,
                                contentDescription = "Backspace digit",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Two primary side-by-side option buttons: BIG on left, SMALL on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LEFT SIDE: BIG
                FilledTonalButton(
                    onClick = onBigClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = semantic.big,
                        contentColor = semantic.onBig
                    ),
                    contentPadding = PaddingValues(vertical = 18.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 84.dp)
                        .testTag("big_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.big_label),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (stats.totalCount > 0) {
                                "${stats.bigCount} (${"%.0f".format(stats.bigPercent)}%)"
                            } else {
                                "Log BIG"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.onBig.copy(alpha = 0.85f)
                        )
                    }
                }

                // RIGHT SIDE: SMALL
                FilledTonalButton(
                    onClick = onSmallClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = semantic.small,
                        contentColor = semantic.onSmall
                    ),
                    contentPadding = PaddingValues(vertical = 18.dp, horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 84.dp)
                        .testTag("small_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.small_label),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (stats.totalCount > 0) {
                                "${stats.smallCount} (${"%.0f".format(stats.smallPercent)}%)"
                            } else {
                                "Log SMALL"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.onSmall.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (stats.totalCount > 0) {
                val ratio = (stats.bigPercent / 100f).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "BIG ${"%.1f".format(stats.bigPercent)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.big
                        )
                        val streakText = stats.currentStreakChoice?.let {
                            "Streak: ${it.label} ×${stats.currentStreakLength}"
                        } ?: ""
                        Text(
                            text = streakText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "SMALL ${"%.1f".format(stats.smallPercent)}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.small
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = semantic.big,
                        trackColor = semantic.small.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }
        }
    }
}

@Composable
fun RecentSequenceRibbon(
    descendingLogs: List<LogEntry>,
    modifier: Modifier = Modifier
) {
    val semantic = LocalBigSmallColors.current
    val recent = remember(descendingLogs) { descendingLogs.take(24).asReversed() }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Recent Sequence (${descendingLogs.size} total)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Oldest → Newest",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (recent.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Tap BIG or SMALL above to log your first entry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(recent, key = { it.id.ifBlank { it.sequenceIndex } }) { entry ->
                    val isBig = entry.resolvedChoice() == Choice.BIG
                    val chipBg = if (isBig) semantic.bigContainer else semantic.smallContainer
                    val chipFg = if (isBig) semantic.onBigContainer else semantic.onSmallContainer
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = chipBg,
                        border = BorderStroke(
                            1.dp,
                            (if (isBig) semantic.big else semantic.small).copy(alpha = 0.5f)
                        )
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = entry.resolvedChoice().shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = chipFg,
                                fontWeight = FontWeight.Bold
                            )
                            if (entry.numberValue != null) {
                                Text(
                                    text = entry.numberValue.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipFg.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
