package ro.utcn.healthconnectapp.ml

import android.content.Context
import java.util.Locale
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * On-device Multi-Layer Perceptron (6 -> 12 ReLU -> 6 ReLU -> 4 Sigmoid) inference engine
 * for cycling effort, fatigue risk, recovery time, optimal cadence, and readiness estimation.
 *
 * Weights are trained offline via `ml/train_effort_model.py` and bundled as
 * `app/src/main/assets/cycling_effort_model.json`.
 */
class CyclingEffortMlEngine(modelJson: String) {

    val architecture: String
    val datasetSource: String
    val rowsScanned: Int
    val trainedSamples: Int
    val valMse: Double

    private val hrRestFloor: Double
    private val maxDistanceKm: Double
    private val maxDurationMinutes: Double
    private val maxSpeedKmh: Double
    private val maxCaloriesKcal: Double

    private val w1: Array<DoubleArray>
    private val b1: DoubleArray
    private val w2: Array<DoubleArray>
    private val b2: DoubleArray
    private val w3: Array<DoubleArray>
    private val b3: DoubleArray

    private val summaryText: String

    init {
        val root = SimpleJsonParser(modelJson).parseObject()
        architecture = root["architecture"] as? String ?: "MLP 6->12(ReLU)->6(ReLU)->4(Sigmoid)"
        datasetSource = root["datasetSource"] as? String ?: DEFAULT_DATASET_SOURCE
        rowsScanned = (root["rowsScanned"] as? Number)?.toInt() ?: 0
        trainedSamples = (root["trainedSamples"] as? Number)?.toInt() ?: 0
        valMse = (root["valMse"] as? Number)?.toDouble()
            ?: (root["finalMse"] as? Number)?.toDouble()
            ?: 0.0

        @Suppress("UNCHECKED_CAST")
        val norm = root["normalization"] as? Map<String, Any?> ?: emptyMap()
        hrRestFloor = (norm["hrRestFloor"] as? Number)?.toDouble() ?: DEFAULT_HR_REST_FLOOR
        maxDistanceKm = (norm["maxDistanceKm"] as? Number)?.toDouble() ?: DEFAULT_MAX_DISTANCE_KM
        maxDurationMinutes = (norm["maxDurationMinutes"] as? Number)?.toDouble() ?: DEFAULT_MAX_DURATION_MIN
        maxSpeedKmh = (norm["maxSpeedKmh"] as? Number)?.toDouble() ?: DEFAULT_MAX_SPEED_KMH
        maxCaloriesKcal = (norm["maxCaloriesKcal"] as? Number)?.toDouble() ?: DEFAULT_MAX_CALORIES_KCAL

        @Suppress("UNCHECKED_CAST")
        val weights = root["weights"] as? Map<String, Any?>
            ?: throw IllegalArgumentException("Missing 'weights' section in cycling effort model JSON.")

        w1 = parseMatrix(weights["w1"], "w1")
        b1 = parseVector(weights["b1"], "b1")
        w2 = parseMatrix(weights["w2"], "w2")
        b2 = parseVector(weights["b2"], "b2")
        w3 = parseMatrix(weights["w3"], "w3")
        b3 = parseVector(weights["b3"], "b3")

        require(w1.size == b1.size && w1.isNotEmpty() && w1[0].size == INPUT_DIM) {
            "Invalid Layer 1 dimensions in cycling effort model."
        }
        require(w2.size == b2.size && w2.isNotEmpty() && w2[0].size == b1.size) {
            "Invalid Layer 2 dimensions in cycling effort model."
        }
        require(w3.size == OUTPUT_DIM && b3.size == OUTPUT_DIM && w3[0].size == b2.size) {
            "Invalid Output Layer dimensions in cycling effort model."
        }

        val roLocale = Locale("ro", "RO")
        summaryText = if (rowsScanned > 0 && trainedSamples > 0) {
            String.format(
                roLocale,
                "Model MLP local (6→12→6→4) · %,d ture (%s, %,d înregistrări) · Val MSE %.4f",
                trainedSamples,
                datasetSource,
                rowsScanned,
                valMse
            )
        } else {
            String.format(
                roLocale,
                "Model MLP local (6→12→6→4) · %s · Val MSE %.4f",
                datasetSource,
                valMse
            )
        }
    }

