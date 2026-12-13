package ro.utcn.healthconnectapp.ml

/**
 * Physiological cycling effort classification derived from the on-device MLP score.
 */
enum class EffortLevel(
    val label: String,
    val zoneLabel: String,
    val guidance: String
) {
    RECOVERY(
        label = "Ușor / Recuperare",
        zoneLabel = "Z1–Z2",
        guidance = "Ritm lejer, ideal pentru refacere activă și pedalare fluidă."
    ),
    ENDURANCE(
        label = "Moderat / Anduranță",
        zoneLabel = "Z2–Z3",
        guidance = "Zonă optimă pentru baza aerobă și ture lungi sustenabile."
    ),
    TEMPO(
        label = "Intens / Tempo",
        zoneLabel = "Z3–Z4",
        guidance = "Efort susținut bun pentru creșterea vitezei medii; hidratează-te constant."
    ),
    THRESHOLD(
        label = "Maxim / Prag",
        zoneLabel = "Z4–Z5",
        guidance = "Intensitate ridicată — prioritizează recuperarea și somnul după tură."
    )
}

/**
 * Raw cycling telemetry passed into [CyclingEffortMlEngine.predict].
 */
data class CyclingMlInput(
    val avgHeartRateBpm: Int,
    val maxHeartRateBpm: Int,
    val distanceKm: Double,
    val durationMinutes: Double,
    val avgSpeedKmh: Double,
    val caloriesKcal: Double,
    val riderAge: Int = 25
)

/**
 * Structured output from the on-device 3-layer MLP cycling effort model.
 */
data class CyclingEffortPrediction(
    val effortScore: Int,
    val effortLevel: EffortLevel,
    val fatigueRiskPercent: Int,
    val recoveryHours: Int,
    val recommendedCadenceRpm: Int,
    val readinessScore: Int,
    val heartRateZone: String,
    val inferenceTimeMs: Float,
    val modelSummary: String
)
