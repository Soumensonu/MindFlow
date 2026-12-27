package com.example.domain.layout

import com.example.data.local.NodeEntity
import kotlin.math.max

/**
 * Deterministic non-overlapping Multi-Layout engine supporting:
 * TREE_RIGHT, TREE_LEFT, RADIAL, ORG_CHART, and TIMELINE.
 * All coordinates are expressed in world-dp units for density-independent layouts.
 */
object TreeLayoutEngine {
    private const val HORIZONTAL_GAP_DP = 76f
    private const val VERTICAL_SIBLING_GAP_DP = 24f
    private const val ORG_HORIZONTAL_GAP_DP = 28f
    private const val ORG_VERTICAL_GAP_DP = 68f
    private const val TIMELINE_SPINE_GAP_DP = 52f
    private const val TIMELINE_BRANCH_GAP_Y_DP = 54f
    private const val TIMELINE_SUB_GAP_Y_DP = 26f
    private const val TIMELINE_SIBLING_X_GAP_DP = 24f
    private const val FLOATING_ROOT_GAP_DP = 56f

    fun arrange(
        nodes: List<NodeEntity>,
        layoutType: MapLayoutType,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): List<NodeEntity> {
        if (nodes.isEmpty()) return emptyList()
        val floatingIds = NodeGeometry.collectFloatingClusterIds(nodes)
        val mainNodes = nodes.filter { it.id !in floatingIds }
        val floatingNodes = nodes.filter { it.id in floatingIds }
        if (mainNodes.isEmpty()) return floatingNodes

        val arrangedMain = when (layoutType) {
            MapLayoutType.TREE_RIGHT -> arrangeHorizontalTree(mainNodes, measuredSizesDp, direction = 1f)
            MapLayoutType.TREE_LEFT -> arrangeHorizontalTree(mainNodes, measuredSizesDp, direction = -1f)
            MapLayoutType.RADIAL -> arrangeRadial(mainNodes, measuredSizesDp)
            MapLayoutType.ORG_CHART -> arrangeOrgChart(mainNodes, measuredSizesDp)
            MapLayoutType.TIMELINE -> arrangeTimeline(mainNodes, measuredSizesDp)
            MapLayoutType.FISHBONE -> arrangeFishbone(mainNodes, measuredSizesDp)
            MapLayoutType.BRACE_MAP -> arrangeHorizontalTree(mainNodes, measuredSizesDp, direction = 1f)
            MapLayoutType.MATRIX -> arrangeHorizontalTree(mainNodes, measuredSizesDp, direction = 1f)
        }
        return arrangedMain + floatingNodes
    }

    /** Kept for compatibility with existing callers. */
    fun arrangeTreeRight(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): List<NodeEntity> = arrangeHorizontalTree(nodes, measuredSizesDp, direction = 1f)

    private fun prepareTreeContext(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): TreeContext {
        val nodeById = nodes.associateBy { it.id }
        val childrenByParent = nodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
        val roots = nodes
            .filter { it.parentId == null || it.parentId !in nodeById }
            .sortedWith(compareBy<NodeEntity> { it.parentId != null }.thenBy { it.orderIndex }.thenBy { it.id })
        val sizes = nodes.associate { it.id to NodeGeometry.resolveNodeSize(it, measuredSizesDp) }
        return TreeContext(childrenByParent, roots, sizes)
    }

    private class TreeContext(
        val childrenByParent: Map<Long?, List<NodeEntity>>,
        val roots: List<NodeEntity>,
        val sizes: Map<Long, WorldSizeDp>,
    ) {
        fun visibleChildrenOf(node: NodeEntity): List<NodeEntity> =
            if (node.isCollapsed) emptyList() else childrenByParent[node.id].orEmpty()
    }

