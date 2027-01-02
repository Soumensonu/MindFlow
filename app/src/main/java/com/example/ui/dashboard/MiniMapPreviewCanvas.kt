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
        val isDark = extras.isDark
        if (isDark) {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF6366F1).copy(alpha = 0.14f),
                        Color(0xFF22D3EE).copy(alpha = 0.05f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        } else {
            drawRect(
                brush = androidx.compose.ui.graphics.Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF6366F1).copy(alpha = 0.06f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.45f),
                    radius = size.maxDimension * 0.72f,
                ),
            )
        }

        val dotStep = 14.dp.toPx()
        val dotRadius = 0.95.dp.toPx()
        val dotColor = extras.dotGridColor.copy(alpha = if (isDark) 0.52f else 0.65f)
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

        val pad = 12.dp.toPx()
        val availW = (size.width - pad * 2f).coerceAtLeast(1f)
        val availH = (size.height - pad * 2f).coerceAtLeast(1f)
        val scale = min(availW / bounds.width, availH / bounds.height).coerceAtMost(0.48f)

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

        val branchStroke = (1.8.dp.toPx()).coerceAtLeast(1.25f)
        val glowStroke = branchStroke * 2.8f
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
            if (isDark) {
                drawPath(
                    path = path,
                    color = branchColor.copy(alpha = 0.24f),
                    style = Stroke(width = glowStroke, cap = StrokeCap.Round),
                )
            }
            drawPath(
                path = path,
                color = branchColor.copy(alpha = if (isDark) 0.92f else 0.85f),
                style = Stroke(width = branchStroke, cap = StrokeCap.Round),
            )
        }

        for (node in visibleNodes) {
            val est = sizes.getValue(node.id)
            val center = toScreen(node.posX, node.posY)
            val minW = if (node.parentId == null) 20.dp.toPx() else 12.dp.toPx()
            val minH = if (node.parentId == null) 10.dp.toPx() else 6.5.dp.toPx()
            val w = (est.widthDp * scale).coerceAtLeast(minW)
            val h = (est.heightDp * scale).coerceAtLeast(minH)
            val fill = NodePalette.parseColor(node.colorHex, Color(0xFF7C9BFF))
            val radius = if (node.shape == "RECTANGLE") 2.5.dp.toPx() else h / 2f

            if (isDark && node.parentId == null) {
                drawRoundRect(
                    color = fill.copy(alpha = 0.26f),
                    topLeft = Offset(center.x - w / 2f - 2.dp.toPx(), center.y - h / 2f - 2.dp.toPx()),
                    size = Size(w + 4.dp.toPx(), h + 4.dp.toPx()),
                    cornerRadius = CornerRadius(radius + 2.dp.toPx(), radius + 2.dp.toPx()),
                )
            }

            drawRoundRect(
                color = fill,
                topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(radius, radius),
            )

            // Crisp specular top sheen on miniature node pills
            drawRoundRect(
                color = Color.White.copy(alpha = if (isDark) 0.24f else 0.30f),
                topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = 0.6.dp.toPx()),
            )
        }
    }
}
