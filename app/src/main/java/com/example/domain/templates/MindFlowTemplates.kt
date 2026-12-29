package com.example.domain.templates

import com.example.data.preferences.AppLanguage

/**
 * Central registry exposing all 28 curated MindFlow templates organized across 6 categories.
 */
object MindFlowTemplates {
    val all: List<MindFlowTemplate> by lazy {
        WorkTemplates.all +
            ProjectTemplates.all +
            IdeationTemplates.all +
            StudyTemplates.all +
            LifeTemplates.all +
            CreativeAiTemplates.all
    }

    fun filter(
        category: TemplateCategory? = null,
        query: String = "",
        language: AppLanguage = AppLanguage.ENGLISH,
    ): List<MindFlowTemplate> {
        val byCat = if (category == null) all else all.filter { it.category == category }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return byCat
        return byCat.filter { it.matchesSearch(trimmed, language) }
    }
}
