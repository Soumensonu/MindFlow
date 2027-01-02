package com.example.domain.layout

import androidx.compose.ui.geometry.Offset
import com.example.data.local.ConnectorStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure geometry helper producing branch connector path specifications shared by
 * both the Compose Canvas viewport and the SVG vector exporter.
 */
object ConnectorPathBuilder {

    /**
     * Generates a 90° stepped orthogonal elbow path with softly rounded corners.
     * Adapts automatically to horizontal trees, vertical Org Charts, and radial/flower links.
     */
    fun orthogonalPoints(
        start: Offset,
        end: Offset,
        preferVertical: Boolean,
    ): List<Offset> {
        val dx = end.x - start.x
        val dy = end.y - start.y
        if (abs(dx) < 2f || abs(dy) < 2f) {
            return listOf(start, end)
        }
        return if (preferVertical) {
            val midY = (start.y + end.y) / 2f
            listOf(start, Offset(start.x, midY), Offset(end.x, midY), end)
        } else {
            val midX = (start.x + end.x) / 2f
            listOf(start, Offset(midX, start.y), Offset(midX, end.y), end)
        }
    }

    /**
     * Samples a cubic Bezier into a closed filled tapered polygon whose width starts at
     * [startHalfWidth] on the parent border and smoothly narrows to [endHalfWidth] at the child.
     */
    fun taperedPolygonPoints(
        start: Offset,
        cp1: Offset,
        cp2: Offset,
        end: Offset,
        startHalfWidth: Float,
        endHalfWidth: Float,
        segments: Int = 20,
    ): List<Offset> {
        val steps = segments.coerceAtLeast(8)
        val leftSide = ArrayList<Offset>(steps + 1)
        val rightSide = ArrayList<Offset>(steps + 1)

        var lastNx = 0f
        var lastNy = -1f
        for (i in 0..steps) {
            val t = i.toFloat() / steps.toFloat()
            val pt = evalCubic(start, cp1, cp2, end, t)
            val tan = evalCubicDerivative(start, cp1, cp2, end, t)
            val len = hypot(tan.x, tan.y)
            val nx: Float
            val ny: Float
            if (len > 1e-3f) {
                nx = -tan.y / len
                ny = tan.x / len
                lastNx = nx
                lastNy = ny
            } else {
                nx = lastNx
                ny = lastNy
            }
            // Ease out slightly so the trunk flares organically near the parent node
            val ease = (1f - t) * (1f - t * 0.35f)
            val hw = endHalfWidth + (startHalfWidth - endHalfWidth) * ease.coerceIn(0f, 1f)
            leftSide.add(Offset(pt.x + nx * hw, pt.y + ny * hw))
            rightSide.add(Offset(pt.x - nx * hw, pt.y - ny * hw))
        }
        return leftSide + rightSide.asReversed()
    }

    /**
     * Builds an SVG `<path d="...">` string matching the Compose Canvas connector output.
     */
    fun toSvgPathData(
        style: ConnectorStyle,
        spec: BezierCurveSpec,
        layoutType: MapLayoutType,
        startHalfWidth: Float = 5.5f,
        endHalfWidth: Float = 1.4f,
    ): String {
        fun f(v: Float): String = String.format(Locale.US, "%.2f", v)

        if (style == ConnectorStyle.TAPERED) {
            val poly = taperedPolygonPoints(
                start = spec.start,
                cp1 = spec.cp1,
                cp2 = spec.cp2,
                end = spec.end,
                startHalfWidth = startHalfWidth,
                endHalfWidth = endHalfWidth,
                segments = 18,
            )
            val sb = StringBuilder(poly.size * 14)
            poly.forEachIndexed { idx, p ->
                sb.append(if (idx == 0) "M " else " L ").append(f(p.x)).append(' ').append(f(p.y))
            }
            sb.append(" Z")
            return sb.toString()
        }

        if (style == ConnectorStyle.ORTHOGONAL) {
            val preferVertical = isPreferVertical(layoutType, spec.start, spec.end)
            val pts = orthogonalPoints(spec.start, spec.end, preferVertical)
            if (pts.size == 2) {
                return "M ${f(pts[0].x)} ${f(pts[0].y)} L ${f(pts[1].x)} ${f(pts[1].y)}"
            }
            val p0 = pts[0]
            val p1 = pts[1]
            val p2 = pts[2]
            val p3 = pts[3]
            val r = minOf(
                10f,
                hypot(p1.x - p0.x, p1.y - p0.y) * 0.45f,
                hypot(p2.x - p1.x, p2.y - p1.y) * 0.45f,
                hypot(p3.x - p2.x, p3.y - p2.y) * 0.45f,
            ).coerceAtLeast(1f)
            val pre1 = moveToward(p1, p0, r)
            val post1 = moveToward(p1, p2, r)
            val pre2 = moveToward(p2, p1, r)
            val post2 = moveToward(p2, p3, r)
            return "M ${f(p0.x)} ${f(p0.y)} " +
                "L ${f(pre1.x)} ${f(pre1.y)} Q ${f(p1.x)} ${f(p1.y)} ${f(post1.x)} ${f(post1.y)} " +
                "L ${f(pre2.x)} ${f(pre2.y)} Q ${f(p2.x)} ${f(p2.y)} ${f(post2.x)} ${f(post2.y)} " +
                "L ${f(p3.x)} ${f(p3.y)}"
        }

        return if (spec.isStraightSpine) {
            "M ${f(spec.start.x)} ${f(spec.start.y)} L ${f(spec.end.x)} ${f(spec.end.y)}"
        } else {
            "M ${f(spec.start.x)} ${f(spec.start.y)} " +
                "C ${f(spec.cp1.x)} ${f(spec.cp1.y)}, ${f(spec.cp2.x)} ${f(spec.cp2.y)}, " +
                "${f(spec.end.x)} ${f(spec.end.y)}"
        }
    }

    fun isPreferVertical(layoutType: MapLayoutType, start: Offset, end: Offset): Boolean {
        val dx = abs(end.x - start.x)
        val dy = abs(end.y - start.y)
        return when (layoutType) {
            MapLayoutType.ORG_CHART -> dy >= dx * 0.45f
            MapLayoutType.TIMELINE -> dy > dx * 1.15f
            MapLayoutType.FLOWER -> dy > dx
            else -> false
        }
    }

    fun moveToward(from: Offset, target: Offset, distance: Float): Offset {
        val dx = target.x - from.x
        val dy = target.y - from.y
        val len = hypot(dx, dy)
        if (len < 1e-4f) return from
        val d = min(distance, len)
        return Offset(from.x + (dx / len) * d, from.y + (dy / len) * d)
    }

    private fun evalCubic(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
        val u = 1f - t
        val u2 = u * u
        val u3 = u2 * u
        val t2 = t * t
        val t3 = t2 * t
        return Offset(
            x = u3 * p0.x + 3f * u2 * t * p1.x + 3f * u * t2 * p2.x + t3 * p3.x,
            y = u3 * p0.y + 3f * u2 * t * p1.y + 3f * u * t2 * p2.y + t3 * p3.y,
        )
    }

    private fun evalCubicDerivative(p0: Offset, p1: Offset, p2: Offset, p3: Offset, t: Float): Offset {
        val u = 1f - t
        val x = 3f * u * u * (p1.x - p0.x) +
            6f * u * t * (p2.x - p1.x) +
            3f * t * t * (p3.x - p2.x)
        val y = 3f * u * u * (p1.y - p0.y) +
            6f * u * t * (p2.y - p1.y) +
            3f * t * t * (p3.y - p2.y)
        return Offset(x, y)
    }
}
