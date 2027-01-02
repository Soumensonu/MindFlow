package com.example.domain.layout

import androidx.compose.ui.geometry.Offset
import com.example.data.local.NodeShape
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.atan2

data class ArrowTriangle(
    val tip: Offset,
    val wing1: Offset,
    val wing2: Offset,
)

data class CrossLinkCurve(
    val start: Offset,
    val control: Offset,
    val end: Offset,
    val normal: Offset,
)

/**
 * Pure geometry helpers for Cross-Branch Relation Arrows (dashed links),
 * shared across Compose Canvas drawing, tap hit-testing, and SVG export.
 */
object CrossLinkGeometry {

    /**
     * Computes a graceful arched quadratic Bezier linking the outer borders of
     * source and target nodes, respecting each node's actual shape.
     */
    fun computeCurve(
        fromCenter: Offset,
        fromWidth: Float,
        fromHeight: Float,
        fromShape: NodeShape,
        toCenter: Offset,
        toWidth: Float,
        toHeight: Float,
        toShape: NodeShape,
        scale: Float = 1f,
    ): CrossLinkCurve {
        val dx = toCenter.x - fromCenter.x
        val dy = toCenter.y - fromCenter.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val nx = -dy / dist
        val ny = dx / dist
        val archMagnitude = (dist * 0.22f).coerceIn(32f * scale, 120f * scale)
        val control = Offset(
            x = (fromCenter.x + toCenter.x) / 2f + nx * archMagnitude,
            y = (fromCenter.y + toCenter.y) / 2f + ny * archMagnitude,
        )

        val sx = control.x - fromCenter.x
        val sy = control.y - fromCenter.y
        val sDist = NodeShapeGeometry.borderDistanceAlongRay(
            shape = fromShape,
            width = fromWidth,
            height = fromHeight,
            ux = sx,
            uy = sy,
            padding = 4f * scale,
        )
        val sLen = hypot(sx, sy).coerceAtLeast(1f)
        val start = Offset(
            x = fromCenter.x + (sx / sLen) * sDist,
            y = fromCenter.y + (sy / sLen) * sDist,
        )

        val tx = toCenter.x - control.x
        val ty = toCenter.y - control.y
        val tDist = NodeShapeGeometry.borderDistanceAlongRay(
            shape = toShape,
            width = toWidth,
            height = toHeight,
            ux = tx,
            uy = ty,
            padding = 6f * scale,
        )
        val tLen = hypot(tx, ty).coerceAtLeast(1f)
        val end = Offset(
            x = toCenter.x - (tx / tLen) * tDist,
            y = toCenter.y - (ty / tLen) * tDist,
        )

        return CrossLinkCurve(start = start, control = control, end = end, normal = Offset(nx, ny))
    }

    /**
     * Computes an arrowhead triangle whose tip lands at [tip], pointing along the
     * tangent coming from [fromPoint].
     */
    fun arrowhead(
        fromPoint: Offset,
        tip: Offset,
        arrowLength: Float,
        spreadRad: Float = 0.46f,
    ): ArrowTriangle {
        val angle = atan2(tip.y - fromPoint.y, tip.x - fromPoint.x)
        return ArrowTriangle(
            tip = tip,
            wing1 = Offset(
                x = tip.x - arrowLength * cos(angle - spreadRad),
                y = tip.y - arrowLength * sin(angle - spreadRad),
            ),
            wing2 = Offset(
                x = tip.x - arrowLength * cos(angle + spreadRad),
                y = tip.y - arrowLength * sin(angle + spreadRad),
            ),
        )
    }

    /** Evaluates a point along quadratic Bezier at parameter t in [0, 1]. */
    fun evalQuadratic(start: Offset, control: Offset, end: Offset, t: Float): Offset {
        val u = 1f - t
        return Offset(
            x = u * u * start.x + 2f * u * t * control.x + t * t * end.x,
            y = u * u * start.y + 2f * u * t * control.y + t * t * end.y,
        )
    }

    /**
     * Returns the minimum Euclidean distance from [tap] to a sampled quadratic curve
     * for responsive tap hit-testing on relation arrows themselves.
     */
    fun distanceToQuadratic(
        tap: Offset,
        start: Offset,
        control: Offset,
        end: Offset,
        samples: Int = 20,
    ): Float {
        var best = Float.MAX_VALUE
        for (i in 0..samples) {
            val pt = evalQuadratic(start, control, end, i.toFloat() / samples.toFloat())
            val d = hypot(tap.x - pt.x, tap.y - pt.y)
            if (d < best) best = d
        }
        return best
    }
}
