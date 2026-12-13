package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiModelPreset
import com.example.ai.AiPersona
import com.example.ai.GeminiAiService
import com.example.ai.StreamChunkEvent
import com.example.data.local.AppDatabase
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.UserSettings
import com.example.data.repository.ChatRepository
import com.example.media.AudioRecorderHelper
import com.example.media.ImageUtils
import com.example.media.TextToSpeechManager
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "ChatViewModel"

sealed interface ChatStreamState {
    data object Idle : ChatStreamState
    data object Loading : ChatStreamState
    data class Streaming(val partialText: String) : ChatStreamState
    data class Error(val message: String) : ChatStreamState
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val aiService = GeminiAiService()
    private val repository = ChatRepository(AppDatabase.getInstance(application).chatDao())
    private val prefsRepo = UserPreferencesRepository(application)
    private val audioRecorder = AudioRecorderHelper(application)
    val ttsManager = TextToSpeechManager(application)

    val userSettings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val sessions: StateFlow<List<ChatSessionEntity>> = repository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _currentSessionId = MutableStateFlow<Long?>(null)
    val currentSessionId: StateFlow<Long?> = _currentSessionId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessageEntity>> = _currentSessionId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else repository.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPreset = MutableStateFlow(AiModelPreset.BALANCED)
    val selectedPreset: StateFlow<AiModelPreset> = _selectedPreset.asStateFlow()

    private val _selectedPersona = MutableStateFlow(AiPersona.GENERAL)
    val selectedPersona: StateFlow<AiPersona> = _selectedPersona.asStateFlow()

    private val _pendingImageUri = MutableStateFlow<Uri?>(null)
    val pendingImageUri: StateFlow<Uri?> = _pendingImageUri.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _streamState = MutableStateFlow<ChatStreamState>(ChatStreamState.Idle)
    val streamState: StateFlow<ChatStreamState> = _streamState.asStateFlow()

    private var activeStreamJob: Job? = null
    private var recordingTimerJob: Job? = null

    init {
        viewModelScope.launch {
            val initialSettings = prefsRepo.settingsFlow.first()
            _selectedPreset.value = initialSettings.defaultModelPreset
        }
    }

    fun selectModelPreset(preset: AiModelPreset) {
        _selectedPreset.value = preset
        val sid = _currentSessionId.value ?: return
        viewModelScope.launch {
            repository.updateSessionConfig(sid, preset.id, _selectedPersona.value.id)
        }
    }

    fun selectPersona(persona: AiPersona) {
        _selectedPersona.value = persona
        val sid = _currentSessionId.value ?: return
        viewModelScope.launch {
            repository.updateSessionConfig(sid, _selectedPreset.value.id, persona.id)
        }
    }

    fun startNewChat() {
        activeStreamJob?.cancel()
        ttsManager.stop()
        _streamState.value = ChatStreamState.Idle
        _pendingImageUri.value = null
        _currentSessionId.value = null
    }

    fun openSession(sessionId: Long) {
        activeStreamJob?.cancel()
        ttsManager.stop()
        _streamState.value = ChatStreamState.Idle
        _pendingImageUri.value = null
        _currentSessionId.value = sessionId
        viewModelScope.launch {
            repository.getSession(sessionId)?.let { session ->
                _selectedPreset.value = AiModelPreset.fromId(session.modelPresetId)
                _selectedPersona.value = AiPersona.entries.firstOrNull {
                    it.id == session.personaId
                } ?: AiPersona.GENERAL
            }
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            if (_currentSessionId.value == sessionId) {
                startNewChat()
            }
            repository.deleteSession(sessionId)
        }
    }

    fun attachImage(uri: Uri?) {
        _pendingImageUri.value = uri
    }

    fun clearError() {
        if (_streamState.value is ChatStreamState.Error) {
            _streamState.value = ChatStreamState.Idle
        }
    }

