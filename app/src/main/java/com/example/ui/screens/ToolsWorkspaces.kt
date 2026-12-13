package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.media.TextToSpeechManager
import com.example.ui.components.MarkdownMessageView
import com.example.ui.theme.SuccessGreen
import com.example.viewmodel.ToolResultState
import com.example.viewmodel.ToolsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslatorWorkspace(viewModel: ToolsViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state by viewModel.translationState.collectAsStateWithLifecycle()

    val langs = listOf("تشخیص خودکار", "فارسی", "انگلیسی", "عربی", "فرانسوی", "آلمانی", "ترکی")
    val targetLangs = listOf("فارسی", "انگلیسی", "عربی", "فرانسوی", "آلمانی", "ترکی", "اسپانیایی")
    val tones = listOf("طبیعی و روان", "رسمی و اداری", "محاوره‌ای", "تخصصی و علمی")

    var sourceLang by rememberSaveable { mutableStateOf("تشخیص خودکار") }
    var targetLang by rememberSaveable { mutableStateOf("فارسی") }
    var tone by rememberSaveable { mutableStateOf("طبیعی و روان") }
    var inputText by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("زبان مبدا:", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            langs.forEach { l ->
                FilterChip(selected = sourceLang == l, onClick = { sourceLang = l }, label = { Text(l) })
            }
        }

        Text("زبان مقصد:", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targetLangs.forEach { l ->
                FilterChip(selected = targetLang == l, onClick = { targetLang = l }, label = { Text(l) })
            }
        }

        Text("لحن ترجمه:", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tones.forEach { t ->
                FilterChip(selected = tone == t, onClick = { tone = t }, label = { Text(t) })
            }
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("متن برای ترجمه") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("translator_input")
        )

        Button(
            onClick = { viewModel.translate(inputText, sourceLang, targetLang, tone) },
            enabled = inputText.isNotBlank() && state !is ToolResultState.Loading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("translate_submit_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ترجمه هوشمند با نکات گرامری")
        }

        when (val s = state) {
            ToolResultState.Idle -> Unit
            ToolResultState.Loading -> ToolLoadingBox("در حال ترجمه دقیق…")
            is ToolResultState.Streaming -> Unit
            is ToolResultState.Error -> ToolErrorBox(s.message)
            is ToolResultState.Success -> {
                val res = s.data
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ترجمه نهایی", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(res.translatedText))
                                    Toast.makeText(context, "ترجمه کپی شد", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("copy_translation_button")
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی ترجمه")
                            }
                        }
                        Text(res.translatedText, style = MaterialTheme.typography.bodyLarge)

                        if (res.pronunciationHint.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "تلفظ: ${res.pronunciationHint}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        if (res.grammarNotes.isNotEmpty()) {
                            Text("نکات گرامری و اصطلاحات:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            res.grammarNotes.forEach { note ->
                                Text("• $note", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if (res.alternatives.isNotEmpty()) {
                            Text("عبارت‌های جایگزین:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                            res.alternatives.forEach { alt ->
                                Text("• $alt", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummarizerWorkspace(viewModel: ToolsViewModel) {
    val state by viewModel.summaryState.collectAsStateWithLifecycle()
    val styles = listOf("چکیده کوتاه و دقیق", "بولت‌پوینت تحلیلی", "اجرایی و کاربردی")
    var style by rememberSaveable { mutableStateOf(styles.first()) }
    var text by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.forEach { s ->
                FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s) })
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("مقاله، متن یا گزارش طولانی را اینجا وارد کنید") },
            minLines = 5,
            maxLines = 10,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("summarizer_input")
        )

        Button(
            onClick = { viewModel.summarize(text, style) },
            enabled = text.isNotBlank() && state !is ToolResultState.Loading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("summarize_submit_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("خلاصه‌سازی ساختاریافته")
        }

        when (val s = state) {
            ToolResultState.Idle -> Unit
            ToolResultState.Loading -> ToolLoadingBox("در حال استخراج نکات کلیدی…")
            is ToolResultState.Streaming -> Unit
            is ToolResultState.Error -> ToolErrorBox(s.message)
            is ToolResultState.Success -> {
                val res = s.data
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(res.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        Text(res.tldr, style = MaterialTheme.typography.bodyLarge)
                        if (res.keyPoints.isNotEmpty()) {
                            Text("نکات کلیدی:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            res.keyPoints.forEach { pt -> Text("• $pt", style = MaterialTheme.typography.bodyMedium) }
                        }
                        if (res.actionItems.isNotEmpty()) {
                            Text("گام‌های عملی پیشنهادی:", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                            res.actionItems.forEach { act -> Text("✓ $act", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizWorkspace(viewModel: ToolsViewModel) {
    val state by viewModel.quizState.collectAsStateWithLifecycle()
    val selections by viewModel.quizSelections.collectAsStateWithLifecycle()

    var topic by rememberSaveable { mutableStateOf("") }
    val difficulties = listOf("آسان", "متوسط", "پیشرفته")
    var difficulty by rememberSaveable { mutableStateOf("متوسط") }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("موضوع آزمون (مثلاً: فیزیک، تاریخ ایران، کاتلین)") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quiz_topic_input")
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            difficulties.forEach { d ->
                FilterChip(selected = difficulty == d, onClick = { difficulty = d }, label = { Text(d) })
            }
        }

        Button(
            onClick = { viewModel.generateQuiz(topic, difficulty, 5) },
            enabled = topic.isNotBlank() && state !is ToolResultState.Loading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("generate_quiz_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ساخت آزمون تعاملی ۵ سواله")
        }

        when (val s = state) {
            ToolResultState.Idle -> Unit
            ToolResultState.Loading -> ToolLoadingBox("جمنای در حال طراحی سوالات آزمون…")
            is ToolResultState.Streaming -> Unit
            is ToolResultState.Error -> ToolErrorBox(s.message)
            is ToolResultState.Success -> {
                val quiz = s.data
                val correctCount = quiz.questions.indices.count { qIdx ->
                    selections[qIdx] == quiz.questions[qIdx].correctIndex
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${quiz.topic} (امتیاز: $correctCount از ${quiz.questions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = { viewModel.resetQuizAnswers() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "شروع مجدد آزمون")
                    }
                }

                quiz.questions.forEachIndexed { qIdx, q ->
                    val chosen = selections[qIdx]
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${qIdx + 1}. ${q.question}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            q.options.forEachIndexed { optIdx, opt ->
                                val isChosen = chosen == optIdx
                                val isCorrect = optIdx == q.correctIndex
                                val bgColor = when {
                                    chosen == null -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    isCorrect -> SuccessGreen.copy(alpha = 0.22f)
                                    isChosen -> MaterialTheme.colorScheme.errorContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bgColor,
                                    border = if (chosen != null && isCorrect) {
                                        BorderStroke(1.dp, SuccessGreen)
                                    } else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = chosen == null) {
                                            viewModel.selectQuizAnswer(qIdx, optIdx)
                                        }
                                        .testTag("quiz_q${qIdx}_opt$optIdx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(opt, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                        if (chosen != null && isCorrect) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = "پاسخ صحیح", tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            if (chosen != null) {
                                Text(
                                    text = "توضیح: ${q.explanation}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FlashcardsWorkspace(viewModel: ToolsViewModel) {
    val state by viewModel.flashcardState.collectAsStateWithLifecycle()
    var topic by rememberSaveable { mutableStateOf("") }
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    var flipped by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("موضوع فلش‌کارت (مثلاً: لغات آیلتس، آناتومی، الگوریتم‌ها)") },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("flashcard_topic_input")
        )

        Button(
            onClick = {
                currentIndex = 0
                flipped = false
                viewModel.generateFlashcards(topic, 6)
            },
            enabled = topic.isNotBlank() && state !is ToolResultState.Loading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("generate_flashcards_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("تولید ۶ فلش‌کارت آموزشی")
        }

        when (val s = state) {
            ToolResultState.Idle -> Unit
            ToolResultState.Loading -> ToolLoadingBox("در حال ساخت فلش‌کارت‌ها…")
            is ToolResultState.Streaming -> Unit
            is ToolResultState.Error -> ToolErrorBox(s.message)
            is ToolResultState.Success -> {
                val deck = s.data
                if (deck.cards.isNotEmpty()) {
                    val safeIdx = currentIndex.coerceIn(0, deck.cards.lastIndex)
                    val card = deck.cards[safeIdx]

                    Text(
                        text = "${deck.topic} — کارت ${safeIdx + 1} از ${deck.cards.size}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Card(
                        onClick = { flipped = !flipped },
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (flipped) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .testTag("flashcard_flip_card")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flip,
                                contentDescription = "چرخش کارت",
                                modifier = Modifier.align(Alignment.TopEnd)
                            )
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (flipped) card.back else card.front,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                if (flipped && card.example.isNotBlank()) {
                                    Text("مثال: ${card.example}", style = MaterialTheme.typography.bodyMedium)
                                }
                                if (flipped && card.memoryTip.isNotBlank()) {
                                    Text("نکته حفظی: ${card.memoryTip}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Text(
                                text = if (flipped) "پشت کارت (برای بازگشت بزنید)" else "روی کارت (برای مشاهده پاسخ بزنید)",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (safeIdx > 0) {
                                    currentIndex = safeIdx - 1
                                    flipped = false
                                }
                            },
                            enabled = safeIdx > 0,
                            modifier = Modifier.testTag("flashcard_prev_button")
                        ) {
                            Text("کارت قبلی")
                        }
                        Button(
                            onClick = {
                                if (safeIdx < deck.cards.lastIndex) {
                                    currentIndex = safeIdx + 1
                                    flipped = false
                                }
                            },
                            enabled = safeIdx < deck.cards.lastIndex,
                            modifier = Modifier.testTag("flashcard_next_button")
                        ) {
                            Text("کارت بعدی")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriterWorkspace(
    viewModel: ToolsViewModel,
    ttsManager: TextToSpeechManager
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state by viewModel.writerState.collectAsStateWithLifecycle()
    val isSpeaking by ttsManager.isSpeaking.collectAsStateWithLifecycle()
    val speakingId by ttsManager.speakingMessageId.collectAsStateWithLifecycle()

    val formats = listOf("ایمیل رسمی", "کپشن اینستاگرام", "مقاله وبلاگ", "نامه اداری", "داستان کوتاه")
    val tones = listOf("حرفه‌ای", "صمیمی", "ادبی", "متقاعدکننده")
    var format by rememberSaveable { mutableStateOf(formats.first()) }
    var tone by rememberSaveable { mutableStateOf(tones.first()) }
    var topic by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            formats.forEach { f -> FilterChip(selected = format == f, onClick = { format = f }, label = { Text(f) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tones.forEach { t -> FilterChip(selected = tone == t, onClick = { tone = t }, label = { Text(t) }) }
        }

        OutlinedTextField(
            value = topic,
            onValueChange = { topic = it },
            label = { Text("موضوع یا جزئیات متن") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("writer_topic_input")
        )

        Button(
            onClick = { viewModel.generateContent(format, tone, topic) },
            enabled = topic.isNotBlank() && state !is ToolResultState.Loading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("writer_submit_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("نگارش متن با جمنای")
        }

        when (val s = state) {
            ToolResultState.Idle -> Unit
            ToolResultState.Loading -> ToolLoadingBox("در حال نگارش متن…")
            is ToolResultState.Streaming -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    MarkdownMessageView(
                        markdown = s.partialText,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            is ToolResultState.Error -> ToolErrorBox(s.message)
            is ToolResultState.Success -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            val activeSpeak = isSpeaking && speakingId == "writer_tts"
                            IconButton(onClick = { ttsManager.speak(s.data, "writer_tts") }) {
                                Icon(if (activeSpeak) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, contentDescription = "خواندن")
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(s.data))
                                    Toast.makeText(context, "متن کپی شد", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی")
                            }
                        }
                        MarkdownMessageView(markdown = s.data)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodeWorkspace(viewModel: ToolsViewModel) {
    val state by viewModel.codeState.collectAsStateWithLifecycle()
    val languages = listOf("Kotlin", "Python", "JavaScript", "TypeScript", "SQL", "C++", "HTML/CSS")
    val tasks = listOf("تولید کد جدید", "رفع خطا (Debug)", "توضیح خط‌به‌خط", "بهینه‌سازی")

    var lang by rememberSaveable { mutableStateOf(languages.first()) }
    var task by rememberSaveable { mutableStateOf(tasks.first()) }
    var input by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            languages.forEach { l -> FilterChip(selected = lang == l, onClick = { lang = l }, label = { Text(l) }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tasks.forEach { t -> FilterChip(selected = task == t, onClick = { task = t }, label = { Text(t) }) }
        }

        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            label = { Text("توضیح کد مورد نیاز یا قطعه کد خود را وارد کنید") },
            minLines = 4,
            maxLines = 10,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("code_input")
        )

        Button(
            onClick = { viewModel.runCodeAssistant(lang, task, input) },
            enabled = input.isNotBlank() && state !is ToolResultState.Loading,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("code_submit_button")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("اجرای دستیار برنامه‌نویسی")
        }

        when (val s = state) {
            ToolResultState.Idle -> Unit
            ToolResultState.Loading -> ToolLoadingBox("در حال تحلیل و نوشتن کد…")
            is ToolResultState.Streaming -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    MarkdownMessageView(markdown = s.partialText, modifier = Modifier.padding(16.dp))
                }
            }
            is ToolResultState.Error -> ToolErrorBox(s.message)
            is ToolResultState.Success -> {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    MarkdownMessageView(markdown = s.data, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ToolLoadingBox(message: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
            Text(message, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ToolErrorBox(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(14.dp)
        )
    }
}
