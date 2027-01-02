package com.example.domain.layout

import androidx.compose.ui.geometry.Offset
import com.example.data.local.NodeShape
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure geometry helpers shared across Compose Canvas rendering, hit-testing,
 * and SVG export for all 6 MindFlow node shapes.
 */
object NodeShapeGeometry {

    /**
     * Returns the 6 vertices of a crisp flat-topped hexagon inscribed in a box
     * starting at ([left], [top]) with size ([width], [height]).
     */
    fun hexagonPoints(left: Float, top: Float, width: Float, height: Float): List<Offset> {
        val bevel = min(width * 0.22f, height * 0.5f).coerceAtLeast(4f)
        val midY = top + height / 2f
        return listOf(
            Offset(left + bevel, top),
            Offset(left + width - bevel, top),
            Offset(left + width, midY),
            Offset(left + width - bevel, top + height),
            Offset(left + bevel, top + height),
            Offset(left, midY),
        )
    }

    /**
     * Computes the exact distance along unit ray ([ux], [uy]) from a node's center
     * to the outer border of its shape, adding an optional [padding].
     */
    fun borderDistanceAlongRay(
        shape: NodeShape,
        width: Float,
        height: Float,
        ux: Float,
        uy: Float,
        padding: Float = 0f,
    ): Float {
        val len = hypot(ux, uy)
        if (len < 1e-4f) return max(width, height) / 2f + padding
        val dx = ux / len
        val dy = uy / len
        val hw = max(width / 2f, 1f) + padding
        val hh = max(height / 2f, 1f) + padding

        return when (shape) {
            NodeShape.CIRCLE -> {
                val r = max(width, height) / 2f + padding
                r
            }

            NodeShape.PILL -> {
                1f / hypot(dx / hw, dy / hh).coerceAtLeast(0.0001f)
            }

            NodeShape.RECTANGLE,
            NodeShape.UNDERLINE_LEAF -> {
                val tx = if (abs(dx) > 1e-4f) hw / abs(dx) else Float.MAX_VALUE
                val ty = if (abs(dy) > 1e-4f) hh / abs(dy) else Float.MAX_VALUE
                min(tx, ty)
            }

            NodeShape.HEXAGON -> {
                val poly = hexagonPoints(-hw, -hh, hw * 2f, hh * 2f)
                rayPolygonIntersectionDistance(dx, dy, poly) ?: (1f / hypot(dx / hw, dy / hh).coerceAtLeast(0.0001f))
            }

            NodeShape.ROUNDED -> {
                // Blend ellipse & rect intersection for snug rounded-rectangle anchoring
                val ellipseD = 1f / hypot(dx / hw, dy / hh).coerceAtLeast(0.0001f)
                val tx = if (abs(dx) > 1e-4f) hw / abs(dx) else Float.MAX_VALUE
                val ty = if (abs(dy) > 1e-4f) hh / abs(dy) else Float.MAX_VALUE
                val rectD = min(tx, ty)
                ellipseD * 0.45f + rectD * 0.55f
            }
        }
    }

    private fun rayPolygonIntersectionDistance(dx: Float, dy: Float, poly: List<Offset>): Float? {
        var bestT = Float.MAX_VALUE
        for (i in poly.indices) {
            val a = poly[i]
            val b = poly[(i + 1) % poly.size]
            val sx = b.x - a.x
            val sy = b.y - a.y
            val denom = dx * sy - dy * sx
            if (abs(denom) < 1e-6f) continue
            val t = (a.x * sy - a.y * sx) / denom
            val u = (a.x * dy - a.y * dx) / denom
            if (t > 0f && u in -0.001f..1.001f && t < bestT) {
                bestT = t
            }
        }
        return if (bestT < Float.MAX_VALUE) bestT else null
    }
}