    fun stopGeneration() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        val partial = (_streamState.value as? ChatStreamState.Streaming)?.partialText
        if (!partial.isNullOrBlank()) {
            val sid = _currentSessionId.value
            if (sid != null) {
                viewModelScope.launch {
                    repository.addMessage(
                        sessionId = sid,
                        isUser = false,
                        text = partial,
                        modelBadge = _selectedPreset.value.titleFa
                    )
                }
            }
        }
        _streamState.value = ChatStreamState.Idle
    }

    fun startVoiceRecording(): Boolean {
        if (_isRecording.value) return false
        val started = audioRecorder.startRecording()
        if (started) {
            _isRecording.value = true
            _recordingSeconds.value = 0
            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                while (_isRecording.value) {
                    delay(1000)
                    _recordingSeconds.value += 1
                    if (_recordingSeconds.value >= 120) {
                        stopVoiceAndSend("")
                        break
                    }
                }
            }
        } else {
            _streamState.value = ChatStreamState.Error("امکان شروع ضبط صدا وجود ندارد.")
        }
        return started
    }

    fun cancelVoiceRecording() {
        recordingTimerJob?.cancel()
        _isRecording.value = false
        _recordingSeconds.value = 0
        audioRecorder.stopAndDiscard()
    }

    fun stopVoiceAndSend(optionalCaption: String) {
        recordingTimerJob?.cancel()
        if (!_isRecording.value) return
        _isRecording.value = false
        _recordingSeconds.value = 0
        val bytes = audioRecorder.stopAndReadBytes()
        if (bytes == null || bytes.isEmpty()) {
            _streamState.value = ChatStreamState.Error("فایل صوتی ضبط نشد. لطفاً دوباره امتحان کنید.")
            return
        }
        sendMessage(text = optionalCaption, audioBytes = bytes)
    }

    fun sendMessage(text: String, audioBytes: ByteArray? = null) {
        val imageUri = _pendingImageUri.value
        val trimmed = text.trim()
        if (trimmed.isBlank() && imageUri == null && audioBytes == null) return

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            _streamState.value = ChatStreamState.Loading
            _pendingImageUri.value = null

            try {
                val context = getApplication<Application>()
                val cachedImageUriStr = if (imageUri != null) {
                    ImageUtils.persistPickedImageToCache(context, imageUri) ?: imageUri.toString()
                } else {
                    null
                }
                val bitmap = if (imageUri != null) {
                    ImageUtils.decodeScaledBitmap(context, imageUri)
                } else {
                    null
                }

                val preset = _selectedPreset.value
                val persona = _selectedPersona.value

                val sessionId = _currentSessionId.value ?: run {
                    val autoTitle = when {
                        trimmed.isNotBlank() -> trimmed.take(36)
                        audioBytes != null -> "پیام صوتی"
                        else -> "تحلیل تصویر"
                    }
                    repository.createSession(autoTitle, preset.id, persona.id).also {
                        _currentSessionId.value = it
                    }
                }

                val existingMessages = repository.getMessagesOnce(sessionId)
                val historyContents = existingMessages.takeLast(14).map { msg ->
                    content(if (msg.isUser) "user" else "model") {
                        text(msg.text)
                    }
                }

                val displayUserText = when {
                    trimmed.isNotBlank() -> trimmed
                    audioBytes != null -> "پیام صوتی ارسال شد"
                    else -> "تحلیل این تصویر"
                }

                repository.addMessage(
                    sessionId = sessionId,
                    isUser = true,
                    text = displayUserText,
                    imageUri = cachedImageUriStr,
                    hasAudio = audioBytes != null
                )

                val customPrompt = userSettings.value.customSystemPrompt
                val combinedSystemPrompt = buildString {
                    append(persona.systemPrompt)
                    if (customPrompt.isNotBlank()) {
                        append("\n\nدستورالعمل اضافی کاربر: ")
                        append(customPrompt)
                    }
                }

                var finalReply = ""
                var usedFallback = false

                aiService.streamChatTurn(
                    history = historyContents,
                    userText = trimmed,
                    imageBitmap = bitmap,
                    audioBytes = audioBytes,
                    preset = preset,
                    systemInstruction = combinedSystemPrompt
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _streamState.value = ChatStreamState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            finalReply = event.fullText
                            usedFallback = event.usedFallback
                        }
                    }
                }

                if (finalReply.isNotBlank()) {
                    val badge = if (usedFallback) "فلش لایت (پشتیبان)" else preset.titleFa
                    val msgId = repository.addMessage(
                        sessionId = sessionId,
                        isUser = false,
                        text = finalReply,
                        modelBadge = badge
                    )
                    prefsRepo.incrementDailyMessageCount()
                    _streamState.value = ChatStreamState.Idle
                    if (userSettings.value.autoSpeakReplies) {
                        ttsManager.speak(finalReply, "msg_$msgId")
                    }
                } else {
                    _streamState.value = ChatStreamState.Error("پاسخی از مدل دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat generation timed out", e)
                _streamState.value = ChatStreamState.Error("زمان پاسخ‌گویی به پایان رسید. لطفاً دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _streamState.value = ChatStreamState.Error(
                    e.localizedMessage ?: "خطا در ارتباط با جمنای رخ داد."
                )
            }
        }
    }

    fun regenerateLastResponse() {
        val sid = _currentSessionId.value ?: return
        viewModelScope.launch {
            val msgs = repository.getMessagesOnce(sid)
            val lastUser = msgs.lastOrNull { it.isUser } ?: return@launch
            sendMessage(text = lastUser.text)
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopAndDiscard()
        ttsManager.release()
    }
}
