package com.example.ui.canvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.local.ConnectorStyle
import com.example.data.local.LinkArrowMode
import com.example.data.local.LinkLineStyle
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.data.media.ImageAttachmentStorage
import com.example.domain.ai.GhostNodeItem
import com.example.domain.content.NodeGroupIdsCodec
import com.example.domain.content.NodeMathSummary
import com.example.domain.content.NodeProgress
import com.example.domain.layout.BezierAnchorHelper
import com.example.domain.layout.ConnectorPathBuilder
import com.example.domain.layout.CrossLinkGeometry
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.WorldPoint
import com.example.domain.layout.WorldSizeDp
import com.example.ui.theme.MindFlowTheme
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 60 FPS infinite-feeling dot-grid canvas featuring:
 * - drawWithCache backdrop dot-grid
 * - viewport culling skipping off-screen node cards
 * - visual grouping overlays (BOUNDARY, SUMMARY braces, CALLOUT speech bubbles)
 * - BRACE_MAP curly brace connectors & deterministic hand-drawn wobble paths
 * - animated dashed Cross-Link arrows (paused when locked)
 * - auto-numbers, SUM roll-ups, inter-map deep link chips, and presentation dimming
 */
@Composable
fun CanvasViewport(
    layoutType: MapLayoutType,
    connectorStyle: ConnectorStyle = ConnectorStyle.CURVED,
    visibleNodes: List<NodeEntity>,
    links: List<NodeLinkEntity>,
    groups: List<NodeGroupEntity> = emptyList(),
    linkedNodeIds: Set<Long>,
    progressByNodeId: Map<Long, NodeProgress>,
    autoNumbering: Boolean = false,
    autoNumbers: Map<Long, String> = emptyMap(),
    showSumRollup: Boolean = false,
    sumRollups: Map<Long, NodeMathSummary> = emptyMap(),
    handDrawnStyle: Boolean = false,
    animatedConnectors: Boolean = false,
    isLayoutLocked: Boolean = false,
    isExploreMode: Boolean = false,
    nodeIdsWithChildren: Set<Long> = emptySet(),
    presentationFocusIds: Set<Long>? = null,
    hiddenCounts: Map<Long, Int>,
    selectedNodeIds: Set<Long>,
    isMultiSelectMode: Boolean,
    linkSourceNodeId: Long?,
    searchActive: Boolean,
    searchMatchIds: Set<Long>,
    highlightedNodeId: Long?,
    dragOffsetsDp: Map<Long, WorldPoint>,
    measuredSizesDp: Map<Long, WorldSizeDp>,
    panOffsetPx: Offset,
    scale: Float,
    viewportSize: IntSize,
    showDotGrid: Boolean = true,
    imageStorage: ImageAttachmentStorage,
    onViewportSizeChanged: (IntSize) -> Unit,
    onPanZoom: (panDelta: Offset, zoomFactor: Float, centroid: Offset) -> Unit,
    onUserCameraGesture: () -> Unit = {},
    onTapEmptyCanvas: () -> Unit,
    onDoubleTapEmptyCanvas: () -> Unit,
    onNodeMeasured: (Long, WorldSizeDp) -> Unit,
    onNodeTap: (Long) -> Unit,
    onNodeDoubleTap: (Long) -> Unit,
    onNodeLongPress: (Long) -> Unit,
    onNodeDragBy: (Long, Float, Float) -> Unit,
    onNodeDragEnd: (Long) -> Unit,
    onNodeDragCancel: () -> Unit,
    onExpandNode: (Long) -> Unit,
    onLinkClick: (NodeLinkEntity) -> Unit,
    onImageClick: (String) -> Unit,
    onInterMapLinkTap: ((Long, Long) -> Unit)? = null,
    onGroupLabelClick: ((NodeGroupEntity) -> Unit)? = null,
    ghostNodes: List<GhostNodeItem> = emptyList(),
    onAcceptGhostNode: (String) -> Unit = {},
    onDismissGhostNode: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val densityValue = LocalDensity.current.density
    val extras = MindFlowTheme.extras

    val latestOnPanZoom by rememberUpdatedState(onPanZoom)
    val latestOnUserCameraGesture by rememberUpdatedState(onUserCameraGesture)
    val latestOnTapEmpty by rememberUpdatedState(onTapEmptyCanvas)
    val latestOnDoubleTapEmpty by rememberUpdatedState(onDoubleTapEmptyCanvas)
    val latestOnLinkClick by rememberUpdatedState(onLinkClick)
    val latestIsLayoutLocked by rememberUpdatedState(isLayoutLocked)
    val latestIsExploreMode by rememberUpdatedState(isExploreMode)
    val latestIsLinkMode by rememberUpdatedState(linkSourceNodeId != null)
    val latestIsPresentationMode by rememberUpdatedState(presentationFocusIds != null)

    // Smooth animated dash offset for Cross-Link curves and dashed/dotted connectors (paused during Lock Layout)
    val dashPhase = if (
        animatedConnectors && !isLayoutLocked &&
        (links.isNotEmpty() || connectorStyle == ConnectorStyle.DASHED || connectorStyle == ConnectorStyle.DOTTED)
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "connector_flow")
        val phase by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 48f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dash_phase",
        )
        phase
    } else {
        0f
    }

    val viewportCenterPx = remember(viewportSize) {
        IntOffset(viewportSize.width / 2, viewportSize.height / 2)
    }

    val visibleById = remember(visibleNodes) { visibleNodes.associateBy { it.id } }

    var previousPositions by remember { mutableStateOf<Map<Long, WorldPoint>>(emptyMap()) }
    var targetPositions by remember { mutableStateOf<Map<Long, WorldPoint>>(emptyMap()) }
    val morphProgress = remember { Animatable(1f) }

    // Shared single-Animatable state for collapse/expand subtree enter & exit fades/scales
    var previousVisibleNodesMap by remember { mutableStateOf<Map<Long, NodeEntity>>(emptyMap()) }
    var exitingNodes by remember { mutableStateOf<Map<Long, NodeEntity>>(emptyMap()) }
    var enteringNodeIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var transitionAnchors by remember { mutableStateOf<Map<Long, WorldPoint>>(emptyMap()) }
    val transitionProgress = remember { Animatable(1f) }

    val nodePositionKey = remember(visibleNodes, layoutType) {
        visibleNodes.map { Triple(it.id, it.posX, it.posY) } to layoutType
    }

    LaunchedEffect(nodePositionKey) {
        val nextMap = visibleNodes.associate { it.id to WorldPoint(it.posX, it.posY) }
        val nextNodesMap = visibleNodes.associateBy { it.id }

        if (targetPositions.isEmpty()) {
            previousPositions = nextMap
            targetPositions = nextMap
            previousVisibleNodesMap = nextNodesMap
            exitingNodes = emptyMap()
            enteringNodeIds = emptySet()
            transitionAnchors = emptyMap()
            morphProgress.snapTo(1f)
            transitionProgress.snapTo(1f)
            return@LaunchedEffect
        }

        val addedIds = nextNodesMap.keys - previousVisibleNodesMap.keys
        val removedIds = previousVisibleNodesMap.keys - nextNodesMap.keys
        val hasEnterOrExit = (addedIds.isNotEmpty() || removedIds.isNotEmpty()) && dragOffsetsDp.isEmpty()

        val movedNodes = nextMap.count { (id, pos) ->
            val old = targetPositions[id] ?: return@count false
            abs(pos.x - old.x) > 4f || abs(pos.y - old.y) > 4f
        }
        val shouldMorph = (movedNodes >= 2 || hasEnterOrExit) && dragOffsetsDp.isEmpty()

        fun nearestAncestorPoint(
            node: NodeEntity,
            lookup: Map<Long, NodeEntity>,
            fallbackMap: Map<Long, WorldPoint>,
        ): WorldPoint {
            val visited = mutableSetOf<Long>()
            var pid = node.parentId
            while (pid != null && visited.add(pid)) {
                fallbackMap[pid]?.let { return it }
                pid = lookup[pid]?.parentId
            }
            return WorldPoint(node.posX, node.posY)
        }

        val startSnapshot = targetPositions.mapValues { (id, fallback) ->
            val p = previousPositions[id] ?: fallback
            val t = morphProgress.value
            WorldPoint(
                x = p.x + (fallback.x - p.x) * t,
                y = p.y + (fallback.y - p.y) * t,
            )
        }
        previousPositions = startSnapshot
        targetPositions = nextMap

        if (hasEnterOrExit) {
            val newExiting = removedIds.mapNotNull { id ->
                val oldNode = previousVisibleNodesMap[id] ?: return@mapNotNull null
                id to oldNode
            }.toMap()
            val anchors = mutableMapOf<Long, WorldPoint>()
            newExiting.forEach { (id, oldNode) ->
                anchors[id] = nearestAncestorPoint(oldNode, previousVisibleNodesMap, nextMap)
            }
            addedIds.forEach { id ->
                val newNode = nextNodesMap[id] ?: return@forEach
                anchors[id] = nearestAncestorPoint(newNode, nextNodesMap, startSnapshot.ifEmpty { nextMap })
            }
            exitingNodes = newExiting
            enteringNodeIds = addedIds
            transitionAnchors = anchors
            transitionProgress.snapTo(0f)
        } else {
            exitingNodes = emptyMap()
            enteringNodeIds = emptySet()
            transitionAnchors = emptyMap()
            transitionProgress.snapTo(1f)
        }

        previousVisibleNodesMap = nextNodesMap

        if (shouldMorph) {
            morphProgress.snapTo(0f)
            if (hasEnterOrExit) {
                morphProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 290, easing = FastOutSlowInEasing),
                ) {
                    // Drive transitionProgress strictly in lockstep on the same frame clock
                }
            } else {
                morphProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                )
            }
            if (hasEnterOrExit) {
                transitionProgress.snapTo(1f)
                exitingNodes = emptyMap()
                enteringNodeIds = emptySet()
                transitionAnchors = emptyMap()
            }
        } else {
            morphProgress.snapTo(1f)
            transitionProgress.snapTo(1f)
            exitingNodes = emptyMap()
            enteringNodeIds = emptySet()
            transitionAnchors = emptyMap()
        }
    }

    val isTransitionActive = morphProgress.value < 1f || exitingNodes.isNotEmpty() || enteringNodeIds.isNotEmpty()
    val sharedTransitionT = if (exitingNodes.isNotEmpty() || enteringNodeIds.isNotEmpty()) {
        morphProgress.value.coerceIn(0f, 1f)
    } else {
        1f
    }

    val renderNodes: List<NodeEntity> = remember(visibleNodes, exitingNodes) {
        if (exitingNodes.isEmpty()) visibleNodes
        else visibleNodes + exitingNodes.values
    }
    val renderById = remember(renderNodes) { renderNodes.associateBy { it.id } }

    fun animatedWorldPosition(node: NodeEntity): WorldPoint {
        val t = morphProgress.value
        val base = when {
            node.id in exitingNodes -> {
                val anchor = transitionAnchors[node.id] ?: WorldPoint(node.posX, node.posY)
                val from = previousPositions[node.id] ?: WorldPoint(node.posX, node.posY)
                WorldPoint(
                    x = from.x + (anchor.x - from.x) * t,
                    y = from.y + (anchor.y - from.y) * t,
                )
            }
            node.id in enteringNodeIds && t < 1f -> {
                val anchor = transitionAnchors[node.id] ?: WorldPoint(node.posX, node.posY)
                WorldPoint(
                    x = anchor.x + (node.posX - anchor.x) * t,
                    y = anchor.y + (node.posY - anchor.y) * t,
                )
            }
            t < 1f -> {
                val from = previousPositions[node.id] ?: WorldPoint(node.posX, node.posY)
                WorldPoint(
                    x = from.x + (node.posX - from.x) * t,
                    y = from.y + (node.posY - from.y) * t,
                )
            }
            else -> WorldPoint(node.posX, node.posY)
        }
        val drag = dragOffsetsDp[node.id] ?: return base
        return WorldPoint(base.x + drag.x, base.y + drag.y)
    }

    fun nodeTransitionAlpha(nodeId: Long): Float = when {
        nodeId in exitingNodes -> (1f - sharedTransitionT).coerceIn(0f, 1f)
        nodeId in enteringNodeIds -> sharedTransitionT.coerceIn(0f, 1f)
        else -> 1f
    }

    fun nodeTransitionScale(nodeId: Long): Float = when {
        nodeId in exitingNodes -> 1f - 0.28f * sharedTransitionT
        nodeId in enteringNodeIds -> 0.72f + 0.28f * sharedTransitionT
        else -> 1f
    }

    data class ComputedLinkRender(
        val link: NodeLinkEntity,
        val start: Offset,
        val control: Offset,
        val end: Offset,
        val labelAnchor: Offset,
    )

    data class ComputedGroupBox(
        val group: NodeGroupEntity,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    )

    val centerX = viewportSize.width / 2f + panOffsetPx.x
    val centerY = viewportSize.height / 2f + panOffsetPx.y
    val toScreen: (Float, Float) -> Offset = { wx, wy ->
        Offset(
            x = centerX + wx * densityValue * scale,
            y = centerY + wy * densityValue * scale,
        )
    }

    val linkPillSizes = remember { mutableStateMapOf<Long, IntSize>() }

    val linkRenders = remember(
        links, renderNodes, renderById, measuredSizesDp, panOffsetPx, scale, viewportSize, morphProgress.value, dragOffsetsDp, exitingNodes, enteringNodeIds
    ) {
        val skipOverlapScoring = isTransitionActive
        val nodeRects = if (skipOverlapScoring) emptyList() else renderNodes.map { node ->
            val nodePaddingPx = 12f * densityValue * scale
            val pos = animatedWorldPosition(node)
            val sz = NodeGeometry.resolveNodeSize(node, measuredSizesDp)
            val c = toScreen(pos.x, pos.y)
            val hw = (sz.widthDp * densityValue * scale) / 2f + nodePaddingPx
            val hh = (sz.heightDp * densityValue * scale) / 2f + nodePaddingPx
            FloatArray(4).apply {
                this[0] = c.x - hw
                this[1] = c.y - hh
                this[2] = c.x + hw
                this[3] = c.y + hh
            }
        }

        fun overlapArea(cx: Float, cy: Float, hw: Float, hh: Float): Float {
            val l = cx - hw
            val t = cy - hh
            val r = cx + hw
            val b = cy + hh
            var total = 0f
            for (nr in nodeRects) {
                val ox = (minOf(r, nr[2]) - maxOf(l, nr[0])).coerceAtLeast(0f)
                val oy = (minOf(b, nr[3]) - maxOf(t, nr[1])).coerceAtLeast(0f)
                total += ox * oy
            }
            return total
        }

        links.mapNotNull { link ->
            val from = renderById[link.fromNodeId] ?: return@mapNotNull null
            val to = renderById[link.toNodeId] ?: return@mapNotNull null
            val fromPos = animatedWorldPosition(from)
            val toPos = animatedWorldPosition(to)
            val fromSize = NodeGeometry.resolveNodeSize(from, measuredSizesDp)
            val toSize = NodeGeometry.resolveNodeSize(to, measuredSizesDp)

            val pFromCenter = toScreen(fromPos.x, fromPos.y)
            val pTargetCenter = toScreen(toPos.x, toPos.y)
            val curve = CrossLinkGeometry.computeCurve(
                fromCenter = pFromCenter,
                fromWidth = fromSize.widthDp * densityValue * scale,
                fromHeight = fromSize.heightDp * densityValue * scale,
                fromShape = NodeShape.fromKey(from.shape),
                toCenter = pTargetCenter,
                toWidth = toSize.widthDp * densityValue * scale,
                toHeight = toSize.heightDp * densityValue * scale,
                toShape = NodeShape.fromKey(to.shape),
                scale = scale,
            )
            val pStart = curve.start
            val control = curve.control
            val end = curve.end
            val nx = curve.normal.x
            val ny = curve.normal.y

            fun quadPt(t: Float): Offset = CrossLinkGeometry.evalQuadratic(pStart, control, end, t)

            var bestAnchor = quadPt(0.5f)
            if (!skipOverlapScoring) {
                // Pick a clean non-overlapping label anchor offset away from node boxes
                val pillHalfW = if (link.label.isNotBlank()) {
                    val measuredW = linkPillSizes[link.id]?.width?.toFloat()
                    if (measuredW != null && measuredW > 0f) measuredW / 2f
                    else (link.label.length * 3.4f + 12f) * densityValue
                } else {
                    12f * densityValue
                }
                val pillHalfH = if (link.label.isNotBlank()) {
                    val measuredH = linkPillSizes[link.id]?.height?.toFloat()
                    if (measuredH != null && measuredH > 0f) measuredH / 2f
                    else 12f * densityValue
                } else {
                    12f * densityValue
                }

                val candidates = listOf(
                    0.50f to 16f,
                    0.50f to -16f,
                    0.50f to 30f,
                    0.50f to -30f,
                    0.38f to 22f,
                    0.62f to 22f,
                    0.38f to -22f,
                    0.62f to -22f,
                    0.50f to 46f,
                    0.50f to -46f,
                    0.50f to 62f,
                    0.50f to -62f,
                    0.50f to 0f,
                )
                var bestScore = Float.MAX_VALUE
                for ((t, nOffDp) in candidates) {
                    val basePt = quadPt(t)
                    val cand = Offset(
                        x = basePt.x + nx * nOffDp * densityValue,
                        y = basePt.y + ny * nOffDp * densityValue,
                    )
                    val score = overlapArea(cand.x, cand.y, pillHalfW, pillHalfH)
                    if (score == 0f) {
                        bestAnchor = cand
                        break
                    }
                    if (score < bestScore) {
                        bestScore = score
                        bestAnchor = cand
                    }
                }
            }

            ComputedLinkRender(
                link = link,
                start = pStart,
                control = control,
                end = end,
                labelAnchor = bestAnchor,
            )
        }
    }

    val groupBoxes = remember(
        groups, visibleById, measuredSizesDp, panOffsetPx, scale, viewportSize, morphProgress.value, dragOffsetsDp
    ) {
        groups.mapNotNull { group ->
            val memberNodes = NodeGroupIdsCodec.decode(group.memberNodeIdsJson)
                .mapNotNull { visibleById[it] }
            if (memberNodes.isEmpty()) return@mapNotNull null

            val padPx = 18f * densityValue * scale
            var minL = Float.MAX_VALUE
            var minT = Float.MAX_VALUE
            var maxR = -Float.MAX_VALUE
            var maxB = -Float.MAX_VALUE
            memberNodes.forEach { n ->
                val p = animatedWorldPosition(n)
                val sz = NodeGeometry.resolveNodeSize(n, measuredSizesDp)
                val center = toScreen(p.x, p.y)
                val hw = (sz.widthDp * densityValue * scale) / 2f
                val hh = (sz.heightDp * densityValue * scale) / 2f
                minL = minOf(minL, center.x - hw)
                minT = minOf(minT, center.y - hh)
                maxR = maxOf(maxR, center.x + hw)
                maxB = maxOf(maxB, center.y + hh)
            }
            ComputedGroupBox(
                group = group,
                left = minL - padPx,
                top = minT - padPx,
                right = maxR + padPx,
                bottom = maxB + padPx,
            )
        }
    }

    // Viewport culling bounds (keeps 60 FPS on large maps by skipping off-screen node cards)
    val cullMarginPx = 280f * densityValue
    val culledRenderNodes = remember(
        renderNodes, viewportSize, panOffsetPx, scale, morphProgress.value, dragOffsetsDp, selectedNodeIds, highlightedNodeId
    ) {
        if (viewportSize.width == 0 || viewportSize.height == 0 || renderNodes.size <= 35) {
            renderNodes
        } else {
            renderNodes.filter { node ->
                if (node.id in selectedNodeIds || node.id == highlightedNodeId || node.id in exitingNodes || node.id in enteringNodeIds) {
                    return@filter true
                }
                val pos = animatedWorldPosition(node)
                val sc = toScreen(pos.x, pos.y)
                sc.x >= -cullMarginPx && sc.x <= viewportSize.width + cullMarginPx &&
                    sc.y >= -cullMarginPx && sc.y <= viewportSize.height + cullMarginPx
            }
        }
    }

    val childrenByParent = remember(renderNodes) { renderNodes.groupBy { it.parentId } }

    val latestLinkRenders by rememberUpdatedState(linkRenders)
    val linkHitThresholdPx = 18.dp.value * densityValue

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(extras.canvasBackground)
            .onSizeChanged(onViewportSizeChanged)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        if (!latestIsLayoutLocked && !latestIsExploreMode && !latestIsLinkMode && !latestIsPresentationMode) {
                            val hit = latestLinkRenders.firstOrNull { item ->
                                CrossLinkGeometry.distanceToQuadratic(
                                    tap = tapOffset,
                                    start = item.start,
                                    control = item.control,
                                    end = item.end,
                                ) <= linkHitThresholdPx
                            }
                            if (hit != null) {
                                latestOnLinkClick(hit.link)
                                return@detectTapGestures
                            }
                        }
                        latestOnTapEmpty()
                    },
                    onDoubleTap = { latestOnDoubleTapEmpty() },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pastTouchSlop = false
                    val touchSlop = viewConfiguration.touchSlop
                    var totalPan = Offset.Zero

                    do {
                        val event = awaitPointerEvent()
                        val canceled = event.changes.any { it.isConsumed }
                        if (!canceled) {
                            val pointerCount = event.changes.count { it.pressed }
                            val zoomChange = if (pointerCount >= 2) event.calculateZoom() else 1f
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)

                            if (!pastTouchSlop) {
                                totalPan += panChange
                                val zoomTriggered = pointerCount >= 2 && abs(zoomChange - 1f) > 0.015f
                                if (zoomTriggered || totalPan.getDistance() > touchSlop) {
                                    pastTouchSlop = true
                                    latestOnUserCameraGesture()
                                }
                            }

                            if (pastTouchSlop && (panChange != Offset.Zero || zoomChange != 1f)) {
                                latestOnPanZoom(panChange, zoomChange, centroid)
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .testTag("mindmap_canvas_viewport"),
    ) {
        // Layer 0: Cached dot-grid backdrop via drawWithCache
        if (showDotGrid) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val dotColor = extras.dotGridColor.copy(alpha = if (extras.isDark) 0.72f else 0.85f)
                        val baseStepPx = 28.dp.toPx()
                        var step = baseStepPx * scale
                        while (step < 18.dp.toPx()) step *= 2f
                        while (step > 64.dp.toPx()) step /= 2f
                        val dotRadius = 1.35.dp.toPx() * scale.coerceIn(0.75f, 1.35f)
                        val startX = ((centerX % step) + step) % step
                        val startY = ((centerY % step) + step) % step

                        onDrawBehind {
                            var y = startY
                            while (y < size.height) {
                                var x = startX
                                while (x < size.width) {
                                    drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                        }
                    }
            )
        }

        // Layer 1: Visual Group Boundaries / Braces + Tree Branches + Animated Cross-Links
        Canvas(modifier = Modifier.fillMaxSize()) {
            val viewL = -cullMarginPx
            val viewT = -cullMarginPx
            val viewR = size.width + cullMarginPx
            val viewB = size.height + cullMarginPx

            fun rectIntersectsViewport(l: Float, t: Float, r: Float, b: Float): Boolean {
                return r >= viewL && l <= viewR && b >= viewT && t <= viewB
            }

            // 1a. Visual Group overlays (Boundary boxes & Summary braces behind nodes)
            for (gb in groupBoxes) {
                if (!rectIntersectsViewport(gb.left, gb.top, gb.right, gb.bottom)) continue
                val gColor = NodePalette.parseColor(gb.group.colorHex, Color(0xFF6366F1))
                val gType = NodeGroupType.fromKey(gb.group.type)
                val gStyle = NodeGroupStyle.fromKey(gb.group.style)
                val w = (gb.right - gb.left).coerceAtLeast(16f)
                val h = (gb.bottom - gb.top).coerceAtLeast(16f)

                when (gType) {
                    NodeGroupType.BOUNDARY -> {
                        val radius = 16.dp.toPx() * scale
                        val effect = if (gStyle == NodeGroupStyle.DASHED) {
                            PathEffect.dashPathEffect(floatArrayOf(12f * scale, 8f * scale), 0f)
                        } else null
                        drawRoundRect(
                            color = gColor.copy(alpha = if (extras.isDark) 0.11f else 0.08f),
                            topLeft = Offset(gb.left, gb.top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                        drawRoundRect(
                            color = gColor.copy(alpha = 0.72f),
                            topLeft = Offset(gb.left, gb.top),
                            size = Size(w, h),
                            cornerRadius = CornerRadius(radius, radius),
                            style = Stroke(width = (2.dp.toPx() * scale).coerceIn(1.2f, 4f), pathEffect = effect),
                        )
                    }

                    NodeGroupType.SUMMARY -> {
                        // Curly brace along the right edge of the enclosed group
                        val bx = gb.right + 8.dp.toPx() * scale
                        val midY = (gb.top + gb.bottom) / 2f
                        val curl = (12.dp.toPx() * scale).coerceAtMost(h * 0.25f)
                        val bracePath = Path().apply {
                            moveTo(bx - curl * 0.5f, gb.top)
                            quadraticTo(bx + curl * 0.3f, gb.top, bx + curl * 0.3f, gb.top + curl)
                            lineTo(bx + curl * 0.3f, midY - curl)
                            quadraticTo(bx + curl * 0.3f, midY, bx + curl * 1.15f, midY)
                            quadraticTo(bx + curl * 0.3f, midY, bx + curl * 0.3f, midY + curl)
                            lineTo(bx + curl * 0.3f, gb.bottom - curl)
                            quadraticTo(bx + curl * 0.3f, gb.bottom, bx - curl * 0.5f, gb.bottom)
                        }
                        drawPath(
                            path = bracePath,
                            color = gColor.copy(alpha = 0.9f),
                            style = Stroke(
                                width = (2.4.dp.toPx() * scale).coerceIn(1.4f, 5f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )
                    }

                    NodeGroupType.CALLOUT -> {
                        // Crisp speech-bubble pointer tail anchored from the bubble down to the node's top edge
                        val targetX = (gb.left + gb.right) / 2f
                        val targetY = gb.top + 10.dp.toPx() * scale
                        val bubbleBottomY = gb.top - 12.dp.toPx() * scale
                        val tailHalfW = (7.dp.toPx() * scale).coerceIn(4f, 14f)
                        val pointerPath = Path().apply {
                            moveTo(targetX - tailHalfW, bubbleBottomY)
                            lineTo(targetX, targetY)
                            lineTo(targetX + tailHalfW, bubbleBottomY)
                            close()
                        }
                        drawPath(
                            path = pointerPath,
                            color = gColor.copy(alpha = 0.94f),
                        )
                    }
                }
            }

            // 1b. Tree branches (or BRACE_MAP curly braces)
            val branchWidth = (2.8.dp.toPx() * scale).coerceIn(1.4f, 8f)
            val spineWidth = (3.8.dp.toPx() * scale).coerceIn(2f, 10f)
            val glowWidth = (7.dp.toPx() * scale).coerceIn(3f, 18f)
            val minCurveHandle = 36.dp.toPx() * scale

            if (layoutType == MapLayoutType.BRACE_MAP) {
                for ((parentId, kids) in childrenByParent) {
                    if (parentId == null || kids.isEmpty()) continue
                    val parent = renderById[parentId] ?: continue
                    val pPos = animatedWorldPosition(parent)
                    val pSize = NodeGeometry.resolveNodeSize(parent, measuredSizesDp)
                    val pEdge = toScreen(pPos.x + pSize.widthDp / 2f, pPos.y)
                    val firstChild = kids.minByOrNull { animatedWorldPosition(it).y } ?: continue
                    val lastChild = kids.maxByOrNull { animatedWorldPosition(it).y } ?: continue
                    val firstY = toScreen(0f, animatedWorldPosition(firstChild).y).y
                    val lastY = toScreen(0f, animatedWorldPosition(lastChild).y).y
                    val braceX = pEdge.x + 22.dp.toPx() * scale
                    val braceColor = NodePalette.parseColor(firstChild.colorHex, Color(0xFF7C9BFF))
                    val braceAlpha = minOf(nodeTransitionAlpha(parentId), kids.maxOf { nodeTransitionAlpha(it.id) }) * 0.9f

                    val bracePath = Path().apply {
                        val span = (lastY - firstY).coerceAtLeast(1f)
                        val r = (12.dp.toPx() * scale).coerceAtMost(span * 0.25f)
                        val midY = (firstY + lastY) / 2f
                        moveTo(pEdge.x, pEdge.y)
                        lineTo(braceX - r * 0.4f, midY)
                        if (kids.size > 1) {
                            moveTo(braceX + r * 0.6f, firstY)
                            quadraticTo(braceX, firstY, braceX, firstY + r)
                            lineTo(braceX, midY - r)
                            quadraticTo(braceX, midY, braceX - r * 0.5f, midY)
                            quadraticTo(braceX, midY, braceX, midY + r)
                            lineTo(braceX, lastY - r)
                            quadraticTo(braceX, lastY, braceX + r * 0.6f, lastY)
                        }
                    }
                    drawPath(
                        path = bracePath,
                        color = braceColor.copy(alpha = braceAlpha),
                        style = Stroke(width = branchWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    for (kid in kids) {
                        val kPos = animatedWorldPosition(kid)
                        val kSize = NodeGeometry.resolveNodeSize(kid, measuredSizesDp)
                        val kLeft = toScreen(kPos.x - kSize.widthDp / 2f, kPos.y)
                        val kColor = NodePalette.parseColor(kid.colorHex, braceColor)
                        val kAlpha = minOf(nodeTransitionAlpha(parentId), nodeTransitionAlpha(kid.id)) * 0.85f
                        drawLine(
                            color = kColor.copy(alpha = kAlpha),
                            start = Offset(braceX + (if (kids.size > 1) 4.dp.toPx() * scale else 0f), kLeft.y),
                            end = kLeft,
                            strokeWidth = branchWidth * 0.85f,
                            cap = StrokeCap.Round,
                        )
                    }
                }
            } else {
                for (child in renderNodes) {
                    val parentId = child.parentId ?: continue
                    val parent = renderById[parentId] ?: continue

                    val pPos = animatedWorldPosition(parent)
                    val cPos = animatedWorldPosition(child)
                    val pSize = NodeGeometry.resolveNodeSize(parent, measuredSizesDp)
                    val cSize = NodeGeometry.resolveNodeSize(child, measuredSizesDp)

                    val spec = BezierAnchorHelper.computeConnection(
                        layoutType = layoutType,
                        parent = parent,
                        parentPos = pPos,
                        parentSizeDp = pSize,
                        child = child,
                        childPos = cPos,
                        childSizeDp = cSize,
                        toScreen = toScreen,
                        minHandlePx = minCurveHandle,
                    )

                    val segL = minOf(spec.start.x, spec.end.x, spec.cp1.x, spec.cp2.x)
                    val segT = minOf(spec.start.y, spec.end.y, spec.cp1.y, spec.cp2.y)
                    val segR = maxOf(spec.start.x, spec.end.x, spec.cp1.x, spec.cp2.x)
                    val segB = maxOf(spec.start.y, spec.end.y, spec.cp1.y, spec.cp2.y)
                    if (!rectIntersectsViewport(segL, segT, segR, segB)) continue

                    val branchColor = NodePalette.parseColor(child.colorHex, Color(0xFF7C9BFF))
                    val strokeW = if (spec.isStraightSpine) spineWidth else branchWidth
                    val isDimmedBranch = presentationFocusIds != null &&
                        (child.id !in presentationFocusIds || parent.id !in presentationFocusIds)
                    val animFade = minOf(nodeTransitionAlpha(parentId), nodeTransitionAlpha(child.id))
                    val branchAlpha = (if (isDimmedBranch) 0.16f else if (extras.isDark) 0.92f else 0.88f) * animFade

                    if (connectorStyle == ConnectorStyle.TAPERED && !spec.isStraightSpine && !handDrawnStyle) {
                        val poly = ConnectorPathBuilder.taperedPolygonPoints(
                            start = spec.start,
                            cp1 = spec.cp1,
                            cp2 = spec.cp2,
                            end = spec.end,
                            startHalfWidth = (5.5f * densityValue * scale * 0.65f).coerceIn(2.6f, 11f),
                            endHalfWidth = (1.3f * densityValue * scale * 0.65f).coerceIn(0.8f, 3.5f),
                            segments = 18,
                        )
                        val taperPath = Path().apply {
                            poly.forEachIndexed { idx, p ->
                                if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                            }
                            close()
                        }
                        if (extras.isDark && !isDimmedBranch) {
                            drawPath(
                                path = taperPath,
                                color = branchColor.copy(alpha = 0.14f),
                                style = Stroke(width = 4.dp.toPx() * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                        drawPath(
                            path = taperPath,
                            color = branchColor.copy(alpha = branchAlpha),
                        )
                    } else {
                        val path = when {
                            handDrawnStyle -> buildSketchyBranchPath(
                                spec.start,
                                spec.cp1,
                                spec.cp2,
                                spec.end,
                                child.id,
                                wobblePx = 4.2f * scale,
                            )
                            connectorStyle == ConnectorStyle.ORTHOGONAL && !spec.isStraightSpine -> {
                                val preferVertical = ConnectorPathBuilder.isPreferVertical(layoutType, spec.start, spec.end)
                                val pts = ConnectorPathBuilder.orthogonalPoints(spec.start, spec.end, preferVertical)
                                Path().apply {
                                    if (pts.size == 4) {
                                        val p0 = pts[0]
                                        val p1 = pts[1]
                                        val p2 = pts[2]
                                        val p3 = pts[3]
                                        val r = minOf(
                                            10.dp.toPx() * scale,
                                            hypot(p1.x - p0.x, p1.y - p0.y) * 0.45f,
                                            hypot(p2.x - p1.x, p2.y - p1.y) * 0.45f,
                                            hypot(p3.x - p2.x, p3.y - p2.y) * 0.45f,
                                        ).coerceAtLeast(1f)
                                        val pre1 = ConnectorPathBuilder.moveToward(p1, p0, r)
                                        val post1 = ConnectorPathBuilder.moveToward(p1, p2, r)
                                        val pre2 = ConnectorPathBuilder.moveToward(p2, p1, r)
                                        val post2 = ConnectorPathBuilder.moveToward(p2, p3, r)
                                        moveTo(p0.x, p0.y)
                                        lineTo(pre1.x, pre1.y)
                                        quadraticTo(p1.x, p1.y, post1.x, post1.y)
                                        lineTo(pre2.x, pre2.y)
                                        quadraticTo(p2.x, p2.y, post2.x, post2.y)
                                        lineTo(p3.x, p3.y)
                                    } else {
                                        moveTo(spec.start.x, spec.start.y)
                                        lineTo(spec.end.x, spec.end.y)
                                    }
                                }
                            }
                            else -> Path().apply {
                                moveTo(spec.start.x, spec.start.y)
                                if (spec.isStraightSpine) {
                                    lineTo(spec.end.x, spec.end.y)
                                } else {
                                    cubicTo(spec.cp1.x, spec.cp1.y, spec.cp2.x, spec.cp2.y, spec.end.x, spec.end.y)
                                }
                            }
                        }

                        val connectorEffect = when (connectorStyle) {
                            ConnectorStyle.DASHED -> PathEffect.dashPathEffect(
                                floatArrayOf(12f * scale, 8f * scale),
                                if (animatedConnectors && !isLayoutLocked) -dashPhase * scale else 0f,
                            )
                            ConnectorStyle.DOTTED -> PathEffect.dashPathEffect(
                                floatArrayOf(2.5f * scale, 8f * scale),
                                if (animatedConnectors && !isLayoutLocked) -dashPhase * scale else 0f,
                            )
                            else -> null
                        }

                        if (extras.isDark && !isDimmedBranch) {
                            drawPath(
                                path = path,
                                color = branchColor.copy(alpha = 0.14f),
                                style = Stroke(width = glowWidth, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = connectorEffect),
                            )
                        }
                        drawPath(
                            path = path,
                            color = branchColor.copy(alpha = branchAlpha),
                            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = connectorEffect),
                        )
                    }
                }
            }

            // 1c. Relationship Cross-Links (distinct arched Bezier arrows, optionally animated)
            val linkStrokePx = (2.3.dp.toPx() * scale).coerceIn(1.5f, 6f)
            val arrowLen = (11.dp.toPx() * scale).coerceIn(7f, 20f)
            val arrowSpread = 0.48f

            for (item in linkRenders) {
                val ll = minOf(item.start.x, item.end.x, item.control.x)
                val lt = minOf(item.start.y, item.end.y, item.control.y)
                val lr = maxOf(item.start.x, item.end.x, item.control.x)
                val lb = maxOf(item.start.y, item.end.y, item.control.y)
                if (!rectIntersectsViewport(ll, lt, lr, lb)) continue
                val linkColor = NodePalette.parseColor(item.link.colorHex, Color(0xFF38BDF8))
                val linkFade = minOf(
                    nodeTransitionAlpha(item.link.fromNodeId),
                    nodeTransitionAlpha(item.link.toNodeId),
                )
                val effect = when (LinkLineStyle.fromKey(item.link.lineStyle)) {
                    LinkLineStyle.SOLID -> if (animatedConnectors && !isLayoutLocked) {
                        PathEffect.dashPathEffect(floatArrayOf(18f * scale, 10f * scale), -dashPhase * scale)
                    } else null
                    LinkLineStyle.DASHED -> PathEffect.dashPathEffect(
                        floatArrayOf(14f * scale, 10f * scale),
                        if (animatedConnectors && !isLayoutLocked) -dashPhase * scale else 0f,
                    )
                    LinkLineStyle.DOTTED -> PathEffect.dashPathEffect(
                        floatArrayOf(3f * scale, 10f * scale),
                        if (animatedConnectors && !isLayoutLocked) -dashPhase * scale else 0f,
                    )
                }
                val linkPath = Path().apply {
                    moveTo(item.start.x, item.start.y)
                    quadraticTo(item.control.x, item.control.y, item.end.x, item.end.y)
                }
                drawPath(
                    path = linkPath,
                    color = linkColor.copy(alpha = 0.92f * linkFade),
                    style = Stroke(width = linkStrokePx, cap = StrokeCap.Round, pathEffect = effect),
                )

                val arrowMode = LinkArrowMode.fromKey(item.link.arrowMode)
                if (arrowMode == LinkArrowMode.ONE_WAY || arrowMode == LinkArrowMode.TWO_WAY) {
                    val endArrow = CrossLinkGeometry.arrowhead(item.control, item.end, arrowLen, arrowSpread)
                    val arrowPath = Path().apply {
                        moveTo(endArrow.tip.x, endArrow.tip.y)
                        lineTo(endArrow.wing1.x, endArrow.wing1.y)
                        lineTo(endArrow.wing2.x, endArrow.wing2.y)
                        close()
                    }
                    drawPath(path = arrowPath, color = linkColor.copy(alpha = linkFade))
                }
                if (arrowMode == LinkArrowMode.TWO_WAY) {
                    val startArrow = CrossLinkGeometry.arrowhead(item.control, item.start, arrowLen, arrowSpread)
                    val startArrowPath = Path().apply {
                        moveTo(startArrow.tip.x, startArrow.tip.y)
                        lineTo(startArrow.wing1.x, startArrow.wing1.y)
                        lineTo(startArrow.wing2.x, startArrow.wing2.y)
                        close()
                    }
                    drawPath(path = startArrowPath, color = linkColor.copy(alpha = linkFade))
                }
            }

            // 1d. Ghost Node dashed semi-transparent connectors (AI suggestions)
            if (ghostNodes.isNotEmpty()) {
                val ghostDash = PathEffect.dashPathEffect(floatArrayOf(10f * scale, 8f * scale), 0f)
                val ghostStrokeW = (2.dp.toPx() * scale).coerceIn(1.2f, 4.5f)
                for (ghost in ghostNodes) {
                    val parent = visibleById[ghost.parentId] ?: continue
                    val pPos = animatedWorldPosition(parent)
                    val pScreen = toScreen(pPos.x, pPos.y)
                    val gScreen = toScreen(ghost.posX, ghost.posY)
                    val midX = (pScreen.x + gScreen.x) / 2f
                    val ghostPath = Path().apply {
                        moveTo(pScreen.x, pScreen.y)
                        cubicTo(midX, pScreen.y, midX, gScreen.y, gScreen.x, gScreen.y)
                    }
                    val gColor = NodePalette.parseColor(ghost.colorHex, Color(0xFF6366F1))
                    drawPath(
                        path = ghostPath,
                        color = gColor.copy(alpha = 0.58f),
                        style = Stroke(
                            width = ghostStrokeW,
                            cap = StrokeCap.Round,
                            pathEffect = ghostDash,
                        ),
                    )
                }
            }
        }

        // Layer 1.5: Visual Group Labels (BOUNDARY pill, SUMMARY note, CALLOUT speech bubble)
        for (gb in groupBoxes) {
            val gColor = NodePalette.parseColor(gb.group.colorHex, Color(0xFF6366F1))
            val gType = NodeGroupType.fromKey(gb.group.type)
            val labelText = gb.group.label.trim()
            if (labelText.isEmpty() && gType != NodeGroupType.CALLOUT) continue

            val posX: Float
            val posY: Float
            when (gType) {
                NodeGroupType.BOUNDARY -> {
                    posX = gb.left + 8f
                    posY = gb.top - 12f
                }
                NodeGroupType.SUMMARY -> {
                    posX = gb.right + 28f * scale
                    posY = (gb.top + gb.bottom) / 2f - 12f
                }
                NodeGroupType.CALLOUT -> {
                    posX = (gb.left + gb.right) / 2f - 54f
                    posY = gb.top - 42f * scale
                }
            }

            androidx.compose.runtime.key("group_label_${gb.group.id}") {
                val clickModifier = if (onGroupLabelClick != null && !isLayoutLocked && !isExploreMode) {
                    Modifier.clickable { onGroupLabelClick(gb.group) }
                } else {
                    Modifier
                }
                Surface(
                    shape = if (gType == NodeGroupType.CALLOUT) RoundedCornerShape(14.dp) else CircleShape,
                    color = gColor.copy(alpha = 0.94f),
                    border = if (gType == NodeGroupType.CALLOUT) {
                        BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                    } else null,
                    shadowElevation = if (gType == NodeGroupType.CALLOUT) 6.dp else 4.dp,
                    modifier = Modifier
                        .zIndex(4f)
                        .offset { IntOffset(posX.roundToInt(), posY.roundToInt()) }
                        .then(clickModifier)
                        .testTag("group_label_${gb.group.id}"),
                ) {
                    Text(
                        text = labelText.ifBlank { gType.label },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = Color.White,
                        maxLines = 2,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Layer 2: Interactive Node Cards (viewport-culled for 60 FPS, incl. transient exiting nodes)
        for (node in culledRenderNodes) {
            val worldPos = animatedWorldPosition(node)
            val isMatch = node.id in searchMatchIds
            val isDimmedPres = presentationFocusIds != null && node.id !in presentationFocusIds
            val isExiting = node.id in exitingNodes
            val tAlpha = nodeTransitionAlpha(node.id)
            val tScale = nodeTransitionScale(node.id)

            androidx.compose.runtime.key(node.id) {
                MindMapNodeCard(
                    node = node,
                    worldPosition = worldPos,
                    viewportCenterPx = viewportCenterPx,
                    panOffsetPx = panOffsetPx,
                    scale = scale,
                    isSelected = !isExiting && node.id in selectedNodeIds,
                    isMultiSelectMode = isMultiSelectMode,
                    isLinkSource = node.id == linkSourceNodeId,
                    isSearchHighlighted = node.id == highlightedNodeId || (searchActive && isMatch && highlightedNodeId == null),
                    isDimmedBySearch = searchActive && !isMatch,
                    isDimmedByPresentation = isDimmedPres,
                    hasCrossLink = node.id in linkedNodeIds,
                    progress = progressByNodeId[node.id] ?: NodeProgress(0, 0, 0, 0),
                    autoNumber = if (autoNumbering) autoNumbers[node.id] else null,
                    sumSummary = if (showSumRollup) sumRollups[node.id] else null,
                    handDrawnStyle = handDrawnStyle,
                    isLayoutLocked = isLayoutLocked,
                    isExploreMode = isExploreMode,
                    hasChildren = node.id in nodeIdsWithChildren,
                    hiddenDescendantCount = hiddenCounts[node.id] ?: 0,
                    transitionAlpha = tAlpha,
                    transitionScale = tScale,
                    imageStorage = imageStorage,
                    onMeasuredSizeDp = { sizeDp -> if (!isExiting) onNodeMeasured(node.id, sizeDp) },
                    onTap = { if (!isExiting) onNodeTap(node.id) },
                    onDoubleTap = { if (!isExiting) onNodeDoubleTap(node.id) },
                    onLongPress = { if (!isExiting) onNodeLongPress(node.id) },
                    onDragByWorldDp = { dx, dy -> if (!isExiting) onNodeDragBy(node.id, dx, dy) },
                    onDragEnd = { if (!isExiting) onNodeDragEnd(node.id) },
                    onDragCancel = { if (!isExiting) onNodeDragCancel() },
                    onExpandBadgeClick = { if (!isExiting) onExpandNode(node.id) },
                    onImageClick = onImageClick,
                    onInterMapLinkTap = if (isExploreMode) null else onInterMapLinkTap,
                )
            }
        }

        // Layer 2.5: Transient AI Ghost Nodes (accept/dismiss inline on canvas)
        for (ghost in ghostNodes) {
            androidx.compose.runtime.key("ghost_${ghost.id}") {
                GhostNodeCard(
                    ghost = ghost,
                    viewportCenterPx = viewportCenterPx,
                    panOffsetPx = panOffsetPx,
                    scale = scale,
                    onAccept = { onAcceptGhostNode(ghost.id) },
                    onDismiss = { onDismissGhostNode(ghost.id) },
                )
            }
        }

        // Layer 3: Tappable midpoint pills for Cross-Links
        for (item in linkRenders) {
            val linkColor = NodePalette.parseColor(item.link.colorHex, Color(0xFF38BDF8))
            val hasLabel = item.link.label.isNotBlank()
            val measuredPillSize = linkPillSizes[item.link.id]
            val halfPillW = measuredPillSize?.width?.div(2f)
                ?: if (hasLabel) (item.link.label.length * 3.4f + 12f) * densityValue else 14f * densityValue
            val halfPillH = measuredPillSize?.height?.div(2f) ?: (13f * densityValue)

            androidx.compose.runtime.key("link_pill_${item.link.id}") {
                val pillAlpha = minOf(
                    nodeTransitionAlpha(item.link.fromNodeId),
                    nodeTransitionAlpha(item.link.toNodeId),
                )
                Surface(
                    shape = if (hasLabel) RoundedCornerShape(10.dp) else CircleShape,
                    color = extras.toolbarSurface.copy(alpha = 0.94f * pillAlpha),
                    border = BorderStroke(1.2.dp, linkColor.copy(alpha = pillAlpha)),
                    shadowElevation = 4.dp * pillAlpha,
                    modifier = Modifier
                        .zIndex(7f)
                        .offset {
                            IntOffset(
                                x = (item.labelAnchor.x - halfPillW).roundToInt(),
                                y = (item.labelAnchor.y - halfPillH).roundToInt(),
                            )
                        }
                        .onSizeChanged { sz ->
                            if (linkPillSizes[item.link.id] != sz) {
                                linkPillSizes[item.link.id] = sz
                            }
                        }
                        .minimumInteractiveComponentSize()
                        .clickable(enabled = !isExploreMode && pillAlpha > 0.25f) { onLinkClick(item.link) }
                        .testTag("link_pill_${item.link.id}"),
                ) {
                    if (hasLabel) {
                        Text(
                            text = item.link.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = linkColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(22.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = "Edit relationship link",
                                tint = linkColor,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildSketchyBranchPath(
    start: Offset,
    cp1: Offset,
    cp2: Offset,
    end: Offset,
    seed: Long,
    wobblePx: Float,
): Path {
    val path = Path()
    val s = (seed * 17L).toFloat()
    val steps = 8
    path.moveTo(start.x, start.y)
    for (i in 1..steps) {
        val t = i.toFloat() / steps.toFloat()
        val u = 1f - t
        val bx = u * u * u * start.x + 3 * u * u * t * cp1.x + 3 * u * t * t * cp2.x + t * t * t * end.x
        val by = u * u * u * start.y + 3 * u * u * t * cp1.y + 3 * u * t * t * cp2.y + t * t * t * end.y
        val env = sin(t * Math.PI).toFloat()
        val jitterX = sin(s + i * 2.13f) * wobblePx * env
        val jitterY = cos(s + i * 1.71f) * wobblePx * env
        path.lineTo(bx + jitterX, by + jitterY)
    }
    return path
}
