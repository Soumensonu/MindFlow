package com.example.domain.layout

import com.example.data.local.NodeEntity
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

data class WorldSizeDp(
    val widthDp: Float,
    val heightDp: Float,
)

data class WorldPoint(
    val x: Float,
    val y: Float,
)

data class WorldBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(1f)
    val height: Float get() = (bottom - top).coerceAtLeast(1f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

object NodeGeometry {
    const val ROOT_MAX_WIDTH_DP = 212f
    const val NODE_MAX_WIDTH_DP = 188f
    const val NODE_MIN_WIDTH_DP = 92f

    fun estimateNodeSizeDp(node: NodeEntity): WorldSizeDp {
        val isRoot = node.parentId == null
        val maxW = if (isRoot) ROOT_MAX_WIDTH_DP else NODE_MAX_WIDTH_DP
        val horizontalPadding = if (isRoot) 44f else 34f
        val verticalPadding = if (isRoot) 28f else 22f
        val charWidth = if (isRoot) 8.4f else 7.4f
        val lineHeight = if (isRoot) 21f else 18f

        val lines = node.text.ifBlank { " " }.split("\n")
        val maxCharsPerLine = max(10, ((maxW - horizontalPadding) / charWidth).toInt())

        var wrappedLineCount = 0
        var widestLineChars = 0
        for (rawLine in lines) {
            val words = rawLine.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) {
                wrappedLineCount += 1
                continue
            }
            var currentLen = 0
            var lineCount = 1
            for (word in words) {
                val wordLen = word.length
                if (wordLen > widestLineChars) widestLineChars = min(wordLen, maxCharsPerLine)
                if (currentLen == 0) {
                    if (wordLen > maxCharsPerLine) {
                        val extra = ceil(wordLen.toFloat() / maxCharsPerLine).toInt() - 1
                        lineCount += extra
                        currentLen = wordLen % maxCharsPerLine
                    } else {
                        currentLen = wordLen
                    }
                } else if (currentLen + 1 + wordLen <= maxCharsPerLine) {
                    currentLen += 1 + wordLen
                    if (currentLen > widestLineChars) widestLineChars = currentLen
                } else {
                    lineCount += 1
                    currentLen = min(wordLen, maxCharsPerLine)
                    if (currentLen > widestLineChars) widestLineChars = currentLen
                }
            }
            wrappedLineCount += lineCount
            widestLineChars = max(widestLineChars, currentLen)
        }

        val emojiBonus = if (node.iconEmoji.isNotBlank()) 24f else 0f
        val width = (widestLineChars * charWidth + horizontalPadding + emojiBonus)
            .coerceIn(NODE_MIN_WIDTH_DP, maxW)
        val imageBonus = if (!node.imagePath.isNullOrBlank()) 78f else 0f
        val height = (wrappedLineCount * lineHeight + verticalPadding + imageBonus)
            .coerceAtLeast(if (isRoot) 56f else 44f)
        return WorldSizeDp(widthDp = width, heightDp = height)
    }

    fun collectFloatingClusterIds(nodes: List<NodeEntity>): Set<Long> {
        val childrenByParent = nodes.groupBy { it.parentId }
        val floatingIds = mutableSetOf<Long>()
        val queue = ArrayDeque<Long>()
        nodes.filter { it.isFloating }.forEach { queue.add(it.id) }
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (!floatingIds.add(id)) continue
            childrenByParent[id].orEmpty().forEach { queue.add(it.id) }
        }
        return floatingIds
    }

    fun collectAncestorIds(nodeId: Long, nodes: List<NodeEntity>): List<Long> {
        val byId = nodes.associateBy { it.id }
        val ancestors = mutableListOf<Long>()
        val visited = mutableSetOf<Long>()
        var current = byId[nodeId]?.parentId
        while (current != null && visited.add(current)) {
            ancestors.add(current)
            current = byId[current]?.parentId
        }
        return ancestors
    }

    fun resolveNodeSize(
        node: NodeEntity,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): WorldSizeDp = measuredSizesDp[node.id] ?: estimateNodeSizeDp(node)

    fun computeVisibleNodeIds(nodes: List<NodeEntity>): Set<Long> {
        if (nodes.isEmpty()) return emptySet()
        val childrenByParent = nodes.groupBy { it.parentId }
        val visible = mutableSetOf<Long>()
        val roots = nodes.filter { it.parentId == null || nodes.none { n -> n.id == it.parentId } }

        fun visit(node: NodeEntity) {
            if (!visible.add(node.id)) return
            if (!node.isCollapsed) {
                childrenByParent[node.id].orEmpty().forEach(::visit)
            }
        }
        roots.forEach(::visit)
        return visible
    }

    fun computeHiddenDescendantCounts(nodes: List<NodeEntity>): Map<Long, Int> {
        val childrenByParent = nodes.groupBy { it.parentId }
        val countCache = mutableMapOf<Long, Int>()

        fun totalDescendants(nodeId: Long, visiting: MutableSet<Long>): Int {
            countCache[nodeId]?.let { return it }
            if (!visiting.add(nodeId)) return 0
            val children = childrenByParent[nodeId].orEmpty()
            var total = children.size
            for (child in children) {
                total += totalDescendants(child.id, visiting)
            }
            visiting.remove(nodeId)
            countCache[nodeId] = total
            return total
        }

        val result = mutableMapOf<Long, Int>()
        for (node in nodes) {
            if (node.isCollapsed) {
                val hidden = totalDescendants(node.id, mutableSetOf())
                if (hidden > 0) result[node.id] = hidden
            }
        }
        return result
    }

    fun computeSubtreeIds(rootId: Long, nodes: List<NodeEntity>): List<Long> {
        val childrenByParent = nodes.groupBy { it.parentId }
        val collected = mutableListOf<Long>()
        val queue = ArrayDeque<Long>()
        val visited = mutableSetOf<Long>()
        queue.add(rootId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (!visited.add(current)) continue
            collected.add(current)
            childrenByParent[current].orEmpty().forEach { queue.add(it.id) }
        }
        return collected
    }

    fun computeBounds(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
        extraPaddingDp: Float = 48f,
    ): WorldBounds? {
        if (nodes.isEmpty()) return null
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (node in nodes) {
            val size = resolveNodeSize(node, measuredSizesDp)
            val halfW = size.widthDp / 2f
            val halfH = size.heightDp / 2f
            minX = min(minX, node.posX - halfW)
            minY = min(minY, node.posY - halfH)
            maxX = max(maxX, node.posX + halfW)
            maxY = max(maxY, node.posY + halfH)
        }

        return WorldBounds(
            left = minX - extraPaddingDp,
            top = minY - extraPaddingDp,
            right = maxX + extraPaddingDp,
            bottom = maxY + extraPaddingDp,
        )
    }
}
