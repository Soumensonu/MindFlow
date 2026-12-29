package com.example.domain.templates

import com.example.data.preferences.AppLanguage

enum class TemplateCategory(
    val id: String,
    val label: LocalizedText,
    val accentHex: String,
    val iconKey: String,
) {
    WORK(
        id = "work",
        label = LocalizedText(en = "Work", bn = "কাজ ও ব্যবসা", hi = "कार्य और व्यवसाय"),
        accentHex = "#6366F1",
        iconKey = "briefcase",
    ),
    PROJECT(
        id = "project",
        label = LocalizedText(en = "Project", bn = "প্রকল্প", hi = "प्रोजेक्ट"),
        accentHex = "#0EA5E9",
        iconKey = "rocket",
    ),
    IDEATION(
        id = "ideation",
        label = LocalizedText(en = "Ideation", bn = "ভাবনাচিন্তা", hi = "विचार-मंथन"),
        accentHex = "#F59E0B",
        iconKey = "lightbulb",
    ),
    STUDY(
        id = "study",
        label = LocalizedText(en = "Study", bn = "পড়াশোনা", hi = "अध्ययन"),
        accentHex = "#10B981",
        iconKey = "school",
    ),
    LIFE(
        id = "life",
        label = LocalizedText(en = "Life", bn = "ব্যক্তিগত জীবন", hi = "व्यक्तिगत जीवन"),
        accentHex = "#EC4899",
        iconKey = "favorite",
    ),
    CREATIVE_AI(
        id = "creative_ai",
        label = LocalizedText(en = "Creative & AI", bn = "সৃজনশীল ও AI", hi = "क्रिएटिव और AI"),
        accentHex = "#8B5CF6",
        iconKey = "sparkles",
    );

    fun localizedLabel(language: AppLanguage): String = label.resolve(language)

    companion object {
        fun fromId(id: String?): TemplateCategory? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}
