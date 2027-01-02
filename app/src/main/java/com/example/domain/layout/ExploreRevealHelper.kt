package com.example.domain.layout

import com.example.data.local.NodeEntity

/**
 * Non-destructive, session-only state for Interactive Explore Mode (Progressive Reveal).
 * Never mutates persisted Room NodeEntity.isCollapsed flags.
 */
data class ExploreSessionState(
    val order: List<Long> = emptyList(),
    val revealedIds: Set<Long> = emptySet(),
    val history: List<Set<Long>> = emptyList(),
    val focusedNodeId: Long? = null,
) {
    val totalCount: Int get() = order.size
    val revealedCount: Int get() = order.count { it in revealedIds }
    val canStepPrev: Boolean get() = history.isNotEmpty()
    val canRevealNext: Boolean get() = order.any { it !in revealedIds }
}

data class ExploreProjection(
    val visibleNodes: List<NodeEntity>,
    val hiddenCounts: Map<Long, Int>,
)

object ExploreRevealHelper {

    /**
     * Deterministic depth-first branch-by-branch reveal ordering:
     * Main Root -> Branch 1 & descendants -> Branch 2 & descendants -> Floating clusters.
     */
    fun buildRevealOrder(nodes: List<NodeEntity>): List<Long> {
        if (nodes.isEmpty()) return emptyList()
        val byId = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }

        val roots = nodes
            .filter { it.parentId == null || it.parentId !in byId }
            .sortedWith(
                compareBy<NodeEntity>(
                    { !it.isMainRoot },
                    { it.isFloating },
                    { it.orderIndex },
                    { it.id },
                )
            )

        val visited = mutableSetOf<Long>()
        val order = mutableListOf<Long>()

        fun dfs(node: NodeEntity) {
            if (!visited.add(node.id)) return
            order.add(node.id)
            childrenByParent[node.id].orEmpty().forEach(::dfs)
        }

