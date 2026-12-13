package ro.utcn.healthconnectapp.data

import androidx.health.connect.client.records.ExerciseSessionRecord
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class TimeRange(val label: String, val days: Long) {
    TODAY("Azi", 1L),
    LAST_7_DAYS("7 zile", 7L)
}

enum class HealthConnectAvailability {
    AVAILABLE,
    NOT_INSTALLED,
    UPDATE_REQUIRED,
    NOT_SUPPORTED
}

data class HeartRateSummary(
    val averageBpm: Int,
    val minBpm: Int,
    val maxBpm: Int,
    val sampleCount: Int
)

data class ExerciseItem(
    val title: String,
    val typeLabel: String,
    val durationMinutes: Long,
    val startTimeFormatted: String
)

data class HealthDashboardData(
    val steps: Long,
    val heartRate: HeartRateSummary?,
    val totalCaloriesKcal: Double,
    val distanceMeters: Double,
    val exercises: List<ExerciseItem>,
    val lastUpdatedLabel: String,
    val totalCyclingMinutes: Long = 0L,
    val avgSpeedKmh: Double = 0.0,
    val cyclingSessionCount: Int = 0
) {
    fun isEmpty(): Boolean =
        steps == 0L &&
            heartRate == null &&
            totalCaloriesKcal <= 0.0 &&
            distanceMeters <= 0.0 &&
            exercises.isEmpty()
}

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val timestampLabel: String
)

data class AiCoachUiState(
    val apiKeyConfigured: Boolean = false,
    val maskedApiKey: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val lastFailedQuestion: String? = null
)

sealed interface HealthUiState {
    data object Loading : HealthUiState
    data class Unavailable(val availability: HealthConnectAvailability) : HealthUiState
    data class NeedsPermissions(val grantedCount: Int, val totalCount: Int) : HealthUiState
    data class Ready(
        val data: HealthDashboardData,
        val timeRange: TimeRange,
        val isRefreshing: Boolean = false,
        val statusMessage: String? = null,
        val missingReadPermissionsCount: Int = 0
    ) : HealthUiState
    data class Error(val message: String) : HealthUiState
}

/**
 * Calculează media, minimul și maximul pulsului dintr-o listă de valori BPM.
 * Returnează null dacă nu există eșantioane valide (> 0).
 */
fun summarizeHeartRate(samples: List<Long>): HeartRateSummary? {
    val valid = samples.filter { it > 0L }
    if (valid.isEmpty()) return null
    return HeartRateSummary(
        averageBpm = valid.average().roundToInt(),
        minBpm = valid.min().toInt(),
        maxBpm = valid.max().toInt(),
        sampleCount = valid.size
    )
}

/**
 * Formatează numărul de pași cu separator românesc de mii (ex: 12.450).
 */
fun formatSteps(steps: Long): String {
    val safeSteps = steps.coerceAtLeast(0L)
    val symbols = DecimalFormatSymbols(Locale("ro", "RO")).apply {
        groupingSeparator = '.'
    }
    return DecimalFormat("#,###", symbols).format(safeSteps)
}

/**
 * Formatează distanța din metri în kilometri cu o zecimală (ex: 5,4 km).
 */
fun formatDistanceKm(meters: Double): String {
    val safeKm = (meters.takeIf { it.isFinite() } ?: 0.0).coerceAtLeast(0.0) / 1000.0
    val symbols = DecimalFormatSymbols(Locale("ro", "RO")).apply {
        decimalSeparator = ','
    }
    return "${DecimalFormat("0.0", symbols).format(safeKm)} km"
}

/**
 * Formatează viteza medie de ciclism cu o zecimală (ex: 25,4 km/h) sau "—" când nu există date.
 */
fun formatSpeedKmh(kmh: Double): String {
    if (!kmh.isFinite() || kmh <= 0.0) return "—"
    val symbols = DecimalFormatSymbols(Locale("ro", "RO")).apply {
        decimalSeparator = ','
    }
    return "${DecimalFormat("0.0", symbols).format(kmh)} km/h"
}

/**
 * Formatează caloriile arse rotunjite la întreg (ex: 1.850 kcal).
 */
fun formatCalories(kcal: Double): String {
    val safeKcal = (kcal.takeIf { it.isFinite() } ?: 0.0).coerceAtLeast(0.0).roundToLong()
    val symbols = DecimalFormatSymbols(Locale("ro", "RO")).apply {
        groupingSeparator = '.'
    }
    return "${DecimalFormat("#,###", symbols).format(safeKcal)} kcal"
}

/**
 * Formatează o durată în minute ca "45 min", "1 h" sau "1 h 20 min".
 */
fun formatDuration(minutes: Long): String {
    val safeMinutes = minutes.coerceAtLeast(0L)
    if (safeMinutes < 60L) {
        return "$safeMinutes min"
    }
    val hours = safeMinutes / 60L
    val remainingMinutes = safeMinutes % 60L
    return if (remainingMinutes == 0L) {
        "$hours h"
    } else {
        "$hours h $remainingMinutes min"
    }
}

/**
 * Mapează tipul numeric al sesiunii Health Connect într-o etichetă în limba română.
 */
fun mapExerciseTypeLabel(exerciseType: Int): String = when (exerciseType) {
    ExerciseSessionRecord.EXERCISE_TYPE_WALKING -> "Mers pe jos"
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
    ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL -> "Alergare"
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
    ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY -> "Ciclism"
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_POOL,
    ExerciseSessionRecord.EXERCISE_TYPE_SWIMMING_OPEN_WATER -> "Înot"
    ExerciseSessionRecord.EXERCISE_TYPE_HIKING -> "Drumeție"
    ExerciseSessionRecord.EXERCISE_TYPE_YOGA -> "Yoga"
    ExerciseSessionRecord.EXERCISE_TYPE_WEIGHTLIFTING,
    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING -> "Antrenament forță"
    ExerciseSessionRecord.EXERCISE_TYPE_CALISTHENICS -> "Calistenie"
    ExerciseSessionRecord.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING -> "HIIT"
    ExerciseSessionRecord.EXERCISE_TYPE_SOCCER -> "Fotbal"
    ExerciseSessionRecord.EXERCISE_TYPE_BASKETBALL -> "Baschet"
    ExerciseSessionRecord.EXERCISE_TYPE_TENNIS -> "Tenis"
    else -> "Exercițiu"
}
