package com.example.domain.content

import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import kotlin.math.roundToInt

data class NodeProgress(
    val ownDone: Int,
    val ownTotal: Int,
    val rolledDone: Int,
    val rolledTotal: Int,
) {
    val hasOwnTasks: Boolean get() = ownTotal > 0
    val hasAnyProgress: Boolean get() = rolledTotal > 0
    val fraction: Float get() = if (rolledTotal <= 0) 0f else (rolledDone.toFloat() / rolledTotal).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Computes direct checklist completion and recursive bottom-up parent progress roll-up.
 */
object NodeProgressCalculator {

    fun compute(
        nodes: List<NodeEntity>,
        checklistByNodeId: Map<Long, List<NodeChecklistItemEntity>>,
    ): Map<Long, NodeProgress> {
        if (nodes.isEmpty()) return emptyMap()
        val childrenByParent = nodes.groupBy { it.parentId }
        val result = mutableMapOf<Long, NodeProgress>()
        val visiting = mutableSetOf<Long>()

        fun evaluate(nodeId: Long): NodeProgress {
            result[nodeId]?.let { return it }
            if (!visiting.add(nodeId)) {
                return NodeProgress(0, 0, 0, 0)
            }
            val ownItems = checklistByNodeId[nodeId].orEmpty()
            val ownDone = ownItems.count { it.isDone }
            val ownTotal = ownItems.size

            var totalDone = ownDone
            var totalCount = ownTotal
            childrenByParent[nodeId].orEmpty().forEach { child ->
                val childProgress = evaluate(child.id)
                totalDone += childProgress.rolledDone
                totalCount += childProgress.rolledTotal
            }

            visiting.remove(nodeId)
            val progress = NodeProgress(
                ownDone = ownDone,
                ownTotal = ownTotal,
                rolledDone = totalDone,
                rolledTotal = totalCount,
            )
            result[nodeId] = progress
            return progress
        }

        nodes.forEach { evaluate(it.id) }
        return result
    }
}
