package com.example.domain.export

import android.util.Xml
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.ai.ParsedMindNode
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodePalette
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.StringReader
import java.util.zip.ZipInputStream

data class XMindSheet(
    val title: String,
    val document: ParsedMindMapDocument,
)

enum class XMindErrorReason {
    FILE_TOO_LARGE,
    EMPTY_ARCHIVE,
    UNSAFE_ENTRY,
    NO_CONTENT_FILE,
    MALFORMED_CONTENT,
    READ_FAILED,
}

sealed interface XMindParseResult {
    data class Success(val sheets: List<XMindSheet>) : XMindParseResult
    data class Error(val reason: XMindErrorReason, val detail: String = "") : XMindParseResult
}

/**
 * Offline XMind (`.xmind`) archive importer supporting:
 * - Modern XMind (Zen / 2020+): `content.json`
 * - Legacy XMind 8 fallback: `content.xml` via streaming [XmlPullParser]
 *
 * Enforces strict archive/entry size caps and path-traversal guards with zero heavy libraries.
 */
object XMindImporter {

    const val MAX_ARCHIVE_BYTES: Long = 16L * 1024 * 1024
    const val MAX_ENTRY_BYTES: Int = 12 * 1024 * 1024
    private const val MAX_DEPTH = 20
    private const val MAX_NODES = 1500
    private const val FORMAT_XMIND_JSON = "XMind (JSON)"
    private const val FORMAT_XMIND_XML = "XMind 8 (XML)"

    fun parseStream(inputStream: InputStream, knownSizeBytes: Long? = null): XMindParseResult {
        if (knownSizeBytes != null && knownSizeBytes > MAX_ARCHIVE_BYTES) {
            return XMindParseResult.Error(XMindErrorReason.FILE_TOO_LARGE)
        }

        var contentJson: String? = null
        var contentXml: String? = null
        var entryCount = 0

        return try {
            ZipInputStream(inputStream).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    entryCount++
                    val rawName = entry.name.orEmpty()
                    if (isUnsafeZipEntryName(rawName)) {
                        return XMindParseResult.Error(XMindErrorReason.UNSAFE_ENTRY, rawName)
                    }
                    val normalized = rawName.trimStart('/').lowercase()
                    if (!entry.isDirectory) {
                        when (normalized) {
                            "content.json" -> {
                                val bytes = readEntryBounded(zip, MAX_ENTRY_BYTES)
                                    ?: return XMindParseResult.Error(XMindErrorReason.FILE_TOO_LARGE, rawName)
                                contentJson = bytes.toString(Charsets.UTF_8)
                            }
                            "content.xml" -> {
                                if (contentJson == null) {
                                    val bytes = readEntryBounded(zip, MAX_ENTRY_BYTES)
                                        ?: return XMindParseResult.Error(XMindErrorReason.FILE_TOO_LARGE, rawName)
                                    contentXml = bytes.toString(Charsets.UTF_8)
                                }
                            }
                        }
                    }
                    zip.closeEntry()
                    if (contentJson != null) break
                    entry = zip.nextEntry
                }
            }

