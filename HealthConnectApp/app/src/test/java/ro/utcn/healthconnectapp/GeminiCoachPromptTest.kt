package ro.utcn.healthconnectapp

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ro.utcn.healthconnectapp.ai.GeminiCoachClient
import ro.utcn.healthconnectapp.data.ChatMessage
import ro.utcn.healthconnectapp.data.ExerciseItem
import ro.utcn.healthconnectapp.data.HealthDashboardData
import ro.utcn.healthconnectapp.data.HeartRateSummary
import ro.utcn.healthconnectapp.data.TimeRange
import ro.utcn.healthconnectapp.data.formatSpeedKmh
import ro.utcn.healthconnectapp.ml.CyclingEffortPrediction
import ro.utcn.healthconnectapp.ml.EffortLevel
import java.io.File

class GeminiCoachPromptTest {

    private lateinit var personaMarkdown: String
    private lateinit var client: GeminiCoachClient

    @Before
    fun setUp() {
        val candidatePaths = listOf(
            File("src/main/assets/${GeminiCoachClient.PERSONA_ASSET_NAME}"),
            File("app/src/main/assets/${GeminiCoachClient.PERSONA_ASSET_NAME}")
        )
        val personaFile = candidatePaths.firstOrNull { it.exists() }
            ?: error("Could not find ${GeminiCoachClient.PERSONA_ASSET_NAME} in ${candidatePaths.map { it.absolutePath }}")

        personaMarkdown = personaFile.readText(Charsets.UTF_8)
        client = GeminiCoachClient(personaMarkdown)
    }

    @Test
    fun buildCyclingContextPrompt_withFullTelemetryAndMl_includesPersonaAndKeyMetrics() {
        val data = HealthDashboardData(
            steps = 5420L,
            heartRate = HeartRateSummary(
                averageBpm = 142,
                minBpm = 116,
                maxBpm = 168,
                sampleCount = 9
            ),
            totalCaloriesKcal = 640.0,
            distanceMeters = 24600.0,
            exercises = listOf(
                ExerciseItem(
                    title = "Tură Ciclism — Feleacu",
                    typeLabel = "Ciclism",
                    durationMinutes = 58L,
                    startTimeFormatted = "13 dec., 09:00"
                )
            ),
            lastUpdatedLabel = "10:00",
            totalCyclingMinutes = 58L,
            avgSpeedKmh = 25.4,
            cyclingSessionCount = 1
        )
        val prediction = CyclingEffortPrediction(
            effortScore = 76,
            effortLevel = EffortLevel.TEMPO,
            fatigueRiskPercent = 54,
            recoveryHours = 18,
            recommendedCadenceRpm = 88,
            readinessScore = 71,
            heartRateZone = "Z3 Tempo",
            inferenceTimeMs = 0.42f,
            modelSummary = "MLP 6-12-6-4"
        )

        val prompt = client.buildCyclingContextPrompt(data, prediction, TimeRange.TODAY)

        // Persona rules loaded from ai_coach_persona.md
        assertTrue("Prompt should include persona title", prompt.contains("# Antrenor AI CycleHealth"))
        assertTrue("Prompt should include dataset provenance in persona", prompt.contains("cycling_master_dataset.csv"))
        assertTrue("Prompt should include word-count target", prompt.contains("90–160"))
        assertTrue("Prompt should include fatigue recovery rule", prompt.contains("risc oboseală >= 70%"))
        assertTrue("Prompt should include non-medical disclaimer", prompt.contains("sfatul medical"))
        assertTrue("Prompt should include style examples", prompt.contains("Așa DA"))

        // Live Health Connect telemetry & ML prediction
        assertTrue("Prompt should include formatted distance", prompt.contains("24,6 km"))
        assertTrue("Prompt should include formatted speed", prompt.contains("25,4 km/h"))
        assertTrue("Prompt should include average heart rate", prompt.contains("142 BPM"))
        assertTrue("Prompt should include max heart rate", prompt.contains("168 BPM"))
        assertTrue("Prompt should include ML effort score", prompt.contains("76/100"))
        assertTrue("Prompt should include ML effort level label", prompt.contains(EffortLevel.TEMPO.label))
        assertTrue("Prompt should include recommended cadence", prompt.contains("88 RPM"))
    }

