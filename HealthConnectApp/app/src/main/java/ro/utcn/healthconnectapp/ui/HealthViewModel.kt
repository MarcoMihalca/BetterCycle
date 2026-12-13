package ro.utcn.healthconnectapp.ui

import android.app.Application
import android.os.RemoteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ro.utcn.healthconnectapp.ai.GeminiCoachClient
import ro.utcn.healthconnectapp.data.AiCoachUiState
import ro.utcn.healthconnectapp.data.ApiKeyStore
import ro.utcn.healthconnectapp.data.ChatMessage
import ro.utcn.healthconnectapp.data.HealthConnectAvailability
import ro.utcn.healthconnectapp.data.HealthConnectClientWrapper
import ro.utcn.healthconnectapp.data.HealthDashboardData
import ro.utcn.healthconnectapp.data.HealthUiState
import ro.utcn.healthconnectapp.data.TimeRange
import ro.utcn.healthconnectapp.ml.CyclingEffortMlEngine
import ro.utcn.healthconnectapp.ml.CyclingEffortPrediction
import ro.utcn.healthconnectapp.ml.CyclingMlInput
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * ViewModel principal pentru CycleHealth.
 * Gestionează Google Health Connect, inferența ML on-device și Antrenorul AI (Gemini).
 */
class HealthViewModel(application: Application) : AndroidViewModel(application) {

    private val wrapper = HealthConnectClientWrapper(application.applicationContext)
    private val apiKeyStore = ApiKeyStore(application.applicationContext)
    private val geminiCoachClient: GeminiCoachClient by lazy {
        GeminiCoachClient.fromAssets(application.applicationContext)
    }
    private val mlEngine: CyclingEffortMlEngine? by lazy {
        runCatching { CyclingEffortMlEngine.fromAssets(application.applicationContext) }.getOrNull()
    }

    private val _uiState = MutableStateFlow<HealthUiState>(HealthUiState.Loading)
    val uiState: StateFlow<HealthUiState> = _uiState.asStateFlow()

    private val _mlActiveInput = MutableStateFlow(defaultMlInput())
    val mlActiveInput: StateFlow<CyclingMlInput> = _mlActiveInput.asStateFlow()

    private val _isMlWhatIfMode = MutableStateFlow(false)
    val isMlWhatIfMode: StateFlow<Boolean> = _isMlWhatIfMode.asStateFlow()

    /** Predicție derivată strict din datele reale Google Health Connect (null când nu există date). */
    private val _realMlPrediction = MutableStateFlow<CyclingEffortPrediction?>(null)
    val realMlPrediction: StateFlow<CyclingEffortPrediction?> = _realMlPrediction.asStateFlow()

    /** Predicția activă pentru Tab 1 (Analiză ML): simulare What-If dacă e activă, altfel date reale. */
    private val _mlPrediction = MutableStateFlow<CyclingEffortPrediction?>(null)
    val mlPrediction: StateFlow<CyclingEffortPrediction?> = _mlPrediction.asStateFlow()

    private val _aiState = MutableStateFlow(
        AiCoachUiState(
            apiKeyConfigured = apiKeyStore.isConfigured(),
            maskedApiKey = apiKeyStore.maskedKey()
        )
    )
    val aiState: StateFlow<AiCoachUiState> = _aiState.asStateFlow()

    val readPermissions: Set<String>
        get() = wrapper.readPermissions

    val allPermissions: Set<String>
        get() = wrapper.allPermissions

    /** Permisiunile cerute la onboarding — corespund celor 5 metrici de citire afișate utilizatorului. */
    val requiredPermissions: Set<String> = wrapper.readPermissions

    private var currentTimeRange: TimeRange = TimeRange.TODAY
    private var lastMissingReadPermissionsCount: Int = 0
    private var lastLoadedData: HealthDashboardData? = null
    private var mlCustomInput: CyclingMlInput? = null