    /**
     * Runs a full forward pass through the 3-layer MLP and maps normalized outputs
     * into bounded physiological cycling metrics.
     */
    fun predict(input: CyclingMlInput): CyclingEffortPrediction {
        val startNs = System.nanoTime()

        val safeAge = input.riderAge.coerceIn(12, 95)
        val hrMaxTanaka = max(120.0, 208.0 - 0.7 * safeAge)
        val hrSpan = max(1.0, hrMaxTanaka - hrRestFloor)

        val avgHr = input.avgHeartRateBpm.coerceAtLeast(0)
        val maxHr = max(input.maxHeartRateBpm.coerceAtLeast(0), avgHr)

        val x = doubleArrayOf(
            if (avgHr > 0) ((avgHr - hrRestFloor) / hrSpan).coerceIn(0.0, 1.0) else 0.0,
            if (maxHr > 0) ((maxHr - hrRestFloor) / hrSpan).coerceIn(0.0, 1.0) else 0.0,
            (sanitizeNonNegative(input.distanceKm) / maxDistanceKm).coerceIn(0.0, 1.0),
            (sanitizeNonNegative(input.durationMinutes) / maxDurationMinutes).coerceIn(0.0, 1.0),
            (sanitizeNonNegative(input.avgSpeedKmh) / maxSpeedKmh).coerceIn(0.0, 1.0),
            (sanitizeNonNegative(input.caloriesKcal) / maxCaloriesKcal).coerceIn(0.0, 1.0)
        )

        // Layer 1: 6 -> 12 (ReLU)
        val h1 = DoubleArray(b1.size)
        for (j in b1.indices) {
            var acc = b1[j]
            val row = w1[j]
            for (i in x.indices) {
                acc += row[i] * x[i]
            }
            h1[j] = if (acc > 0.0) acc else 0.0
        }

        // Layer 2: 12 -> 6 (ReLU)
        val h2 = DoubleArray(b2.size)
        for (k in b2.indices) {
            var acc = b2[k]
            val row = w2[k]
            for (j in h1.indices) {
                acc += row[j] * h1[j]
            }
            h2[k] = if (acc > 0.0) acc else 0.0
        }

        // Output Layer: 6 -> 4 (Sigmoid)
        val out = DoubleArray(OUTPUT_DIM)
        for (m in 0 until OUTPUT_DIM) {
            var acc = b3[m]
            val row = w3[m]
            for (k in h2.indices) {
                acc += row[k] * h2[k]
            }
            out[m] = sigmoid(acc).coerceIn(0.0, 1.0)
        }

        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0).toFloat()

        val effortScore = (out[0] * 100.0).roundToInt().coerceIn(0, 100)
        val fatigueRiskPercent = (out[1] * 100.0).roundToInt().coerceIn(0, 100)
        val recoveryHours = (4.0 + out[1] * 44.0).roundToInt().coerceIn(4, 48)
        val recommendedCadenceRpm = (65.0 + out[2] * 35.0).roundToInt().coerceIn(65, 100)
        val readinessScore = (15.0 + out[3] * 85.0).roundToInt().coerceIn(15, 100)

        val effortLevel = when {
            effortScore < 35 -> EffortLevel.RECOVERY
            effortScore < 60 -> EffortLevel.ENDURANCE
            effortScore < 80 -> EffortLevel.TEMPO
            else -> EffortLevel.THRESHOLD
        }

        val heartRateZone = computeHeartRateZone(avgHr, hrMaxTanaka)

