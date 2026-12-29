package com.example.domain.layout

import androidx.compose.ui.geometry.Offset
import com.example.data.local.NodeEntity
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

data class BezierCurveSpec(
    val start: Offset,
    val cp1: Offset,
    val cp2: Offset,
    val end: Offset,
    val isStraightSpine: Boolean = false,
)

/**
 * Computes layout-aware edge anchor points and Cubic Bezier control points
 * shared by both the main interactive Canvas and Dashboard mini previews.
 */
object BezierAnchorHelper {

    fun computeConnection(
        layoutType: MapLayoutType,
        parent: NodeEntity,
        parentPos: WorldPoint,
        parentSizeDp: WorldSizeDp,
        child: NodeEntity,
        childPos: WorldPoint,
        childSizeDp: WorldSizeDp,
        toScreen: (worldX: Float, worldY: Float) -> Offset,
        minHandlePx: Float,
    ): BezierCurveSpec {
        val dx = childPos.x - parentPos.x
        val dy = childPos.y - parentPos.y

        return when (layoutType) {
            MapLayoutType.ORG_CHART -> {
                // Use vertical anchors unless the user dragged the child dramatically sideways
                if (abs(dx) > abs(dy) * 2.2f && abs(dy) < parentSizeDp.heightDp) {
                    horizontalCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx)
                } else {
                    verticalCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx)
                }
            }

