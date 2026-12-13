package ro.utcn.healthconnectapp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ro.utcn.healthconnectapp.ml.CyclingEffortMlEngine
import ro.utcn.healthconnectapp.ml.CyclingMlInput
import ro.utcn.healthconnectapp.ml.EffortLevel
import java.io.File

class CyclingEffortMlEngineTest {

    private lateinit var engine: CyclingEffortMlEngine

    @Before
    fun setUp() {
        val candidatePaths = listOf(
            File("src/main/assets/${CyclingEffortMlEngine.MODEL_ASSET_NAME}"),
            File("app/src/main/assets/${CyclingEffortMlEngine.MODEL_ASSET_NAME}")
        )
        val modelFile = candidatePaths.firstOrNull { it.exists() }
            ?: error("Could not find ${CyclingEffortMlEngine.MODEL_ASSET_NAME} in ${candidatePaths.map { it.absolutePath }}")

        engine = CyclingEffortMlEngine(modelFile.readText(Charsets.UTF_8))
    }

    @Test
    fun zeroInput_returnsSafeBoundedPrediction() {
        val prediction = engine.predict(
            CyclingMlInput(
                avgHeartRateBpm = 0,
                maxHeartRateBpm = 0,
                distanceKm = 0.0,
                durationMinutes = 0.0,
                avgSpeedKmh = 0.0,
                caloriesKcal = 0.0,
                riderAge = 25
            )
        )

        assertTrue("effortScore out of bounds: ${prediction.effortScore}", prediction.effortScore in 0..100)
        assertTrue("fatigueRiskPercent out of bounds: ${prediction.fatigueRiskPercent}", prediction.fatigueRiskPercent in 0..100)
        assertTrue("recoveryHours out of bounds: ${prediction.recoveryHours}", prediction.recoveryHours in 4..48)
        assertTrue("recommendedCadenceRpm out of bounds: ${prediction.recommendedCadenceRpm}", prediction.recommendedCadenceRpm in 65..100)
        assertTrue("readinessScore out of bounds: ${prediction.readinessScore}", prediction.readinessScore in 15..100)
        assertEquals("Fără puls", prediction.heartRateZone)
        assertEquals(EffortLevel.RECOVERY, prediction.effortLevel)
        assertFalse(prediction.inferenceTimeMs.isNaN())
        assertFalse(prediction.inferenceTimeMs.isInfinite())
        assertTrue(prediction.inferenceTimeMs >= 0f)
        assertTrue(prediction.modelSummary.contains("MLP"))
        assertTrue(
            "Expected modelSummary to mention cycling_master_dataset.csv: ${prediction.modelSummary}",
            prediction.modelSummary.contains("cycling_master_dataset.csv")
        )
        assertTrue(
            "Expected modelSummary to mention Val MSE: ${prediction.modelSummary}",
            prediction.modelSummary.contains("Val MSE")
        )
    }

