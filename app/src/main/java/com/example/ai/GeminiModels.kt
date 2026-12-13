package com.example.ai

import com.google.firebase.ai.type.ThinkingLevel

enum class AiModelPreset(
    val id: String,
    val modelName: String,
    val thinkingLevel: ThinkingLevel,
    val titleFa: String,
    val subtitleFa: String
) {
    BALANCED(
        id = "balanced",
        modelName = "gemini-4-hydrogen",
        thinkingLevel = ThinkingLevel.LOW,
        titleFa = "هیدروژن (متعادل)",
        subtitleFa = "هوشمند، رایگان و چندوجهی"
    ),
    FAST(
        id = "fast",
        modelName = "gemini-3.5-flash-lite",
        thinkingLevel = ThinkingLevel.MINIMAL,
        titleFa = "فلش لایت (آنی)",
        subtitleFa = "پاسخ فوق‌سریع و سبک"
    ),
    DEEP_THINK(
        id = "deep_think",
        modelName = "gemini-4-hydrogen",
        thinkingLevel = ThinkingLevel.HIGH,
        titleFa = "تفکر عمیق",
        subtitleFa = "تحلیل پیچیده و استدلال دقیق"
    ),
    FLASH_38(
        id = "flash_38",
        modelName = "gemini-3.8-flash",
        thinkingLevel = ThinkingLevel.LOW,
        titleFa = "جمنای ۳.۸ فلش",
        subtitleFa = "مدل سریع و توانمند"
    );

    companion object {
        fun fromId(id: String): AiModelPreset = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class AiPersona(
    val id: String,
    val titleFa: String,
    val systemPrompt: String
) {
    GENERAL(
        id = "general",
        titleFa = "دستیار همه‌کاره",
        systemPrompt = "تو هوش‌نگار هستی؛ یک دستیار هوش مصنوعی دقیق، مودب، خلاق و همه‌کاره متصل به جمنای. به زبان فارسی روان و ساختاریافته پاسخ بده، مگر اینکه کاربر زبان دیگری بخواهد. از تیتر، فهرست بولت و بلوک کد استاندارد برای خوانایی بیشتر استفاده کن."
    ),
    CODER(
        id = "coder",
        titleFa = "برنامه‌نویس ارشد",
        systemPrompt = "تو یک مهندس نرم‌افزار و برنامه‌نویس ارشد هستی. کد تمیز، مدرن، امن و بدون خطا بنویس، با توضیحات مختصر و شفاف به فارسی و بلوک‌های کد استاندارد Markdown."
    ),
    TUTOR(
        id = "tutor",
        titleFa = "معلم و استاد",
        systemPrompt = "تو یک معلم دلسوز و متخصص هستی. مفاهیم سخت ریاضی، علوم، زبان و درسی را گام‌به‌گام، با مثال‌های ملموس و زبان ساده فارسی آموزش بده."
    ),
    WRITER(
        id = "writer",
        titleFa = "نویسنده خلاق",
        systemPrompt = "تو یک نویسنده، ویراستار و تولیدکننده محتوای حرفه‌ای به زبان فارسی و انگلیسی هستی. متن‌هایی جذاب، ادبی، خوش‌آهنگ و بدون غلط املایی و نگارشی خلق کن."
    ),
    STRATEGIST(
        id = "strategist",
        titleFa = "مشاور و ایده‌پرداز",
        systemPrompt = "تو یک مشاور کسب‌وکار، تحلیل‌گر محصول و استراتژیست هستی. ایده‌های عملی، تحلیل نقاط قوت و ضعف و برنامه گام‌به‌گام ارائه بده."
    )
}

data class TranslationResult(
    val translatedText: String,
    val pronunciationHint: String,
    val grammarNotes: List<String>,
    val alternatives: List<String>
)

data class SummaryResult(
    val title: String,
    val tldr: String,
    val keyPoints: List<String>,
    val actionItems: List<String>
)

data class QuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class QuizData(
    val topic: String,
    val questions: List<QuizQuestion>
)

data class FlashcardItem(
    val front: String,
    val back: String,
    val example: String,
    val memoryTip: String
)

data class FlashcardDeck(
    val topic: String,
    val cards: List<FlashcardItem>
)