        roots.forEach(::dfs)
        return order
    }

    fun initialState(nodes: List<NodeEntity>): ExploreSessionState {
        val order = buildRevealOrder(nodes)
        val first = order.firstOrNull()
        return ExploreSessionState(
            order = order,
            revealedIds = if (first != null) setOf(first) else emptySet(),
            history = emptyList(),
            focusedNodeId = first,
        )
    }

    /**
     * Syncs an active Explore session with the latest Room node list (e.g., if nodes changed)
     * without losing revealed progress.
     */
    fun reconcileWithNodes(state: ExploreSessionState, nodes: List<NodeEntity>): ExploreSessionState {
        val order = buildRevealOrder(nodes)
        val validIds = order.toSet()
        val filteredRevealed = state.revealedIds.filterTo(mutableSetOf()) { it in validIds }
        if (filteredRevealed.isEmpty() && order.isNotEmpty()) {
            filteredRevealed.add(order.first())
        }
        val filteredHistory = state.history
            .map { step -> step.filterTo(mutableSetOf()) { it in validIds } }
            .filter { it.isNotEmpty() }
        val focus = state.focusedNodeId?.takeIf { it in filteredRevealed } ?: filteredRevealed.firstOrNull()
        return ExploreSessionState(
            order = order,
            revealedIds = filteredRevealed,
            history = filteredHistory,
            focusedNodeId = focus,
        )
    }

    fun revealNext(state: ExploreSessionState, nodes: List<NodeEntity>): ExploreSessionState {
        val nextId = state.order.firstOrNull { it !in state.revealedIds } ?: return state
        val ancestors = NodeGeometry.collectAncestorIds(nextId, nodes)
        val nextRevealed = state.revealedIds.toMutableSet().apply {
            addAll(ancestors)
            add(nextId)
        }
        return state.copy(
            revealedIds = nextRevealed,
            history = state.history + listOf(state.revealedIds),
            focusedNodeId = nextId,
        )
    }

    fun stepPrevious(state: ExploreSessionState): ExploreSessionState {
        if (state.history.isEmpty()) return state
        val prevRevealed = state.history.last()
        val removed = state.revealedIds - prevRevealed
        val nextFocus = state.order.lastOrNull { it in prevRevealed && it !in removed }
            ?: prevRevealed.firstOrNull()
        return state.copy(
            revealedIds = prevRevealed,
            history = state.history.dropLast(1),
            focusedNodeId = nextFocus,
        )
    }

    /**
     * Tapping a visible node toggles its direct children in the session reveal set:
     * - If all direct children are visible, hides the entire subtree beneath [nodeId].
     * - Otherwise reveals its direct children (ensuring ancestors stay visible).
     */
    fun toggleNodeChildren(
        state: ExploreSessionState,
        nodeId: Long,
        nodes: List<NodeEntity>,
    ): ExploreSessionState {
        val directChildren = nodes.filter { it.parentId == nodeId }.map { it.id }
        if (directChildren.isEmpty()) {
            return state.copy(focusedNodeId = nodeId)
        }
        val allChildrenVisible = directChildren.all { it in state.revealedIds }
        val nextRevealed = state.revealedIds.toMutableSet()
        if (allChildrenVisible) {
            val descendants = NodeGeometry.computeSubtreeIds(nodeId, nodes).toSet() - nodeId
            nextRevealed.removeAll(descendants)
        } else {
            nextRevealed.addAll(NodeGeometry.collectAncestorIds(nodeId, nodes))
            nextRevealed.add(nodeId)
            nextRevealed.addAll(directChildren)
        }
        return state.copy(
            revealedIds = nextRevealed,
            history = state.history + listOf(state.revealedIds),
            focusedNodeId = nodeId,
        )
    }

    fun revealAll(state: ExploreSessionState, nodes: List<NodeEntity>): ExploreSessionState {
        val allIds = nodes.map { it.id }.toSet()
        if (allIds == state.revealedIds) return state
        return state.copy(
            revealedIds = allIds,
            history = state.history + listOf(state.revealedIds),
            focusedNodeId = state.order.firstOrNull(),
        )
    }

    /**
     * Computes non-destructive session node projections arranged cleanly for [layoutType].
     * Sets transient `isCollapsed` on each visible node solely for rendering `+N` vs `−` badges.
     */
    fun project(
        allNodes: List<NodeEntity>,
        revealedIds: Set<Long>,
        layoutType: MapLayoutType,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): ExploreProjection {
        if (allNodes.isEmpty() || revealedIds.isEmpty()) {
            return ExploreProjection(emptyList(), emptyMap())
        }
        val childrenByParent = allNodes.groupBy { it.parentId }
        val hiddenCountCache = mutableMapOf<Long, Int>()

        fun hiddenDescendants(id: Long, visiting: MutableSet<Long>): Int {
            hiddenCountCache[id]?.let { return it }
            if (!visiting.add(id)) return 0
            var count = 0
            for (child in childrenByParent[id].orEmpty()) {
                if (child.id !in revealedIds) count += 1
                count += hiddenDescendants(child.id, visiting)
            }
            visiting.remove(id)
            hiddenCountCache[id] = count
            return count
        }

        val sessionHiddenCounts = mutableMapOf<Long, Int>()
        val subset = allNodes
            .filter { it.id in revealedIds }
            .map { node ->
                val directKids = childrenByParent[node.id].orEmpty()
                val hasHiddenDirectChild = directKids.any { it.id !in revealedIds }
                if (hasHiddenDirectChild) {
                    val hiddenTotal = hiddenDescendants(node.id, mutableSetOf())
                    if (hiddenTotal > 0) sessionHiddenCounts[node.id] = hiddenTotal
                }
                node.copy(isCollapsed = hasHiddenDirectChild)
            }

        val arranged = TreeLayoutEngine.arrange(
            nodes = subset.map { it.copy(isCollapsed = false) },
            layoutType = layoutType,
            measuredSizesDp = measuredSizesDp,
        ).let { laidOut ->
            val posById = laidOut.associateBy { it.id }
            subset.map { node ->
                val positioned = posById[node.id]
                if (positioned != null) node.copy(posX = positioned.posX, posY = positioned.posY)
                else node
            }
        }

        return ExploreProjection(
            visibleNodes = arranged,
            hiddenCounts = sessionHiddenCounts,
        )
    }
}
