package ro.utcn.healthconnectapp.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.health.connect.client.units.Energy
import androidx.health.connect.client.units.Length
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Wrapper curat peste Google Health Connect SDK (HealthConnectClient).
 * Izolează apelurile oficiale getSdkStatus, getOrCreate, aggregate, readRecords și insertRecords.
 */
class HealthConnectClientWrapper(private val context: Context) {

    companion object {
        const val PROVIDER_PACKAGE_NAME = "com.google.android.apps.healthdata"
    }

    val readPermissions: Set<String> = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
        HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getReadPermission(DistanceRecord::class),
        HealthPermission.getReadPermission(ExerciseSessionRecord::class)
    )

    val writePermissions: Set<String> = setOf(
        HealthPermission.getWritePermission(StepsRecord::class),
        HealthPermission.getWritePermission(HeartRateRecord::class),
        HealthPermission.getWritePermission(TotalCaloriesBurnedRecord::class),
        HealthPermission.getWritePermission(DistanceRecord::class),
        HealthPermission.getWritePermission(ExerciseSessionRecord::class)
    )

    val allPermissions: Set<String> = readPermissions + writePermissions

    private val client: HealthConnectClient by lazy {
        HealthConnectClient.getOrCreate(context)
    }

    /**
     * Verifică disponibilitatea Google Health Connect pe dispozitiv.
     */
    fun checkAvailability(): HealthConnectAvailability {
        return when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE_NAME)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                if (isProviderPackageInstalled()) {
                    HealthConnectAvailability.UPDATE_REQUIRED
                } else {
                    HealthConnectAvailability.NOT_INSTALLED
                }
            }
            else -> HealthConnectAvailability.NOT_SUPPORTED
        }
    }

    /**
     * Returnează setul de permisiuni Health Connect deja acordate aplicației.
     */
    suspend fun getGrantedPermissions(): Set<String> {
        return client.permissionController.getGrantedPermissions()
    }

    /**
     * Citește datele reale din Google Health Connect pentru intervalul selectat.
     * Fiecare metrică este protejată individual pentru a evita crash-uri la permisiuni parțiale.
     */
    suspend fun readDashboardData(timeRange: TimeRange): HealthDashboardData {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startDate = when (timeRange) {
            TimeRange.TODAY -> LocalDate.now(zone)
            TimeRange.LAST_7_DAYS -> LocalDate.now(zone).minusDays(timeRange.days - 1L)
        }
        val startTime = startDate.atStartOfDay(zone).toInstant()
        val timeRangeFilter = TimeRangeFilter.between(startTime, now)

        val steps = readTotalSteps(timeRangeFilter)
        val calories = readTotalCalories(timeRangeFilter)
        val distanceMeters = readTotalDistance(timeRangeFilter)
        val heartRate = readHeartRateSummary(timeRangeFilter)
        val exercises = readExercises(timeRangeFilter, zone)
        val cyclingSessions = exercises.filter { it.typeLabel == "Ciclism" }
        val cyclingSessionCount = cyclingSessions.size
        val totalCyclingMinutes = cyclingSessions.sumOf { it.durationMinutes }
        val avgSpeedKmh = if (totalCyclingMinutes > 0L && distanceMeters > 0.0) {
            (distanceMeters / 1000.0) / (totalCyclingMinutes / 60.0)
        } else {
            0.0
        }

        val updatedLabel = DateTimeFormatter.ofPattern("HH:mm", Locale("ro", "RO"))
            .format(LocalTime.now(zone))

        return HealthDashboardData(
            steps = steps,
            heartRate = heartRate,
            totalCaloriesKcal = calories,
            distanceMeters = distanceMeters,
            exercises = exercises,
            lastUpdatedLabel = updatedLabel,
            totalCyclingMinutes = totalCyclingMinutes,
            avgSpeedKmh = avgSpeedKmh,
            cyclingSessionCount = cyclingSessionCount
        )
    }

    /**
     * Inserează un set realist de înregistrări pentru ziua curentă direct în Google Health Connect
     * prin API-ul oficial insertRecords(), util pentru testarea fluxului real pe Emulator Android.
     */
    suspend fun insertSampleDataForEmulator() {
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant()
        val offset = ZonedDateTime.now(zone).offset

        // Ne asigurăm că intervalul rămâne strict în ziua curentă (chiar și imediat după miezul nopții)
        val endTime = now.minusSeconds(5).let { if (it.isAfter(startOfDay.plusSeconds(60))) it else now }
        val activityStart = endTime.minus(Duration.ofMinutes(58))
            .let { if (it.isBefore(startOfDay)) startOfDay else it }
        val durationSeconds = Duration.between(activityStart, endTime).seconds.coerceAtLeast(30L)

        // Profil realist de puls pentru o tură de ciclism cu urcare pe Feleacu și revenire (116–168 BPM)
        val bpmProfile = listOf(116L, 128L, 142L, 155L, 168L, 162L, 151L, 138L, 124L)
        val heartRateSamples = bpmProfile.mapIndexed { index, bpm ->
            val fraction = (index + 1).toDouble() / (bpmProfile.size + 1).toDouble()
            HeartRateRecord.Sample(
                time = activityStart.plusSeconds((durationSeconds * fraction).toLong()),
                beatsPerMinute = bpm
            )
        }

        val records = listOf(
            StepsRecord(
                count = 5420L,
                startTime = activityStart,
                endTime = endTime,
                startZoneOffset = offset,
                endZoneOffset = offset
            ),
            HeartRateRecord(
                startTime = activityStart,
                endTime = endTime,
                startZoneOffset = offset,
                endZoneOffset = offset,
                samples = heartRateSamples
            ),
            TotalCaloriesBurnedRecord(
                energy = Energy.kilocalories(640.0),
                startTime = activityStart,
                endTime = endTime,
                startZoneOffset = offset,
                endZoneOffset = offset
            ),
            DistanceRecord(
                distance = Length.meters(24600.0),
                startTime = activityStart,
                endTime = endTime,
                startZoneOffset = offset,
                endZoneOffset = offset
            ),
            ExerciseSessionRecord(
                startTime = activityStart,
                endTime = endTime,
                startZoneOffset = offset,
                endZoneOffset = offset,
                exerciseType = ExerciseSessionRecord.EXERCISE_TYPE_BIKING,
                title = "Tură Ciclism — Feleacu"
            )
        )

        client.insertRecords(records)
    }

    private suspend fun readTotalSteps(filter: TimeRangeFilter): Long = runCatching {
        val response = client.aggregate(
            AggregateRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = filter
            )
        )
        response[StepsRecord.COUNT_TOTAL] ?: 0L
    }.getOrDefault(0L)

    private suspend fun readTotalCalories(filter: TimeRangeFilter): Double = runCatching {
        val response = client.aggregate(
            AggregateRequest(
                metrics = setOf(TotalCaloriesBurnedRecord.ENERGY_TOTAL),
                timeRangeFilter = filter
            )
        )
        response[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories ?: 0.0
    }.getOrDefault(0.0)

    private suspend fun readTotalDistance(filter: TimeRangeFilter): Double = runCatching {
        val response = client.aggregate(
            AggregateRequest(
                metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                timeRangeFilter = filter
            )
        )
        response[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0
    }.getOrDefault(0.0)

    private suspend fun readHeartRateSummary(filter: TimeRangeFilter): HeartRateSummary? = runCatching {
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = HeartRateRecord::class,
                timeRangeFilter = filter
            )
        )
        val samples = response.records.flatMap { it.samples }.map { it.beatsPerMinute }
        summarizeHeartRate(samples)
    }.getOrNull()

    private suspend fun readExercises(
        filter: TimeRangeFilter,
        zone: ZoneId
    ): List<ExerciseItem> = runCatching {
        val response = client.readRecords(
            ReadRecordsRequest(
                recordType = ExerciseSessionRecord::class,
                timeRangeFilter = filter
            )
        )
        val formatter = DateTimeFormatter.ofPattern("dd MMM, HH:mm", Locale("ro", "RO"))
        response.records
            .sortedByDescending { it.startTime }
            .map { record ->
                val typeLabel = mapExerciseTypeLabel(record.exerciseType)
                val title = record.title?.takeIf { it.isNotBlank() } ?: typeLabel
                val durationMinutes = Duration.between(record.startTime, record.endTime)
                    .toMinutes()
                    .coerceAtLeast(1L)
                val startTimeFormatted = formatter.format(record.startTime.atZone(zone))

                ExerciseItem(
                    title = title,
                    typeLabel = typeLabel,
                    durationMinutes = durationMinutes,
                    startTimeFormatted = startTimeFormatted
                )
            }
    }.getOrDefault(emptyList())

    private fun isProviderPackageInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    PROVIDER_PACKAGE_NAME,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(PROVIDER_PACKAGE_NAME, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
