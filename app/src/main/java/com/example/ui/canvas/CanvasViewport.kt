package com.example.ui.canvas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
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
import com.example.data.local.LinkLineStyle
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.media.ImageAttachmentStorage
import com.example.domain.content.NodeProgress
import com.example.domain.layout.BezierAnchorHelper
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
 * Infinite-feeling dot-grid canvas with layout-aware color-matched Cubic Bezier branches,
 * curved Cross-Link relationship arrows with clickable labels, smooth animated layout morphs,
 * multi-select dragging, rich node cards, and in-map search highlighting.
 */
@Composable
fun CanvasViewport(
    layoutType: MapLayoutType,
    visibleNodes: List<NodeEntity>,
    links: List<NodeLinkEntity>,
    linkedNodeIds: Set<Long>,
    progressByNodeId: Map<Long, NodeProgress>,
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
    modifier: Modifier = Modifier,
) {
    val densityValue = LocalDensity.current.density
    val extras = MindFlowTheme.extras

    val latestOnPanZoom by rememberUpdatedState(onPanZoom)
    val latestOnTapEmpty by rememberUpdatedState(onTapEmptyCanvas)
    val latestOnDoubleTapEmpty by rememberUpdatedState(onDoubleTapEmptyCanvas)

    val viewportCenterPx = remember(viewportSize) {
        IntOffset(viewportSize.width / 2, viewportSize.height / 2)
    }

    val visibleById = remember(visibleNodes) { visibleNodes.associateBy { it.id } }

    var previousPositions by remember { mutableStateOf<Map<Long, WorldPoint>>(emptyMap()) }
    var targetPositions by remember { mutableStateOf<Map<Long, WorldPoint>>(emptyMap()) }
    val morphProgress = remember { Animatable(1f) }

    val nodePositionKey = remember(visibleNodes, layoutType) {
        visibleNodes.map { Triple(it.id, it.posX, it.posY) } to layoutType
    }

    LaunchedEffect(nodePositionKey) {
        val nextMap = visibleNodes.associate { it.id to WorldPoint(it.posX, it.posY) }
        if (targetPositions.isEmpty()) {
            previousPositions = nextMap
            targetPositions = nextMap
            morphProgress.snapTo(1f)
            return@LaunchedEffect
        }
        val movedNodes = nextMap.count { (id, pos) ->
            val old = targetPositions[id] ?: return@count false
            abs(pos.x - old.x) > 4f || abs(pos.y - old.y) > 4f
        }
        val shouldAnimate = movedNodes >= 2 && dragOffsetsDp.isEmpty()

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

        if (shouldAnimate) {
            morphProgress.snapTo(0f)
            morphProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            )
        } else {
            morphProgress.snapTo(1f)
        }
    }

    fun animatedWorldPosition(node: NodeEntity): WorldPoint {
        val t = morphProgress.value
        val base = if (t < 1f) {
            val from = previousPositions[node.id] ?: WorldPoint(node.posX, node.posY)
            WorldPoint(
                x = from.x + (node.posX - from.x) * t,
                y = from.y + (node.posY - from.y) * t,
            )
        } else {
            WorldPoint(node.posX, node.posY)
        }
        val drag = dragOffsetsDp[node.id] ?: return base
        return WorldPoint(base.x + drag.x, base.y + drag.y)
    }

    data class ComputedLinkRender(
        val link: NodeLinkEntity,
        val start: Offset,
        val control: Offset,
        val end: Offset,
        val midpoint: Offset,
    )

    val centerX = viewportSize.width / 2f + panOffsetPx.x
    val centerY = viewportSize.height / 2f + panOffsetPx.y
    val toScreen: (Float, Float) -> Offset = { wx, wy ->
        Offset(
            x = centerX + wx * densityValue * scale,
            y = centerY + wy * densityValue * scale,
        )
    }

    val linkRenders = remember(
        links, visibleById, measuredSizesDp, panOffsetPx, scale, viewportSize, morphProgress.value, dragOffsetsDp
    ) {
        links.mapNotNull { link ->
            val from = visibleById[link.fromNodeId] ?: return@mapNotNull null
            val to = visibleById[link.toNodeId] ?: return@mapNotNull null
            val fromPos = animatedWorldPosition(from)
            val toPos = animatedWorldPosition(to)
            val toSize = NodeGeometry.resolveNodeSize(to, measuredSizesDp)

            val pStart = toScreen(fromPos.x, fromPos.y)
            val pTargetCenter = toScreen(toPos.x, toPos.y)
            val dx = pTargetCenter.x - pStart.x
            val dy = pTargetCenter.y - pStart.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)

            // Perpendicular arch so relationship arrows curve cleanly away from tree branches
            val nx = -dy / dist
            val ny = dx / dist
            val archMagnitude = (dist * 0.18f).coerceIn(28f * scale, 110f * scale)
            val control = Offset(
                x = (pStart.x + pTargetCenter.x) / 2f + nx * archMagnitude,
                y = (pStart.y + pTargetCenter.y) / 2f + ny * archMagnitude,
            )

            // Pull arrowhead back cleanly to the perimeter of target node box
            val rx = (toSize.widthDp * densityValue * scale) / 2f + 6f * scale
            val ry = (toSize.heightDp * densityValue * scale) / 2f + 6f * scale
            val tx = pTargetCenter.x - control.x
            val ty = pTargetCenter.y - control.y
            val tLen = hypot(tx, ty).coerceAtLeast(1f)
            val ux = tx / tLen
            val uy = ty / tLen
            val hitFactor = 1f / hypot(ux / rx, uy / ry).coerceAtLeast(0.001f)
            val end = Offset(
                x = pTargetCenter.x - ux * hitFactor,
                y = pTargetCenter.y - uy * hitFactor,
            )

            // Midpoint on quadratic Bezier (t = 0.5)
            val mid = Offset(
                x = 0.25f * pStart.x + 0.5f * control.x + 0.25f * end.x,
                y = 0.25f * pStart.y + 0.5f * control.y + 0.25f * end.y,
            )
            ComputedLinkRender(link = link, start = pStart, control = control, end = end, midpoint = mid)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(extras.canvasBackground)
            .onSizeChanged(onViewportSizeChanged)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { latestOnTapEmpty() },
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
        // Layer 1: Infinite dot-grid backdrop + Tree Bezier branches + Relationship Arrows
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (showDotGrid) {
                val baseStepPx = 28.dp.toPx()
                var step = baseStepPx * scale
                while (step < 18.dp.toPx()) step *= 2f
                while (step > 64.dp.toPx()) step /= 2f

                val startX = ((centerX % step) + step) % step
                val startY = ((centerY % step) + step) % step
                val dotRadius = 1.35.dp.toPx() * scale.coerceIn(0.75f, 1.35f)
                val dotColor = extras.dotGridColor.copy(alpha = if (extras.isDark) 0.72f else 0.85f)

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

            // Tree branches
            val branchWidth = (2.8.dp.toPx() * scale).coerceIn(1.4f, 8f)
            val spineWidth = (3.8.dp.toPx() * scale).coerceIn(2f, 10f)
            val glowWidth = (7.dp.toPx() * scale).coerceIn(3f, 18f)
            val minCurveHandle = 36.dp.toPx() * scale

            for (child in visibleNodes) {
                val parentId = child.parentId ?: continue
                val parent = visibleById[parentId] ?: continue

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

                val path = Path().apply {
                    moveTo(spec.start.x, spec.start.y)
                    if (spec.isStraightSpine) {
                        lineTo(spec.end.x, spec.end.y)
                    } else {
                        cubicTo(spec.cp1.x, spec.cp1.y, spec.cp2.x, spec.cp2.y, spec.end.x, spec.end.y)
                    }
                }

                val branchColor = NodePalette.parseColor(child.colorHex, Color(0xFF7C9BFF))
                val strokeW = if (spec.isStraightSpine) spineWidth else branchWidth
                if (extras.isDark) {
                    drawPath(
                        path = path,
                        color = branchColor.copy(alpha = 0.14f),
                        style = Stroke(width = glowWidth, cap = StrokeCap.Round),
                    )
                }
                drawPath(
                    path = path,
                    color = branchColor.copy(alpha = if (extras.isDark) 0.92f else 0.88f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
            }

            // Relationship Cross-Links (distinct arched Bezier arrows)
            val linkStrokePx = (2.3.dp.toPx() * scale).coerceIn(1.5f, 6f)
            val arrowLen = (11.dp.toPx() * scale).coerceIn(7f, 20f)
            val arrowSpread = 0.48f

            for (item in linkRenders) {
                val linkColor = NodePalette.parseColor(item.link.colorHex, Color(0xFF38BDF8))
                val effect = when (LinkLineStyle.fromKey(item.link.lineStyle)) {
                    LinkLineStyle.SOLID -> null
                    LinkLineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(14f * scale, 10f * scale), 0f)
                    LinkLineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(3f * scale, 10f * scale), 0f)
                }
                val linkPath = Path().apply {
                    moveTo(item.start.x, item.start.y)
                    quadraticTo(item.control.x, item.control.y, item.end.x, item.end.y)
                }
                drawPath(
                    path = linkPath,
                    color = linkColor.copy(alpha = 0.92f),
                    style = Stroke(width = linkStrokePx, cap = StrokeCap.Round, pathEffect = effect),
                )

                // Arrowhead aligned to end tangent
                val angle = atan2(item.end.y - item.control.y, item.end.x - item.control.x)
                val wing1 = Offset(
                    x = item.end.x - arrowLen * cos(angle - arrowSpread),
                    y = item.end.y - arrowLen * sin(angle - arrowSpread),
                )
                val wing2 = Offset(
                    x = item.end.x - arrowLen * cos(angle + arrowSpread),
                    y = item.end.y - arrowLen * sin(angle + arrowSpread),
                )
                val arrowPath = Path().apply {
                    moveTo(item.end.x, item.end.y)
                    lineTo(wing1.x, wing1.y)
                    lineTo(wing2.x, wing2.y)
                    close()
                }
                drawPath(path = arrowPath, color = linkColor)
            }
        }

        // Layer 2: Interactive Node Cards
        for (node in visibleNodes) {
            val worldPos = animatedWorldPosition(node)
            val isMatch = node.id in searchMatchIds

            androidx.compose.runtime.key(node.id) {
                MindMapNodeCard(
                    node = node,
                    worldPosition = worldPos,
                    viewportCenterPx = viewportCenterPx,
                    panOffsetPx = panOffsetPx,
                    scale = scale,
                    isSelected = node.id in selectedNodeIds,
                    isMultiSelectMode = isMultiSelectMode,
                    isLinkSource = node.id == linkSourceNodeId,
                    isSearchHighlighted = node.id == highlightedNodeId || (searchActive && isMatch && highlightedNodeId == null),
                    isDimmedBySearch = searchActive && !isMatch,
                    hasCrossLink = node.id in linkedNodeIds,
                    progress = progressByNodeId[node.id] ?: NodeProgress(0, 0, 0, 0),
                    hiddenDescendantCount = hiddenCounts[node.id] ?: 0,
                    imageStorage = imageStorage,
                    onMeasuredSizeDp = { sizeDp -> onNodeMeasured(node.id, sizeDp) },
                    onTap = { onNodeTap(node.id) },
                    onDoubleTap = { onNodeDoubleTap(node.id) },
                    onLongPress = { onNodeLongPress(node.id) },
                    onDragByWorldDp = { dx, dy -> onNodeDragBy(node.id, dx, dy) },
                    onDragEnd = { onNodeDragEnd(node.id) },
                    onDragCancel = { onNodeDragCancel() },
                    onExpandBadgeClick = { onExpandNode(node.id) },
                    onImageClick = onImageClick,
                )
            }
        }

        // Layer 3: Tappable midpoint pills for Cross-Links
        for (item in linkRenders) {
            val linkColor = NodePalette.parseColor(item.link.colorHex, Color(0xFF38BDF8))
            val hasLabel = item.link.label.isNotBlank()
            androidx.compose.runtime.key("link_pill_${item.link.id}") {
                Surface(
                    shape = if (hasLabel) RoundedCornerShape(10.dp) else CircleShape,
                    color = extras.toolbarSurface.copy(alpha = 0.94f),
                    border = BorderStroke(1.2.dp, linkColor),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .zIndex(7f)
                        .offset {
                            IntOffset(
                                x = (item.midpoint.x - if (hasLabel) 36f else 14f).roundToInt(),
                                y = (item.midpoint.y - 14f).roundToInt(),
                            )
                        }
                        .minimumInteractiveComponentSize()
                        .clickable { onLinkClick(item.link) }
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
