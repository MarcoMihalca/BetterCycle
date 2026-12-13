package ro.utcn.healthconnectapp.data

import android.content.Context
import ro.utcn.healthconnectapp.BuildConfig

/**
 * Stocare locală pentru cheia API Google AI Studio (Gemini) folosind SharedPreferences,
 * cu fallback la BuildConfig.GEMINI_API_KEY din local.properties.
 */
class ApiKeyStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiKey(): String {
        val saved = prefs.getString(KEY_GEMINI_API_KEY, null)?.trim()
        if (!saved.isNullOrBlank()) return saved
        return BuildConfig.GEMINI_API_KEY.trim()
    }

    fun saveApiKey(key: String) {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) {
            clearApiKey()
        } else {
            prefs.edit().putString(KEY_GEMINI_API_KEY, trimmed).apply()
        }
    }

    fun clearApiKey() {
        prefs.edit().remove(KEY_GEMINI_API_KEY).apply()
    }

    fun isConfigured(): Boolean = getApiKey().isNotBlank()

    fun maskedKey(): String {
        val key = getApiKey()
        if (key.isBlank()) return ""
        return if (key.length <= 8) {
            "••••${key.takeLast(2)}"
        } else {
            "${key.take(4)}••••${key.takeLast(4)}"
        }
    }

    companion object {
        private const val PREFS_NAME = "cyclehealth_prefs"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
    }
}