    // -------------------------------------------------------------------------
    // 1 & 2. TREE_RIGHT (+1f) and TREE_LEFT (-1f)
    // -------------------------------------------------------------------------
    private fun arrangeHorizontalTree(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp>,
        direction: Float,
    ): List<NodeEntity> {
        val ctx = prepareTreeContext(nodes, measuredSizesDp)
        val heightCache = mutableMapOf<Long, Float>()
        val positions = mutableMapOf<Long, WorldPoint>()

        fun measureHeight(node: NodeEntity, visiting: MutableSet<Long>): Float {
            heightCache[node.id]?.let { return it }
            if (!visiting.add(node.id)) return ctx.sizes.getValue(node.id).heightDp
            val kids = ctx.visibleChildrenOf(node)
            val ownH = ctx.sizes.getValue(node.id).heightDp
            val h = if (kids.isEmpty()) ownH else {
                val kidsH = kids.sumOf { measureHeight(it, visiting).toDouble() }.toFloat() +
                    VERTICAL_SIBLING_GAP_DP * (kids.size - 1)
                max(ownH, kidsH)
            }
            visiting.remove(node.id)
            heightCache[node.id] = h
            return h
        }

        fun place(node: NodeEntity, anchorEdgeX: Float, centerY: Float) {
            val size = ctx.sizes.getValue(node.id)
            val centerX = anchorEdgeX + direction * (size.widthDp / 2f)
            positions[node.id] = WorldPoint(centerX, centerY)

            val kids = ctx.visibleChildrenOf(node)
            if (kids.isEmpty()) return

            val totalKidsH = kids.sumOf { (heightCache[it.id] ?: ctx.sizes.getValue(it.id).heightDp).toDouble() }.toFloat() +
                VERTICAL_SIBLING_GAP_DP * (kids.size - 1)
            val nextEdgeX = anchorEdgeX + direction * (size.widthDp + HORIZONTAL_GAP_DP)
            var cursorTopY = centerY - totalKidsH / 2f

            for (child in kids) {
                val span = heightCache[child.id] ?: ctx.sizes.getValue(child.id).heightDp
                place(child, nextEdgeX, cursorTopY + span / 2f)
                cursorTopY += span + VERTICAL_SIBLING_GAP_DP
            }
        }

        val rootHeights = ctx.roots.map { measureHeight(it, mutableSetOf()) }
        val totalRootsH = rootHeights.sum() + FLOATING_ROOT_GAP_DP * (ctx.roots.size - 1).coerceAtLeast(0)
        var cursorTop = -totalRootsH / 2f

        ctx.roots.forEachIndexed { i, root ->
            val span = rootHeights[i]
            val rootSize = ctx.sizes.getValue(root.id)
            val startEdgeX = -direction * (rootSize.widthDp / 2f)
            place(root, startEdgeX, cursorTop + span / 2f)
            cursorTop += span + FLOATING_ROOT_GAP_DP
        }

        return applyNormalizedPositions(nodes, ctx.roots.firstOrNull()?.id, positions)
    }

