package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAiService
import com.example.ai.StreamChunkEvent
import com.example.media.AudioRecorderHelper
import com.example.media.ImageUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "VisionAudioViewModel"

enum class VisionMode(val titleFa: String, val promptTemplate: String) {
    OCR(
        "استخراج متن (OCR)",
        "تمام متن‌های موجود در این تصویر را دقیق و کامل بدون تغییر استخراج کن. اگر جدول یا بخش‌بندی وجود دارد حفظ شود."
    ),
    HOMEWORK(
        "حل تمرین و آموزش",
        "مسئله یا سوال موجود در این تصویر را بررسی کن و راه‌حل گام‌به‌گام، واضح و آموزشی آن را به فارسی بنویس."
    ),
    DESCRIBE(
        "تحلیل و شناخت هوشمند",
        "این تصویر را با جزئیات کامل تحلیل کن؛ اشیا، محیط، داده‌ها، نمودار یا مفهوم اصلی آن را به فارسی توضیح بده."
    ),
    TRANSLATE(
        "ترجمه از تصویر",
        "متن‌های داخل این تصویر را شناسایی کرده و به فارسی روان و دقیق ترجمه کن."
    )
}

enum class AudioMode(val titleFa: String, val promptTemplate: String) {
    TRANSCRIBE(
        "تبدیل به متن",
        "این فایل صوتی را با دقت کامل به متن (رونوشت دقیق به زبان گفته‌شده) تبدیل کن و در صورت نیاز علامت‌گذاری کن."
    ),
    SUMMARY(
        "خلاصه و نکات کلیدی",
        "به این ویس گوش بده، موضوع اصلی، خلاصه دقیق و نکات کلیدی یا کارهای مهم داخل آن را به فارسی فهرست کن."
    ),
    ANSWER(
        "پاسخ به سوال صوتی",
        "به سوال یا درخواست مطرح‌شده در این فایل صوتی گوش بده و یک پاسخ کامل، دقیق و کاربردی به فارسی ارائه بده."
    )
}

sealed interface LabUiState {
    data object Idle : LabUiState
    data object Loading : LabUiState
    data class Streaming(val text: String) : LabUiState
    data class Success(val text: String) : LabUiState
    data class Error(val message: String) : LabUiState
}

class VisionAudioViewModel(application: Application) : AndroidViewModel(application) {

    private val aiService = GeminiAiService()
    private val audioRecorder = AudioRecorderHelper(application)

    private val _selectedImageUri = MutableStateFlow<Uri?>(null)
    val selectedImageUri: StateFlow<Uri?> = _selectedImageUri.asStateFlow()

    private val _selectedVisionMode = MutableStateFlow(VisionMode.DESCRIBE)
    val selectedVisionMode: StateFlow<VisionMode> = _selectedVisionMode.asStateFlow()

    private val _visionState = MutableStateFlow<LabUiState>(LabUiState.Idle)
    val visionState: StateFlow<LabUiState> = _visionState.asStateFlow()

    private val _selectedAudioMode = MutableStateFlow(AudioMode.TRANSCRIBE)
    val selectedAudioMode: StateFlow<AudioMode> = _selectedAudioMode.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingSeconds = MutableStateFlow(0)
    val recordingSeconds: StateFlow<Int> = _recordingSeconds.asStateFlow()

    private val _recordedAudioBytes = MutableStateFlow<ByteArray?>(null)
    val recordedAudioBytes: StateFlow<ByteArray?> = _recordedAudioBytes.asStateFlow()

    private val _audioState = MutableStateFlow<LabUiState>(LabUiState.Idle)
    val audioState: StateFlow<LabUiState> = _audioState.asStateFlow()

    private var visionJob: Job? = null
    private var audioJob: Job? = null
    private var timerJob: Job? = null

    fun setImageUri(uri: Uri?) {
        _selectedImageUri.value = uri
        _visionState.value = LabUiState.Idle
    }

    fun selectVisionMode(mode: VisionMode) {
        _selectedVisionMode.value = mode
    }

