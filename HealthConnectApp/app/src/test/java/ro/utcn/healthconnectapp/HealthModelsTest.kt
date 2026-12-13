package ro.utcn.healthconnectapp

import androidx.health.connect.client.records.ExerciseSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ro.utcn.healthconnectapp.data.ExerciseItem
import ro.utcn.healthconnectapp.data.HealthDashboardData
import ro.utcn.healthconnectapp.data.formatCalories
import ro.utcn.healthconnectapp.data.formatDistanceKm
import ro.utcn.healthconnectapp.data.formatDuration
import ro.utcn.healthconnectapp.data.formatSteps
import ro.utcn.healthconnectapp.data.mapExerciseTypeLabel
import ro.utcn.healthconnectapp.data.summarizeHeartRate

class HealthModelsTest {

    @Test
    fun summarizeHeartRate_emptyList_returnsNull() {
        assertNull(summarizeHeartRate(emptyList()))
        assertNull(summarizeHeartRate(listOf(0L, -5L)))
    }

    @Test
    fun summarizeHeartRate_singleSample_returnsEqualMinAvgMax() {
        val summary = summarizeHeartRate(listOf(72L))
        assertNotNull(summary)
        assertEquals(72, summary!!.averageBpm)
        assertEquals(72, summary.minBpm)
        assertEquals(72, summary.maxBpm)
        assertEquals(1, summary.sampleCount)
    }

    @Test
    fun summarizeHeartRate_multipleSamples_computesExactStats() {
        val summary = summarizeHeartRate(listOf(60L, 80L, 100L, 120L))
        assertNotNull(summary)
        assertEquals(90, summary!!.averageBpm)
        assertEquals(60, summary.minBpm)
        assertEquals(120, summary.maxBpm)
        assertEquals(4, summary.sampleCount)
    }

    @Test
    fun formatSteps_formatsThousandsCleanly() {
        assertEquals("0", formatSteps(0L))
        assertEquals("850", formatSteps(850L))
        assertEquals("12.450", formatSteps(12_450L))
        assertEquals("0", formatSteps(-10L))
    }

    @Test
    fun formatDistanceKm_handlesZeroAndDecimals() {
        assertEquals("0,0 km", formatDistanceKm(0.0))
        assertEquals("5,4 km", formatDistanceKm(5420.0))
        assertEquals("0,0 km", formatDistanceKm(Double.NaN))
    }

    @Test
    fun formatCalories_formatsRoundedKcal() {
        assertEquals("0 kcal", formatCalories(0.0))
        assertEquals("1.850 kcal", formatCalories(1849.6))
        assertEquals("0 kcal", formatCalories(-50.0))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("45 min", formatDuration(45L))
        assertEquals("1 h", formatDuration(60L))
        assertEquals("1 h 25 min", formatDuration(85L))
        assertEquals("0 min", formatDuration(-5L))
    }

    @Test
    fun mapExerciseTypeLabel_mapsKnownAndUnknownTypes() {
        assertEquals("Alergare", mapExerciseTypeLabel(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertEquals("Ciclism", mapExerciseTypeLabel(ExerciseSessionRecord.EXERCISE_TYPE_BIKING))
        assertEquals("Mers pe jos", mapExerciseTypeLabel(ExerciseSessionRecord.EXERCISE_TYPE_WALKING))
        assertEquals("Exercițiu", mapExerciseTypeLabel(-999))
    }

    @Test
    fun dashboardData_isEmpty_trueWhenAllZeroAndNoExercises() {
        val empty = HealthDashboardData(
            steps = 0L,
            heartRate = null,
            totalCaloriesKcal = 0.0,
            distanceMeters = 0.0,
            exercises = emptyList(),
            lastUpdatedLabel = "10:00"
        )
        assertTrue(empty.isEmpty())

        val nonEmptySteps = empty.copy(steps = 100L)
        assertFalse(nonEmptySteps.isEmpty())

        val nonEmptyExercise = empty.copy(
            exercises = listOf(
                ExerciseItem(
                    title = "Alergare",
                    typeLabel = "Alergare",
                    durationMinutes = 30L,
                    startTimeFormatted = "13 dec., 09:00"
                )
            )
        )
        assertFalse(nonEmptyExercise.isEmpty())
    }
}