            when {
                entryCount == 0 -> XMindParseResult.Error(XMindErrorReason.EMPTY_ARCHIVE)
                contentJson != null -> parseContentJson(contentJson!!)
                contentXml != null -> parseContentXml(contentXml!!)
                else -> XMindParseResult.Error(XMindErrorReason.NO_CONTENT_FILE)
            }
        } catch (e: Exception) {
            XMindParseResult.Error(XMindErrorReason.READ_FAILED, e.message.orEmpty())
        }
    }

    /** Rejects Zip Slip path traversal entries (`..`, leading `/`, backslashes, drive prefixes). */
    fun isUnsafeZipEntryName(rawName: String): Boolean {
        if (rawName.contains("..") || rawName.contains('\\')) return true
        val cleaned = rawName.trim()
        if (cleaned.startsWith("/")) return true
        if (cleaned.length >= 2 && cleaned[1] == ':') return true
        return false
    }

    private fun readEntryBounded(zip: ZipInputStream, maxBytes: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zip.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    // -------------------------------------------------------------------------
    // Modern XMind (Zen / 2020+): content.json
    // -------------------------------------------------------------------------

    fun parseContentJson(rawJson: String): XMindParseResult {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return XMindParseResult.Error(XMindErrorReason.MALFORMED_CONTENT, "Empty content.json")

        return try {
            val sheetArray = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONArray().put(JSONObject(trimmed))
            }
            val sheets = mutableListOf<XMindSheet>()

            for (i in 0 until sheetArray.length()) {
                val sheetObj = sheetArray.optJSONObject(i) ?: continue
                val rootObj = sheetObj.optJSONObject("rootTopic") ?: continue
                val counter = NodeCounter()

                val rootNode = parseJsonTopic(rootObj, depth = 0, counter = counter, isRoot = true)
                    ?: continue

                val detachedList = mutableListOf<ParsedMindNode>()
                val detachedArr = rootObj.optJSONObject("children")?.optJSONArray("detached")
                if (detachedArr != null) {
                    for (d in 0 until detachedArr.length()) {
                        if (counter.count >= MAX_NODES) break
                        val detObj = detachedArr.optJSONObject(d) ?: continue
                        parseJsonTopic(detObj, depth = 0, counter = counter, isRoot = false)
                            ?.let { detachedList.add(it) }
                    }
                }

                val sheetTitle = sheetObj.optString("title").trim()
                    .ifEmpty { rootNode.text }
                    .ifEmpty { "XMind Map ${i + 1}" }

                val doc = ParsedMindMapDocument(
                    title = rootNode.text.ifBlank { sheetTitle },
                    layout = MapLayoutType.RADIAL,
                    root = rootNode,
                    floatingRoots = detachedList,
                    links = emptyList(),
                    nodeCount = counter.count,
                    checklistCount = 0,
                    linkCount = 0,
                    maxDepth = counter.maxDepth,
                    wasSanitized = counter.truncated,
                    sourceFormat = FORMAT_XMIND_JSON,
                )
                sheets.add(XMindSheet(title = sheetTitle, document = doc))
            }

            if (sheets.isEmpty()) {
                XMindParseResult.Error(XMindErrorReason.MALFORMED_CONTENT, "No valid rootTopic found")
            } else {
                XMindParseResult.Success(sheets)
            }
        } catch (e: Exception) {
            XMindParseResult.Error(XMindErrorReason.MALFORMED_CONTENT, e.message.orEmpty())
        }
    }

    private fun parseJsonTopic(
        obj: JSONObject,
        depth: Int,
        counter: NodeCounter,
        isRoot: Boolean,
    ): ParsedMindNode? {
        if (counter.count >= MAX_NODES || depth > MAX_DEPTH) {
            counter.truncated = true
            return null
        }
        val title = obj.optString("title").trim().ifEmpty {
            if (isRoot) "Imported Map" else return null
        }
        counter.count++
        if (depth > counter.maxDepth) counter.maxDepth = depth

        val note = obj.optJSONObject("notes")
            ?.optJSONObject("plain")
            ?.optString("content")
            ?.trim()
            .orEmpty()

        val labels = mutableListOf<String>()
        val labelsArr = obj.optJSONArray("labels")
        if (labelsArr != null) {
            for (l in 0 until labelsArr.length()) {
                val lbl = labelsArr.optString(l).trim()
                if (lbl.isNotEmpty()) labels.add(lbl)
            }
        }

        val (priorityKey, progressPct, isDone) = parseJsonMarkers(obj.optJSONArray("markers"))

        val url = obj.optString("href").trim()
        val colorHex = if (isRoot) NodePalette.ROOT_DEFAULT_HEX else null
        val shape = if (isRoot) NodeShape.PILL else NodeShape.ROUNDED

        val children = mutableListOf<ParsedMindNode>()
        val attachedArr = obj.optJSONObject("children")?.optJSONArray("attached")
        if (attachedArr != null) {
            for (c in 0 until attachedArr.length()) {
                if (counter.count >= MAX_NODES) {
                    counter.truncated = true
                    break
                }
                val childObj = attachedArr.optJSONObject(c) ?: continue
                parseJsonTopic(childObj, depth + 1, counter, isRoot = false)?.let { children.add(it) }
            }
        }

        return ParsedMindNode(
            tempId = obj.optString("id").takeIf { it.isNotBlank() },
            text = title,
            note = note,
            colorHex = colorHex,
            shape = shape,
            url = url,
            tags = labels.distinct(),
            children = children,
            priority = priorityKey,
            manualProgress = progressPct,
            isTaskDone = isDone,
        )
    }

    private fun parseJsonMarkers(arr: JSONArray?): Triple<String, Int?, Boolean> {
        if (arr == null || arr.length() == 0) return Triple(NodePriority.NONE.storageKey, null, false)
        var priority = NodePriority.NONE.storageKey
        var progress: Int? = null
        var isDone = false

        for (i in 0 until arr.length()) {
            val id = arr.optJSONObject(i)?.optString("markerId")?.trim()?.lowercase().orEmpty()
            when {
                id == "priority-1" -> priority = NodePriority.URGENT.storageKey
                id == "priority-2" -> priority = NodePriority.HIGH.storageKey
                id == "priority-3" -> priority = NodePriority.MEDIUM.storageKey
                id == "priority-4" || id == "priority-5" -> priority = NodePriority.LOW.storageKey
                id == "task-done" -> {
                    isDone = true
                    progress = 100
                }
                id == "task-start" -> if (progress == null) progress = 0
                id == "task-oct" -> if (progress == null) progress = 12
                id == "task-quarter" -> if (progress == null) progress = 25
                id == "task-3oct" -> if (progress == null) progress = 37
                id == "task-half" -> if (progress == null) progress = 50
                id == "task-5oct" -> if (progress == null) progress = 62
                id == "task-3quar" -> if (progress == null) progress = 75
                id == "task-7oct" -> if (progress == null) progress = 87
            }
        }
        return Triple(priority, progress, isDone)
    }

    // -------------------------------------------------------------------------
    // Legacy XMind 8 fallback: content.xml via streaming XmlPullParser
    // -------------------------------------------------------------------------

    fun parseContentXml(rawXml: String): XMindParseResult {
        val trimmed = rawXml.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return XMindParseResult.Error(XMindErrorReason.MALFORMED_CONTENT, "Empty content.xml")

        return try {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(trimmed))

            val sheets = mutableListOf<XMindSheet>()
            var event = parser.eventType

            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.name.equals("sheet", ignoreCase = true)) {
                    val sheet = parseXmlSheet(parser, sheets.size + 1)
                    if (sheet != null) sheets.add(sheet)
                }
                event = parser.next()
            }

            if (sheets.isEmpty()) {
                XMindParseResult.Error(XMindErrorReason.MALFORMED_CONTENT, "No valid <sheet> found")
            } else {
                XMindParseResult.Success(sheets)
            }
        } catch (e: Exception) {
            XMindParseResult.Error(XMindErrorReason.MALFORMED_CONTENT, e.message.orEmpty())
        }
    }

    private fun parseXmlSheet(parser: XmlPullParser, sheetIndex: Int): XMindSheet? {
        var sheetTitle = ""
        var rootNode: ParsedMindNode? = null
        val counter = NodeCounter()

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.equals("title", ignoreCase = true) -> {
                        sheetTitle = readTagText(parser)
                    }
                    parser.name.equals("topic", ignoreCase = true) && rootNode == null -> {
                        rootNode = parseXmlTopic(parser, depth = 0, counter = counter, isRoot = true)
                    }
                    else -> skipElement(parser)
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("sheet", ignoreCase = true)) break
                }
            }
            event = parser.next()
        }

        val finalRoot = rootNode ?: return null
        val finalTitle = sheetTitle.trim().ifEmpty { finalRoot.text }.ifEmpty { "XMind Map $sheetIndex" }
        val doc = ParsedMindMapDocument(
            title = finalRoot.text.ifBlank { finalTitle },
            layout = MapLayoutType.RADIAL,
            root = finalRoot,
            floatingRoots = emptyList(),
            links = emptyList(),
            nodeCount = counter.count,
            checklistCount = 0,
            linkCount = 0,
            maxDepth = counter.maxDepth,
            wasSanitized = counter.truncated,
            sourceFormat = FORMAT_XMIND_XML,
        )
        return XMindSheet(title = finalTitle, document = doc)
    }

    private fun parseXmlTopic(
        parser: XmlPullParser,
        depth: Int,
        counter: NodeCounter,
        isRoot: Boolean,
    ): ParsedMindNode? {
        if (counter.count >= MAX_NODES || depth > MAX_DEPTH) {
            counter.truncated = true
            skipElement(parser)
            return null
        }
        val topicId = parser.getAttributeValue(null, "id")
        val href = parser.getAttributeValue(null, "xlink:href").orEmpty().trim()
        var title = ""
        var note = ""
        val labels = mutableListOf<String>()
        val children = mutableListOf<ParsedMindNode>()

        counter.count++
        if (depth > counter.maxDepth) counter.maxDepth = depth

        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.equals("title", ignoreCase = true) -> {
                        title = readTagText(parser)
                    }
                    parser.name.equals("notes", ignoreCase = true) -> {
                        note = readNotesPlainText(parser)
                    }
                    parser.name.equals("labels", ignoreCase = true) -> {
                        labels.addAll(readLabelsList(parser))
                    }
                    parser.name.equals("children", ignoreCase = true) -> {
                        children.addAll(readXmlChildren(parser, depth + 1, counter))
                    }
                    else -> skipElement(parser)
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("topic", ignoreCase = true)) break
                }
            }
            event = parser.next()
        }

        val cleanTitle = title.trim().ifEmpty { if (isRoot) "Imported Map" else "Topic" }
        return ParsedMindNode(
            tempId = topicId?.takeIf { it.isNotBlank() },
            text = cleanTitle,
            note = note.trim(),
            colorHex = if (isRoot) NodePalette.ROOT_DEFAULT_HEX else null,
            shape = if (isRoot) NodeShape.PILL else NodeShape.ROUNDED,
            url = href,
            tags = labels.distinct(),
            children = children,
        )
    }

    private fun readXmlChildren(
        parser: XmlPullParser,
        childDepth: Int,
        counter: NodeCounter,
    ): List<ParsedMindNode> {
        val result = mutableListOf<ParsedMindNode>()
        var insideAttached = false
        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when {
                    parser.name.equals("topics", ignoreCase = true) -> {
                        val type = parser.getAttributeValue(null, "type").orEmpty()
                        if (type.isEmpty() || type.equals("attached", ignoreCase = true)) {
                            insideAttached = true
                        } else {
                            skipElement(parser)
                        }
                    }
                    parser.name.equals("topic", ignoreCase = true) && insideAttached -> {
                        parseXmlTopic(parser, childDepth, counter, isRoot = false)?.let { result.add(it) }
                    }
                    else -> skipElement(parser)
                }
                XmlPullParser.END_TAG -> when {
                    parser.name.equals("topics", ignoreCase = true) -> insideAttached = false
                    parser.name.equals("children", ignoreCase = true) -> break
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun readNotesPlainText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name.equals("plain", ignoreCase = true)) {
                        sb.append(readTagText(parser))
                    } else {
                        skipElement(parser)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("notes", ignoreCase = true)) break
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun readLabelsList(parser: XmlPullParser): List<String> {
        val out = mutableListOf<String>()
        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    if (parser.name.equals("label", ignoreCase = true)) {
                        val v = readTagText(parser).trim()
                        if (v.isNotEmpty()) out.add(v)
                    } else {
                        skipElement(parser)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("labels", ignoreCase = true)) break
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun readTagText(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var event = parser.next()
        while (event != XmlPullParser.END_DOCUMENT && event != XmlPullParser.END_TAG) {
            if (event == XmlPullParser.TEXT || event == XmlPullParser.CDSECT) {
                sb.append(parser.text.orEmpty())
            } else if (event == XmlPullParser.START_TAG) {
                skipElement(parser)
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun skipElement(parser: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> return
            }
        }
    }

    private class NodeCounter(
        var count: Int = 0,
        var maxDepth: Int = 0,
        var truncated: Boolean = false,
    )
}
