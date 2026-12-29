package com.example.domain.content

import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import kotlin.math.roundToInt

data class NodeProgress(
    val ownDone: Int,
    val ownTotal: Int,
    val rolledDone: Int,
    val rolledTotal: Int,
    val manualProgress: Int? = null,
    val isTaskDone: Boolean = false,
    val childDoneCount: Int = 0,
    val childTotalCount: Int = 0,
) {
    val hasOwnTasks: Boolean get() = ownTotal > 0
    val hasSubtaskRollup: Boolean get() = childTotalCount > 0
    val hasAnyProgress: Boolean get() = manualProgress != null || isTaskDone || rolledTotal > 0
    val fraction: Float
        get() = when {
            isTaskDone -> 1f
            manualProgress != null -> (manualProgress.coerceIn(0, 100) / 100f)
            rolledTotal <= 0 -> 0f
            else -> (rolledDone.toFloat() / rolledTotal).coerceIn(0f, 1f)
        }
    val percent: Int get() = (fraction * 100f).roundToInt().coerceIn(0, 100)
}

/**
 * Computes direct checklist completion, manual task progress overrides, and recursive bottom-up
 * parent progress & subtask roll-up counts (e.g., `2/4` subtasks completed).
 */
object NodeProgressCalculator {

    fun compute(
        nodes: List<NodeEntity>,
        checklistByNodeId: Map<Long, List<NodeChecklistItemEntity>>,
    ): Map<Long, NodeProgress> {
        if (nodes.isEmpty()) return emptyMap()
        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes.groupBy { it.parentId }
        val result = mutableMapOf<Long, NodeProgress>()
        val visiting = mutableSetOf<Long>()

        fun evaluate(nodeId: Long): NodeProgress {
            result[nodeId]?.let { return it }
            if (!visiting.add(nodeId)) {
                return NodeProgress(0, 0, 0, 0)
            }
            val node = nodeById[nodeId]
            val ownItems = checklistByNodeId[nodeId].orEmpty()
            val ownDone = ownItems.count { it.isDone }
            val ownTotal = ownItems.size

            var totalDone = ownDone
            var totalCount = ownTotal
            var directSubtaskDone = 0
            var directSubtaskTotal = 0

            childrenByParent[nodeId].orEmpty().forEach { child ->
                val childProgress = evaluate(child.id)
                totalDone += childProgress.rolledDone
                totalCount += childProgress.rolledTotal

                val childIsTrackedTask = child.isTaskDone ||
                    child.manualProgress != null ||
                    child.priorityEnum.isVisibleBadge ||
                    child.hasDueDate ||
                    childProgress.hasAnyProgress
                if (childIsTrackedTask) {
                    directSubtaskTotal++
                    if (child.isTaskDone || childProgress.percent >= 100) {
                        directSubtaskDone++
                    }
                }
            }

            visiting.remove(nodeId)
            val progress = NodeProgress(
                ownDone = ownDone,
                ownTotal = ownTotal,
                rolledDone = totalDone,
                rolledTotal = totalCount,
                manualProgress = node?.manualProgress,
                isTaskDone = node?.isTaskDone ?: false,
                childDoneCount = directSubtaskDone,
                childTotalCount = directSubtaskTotal,
            )
            result[nodeId] = progress
            return progress
        }

        nodes.forEach { evaluate(it.id) }
        return result
    }
}