    @Test
    fun buildCyclingContextPrompt_withNullDataAndPrediction_handlesGracefully() {
        val prompt = client.buildCyclingContextPrompt(
            data = null,
            prediction = null,
            timeRange = TimeRange.LAST_7_DAYS
        )

        assertTrue("Prompt should include persona rules", prompt.contains("# Antrenor AI CycleHealth"))
        assertTrue("Prompt should mention selected range", prompt.contains("7 zile"))
        assertTrue("Prompt should indicate missing Health Connect data", prompt.contains("Nu există încă date"))
        assertTrue("Prompt should indicate unavailable ML prediction", prompt.contains("Estimarea ML nu este disponibilă"))
    }

    @Test
    fun formatSpeedKmh_formatsPositiveAndInvalidValues() {
        assertTrue(formatSpeedKmh(25.43) == "25,4 km/h")
        assertTrue(formatSpeedKmh(0.0) == "—")
        assertTrue(formatSpeedKmh(-4.0) == "—")
        assertTrue(formatSpeedKmh(Double.NaN) == "—")
    }

    @Test
    fun buildRequestJson_usesTopLevelSystemInstructionAndCleanTurnAlternation() {
        val contextPrompt = client.buildCyclingContextPrompt(
            data = null,
            prediction = null,
            timeRange = TimeRange.TODAY
        )
        val history = listOf(
            ChatMessage(id = "0", isUser = false, text = "Mesaj model inițial orfan", timestampLabel = "09:59"),
            ChatMessage(id = "1", isUser = true, text = "Prima întrebare", timestampLabel = "10:00"),
            ChatMessage(id = "2", isUser = false, text = "Primul răspuns", timestampLabel = "10:01"),
            ChatMessage(id = "3", isUser = true, text = "Întrebare orfană", timestampLabel = "10:02")
        )
        val json = JSONObject(
            client.buildRequestJson(
                contextPrompt = contextPrompt,
                history = history,
                question = "Întrebare nouă"
            )
        )

        // Verify top-level systemInstruction holds persona + telemetry
        assertTrue("Request must have top-level systemInstruction", json.has("systemInstruction"))
        val systemText = json
            .getJSONObject("systemInstruction")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
        assertEquals(contextPrompt, systemText)
        assertTrue("systemInstruction must contain persona", systemText.contains("# Antrenor AI CycleHealth"))
        assertTrue("systemInstruction must contain telemetry section", systemText.contains("=== Telemetrie Google Health Connect"))
        assertTrue("systemInstruction must contain ML section", systemText.contains("=== Predicție Model ML On-Device"))

        // Verify generationConfig
        val genConfig = json.getJSONObject("generationConfig")
        assertEquals(1024, genConfig.getInt("maxOutputTokens"))
        assertEquals(0, genConfig.getJSONObject("thinkingConfig").getInt("thinkingBudget"))

        // Verify contents strictly holds alternating user/model conversation turns
        val contents = json.getJSONArray("contents")
        assertEquals(3, contents.length())
        assertEquals("user", contents.getJSONObject(0).getString("role"))
        assertEquals("model", contents.getJSONObject(1).getString("role"))
        assertEquals("user", contents.getJSONObject(2).getString("role"))
        assertEquals(
            "Întrebare nouă",
            contents.getJSONObject(2).getJSONArray("parts").getJSONObject(0).getString("text")
        )
        assertFalse(
            "contents must not duplicate systemInstruction persona",
            contents.toString().contains("# Antrenor AI CycleHealth")
        )
    }
}