    fun analyzeImage(customPrompt: String) {
        val uri = _selectedImageUri.value ?: return
        val mode = _selectedVisionMode.value
        visionJob?.cancel()
        visionJob = viewModelScope.launch {
            _visionState.value = LabUiState.Loading
            try {
                val bitmap = ImageUtils.decodeScaledBitmap(getApplication(), uri)
                if (bitmap == null) {
                    _visionState.value = LabUiState.Error("خواندن تصویر انتخاب‌شده ممکن نشد.")
                    return@launch
                }

                val prompt = buildString {
                    append(mode.promptTemplate)
                    if (customPrompt.isNotBlank()) {
                        append("\n\nسوال خاص کاربر: ")
                        append(customPrompt.trim())
                    }
                }

                var resultText = ""
                aiService.streamMultimodalAnalysis(
                    promptText = prompt,
                    imageBitmap = bitmap
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _visionState.value = LabUiState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            resultText = event.fullText
                        }
                    }
                }

                if (resultText.isNotBlank()) {
                    _visionState.value = LabUiState.Success(resultText)
                } else {
                    _visionState.value = LabUiState.Error("مدل پاسخی برای تصویر برنگرداند.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Vision timed out", e)
                _visionState.value = LabUiState.Error("زمان تحلیل تصویر به پایان رسید. دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Vision failed", e)
                _visionState.value = LabUiState.Error(e.localizedMessage ?: "خطا در تحلیل تصویر")
            }
        }
    }

    fun selectAudioMode(mode: AudioMode) {
        _selectedAudioMode.value = mode
    }

    fun startAudioRecording() {
        if (_isRecording.value) return
        _audioState.value = LabUiState.Idle
        if (audioRecorder.startRecording()) {
            _recordedAudioBytes.value = null
            _isRecording.value = true
            _recordingSeconds.value = 0
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_isRecording.value) {
                    delay(1000)
                    _recordingSeconds.value += 1
                    if (_recordingSeconds.value >= 120) {
                        stopAudioRecording()
                        break
                    }
                }
            }
        } else {
            _audioState.value = LabUiState.Error("امکان ضبط صدا فراهم نشد.")
        }
    }

    fun stopAudioRecording() {
        timerJob?.cancel()
        if (!_isRecording.value) return
        _isRecording.value = false
        val bytes = audioRecorder.stopAndReadBytes()
        if (bytes != null && bytes.isNotEmpty()) {
            _recordedAudioBytes.value = bytes
        } else {
            _audioState.value = LabUiState.Error("صدایی ضبط نشد. لطفاً دوباره امتحان کنید.")
        }
    }

    fun clearAudio() {
        timerJob?.cancel()
        _isRecording.value = false
        _recordingSeconds.value = 0
        audioRecorder.stopAndDiscard()
        _recordedAudioBytes.value = null
        _audioState.value = LabUiState.Idle
    }

    fun analyzeRecordedAudio(customInstruction: String) {
        val bytes = _recordedAudioBytes.value ?: return
        val mode = _selectedAudioMode.value
        audioJob?.cancel()
        audioJob = viewModelScope.launch {
            _audioState.value = LabUiState.Loading
            try {
                val prompt = buildString {
                    append(mode.promptTemplate)
                    if (customInstruction.isNotBlank()) {
                        append("\n\nتوضیح تکمیلی کاربر: ")
                        append(customInstruction.trim())
                    }
                }
                var finalText = ""
                aiService.streamMultimodalAnalysis(
                    promptText = prompt,
                    audioBytes = bytes
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _audioState.value = LabUiState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            finalText = event.fullText
                        }
                    }
                }
                if (finalText.isNotBlank()) {
                    _audioState.value = LabUiState.Success(finalText)
                } else {
                    _audioState.value = LabUiState.Error("پاسخی برای فایل صوتی دریافت نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Audio analysis timed out", e)
                _audioState.value = LabUiState.Error("زمان پردازش صوت به پایان رسید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio analysis failed", e)
                _audioState.value = LabUiState.Error(e.localizedMessage ?: "خطا در تحلیل صوت")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioRecorder.stopAndDiscard()
    }
}
