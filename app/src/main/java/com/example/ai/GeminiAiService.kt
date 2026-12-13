package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface StreamChunkEvent {
    data class Delta(val accumulatedText: String) : StreamChunkEvent
    data class Completed(val fullText: String, val usedFallback: Boolean) : StreamChunkEvent
}

class GeminiAiService {

    // Base lazy models (without per-request systemInstruction) for general & vision tasks
    private val fallbackChatBaseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
            }
        )
    }

    // Schemas for structured JSON tools
    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string(description = "The accurate natural translation"),
            "pronunciationHint" to Schema.string(description = "Phonetic/reading guide in Persian or Latin script"),
            "grammarNotes" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 brief helpful notes on grammar, idioms, or nuance in Persian"
            ),
            "alternatives" to Schema.array(
                items = Schema.string(),
                description = "1 to 3 alternative phrasings in the target language"
            )
        ),
        optionalProperties = listOf("pronunciationHint", "alternatives")
    )

    private val summarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise title in Persian"),
            "tldr" to Schema.string(description = "2 to 3 sentence executive summary in Persian"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 to 6 key takeaways in Persian"
            ),
            "actionItems" to Schema.array(
                items = Schema.string(),
                description = "Practical next steps or action items in Persian"
            )
        ),
        optionalProperties = listOf("actionItems")
    )

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Quiz title in Persian"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Question prompt"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 answer choices"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0..3) of the correct option"),
                        "explanation" to Schema.string(description = "Clear explanation of why the answer is correct")
                    )
                ),
                description = "List of multiple-choice questions"
            )
        )
    )

    private val flashcardSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Deck topic title"),
            "cards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(description = "Term, concept, or question on front"),
                        "back" to Schema.string(description = "Definition, translation, or answer on back"),
                        "example" to Schema.string(description = "Short usage example"),
                        "memoryTip" to Schema.string(description = "Short mnemonic or study tip in Persian")
                    ),
                    optionalProperties = listOf("example", "memoryTip")
                ),
                description = "List of study flashcards"
            )
        )
    )

    private fun structuredConfig(schema: Schema, level: ThinkingLevel, maxTokens: Int = 4096) =
        generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }

    private val primaryTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(translationSchema, ThinkingLevel.LOW)
        )
    }
    private val fallbackTranslationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(translationSchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primarySummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(summarySchema, ThinkingLevel.LOW)
        )
    }
    private val fallbackSummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(summarySchema, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(quizSchema, ThinkingLevel.LOW, maxTokens = 8192)
        )
    }
    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(quizSchema, ThinkingLevel.MINIMAL, maxTokens = 8192)
        )
    }

    private val primaryFlashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(flashcardSchema, ThinkingLevel.LOW, maxTokens = 8192)
        )
    }
    private val fallbackFlashcardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(flashcardSchema, ThinkingLevel.MINIMAL, maxTokens = 8192)
        )
    }

    private val primaryVisionAudioModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
            }
        )
    }

    private fun buildChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String?
    ): GenerativeModel {
        val sysContent = systemPrompt?.takeIf { it.isNotBlank() }?.let { prompt ->
            content { text(prompt) }
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = sysContent
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (model: GenerativeModel, isFallback: Boolean) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary, false) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback, true) }
    }

    fun streamChatTurn(
        history: List<Content>,
        userText: String,
        imageBitmap: Bitmap?,
        audioBytes: ByteArray?,
        preset: AiModelPreset,
        systemInstruction: String?
    ): Flow<StreamChunkEvent> = flow {
        val primary = buildChatModel(preset.modelName, preset.thinkingLevel, systemInstruction)
        val fallback = buildChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
        val isSameAsFallback = preset == AiModelPreset.FAST

        val userContent = content("user") {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            if (audioBytes != null && audioBytes.isNotEmpty()) {
                inlineData(audioBytes, "audio/mp4")
            }
            val promptToSend = when {
                userText.isNotBlank() -> userText
                audioBytes != null -> "به این پیام صوتی گوش بده، متن آن را بنویس و به درخواست داخل آن به فارسی پاسخ دقیق بده."
                imageBitmap != null -> "این تصویر را با دقت تحلیل کن و به فارسی توضیح کامل بده."
                else -> ""
            }
            text(promptToSend)
        }

        val timeoutBudget = if (preset == AiModelPreset.DEEP_THINK) 45_000L else PRIMARY_TIMEOUT_MS

        var usedFallback = false
        val fullText = try {
            withTimeout(timeoutBudget) {
                val chat = primary.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (isSameAsFallback) throw e
            Log.w(TAG, "Primary chat timed out; falling back to flash-lite", e)
            usedFallback = true
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallback.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isSameAsFallback || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary chat transient failure; falling back", e)
            usedFallback = true
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallback.startChat(history = history)
                val buffer = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
        }

        emit(StreamChunkEvent.Completed(fullText, usedFallback))
    }

    fun streamMultimodalAnalysis(
        promptText: String,
        imageBitmap: Bitmap? = null,
        audioBytes: ByteArray? = null,
        systemInstruction: String? = null
    ): Flow<StreamChunkEvent> = flow {
        val primary = if (systemInstruction.isNullOrBlank()) {
            primaryVisionAudioModel
        } else {
            buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
        }
        val fallback = if (systemInstruction.isNullOrBlank()) {
            fallbackChatBaseModel
        } else {
            buildChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
        }

        val requestContent = content {
            if (imageBitmap != null) image(imageBitmap)
            if (audioBytes != null && audioBytes.isNotEmpty()) inlineData(audioBytes, "audio/mp4")
            text(promptText)
        }

        var usedFallback = false
        val fullText = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val buffer = StringBuilder()
                primary.generateContentStream(requestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Multimodal primary timed out; falling back", e)
            usedFallback = true
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val buffer = StringBuilder()
                fallback.generateContentStream(requestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Multimodal transient error; falling back", e)
            usedFallback = true
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val buffer = StringBuilder()
                fallback.generateContentStream(requestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
                buffer.toString()
            }
        }
        emit(StreamChunkEvent.Completed(fullText, usedFallback))
    }

    suspend fun translateStructured(
        text: String,
        sourceLang: String,
        targetLang: String,
        tone: String
    ): TranslationResult {
        val prompt = """
            Translate the following text from $sourceLang to $targetLang with a $tone tone.
            Provide grammarNotes in Persian explaining key nuances or idioms, and alternatives in $targetLang.
            Text:
            $text
        """.trimIndent()

        val jsonStr = runWithFallback(primaryTranslationModel, fallbackTranslationModel) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        require(jsonStr.isNotBlank()) { "Model returned empty translation JSON." }
        val json = JSONObject(jsonStr)
        val notesArr = json.optJSONArray("grammarNotes")
        val notes = if (notesArr != null) {
            (0 until notesArr.length()).map { notesArr.getString(it) }
        } else {
            emptyList()
        }
        val altArr = json.optJSONArray("alternatives")
        val alts = if (altArr != null) {
            (0 until altArr.length()).map { altArr.getString(it) }
        } else {
            emptyList()
        }
        return TranslationResult(
            translatedText = json.getString("translatedText"),
            pronunciationHint = json.optString("pronunciationHint", ""),
            grammarNotes = notes,
            alternatives = alts
        )
    }

    suspend fun summarizeStructured(
        text: String,
        style: String
    ): SummaryResult {
        val prompt = """
            Summarize the following text in fluent Persian using a $style style.
            Extract a concise title, tldr, keyPoints, and practical actionItems.
            Text:
            $text
        """.trimIndent()

        val jsonStr = runWithFallback(primarySummaryModel, fallbackSummaryModel) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        require(jsonStr.isNotBlank()) { "Model returned empty summary JSON." }
        val json = JSONObject(jsonStr)
        val keyArr = json.optJSONArray("keyPoints")
        val keyPoints = if (keyArr != null) {
            (0 until keyArr.length()).map { keyArr.getString(it) }
        } else {
            emptyList()
        }
        val actionArr = json.optJSONArray("actionItems")
        val actionItems = if (actionArr != null) {
            (0 until actionArr.length()).map { actionArr.getString(it) }
        } else {
            emptyList()
        }
        return SummaryResult(
            title = json.getString("title"),
            tldr = json.getString("tldr"),
            keyPoints = keyPoints,
            actionItems = actionItems
        )
    }

    suspend fun generateQuizStructured(
        topic: String,
        difficulty: String,
        questionCount: Int
    ): QuizData {
        val prompt = """
            Create an educational multiple-choice quiz in Persian about "$topic".
            Difficulty: $difficulty.
            Number of questions: $questionCount.
            Each question must have exactly 4 distinct options, a zero-based correctIndex (0 to 3), and a helpful Persian explanation.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryQuizModel, fallbackQuizModel) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        require(jsonStr.isNotBlank()) { "Model returned empty quiz JSON." }
        val json = JSONObject(jsonStr)
        val qArr = json.getJSONArray("questions")
        val questions = (0 until qArr.length()).map { i ->
            val item = qArr.getJSONObject(i)
            val optArr = item.getJSONArray("options")
            val options = (0 until optArr.length()).map { j -> optArr.getString(j) }
            val safeIdx = item.getInt("correctIndex").coerceIn(0, (options.size - 1).coerceAtLeast(0))
            QuizQuestion(
                question = item.getString("question"),
                options = options,
                correctIndex = safeIdx,
                explanation = item.getString("explanation")
            )
        }
        return QuizData(
            topic = json.optString("topic", topic),
            questions = questions
        )
    }

    suspend fun generateFlashcardsStructured(
        topic: String,
        count: Int
    ): FlashcardDeck {
        val prompt = """
            Generate $count study flashcards about "$topic" (use Persian explanations/definitions, and original terms where helpful).
            Include front, back, a short example, and a short memoryTip in Persian for each card.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryFlashcardModel, fallbackFlashcardModel) { model, _ ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        require(jsonStr.isNotBlank()) { "Model returned empty flashcards JSON." }
        val json = JSONObject(jsonStr)
        val arr = json.getJSONArray("cards")
        val cards = (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            FlashcardItem(
                front = obj.getString("front"),
                back = obj.getString("back"),
                example = obj.optString("example", ""),
                memoryTip = obj.optString("memoryTip", "")
            )
        }
        return FlashcardDeck(
            topic = json.optString("topic", topic),
            cards = cards
        )
    }
}
