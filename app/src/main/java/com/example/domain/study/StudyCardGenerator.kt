package com.example.domain.study

import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity

data class StudyFlashcard(
    val nodeId: Long,
    val title: String,
    val parentContext: String,
    val emoji: String,
    val colorHex: String,
    val noteText: String,
    val childBullets: List<String>,
    val checklistBullets: List<String>,
    val url: String,
) {
    val hasBackContent: Boolean
        get() = noteText.isNotBlank() || childBullets.isNotEmpty() ||
            checklistBullets.isNotEmpty() || url.isNotBlank()
}

enum class FlashcardStatus {
    UNSEEN,
    KNOW,
    REVIEW_AGAIN,
}

/**
 * Builds flashcards and compact AI quiz outlines directly from an active mind map's nodes.
 */
object StudyCardGenerator {

    private const val MAX_QUIZ_OUTLINE_CHARS = 12_000

    fun buildFlashcards(
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
    ): List<StudyFlashcard> {
        if (nodes.isEmpty()) return emptyList()

        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistsByNode = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }

        val ordered = mutableListOf<NodeEntity>()
        val visited = mutableSetOf<Long>()

        fun dfs(node: NodeEntity) {
            if (!visited.add(node.id)) return
            ordered.add(node)
            childrenByParent[node.id].orEmpty().forEach { dfs(it) }
        }

        val root = nodes.firstOrNull { it.isMainRoot } ?: nodes.first()
        dfs(root)
        nodes.filter { it.id !in visited }.forEach { dfs(it) }

        val richCards = mutableListOf<StudyFlashcard>()
        val fallbackLeafCards = mutableListOf<StudyFlashcard>()

        for (node in ordered) {
            val kids = childrenByParent[node.id].orEmpty()
            val tasks = checklistsByNode[node.id].orEmpty()
            val parentTitle = node.parentId?.let { nodeById[it]?.text }.orEmpty()

            val card = StudyFlashcard(
                nodeId = node.id,
                title = node.text.trim().ifEmpty { "Untitled" },
                parentContext = parentTitle,
                emoji = node.iconEmoji.trim(),
                colorHex = node.colorHex,
                noteText = node.note.trim(),
                childBullets = kids.map { it.text.trim() }.filter { it.isNotEmpty() },
                checklistBullets = tasks.map {
                    val mark = if (it.isDone) "✓" else "○"
                    "$mark ${it.text.trim()}"
                },
                url = node.url.trim(),
            )
            if (card.hasBackContent) {
                richCards.add(card)
            } else if (!node.isMainRoot) {
                fallbackLeafCards.add(card)
            }
        }

        // Prefer nodes with meaningful notes, checklists, or sub-branches; fall back to leaves for small maps.
        return if (richCards.isNotEmpty()) richCards else fallbackLeafCards
    }

    fun buildQuizOutline(
        mapTitle: String,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
    ): String {
        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistsByNode = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }
        val visited = mutableSetOf<Long>()
        val sb = StringBuilder()
        sb.append("Mind Map Title: ").append(mapTitle).append('\n')

        fun appendNode(node: NodeEntity, depth: Int) {
            if (sb.length >= MAX_QUIZ_OUTLINE_CHARS || !visited.add(node.id)) return
            val indent = "  ".repeat(depth.coerceAtMost(8))
            sb.append(indent).append("- ").append(node.text.trim()).append('\n')
            if (node.note.isNotBlank() && sb.length < MAX_QUIZ_OUTLINE_CHARS) {
                sb.append(indent).append("  Note: ").append(node.note.trim().replace("\n", " ").take(400)).append('\n')
            }
            val tasks = checklistsByNode[node.id].orEmpty()
            if (tasks.isNotEmpty() && sb.length < MAX_QUIZ_OUTLINE_CHARS) {
                val joined = tasks.take(8).joinToString("; ") { it.text.trim() }
                sb.append(indent).append("  Tasks: ").append(joined).append('\n')
            }
            childrenByParent[node.id].orEmpty().forEach { appendNode(it, depth + 1) }
        }

        val root = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        if (root != null) appendNode(root, 0)
        nodes.filter { it.id !in visited }.forEach { appendNode(it, 0) }

        return sb.toString().take(MAX_QUIZ_OUTLINE_CHARS)
    }
}
