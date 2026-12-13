package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiModelPreset
import com.example.data.local.AppDatabase
import com.example.data.local.ChatSessionEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.ChatRepository
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val chatRepo = ChatRepository(AppDatabase.getInstance(application).chatDao())

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val sessions: StateFlow<List<ChatSessionEntity>> = chatRepo.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setDefaultModelPreset(preset: AiModelPreset) {
        viewModelScope.launch { prefsRepo.setDefaultModelPreset(preset) }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoSpeakReplies(enabled) }
    }

    fun setCustomSystemPrompt(prompt: String) {
        viewModelScope.launch { prefsRepo.setCustomSystemPrompt(prompt) }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch { chatRepo.deleteSession(sessionId) }
    }

    fun clearAllHistory() {
        viewModelScope.launch { chatRepo.clearAllSessions() }
    }
}
