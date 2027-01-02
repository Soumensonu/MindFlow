package com.example.domain.export

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import com.example.data.local.ConnectorStyle
import com.example.data.local.LinkArrowMode
import com.example.data.local.LinkLineStyle
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.domain.content.LatexMathHelper
import com.example.domain.content.NodeGroupIdsCodec
import com.example.domain.content.NodeProgress
import com.example.domain.layout.BezierAnchorHelper
import com.example.domain.layout.ConnectorPathBuilder
import com.example.domain.layout.CrossLinkGeometry
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.NodeShapeGeometry
import com.example.domain.layout.WorldBounds
import com.example.domain.layout.WorldPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Generates standalone, infinitely crisp SVG 1.1 vector markup directly from MindFlow's
 * computed node positions, curved connectors, cross-links, Group 10 visual groups
 * (Boundary, Callout, Summary bracket), and task priority/progress indicators.
 *
 * All XML text and attributes are strictly escaped (`&`, `<`, `>`, `"`, `'`) so output opens
 * cleanly in browsers, Figma, Illustrator, and Inkscape.
 */
object MindMapSvgExporter {

    fun export(
        map: MindMapEntity,
        allNodes: List<NodeEntity>,
        links: List<NodeLinkEntity>,
        groups: List<NodeGroupEntity> = emptyList(),
        progressByNodeId: Map<Long, NodeProgress> = emptyMap(),
        lightBackground: Boolean = false,
    ): String {
        val visibleIds = NodeGeometry.computeVisibleNodeIds(allNodes)
        val visibleNodes = allNodes.filter { it.id in visibleIds }
        val nodeById = visibleNodes.associateBy { it.id }
        val sizes = visibleNodes.associate { it.id to NodeGeometry.estimateNodeSizeDp(it) }
        val layoutType = MapLayoutType.fromKey(map.layoutType)
        val connectorStyle = ConnectorStyle.fromKey(map.connectorStyle)

        val bounds = NodeGeometry.computeBounds(visibleNodes, extraPaddingDp = 88f)
            ?: WorldBounds(-240f, -160f, 240f, 160f)

        val titleReserve = 62f
        val width = bounds.width.coerceAtLeast(360f)
        val height = (bounds.height + titleReserve).coerceAtLeast(240f)
        val originX = -bounds.left
        val originY = -bounds.top + titleReserve

        fun toX(wx: Float): Float = originX + wx
        fun toY(wy: Float): Float = originY + wy
        fun toScreen(wx: Float, wy: Float): Offset = Offset(toX(wx), toY(wy))
        fun fmt(v: Float): String = String.format(Locale.US, "%.2f", v)

        val bgHex = if (lightBackground) "#FFFFFF" else "#0F1117"
        val titleHex = if (lightBackground) "#0F172A" else "#EDF0F7"
        val mutedHex = if (lightBackground) "#64748B" else "#8E97AD"
        val pillBgHex = if (lightBackground) "#FFFFFF" else "#1A1F2E"

        val sb = StringBuilder(4096)
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" ")
        sb.append("viewBox=\"0 0 ").append(fmt(width)).append(' ').append(fmt(height)).append("\" ")
        sb.append("width=\"").append(fmt(width)).append("\" height=\"").append(fmt(height)).append("\" ")
        sb.append("font-family=\"system-ui, -apple-system, 'Segoe UI', Roboto, Arial, sans-serif\">\n")

        // Background
        sb.append("  <rect x=\"0\" y=\"0\" width=\"").append(fmt(width))
            .append("\" height=\"").append(fmt(height))
            .append("\" fill=\"").append(bgHex).append("\" />\n")

        // Header title
        sb.append("  <text x=\"28\" y=\"34\" font-size=\"20\" font-weight=\"700\" fill=\"")
            .append(titleHex).append("\">").append(escapeXml(map.title)).append("</text>\n")
        sb.append("  <text x=\"28\" y=\"52\" font-size=\"11\" fill=\"").append(mutedHex).append("\">")
            .append(escapeXml("MindFlow • ${layoutType.label} • ${visibleNodes.size} nodes"))
            .append("</text>\n")

