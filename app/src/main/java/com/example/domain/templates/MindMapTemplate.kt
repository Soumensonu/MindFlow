package com.example.domain.templates

import com.example.data.local.LinkLineStyle
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.data.preferences.AppLanguage
import com.example.domain.ai.ParsedMindLink
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.ai.ParsedMindNode
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodePalette
import com.example.domain.layout.TreeLayoutEngine

/** Inline 3-language text container for template names, descriptions, and starter node trees. */
data class LocalizedText(
    val en: String,
    val bn: String = en,
    val hi: String = en,
) {
    fun resolve(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> en
        AppLanguage.BENGALI -> bn.ifBlank { en }
        AppLanguage.HINDI -> hi.ifBlank { en }
    }

    fun matchesQuery(rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isEmpty()) return true
        return en.contains(q, ignoreCase = true) ||
            bn.contains(q, ignoreCase = true) ||
            hi.contains(q, ignoreCase = true)
    }
}

/** Starter node definition with localized text/note/checklists and optional Group 10 task metadata. */
data class TemplateNodeSpec(
    val tempId: String,
    val text: LocalizedText,
    val emoji: String = "",
    val note: LocalizedText? = null,
    val colorHex: String? = null,
    val shape: NodeShape = NodeShape.ROUNDED,
    val tags: List<String> = emptyList(),
    val checklist: List<LocalizedText> = emptyList(),
    val checklistDoneFlags: List<Boolean> = emptyList(),
    val priority: NodePriority = NodePriority.NONE,
    val manualProgress: Int? = null,
    val isTaskDone: Boolean = false,
    val children: List<TemplateNodeSpec> = emptyList(),
) {
    fun toParsedNode(language: AppLanguage): ParsedMindNode = ParsedMindNode(
        tempId = tempId,
        text = text.resolve(language),
        emoji = emoji,
        note = note?.resolve(language).orEmpty(),
        colorHex = colorHex,
        shape = shape,
        tags = tags,
        checklist = checklist.map { it.resolve(language) },
        checklistDoneFlags = checklistDoneFlags,
        priority = priority.storageKey,
        manualProgress = manualProgress,
        isTaskDone = isTaskDone,
        children = children.map { it.toParsedNode(language) },
    )
}

data class TemplateLinkSpec(
    val fromRef: String,
    val toRef: String,
    val label: LocalizedText,
    val lineStyle: LinkLineStyle = LinkLineStyle.DASHED,
    val colorHex: String = "#38BDF8",
) {
    fun toParsedLink(language: AppLanguage): ParsedMindLink = ParsedMindLink(
        fromRef = fromRef,
        toRef = toRef,
        label = label.resolve(language),
        lineStyle = lineStyle,
        colorHex = colorHex,
    )
}

/** Starter Group 10 visual overlay (Boundary, Summary bracket, or Callout) linked via node tempIds. */
data class TemplateGroupSpec(
    val type: NodeGroupType,
    val memberTempIds: List<String>,
    val label: LocalizedText,
    val colorHex: String = "#6366F1",
    val style: NodeGroupStyle = NodeGroupStyle.DASHED,
)

/**
 * Production mind map template definition containing localized metadata, starter hierarchy,
 * optional cross-links, and optional Group 10 visual groups.
 *
 * Keeps class name [MindFlowTemplate] for compatibility with existing ViewModel/Repository callers.
 */
