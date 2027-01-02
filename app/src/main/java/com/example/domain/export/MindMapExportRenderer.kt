package com.example.domain.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.data.local.LinkArrowMode
import com.example.data.local.LinkLineStyle
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.domain.content.LatexMathHelper
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.BezierAnchorHelper
import com.example.domain.layout.CrossLinkGeometry
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.NodeShapeGeometry
import com.example.domain.layout.WorldPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Off-screen high-resolution Mind Map renderer producing crisp PNG/JPG Bitmaps,
 * auto-oriented PDF documents, and zero-permission FileProvider share intents.
 */
object MindMapExportRenderer {
    private const val EXPORT_CACHE_DIR = "mindflow_exports"
    private const val MAX_BITMAP_SIDE_PX = 3600
    private const val MAX_BITMAP_PIXELS = 9_000_000L

    private fun exportCacheDir(context: Context): File =
        File(context.cacheDir, EXPORT_CACHE_DIR).apply { if (!exists()) mkdirs() }

    suspend fun renderToBitmap(
        map: MindMapEntity,
        allNodes: List<NodeEntity>,
        links: List<NodeLinkEntity>,
        progressByNodeId: Map<Long, NodeProgress>,
        lightBackground: Boolean,
        includeDotGrid: Boolean,
    ): Bitmap = withContext(Dispatchers.Default) {
        val visibleIds = NodeGeometry.computeVisibleNodeIds(allNodes)
        val visibleNodes = allNodes.filter { it.id in visibleIds }
        val hiddenCounts = NodeGeometry.computeHiddenDescendantCounts(allNodes)
        val layoutType = MapLayoutType.fromKey(map.layoutType)

        val bounds = NodeGeometry.computeBounds(visibleNodes, extraPaddingDp = 76f)
            ?: com.example.domain.layout.WorldBounds(-240f, -160f, 240f, 160f)

        val titleReserveWorld = 56f
        val worldW = bounds.width.coerceAtLeast(320f)
        val worldH = (bounds.height + titleReserveWorld).coerceAtLeast(220f)

        // Choose crisp scale up to 3px/dp capped safely to avoid OOM on giant 100+ node maps
        var pxPerDp = 2.6f
        val maxSideScale = min(MAX_BITMAP_SIDE_PX / worldW, MAX_BITMAP_SIDE_PX / worldH)
        pxPerDp = min(pxPerDp, maxSideScale)
        val maxAreaScale = kotlin.math.sqrt(MAX_BITMAP_PIXELS.toDouble() / (worldW * worldH)).toFloat()
        pxPerDp = min(pxPerDp, maxAreaScale).coerceAtLeast(0.75f)

        val bmpWidth = (worldW * pxPerDp).roundToInt().coerceIn(480, MAX_BITMAP_SIDE_PX)
        val bmpHeight = (worldH * pxPerDp).roundToInt().coerceIn(360, MAX_BITMAP_SIDE_PX)

        val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Colors matching MindFlow Dark Obsidian or Crisp Light Print theme
        val bgColor = if (lightBackground) Color.parseColor("#F8FAFC") else Color.parseColor("#0F1117")
        val dotColor = if (lightBackground) Color.parseColor("#CBD5E1") else Color.parseColor("#2A3246")
        val titleColor = if (lightBackground) Color.parseColor("#0F172A") else Color.parseColor("#EDF0F7")
        val subtitleColor = if (lightBackground) Color.parseColor("#64748B") else Color.parseColor("#8E97AD")
        val pillBgColor = if (lightBackground) Color.parseColor("#FFFFFF") else Color.parseColor("#1A1F2E")

        canvas.drawColor(bgColor)

        if (includeDotGrid) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dotColor
                style = Paint.Style.FILL
            }
            val step = 28f * pxPerDp
            val r = (1.3f * pxPerDp).coerceIn(1f, 3.5f)
            var y = step / 2f
            while (y < bmpHeight) {
                var x = step / 2f
                while (x < bmpWidth) {
                    canvas.drawCircle(x, y, r, dotPaint)
                    x += step
                }
                y += step
            }
        }

        val originX = -bounds.left * pxPerDp
        val originY = (-bounds.top + titleReserveWorld) * pxPerDp

        val toScreen: (Float, Float) -> Offset = { wx, wy ->
            Offset(
                x = originX + wx * pxPerDp,
                y = originY + wy * pxPerDp,
            )
        }

        val sizes = visibleNodes.associate { it.id to NodeGeometry.estimateNodeSizeDp(it) }
        val nodeById = visibleNodes.associateBy { it.id }

        // Title Header watermark
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = titleColor
            textSize = 20f * pxPerDp
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = subtitleColor
            textSize = 11f * pxPerDp
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText(map.title, 28f * pxPerDp, 32f * pxPerDp, headerPaint)
        canvas.drawText(
            "MindFlow • ${layoutType.label} • ${visibleNodes.size} nodes",
            28f * pxPerDp,
            49f * pxPerDp,
            metaPaint,
        )

        // 1. Draw layout-aware color-matched Cubic Bezier branches
        val branchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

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
                minHandlePx = 36f * pxPerDp,
            )
            val path = Path().apply {
                moveTo(spec.start.x, spec.start.y)
                if (spec.isStraightSpine) {
                    lineTo(spec.end.x, spec.end.y)
                } else {
                    cubicTo(spec.cp1.x, spec.cp1.y, spec.cp2.x, spec.cp2.y, spec.end.x, spec.end.y)
                }
            }
            val colorInt = NodePalette.parseColor(child.colorHex).toArgb()
            if (!lightBackground) {
                glowPaint.color = Color.argb(38, Color.red(colorInt), Color.green(colorInt), Color.blue(colorInt))
                glowPaint.strokeWidth = 7f * pxPerDp
                canvas.drawPath(path, glowPaint)
            }
            branchPaint.color = colorInt
            branchPaint.strokeWidth = if (spec.isStraightSpine) 3.8f * pxPerDp else 2.8f * pxPerDp
            canvas.drawPath(path, branchPaint)
        }

        // 2. Draw Cross-Links with arrowheads and midpoint pill labels
        val linkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 2.2f * pxPerDp
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pillBgColor
            style = Paint.Style.FILL
        }
        val pillBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * pxPerDp
        }
        val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 9.5f * pxPerDp
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val nodeBoundsPx = visibleNodes.map { node ->
            val c = toScreen(node.posX, node.posY)
            val sz = sizes.getValue(node.id)
            val pad = 10f * pxPerDp
            val hw = (sz.widthDp * pxPerDp) / 2f + pad
            val hh = (sz.heightDp * pxPerDp) / 2f + pad
            RectF(c.x - hw, c.y - hh, c.x + hw, c.y + hh)
        }

        for (link in links) {
            val from = nodeById[link.fromNodeId] ?: continue
            val to = nodeById[link.toNodeId] ?: continue
            val pFromCenter = toScreen(from.posX, from.posY)
            val pTarget = toScreen(to.posX, to.posY)
            val dx = pTarget.x - pFromCenter.x
            val dy = pTarget.y - pFromCenter.y
            val dist = hypot(dx, dy).coerceAtLeast(1f)
            val nx = -dy / dist
            val ny = dx / dist
            val arch = (dist * 0.22f).coerceIn(32f * pxPerDp, 120f * pxPerDp)
            val cx = (pFromCenter.x + pTarget.x) / 2f + nx * arch
            val cy = (pFromCenter.y + pTarget.y) / 2f + ny * arch

            val fromSize = sizes.getValue(from.id)
            val fRx = (fromSize.widthDp * pxPerDp) / 2f + 4f * pxPerDp
            val fRy = (fromSize.heightDp * pxPerDp) / 2f + 4f * pxPerDp
            val sx = cx - pFromCenter.x
            val sy = cy - pFromCenter.y
            val sLen = hypot(sx, sy).coerceAtLeast(1f)
            val sux = sx / sLen
            val suy = sy / sLen
            val sHit = 1f / hypot(sux / fRx, suy / fRy).coerceAtLeast(0.001f)
            val startX = pFromCenter.x + sux * sHit
            val startY = pFromCenter.y + suy * sHit

            val toSize = sizes.getValue(to.id)
            val rx = (toSize.widthDp * pxPerDp) / 2f + 6f * pxPerDp
            val ry = (toSize.heightDp * pxPerDp) / 2f + 6f * pxPerDp
            val tx = pTarget.x - cx
            val ty = pTarget.y - cy
            val tLen = hypot(tx, ty).coerceAtLeast(1f)
            val ux = tx / tLen
            val uy = ty / tLen
            val hitFactor = 1f / hypot(ux / rx, uy / ry).coerceAtLeast(0.001f)
            val endX = pTarget.x - ux * hitFactor
            val endY = pTarget.y - uy * hitFactor

            val linkColor = NodePalette.parseColor(link.colorHex).toArgb()
            linkPaint.color = linkColor
            linkPaint.pathEffect = when (LinkLineStyle.fromKey(link.lineStyle)) {
                LinkLineStyle.SOLID -> null
                LinkLineStyle.DASHED -> DashPathEffect(floatArrayOf(12f * pxPerDp, 8f * pxPerDp), 0f)
                LinkLineStyle.DOTTED -> DashPathEffect(floatArrayOf(3f * pxPerDp, 8f * pxPerDp), 0f)
            }
            val lPath = Path().apply {
                moveTo(startX, startY)
                quadTo(cx, cy, endX, endY)
            }
            canvas.drawPath(lPath, linkPaint)

            val arrowMode = LinkArrowMode.fromKey(link.arrowMode)
            val arrowLen = 10f * pxPerDp
            val spread = 0.48f
            arrowPaint.color = linkColor
            if (arrowMode == LinkArrowMode.ONE_WAY || arrowMode == LinkArrowMode.TWO_WAY) {
                val endArrow = CrossLinkGeometry.arrowhead(Offset(cx, cy), Offset(endX, endY), arrowLen, spread)
                val aPath = Path().apply {
                    moveTo(endArrow.tip.x, endArrow.tip.y)
                    lineTo(endArrow.wing1.x, endArrow.wing1.y)
                    lineTo(endArrow.wing2.x, endArrow.wing2.y)
                    close()
                }
                canvas.drawPath(aPath, arrowPaint)
            }
            if (arrowMode == LinkArrowMode.TWO_WAY) {
                val startArrow = CrossLinkGeometry.arrowhead(Offset(cx, cy), Offset(startX, startY), arrowLen, spread)
                val saPath = Path().apply {
                    moveTo(startArrow.tip.x, startArrow.tip.y)
                    lineTo(startArrow.wing1.x, startArrow.wing1.y)
                    lineTo(startArrow.wing2.x, startArrow.wing2.y)
                    close()
                }
                canvas.drawPath(saPath, arrowPaint)
            }

            if (link.label.isNotBlank()) {
                pillTextPaint.color = linkColor
                val tw = pillTextPaint.measureText(link.label)
                val padX = 7f * pxPerDp
                val padY = 4f * pxPerDp
                val halfW = tw / 2f + padX
                val halfH = 6f * pxPerDp + padY

                val candidates = listOf(
                    0.50f to 16f, 0.50f to -16f,
                    0.50f to 30f, 0.50f to -30f,
                    0.38f to 22f, 0.62f to 22f,
                    0.38f to -22f, 0.62f to -22f,
                    0.50f to 46f, 0.50f to -46f,
                    0.50f to 0f,
                )
                var midX = 0.25f * startX + 0.5f * cx + 0.25f * endX
                var midY = 0.25f * startY + 0.5f * cy + 0.25f * endY
                var bestOverlap = Float.MAX_VALUE
                for ((t, nOffDp) in candidates) {
                    val u = 1f - t
                    val bx = u * u * startX + 2f * u * t * cx + t * t * endX + nx * nOffDp * pxPerDp
                    val by = u * u * startY + 2f * u * t * cy + t * t * endY + ny * nOffDp * pxPerDp
                    val cand = RectF(bx - halfW, by - halfH, bx + halfW, by + halfH)
                    var area = 0f
                    for (nr in nodeBoundsPx) {
                        val ox = (minOf(cand.right, nr.right) - maxOf(cand.left, nr.left)).coerceAtLeast(0f)
                        val oy = (minOf(cand.bottom, nr.bottom) - maxOf(cand.top, nr.top)).coerceAtLeast(0f)
                        area += ox * oy
                    }
                    if (area == 0f) {
                        midX = bx
                        midY = by
                        break
                    }
                    if (area < bestOverlap) {
                        bestOverlap = area
                        midX = bx
                        midY = by
                    }
                }

                val rect = RectF(
                    midX - halfW,
                    midY - halfH,
                    midX + halfW,
                    midY + halfH,
                )
                canvas.drawRoundRect(rect, 8f * pxPerDp, 8f * pxPerDp, pillBgPaint)
                pillBorderPaint.color = linkColor
                canvas.drawRoundRect(rect, 8f * pxPerDp, 8f * pxPerDp, pillBorderPaint)
                canvas.drawText(link.label, midX - tw / 2f, midY + 3f * pxPerDp, pillTextPaint)
            }
        }

        // 3. Draw Node Cards (rounded/pill/rectangle, emojis, thumbnail, tags, progress bar, badge)
        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val barTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val barFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val dotBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

        for (node in visibleNodes) {
            val est = sizes.getValue(node.id)
            val center = toScreen(node.posX, node.posY)
            val w = est.widthDp * pxPerDp
            val h = est.heightDp * pxPerDp
            val left = center.x - w / 2f
            val top = center.y - h / 2f
            val rect = RectF(left, top, left + w, top + h)

            val shapeEnum = NodeShape.fromKey(node.shape)
            val fillInt = NodePalette.parseColor(node.colorHex).toArgb()
            val textInt = if (shapeEnum == NodeShape.UNDERLINE_LEAF) {
                if (lightBackground) Color.parseColor("#0F172A") else Color.parseColor("#EDF0F7")
            } else {
                NodePalette.parseColor(node.textColorHex, androidx.compose.ui.graphics.Color.White).toArgb()
            }

            when (shapeEnum) {
                NodeShape.UNDERLINE_LEAF -> {
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = fillInt
                        style = Paint.Style.STROKE
                        strokeWidth = 3f * pxPerDp
                        strokeCap = Paint.Cap.ROUND
                    }
                    canvas.drawLine(left + 4f * pxPerDp, top + h - 3f * pxPerDp, left + w - 4f * pxPerDp, top + h - 3f * pxPerDp, linePaint)
                }
                NodeShape.CIRCLE -> {
                    val radius = maxOf(w, h) / 2f
                    cardFillPaint.color = fillInt
                    canvas.drawCircle(center.x, center.y, radius, cardFillPaint)
                    cardBorderPaint.color = Color.argb(if (lightBackground) 40 else 65, 255, 255, 255)
                    cardBorderPaint.strokeWidth = 1f * pxPerDp
                    canvas.drawCircle(center.x, center.y, radius, cardBorderPaint)
                }
                NodeShape.HEXAGON -> {
                    val pts = NodeShapeGeometry.hexagonPoints(left, top, w, h)
                    val hexPath = Path().apply {
                        pts.forEachIndexed { idx, p -> if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                        close()
                    }
                    cardFillPaint.color = fillInt
                    canvas.drawPath(hexPath, cardFillPaint)
                    cardBorderPaint.color = Color.argb(if (lightBackground) 40 else 65, 255, 255, 255)
                    cardBorderPaint.strokeWidth = 1f * pxPerDp
                    canvas.drawPath(hexPath, cardBorderPaint)
                }
                NodeShape.PILL,
                NodeShape.RECTANGLE,
                NodeShape.ROUNDED -> {
                    val cornerR = when (shapeEnum) {
                        NodeShape.PILL -> h / 2f
                        NodeShape.RECTANGLE -> 6f * pxPerDp
                        else -> 14f * pxPerDp
                    }
                    cardFillPaint.color = fillInt
                    canvas.drawRoundRect(rect, cornerR, cornerR, cardFillPaint)

                    if (node.isFloating) {
                        cardBorderPaint.color = Color.argb(190, Color.red(textInt), Color.green(textInt), Color.blue(textInt))
                        cardBorderPaint.strokeWidth = 1.6f * pxPerDp
                        cardBorderPaint.pathEffect = DashPathEffect(floatArrayOf(6f * pxPerDp, 5f * pxPerDp), 0f)
                        canvas.drawRoundRect(rect, cornerR, cornerR, cardBorderPaint)
                        cardBorderPaint.pathEffect = null
                    } else {
                        cardBorderPaint.color = Color.argb(if (lightBackground) 40 else 65, 255, 255, 255)
                        cardBorderPaint.strokeWidth = 1f * pxPerDp
                        canvas.drawRoundRect(rect, cornerR, cornerR, cardBorderPaint)
                    }
                }
            }

            var contentTop = top + 9f * pxPerDp

            // Optional embedded offline thumbnail
            val imgPath = node.imagePath
            if (!imgPath.isNullOrBlank() && File(imgPath).exists()) {
                val thumb = decodeSmallThumbnail(imgPath, (w * 0.85f).roundToInt().coerceIn(48, 220))
                if (thumb != null) {
                    val thumbW = (w - 18f * pxPerDp).coerceAtLeast(24f)
                    val thumbH = 38f * pxPerDp
                    val dst = RectF(left + 9f * pxPerDp, contentTop, left + 9f * pxPerDp + thumbW, contentTop + thumbH)
                    canvas.save()
                    val clip = Path().apply { addRoundRect(dst, 6f * pxPerDp, 6f * pxPerDp, Path.Direction.CW) }
                    canvas.clipPath(clip)
                    canvas.drawBitmap(thumb, null, dst, null)
                    canvas.restore()
                    thumb.recycle()
                    contentTop += thumbH + 5f * pxPerDp
                }
            }

            val displayText = buildString {
                if (node.iconEmoji.isNotBlank()) append(node.iconEmoji.trim()).append(' ')
                append(LatexMathHelper.toPlainDisplayString(node.text))
            }
            textPaint.color = textInt
            textPaint.textSize = (if (node.isMainRoot) 14.5f else 12.5f) * pxPerDp
            textPaint.typeface = Typeface.create(
                Typeface.DEFAULT,
                if (node.isMainRoot) Typeface.BOLD else Typeface.NORMAL,
            )

            val availTextW = (w - 22f * pxPerDp).roundToInt().coerceAtLeast(20)
            val staticLayout = StaticLayout.Builder.obtain(
                displayText,
                0,
                displayText.length,
                textPaint,
                availTextW,
            )
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(3)
                .setIncludePad(false)
                .build()

            val progress = progressByNodeId[node.id]
            val hasProgress = progress != null && progress.hasAnyProgress
            val tags = NodeTagsCodec.decode(node.tagsJson)
            val extraBottom = (if (hasProgress) 10f else 0f) + (if (tags.isNotEmpty()) 7f else 0f)
            val textY = if (!node.imagePath.isNullOrBlank()) {
                contentTop
            } else {
                center.y - (staticLayout.height + extraBottom * pxPerDp) / 2f
            }

            canvas.save()
            canvas.translate(left + 11f * pxPerDp, textY.coerceAtLeast(top + 6f * pxPerDp))
            staticLayout.draw(canvas)
            canvas.restore()

            var footerY = textY.coerceAtLeast(top + 6f * pxPerDp) + staticLayout.height + 5f * pxPerDp
            if (hasProgress && progress != null) {
                val trackRect = RectF(
                    left + 14f * pxPerDp,
                    footerY,
                    left + w - 14f * pxPerDp,
                    footerY + 4f * pxPerDp,
                )
                barTrackPaint.color = Color.argb(60, Color.red(textInt), Color.green(textInt), Color.blue(textInt))
                canvas.drawRoundRect(trackRect, 2f * pxPerDp, 2f * pxPerDp, barTrackPaint)
                val fillW = trackRect.width() * progress.fraction
                if (fillW > 1f) {
                    barFillPaint.color = textInt
                    canvas.drawRoundRect(
                        RectF(trackRect.left, trackRect.top, trackRect.left + fillW, trackRect.bottom),
                        2f * pxPerDp,
                        2f * pxPerDp,
                        barFillPaint,
                    )
                }
                footerY += 8f * pxPerDp
            }

            if (tags.isNotEmpty()) {
                val dotR = 2.6f * pxPerDp
                val gap = 7.5f * pxPerDp
                val showTags = tags.take(4)
                val totalDotsW = (showTags.size - 1) * gap
                var dxDot = center.x - totalDotsW / 2f
                showTags.forEach { t ->
                    dotBadgePaint.color = NodeTagsCodec.tagColor(t).toArgb()
                    canvas.drawCircle(dxDot, footerY, dotR, dotBadgePaint)
                    dxDot += gap
                }
            }

            // Voice note (mic) & active reminder (bell) corner badges
            val hasVoice = node.hasVoiceNote
            val hasReminder = node.hasReminder
            if (hasVoice || hasReminder) {
                val badgeR = 7.5f * pxPerDp
                var badgeCx = left + w - 4f * pxPerDp
                val badgeCy = top + 3f * pxPerDp
                val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = Color.WHITE
                    strokeWidth = 1.25f * pxPerDp
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val iconFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = Color.WHITE
                }
                if (hasReminder) {
                    dotBadgePaint.color = Color.parseColor("#D97706")
                    canvas.drawCircle(badgeCx, badgeCy, badgeR, dotBadgePaint)
                    // Minimal bell vector glyph
                    val bellPath = Path().apply {
                        moveTo(badgeCx - 3f * pxPerDp, badgeCy + 1.8f * pxPerDp)
                        lineTo(badgeCx - 2.3f * pxPerDp, badgeCy - 1.2f * pxPerDp)
                        quadTo(badgeCx, badgeCy - 4.4f * pxPerDp, badgeCx + 2.3f * pxPerDp, badgeCy - 1.2f * pxPerDp)
                        lineTo(badgeCx + 3f * pxPerDp, badgeCy + 1.8f * pxPerDp)
                        close()
                    }
                    canvas.drawPath(bellPath, iconFill)
                    canvas.drawCircle(badgeCx, badgeCy + 3.0f * pxPerDp, 1.0f * pxPerDp, iconFill)
                    badgeCx -= (badgeR * 2f + 2f * pxPerDp)
                }
                if (hasVoice) {
                    dotBadgePaint.color = Color.parseColor("#0D9488")
                    canvas.drawCircle(badgeCx, badgeCy, badgeR, dotBadgePaint)
                    // Minimal microphone capsule glyph
                    val micRect = RectF(
                        badgeCx - 1.6f * pxPerDp,
                        badgeCy - 3.6f * pxPerDp,
                        badgeCx + 1.6f * pxPerDp,
                        badgeCy + 0.6f * pxPerDp,
                    )
                    canvas.drawRoundRect(micRect, 1.6f * pxPerDp, 1.6f * pxPerDp, iconFill)
                    canvas.drawArc(
                        RectF(
                            badgeCx - 3.0f * pxPerDp,
                            badgeCy - 1.4f * pxPerDp,
                            badgeCx + 3.0f * pxPerDp,
                            badgeCy + 2.2f * pxPerDp,
                        ),
                        0f,
                        180f,
                        false,
                        iconPaint,
                    )
                    canvas.drawLine(badgeCx, badgeCy + 2.2f * pxPerDp, badgeCx, badgeCy + 3.8f * pxPerDp, iconPaint)
                }
            }

            val hidden = hiddenCounts[node.id] ?: 0
            if (hidden > 0) {
                val bx = left + w + 2f * pxPerDp
                val by = center.y
                val br = 10f * pxPerDp
                canvas.drawCircle(bx, by, br, pillBgPaint)
                pillBorderPaint.color = fillInt
                canvas.drawCircle(bx, by, br, pillBorderPaint)
                pillTextPaint.color = titleColor
                val badgeTxt = "+$hidden"
                val btw = pillTextPaint.measureText(badgeTxt)
                canvas.drawText(badgeTxt, bx - btw / 2f, by + 3.5f * pxPerDp, pillTextPaint)
            }
        }

        bitmap
    }

    private fun decodeSmallThumbnail(path: String, maxPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxDim / sample > maxPx) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveBitmapToCache(
        context: Context,
        bitmap: Bitmap,
        baseName: String,
        isJpg: Boolean,
    ): File = withContext(Dispatchers.IO) {
        val ext = if (isJpg) "jpg" else "png"
        val file = File(exportCacheDir(context), "${sanitizeFileName(baseName)}.$ext")
        FileOutputStream(file).use { out ->
            val fmt = if (isJpg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
            bitmap.compress(fmt, if (isJpg) 94 else 100, out)
            out.flush()
        }
        file
    }

    suspend fun renderToPdfCache(
        context: Context,
        map: MindMapEntity,
        bitmap: Bitmap,
        baseName: String,
        lightBackground: Boolean,
    ): File = withContext(Dispatchers.IO) {
        val isLandscape = bitmap.width >= bitmap.height
        val pageW = if (isLandscape) 842 else 595
        val pageH = if (isLandscape) 595 else 842
        val margin = 28f
        val headerH = 38f
        val footerH = 22f

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val bg = if (lightBackground) Color.WHITE else Color.parseColor("#0F1117")
        val fg = if (lightBackground) Color.parseColor("#0F172A") else Color.parseColor("#EDF0F7")
        val muted = if (lightBackground) Color.parseColor("#64748B") else Color.parseColor("#8E97AD")
        c.drawColor(bg)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 9f
        }
        c.drawText(map.title, margin, margin + 18f, titlePaint)

        val availW = pageW - margin * 2f
        val availH = pageH - margin * 2f - headerH - footerH
        val fitScale = min(availW / bitmap.width.toFloat(), availH / bitmap.height.toFloat())
        val drawW = bitmap.width * fitScale
        val drawH = bitmap.height * fitScale
        val drawLeft = margin + (availW - drawW) / 2f
        val drawTop = margin + headerH + (availH - drawH) / 2f

        val dst = RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
        c.drawBitmap(bitmap, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))

        c.drawText(
            "Exported from MindFlow (100% Offline)",
            margin,
            pageH - margin + 6f,
            footerPaint,
        )
        doc.finishPage(page)

        val outFile = File(exportCacheDir(context), "${sanitizeFileName(baseName)}.pdf")
        FileOutputStream(outFile).use { out ->
            doc.writeTo(out)
            out.flush()
        }
        doc.close()
        outFile
    }

    suspend fun writeTextToCache(
        context: Context,
        content: String,
        fileName: String,
    ): File = withContext(Dispatchers.IO) {
        val file = File(exportCacheDir(context), fileName)
        file.writeText(content, Charsets.UTF_8)
        file
    }

    fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun sanitizeFileName(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifEmpty { "mindflow_map" }
}