        // 1. Visual Group overlays (Group 10: Boundary, Summary bracket, Callout bubble)
        for (group in groups) {
            val memberNodes = NodeGroupIdsCodec.decode(group.memberNodeIdsJson)
                .mapNotNull { nodeById[it] }
            if (memberNodes.isEmpty()) continue

            val pad = 18f
            var minL = Float.MAX_VALUE
            var minT = Float.MAX_VALUE
            var maxR = -Float.MAX_VALUE
            var maxB = -Float.MAX_VALUE
            memberNodes.forEach { n ->
                val cx = toX(n.posX)
                val cy = toY(n.posY)
                val sz = sizes.getValue(n.id)
                minL = minOf(minL, cx - sz.widthDp / 2f)
                minT = minOf(minT, cy - sz.heightDp / 2f)
                maxR = maxOf(maxR, cx + sz.widthDp / 2f)
                maxB = maxOf(maxB, cy + sz.heightDp / 2f)
            }
            val left = minL - pad
            val top = minT - pad
            val right = maxR + pad
            val bottom = maxB + pad
            val gw = (right - left).coerceAtLeast(16f)
            val gh = (bottom - top).coerceAtLeast(16f)
            val gColor = normalizeHex(group.colorHex, "#6366F1")
            val gType = NodeGroupType.fromKey(group.type)
            val gStyle = NodeGroupStyle.fromKey(group.style)
            val labelText = group.label.trim()

            when (gType) {
                NodeGroupType.BOUNDARY -> {
                    val dash = if (gStyle == NodeGroupStyle.DASHED) " stroke-dasharray=\"10 6\"" else ""
                    sb.append("  <rect x=\"").append(fmt(left)).append("\" y=\"").append(fmt(top))
                        .append("\" width=\"").append(fmt(gw)).append("\" height=\"").append(fmt(gh))
                        .append("\" rx=\"16\" ry=\"16\" fill=\"").append(gColor)
                        .append("\" fill-opacity=\"0.10\" stroke=\"").append(gColor)
                        .append("\" stroke-opacity=\"0.78\" stroke-width=\"2\"").append(dash).append(" />\n")
                    if (labelText.isNotEmpty()) {
                        val lw = (labelText.length * 6.5f + 16f).coerceAtLeast(48f)
                        sb.append("  <rect x=\"").append(fmt(left + 10f)).append("\" y=\"").append(fmt(top - 11f))
                            .append("\" width=\"").append(fmt(lw)).append("\" height=\"20\" rx=\"10\" ry=\"10\" fill=\"")
                            .append(gColor).append("\" />\n")
                        sb.append("  <text x=\"").append(fmt(left + 18f)).append("\" y=\"").append(fmt(top + 3f))
                            .append("\" font-size=\"10\" font-weight=\"700\" fill=\"#FFFFFF\">")
                            .append(escapeXml(labelText)).append("</text>\n")
                    }
                }

                NodeGroupType.SUMMARY -> {
                    val bx = right + 8f
                    val midY = (top + bottom) / 2f
                    val curl = 12f.coerceAtMost(gh * 0.25f)
                    val d = "M ${fmt(bx - curl * 0.5f)} ${fmt(top)} " +
                        "Q ${fmt(bx + curl * 0.3f)} ${fmt(top)} ${fmt(bx + curl * 0.3f)} ${fmt(top + curl)} " +
                        "L ${fmt(bx + curl * 0.3f)} ${fmt(midY - curl)} " +
                        "Q ${fmt(bx + curl * 0.3f)} ${fmt(midY)} ${fmt(bx + curl * 1.15f)} ${fmt(midY)} " +
                        "Q ${fmt(bx + curl * 0.3f)} ${fmt(midY)} ${fmt(bx + curl * 0.3f)} ${fmt(midY + curl)} " +
                        "L ${fmt(bx + curl * 0.3f)} ${fmt(bottom - curl)} " +
                        "Q ${fmt(bx + curl * 0.3f)} ${fmt(bottom)} ${fmt(bx - curl * 0.5f)} ${fmt(bottom)}"
                    sb.append("  <path d=\"").append(d).append("\" fill=\"none\" stroke=\"").append(gColor)
                        .append("\" stroke-width=\"2.4\" stroke-linecap=\"round\" stroke-linejoin=\"round\" />\n")
                    if (labelText.isNotEmpty()) {
                        val lw = (labelText.length * 6.5f + 16f).coerceAtLeast(48f)
                        val lx = right + 26f
                        val ly = midY - 10f
                        sb.append("  <rect x=\"").append(fmt(lx)).append("\" y=\"").append(fmt(ly))
                            .append("\" width=\"").append(fmt(lw)).append("\" height=\"20\" rx=\"10\" ry=\"10\" fill=\"")
                            .append(gColor).append("\" />\n")
                        sb.append("  <text x=\"").append(fmt(lx + 8f)).append("\" y=\"").append(fmt(midY + 3.5f))
                            .append("\" font-size=\"10\" font-weight=\"700\" fill=\"#FFFFFF\">")
                            .append(escapeXml(labelText)).append("</text>\n")
                    }
                }

                NodeGroupType.CALLOUT -> {
                    val tx = (left + right) / 2f
                    val displayLabel = labelText.ifBlank { gType.label }
                    val bw = (displayLabel.length * 6.5f + 22f).coerceIn(68f, 220f)
                    val bh = 24f
                    val bx = tx - bw / 2f
                    val by = top - 34f
                    sb.append("  <polygon points=\"")
                        .append(fmt(tx - 6f)).append(',').append(fmt(by + bh - 1f)).append(' ')
                        .append(fmt(tx)).append(',').append(fmt(top + 8f)).append(' ')
                        .append(fmt(tx + 6f)).append(',').append(fmt(by + bh - 1f))
                        .append("\" fill=\"").append(gColor).append("\" />\n")
                    sb.append("  <rect x=\"").append(fmt(bx)).append("\" y=\"").append(fmt(by))
                        .append("\" width=\"").append(fmt(bw)).append("\" height=\"").append(fmt(bh))
                        .append("\" rx=\"12\" ry=\"12\" fill=\"").append(gColor).append("\" />\n")
                    sb.append("  <text x=\"").append(fmt(tx)).append("\" y=\"").append(fmt(by + 15.5f))
                        .append("\" text-anchor=\"middle\" font-size=\"10\" font-weight=\"700\" fill=\"#FFFFFF\">")
                        .append(escapeXml(displayLabel)).append("</text>\n")
                }
            }
        }

