package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.PatternPredictorService
import com.example.data.Choice
import com.example.data.LogEntry
import com.example.data.LogRepository
import com.example.data.PatternAnalyzer
import com.example.data.PatternStats
import com.example.data.PredictionResult
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

sealed interface LogsUiState {
    data object Loading : LogsUiState
    data class Success(val logs: List<LogEntry>) : LogsUiState
    data class Error(val message: String) : LogsUiState
}

sealed interface PredictionUiState {
    data object Idle : PredictionUiState
    data object Loading : PredictionUiState
    data class Success(val result: PredictionResult) : PredictionUiState
    data class Error(val message: String) : PredictionUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: LogRepository,
    private val predictor: PatternPredictorService,
    private val currentUserId: String
) : ViewModel() {

    val logsState: StateFlow<LogsUiState> = repository.observeLogs(currentUserId)
        .map<List<LogEntry>, LogsUiState> { LogsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing logs", rootError)
            emit(LogsUiState.Error(rootError.localizedMessage ?: "Failed to load logs"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LogsUiState.Loading
        )

    val statsState: StateFlow<PatternStats> = logsState
        .mapLatest { state ->
            when (state) {
                is LogsUiState.Success -> PatternAnalyzer.computeStats(state.logs)
                else -> PatternStats()
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = PatternStats()
        )

    private val _predictionState = MutableStateFlow<PredictionUiState>(PredictionUiState.Idle)
    val predictionState: StateFlow<PredictionUiState> = _predictionState.asStateFlow()

    private val _numberInput = MutableStateFlow("")
    val numberInput: StateFlow<String> = _numberInput.asStateFlow()

    private val _autoPredictEnabled = MutableStateFlow(true)
    val autoPredictEnabled: StateFlow<Boolean> = _autoPredictEnabled.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var localHighWaterSeq = 0L
    private var autoPredictJob: Job? = null
    private var activePredictionJob: Job? = null
    private var lastAutoPredictedCount = -1

    init {
        viewModelScope.launch {
            logsState.collect { state ->
                if (state is LogsUiState.Success) {
                    val serverMax = state.logs.maxOfOrNull { it.sequenceIndex } ?: 0L
                    if (serverMax > localHighWaterSeq) {
                        localHighWaterSeq = serverMax
                    }
                    // On initial load with existing logs, run one AI prediction automatically.
                    if (state.logs.isNotEmpty() &&
                        lastAutoPredictedCount == -1 &&
                        _predictionState.value is PredictionUiState.Idle &&
                        _autoPredictEnabled.value
                    ) {
                        lastAutoPredictedCount = state.logs.size
                        triggerPrediction(state.logs)
                    } else if (state.logs.isEmpty()) {
                        localHighWaterSeq = 0L
                        lastAutoPredictedCount = 0
                        if (_predictionState.value !is PredictionUiState.Idle) {
                            _predictionState.value = PredictionUiState.Idle
                        }
                    }
                }
            }
        }
    }

    fun updateNumberInput(value: String) {
        val cleaned = buildString {
            value.forEachIndexed { idx, ch ->
                if (ch.isDigit() || (idx == 0 && ch == '-')) append(ch)
            }
        }
        if (cleaned.length <= 10) {
            _numberInput.value = cleaned
        }
    }

    fun appendDigit(digit: Int) {
        val current = _numberInput.value
        if (current.length < 10) {
            _numberInput.value = if (current == "0") digit.toString() else "$current$digit"
        }
    }

    fun clearNumberInput() {
        _numberInput.value = ""
    }

    fun dismissStatusBanner() {
        _statusBanner.value = null
    }

    fun toggleAutoPredict() {
        val next = !_autoPredictEnabled.value
        _autoPredictEnabled.value = next
        if (next) {
            val logs = (logsState.value as? LogsUiState.Success)?.logs.orEmpty()
            if (logs.isNotEmpty() && _predictionState.value !is PredictionUiState.Loading) {
                triggerPrediction(logs)
            }
        }
    }

    fun logChoice(choice: Choice) {
        val rawNumber = _numberInput.value.trim()
        val parsedNumber: Long? = if (rawNumber.isEmpty() || rawNumber == "-") {
            null
        } else {
            val num = rawNumber.toLongOrNull()
            if (num == null) {
                _statusBanner.value = "Please enter a valid whole number."
                return
            }
            if (num !in -1_000_000_000L..1_000_000_000L) {
                _statusBanner.value = "Number must be within ±1,000,000,000."
                return
            }
            num
        }

        val activePrediction = (_predictionState.value as? PredictionUiState.Success)
            ?.result
            ?.predictedChoice

        val currentLogs = (logsState.value as? LogsUiState.Success)?.logs.orEmpty()
        val serverMax = currentLogs.maxOfOrNull { it.sequenceIndex } ?: 0L
        val nextSeq = maxOf(serverMax, localHighWaterSeq) + 1L
        localHighWaterSeq = nextSeq

        _numberInput.value = ""

        viewModelScope.launch {
            val result = repository.addLog(
                userId = currentUserId,
                sequenceIndex = nextSeq,
                choice = choice,
                numberValue = parsedNumber,
                predictedChoice = activePrediction
            )
            result.onFailure { err ->
                Log.e(TAG, "Failed to log choice", err)
                _statusBanner.value = err.localizedMessage ?: "Failed to save log entry."
            }.onSuccess {
                if (_autoPredictEnabled.value) {
                    scheduleDebouncedPrediction()
                }
            }
        }
    }

    private fun scheduleDebouncedPrediction() {
        autoPredictJob?.cancel()
        autoPredictJob = viewModelScope.launch {
            delay(450L)
            val logs = (logsState.value as? LogsUiState.Success)?.logs.orEmpty()
            if (logs.isNotEmpty()) {
                lastAutoPredictedCount = logs.size
                triggerPrediction(logs)
            }
        }
    }

    fun requestPrediction() {
        val logs = (logsState.value as? LogsUiState.Success)?.logs.orEmpty()
        if (logs.isEmpty()) {
            _statusBanner.value = "Log at least 1 entry so AI can analyze your pattern."
            return
        }
        autoPredictJob?.cancel()
        lastAutoPredictedCount = logs.size
        triggerPrediction(logs)
    }

    private fun triggerPrediction(logsSnapshot: List<LogEntry>) {
        activePredictionJob?.cancel()
        activePredictionJob = viewModelScope.launch {
            _predictionState.value = PredictionUiState.Loading
            try {
                val stats = PatternAnalyzer.computeStats(logsSnapshot)
                val prediction = predictor.predictNext(logsSnapshot, stats)
                _predictionState.value = PredictionUiState.Success(prediction)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI prediction timed out", e)
                _predictionState.value = PredictionUiState.Error(
                    "AI analysis timed out. Tap Analyze to retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: ResponseStoppedException) {
                Log.e(TAG, "AI response stopped early", e)
                _predictionState.value = PredictionUiState.Error(
                    "AI response was truncated. Please tap Analyze again."
                )
            } catch (e: Exception) {
                Log.e(TAG, "AI prediction failed", e)
                _predictionState.value = PredictionUiState.Error(
                    e.localizedMessage ?: "Unable to generate AI prediction."
                )
            }
        }
    }

    fun undoLastLog() {
        val latest = (logsState.value as? LogsUiState.Success)?.logs?.firstOrNull()
        if (latest == null) {
            _statusBanner.value = "No logged entries to undo."
            return
        }
        deleteLog(latest.id)
    }

    fun deleteLog(logId: String) {
        if (logId.isBlank()) return
        viewModelScope.launch {
            val res = repository.deleteLog(currentUserId, logId)
            res.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to delete log."
            }
        }
    }

    fun importBulkLogs(rawText: String, bigThreshold: Long) {
        val parsed = PatternAnalyzer.parseBulkImport(rawText, bigThreshold)
        if (parsed.isEmpty()) {
            _statusBanner.value = "No valid entries found. Try e.g. \"12 B, 3 S, 9 BIG\" or \"8 2 7 1\"."
            return
        }
        val currentLogs = (logsState.value as? LogsUiState.Success)?.logs.orEmpty()
        val startSeq = maxOf(currentLogs.maxOfOrNull { it.sequenceIndex } ?: 0L, localHighWaterSeq) + 1L
        localHighWaterSeq = startSeq + parsed.size - 1L

        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addLogsBatch(currentUserId, startSeq, parsed)
            _isBusy.value = false
            res.onSuccess { count ->
                _statusBanner.value = "Imported $count entries into your log."
                if (_autoPredictEnabled.value) {
                    scheduleDebouncedPrediction()
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Bulk import failed."
            }
        }
    }

    fun clearAllLogs() {
        val ids = (logsState.value as? LogsUiState.Success)?.logs?.map { it.id }.orEmpty()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.clearAllLogs(currentUserId, ids)
            _isBusy.value = false
            res.onSuccess {
                localHighWaterSeq = 0L
                _predictionState.value = PredictionUiState.Idle
                _statusBanner.value = "Cleared all logged entries."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to clear logs."
            }
        }
    }
}
