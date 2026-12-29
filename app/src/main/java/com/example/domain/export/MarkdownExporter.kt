package com.example.domain.export

import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeProgressCalculator
import com.example.domain.content.NodeTagsCodec
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MarkdownExportOptions(
    val useHeadings: Boolean = true,
    val includeNotes: Boolean = true,
    val includeTaskMetadata: Boolean = true,
)

/**
 * Exports a Mind Map as clean Markdown supporting:
 * - Headings + Bullets (`##`..`######` for levels 1–5, indented bullets beyond) OR Nested Bullets Only
 * - Optional blockquote notes (`>`)
 * - Optional task checkboxes (`- [x]` / `- [ ]`), priority tags, progress %, and due dates
 * - Emojis, tags, URLs, checklists, floating nodes, and relationship cross-links
 */
object MarkdownExporter {

    fun export(
        map: MindMapEntity,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
        links: List<NodeLinkEntity>,
        options: MarkdownExportOptions = MarkdownExportOptions(),
        progressByNodeId: Map<Long, NodeProgress>? = null,
    ): String {
        val sb = StringBuilder()
        sb.append("# ").append(escapeInlineMarkdown(map.title)).append("\n\n")

        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistByNodeId = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }
        val progressMap = progressByNodeId ?: NodeProgressCalculator.compute(nodes, checklistByNodeId)
        val visited = mutableSetOf<Long>()