            MapLayoutType.TIMELINE -> {
                val isSpineEdge = parent.parentId == null || (child.parentId != null && abs(dy) < 6f && abs(dx) > 10f)
                if (isSpineEdge) {
                    val goesRight = dx >= 0f
                    val startX = if (goesRight) parentPos.x + parentSizeDp.widthDp / 2f else parentPos.x - parentSizeDp.widthDp / 2f
                    val endX = if (goesRight) childPos.x - childSizeDp.widthDp / 2f else childPos.x + childSizeDp.widthDp / 2f
                    val start = toScreen(startX, parentPos.y)
                    val end = toScreen(endX, childPos.y)
                    val midX = (start.x + end.x) / 2f
                    BezierCurveSpec(
                        start = start,
                        cp1 = Offset(midX, start.y),
                        cp2 = Offset(midX, end.y),
                        end = end,
                        isStraightSpine = abs(parentPos.y - childPos.y) < 1f,
                    )
                } else {
                    // Vertical branch off a spine node (alternating up / down)
                    if (abs(dx) > abs(dy) * 2.2f && abs(dy) < 12f) {
                        horizontalCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx)
                    } else {
                        verticalCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx)
                    }
                }
            }

            MapLayoutType.FISHBONE -> {
                val isTopLevel = parent.parentId == null
                if (isTopLevel) {
                    val start = toScreen(parentPos.x - parentSizeDp.widthDp / 2f, parentPos.y)
                    val end = toScreen(childPos.x, childPos.y + if (childPos.y < parentPos.y) childSizeDp.heightDp / 2f else -childSizeDp.heightDp / 2f)
                    BezierCurveSpec(
                        start = start,
                        cp1 = Offset(end.x + (start.x - end.x) * 0.25f, start.y),
                        cp2 = Offset(end.x, end.y),
                        end = end,
                        isStraightSpine = true,
                    )
                } else {
                    horizontalCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx * 0.6f)
                }
            }

            MapLayoutType.FLOWER -> {
                radialFlowerCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx)
            }

            MapLayoutType.TREE_RIGHT,
            MapLayoutType.TREE_LEFT,
            MapLayoutType.RADIAL,
            MapLayoutType.BRACE_MAP,
            MapLayoutType.MATRIX -> {
                horizontalCurve(parentPos, parentSizeDp, childPos, childSizeDp, toScreen, minHandlePx)
            }
        }
    }

    private fun horizontalCurve(
        parentPos: WorldPoint,
        parentSizeDp: WorldSizeDp,
        childPos: WorldPoint,
        childSizeDp: WorldSizeDp,
        toScreen: (Float, Float) -> Offset,
        minHandlePx: Float,
    ): BezierCurveSpec {
        val childGoesRight = childPos.x >= parentPos.x
        val startWorldX = if (childGoesRight) parentPos.x + parentSizeDp.widthDp / 2f else parentPos.x - parentSizeDp.widthDp / 2f
        val endWorldX = if (childGoesRight) childPos.x - childSizeDp.widthDp / 2f else childPos.x + childSizeDp.widthDp / 2f
        val start = toScreen(startWorldX, parentPos.y)
        val end = toScreen(endWorldX, childPos.y)
        val direction = if (childGoesRight) 1f else -1f
        val handle = max(abs(end.x - start.x) * 0.52f, minHandlePx)
        return BezierCurveSpec(
            start = start,
            cp1 = Offset(start.x + direction * handle, start.y),
            cp2 = Offset(end.x - direction * handle, end.y),
            end = end,
        )
    }

    private fun verticalCurve(
        parentPos: WorldPoint,
        parentSizeDp: WorldSizeDp,
        childPos: WorldPoint,
        childSizeDp: WorldSizeDp,
        toScreen: (Float, Float) -> Offset,
        minHandlePx: Float,
    ): BezierCurveSpec {
        val childGoesDown = childPos.y >= parentPos.y
        val startWorldY = if (childGoesDown) parentPos.y + parentSizeDp.heightDp / 2f else parentPos.y - parentSizeDp.heightDp / 2f
        val endWorldY = if (childGoesDown) childPos.y - childSizeDp.heightDp / 2f else childPos.y + childSizeDp.heightDp / 2f
        val start = toScreen(parentPos.x, startWorldY)
        val end = toScreen(childPos.x, endWorldY)
        val direction = if (childGoesDown) 1f else -1f
        val handle = max(abs(end.y - start.y) * 0.52f, minHandlePx * 0.85f)
        return BezierCurveSpec(
            start = start,
            cp1 = Offset(start.x, start.y + direction * handle),
            cp2 = Offset(end.x, end.y - direction * handle),
            end = end,
        )
    }

    private fun radialFlowerCurve(
        parentPos: WorldPoint,
        parentSizeDp: WorldSizeDp,
        childPos: WorldPoint,
        childSizeDp: WorldSizeDp,
        toScreen: (Float, Float) -> Offset,
        minHandlePx: Float,
    ): BezierCurveSpec {
        val dx = childPos.x - parentPos.x
        val dy = childPos.y - parentPos.y
        val angle = atan2(dy.toDouble(), dx.toDouble())
        val cosA = cos(angle).toFloat()
        val sinA = sin(angle).toFloat()

        // Ellipse border intersection along the exact ray connecting parent & child
        fun borderRadius(size: WorldSizeDp): Float {
            val rx = max(size.widthDp / 2f, 1f)
            val ry = max(size.heightDp / 2f, 1f)
            return 1f / hypot(cosA / rx, sinA / ry).coerceAtLeast(0.0001f)
        }

        val startR = borderRadius(parentSizeDp)
        val endR = borderRadius(childSizeDp)
        val start = toScreen(parentPos.x + cosA * startR, parentPos.y + sinA * startR)
        val end = toScreen(childPos.x - cosA * endR, childPos.y - sinA * endR)

        val segDx = end.x - start.x
        val segDy = end.y - start.y
        val segLen = hypot(segDx, segDy).coerceAtLeast(1f)
        val handle = max(segLen * 0.38f, minHandlePx * 0.72f)
        // Subtle organic perpendicular bow gives connectors a smooth petal-stem silhouette
        val nx = -segDy / segLen
        val ny = segDx / segLen
        val bow = (segLen * 0.08f).coerceAtMost(24f)
        val sign = if ((parentPos.x + childPos.y) >= 0f) 1f else -1f

        return BezierCurveSpec(
            start = start,
            cp1 = Offset(
                x = start.x + (segDx / segLen) * handle + nx * bow * sign,
                y = start.y + (segDy / segLen) * handle + ny * bow * sign,
            ),
            cp2 = Offset(
                x = end.x - (segDx / segLen) * handle - nx * bow * 0.35f * sign,
                y = end.y - (segDy / segLen) * handle - ny * bow * 0.35f * sign,
            ),
            end = end,
        )
    }
}