        return CyclingEffortPrediction(
            effortScore = effortScore,
            effortLevel = effortLevel,
            fatigueRiskPercent = fatigueRiskPercent,
            recoveryHours = recoveryHours,
            recommendedCadenceRpm = recommendedCadenceRpm,
            readinessScore = readinessScore,
            heartRateZone = heartRateZone,
            inferenceTimeMs = if (elapsedMs.isFinite()) elapsedMs else 0f,
            modelSummary = summaryText
        )
    }

    private fun computeHeartRateZone(avgHeartRateBpm: Int, hrMaxTanaka: Double): String {
        if (avgHeartRateBpm <= 0) return "Fără puls"
        val ratio = avgHeartRateBpm / hrMaxTanaka
        return when {
            ratio < 0.60 -> "Z1 Recuperare"
            ratio < 0.70 -> "Z2 Anduranță"
            ratio < 0.80 -> "Z3 Tempo"
            ratio < 0.90 -> "Z4 Prag"
            else -> "Z5 Maxim"
        }
    }

    private fun sanitizeNonNegative(value: Double): Double {
        return if (value.isFinite() && value > 0.0) value else 0.0
    }

    private fun sigmoid(z: Double): Double {
        if (!z.isFinite()) return 0.5
        return if (z >= 0.0) {
            1.0 / (1.0 + exp(-z))
        } else {
            val ez = exp(z)
            ez / (1.0 + ez)
        }
    }

    private fun parseVector(raw: Any?, name: String): DoubleArray {
        val list = raw as? List<*>
            ?: throw IllegalArgumentException("Expected JSON array for '$name'.")
        return DoubleArray(list.size) { idx ->
            (list[idx] as? Number)?.toDouble()
                ?: throw IllegalArgumentException("Non-numeric element at '$name[$idx]'.")
        }
    }

    private fun parseMatrix(raw: Any?, name: String): Array<DoubleArray> {
        val rows = raw as? List<*>
            ?: throw IllegalArgumentException("Expected 2D JSON array for '$name'.")
        return Array(rows.size) { r ->
            parseVector(rows[r], "$name[$r]")
        }
    }

    companion object {
        const val MODEL_ASSET_NAME = "cycling_effort_model.json"
        private const val DEFAULT_DATASET_SOURCE = "cycling_master_dataset.csv"

        private const val INPUT_DIM = 6
        private const val OUTPUT_DIM = 4
        private const val DEFAULT_HR_REST_FLOOR = 55.0
        private const val DEFAULT_MAX_DISTANCE_KM = 100.0
        private const val DEFAULT_MAX_DURATION_MIN = 240.0
        private const val DEFAULT_MAX_SPEED_KMH = 45.0
        private const val DEFAULT_MAX_CALORIES_KCAL = 2500.0

        fun fromAssets(context: Context): CyclingEffortMlEngine {
            val json = context.assets.open(MODEL_ASSET_NAME).bufferedReader().use { it.readText() }
            return CyclingEffortMlEngine(json)
        }
    }
}

/**
 * Minimal pure-Kotlin JSON parser for model weights so [CyclingEffortMlEngine]
 * runs identically on Android and plain JVM unit tests without stub dependencies.
 */
private class SimpleJsonParser(private val text: String) {
    private var pos = 0

    fun parseObject(): Map<String, Any?> {
        skipWhitespace()
        expect('{')
        val result = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            result[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Unexpected character '${peek()}' at index $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            list.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw IllegalArgumentException("Unexpected character '${peek()}' at index $pos")
            }
        }
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        return when (peek()) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> {
                pos += 4
                true
            }
            'f' -> {
                pos += 5
                false
            }
            'n' -> {
                pos += 4
                null
            }
            else -> parseNumber()
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < text.length) {
            val c = text[pos++]
            if (c == '"') return sb.toString()
            if (c == '\\' && pos < text.length) {
                when (val esc = text[pos++]) {
                    '"', '\\', '/' -> sb.append(esc)
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    else -> sb.append(esc)
                }
            } else {
                sb.append(c)
            }
        }
        throw IllegalArgumentException("Unterminated JSON string.")
    }

    private fun parseNumber(): Double {
        val start = pos
        while (pos < text.length && text[pos] in "0123456789-+eE.") {
            pos++
        }
        val token = text.substring(start, pos)
        return token.toDoubleOrNull()
            ?: throw IllegalArgumentException("Invalid JSON number '$token' at index $start.")
    }

    private fun skipWhitespace() {
        while (pos < text.length && text[pos].isWhitespace()) {
            pos++
        }
    }

    private fun peek(): Char {
        if (pos >= text.length) throw IllegalArgumentException("Unexpected end of JSON input.")
        return text[pos]
    }

    private fun expect(expected: Char) {
        val actual = peek()
        if (actual != expected) {
            throw IllegalArgumentException("Expected '$expected' but found '$actual' at index $pos.")
        }
        pos++
    }
}
