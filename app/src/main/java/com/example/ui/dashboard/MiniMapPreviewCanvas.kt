package com.example.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.local.NodeEntity
import com.example.domain.layout.BezierAnchorHelper
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.WorldPoint
import com.example.ui.theme.MindFlowTheme
import kotlin.math.min

/**
 * Renders a crisp, auto-fitted miniature preview of a mind map directly from its actual nodes
 * and layout-aware color-matched Cubic Bezier branches.
 */
@Composable
fun MiniMapPreviewCanvas(
    nodes: List<NodeEntity>,
    layoutTypeKey: String = MapLayoutType.TREE_RIGHT.storageKey,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val layoutType = remember(layoutTypeKey) { MapLayoutType.fromKey(layoutTypeKey) }
    val visibleNodes = remember(nodes) {
        val visibleIds = NodeGeometry.computeVisibleNodeIds(nodes)
        nodes.filter { it.id in visibleIds }
    }
    val bounds = remember(visibleNodes) {
        NodeGeometry.computeBounds(visibleNodes, extraPaddingDp = 36f)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(extras.previewSurface),
    ) {
        val dotStep = 14.dp.toPx()
        val dotRadius = 1.dp.toPx()
        val dotColor = extras.dotGridColor.copy(alpha = if (extras.isDark) 0.55f else 0.7f)
        var y = dotStep * 0.5f
        while (y < size.height) {
            var x = dotStep * 0.5f
            while (x < size.width) {
                drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                x += dotStep
            }
            y += dotStep
        }

        if (visibleNodes.isEmpty() || bounds == null) return@Canvas

        val pad = 10.dp.toPx()
        val availW = (size.width - pad * 2f).coerceAtLeast(1f)
        val availH = (size.height - pad * 2f).coerceAtLeast(1f)
        val scale = min(availW / bounds.width, availH / bounds.height).coerceAtMost(0.45f)

        val centerX = size.width / 2f
        val centerY = size.height / 2f

        val toScreen: (Float, Float) -> Offset = { worldX, worldY ->
            Offset(
                x = centerX + (worldX - bounds.centerX) * scale,
                y = centerY + (worldY - bounds.centerY) * scale,
            )
        }

        val nodeById = visibleNodes.associateBy { it.id }
        val sizes = visibleNodes.associate { it.id to NodeGeometry.estimateNodeSizeDp(it) }

        val branchStroke = (1.8.dp.toPx()).coerceAtLeast(1.2f)
        for (child in visibleNodes) {
            val parentId = child.parentId ?: continue
            val parent = nodeById[parentId] ?: continue
            val spec = BezierAnchorHelper.computeConnection(
                layoutType = layoutType,
                parent = parent,
                parentPos = WorldPoint(parent.posX, parent.posY),
                parentSizeDp = sizes.getValue(parent.id),
                child = child,
                childPos = WorldPoint(child.posX, child.posY),
                childSizeDp = sizes.getValue(child.id),
                toScreen = toScreen,
                minHandlePx = 8.dp.toPx(),
            )
            val path = Path().apply {
                moveTo(spec.start.x, spec.start.y)
                cubicTo(spec.cp1.x, spec.cp1.y, spec.cp2.x, spec.cp2.y, spec.end.x, spec.end.y)
            }
            val branchColor = NodePalette.parseColor(child.colorHex, Color(0xFF7C9BFF))
            drawPath(
                path = path,
                color = branchColor.copy(alpha = 0.85f),
                style = Stroke(width = branchStroke, cap = StrokeCap.Round),
            )
        }

        for (node in visibleNodes) {
            val est = sizes.getValue(node.id)
            val center = toScreen(node.posX, node.posY)
            val minW = if (node.parentId == null) 18.dp.toPx() else 12.dp.toPx()
            val minH = if (node.parentId == null) 9.dp.toPx() else 6.dp.toPx()
            val w = (est.widthDp * scale).coerceAtLeast(minW)
            val h = (est.heightDp * scale).coerceAtLeast(minH)
            val fill = NodePalette.parseColor(node.colorHex, Color(0xFF7C9BFF))
            val radius = if (node.shape == "RECTANGLE") 2.dp.toPx() else h / 2f

            drawRoundRect(
                color = fill,
                topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(radius, radius),
            )
        }
    }
}
