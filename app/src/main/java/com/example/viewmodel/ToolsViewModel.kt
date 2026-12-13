package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.FlashcardDeck
import com.example.ai.GeminiAiService
import com.example.ai.QuizData
import com.example.ai.StreamChunkEvent
import com.example.ai.SummaryResult
import com.example.ai.TranslationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "ToolsViewModel"

sealed interface ToolResultState<out T> {
    data object Idle : ToolResultState<Nothing>
    data object Loading : ToolResultState<Nothing>
    data class Streaming(val partialText: String) : ToolResultState<Nothing>
    data class Success<T>(val data: T) : ToolResultState<T>
    data class Error(val message: String) : ToolResultState<Nothing>
}

class ToolsViewModel : ViewModel() {

    private val aiService = GeminiAiService()

    // 1. Translator
    private val _translationState = MutableStateFlow<ToolResultState<TranslationResult>>(ToolResultState.Idle)
    val translationState: StateFlow<ToolResultState<TranslationResult>> = _translationState.asStateFlow()

    // 2. Summarizer
    private val _summaryState = MutableStateFlow<ToolResultState<SummaryResult>>(ToolResultState.Idle)
    val summaryState: StateFlow<ToolResultState<SummaryResult>> = _summaryState.asStateFlow()

    // 3. Quiz
    private val _quizState = MutableStateFlow<ToolResultState<QuizData>>(ToolResultState.Idle)
    val quizState: StateFlow<ToolResultState<QuizData>> = _quizState.asStateFlow()

    private val _quizSelections = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val quizSelections: StateFlow<Map<Int, Int>> = _quizSelections.asStateFlow()

    // 4. Flashcards
    private val _flashcardState = MutableStateFlow<ToolResultState<FlashcardDeck>>(ToolResultState.Idle)
    val flashcardState: StateFlow<ToolResultState<FlashcardDeck>> = _flashcardState.asStateFlow()

    // 5. Writer
    private val _writerState = MutableStateFlow<ToolResultState<String>>(ToolResultState.Idle)
    val writerState: StateFlow<ToolResultState<String>> = _writerState.asStateFlow()

    // 6. Code Assistant
    private val _codeState = MutableStateFlow<ToolResultState<String>>(ToolResultState.Idle)
    val codeState: StateFlow<ToolResultState<String>> = _codeState.asStateFlow()

    fun translate(text: String, sourceLang: String, targetLang: String, tone: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _translationState.value = ToolResultState.Loading
            try {
                val res = aiService.translateStructured(text.trim(), sourceLang, targetLang, tone)
                _translationState.value = ToolResultState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Translation timed out", e)
                _translationState.value = ToolResultState.Error("زمان ترجمه به پایان رسید. دوباره تلاش کنید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation failed", e)
                _translationState.value = ToolResultState.Error(e.localizedMessage ?: "خطا در ترجمه")
            }
        }
    }

    fun summarize(text: String, style: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            _summaryState.value = ToolResultState.Loading
            try {
                val res = aiService.summarizeStructured(text.trim(), style)
                _summaryState.value = ToolResultState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summary timed out", e)
                _summaryState.value = ToolResultState.Error("زمان خلاصه‌سازی به پایان رسید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary failed", e)
                _summaryState.value = ToolResultState.Error(e.localizedMessage ?: "خطا در خلاصه‌سازی")
            }
        }
    }

    fun generateQuiz(topic: String, difficulty: String, count: Int) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _quizSelections.value = emptyMap()
            _quizState.value = ToolResultState.Loading
            try {
                val res = aiService.generateQuizStructured(topic.trim(), difficulty, count)
                _quizState.value = ToolResultState.Success(res)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _quizState.value = ToolResultState.Error("زمان ساخت آزمون به پایان رسید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _quizState.value = ToolResultState.Error(e.localizedMessage ?: "خطا در ساخت آزمون")
            }
        }
    }

    fun selectQuizAnswer(questionIndex: Int, optionIndex: Int) {
        if (_quizSelections.value.containsKey(questionIndex)) return
        _quizSelections.value = _quizSelections.value + (questionIndex to optionIndex)
    }

    fun resetQuizAnswers() {
        _quizSelections.value = emptyMap()
    }

    fun generateFlashcards(topic: String, count: Int) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _flashcardState.value = ToolResultState.Loading
            try {
                val deck = aiService.generateFlashcardsStructured(topic.trim(), count)
                _flashcardState.value = ToolResultState.Success(deck)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Flashcard generation timed out", e)
                _flashcardState.value = ToolResultState.Error("زمان ساخت فلش‌کارت به پایان رسید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Flashcard generation failed", e)
                _flashcardState.value = ToolResultState.Error(e.localizedMessage ?: "خطا در ساخت فلش‌کارت")
            }
        }
    }

    fun generateContent(format: String, tone: String, topic: String) {
        if (topic.isBlank()) return
        viewModelScope.launch {
            _writerState.value = ToolResultState.Loading
            try {
                val prompt = """
                    به عنوان نویسنده و ویراستار حرفه‌ای، یک «$format» با لحن «$tone» درباره موضوع زیر بنویس.
                    ساختار جذاب، نگارش دقیق و خوانایی بالا داشته باشد:
                    $topic
                """.trimIndent()
                var full = ""
                aiService.streamMultimodalAnalysis(promptText = prompt).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _writerState.value = ToolResultState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            full = event.fullText
                        }
                    }
                }
                if (full.isNotBlank()) {
                    _writerState.value = ToolResultState.Success(full)
                } else {
                    _writerState.value = ToolResultState.Error("متنی تولید نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Writer timed out", e)
                _writerState.value = ToolResultState.Error("زمان تولید محتوا به پایان رسید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Writer failed", e)
                _writerState.value = ToolResultState.Error(e.localizedMessage ?: "خطا در تولید محتوا")
            }
        }
    }

    fun runCodeAssistant(language: String, task: String, input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            _codeState.value = ToolResultState.Loading
            try {
                val prompt = """
                    زبان برنامه‌نویسی: $language
                    عملیات درخواستی: $task
                    با توضیحات شفاف به فارسی و کد کامل و تمیز در بلوک کد Markdown پاسخ بده:
                    $input
                """.trimIndent()
                var full = ""
                aiService.streamMultimodalAnalysis(
                    promptText = prompt,
                    systemInstruction = "تو یک مهندس نرم‌افزار ارشد هستی. کد تمیز، بهینه و آماده اجرا تولید کن."
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _codeState.value = ToolResultState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            full = event.fullText
                        }
                    }
                }
                if (full.isNotBlank()) {
                    _codeState.value = ToolResultState.Success(full)
                } else {
                    _codeState.value = ToolResultState.Error("پاسخی تولید نشد.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Code assistant timed out", e)
                _codeState.value = ToolResultState.Error("زمان پردازش کد به پایان رسید.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Code assistant failed", e)
                _codeState.value = ToolResultState.Error(e.localizedMessage ?: "خطا در پردازش کد")
            }
        }
    }
}
