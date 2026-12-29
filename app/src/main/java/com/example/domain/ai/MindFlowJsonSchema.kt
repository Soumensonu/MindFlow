package com.example.domain.ai

import com.example.data.local.LinkLineStyle
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.MapLayoutType
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class AiPromptMode(
    val label: String,
    val description: String,
) {
    STANDARD(
        label = "Standard Mind Map",
        description = "Balanced brainstorming hierarchy",
    ),
    PROJECT_CHECKLIST(
        label = "Project & Checklist",
        description = "Includes notes, status tags & tasks",
    ),
    APPEND_BRANCH(
        label = "Append Branch",
        description = "Sub-branch to attach to a node",
    ),
}

data class ParsedMindNode(
    val tempId: String? = null,
    val text: String,
    val emoji: String = "",
    val note: String = "",
    val colorHex: String? = null,
    val shape: NodeShape = NodeShape.ROUNDED,
    val url: String = "",
    val tags: List<String> = emptyList(),
    val checklist: List<String> = emptyList(),
    val checklistDoneFlags: List<Boolean> = emptyList(),
    val children: List<ParsedMindNode> = emptyList(),
    val isCollapsed: Boolean = false,
    val priority: String = "NONE",
    val manualProgress: Int? = null,
    val isTaskDone: Boolean = false,
)

data class ParsedMindLink(
    val fromRef: String,
    val toRef: String,
    val label: String = "",
    val lineStyle: LinkLineStyle = LinkLineStyle.DASHED,
    val colorHex: String = "#38BDF8",
)

data class ParsedMindMapDocument(
    val title: String,
    val layout: MapLayoutType,
    val root: ParsedMindNode,
    val floatingRoots: List<ParsedMindNode> = emptyList(),
    val links: List<ParsedMindLink> = emptyList(),
    val nodeCount: Int,
    val checklistCount: Int,
    val linkCount: Int,
    val maxDepth: Int,
    val wasSanitized: Boolean = false,
    val sourceFormat: String = "JSON",
)

sealed interface JsonValidationResult {
    data object Empty : JsonValidationResult
    data class Valid(val document: ParsedMindMapDocument) : JsonValidationResult
    data class Invalid(
        val title: String,
        val message: String,
        val detail: String? = null,
    ) : JsonValidationResult
}

object MindFlowPromptBuilder {

    fun buildPrompt(
        mode: AiPromptMode,
        customInstruction: String = "",
        selectedNodeText: String? = null,
    ): String {
        val base = when (mode) {
            AiPromptMode.STANDARD -> buildStandardPrompt()
            AiPromptMode.PROJECT_CHECKLIST -> buildProjectPrompt()
            AiPromptMode.APPEND_BRANCH -> buildAppendBranchPrompt(selectedNodeText)
        }
        val extra = customInstruction.trim()
        return if (extra.isEmpty()) {
            base
        } else {
            "$base\n\nAdditional user instruction:\n- $extra"
        }
    }

    private fun buildStandardPrompt(): String = """
Convert my idea/notes into a clean MindFlow mind map JSON object.

RULES:
- Output ONLY valid JSON (no commentary before or after).
- Keep node labels short and scannable (2-6 words each).
- Use 3-6 main top-level branches and clear nested children (2-3 levels deep).
- Allowed "layout" values: "TREE_RIGHT", "TREE_LEFT", "RADIAL", "ORG_CHART", "TIMELINE".
- Allowed "shape" values: "ROUNDED", "PILL", "RECTANGLE".
- Optional "links" connect related nodes across branches using their "tempId" (or exact "text").
- Allowed link "lineStyle" values: "SOLID", "DASHED", "DOTTED".

EXACT JSON SCHEMA:
{
  "title": "Topic Title",
  "layout": "TREE_RIGHT",
  "root": {
    "tempId": "root",
    "text": "Central Idea",
    "emoji": "🧠",
    "note": "Brief overview",
    "shape": "PILL",
    "children": [
      {
        "tempId": "b1",
        "text": "Main Branch 1",
        "emoji": "🎯",
        "color": "#0EA5E9",
        "children": [
          { "tempId": "b1_1", "text": "Key Subtopic" }
        ]
      }
    ]
  },
  "links": [
    {
      "from": "b1_1",
      "to": "b1",
      "label": "Supports",
      "lineStyle": "DASHED",
      "color": "#38BDF8"
    }
  ]
}

Here is my topic/notes:
[PASTE OR TYPE YOUR TOPIC HERE]
    """.trimIndent()

