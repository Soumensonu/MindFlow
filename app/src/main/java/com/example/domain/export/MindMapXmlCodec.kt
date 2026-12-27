package com.example.domain.export

import android.util.Xml
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeShape
import com.example.domain.ai.JsonValidationResult
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.ai.ParsedMindNode
import com.example.domain.layout.MapLayoutType
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Safe offline OPML 2.0 (.opml) and FreeMind (.mm) XML codec.
 *
 * Uses Android's streaming [XmlPullParser] (does not resolve external entities or DTDs),
 * enforces depth/node limits, escapes/unescapes XML entities properly, and converts
 * imported trees directly into [ParsedMindMapDocument] for existing validation and Undo/Redo.
 */
object MindMapXmlCodec {

    private const val MAX_DEPTH = 20
    private const val MAX_NODES = 1500
    private const val FORMAT_OPML = "OPML 2.0"
    private const val FORMAT_FREEMIND = "FreeMind (.mm)"

    private val FREEMIND_BRANCH_COLORS = listOf(
        "#6366F1", "#2DD4BF", "#F59E0B", "#EC4899", "#38BDF8", "#A78BFA", "#34D399", "#FB7185",
    )

    // -------------------------------------------------------------------------
    // Export
    // -------------------------------------------------------------------------

    fun exportOpml(
        map: MindMapEntity,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
    ): String {
        val sb = StringBuilder()
        val rfcDate = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        val created = rfcDate.format(Date(map.createdAt.takeIf { it > 0 } ?: System.currentTimeMillis()))
        val modified = rfcDate.format(Date(map.updatedAt.takeIf { it > 0 } ?: System.currentTimeMillis()))

        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<opml version=\"2.0\">\n")
        sb.append("  <head>\n")
        sb.append("    <title>").append(escapeXml(map.title)).append("</title>\n")
        sb.append("    <dateCreated>").append(escapeXml(created)).append("</dateCreated>\n")
        sb.append("    <dateModified>").append(escapeXml(modified)).append("</dateModified>\n")
        sb.append("  </head>\n")
        sb.append("  <body>\n")

        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistsByNode = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }
        val visited = mutableSetOf<Long>()

        fun writeOutline(node: NodeEntity, depth: Int) {
            if (!visited.add(node.id)) return
            val indent = "  ".repeat(depth)
            val titleWithEmoji = buildNodeTitle(node)
            val combinedNote = buildCombinedNote(node, checklistsByNode[node.id].orEmpty())
            val url = node.url.trim()
            val kids = childrenByParent[node.id].orEmpty().filter { it.id !in visited }

            sb.append(indent).append("<outline text=\"").append(escapeXmlAttr(titleWithEmoji)).append("\"")
            if (combinedNote.isNotEmpty()) {
                sb.append(" _note=\"").append(escapeXmlAttr(combinedNote)).append("\"")
            }
            if (url.isNotEmpty()) {
                sb.append(" url=\"").append(escapeXmlAttr(url)).append("\"")
            }
            if (kids.isEmpty()) {
                sb.append(" />\n")
            } else {
                sb.append(">\n")
                kids.forEach { writeOutline(it, depth + 1) }
                sb.append(indent).append("</outline>\n")
            }
        }

        val mainRoot = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        if (mainRoot != null) {
            writeOutline(mainRoot, depth = 2)
        }
        val floatingRoots = nodes.filter {
            it.isFloating && (it.parentId == null || it.parentId !in nodeById) && it.id != mainRoot?.id
        }
        floatingRoots.forEach { writeOutline(it, depth = 2) }

        sb.append("  </body>\n")
        sb.append("</opml>\n")
        return sb.toString()
    }

    fun exportFreeMind(
        map: MindMapEntity,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
    ): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<map version=\"1.0.1\">\n")

        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistsByNode = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }
        val visited = mutableSetOf<Long>()

        fun writeNode(node: NodeEntity, depth: Int, sideHint: String? = null) {
            if (!visited.add(node.id)) return
            val indent = "  ".repeat(depth)
            val titleWithEmoji = buildNodeTitle(node)
            val combinedNote = buildCombinedNote(node, checklistsByNode[node.id].orEmpty())
            val url = node.url.trim()
            val kids = childrenByParent[node.id].orEmpty().filter { it.id !in visited }

            sb.append(indent).append("<node")
            sb.append(" ID=\"ID_").append(node.id).append("\"")
            sb.append(" TEXT=\"").append(escapeXmlAttr(titleWithEmoji)).append("\"")
            if (node.createdAtHintIgnored()) {
                // kept minimal & clean
            }
            if (!sideHint.isNullOrEmpty()) {
                sb.append(" POSITION=\"").append(sideHint).append("\"")
            }
            if (node.isCollapsed && kids.isNotEmpty()) {
                sb.append(" FOLDED=\"true\"")
            }
            if (url.isNotEmpty()) {
                sb.append(" LINK=\"").append(escapeXmlAttr(url)).append("\"")
            }
            val color = node.colorHex.trim()
            if (color.matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                sb.append(" COLOR=\"").append(color).append("\"")
            }

            if (combinedNote.isEmpty() && kids.isEmpty()) {
                sb.append("/>\n")
            } else {
                sb.append(">\n")
                if (combinedNote.isNotEmpty()) {
                    val noteIndent = "  ".repeat(depth + 1)
                    sb.append(noteIndent).append("<richcontent TYPE=\"NOTE\">\n")
                    sb.append(noteIndent).append("  <html><head/><body>\n")
                    combinedNote.lines().forEach { line ->
                        sb.append(noteIndent).append("    <p>").append(escapeXml(line)).append("</p>\n")
                    }
                    sb.append(noteIndent).append("  </body></html>\n")
                    sb.append(noteIndent).append("</richcontent>\n")
                }
                kids.forEachIndexed { idx, child ->
                    val childSide = if (depth == 1) {
                        if (idx % 2 == 0) "right" else "left"
                    } else null
                    writeNode(child, depth + 1, childSide)
                }
                sb.append(indent).append("</node>\n")
            }
        }

        val mainRoot = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        if (mainRoot != null) {
            writeNode(mainRoot, depth = 1)
        } else {
            sb.append("  <node ID=\"ID_0\" TEXT=\"").append(escapeXmlAttr(map.title)).append("\"/>\n")
        }

        sb.append("</map>\n")
        return sb.toString()
    }

    // Helper extension kept internal to avoid unused parameter clutter
    private fun NodeEntity.createdAtHintIgnored(): Boolean = false

    // -------------------------------------------------------------------------
    // Import
    // -------------------------------------------------------------------------

    fun looksLikeXml(raw: String): Boolean {
        val trimmed = raw.trimStart('\uFEFF').trimStart()
        return trimmed.startsWith("<?xml", ignoreCase = true) ||
            trimmed.startsWith("<opml", ignoreCase = true) ||
            trimmed.startsWith("<map", ignoreCase = true) ||
            trimmed.startsWith("<outline", ignoreCase = true)
    }

    fun parseAuto(raw: String, fallbackTitle: String = "Imported Mind Map"): JsonValidationResult {
        val cleaned = stripBomAndInvalidXmlChars(raw).trim()
        if (cleaned.isEmpty()) return JsonValidationResult.Empty

        val head = cleaned.take(600).lowercase(Locale.ROOT)
        return when {
            head.contains("<opml") || head.contains("<outline") -> parseOpml(cleaned, fallbackTitle)
            head.contains("<map") || head.contains("<node") -> parseFreeMind(cleaned, fallbackTitle)
            else -> JsonValidationResult.Invalid(
                title = "Unrecognized XML format",
                message = "Expected an OPML 2.0 (<opml>) or FreeMind (<map>) file.",
                detail = "Supported extensions: .opml, .mm, .xml, or MindFlow .json",
            )
        }
    }

    fun parseOpml(raw: String, fallbackTitle: String = "Imported OPML Map"): JsonValidationResult {
        val cleaned = stripBomAndInvalidXmlChars(raw).trim()
        if (cleaned.isEmpty()) return JsonValidationResult.Empty

        return try {
            val parser = createSafePullParser(cleaned)
            var headTitle: String? = null
            var inTitle = false
            var inBody = false
            var nodeCount = 0
            var maxDepth = 0
            var sawOpmlTag = false

            val stack = ArrayDeque<MutableNode>()
            val topLevelOutlines = mutableListOf<MutableNode>()

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name.orEmpty().lowercase(Locale.ROOT)) {
                            "opml" -> sawOpmlTag = true
                            "title" -> if (!inBody) inTitle = true
                            "body" -> inBody = true
                            "outline" -> {
                                nodeCount++
                                if (nodeCount > MAX_NODES) {
                                    return JsonValidationResult.Invalid(
                                        title = "OPML file too large",
                                        message = "Maximum supported node limit is $MAX_NODES nodes.",
                                    )
                                }
                                val depth = stack.size + 1
                                if (depth > MAX_DEPTH) {
                                    return JsonValidationResult.Invalid(
                                        title = "OPML nesting too deep",
                                        message = "Maximum supported branch depth is $MAX_DEPTH levels.",
                                    )
                                }
                                if (depth > maxDepth) maxDepth = depth

                                val text = (attrIgnoreCase(parser, "text")
                                    ?: attrIgnoreCase(parser, "title")
                                    ?: "Untitled").trim().ifEmpty { "Untitled" }.take(140)
                                val note = (attrIgnoreCase(parser, "_note")
                                    ?: attrIgnoreCase(parser, "note")
                                    ?: "").trim().take(4000)
                                val url = (attrIgnoreCase(parser, "url")
                                    ?: attrIgnoreCase(parser, "htmlUrl")
                                    ?: attrIgnoreCase(parser, "xmlUrl")
                                    ?: "").trim().take(500)
                                val color = attrIgnoreCase(parser, "color")?.takeIf {
                                    it.matches(Regex("^#[0-9A-Fa-f]{6}$"))
                                }

                                val node = MutableNode(
                                    text = text,
                                    note = note,
                                    url = url,
                                    colorHex = color,
                                )
                                if (stack.isEmpty()) {
                                    topLevelOutlines.add(node)
                                } else {
                                    stack.last().children.add(node)
                                }
                                stack.addLast(node)
                            }
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (inTitle && headTitle.isNullOrBlank()) {
                            headTitle = parser.text?.trim()?.takeIf { it.isNotEmpty() }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        when (parser.name.orEmpty().lowercase(Locale.ROOT)) {
                            "title" -> inTitle = false
                            "body" -> inBody = false
                            "outline" -> if (stack.isNotEmpty()) stack.removeLast()
                        }
                    }
                }
                event = parser.next()
            }

            if (!sawOpmlTag && topLevelOutlines.isEmpty()) {
                return JsonValidationResult.Invalid(
                    title = "Invalid OPML file",
                    message = "No <opml> header or <outline> nodes were found.",
                )
            }
            if (topLevelOutlines.isEmpty()) {
                return JsonValidationResult.Invalid(
                    title = "Empty OPML file",
                    message = "The OPML <body> does not contain any <outline> items.",
                )
            }

            val rootMutable = if (topLevelOutlines.size == 1) {
                topLevelOutlines.first()
            } else {
                nodeCount++
                maxDepth++
                MutableNode(
                    text = (headTitle ?: fallbackTitle).take(120),
                    children = topLevelOutlines.toMutableList(),
                )
            }

            val rootParsed = rootMutable.toParsed(depth = 0, branchIdx = 0)
            val title = (headTitle ?: rootParsed.text).trim().ifEmpty { fallbackTitle }.take(80)

            JsonValidationResult.Valid(
                ParsedMindMapDocument(
                    title = title,
                    layout = MapLayoutType.TREE_RIGHT,
                    root = rootParsed,
                    nodeCount = nodeCount,
                    checklistCount = 0,
                    linkCount = 0,
                    maxDepth = maxDepth,
                    wasSanitized = false,
                    sourceFormat = FORMAT_OPML,
                )
            )
        } catch (ex: XmlPullParserException) {
            JsonValidationResult.Invalid(
                title = "Malformed OPML XML",
                message = ex.message?.lineSequence()?.firstOrNull() ?: "Could not parse OPML XML syntax.",
                detail = if (ex.lineNumber > 0) "Near line ${ex.lineNumber}, column ${ex.columnNumber}" else null,
            )
        } catch (ex: Exception) {
            JsonValidationResult.Invalid(
                title = "Failed to read OPML",
                message = ex.message ?: "Unexpected error while parsing OPML file.",
            )
        }
    }

    fun parseFreeMind(raw: String, fallbackTitle: String = "Imported FreeMind Map"): JsonValidationResult {
        val cleaned = stripBomAndInvalidXmlChars(raw).trim()
        if (cleaned.isEmpty()) return JsonValidationResult.Empty

        return try {
            val parser = createSafePullParser(cleaned)
            var nodeCount = 0
            var maxDepth = 0
            var sawMapTag = false

            val stack = ArrayDeque<MutableNode>()
            val topLevelNodes = mutableListOf<MutableNode>()

            var inRichContent = false
            var richContentType = ""
            val richTextBuf = StringBuilder()

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                        when {
                            tag == "map" -> sawMapTag = true
                            tag == "node" && !inRichContent -> {
                                nodeCount++
                                if (nodeCount > MAX_NODES) {
                                    return JsonValidationResult.Invalid(
                                        title = "FreeMind file too large",
                                        message = "Maximum supported node limit is $MAX_NODES nodes.",
                                    )
                                }
                                val depth = stack.size + 1
                                if (depth > MAX_DEPTH) {
                                    return JsonValidationResult.Invalid(
                                        title = "FreeMind nesting too deep",
                                        message = "Maximum supported branch depth is $MAX_DEPTH levels.",
                                    )
                                }
                                if (depth > maxDepth) maxDepth = depth

                                val text = (attrIgnoreCase(parser, "TEXT") ?: "").trim().take(140)
                                val url = (attrIgnoreCase(parser, "LINK") ?: "").trim().take(500)
                                val folded = attrIgnoreCase(parser, "FOLDED").equals("true", ignoreCase = true)
                                val color = attrIgnoreCase(parser, "COLOR")?.takeIf {
                                    it.matches(Regex("^#[0-9A-Fa-f]{6}$"))
                                }

                                val node = MutableNode(
                                    text = text,
                                    url = url,
                                    colorHex = color,
                                    isCollapsed = folded,
                                )
                                if (stack.isEmpty()) {
                                    topLevelNodes.add(node)
                                } else {
                                    stack.last().children.add(node)
                                }
                                stack.addLast(node)
                            }
                            tag == "richcontent" && stack.isNotEmpty() -> {
                                inRichContent = true
                                richContentType = attrIgnoreCase(parser, "TYPE").orEmpty().uppercase(Locale.ROOT)
                                richTextBuf.setLength(0)
                            }
                            inRichContent && (tag == "br" || tag == "li") -> {
                                if (richTextBuf.isNotEmpty() && !richTextBuf.endsWith("\n")) {
                                    richTextBuf.append('\n')
                                }
                            }
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (inRichContent) {
                            val chunk = parser.text.orEmpty()
                            if (chunk.isNotEmpty()) {
                                richTextBuf.append(chunk)
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.orEmpty().lowercase(Locale.ROOT)
                        when {
                            tag == "richcontent" && inRichContent -> {
                                val normalized = richTextBuf.toString()
                                    .lines()
                                    .map { it.trim().replace(Regex("\\s+"), " ") }
                                    .filter { it.isNotEmpty() }
                                    .joinToString("\n")
                                val target = stack.lastOrNull()
                                if (target != null && normalized.isNotEmpty()) {
                                    when (richContentType) {
                                        "NOTE" -> {
                                            target.note = if (target.note.isBlank()) {
                                                normalized
                                            } else {
                                                "${target.note}\n$normalized"
                                            }.take(4000)
                                        }
                                        "NODE" -> {
                                            if (target.text.isBlank()) {
                                                target.text = normalized.lines().firstOrNull().orEmpty().take(140)
                                            }
                                        }
                                    }
                                }
                                inRichContent = false
                                richContentType = ""
                                richTextBuf.setLength(0)
                            }
                            inRichContent && (tag == "p" || tag == "div" || tag == "li" || tag == "tr" ||
                                tag == "h1" || tag == "h2" || tag == "h3") -> {
                                if (richTextBuf.isNotEmpty() && !richTextBuf.endsWith("\n")) {
                                    richTextBuf.append('\n')
                                }
                            }
                            tag == "node" && !inRichContent -> {
                                if (stack.isNotEmpty()) stack.removeLast()
                            }
                        }
                    }
                }
                event = parser.next()
            }

            if (!sawMapTag && topLevelNodes.isEmpty()) {
                return JsonValidationResult.Invalid(
                    title = "Invalid FreeMind file",
                    message = "No <map> root or <node> elements were found.",
                )
            }
            if (topLevelNodes.isEmpty()) {
                return JsonValidationResult.Invalid(
                    title = "Empty FreeMind map",
                    message = "The FreeMind <map> does not contain any <node> elements.",
                )
            }

            val rootMutable = if (topLevelNodes.size == 1) {
                topLevelNodes.first()
            } else {
                nodeCount++
                maxDepth++
                MutableNode(
                    text = fallbackTitle.take(120),
                    children = topLevelNodes.toMutableList(),
                )
            }

            val rootParsed = rootMutable.toParsed(depth = 0, branchIdx = 0)
            val title = rootParsed.text.trim().ifEmpty { fallbackTitle }.take(80)

            JsonValidationResult.Valid(
                ParsedMindMapDocument(
                    title = title,
                    layout = MapLayoutType.RADIAL,
                    root = rootParsed,
                    nodeCount = nodeCount,
                    checklistCount = 0,
                    linkCount = 0,
                    maxDepth = maxDepth,
                    wasSanitized = false,
                    sourceFormat = FORMAT_FREEMIND,
                )
            )
        } catch (ex: XmlPullParserException) {
            JsonValidationResult.Invalid(
                title = "Malformed FreeMind XML",
                message = ex.message?.lineSequence()?.firstOrNull() ?: "Could not parse .mm XML syntax.",
                detail = if (ex.lineNumber > 0) "Near line ${ex.lineNumber}, column ${ex.columnNumber}" else null,
            )
        } catch (ex: Exception) {
            JsonValidationResult.Invalid(
                title = "Failed to read FreeMind file",
                message = ex.message ?: "Unexpected error while parsing .mm file.",
            )
        }
    }

    // -------------------------------------------------------------------------
    // Internals & XML escaping
    // -------------------------------------------------------------------------

    private data class MutableNode(
        var text: String = "",
        var note: String = "",
        var url: String = "",
        var colorHex: String? = null,
        var isCollapsed: Boolean = false,
        val children: MutableList<MutableNode> = mutableListOf(),
    ) {
        fun toParsed(depth: Int, branchIdx: Int): ParsedMindNode {
            val resolvedColor = colorHex ?: if (depth == 1) {
                FREEMIND_BRANCH_COLORS[branchIdx % FREEMIND_BRANCH_COLORS.size]
            } else {
                null
            }
            return ParsedMindNode(
                text = text.trim().ifEmpty { "Untitled" },
                note = note.trim(),
                url = url.trim(),
                colorHex = resolvedColor,
                shape = if (depth == 0) NodeShape.ROUNDED else NodeShape.ROUNDED,
                isCollapsed = isCollapsed && depth > 0,
                children = children.mapIndexed { idx, child ->
                    child.toParsed(depth = depth + 1, branchIdx = if (depth == 0) idx else branchIdx)
                },
            )
        }
    }

    private fun createSafePullParser(xml: String): XmlPullParser {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        return parser
    }

    private fun attrIgnoreCase(parser: XmlPullParser, name: String): String? {
        for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i).equals(name, ignoreCase = true)) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }

    private fun buildNodeTitle(node: NodeEntity): String {
        val emoji = node.iconEmoji.trim()
        return if (emoji.isNotEmpty()) "$emoji ${node.text}" else node.text
    }

    private fun buildCombinedNote(node: NodeEntity, items: List<NodeChecklistItemEntity>): String {
        val parts = mutableListOf<String>()
        if (node.note.isNotBlank()) parts.add(node.note.trim())
        if (items.isNotEmpty()) {
            val lines = items.joinToString("\n") { item ->
                val mark = if (item.isDone) "[x]" else "[ ]"
                "$mark ${item.text}"
            }
            parts.add(lines)
        }
        return parts.joinToString("\n\n")
    }

    private fun stripBomAndInvalidXmlChars(raw: String): String {
        val noBom = raw.removePrefix("\uFEFF")
        val sb = StringBuilder(noBom.length)
        for (ch in noBom) {
            val valid = ch == '\t' || ch == '\n' || ch == '\r' ||
                (ch.code in 0x20..0xD7FF) || (ch.code in 0xE000..0xFFFD)
            if (valid) sb.append(ch)
        }
        return sb.toString()
    }

    fun escapeXml(input: String): String = buildString(input.length + 16) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                else -> append(ch)
            }
        }
    }

    fun escapeXmlAttr(input: String): String = buildString(input.length + 16) {
        for (ch in input) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\n' -> append("&#10;")
                '\r' -> Unit
                '\t' -> append("&#9;")
                else -> append(ch)
            }
        }
    }
}