        // 2. Curved / orthogonal / tapered / dashed / dotted branch connectors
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
                toScreen = ::toScreen,
                minHandlePx = 36f,
            )
            val colorHex = normalizeHex(child.colorHex, "#7C9BFF")
            val strokeW = if (spec.isStraightSpine) "3.6" else "2.6"
            val pathData = ConnectorPathBuilder.toSvgPathData(
                style = if (spec.isStraightSpine) ConnectorStyle.CURVED else connectorStyle,
                spec = spec,
                layoutType = layoutType,
                startHalfWidth = 5.0f,
                endHalfWidth = 1.2f,
            )
            if (connectorStyle == ConnectorStyle.TAPERED && !spec.isStraightSpine) {
                sb.append("  <path d=\"").append(pathData).append("\" fill=\"").append(colorHex)
                    .append("\" fill-opacity=\"0.92\" />\n")
            } else {
                val dashAttr = when (connectorStyle) {
                    ConnectorStyle.DASHED -> " stroke-dasharray=\"10 7\""
                    ConnectorStyle.DOTTED -> " stroke-dasharray=\"2 7\""
                    else -> ""
                }
                sb.append("  <path d=\"").append(pathData).append("\" fill=\"none\" stroke=\"")
                    .append(colorHex).append("\" stroke-width=\"").append(strokeW)
                    .append("\" stroke-linecap=\"round\" stroke-linejoin=\"round\"").append(dashAttr).append(" />\n")
            }
        }

        // 3. Cross-Links with shape-aware borders, arrow modes & pill labels
        for (link in links) {
            val from = nodeById[link.fromNodeId] ?: continue
            val to = nodeById[link.toNodeId] ?: continue
            val fromSize = sizes.getValue(from.id)
            val toSize = sizes.getValue(to.id)
            val curve = CrossLinkGeometry.computeCurve(
                fromCenter = toScreen(from.posX, from.posY),
                fromWidth = fromSize.widthDp,
                fromHeight = fromSize.heightDp,
                fromShape = NodeShape.fromKey(from.shape),
                toCenter = toScreen(to.posX, to.posY),
                toWidth = toSize.widthDp,
                toHeight = toSize.heightDp,
                toShape = NodeShape.fromKey(to.shape),
                scale = 1f,
            )
            val lColor = normalizeHex(link.colorHex, "#38BDF8")
            val dash = when (LinkLineStyle.fromKey(link.lineStyle)) {
                LinkLineStyle.SOLID -> ""
                LinkLineStyle.DASHED -> " stroke-dasharray=\"9 6\""
                LinkLineStyle.DOTTED -> " stroke-dasharray=\"2 6\""
            }
            sb.append("  <path d=\"M ").append(fmt(curve.start.x)).append(' ').append(fmt(curve.start.y))
                .append(" Q ").append(fmt(curve.control.x)).append(' ').append(fmt(curve.control.y))
                .append(' ').append(fmt(curve.end.x)).append(' ').append(fmt(curve.end.y))
                .append("\" fill=\"none\" stroke=\"").append(lColor)
                .append("\" stroke-width=\"2\" stroke-linecap=\"round\"").append(dash).append(" />\n")

            val arrowMode = LinkArrowMode.fromKey(link.arrowMode)
            val arrowLen = 9f
            val spread = 0.45f
            if (arrowMode == LinkArrowMode.ONE_WAY || arrowMode == LinkArrowMode.TWO_WAY) {
                val endArrow = CrossLinkGeometry.arrowhead(curve.control, curve.end, arrowLen, spread)
                sb.append("  <polygon points=\"")
                    .append(fmt(endArrow.tip.x)).append(',').append(fmt(endArrow.tip.y)).append(' ')
                    .append(fmt(endArrow.wing1.x)).append(',').append(fmt(endArrow.wing1.y)).append(' ')
                    .append(fmt(endArrow.wing2.x)).append(',').append(fmt(endArrow.wing2.y))
                    .append("\" fill=\"").append(lColor).append("\" />\n")
            }
            if (arrowMode == LinkArrowMode.TWO_WAY) {
                val startArrow = CrossLinkGeometry.arrowhead(curve.control, curve.start, arrowLen, spread)
                sb.append("  <polygon points=\"")
                    .append(fmt(startArrow.tip.x)).append(',').append(fmt(startArrow.tip.y)).append(' ')
                    .append(fmt(startArrow.wing1.x)).append(',').append(fmt(startArrow.wing1.y)).append(' ')
                    .append(fmt(startArrow.wing2.x)).append(',').append(fmt(startArrow.wing2.y))
                    .append("\" fill=\"").append(lColor).append("\" />\n")
            }

            val lbl = link.label.trim()
            if (lbl.isNotEmpty()) {
                val mid = CrossLinkGeometry.evalQuadratic(curve.start, curve.control, curve.end, 0.5f)
                val pw = (lbl.length * 5.8f + 14f).coerceAtLeast(36f)
                sb.append("  <rect x=\"").append(fmt(mid.x - pw / 2f)).append("\" y=\"").append(fmt(mid.y - 9f))
                    .append("\" width=\"").append(fmt(pw)).append("\" height=\"18\" rx=\"9\" fill=\"")
                    .append(pillBgHex).append("\" stroke=\"").append(lColor).append("\" stroke-width=\"1\" />\n")
                sb.append("  <text x=\"").append(fmt(mid.x)).append("\" y=\"").append(fmt(mid.y + 3.5f))
                    .append("\" text-anchor=\"middle\" font-size=\"9.5\" font-weight=\"600\" fill=\"")
                    .append(lColor).append("\">").append(escapeXml(lbl)).append("</text>\n")
            }
        }

        // 4. Node Boxes, Wrapped Text, Priority Dots, Progress Bars & Due Date labels
        val shortDateFmt = SimpleDateFormat("MMM d", Locale.US)
        for (node in visibleNodes) {
            val sz = sizes.getValue(node.id)
            val cx = toX(node.posX)
            val cy = toY(node.posY)
            val w = sz.widthDp
            val h = sz.heightDp
            val left = cx - w / 2f
            val top = cy - h / 2f
            val shapeEnum = NodeShape.fromKey(node.shape)
            val fillHex = normalizeHex(node.colorHex, "#5B7CFA")
            val isUnderlineLeaf = shapeEnum == NodeShape.UNDERLINE_LEAF
            val textHex = if (isUnderlineLeaf) {
                titleHex
            } else {
                normalizeHex(node.textColorHex, NodePalette.readableTextHex(fillHex))
            }
            val strokeAttr = if (node.isFloating) {
                " stroke=\"${if (isUnderlineLeaf) fillHex else textHex}\" stroke-opacity=\"0.75\" stroke-width=\"1.4\" stroke-dasharray=\"5 4\""
            } else {
                " stroke=\"#000000\" stroke-opacity=\"${if (lightBackground) "0.14" else "0.28"}\" stroke-width=\"1\""
            }

            when (shapeEnum) {
                NodeShape.UNDERLINE_LEAF -> {
                    sb.append("  <line x1=\"").append(fmt(left + 4f)).append("\" y1=\"").append(fmt(top + h - 3f))
                        .append("\" x2=\"").append(fmt(left + w - 4f)).append("\" y2=\"").append(fmt(top + h - 3f))
                        .append("\" stroke=\"").append(fillHex)
                        .append("\" stroke-width=\"3\" stroke-linecap=\"round\" />\n")
                }

                NodeShape.CIRCLE -> {
                    val radius = maxOf(w, h) / 2f
                    sb.append("  <circle cx=\"").append(fmt(cx)).append("\" cy=\"").append(fmt(cy))
                        .append("\" r=\"").append(fmt(radius))
                        .append("\" fill=\"").append(fillHex).append('"').append(strokeAttr).append(" />\n")
                }

                NodeShape.HEXAGON -> {
                    val pts = NodeShapeGeometry.hexagonPoints(left, top, w, h)
                    val ptStr = pts.joinToString(" ") { p -> "${fmt(p.x)},${fmt(p.y)}" }
                    sb.append("  <polygon points=\"").append(ptStr)
                        .append("\" fill=\"").append(fillHex).append('"').append(strokeAttr).append(" />\n")
                }

                NodeShape.PILL,
                NodeShape.RECTANGLE,
                NodeShape.ROUNDED -> {
                    val rx = when (shapeEnum) {
                        NodeShape.PILL -> h / 2f
                        NodeShape.RECTANGLE -> 5f
                        else -> if (node.isMainRoot) 18f else 13f
                    }
                    sb.append("  <rect x=\"").append(fmt(left)).append("\" y=\"").append(fmt(top))
                        .append("\" width=\"").append(fmt(w)).append("\" height=\"").append(fmt(h))
                        .append("\" rx=\"").append(fmt(rx)).append("\" ry=\"").append(fmt(rx))
                        .append("\" fill=\"").append(fillHex).append('"').append(strokeAttr).append(" />\n")
                }
            }

            val displayText = buildString {
                if (node.iconEmoji.isNotBlank()) append(node.iconEmoji.trim()).append(' ')
                append(LatexMathHelper.toPlainDisplayString(node.text))
            }
            val lines = displayText.lines().take(3)
            val fontSize = if (node.isMainRoot) 14.5f else 12.2f
            val fontWeight = if (node.isMainRoot) "700" else "600"
            val progress = progressByNodeId[node.id]
            val hasMetaRow = node.priorityEnum.isVisibleBadge || node.hasDueDate ||
                (node.showSubtaskRollup && progress?.hasSubtaskRollup == true)
            val lineHeight = fontSize * 1.25f
            val textBlockH = lines.size * lineHeight
            val firstLineY = cy - textBlockH / 2f + fontSize * 0.78f - (if (hasMetaRow) 5f else 0f)

            lines.forEachIndexed { idx, line ->
                sb.append("  <text x=\"").append(fmt(cx)).append("\" y=\"").append(fmt(firstLineY + idx * lineHeight))
                    .append("\" text-anchor=\"middle\" font-size=\"").append(fmt(fontSize))
                    .append("\" font-weight=\"").append(fontWeight)
                    .append("\" fill=\"").append(textHex).append("\">")
                    .append(escapeXml(line)).append("</text>\n")
            }

            if (hasMetaRow) {
                val metaParts = mutableListOf<String>()
                if (node.priorityEnum.isVisibleBadge) metaParts.add(node.priorityEnum.storageKey)
                if (node.hasDueDate && node.dueDateMs != null) {
                    metaParts.add(shortDateFmt.format(Date(node.dueDateMs)))
                }
                if (node.showSubtaskRollup && progress?.hasSubtaskRollup == true) {
                    metaParts.add("${progress.childDoneCount}/${progress.childTotalCount}")
                }
                sb.append("  <text x=\"").append(fmt(cx)).append("\" y=\"").append(fmt(top + h - 9f))
                    .append("\" text-anchor=\"middle\" font-size=\"8.5\" font-weight=\"600\" fill=\"")
                    .append(textHex).append("\" fill-opacity=\"0.88\">")
                    .append(escapeXml(metaParts.joinToString(" • "))).append("</text>\n")
            }

            if (progress != null && progress.hasAnyProgress) {
                val barW = (w - (if (isUnderlineLeaf) 8f else 20f)).coerceAtLeast(20f)
                val barX = left + (if (isUnderlineLeaf) 4f else 10f)
                val barY = top + h - 4.5f
                val barFillW = barW * progress.fraction.coerceIn(0f, 1f)
                val fillCol = if (progress.percent == 100) "#10B981" else if (isUnderlineLeaf) fillHex else textHex
                sb.append("  <rect x=\"").append(fmt(barX)).append("\" y=\"").append(fmt(barY))
                    .append("\" width=\"").append(fmt(barW)).append("\" height=\"3\" rx=\"1.5\" fill=\"")
                    .append(if (isUnderlineLeaf) fillHex else textHex).append("\" fill-opacity=\"0.25\" />\n")
                if (barFillW > 0.5f) {
                    sb.append("  <rect x=\"").append(fmt(barX)).append("\" y=\"").append(fmt(barY))
                        .append("\" width=\"").append(fmt(barFillW)).append("\" height=\"3\" rx=\"1.5\" fill=\"")
                        .append(fillCol).append("\" />\n")
                }
            }

            if (node.priorityEnum.isVisibleBadge) {
                val pColor = String.format(
                    Locale.US,
                    "#%06X",
                    node.priorityEnum.badgeColor.toArgb() and 0xFFFFFF,
                )
                sb.append("  <circle cx=\"").append(fmt(left + w - 9f)).append("\" cy=\"").append(fmt(top + 9f))
                    .append("\" r=\"4\" fill=\"").append(pColor).append("\" />\n")
            }
        }

        sb.append("</svg>\n")
        return sb.toString()
    }

    /** Escapes all 5 XML special characters cleanly for valid SVG markup. */
    fun escapeXml(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                '"' -> out.append("&quot;")
                '\'' -> out.append("&apos;")
                else -> if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') {
                    out.append(ch)
                }
            }
        }
        return out.toString()
    }

    private fun normalizeHex(raw: String?, fallback: String): String {
        val clean = raw?.trim().orEmpty()
        return if (clean.matches(Regex("^#[0-9A-Fa-f]{6}$"))) clean.uppercase(Locale.US) else fallback
    }
}