    @Test
    fun recoveryRide_vs_thresholdClimb_effortAndFatigueIncreaseMonotonically() {
        val recoverySpin = engine.predict(
            CyclingMlInput(
                avgHeartRateBpm = 115,
                maxHeartRateBpm = 130,
                distanceKm = 12.0,
                durationMinutes = 38.0,
                avgSpeedKmh = 19.0,
                caloriesKcal = 260.0,
                riderAge = 25
            )
        )

        val enduranceRide = engine.predict(
            CyclingMlInput(
                avgHeartRateBpm = 142,
                maxHeartRateBpm = 162,
                distanceKm = 34.0,
                durationMinutes = 78.0,
                avgSpeedKmh = 26.2,
                caloriesKcal = 740.0,
                riderAge = 25
            )
        )

        val thresholdClimb = engine.predict(
            CyclingMlInput(
                avgHeartRateBpm = 176,
                maxHeartRateBpm = 190,
                distanceKm = 56.0,
                durationMinutes = 118.0,
                avgSpeedKmh = 32.5,
                caloriesKcal = 1680.0,
                riderAge = 25
            )
        )

        assertTrue(
            "Expected recovery (${recoverySpin.effortScore}) < endurance (${enduranceRide.effortScore})",
            recoverySpin.effortScore < enduranceRide.effortScore
        )
        assertTrue(
            "Expected endurance (${enduranceRide.effortScore}) < threshold (${thresholdClimb.effortScore})",
            enduranceRide.effortScore < thresholdClimb.effortScore
        )
        assertTrue(
            "Expected recovery fatigue (${recoverySpin.fatigueRiskPercent}) < endurance (${enduranceRide.fatigueRiskPercent})",
            recoverySpin.fatigueRiskPercent < enduranceRide.fatigueRiskPercent
        )
        assertTrue(
            "Expected endurance fatigue (${enduranceRide.fatigueRiskPercent}) < threshold (${thresholdClimb.fatigueRiskPercent})",
            enduranceRide.fatigueRiskPercent < thresholdClimb.fatigueRiskPercent
        )
        assertTrue(
            "Expected threshold readiness (${thresholdClimb.readinessScore}) < recovery readiness (${recoverySpin.readinessScore})",
            thresholdClimb.readinessScore < recoverySpin.readinessScore
        )
        assertEquals(EffortLevel.RECOVERY, recoverySpin.effortLevel)
        assertEquals(EffortLevel.ENDURANCE, enduranceRide.effortLevel)
        assertEquals(EffortLevel.THRESHOLD, thresholdClimb.effortLevel)
    }

    @Test
    fun cadenceAndRecoveryHours_stayWithinPhysiologicalBounds() {
        val inputs = listOf(
            CyclingMlInput(-10, -5, -1.0, Double.NaN, Double.POSITIVE_INFINITY, -50.0, 25),
            CyclingMlInput(120, 138, 24.6, 58.0, 25.4, 640.0, 25),
            CyclingMlInput(195, 205, 160.0, 320.0, 52.0, 4000.0, 30)
        )

        for (input in inputs) {
            val prediction = engine.predict(input)
            assertTrue("Cadence out of 65..100: ${prediction.recommendedCadenceRpm}", prediction.recommendedCadenceRpm in 65..100)
            assertTrue("Recovery hours out of 4..48: ${prediction.recoveryHours}", prediction.recoveryHours in 4..48)
            assertTrue("Effort out of 0..100: ${prediction.effortScore}", prediction.effortScore in 0..100)
            assertTrue("Fatigue out of 0..100: ${prediction.fatigueRiskPercent}", prediction.fatigueRiskPercent in 0..100)
            assertTrue("Readiness out of 15..100: ${prediction.readinessScore}", prediction.readinessScore in 15..100)
        }
    }

    @Test
    fun heartRateZone_reflectsTanakaIntensity() {
        // For riderAge = 25, Tanaka HRmax = 208 - 0.7 * 25 = 190.5 bpm
        fun zoneFor(hr: Int): String = engine.predict(
            CyclingMlInput(
                avgHeartRateBpm = hr,
                maxHeartRateBpm = hr + 10,
                distanceKm = 20.0,
                durationMinutes = 50.0,
                avgSpeedKmh = 24.0,
                caloriesKcal = 500.0,
                riderAge = 25
            )
        ).heartRateZone

        assertEquals("Fără puls", zoneFor(0))
        assertEquals("Z1 Recuperare", zoneFor(105)) // ~55% HRmax
        assertEquals("Z2 Anduranță", zoneFor(124))  // ~65% HRmax
        assertEquals("Z3 Tempo", zoneFor(143))      // ~75% HRmax
        assertEquals("Z4 Prag", zoneFor(162))       // ~85% HRmax
        assertEquals("Z5 Maxim", zoneFor(180))      // ~94% HRmax
    }
}
