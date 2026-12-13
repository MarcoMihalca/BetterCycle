package ro.utcn.healthconnectapp.ai

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ro.utcn.healthconnectapp.data.ChatMessage
import ro.utcn.healthconnectapp.data.HealthDashboardData
import ro.utcn.healthconnectapp.data.TimeRange
import ro.utcn.healthconnectapp.data.formatCalories
import ro.utcn.healthconnectapp.data.formatDistanceKm
import ro.utcn.healthconnectapp.data.formatDuration
import ro.utcn.healthconnectapp.data.formatSpeedKmh
import ro.utcn.healthconnectapp.data.formatSteps
import ro.utcn.healthconnectapp.ml.CyclingEffortPrediction
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Client ușor pentru Google AI Studio (Gemini 2.5 Flash) fără dependențe grele.
 * Rulează cererile HTTPS pe Dispatchers.IO și injectează automat telemetria reală
 * din Google Health Connect + predicția modelului ML on-device.
 */
class GeminiCoachClient(
    private val personaMarkdown: String = DEFAULT_PERSONA_FALLBACK
) {

    /**
     * Construiește promptul de sistem (persona Markdown + telemetrie Health Connect + predicție ML)
     * în limba română. Funcție pură, testabilă direct pe JVM.
     */
    fun buildCyclingContextPrompt(
        data: HealthDashboardData?,
        prediction: CyclingEffortPrediction?,
        timeRange: TimeRange
    ): String {
        val activePersona = personaMarkdown.trim().ifEmpty { DEFAULT_PERSONA_FALLBACK }
        return buildString {
            appendLine(activePersona)
            appendLine()
            appendLine("=== Telemetrie Google Health Connect (${timeRange.label}) ===")
            if (data == null || data.isEmpty()) {
                appendLine("Nu există încă date înregistrate în Google Health Connect pentru intervalul selectat.")
            } else {
                appendLine("- Distanță pedalată/totală: ${formatDistanceKm(data.distanceMeters)}")
                appendLine("- Viteză medie ciclism: ${formatSpeedKmh(data.avgSpeedKmh)}")
                appendLine("- Durată ciclism: ${formatDuration(data.totalCyclingMinutes)} (${data.cyclingSessionCount} sesiuni)")
                val hr = data.heartRate
                if (hr != null) {
                    appendLine("- Puls: medie ${hr.averageBpm} BPM (min ${hr.minBpm} BPM, max ${hr.maxBpm} BPM, ${hr.sampleCount} eșantioane)")
                } else {
                    appendLine("- Puls: indisponibil")
                }
                appendLine("- Calorii arse: ${formatCalories(data.totalCaloriesKcal)}")
                appendLine("- Pași: ${formatSteps(data.steps)}")
                if (data.exercises.isNotEmpty()) {
                    val recent = data.exercises.take(3).joinToString("; ") { ex ->
                        "${ex.title} (${ex.typeLabel}, ${formatDuration(ex.durationMinutes)})"
                    }
                    appendLine("- Sesiuni recente: $recent")
                }
            }
            appendLine()
            appendLine("=== Predicție Model ML On-Device (Efort & Recuperare) ===")
            if (prediction == null) {
                appendLine("Estimarea ML nu este disponibilă momentan.")
            } else {
                appendLine("- Scor efort: ${prediction.effortScore}/100 (${prediction.effortLevel.label} — ${prediction.effortLevel.zoneLabel})")
                appendLine("- Risc oboseală: ${prediction.fatigueRiskPercent}%")
                appendLine("- Recuperare estimată: ${prediction.recoveryHours} h")
                appendLine("- Cadență recomandată: ${prediction.recommendedCadenceRpm} RPM")
                appendLine("- Scor pregătire (readiness): ${prediction.readinessScore}/100")
                appendLine("- Zonă cardiacă: ${prediction.heartRateZone}")
            }
        }.trim()
    }

    suspend fun askCoach(
        apiKey: String,
        question: String,
        history: List<ChatMessage>,
        data: HealthDashboardData?,
        prediction: CyclingEffortPrediction?,
        timeRange: TimeRange
    ): Result<String> = withContext(Dispatchers.IO) {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Cheia API Google AI Studio lipsește.")
            )
        }

        val trimmedQuestion = question.trim()
        if (trimmedQuestion.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException("Întrebarea nu poate fi goală.")
            )
        }

        val encodedKey = URLEncoder.encode(trimmedKey, Charsets.UTF_8.name())
        val endpoint = "$GEMINI_ENDPOINT?key=$encodedKey"
        val requestBody = buildRequestJson(
            contextPrompt = buildCyclingContextPrompt(data, prediction, timeRange),
            history = history,
            question = trimmedQuestion
        )

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            connection.outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(requestBody)
            }

            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            when (responseCode) {
                in 200..299 -> {
                    val reply = parseGeminiReply(responseText)
                    if (reply.isNullOrBlank()) {
                        Result.failure(
                            Exception("Antrenorul AI a returnat un răspuns gol. Încearcă să reformulezi întrebarea.")
                        )
                    } else {
                        Result.success(reply)
                    }
                }
                400, 401, 403 -> Result.failure(
                    Exception("Cheia API Google AI Studio nu este validă sau nu are acces la Gemini.")
                )
                429 -> Result.failure(
                    Exception("Limita de cereri Google AI Studio a fost atinsă temporar. Încearcă din nou în câteva secunde.")
                )
                else -> Result.failure(
                    Exception("Serviciul Gemini a returnat o eroare temporară (HTTP $responseCode). Încearcă din nou.")
                )
            }
        } catch (_: IOException) {
            Result.failure(
                Exception("Nu există conexiune la internet pentru Antrenorul AI.")
            )
        } catch (_: Exception) {
            Result.failure(
                Exception("Nu am putut procesa răspunsul de la Antrenorul AI. Încearcă din nou.")
            )
        } finally {
            connection?.disconnect()
        }
    }

    internal fun buildRequestJson(
        contextPrompt: String,
        history: List<ChatMessage>,
        question: String
    ): String {
        val systemInstruction = JSONObject().put(
            "parts",
            JSONArray().put(JSONObject().put("text", contextPrompt))
        )

        // Normalizăm istoricul astfel încât să nu existe niciodată două mesaje consecutive cu același rol
        // și nici un mesaj „user” rămas fără răspuns înainte de întrebarea curentă.
        val normalizedHistory = mutableListOf<Pair<String, String>>()
        history.takeLast(MAX_HISTORY_MESSAGES).forEach { message ->
            val text = message.text.trim()
            if (text.isEmpty()) return@forEach
            val role = if (message.isUser) "user" else "model"
            if (normalizedHistory.isNotEmpty() && normalizedHistory.last().first == role) {
                val prev = normalizedHistory.removeAt(normalizedHistory.lastIndex)
                normalizedHistory.add(role to "${prev.second}\n$text")
            } else {
                normalizedHistory.add(role to text)
            }
        }
        while (normalizedHistory.isNotEmpty() && normalizedHistory.first().first != "user") {
            normalizedHistory.removeAt(0)
        }
        if (normalizedHistory.isNotEmpty() && normalizedHistory.last().first == "user") {
            normalizedHistory.removeAt(normalizedHistory.lastIndex)
        }

        val contents = JSONArray()
        normalizedHistory.forEach { (role, text) ->
            contents.put(
                JSONObject()
                    .put("role", role)
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", question)))
        )

        val generationConfig = JSONObject()
            .put("temperature", 0.6)
            .put("maxOutputTokens", 1024)
            .put("thinkingConfig", JSONObject().put("thinkingBudget", 0))

        return JSONObject()
            .put("systemInstruction", systemInstruction)
            .put("contents", contents)
            .put("generationConfig", generationConfig)
            .toString()
    }

    private fun parseGeminiReply(responseJson: String): String? {
        if (responseJson.isBlank()) return null
        val root = JSONObject(responseJson)
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return null
        val parts = content.optJSONArray("parts") ?: return null

        val builder = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text", "").orEmpty()
            if (partText.isNotEmpty()) {
                if (builder.isNotEmpty()) builder.append("\n")
                builder.append(partText)
            }
        }
        return builder.toString().trim().takeIf { it.isNotEmpty() }
    }

    companion object {
        const val PERSONA_ASSET_NAME = "ai_coach_persona.md"

        private const val GEMINI_ENDPOINT =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val MAX_HISTORY_MESSAGES = 8

        private val DEFAULT_PERSONA_FALLBACK = """
            # Antrenor AI CycleHealth
            Ești Antrenorul AI CycleHealth, un antrenor personal de ciclism calm și pragmatic, bazat pe telemetria reală din Google Health Connect și predicția modelului ML on-device.
            - Răspunde exclusiv în limba română, concis (90–160 de cuvinte, maxim 3 bullet-uri scurte).
            - Bazează recomandările pe cifrele reale din telemetrie și ML; nu inventa niciodată date lipsă.
            - Dacă riscul de oboseală este >= 70% sau scorul de efort >= 80, prioritizează recuperarea activă (Z1–Z2), somnul și hidratarea.
            - Nu pune diagnostice și menționează discret că recomandările sunt orientative și nu înlocuiesc sfatul medical.
        """.trimIndent()

        fun fromAssets(context: Context): GeminiCoachClient {
            val loadedPersona = runCatching {
                context.assets.open(PERSONA_ASSET_NAME)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                    .trim()
            }.getOrNull()?.takeIf { it.isNotEmpty() }

            return GeminiCoachClient(loadedPersona ?: DEFAULT_PERSONA_FALLBACK)
        }
    }
}