        val dueFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }

        fun formatTaskSuffix(node: NodeEntity, progress: NodeProgress?): String {
            if (!options.includeTaskMetadata) return ""
            val parts = mutableListOf<String>()
            if (node.priorityEnum.isVisibleBadge) {
                parts.add("`priority:${node.priorityEnum.storageKey.lowercase(Locale.US)}`")
            }
            if (progress != null && progress.hasAnyProgress) {
                parts.add("`${progress.percent}%`")
            }
            if (node.hasDueDate && node.dueDateMs != null) {
                parts.add("`due:${dueFormatter.format(Date(node.dueDateMs))}`")
            }
            return if (parts.isEmpty()) "" else " " + parts.joinToString(" ")
        }

        fun hasTaskState(node: NodeEntity, items: List<NodeChecklistItemEntity>): Boolean {
            return node.isTaskDone || node.manualProgress != null || node.priorityEnum.isVisibleBadge ||
                node.hasDueDate || items.isNotEmpty()
        }

        fun formatTitle(node: NodeEntity, bold: Boolean, progress: NodeProgress?): String {
            val emojiPrefix = node.iconEmoji.trim().takeIf { it.isNotEmpty() }?.let { "$it " } ?: ""
            val cleanText = escapeInlineMarkdown(node.text.replace("\n", " ").trim())
            val titlePart = if (bold) "**$cleanText**" else cleanText
            val tags = NodeTagsCodec.decode(node.tagsJson)
            val tagsSuffix = if (tags.isNotEmpty()) {
                " " + tags.joinToString(" ") { "`#${escapeInlineMarkdown(it)}`" }
            } else {
                ""
            }
            return "$emojiPrefix$titlePart$tagsSuffix${formatTaskSuffix(node, progress)}"
        }

        fun writeNodeDetails(node: NodeEntity, items: List<NodeChecklistItemEntity>, detailIndent: String) {
            if (options.includeNotes && node.note.isNotBlank()) {
                node.note.lines().forEach { line ->
                    sb.append(detailIndent).append("> ").append(line).append("\n")
                }
            }
            if (node.url.isNotBlank()) {
                sb.append(detailIndent).append("Link: ").append(node.url.trim()).append("\n")
            }
            if (options.includeTaskMetadata) {
                items.forEach { item ->
                    val mark = if (item.isDone) "x" else " "
                    sb.append(detailIndent).append("- [").append(mark).append("] ")
                        .append(escapeInlineMarkdown(item.text)).append("\n")
                }
            }
        }

        fun writeNode(node: NodeEntity, depth: Int, isMainTree: Boolean) {
            if (!visited.add(node.id)) return
            val items = checklistByNodeId[node.id].orEmpty()
            val progress = progressMap[node.id]
            val taskTracked = options.includeTaskMetadata && hasTaskState(node, items)
            val taskDone = node.isTaskDone || (progress?.percent == 100 && taskTracked)

            if (isMainTree && depth == 0) {
                // Root node title is already emitted as `# Title`; emit its details and children
                writeNodeDetails(node, items, detailIndent = "")
                if (options.includeNotes && node.note.isNotBlank() || node.url.isNotBlank() || items.isNotEmpty()) {
                    sb.append("\n")
                }
                childrenByParent[node.id].orEmpty().forEach { child ->
                    writeNode(child, depth = 1, isMainTree = true)
                }
                return
            }

            if (options.useHeadings && isMainTree && depth in 1..5) {
                val hashes = "#".repeat((depth + 1).coerceAtMost(6))
                sb.append(hashes).append(" ").append(formatTitle(node, bold = false, progress = progress)).append("\n")
                if (taskTracked) {
                    val mark = if (taskDone) "x" else " "
                    sb.append("- [").append(mark).append("] Status: ")
                        .append(if (taskDone) "Done" else "Open").append("\n")
                }
                writeNodeDetails(node, items, detailIndent = "")
                sb.append("\n")
                childrenByParent[node.id].orEmpty().forEach { child ->
                    writeNode(child, depth + 1, isMainTree = true)
                }
            } else {
                val bulletDepth = if (options.useHeadings && isMainTree && depth > 5) {
                    depth - 6
                } else {
                    (depth - if (isMainTree) 1 else 0).coerceAtLeast(0)
                }
                val indent = "  ".repeat(bulletDepth)
                val prefix = if (taskTracked) {
                    if (taskDone) "- [x] " else "- [ ] "
                } else {
                    "- "
                }
                sb.append(indent).append(prefix)
                    .append(formatTitle(node, bold = false, progress = progress))
                    .append("\n")

                writeNodeDetails(node, items, detailIndent = "  ".repeat(bulletDepth + 1))

                childrenByParent[node.id].orEmpty().forEach { child ->
                    writeNode(child, depth + 1, isMainTree = isMainTree)
                }
            }
        }

        val mainRoot = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        if (mainRoot != null) {
            writeNode(mainRoot, depth = 0, isMainTree = true)
        }

        val floatingRoots = nodes.filter {
            it.isFloating && (it.parentId == null || it.parentId !in nodeById) && it.id != mainRoot?.id
        }
        if (floatingRoots.isNotEmpty()) {
            sb.append("\n## Floating Nodes\n\n")
            floatingRoots.forEach { floating ->
                writeNode(floating, depth = 0, isMainTree = false)
            }
        }

        if (links.isNotEmpty()) {
            sb.append("\n## Relationship Links\n\n")
            links.forEach { link ->
                val from = nodeById[link.fromNodeId]?.text?.let { escapeInlineMarkdown(it) } ?: return@forEach
                val to = nodeById[link.toNodeId]?.text?.let { escapeInlineMarkdown(it) } ?: return@forEach
                val label = link.label.trim().takeIf { it.isNotEmpty() }
                    ?.let { " *(${escapeInlineMarkdown(it)})*" } ?: ""
                sb.append("- ").append(from).append(" → ").append(to).append(label).append("\n")
            }
        }

        return sb.toString().trimEnd() + "\n"
    }

    /**
     * Escapes characters that could accidentally break Markdown headings, emphasis,
     * brackets, or inline code spans while leaving Unicode scripts (Bengali/Hindi/emoji) intact.
     */
    fun escapeInlineMarkdown(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\\', '`', '*', '_', '[', ']' -> out.append('\\').append(ch)
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