data class MindFlowTemplate(
    val id: String,
    val title: LocalizedText,
    val emoji: String,
    val category: TemplateCategory,
    val description: LocalizedText,
    val layout: MapLayoutType,
    val root: TemplateNodeSpec,
    val links: List<TemplateLinkSpec> = emptyList(),
    val groups: List<TemplateGroupSpec> = emptyList(),
) {
    val nodeCount: Int by lazy { countNodes(root) }
    val checklistCount: Int by lazy { countChecklists(root) }
    val maxDepth: Int by lazy { computeMaxDepth(root) }
    val groupCount: Int get() = groups.size

    fun localizedTitle(language: AppLanguage): String = title.resolve(language)
    fun localizedDescription(language: AppLanguage): String = description.resolve(language)

    fun matchesSearch(query: String, language: AppLanguage): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return title.matchesQuery(q) ||
            description.matchesQuery(q) ||
            category.label.matchesQuery(q) ||
            layout.label.contains(q, ignoreCase = true) ||
            title.resolve(language).contains(q, ignoreCase = true)
    }

    /** Generates a fresh [ParsedMindMapDocument] localized for [language] ready for Room insertion. */
    fun toDocument(language: AppLanguage = AppLanguage.ENGLISH): ParsedMindMapDocument =
        ParsedMindMapDocument(
            title = title.resolve(language),
            layout = layout,
            root = root.toParsedNode(language),
            links = links.map { it.toParsedLink(language) },
            nodeCount = nodeCount,
            checklistCount = checklistCount,
            linkCount = links.size,
            maxDepth = maxDepth,
        )

    /** Pre-arranged miniature preview nodes ready for [MiniMapPreviewCanvas]. */
    fun previewNodes(language: AppLanguage = AppLanguage.ENGLISH): List<NodeEntity> {
        val list = mutableListOf<NodeEntity>()
        var nextId = 1L
        fun flatten(node: TemplateNodeSpec, parentId: Long?, orderIndex: Int, inheritedColor: String?) {
            val id = nextId++
            val colorHex = when {
                parentId == null -> node.colorHex ?: NodePalette.ROOT_DEFAULT_HEX
                node.colorHex != null -> node.colorHex
                inheritedColor != null -> inheritedColor
                else -> NodePalette.nextBranchColor(orderIndex).first
            }
            list.add(
                NodeEntity(
                    id = id,
                    mapId = 0L,
                    parentId = parentId,
                    text = node.text.resolve(language),
                    iconEmoji = node.emoji,
                    note = node.note?.resolve(language).orEmpty(),
                    tagsJson = NodeTagsCodec.encode(node.tags),
                    colorHex = colorHex,
                    textColorHex = NodePalette.readableTextHex(colorHex),
                    shape = node.shape.storageKey,
                    orderIndex = orderIndex,
                    priority = node.priority.storageKey,
                    manualProgress = node.manualProgress,
                    isTaskDone = node.isTaskDone,
                )
            )
            node.children.forEachIndexed { idx, child ->
                val childInherited = if (parentId == null) {
                    child.colorHex ?: NodePalette.nextBranchColor(idx).first
                } else {
                    colorHex
                }
                flatten(child, id, idx, childInherited)
            }
        }
        flatten(root, parentId = null, orderIndex = 0, inheritedColor = null)
        return TreeLayoutEngine.arrange(list, layout)
    }

    private fun countNodes(node: TemplateNodeSpec): Int =
        1 + node.children.sumOf { countNodes(it) }

    private fun countChecklists(node: TemplateNodeSpec): Int =
        node.checklist.size + node.children.sumOf { countChecklists(it) }

    private fun computeMaxDepth(node: TemplateNodeSpec): Int =
        if (node.children.isEmpty()) 1 else 1 + node.children.maxOf { computeMaxDepth(it) }
}

internal fun t(en: String, bn: String, hi: String): LocalizedText =
    LocalizedText(en = en, bn = bn, hi = hi)

internal fun node(
    id: String,
    en: String,
    bn: String,
    hi: String,
    emoji: String = "",
    colorHex: String? = null,
    shape: NodeShape = NodeShape.ROUNDED,
    note: LocalizedText? = null,
    tags: List<String> = emptyList(),
    checklist: List<LocalizedText> = emptyList(),
    checklistDoneFlags: List<Boolean> = emptyList(),
    priority: NodePriority = NodePriority.NONE,
    manualProgress: Int? = null,
    isTaskDone: Boolean = false,
    children: List<TemplateNodeSpec> = emptyList(),
): TemplateNodeSpec = TemplateNodeSpec(
    tempId = id,
    text = LocalizedText(en, bn, hi),
    emoji = emoji,
    note = note,
    colorHex = colorHex,
    shape = shape,
    tags = tags,
    checklist = checklist,
    checklistDoneFlags = checklistDoneFlags,
    priority = priority,
    manualProgress = manualProgress,
    isTaskDone = isTaskDone,
    children = children,
)
