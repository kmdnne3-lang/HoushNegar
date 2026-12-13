package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiModelPreset
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "houshnegar_prefs")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultModelPreset: AiModelPreset = AiModelPreset.BALANCED,
    val autoSpeakReplies: Boolean = false,
    val customSystemPrompt: String = "",
    val dailyMessageCount: Int = 0
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val CUSTOM_PROMPT = stringPreferencesKey("custom_prompt")
        val DAILY_COUNT = androidx.datastore.preferences.core.intPreferencesKey("daily_message_count")
        val DAILY_DATE = stringPreferencesKey("daily_message_date")
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.DARK)
        val modelId = prefs[Keys.DEFAULT_MODEL] ?: AiModelPreset.BALANCED.id
        val savedDate = prefs[Keys.DAILY_DATE]
        val today = todayKey()
        val count = if (savedDate == today) (prefs[Keys.DAILY_COUNT] ?: 0) else 0
        UserSettings(
            themeMode = theme,
            defaultModelPreset = AiModelPreset.fromId(modelId),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            customSystemPrompt = prefs[Keys.CUSTOM_PROMPT] ?: "",
            dailyMessageCount = count
        )
    }

    suspend fun incrementDailyMessageCount() {
        val today = todayKey()
        context.dataStore.edit { prefs ->
            val current = if (prefs[Keys.DAILY_DATE] == today) (prefs[Keys.DAILY_COUNT] ?: 0) else 0
            prefs[Keys.DAILY_DATE] = today
            prefs[Keys.DAILY_COUNT] = current + 1
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultModelPreset(preset: AiModelPreset) {
        context.dataStore.edit { it[Keys.DEFAULT_MODEL] = preset.id }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setCustomSystemPrompt(prompt: String) {
        context.dataStore.edit { it[Keys.CUSTOM_PROMPT] = prompt.trim() }
    }
}