    private fun buildProjectPrompt(): String = """
Convert my goal/project into a detailed, actionable MindFlow mind map JSON object with notes, status tags, and checklists.

RULES:
- Output ONLY valid JSON (no commentary before or after).
- Every major node should include a concise "note" explaining what matters.
- Include practical "checklist" items on actionable nodes (plain strings OR { "text": "...", "done": false }).
- Use relevant "tags" from: "Done", "In Progress", "Pending", "Urgent", "Idea" (or short custom tags).
- Include helpful "emoji" icons and optional cross-branch "links" for dependencies.
- Allowed "layout" values: "TREE_RIGHT", "TREE_LEFT", "RADIAL", "ORG_CHART", "TIMELINE".
- Allowed "shape" values: "ROUNDED", "PILL", "RECTANGLE".

EXACT JSON SCHEMA:
{
  "title": "Project Plan",
  "layout": "TREE_RIGHT",
  "root": {
    "tempId": "root",
    "text": "Project Name",
    "emoji": "🚀",
    "note": "High-level project objective and deadline",
    "shape": "PILL",
    "tags": ["In Progress"],
    "children": [
      {
        "tempId": "phase1",
        "text": "Phase 1: Planning",
        "emoji": "📋",
        "color": "#10B981",
        "note": "Define scope, milestones, and deliverables",
        "tags": ["Urgent"],
        "checklist": [
          "Finalize requirements",
          "Set target timeline"
        ],
        "children": [
          {
            "tempId": "p1_1",
            "text": "Stakeholder Review",
            "emoji": "🤝",
            "tags": ["Pending"],
            "url": "https://example.com",
            "checklist": [
              { "text": "Prepare summary doc", "done": false }
            ]
          }
        ]
      }
    ]
  },
  "links": [
    {
      "from": "p1_1",
      "to": "phase1",
      "label": "Unblocks",
      "lineStyle": "DASHED",
      "color": "#F59E0B"
    }
  ]
}

Here is my project/idea:
[PASTE OR TYPE YOUR PROJECT HERE]
    """.trimIndent()

    private fun buildAppendBranchPrompt(selectedNodeText: String?): String {
        val targetHint = selectedNodeText?.takeIf { it.isNotBlank() }?.let { " \"$it\"" } ?: " my selected node"
        return """
Generate a focused sub-branch in MindFlow JSON format to attach directly under$targetHint.

RULES:
- Output ONLY valid JSON (no commentary before or after).
- Keep the root of this JSON as the new branch title that will attach beneath$targetHint.
- Organize 3-5 clear child ideas (with optional nested sub-items, emojis, notes, tags, and checklists).
- Allowed "shape" values: "ROUNDED", "PILL", "RECTANGLE".

EXACT JSON SCHEMA:
{
  "title": "New Branch",
  "layout": "TREE_RIGHT",
  "root": {
    "tempId": "branch_root",
    "text": "Branch Topic",
    "emoji": "✨",
    "note": "Summary of this sub-branch",
    "children": [
      {
        "tempId": "sub1",
        "text": "First Idea",
        "emoji": "💡",
        "tags": ["Idea"],
        "checklist": ["First actionable step"]
      }
    ]
  },
  "links": []
}

Here is what I want this branch to cover:
[PASTE OR TYPE YOUR BRANCH TOPIC HERE]
        """.trimIndent()
    }
}

object MindFlowJsonCodec {
    private const val MAX_TREE_DEPTH_GUARD = 40
    private val HEX_COLOR_REGEX = Regex("^#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?$")

    /**
     * Strips BOM, surrounding markdown fences, and harmless conversational prose outside the
     * outermost JSON object `{ ... }` while respecting quoted strings and escape sequences.
     */
    fun sanitizeRawInput(raw: String): Pair<String, Boolean> {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return "" to false

        var candidate = trimmed
        var sanitized = raw != trimmed

        // Strip markdown code fence wrapper if present
        val fenceRegex = Regex("```(?:json|JSON)?\\s*([\\s\\S]*?)\\s*```")
        val fenceMatch = fenceRegex.find(candidate)
        if (fenceMatch != null) {
            candidate = fenceMatch.groupValues[1].trim()
            sanitized = true
        }

        // Find outermost balanced { ... } object
        val startIdx = candidate.indexOf('{')
        if (startIdx >= 0) {
            val endIdx = findMatchingClosingBrace(candidate, startIdx)
            if (endIdx != null) {
                val extracted = candidate.substring(startIdx, endIdx + 1)
                if (startIdx > 0 || endIdx < candidate.lastIndex) {
                    sanitized = true
                }
                return extracted to sanitized
            } else {
                // Keep from opening brace onward so JSON parser reports a helpful syntax location
                val fallbackEnd = candidate.lastIndexOf('}')
                if (fallbackEnd > startIdx) {
                    sanitized = sanitized || startIdx > 0 || fallbackEnd < candidate.lastIndex
                    return candidate.substring(startIdx, fallbackEnd + 1) to sanitized
                }
                return candidate.substring(startIdx) to true
            }
        }
        return candidate to sanitized
    }

