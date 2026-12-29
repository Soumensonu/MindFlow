package com.example.domain.export

import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeProgressCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Spreadsheet-friendly RFC 4180 CSV exporter with UTF-8 BOM (`\uFEFF`) so Bengali, Hindi,
 * and other non-Latin scripts open cleanly in Microsoft Excel and Google Sheets.
 */
object MindMapCsvExporter {

    const val UTF8_BOM = "\uFEFF"

    private val HEADER = listOf(
        "ID",
        "Parent ID",
        "Depth",
        "Hierarchy Path",
        "Title",
        "Note",
        "Priority",
        "Progress (%)",
        "Due Date",
        "Folder",
        "Created At",
        "Updated At",
    )

    fun export(
        map: MindMapEntity,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity> = emptyList(),
        folderName: String = "",
        progressByNodeId: Map<Long, NodeProgress>? = null,
    ): String {
        val sb = StringBuilder(2048)
        sb.append(UTF8_BOM)
        sb.append(HEADER.joinToString(",") { escapeField(it) }).append("\r\n")

        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistByNodeId = checklistItems.groupBy { it.nodeId }
        val progressMap = progressByNodeId ?: NodeProgressCalculator.compute(nodes, checklistByNodeId)

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val createdStr = if (map.createdAt > 0L) dateTimeFmt.format(Date(map.createdAt)) else ""
        val updatedStr = if (map.updatedAt > 0L) dateTimeFmt.format(Date(map.updatedAt)) else ""
        val visited = mutableSetOf<Long>()

        fun writeRow(node: NodeEntity, depth: Int, pathSegments: List<String>) {
            if (!visited.add(node.id)) return
            val fullPath = pathSegments + node.text.replace("\n", " ").trim()
            val progressPct = progressMap[node.id]?.takeIf { it.hasAnyProgress }?.percent?.toString().orEmpty()
            val dueDateStr = node.dueDateMs?.takeIf { it > 0L }?.let { dateFmt.format(Date(it)) }.orEmpty()

            val row = listOf(
                node.id.toString(),
                node.parentId?.toString().orEmpty(),
                depth.toString(),
                fullPath.joinToString(" > "),
                node.text,
                node.note,
                node.priorityEnum.storageKey,
                progressPct,
                dueDateStr,
                folderName,
                createdStr,
                updatedStr,
            )
            sb.append(row.joinToString(",") { escapeField(it) }).append("\r\n")

            childrenByParent[node.id].orEmpty().forEach { child ->
                writeRow(child, depth + 1, fullPath)
            }
        }

        val mainRoot = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        if (mainRoot != null) {
            writeRow(mainRoot, depth = 0, pathSegments = emptyList())
        }

        // Emit floating roots and any remaining disconnected nodes deterministically
        nodes
            .filter { it.id !in visited && (it.parentId == null || it.parentId !in nodeById) }
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .forEach { root ->
                writeRow(root, depth = 0, pathSegments = emptyList())
            }
        nodes
            .filter { it.id !in visited }
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .forEach { orphan ->
                writeRow(orphan, depth = 0, pathSegments = emptyList())
            }

        return sb.toString()
    }

    /** RFC 4180 field escaping: quotes fields containing commas, double quotes, CR, or LF. */
    fun escapeField(raw: String): String {
        val needsQuotes = raw.any { it == ',' || it == '"' || it == '\r' || it == '\n' }
        if (!needsQuotes) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }
}
