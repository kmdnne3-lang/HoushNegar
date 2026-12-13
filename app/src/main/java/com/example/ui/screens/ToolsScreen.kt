package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.media.TextToSpeechManager
import com.example.viewmodel.ToolsViewModel

enum class AiToolType(
    val id: String,
    val titleFa: String,
    val descriptionFa: String,
    val icon: ImageVector
) {
    TRANSLATOR(
        id = "translator",
        titleFa = "مترجم هوشمند",
        descriptionFa = "ترجمه دقیق با نکات گرامری و تلفظ",
        icon = Icons.Rounded.Translate
    ),
    SUMMARIZER(
        id = "summarizer",
        titleFa = "خلاصه‌ساز متون",
        descriptionFa = "استخراج چکیده، نکات کلیدی و اقدامات",
        icon = Icons.Rounded.Summarize
    ),
    QUIZ(
        id = "quiz",
        titleFa = "آزمون‌ساز تعاملی",
        descriptionFa = "ساخت آزمون تستی با پاسخ‌نامه تشریحی",
        icon = Icons.Rounded.Quiz
    ),
    FLASHCARDS(
        id = "flashcards",
        titleFa = "فلش‌کارت آموزشی",
        descriptionFa = "مرور مفاهیم و لغات با کارت‌های چرخان",
        icon = Icons.Rounded.Style
    ),
    WRITER(
        id = "writer",
        titleFa = "تولید محتوا و نگارش",
        descriptionFa = "ایمیل، کپشن، مقاله، رزومه و داستان",
        icon = Icons.Rounded.EditNote
    ),
    CODER(
        id = "coder",
        titleFa = "دستیار برنامه‌نویسی",
        descriptionFa = "تولید کد، دیباگ، توضیح و بهینه‌سازی",
        icon = Icons.Rounded.Code
    )
}

@Composable
fun ToolsScreen(
    viewModel: ToolsViewModel,
    ttsManager: TextToSpeechManager,
    modifier: Modifier = Modifier
) {
    var activeTool by rememberSaveable { mutableStateOf<AiToolType?>(null) }

    if (activeTool != null) {
        BackHandler { activeTool = null }
        val tool = activeTool!!
        Column(modifier = modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { activeTool = null },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("tool_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "بازگشت به ابزارها"
                        )
                    }
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tool.titleFa,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                when (tool) {
                    AiToolType.TRANSLATOR -> TranslatorWorkspace(viewModel)
                    AiToolType.SUMMARIZER -> SummarizerWorkspace(viewModel)
                    AiToolType.QUIZ -> QuizWorkspace(viewModel)
                    AiToolType.FLASHCARDS -> FlashcardsWorkspace(viewModel)
                    AiToolType.WRITER -> WriterWorkspace(viewModel, ttsManager)
                    AiToolType.CODER -> CodeWorkspace(viewModel)
                }
            }
        }
    } else {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 164.dp),
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ToolsHeroBanner()
                }

                items(AiToolType.entries, key = { it.id }) { tool ->
                    ToolGridCard(
                        tool = tool,
                        onClick = { activeTool = tool }
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolsHeroBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_studio_banner_1796999911251),
            contentDescription = "بنر استودیو ابزارهای جمنای",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.25f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "استودیو ابزارهای جمنای",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Text(
                text = "ابزارهای تخصصی رایگان با خروجی ساختاریافته و تعاملی",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun ToolGridCard(
    tool: AiToolType,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .height(156.dp)
            .testTag("tool_card_${tool.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = tool.titleFa,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tool.titleFa,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tool.descriptionFa,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}