    private fun findMatchingClosingBrace(text: String, openIndex: Int): Int? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in openIndex until text.length) {
            val ch = text[i]
            if (inString) {
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return null
    }

    fun parseAndValidate(raw: String): JsonValidationResult {
        if (raw.isBlank()) return JsonValidationResult.Empty

        val (cleaned, wasSanitized) = sanitizeRawInput(raw)
        if (cleaned.isBlank()) return JsonValidationResult.Empty
        if (!cleaned.startsWith("{")) {
            return JsonValidationResult.Invalid(
                title = "No JSON object found",
                message = "Paste a JSON object starting with '{' and containing a \"root\" node.",
            )
        }

        val jsonObject = try {
            JSONObject(cleaned)
        } catch (ex: JSONException) {
            val detail = extractSyntaxLocation(cleaned, ex.message)
            return JsonValidationResult.Invalid(
                title = "Invalid JSON syntax",
                message = ex.message?.replace("at character ", "near char ")
                    ?: "Check for missing commas, quotes, or closing braces.",
                detail = detail,
            )
        }

        val rootObj = jsonObject.optJSONObject("root")
            ?: return JsonValidationResult.Invalid(
                title = "Missing \"root\" object",
                message = "Your JSON must include a top-level \"root\" object with a \"text\" field.",
                detail = "Example: { \"title\": \"My Map\", \"root\": { \"text\": \"Main Idea\", \"children\": [] } }",
            )

        val tempIds = mutableSetOf<String>()
        val nodeTextsLower = mutableSetOf<String>()
        var nodeCount = 0
        var checklistCount = 0
        var maxDepth = 0

        fun parseNode(obj: JSONObject, depth: Int, path: String): Result<ParsedMindNode> {
            if (depth > MAX_TREE_DEPTH_GUARD) {
                return Result.failure(
                    IllegalArgumentException("Tree nesting exceeded $MAX_TREE_DEPTH_GUARD levels at $path.")
                )
            }
            val text = obj.optString("text", "").trim()
                .ifEmpty { obj.optString("title", "").trim() }
            if (text.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Node at $path is missing a non-empty \"text\" field.")
                )
            }

            nodeCount++
            if (depth > maxDepth) maxDepth = depth
            nodeTextsLower.add(text.lowercase())

            val tempId = obj.optString("tempId", "").trim()
                .ifEmpty { obj.optString("id", "").trim() }
                .takeIf { it.isNotEmpty() }
            if (tempId != null) {
                tempIds.add(tempId)
            }

            val emoji = obj.optString("emoji", "").trim()
                .ifEmpty { obj.optString("iconEmoji", "").trim() }
            val note = obj.optString("note", "").trim()
            val url = obj.optString("url", "").trim()

            val rawColor = obj.optString("color", "").trim()
                .ifEmpty { obj.optString("colorHex", "").trim() }
            val colorHex = rawColor
                .takeIf { it.isNotEmpty() && HEX_COLOR_REGEX.matches(it) }
                ?.let { if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}" }

            val shape = NodeShape.fromKey(obj.optString("shape", null))
            val isCollapsed = obj.optBoolean("isCollapsed", false)

            val tags = mutableListOf<String>()
            val tagsArray = obj.optJSONArray("tags")
            if (tagsArray != null) {
                for (i in 0 until tagsArray.length()) {
                    val t = tagsArray.optString(i, "").trim()
                    if (t.isNotEmpty() && t !in tags) tags.add(t)
                }
            }

            val checklist = mutableListOf<String>()
            val checklistDone = mutableListOf<Boolean>()
            val checklistArray = obj.optJSONArray("checklist")
            if (checklistArray != null) {
                for (i in 0 until checklistArray.length()) {
                    val elem = checklistArray.opt(i)
                    when (elem) {
                        is String -> {
                            val itemText = elem.trim()
                            if (itemText.isNotEmpty()) {
                                checklist.add(itemText)
                                checklistDone.add(false)
                            }
                        }
                        is JSONObject -> {
                            val itemText = elem.optString("text", "").trim()
                            if (itemText.isNotEmpty()) {
                                checklist.add(itemText)
                                checklistDone.add(elem.optBoolean("done", elem.optBoolean("isDone", false)))
                            }
                        }
                    }
                }
            }
            checklistCount += checklist.size

            val children = mutableListOf<ParsedMindNode>()
            val childrenRaw = obj.opt("children")
            if (childrenRaw != null && childrenRaw != JSONObject.NULL) {
                if (childrenRaw !is JSONArray) {
                    return Result.failure(
                        IllegalArgumentException("\"children\" at $path must be a JSON array.")
                    )
                }
                for (i in 0 until childrenRaw.length()) {
                    val childObj = childrenRaw.optJSONObject(i)
                        ?: return Result.failure(
                            IllegalArgumentException("Child #$i at $path.children must be a JSON object.")
                        )
                    val parsedChild = parseNode(childObj, depth + 1, "$path.children[$i]")
                        .getOrElse { return Result.failure(it) }
                    children.add(parsedChild)
                }
            }

            return Result.success(
                ParsedMindNode(
                    tempId = tempId,
                    text = text,
                    emoji = emoji,
                    note = note,
                    colorHex = colorHex,
                    shape = shape,
                    url = url,
                    tags = tags,
                    checklist = checklist,
                    checklistDoneFlags = checklistDone,
                    children = children,
                    isCollapsed = isCollapsed,
                )
            )
        }

        val rootNode = parseNode(rootObj, depth = 0, path = "root").getOrElse { err ->
            return JsonValidationResult.Invalid(
                title = "Invalid node structure",
                message = err.message ?: "Could not parse the node hierarchy.",
            )
        }

        // Optional floating nodes array (exported round-trip support)
        val floatingRoots = mutableListOf<ParsedMindNode>()
        val floatingArray = jsonObject.optJSONArray("floatingNodes")
        if (floatingArray != null) {
            for (i in 0 until floatingArray.length()) {
                val fObj = floatingArray.optJSONObject(i) ?: continue
                parseNode(fObj, depth = 0, path = "floatingNodes[$i]").onSuccess {
                    floatingRoots.add(it)
                }
            }
        }

        // Validate optional cross-links
        val validLinks = mutableListOf<ParsedMindLink>()
        val linksArray = jsonObject.optJSONArray("links")
        if (linksArray != null) {
            for (i in 0 until linksArray.length()) {
                val lObj = linksArray.optJSONObject(i) ?: continue
                val fromRef = lObj.optString("from", "").trim()
                    .ifEmpty { lObj.optString("fromTempId", "").trim() }
                    .ifEmpty { lObj.optString("fromId", "").trim() }
                val toRef = lObj.optString("to", "").trim()
                    .ifEmpty { lObj.optString("toTempId", "").trim() }
                    .ifEmpty { lObj.optString("toId", "").trim() }
                if (fromRef.isEmpty() || toRef.isEmpty() || fromRef == toRef) continue

                val fromKnown = fromRef in tempIds || fromRef.lowercase() in nodeTextsLower
                val toKnown = toRef in tempIds || toRef.lowercase() in nodeTextsLower
                if (!fromKnown || !toKnown) continue

                val rawLinkColor = lObj.optString("color", "").trim()
                    .ifEmpty { lObj.optString("colorHex", "").trim() }
                val linkColor = rawLinkColor
                    .takeIf { it.isNotEmpty() && HEX_COLOR_REGEX.matches(it) }
                    ?.let { if (it.startsWith("#")) it.uppercase() else "#${it.uppercase()}" }
                    ?: "#38BDF8"

                val style = LinkLineStyle.fromKey(
                    lObj.optString("lineStyle", "").ifEmpty { lObj.optString("style", "DASHED") }
                )
                validLinks.add(
                    ParsedMindLink(
                        fromRef = fromRef,
                        toRef = toRef,
                        label = lObj.optString("label", "").trim(),
                        lineStyle = style,
                        colorHex = linkColor,
                    )
                )
            }
        }

        val mapTitle = jsonObject.optString("title", "").trim().ifEmpty { rootNode.text }
        val layoutKey = jsonObject.optString("layout", "").trim()
            .ifEmpty { jsonObject.optString("layoutType", "").trim() }
        val layout = MapLayoutType.fromKey(layoutKey)

        return JsonValidationResult.Valid(
            ParsedMindMapDocument(
                title = mapTitle,
                layout = layout,
                root = rootNode,
                floatingRoots = floatingRoots,
                links = validLinks,
                nodeCount = nodeCount,
                checklistCount = checklistCount,
                linkCount = validLinks.size,
                maxDepth = maxDepth + 1,
                wasSanitized = wasSanitized,
            )
        )
    }

    private fun extractSyntaxLocation(text: String, message: String?): String? {
        if (message == null) return null
        val match = Regex("character (\\d+)").find(message) ?: return null
        val charIdx = match.groupValues[1].toIntOrNull()?.coerceIn(0, text.length) ?: return null
        var line = 1
        var col = 1
        for (i in 0 until charIdx) {
            if (text[i] == '\n') {
                line++
                col = 1
            } else {
                col++
            }
        }
        return "Line $line, column $col"
    }

    fun exportToJson(
        map: MindMapEntity,
        nodes: List<NodeEntity>,
        checklistItems: List<NodeChecklistItemEntity>,
        links: List<NodeLinkEntity>,
    ): String {
        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val checklistByNodeId = checklistItems
            .sortedWith(compareBy<NodeChecklistItemEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.nodeId }

        val tempIdByNodeId = nodes.associate { node -> node.id to "n${node.id}" }

        fun serializeNode(node: NodeEntity, visited: MutableSet<Long>): JSONObject {
            visited.add(node.id)
            return JSONObject().apply {
                put("tempId", tempIdByNodeId.getValue(node.id))
                put("text", node.text)
                if (node.iconEmoji.isNotBlank()) put("emoji", node.iconEmoji)
                if (node.note.isNotBlank()) put("note", node.note)
                put("color", node.colorHex)
                put("shape", node.shape)
                if (node.url.isNotBlank()) put("url", node.url)
                if (node.isCollapsed) put("isCollapsed", true)

                val tags = NodeTagsCodec.decode(node.tagsJson)
                if (tags.isNotEmpty()) {
                    put("tags", JSONArray(tags))
                }

                val items = checklistByNodeId[node.id].orEmpty()
                if (items.isNotEmpty()) {
                    val arr = JSONArray()
                    items.forEach { item ->
                        arr.put(
                            JSONObject().apply {
                                put("text", item.text)
                                put("done", item.isDone)
                            }
                        )
                    }
                    put("checklist", arr)
                }

                val kids = childrenByParent[node.id].orEmpty().filter { it.id !in visited }
                if (kids.isNotEmpty()) {
                    val kidsArr = JSONArray()
                    kids.forEach { child -> kidsArr.put(serializeNode(child, visited)) }
                    put("children", kidsArr)
                }
            }
        }

        val visited = mutableSetOf<Long>()
        val mainRoot = nodes.firstOrNull { it.isMainRoot }
            ?: nodes.firstOrNull { it.parentId == null || it.parentId !in nodeById }
        val floatingRoots = nodes.filter {
            it.isFloating && (it.parentId == null || it.parentId !in nodeById) && it.id != mainRoot?.id
        }

        val doc = JSONObject().apply {
            put("title", map.title)
            put("layout", map.layoutType)
            if (mainRoot != null) {
                put("root", serializeNode(mainRoot, visited))
            }
            if (floatingRoots.isNotEmpty()) {
                val floatingArr = JSONArray()
                floatingRoots.forEach { fNode ->
                    if (fNode.id !in visited) {
                        floatingArr.put(serializeNode(fNode, visited))
                    }
                }
                if (floatingArr.length() > 0) put("floatingNodes", floatingArr)
            }
            if (links.isNotEmpty()) {
                val linksArr = JSONArray()
                links.forEach { link ->
                    val fromTemp = tempIdByNodeId[link.fromNodeId] ?: return@forEach
                    val toTemp = tempIdByNodeId[link.toNodeId] ?: return@forEach
                    linksArr.put(
                        JSONObject().apply {
                            put("from", fromTemp)
                            put("to", toTemp)
                            if (link.label.isNotBlank()) put("label", link.label)
                            put("lineStyle", link.lineStyle)
                            put("color", link.colorHex)
                        }
                    )
                }
                if (linksArr.length() > 0) put("links", linksArr)
            }
        }

        return doc.toString(2)
    }
}