    fun checkAndLoad() {
        viewModelScope.launch {
            val availability = wrapper.checkAvailability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                _uiState.value = HealthUiState.Unavailable(availability)
                return@launch
            }

            try {
                val granted = wrapper.getGrantedPermissions()
                val missingReadCount = wrapper.readPermissions.count { it !in granted }
                val grantedReadCount = wrapper.readPermissions.size - missingReadCount
                lastMissingReadPermissionsCount = missingReadCount

                if (grantedReadCount == 0) {
                    _uiState.value = HealthUiState.NeedsPermissions(
                        grantedCount = 0,
                        totalCount = wrapper.readPermissions.size
                    )
                    return@launch
                }

                val preservedMessage = (_uiState.value as? HealthUiState.Ready)?.statusMessage
                loadDashboardData(
                    showRefreshing = _uiState.value is HealthUiState.Ready,
                    statusMessage = preservedMessage,
                    missingReadPermissionsCount = missingReadCount
                )
            } catch (e: Exception) {
                _uiState.value = HealthUiState.Error(mapExceptionToRomanianMessage(e))
            }
        }
    }

    fun onPermissionsResult(granted: Set<String>) {
        viewModelScope.launch {
            val missingReadCount = wrapper.readPermissions.count { it !in granted }
            val grantedReadCount = wrapper.readPermissions.size - missingReadCount
            lastMissingReadPermissionsCount = missingReadCount

            if (grantedReadCount == 0) {
                _uiState.value = HealthUiState.NeedsPermissions(
                    grantedCount = 0,
                    totalCount = wrapper.readPermissions.size
                )
                return@launch
            }

            val statusMessage = if (missingReadCount > 0) {
                "Au fost acordate $grantedReadCount din ${wrapper.readPermissions.size} permisiuni de citire."
            } else {
                null
            }
            loadDashboardData(
                showRefreshing = false,
                statusMessage = statusMessage,
                missingReadPermissionsCount = missingReadCount
            )
        }
    }

    fun selectTimeRange(range: TimeRange) {
        if (range == currentTimeRange && _uiState.value is HealthUiState.Ready) return
        currentTimeRange = range
        viewModelScope.launch {
            loadDashboardData(
                showRefreshing = _uiState.value is HealthUiState.Ready,
                missingReadPermissionsCount = lastMissingReadPermissionsCount
            )
        }
    }

    fun refresh() {
        if (_uiState.value is HealthUiState.Ready) {
            viewModelScope.launch {
                loadDashboardData(
                    showRefreshing = true,
                    missingReadPermissionsCount = lastMissingReadPermissionsCount
                )
            }
        } else {
            checkAndLoad()
        }
    }

    fun insertEmulatorSampleData() {
        viewModelScope.launch {
            val availability = wrapper.checkAvailability()
            if (availability != HealthConnectAvailability.AVAILABLE) {
                _uiState.value = HealthUiState.Unavailable(availability)
                return@launch
            }

            try {
                val granted = wrapper.getGrantedPermissions()
                val missingReadCount = wrapper.readPermissions.count { it !in granted }
                lastMissingReadPermissionsCount = missingReadCount

                if (!granted.containsAll(wrapper.writePermissions)) {
                    val current = _uiState.value
                    val message = "Acordă permisiunile de scriere pentru a adăuga date de test."
                    if (current is HealthUiState.Ready) {
                        _uiState.value = current.copy(
                            statusMessage = message,
                            missingReadPermissionsCount = missingReadCount
                        )
                    } else {
                        _uiState.value = HealthUiState.NeedsPermissions(
                            grantedCount = wrapper.readPermissions.size - missingReadCount,
                            totalCount = wrapper.readPermissions.size
                        )
                    }
                    return@launch
                }

                val current = _uiState.value
                if (current is HealthUiState.Ready) {
                    _uiState.value = current.copy(isRefreshing = true)
                }

                wrapper.insertSampleDataForEmulator()
                loadDashboardData(
                    showRefreshing = false,
                    statusMessage = "Tură de ciclism (Feleacu, 24,6 km) adăugată în Google Health Connect.",
                    missingReadPermissionsCount = missingReadCount
                )
            } catch (e: Exception) {
                val current = _uiState.value
                val message = mapExceptionToRomanianMessage(e)
                if (current is HealthUiState.Ready) {
                    _uiState.value = current.copy(isRefreshing = false, statusMessage = message)
                } else {
                    _uiState.value = HealthUiState.Error(message)
                }
            }
        }
    }

    fun clearStatusMessage() {
        val current = _uiState.value
        if (current is HealthUiState.Ready && current.statusMessage != null) {
            _uiState.value = current.copy(statusMessage = null)
        }
    }

    fun updateMlWhatIf(input: CyclingMlInput) {
        val sanitized = sanitizeWhatIfInput(input)
        mlCustomInput = sanitized
        _isMlWhatIfMode.value = true
        _mlActiveInput.value = sanitized
        _mlPrediction.value = predictSafe(sanitized)
    }

    fun resetMlToHealthConnect() {
        mlCustomInput = null
        _isMlWhatIfMode.value = false
        val derived = deriveMlInputFromHealthData(lastLoadedData)
        _mlActiveInput.value = derived
        _mlPrediction.value = _realMlPrediction.value
    }

    fun saveGeminiApiKey(key: String) {
        apiKeyStore.saveApiKey(key)
        _aiState.value = _aiState.value.copy(
            apiKeyConfigured = apiKeyStore.isConfigured(),
            maskedApiKey = apiKeyStore.maskedKey(),
            errorMessage = null
        )
    }

    fun clearGeminiApiKey() {
        apiKeyStore.clearApiKey()
        _aiState.value = _aiState.value.copy(
            apiKeyConfigured = apiKeyStore.isConfigured(),
            maskedApiKey = apiKeyStore.maskedKey(),
            errorMessage = null
        )
    }

    fun sendCoachQuestion(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || _aiState.value.isSending) return

        val apiKey = apiKeyStore.getApiKey()
        if (apiKey.isBlank()) {
            _aiState.value = _aiState.value.copy(
                apiKeyConfigured = false,
                maskedApiKey = "",
                errorMessage = "Configurează cheia API Google AI Studio pentru a întreba Antrenorul AI.",
                lastFailedQuestion = trimmed
            )
            return
        }

        val previousHistory = _aiState.value.messages
        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed,
            timestampLabel = currentTimeLabel()
        )
        _aiState.value = _aiState.value.copy(
            messages = previousHistory + userMessage,
            isSending = true,
            errorMessage = null,
            lastFailedQuestion = null
        )

        val currentData = (_uiState.value as? HealthUiState.Ready)?.data ?: lastLoadedData
        val realPrediction = _realMlPrediction.value
        val activeRange = currentTimeRange

        viewModelScope.launch {
            val result = geminiCoachClient.askCoach(
                apiKey = apiKey,
                question = trimmed,
                history = previousHistory,
                data = currentData,
                prediction = realPrediction,
                timeRange = activeRange
            )
            result.onSuccess { reply ->
                val coachMessage = ChatMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = reply,
                    timestampLabel = currentTimeLabel()
                )
                val latest = _aiState.value
                _aiState.value = latest.copy(
                    messages = latest.messages + coachMessage,
                    isSending = false,
                    errorMessage = null,
                    lastFailedQuestion = null
                )
            }.onFailure { error ->
                val latest = _aiState.value
                _aiState.value = latest.copy(
                    messages = latest.messages.filterNot { it.id == userMessage.id },
                    isSending = false,
                    errorMessage = error.message
                        ?: "Nu am putut obține răspunsul de la Antrenorul AI.",
                    lastFailedQuestion = trimmed
                )
            }
        }
    }

    fun retryLastCoachQuestion() {
        val failed = _aiState.value.lastFailedQuestion ?: return
        sendCoachQuestion(failed)
    }

    fun dismissCoachError() {
        _aiState.value = _aiState.value.copy(
            errorMessage = null,
            lastFailedQuestion = null
        )
    }

    fun clearCoachChat() {
        _aiState.value = _aiState.value.copy(
            messages = emptyList(),
            errorMessage = null,
            lastFailedQuestion = null
        )
    }

    private suspend fun loadDashboardData(
        showRefreshing: Boolean,
        statusMessage: String? = null,
        missingReadPermissionsCount: Int = lastMissingReadPermissionsCount
    ) {
        val previous = _uiState.value
        if (showRefreshing && previous is HealthUiState.Ready) {
            _uiState.value = previous.copy(
                timeRange = currentTimeRange,
                isRefreshing = true,
                missingReadPermissionsCount = missingReadPermissionsCount
            )
        } else if (previous !is HealthUiState.Ready) {
            _uiState.value = HealthUiState.Loading
        }

        try {
            val data = wrapper.readDashboardData(currentTimeRange)
            lastLoadedData = data
            val derived = deriveMlInputFromHealthData(data)
            val realPred = if (data.isEmpty()) null else predictSafe(derived)
            _realMlPrediction.value = realPred
            if (mlCustomInput == null) {
                _mlActiveInput.value = derived
                _mlPrediction.value = realPred
            }
            _uiState.value = HealthUiState.Ready(
                data = data,
                timeRange = currentTimeRange,
                isRefreshing = false,
                statusMessage = statusMessage,
                missingReadPermissionsCount = missingReadPermissionsCount
            )
        } catch (e: Exception) {
            _uiState.value = HealthUiState.Error(mapExceptionToRomanianMessage(e))
        }
    }

    private fun predictSafe(input: CyclingMlInput): CyclingEffortPrediction? =
        runCatching { mlEngine?.predict(input) }.getOrNull()

    private fun sanitizeWhatIfInput(input: CyclingMlInput): CyclingMlInput {
        val avgHr = if (input.avgHeartRateBpm > 0) input.avgHeartRateBpm else 145
        val maxHr = if (input.maxHeartRateBpm > 0) {
            maxOf(input.maxHeartRateBpm, avgHr)
        } else {
            (avgHr + 18).coerceAtMost(200)
        }
        val distKm = if (input.distanceKm > 0.0) input.distanceKm else 20.0
        val durMin = if (input.durationMinutes > 0.0) input.durationMinutes else 50.0
        val speedKmh = if (input.avgSpeedKmh > 0.0) {
            input.avgSpeedKmh
        } else {
            distKm / (durMin / 60.0)
        }
        val kcal = if (input.caloriesKcal > 0.0) {
            input.caloriesKcal
        } else {
            durMin * 10.5
        }
        return input.copy(
            avgHeartRateBpm = avgHr,
            maxHeartRateBpm = maxHr,
            distanceKm = distKm,
            durationMinutes = durMin,
            avgSpeedKmh = speedKmh,
            caloriesKcal = kcal
        )
    }

    private fun deriveMlInputFromHealthData(data: HealthDashboardData?): CyclingMlInput {
        if (data == null || data.isEmpty()) return defaultMlInput()
        val distanceKm = (data.distanceMeters / 1000.0).coerceAtLeast(0.0)
        val durationMin = if (data.totalCyclingMinutes > 0L) {
            data.totalCyclingMinutes.toDouble()
        } else {
            data.exercises.sumOf { it.durationMinutes }.toDouble()
        }
        val avgSpeed = when {
            data.avgSpeedKmh > 0.0 -> data.avgSpeedKmh
            durationMin > 0.0 && distanceKm > 0.0 -> distanceKm / (durationMin / 60.0)
            else -> 0.0
        }
        return CyclingMlInput(
            avgHeartRateBpm = data.heartRate?.averageBpm ?: 0,
            maxHeartRateBpm = data.heartRate?.maxBpm ?: 0,
            distanceKm = distanceKm,
            durationMinutes = durationMin,
            avgSpeedKmh = avgSpeed,
            caloriesKcal = data.totalCaloriesKcal.coerceAtLeast(0.0)
        )
    }

    private fun defaultMlInput(): CyclingMlInput = CyclingMlInput(
        avgHeartRateBpm = 0,
        maxHeartRateBpm = 0,
        distanceKm = 0.0,
        durationMinutes = 0.0,
        avgSpeedKmh = 0.0,
        caloriesKcal = 0.0
    )

    private fun currentTimeLabel(): String =
        DateTimeFormatter.ofPattern("HH:mm", Locale("ro", "RO"))
            .format(LocalTime.now(ZoneId.systemDefault()))

    private fun mapExceptionToRomanianMessage(e: Exception): String = when (e) {
        is SecurityException ->
            "Lipsesc permisiunile necesare în Google Health Connect. Verifică accesul aplicației și încearcă din nou."
        is IllegalStateException ->
            "Serviciul Google Health Connect nu este pregătit momentan. Încearcă din nou în câteva secunde."
        is RemoteException ->
            "Conexiunea cu Google Health Connect a fost întreruptă. Încearcă din nou."
        else ->
            "Nu am putut comunica cu Google Health Connect. Verifică setările și încearcă din nou."
    }
}