    // -------------------------------------------------------------------------
    // 3. RADIAL (Root centered, top-level branches balanced neatly left & right)
    // -------------------------------------------------------------------------
    private fun arrangeRadial(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<NodeEntity> {
        val ctx = prepareTreeContext(nodes, measuredSizesDp)
        val heightCache = mutableMapOf<Long, Float>()
        val positions = mutableMapOf<Long, WorldPoint>()

        fun measureHeight(node: NodeEntity, visiting: MutableSet<Long>): Float {
            heightCache[node.id]?.let { return it }
            if (!visiting.add(node.id)) return ctx.sizes.getValue(node.id).heightDp
            val kids = ctx.visibleChildrenOf(node)
            val ownH = ctx.sizes.getValue(node.id).heightDp
            val h = if (kids.isEmpty()) ownH else {
                val kidsH = kids.sumOf { measureHeight(it, visiting).toDouble() }.toFloat() +
                    VERTICAL_SIBLING_GAP_DP * (kids.size - 1)
                max(ownH, kidsH)
            }
            visiting.remove(node.id)
            heightCache[node.id] = h
            return h
        }

        fun placeSubtree(node: NodeEntity, anchorEdgeX: Float, centerY: Float, dir: Float) {
            val size = ctx.sizes.getValue(node.id)
            val centerX = anchorEdgeX + dir * (size.widthDp / 2f)
            positions[node.id] = WorldPoint(centerX, centerY)

            val kids = ctx.visibleChildrenOf(node)
            if (kids.isEmpty()) return

            val totalKidsH = kids.sumOf { (heightCache[it.id] ?: ctx.sizes.getValue(it.id).heightDp).toDouble() }.toFloat() +
                VERTICAL_SIBLING_GAP_DP * (kids.size - 1)
            val nextEdgeX = anchorEdgeX + dir * (size.widthDp + HORIZONTAL_GAP_DP)
            var cursorTopY = centerY - totalKidsH / 2f

            for (child in kids) {
                val span = heightCache[child.id] ?: ctx.sizes.getValue(child.id).heightDp
                placeSubtree(child, nextEdgeX, cursorTopY + span / 2f, dir)
                cursorTopY += span + VERTICAL_SIBLING_GAP_DP
            }
        }

        val primaryRoot = ctx.roots.firstOrNull() ?: return nodes
        val rootSize = ctx.sizes.getValue(primaryRoot.id)
        positions[primaryRoot.id] = WorldPoint(0f, 0f)

        val topBranches = ctx.visibleChildrenOf(primaryRoot)
        topBranches.forEach { measureHeight(it, mutableSetOf()) }

        // Balance branches left & right by accumulated vertical span
        val rightList = mutableListOf<NodeEntity>()
        val leftList = mutableListOf<NodeEntity>()
        var rightWeight = 0f
        var leftWeight = 0f
        topBranches.forEach { branch ->
            val w = heightCache[branch.id] ?: ctx.sizes.getValue(branch.id).heightDp
            if (rightWeight <= leftWeight) {
                rightList.add(branch)
                rightWeight += w + VERTICAL_SIBLING_GAP_DP
            } else {
                leftList.add(branch)
                leftWeight += w + VERTICAL_SIBLING_GAP_DP
            }
        }

        fun placeSide(sideBranches: List<NodeEntity>, dir: Float) {
            if (sideBranches.isEmpty()) return
            val totalH = sideBranches.sumOf { (heightCache[it.id] ?: ctx.sizes.getValue(it.id).heightDp).toDouble() }.toFloat() +
                VERTICAL_SIBLING_GAP_DP * (sideBranches.size - 1)
            val startEdgeX = dir * (rootSize.widthDp / 2f + HORIZONTAL_GAP_DP + 16f)
            var cursorTopY = -totalH / 2f
            sideBranches.forEach { branch ->
                val span = heightCache[branch.id] ?: ctx.sizes.getValue(branch.id).heightDp
                placeSubtree(branch, startEdgeX, cursorTopY + span / 2f, dir)
                cursorTopY += span + VERTICAL_SIBLING_GAP_DP
            }
        }

        placeSide(rightList, 1f)
        placeSide(leftList, -1f)

        // Place any additional floating roots neatly underneath
        var extraY = max(rightWeight, leftWeight) / 2f + FLOATING_ROOT_GAP_DP + rootSize.heightDp
        ctx.roots.drop(1).forEach { extraRoot ->
            val h = measureHeight(extraRoot, mutableSetOf())
            placeSubtree(extraRoot, -ctx.sizes.getValue(extraRoot.id).widthDp / 2f, extraY + h / 2f, 1f)
            extraY += h + FLOATING_ROOT_GAP_DP
        }

        return applyNormalizedPositions(nodes, primaryRoot.id, positions)
    }

    // -------------------------------------------------------------------------
    // 4. ORG_CHART (Top-Down centered hierarchy)
    // -------------------------------------------------------------------------
    private fun arrangeOrgChart(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<NodeEntity> {
        val ctx = prepareTreeContext(nodes, measuredSizesDp)
        val widthCache = mutableMapOf<Long, Float>()
        val positions = mutableMapOf<Long, WorldPoint>()

        fun measureWidth(node: NodeEntity, visiting: MutableSet<Long>): Float {
            widthCache[node.id]?.let { return it }
            if (!visiting.add(node.id)) return ctx.sizes.getValue(node.id).widthDp
            val kids = ctx.visibleChildrenOf(node)
            val ownW = ctx.sizes.getValue(node.id).widthDp
            val w = if (kids.isEmpty()) ownW else {
                val kidsW = kids.sumOf { measureWidth(it, visiting).toDouble() }.toFloat() +
                    ORG_HORIZONTAL_GAP_DP * (kids.size - 1)
                max(ownW, kidsW)
            }
            visiting.remove(node.id)
            widthCache[node.id] = w
            return w
        }

        fun place(node: NodeEntity, centerX: Float, topEdgeY: Float) {
            val size = ctx.sizes.getValue(node.id)
            val centerY = topEdgeY + size.heightDp / 2f
            positions[node.id] = WorldPoint(centerX, centerY)

            val kids = ctx.visibleChildrenOf(node)
            if (kids.isEmpty()) return

            val totalKidsW = kids.sumOf { (widthCache[it.id] ?: ctx.sizes.getValue(it.id).widthDp).toDouble() }.toFloat() +
                ORG_HORIZONTAL_GAP_DP * (kids.size - 1)
            val nextTopY = topEdgeY + size.heightDp + ORG_VERTICAL_GAP_DP
            var cursorLeftX = centerX - totalKidsW / 2f

            for (child in kids) {
                val span = widthCache[child.id] ?: ctx.sizes.getValue(child.id).widthDp
                place(child, cursorLeftX + span / 2f, nextTopY)
                cursorLeftX += span + ORG_HORIZONTAL_GAP_DP
            }
        }

        val rootWidths = ctx.roots.map { measureWidth(it, mutableSetOf()) }
        val totalW = rootWidths.sum() + FLOATING_ROOT_GAP_DP * (ctx.roots.size - 1).coerceAtLeast(0)
        var cursorLeft = -totalW / 2f

        ctx.roots.forEachIndexed { i, root ->
            val span = rootWidths[i]
            val rootSize = ctx.sizes.getValue(root.id)
            place(root, cursorLeft + span / 2f, -rootSize.heightDp / 2f)
            cursorLeft += span + FLOATING_ROOT_GAP_DP
        }

        return applyNormalizedPositions(nodes, ctx.roots.firstOrNull()?.id, positions)
    }

    // -------------------------------------------------------------------------
    // 5. TIMELINE (Horizontal spine + alternating vertical up/down branches)
    // -------------------------------------------------------------------------
    private fun arrangeTimeline(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<NodeEntity> {
        val ctx = prepareTreeContext(nodes, measuredSizesDp)
        val widthCache = mutableMapOf<Long, Float>()
        val positions = mutableMapOf<Long, WorldPoint>()

        fun measureSubWidth(node: NodeEntity, visiting: MutableSet<Long>): Float {
            widthCache[node.id]?.let { return it }
            if (!visiting.add(node.id)) return ctx.sizes.getValue(node.id).widthDp
            val kids = ctx.visibleChildrenOf(node)
            val ownW = ctx.sizes.getValue(node.id).widthDp
            val w = if (kids.isEmpty()) ownW else {
                val kidsW = kids.sumOf { measureSubWidth(it, visiting).toDouble() }.toFloat() +
                    TIMELINE_SIBLING_X_GAP_DP * (kids.size - 1)
                max(ownW, kidsW)
            }
            visiting.remove(node.id)
            widthCache[node.id] = w
            return w
        }

        fun placeVerticalSubtree(node: NodeEntity, centerX: Float, edgeY: Float, dirY: Float) {
            val size = ctx.sizes.getValue(node.id)
            val centerY = edgeY + dirY * (size.heightDp / 2f)
            positions[node.id] = WorldPoint(centerX, centerY)

            val kids = ctx.visibleChildrenOf(node)
            if (kids.isEmpty()) return

            val totalKidsW = kids.sumOf { (widthCache[it.id] ?: ctx.sizes.getValue(it.id).widthDp).toDouble() }.toFloat() +
                TIMELINE_SIBLING_X_GAP_DP * (kids.size - 1)
            val nextEdgeY = edgeY + dirY * (size.heightDp + TIMELINE_SUB_GAP_Y_DP)
            var cursorLeftX = centerX - totalKidsW / 2f

            kids.forEach { child ->
                val span = widthCache[child.id] ?: ctx.sizes.getValue(child.id).widthDp
                placeVerticalSubtree(child, cursorLeftX + span / 2f, nextEdgeY, dirY)
                cursorLeftX += span + TIMELINE_SIBLING_X_GAP_DP
            }
        }

        val primaryRoot = ctx.roots.firstOrNull() ?: return nodes
        val rootSize = ctx.sizes.getValue(primaryRoot.id)
        positions[primaryRoot.id] = WorldPoint(0f, 0f)

        val spineMilestones = ctx.visibleChildrenOf(primaryRoot)
        var cursorX = rootSize.widthDp / 2f + TIMELINE_SPINE_GAP_DP

        spineMilestones.forEachIndexed { idx, milestone ->
            val dirY = if (idx % 2 == 0) -1f else 1f
            val ownSize = ctx.sizes.getValue(milestone.id)
            val kids = ctx.visibleChildrenOf(milestone)
            val kidsSpanW = if (kids.isEmpty()) 0f else {
                kids.sumOf { measureSubWidth(it, mutableSetOf()).toDouble() }.toFloat() +
                    TIMELINE_SIBLING_X_GAP_DP * (kids.size - 1)
            }
            val slotWidth = max(ownSize.widthDp, kidsSpanW)
            val centerX = cursorX + slotWidth / 2f
            positions[milestone.id] = WorldPoint(centerX, 0f)

            if (kids.isNotEmpty()) {
                val startEdgeY = dirY * (ownSize.heightDp / 2f + TIMELINE_BRANCH_GAP_Y_DP)
                var childLeftX = centerX - kidsSpanW / 2f
                kids.forEach { child ->
                    val span = widthCache[child.id] ?: ctx.sizes.getValue(child.id).widthDp
                    placeVerticalSubtree(child, childLeftX + span / 2f, startEdgeY, dirY)
                    childLeftX += span + TIMELINE_SIBLING_X_GAP_DP
                }
            }
            cursorX += slotWidth + TIMELINE_SPINE_GAP_DP
        }

        // Extra floating roots positioned below timeline
        var extraY = 180f
        ctx.roots.drop(1).forEach { extra ->
            val w = measureSubWidth(extra, mutableSetOf())
            placeVerticalSubtree(extra, w / 2f, extraY, 1f)
            extraY += 160f
        }

        return applyNormalizedPositions(nodes, primaryRoot.id, positions)
    }

    // -------------------------------------------------------------------------
    // 6. FISHBONE / ISHIKAWA (Horizontal spine pointing right to problem head)
    // -------------------------------------------------------------------------
    private fun arrangeFishbone(
        nodes: List<NodeEntity>,
        measuredSizesDp: Map<Long, WorldSizeDp>,
    ): List<NodeEntity> {
        val ctx = prepareTreeContext(nodes, measuredSizesDp)
        val positions = mutableMapOf<Long, WorldPoint>()
        val primaryRoot = ctx.roots.firstOrNull() ?: return nodes
        val rootSize = ctx.sizes.getValue(primaryRoot.id)

        // Root ("Effect / Problem") sits at the right head of the spine
        positions[primaryRoot.id] = WorldPoint(0f, 0f)
        val categories = ctx.visibleChildrenOf(primaryRoot)

        var cursorX = -rootSize.widthDp / 2f - 108f
        val pairGapX = 164f
        val ribVerticalOffset = 152f
        val subStepY = 56f
        val subShiftX = -26f

        categories.forEachIndexed { idx, cat ->
            val isUpper = idx % 2 == 0
            val dirY = if (isUpper) -1f else 1f
            val catSize = ctx.sizes.getValue(cat.id)

            // Offset horizontally per rib pair
            val catCenterX = cursorX - (if (isUpper) 0f else 36f)
            val kids = ctx.visibleChildrenOf(cat)
            val catSpanY = ribVerticalOffset + (kids.size.coerceAtLeast(1) - 1) * 18f
            val catCenterY = dirY * (catSpanY + catSize.heightDp / 2f)
            positions[cat.id] = WorldPoint(catCenterX, catCenterY)

            // Place sub-causes neatly along angled rib toward the spine
            kids.forEachIndexed { kIdx, child ->
                val childSize = ctx.sizes.getValue(child.id)
                val step = kIdx + 1
                val cy = catCenterY - dirY * (step * subStepY)
                val cx = catCenterX + step * (-subShiftX * 0.55f) - childSize.widthDp * 0.35f - 28f
                positions[child.id] = WorldPoint(cx, cy)

                // Any grandchildren fan cleanly to the left of their parent sub-cause
                val grandKids = ctx.visibleChildrenOf(child)
                grandKids.forEachIndexed { gIdx, gk ->
                    val gkSize = ctx.sizes.getValue(gk.id)
                    positions[gk.id] = WorldPoint(
                        x = cx - childSize.widthDp / 2f - 36f - gkSize.widthDp / 2f,
                        y = cy + gIdx * (gkSize.heightDp + 16f),
                    )
                }
            }

            if (idx % 2 == 1) {
                cursorX -= pairGapX + catSize.widthDp * 0.5f
            } else {
                cursorX -= pairGapX * 0.48f
            }
        }

        // Extra floating roots sit neatly below the fishbone
        var extraY = 340f
        ctx.roots.drop(1).forEach { extra ->
            positions[extra.id] = WorldPoint(-220f, extraY)
            extraY += 120f
        }

        return applyNormalizedPositions(nodes, primaryRoot.id, positions)
    }

    private fun applyNormalizedPositions(
        nodes: List<NodeEntity>,
        primaryRootId: Long?,
        positions: Map<Long, WorldPoint>,
    ): List<NodeEntity> {
        val anchor = primaryRootId?.let { positions[it] } ?: WorldPoint(0f, 0f)
        return nodes.mapNotNull { node ->
            val next = positions[node.id] ?: return@mapNotNull null
            node.copy(
                posX = next.x - anchor.x,
                posY = next.y - anchor.y,
            )
        }
    }

    /**
     * Finds a neat non-overlapping position for a newly added child next to its parent.
     */
    fun suggestNewChildPosition(
        parent: NodeEntity,
        existingSiblings: List<NodeEntity>,
        newNodeText: String,
        layoutType: MapLayoutType = MapLayoutType.TREE_RIGHT,
        measuredSizesDp: Map<Long, WorldSizeDp> = emptyMap(),
    ): WorldPoint {
        val parentSize = NodeGeometry.resolveNodeSize(parent, measuredSizesDp)
        val newDraft = NodeEntity(
            mapId = parent.mapId,
            parentId = parent.id,
            text = newNodeText,
            colorHex = NodePalette.ROOT_DEFAULT_HEX,
            textColorHex = NodePalette.ROOT_TEXT_HEX,
        )
        val newSize = NodeGeometry.estimateNodeSizeDp(newDraft)

        return when (layoutType) {
            MapLayoutType.ORG_CHART -> {
                val targetY = parent.posY + parentSize.heightDp / 2f + ORG_VERTICAL_GAP_DP + newSize.heightDp / 2f
                if (existingSiblings.isEmpty()) {
                    WorldPoint(parent.posX, targetY)
                } else {
                    val rightMost = existingSiblings.maxOf {
                        it.posX + NodeGeometry.resolveNodeSize(it, measuredSizesDp).widthDp / 2f
                    }
                    WorldPoint(rightMost + ORG_HORIZONTAL_GAP_DP + newSize.widthDp / 2f, targetY)
                }
            }

            MapLayoutType.TREE_LEFT -> {
                val targetX = parent.posX - parentSize.widthDp / 2f - HORIZONTAL_GAP_DP - newSize.widthDp / 2f
                if (existingSiblings.isEmpty()) {
                    WorldPoint(targetX, parent.posY)
                } else {
                    val lowest = existingSiblings.maxOf {
                        it.posY + NodeGeometry.resolveNodeSize(it, measuredSizesDp).heightDp / 2f
                    }
                    WorldPoint(targetX, lowest + VERTICAL_SIBLING_GAP_DP + newSize.heightDp / 2f)
                }
            }

            MapLayoutType.TIMELINE -> {
                if (parent.parentId == null) {
                    val rightMost = if (existingSiblings.isEmpty()) {
                        parent.posX + parentSize.widthDp / 2f
                    } else {
                        existingSiblings.maxOf {
                            it.posX + NodeGeometry.resolveNodeSize(it, measuredSizesDp).widthDp / 2f
                        }
                    }
                    WorldPoint(rightMost + TIMELINE_SPINE_GAP_DP + newSize.widthDp / 2f, parent.posY)
                } else {
                    val dirY = if (parent.orderIndex % 2 == 0) -1f else 1f
                    val targetY = parent.posY + dirY * (parentSize.heightDp / 2f + TIMELINE_BRANCH_GAP_Y_DP + newSize.heightDp / 2f)
                    if (existingSiblings.isEmpty()) {
                        WorldPoint(parent.posX, targetY)
                    } else {
                        val rightMost = existingSiblings.maxOf {
                            it.posX + NodeGeometry.resolveNodeSize(it, measuredSizesDp).widthDp / 2f
                        }
                        WorldPoint(rightMost + TIMELINE_SIBLING_X_GAP_DP + newSize.widthDp / 2f, targetY)
                    }
                }
            }

            MapLayoutType.FISHBONE -> {
                val isRoot = parent.parentId == null
                if (isRoot) {
                    val isUpper = existingSiblings.size % 2 == 0
                    val dirY = if (isUpper) -1f else 1f
                    val leftMost = existingSiblings.minOfOrNull { it.posX } ?: (parent.posX - parentSize.widthDp / 2f)
                    WorldPoint(leftMost - 130f, dirY * 165f)
                } else {
                    val dirY = if (parent.posY <= 0f) 1f else -1f
                    val idx = existingSiblings.size + 1
                    WorldPoint(parent.posX - 36f, parent.posY + dirY * idx * 58f)
                }
            }

            MapLayoutType.TREE_RIGHT,
            MapLayoutType.RADIAL,
            MapLayoutType.BRACE_MAP,
            MapLayoutType.MATRIX -> {
                val dir = if (layoutType == MapLayoutType.RADIAL && parent.posX < -10f) -1f else 1f
                val targetX = parent.posX + dir * (parentSize.widthDp / 2f + HORIZONTAL_GAP_DP + newSize.widthDp / 2f)
                if (existingSiblings.isEmpty()) {
                    WorldPoint(targetX, parent.posY)
                } else {
                    val lowest = existingSiblings.maxOf {
                        it.posY + NodeGeometry.resolveNodeSize(it, measuredSizesDp).heightDp / 2f
                    }
                    WorldPoint(targetX, lowest + VERTICAL_SIBLING_GAP_DP + newSize.heightDp / 2f)
                }
            }
        }
    }
}
