package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.signOut
import com.example.data.Choice
import com.example.data.LogEntry
import com.example.data.PatternStats
import com.example.ui.theme.LocalBigSmallColors

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LOG("Predict", Icons.Rounded.TouchApp, Icons.Outlined.TouchApp),
    HISTORY("Logs", Icons.Rounded.History, Icons.Outlined.History),
    PATTERNS("Patterns", Icons.Rounded.Analytics, Icons.Outlined.Analytics)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    userEmail: String?,
    modifier: Modifier = Modifier
) {
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val stats by viewModel.statsState.collectAsStateWithLifecycle()
    val predictionState by viewModel.predictionState.collectAsStateWithLifecycle()
    val numberInput by viewModel.numberInput.collectAsStateWithLifecycle()
    val autoPredictEnabled by viewModel.autoPredictEnabled.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.LOG) }
    var showImportDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(statusBanner) {
        val message = statusBanner
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.dismissStatusBanner()
        }
    }

    if (selectedTab != AppTab.LOG) {
        BackHandler { selectedTab = AppTab.LOG }
    }

    val logs = (logsState as? LogsUiState.Success)?.logs.orEmpty()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = "${stats.totalCount} logs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LocalBigSmallColors.current.aiAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        if (logs.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.undoLastLog() },
                                modifier = Modifier.testTag("undo_last_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = "Undo last log"
                                )
                            }
                        }
                        IconButton(
                            onClick = { showImportDialog = true },
                            modifier = Modifier.testTag("top_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = "Bulk import logs"
                            )
                        }
                        IconButton(
                            onClick = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = "Sign out ${userEmail ?: ""}"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        when (val currentLogsState = logsState) {
                            is LogsUiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = LocalBigSmallColors.current.aiAccent
                                    )
                                }
                            }
                            is LogsUiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currentLogsState.message,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            is LogsUiState.Success -> {
                                when (selectedTab) {
                                    AppTab.LOG -> LogAndPredictScreen(
                                        logs = currentLogsState.logs,
                                        stats = stats,
                                        predictionState = predictionState,
                                        numberInput = numberInput,
                                        autoPredictEnabled = autoPredictEnabled,
                                        onToggleAutoPredict = viewModel::toggleAutoPredict,
                                        onAnalyzeClick = viewModel::requestPrediction,
                                        onNumberChange = viewModel::updateNumberInput,
                                        onAppendDigit = viewModel::appendDigit,
                                        onClearNumber = viewModel::clearNumberInput,
                                        onBigClick = { viewModel.logChoice(Choice.BIG) },
                                        onSmallClick = { viewModel.logChoice(Choice.SMALL) },
                                        onDeleteLog = viewModel::deleteLog,
                                        onViewAllLogs = { selectedTab = AppTab.HISTORY }
                                    )
                                    AppTab.HISTORY -> HistoryTabContent(
                                        logs = currentLogsState.logs,
                                        isBusy = isBusy,
                                        onDeleteLog = viewModel::deleteLog,
                                        onOpenImportDialog = { showImportDialog = true },
                                        onClearAllLogs = viewModel::clearAllLogs
                                    )
                                    AppTab.PATTERNS -> PatternLabTabContent(stats = stats)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        BulkImportDialog(
            onDismiss = { showImportDialog = false },
            onImport = { rawText, threshold ->
                viewModel.importBulkLogs(rawText, threshold)
            }
        )
    }
}

@Composable
private fun LogAndPredictScreen(
    logs: List<LogEntry>,
    stats: PatternStats,
    predictionState: PredictionUiState,
    numberInput: String,
    autoPredictEnabled: Boolean,
    onToggleAutoPredict: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onNumberChange: (String) -> Unit,
    onAppendDigit: (Int) -> Unit,
    onClearNumber: () -> Unit,
    onBigClick: () -> Unit,
    onSmallClick: () -> Unit,
    onDeleteLog: (String) -> Unit,
    onViewAllLogs: () -> Unit
) {
    val latestLogsPreview = remember(logs) { logs.take(15) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "prediction_bar") {
            UpcomingPredictionBar(
                predictionState = predictionState,
                stats = stats,
                autoPredictEnabled = autoPredictEnabled,
                onToggleAutoPredict = onToggleAutoPredict,
                onAnalyzeClick = onAnalyzeClick
            )
        }

        item(key = "choice_console") {
            NumberAndChoiceConsole(
                numberInput = numberInput,
                onNumberChange = onNumberChange,
                onAppendDigit = onAppendDigit,
                onClearNumber = onClearNumber,
                onBigClick = onBigClick,
                onSmallClick = onSmallClick,
                stats = stats
            )
        }

        item(key = "recent_ribbon") {
            RecentSequenceRibbon(descendingLogs = logs)
        }

        if (latestLogsPreview.isNotEmpty()) {
            item(key = "latest_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Latest Entries",
                        style = MaterialTheme.typography.titleMedium
                    )
                    if (logs.size > 15) {
                        TextButton(onClick = onViewAllLogs) {
                            Text("View all ${logs.size}")
                        }
                    }
                }
            }

            items(
                items = latestLogsPreview,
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
