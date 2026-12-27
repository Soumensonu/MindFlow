package com.example.domain.export

import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.domain.content.NodeTagsCodec

/**
 * Exports a Mind Map as clean, indented Markdown preserving emojis, status tags,
 * blockquote notes, checklist items, URLs, floating nodes, and relationship cross-links.
 */
object MarkdownExporter {

    fun export(
        map: MindMapEntity,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
        links: List<NodeLinkEntity>,
    ): String {
        val sb = StringBuilder()
        sb.append("# ").append(map.title).append("\n\n")

        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistByNodeId = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }
        val visited = mutableSetOf<Long>()

        fun formatHeader(node: NodeEntity): String {
            val emojiPrefix = node.iconEmoji.trim().takeIf { it.isNotEmpty() }?.let { "$it " } ?: ""
            val tags = NodeTagsCodec.decode(node.tagsJson)
            val tagsSuffix = if (tags.isNotEmpty()) {
                " " + tags.joinToString(" ") { "`$it`" }
            } else {
                ""
            }
            return "$emojiPrefix**${node.text}**$tagsSuffix"
        }

        fun writeNode(node: NodeEntity, depth: Int) {
            if (!visited.add(node.id)) return
            val indent = "  ".repeat(depth)
            sb.append(indent).append("- ").append(formatHeader(node)).append("\n")

            val detailIndent = "  ".repeat(depth + 1)
            if (node.note.isNotBlank()) {
                node.note.lines().forEach { line ->
                    sb.append(detailIndent).append("> ").append(line).append("\n")
                }
            }
            if (node.url.isNotBlank()) {
                sb.append(detailIndent).append("Link: ").append(node.url.trim()).append("\n")
            }
            val items = checklistByNodeId[node.id].orEmpty()
            items.forEach { item ->
                val mark = if (item.isDone) "x" else " "
                sb.append(detailIndent).append("- [").append(mark).append("] ").append(item.text).append("\n")
            }

            childrenByParent[node.id].orEmpty().forEach { child ->
                writeNode(child, depth + 1)
            }
        }

        val mainRoot = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        if (mainRoot != null) {
            writeNode(mainRoot, depth = 0)
        }

        val floatingRoots = nodes.filter {
            it.isFloating && (it.parentId == null || it.parentId !in nodeById) && it.id != mainRoot?.id
        }
        if (floatingRoots.isNotEmpty()) {
            sb.append("\n## Floating Nodes\n\n")
            floatingRoots.forEach { floating ->
                writeNode(floating, depth = 0)
            }
        }

        if (links.isNotEmpty()) {
            sb.append("\n## Relationship Links\n\n")
            links.forEach { link ->
                val from = nodeById[link.fromNodeId]?.text ?: return@forEach
                val to = nodeById[link.toNodeId]?.text ?: return@forEach
                val label = link.label.trim().takeIf { it.isNotEmpty() }?.let { " *($it)*" } ?: ""
                sb.append("- ").append(from).append(" → ").append(to).append(label).append("\n")
            }
        }

        return sb.toString().trimEnd() + "\n"
    }
}
