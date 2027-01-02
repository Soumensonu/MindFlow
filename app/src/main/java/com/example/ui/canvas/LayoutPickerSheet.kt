package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConnectorStyle
import com.example.domain.layout.ConnectorPathBuilder
import com.example.domain.layout.MapLayoutType
import com.example.ui.theme.MindFlowTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayoutPickerBottomSheet(
    currentLayout: MapLayoutType,
    onSelectLayout: (MapLayoutType) -> Unit,
    onDismiss: () -> Unit,
    currentConnectorStyle: ConnectorStyle = ConnectorStyle.CURVED,
    onSelectConnectorStyle: ((ConnectorStyle) -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = MindFlowTheme.extras

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onSelectConnectorStyle != null) {
                Text(
                    text = stringResource(R.string.sheet_connector_style_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ConnectorStyle.entries.forEach { styleOption ->
                        val selected = styleOption == currentConnectorStyle
                        val labelRes = when (styleOption) {
                            ConnectorStyle.CURVED -> R.string.connector_curved
                            ConnectorStyle.ORTHOGONAL -> R.string.connector_orthogonal
                            ConnectorStyle.TAPERED -> R.string.connector_tapered
                            ConnectorStyle.DASHED -> R.string.connector_dashed
                            ConnectorStyle.DOTTED -> R.string.connector_dotted
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else extras.subtleBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectConnectorStyle(styleOption) }
                                .testTag("connector_style_${styleOption.storageKey.lowercase()}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                            ) {
                                ConnectorStyleThumbnail(
                                    style = styleOption,
                                    accentColor = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .padding(horizontal = 4.dp),
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Text(
                text = stringResource(R.string.sheet_layout_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.sheet_layout_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))

            MapLayoutType.entries.forEach { layout ->
                val isSelected = layout == currentLayout
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else extras.subtleBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            onSelectLayout(layout)
                            onDismiss()
                        }
                        .testTag("layout_option_${layout.storageKey.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LayoutDiagramThumbnail(
                            layoutType = layout,
                            modifier = Modifier
                                .size(width = 68.dp, height = 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(extras.previewSurface),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = layout.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = layout.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(R.string.cd_selected_layout),
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectorStyleThumbnail(
    style: ConnectorStyle,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val start = Offset(2f, size.height * 0.78f)
        val end = Offset(size.width - 2f, size.height * 0.22f)
        val mx = (start.x + end.x) / 2f
        val cp1 = Offset(mx, start.y)
        val cp2 = Offset(mx, end.y)
        val strokeW = 2.2.dp.toPx()

        when (style) {
            ConnectorStyle.TAPERED -> {
                val poly = ConnectorPathBuilder.taperedPolygonPoints(
                    start = start,
                    cp1 = cp1,
                    cp2 = cp2,
                    end = end,
                    startHalfWidth = 3.8.dp.toPx(),
                    endHalfWidth = 0.8.dp.toPx(),
                    segments = 12,
                )
                val path = Path().apply {
                    poly.forEachIndexed { idx, p ->
                        if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                    }
                    close()
                }
                drawPath(path, color = accentColor)
            }
            ConnectorStyle.ORTHOGONAL -> {
                val pts = ConnectorPathBuilder.orthogonalPoints(start, end, preferVertical = false)
                val path = Path().apply {
                    if (pts.size == 4) {
                        val r = 4.dp.toPx()
                        val pre1 = ConnectorPathBuilder.moveToward(pts[1], pts[0], r)
                        val post1 = ConnectorPathBuilder.moveToward(pts[1], pts[2], r)
                        val pre2 = ConnectorPathBuilder.moveToward(pts[2], pts[1], r)
                        val post2 = ConnectorPathBuilder.moveToward(pts[2], pts[3], r)
                        moveTo(pts[0].x, pts[0].y)
                        lineTo(pre1.x, pre1.y)
                        quadraticTo(pts[1].x, pts[1].y, post1.x, post1.y)
                        lineTo(pre2.x, pre2.y)
                        quadraticTo(pts[2].x, pts[2].y, post2.x, post2.y)
                        lineTo(pts[3].x, pts[3].y)
                    } else {
                        moveTo(start.x, start.y)
                        lineTo(end.x, end.y)
                    }
                }
                drawPath(
                    path = path,
                    color = accentColor,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            else -> {
                val effect = when (style) {
                    ConnectorStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(9f, 6f), 0f)
                    ConnectorStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(2f, 7f), 0f)
                    else -> null
                }
                val path = Path().apply {
                    moveTo(start.x, start.y)
                    cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, end.x, end.y)
                }
                drawPath(
                    path = path,
                    color = accentColor,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, pathEffect = effect),
                )
            }
        }
    }
}

@Composable
private fun LayoutDiagramThumbnail(
    layoutType: MapLayoutType,
    modifier: Modifier = Modifier,
) {
    val rootColor = MaterialTheme.colorScheme.primary
    val branchA = Color(0xFF0EA5E9)
    val branchB = Color(0xFF10B981)
    val branchC = Color(0xFF8B5CF6)

    Canvas(modifier = modifier.padding(6.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)

        fun pill(cx: Float, cy: Float, pw: Float, ph: Float, c: Color) {
            drawRoundRect(
                color = c,
                topLeft = Offset(cx - pw / 2f, cy - ph / 2f),
                size = Size(pw, ph),
                cornerRadius = CornerRadius(ph / 2f, ph / 2f),
            )
        }

        fun curve(x1: Float, y1: Float, x2: Float, y2: Float, c: Color, horizontal: Boolean = true) {
            val path = Path().apply {
                moveTo(x1, y1)
                if (horizontal) {
                    val mx = (x1 + x2) / 2f
                    cubicTo(mx, y1, mx, y2, x2, y2)
                } else {
                    val my = (y1 + y2) / 2f
                    cubicTo(x1, my, x2, my, x2, y2)
                }
            }
            drawPath(path, c, style = stroke)
        }

        when (layoutType) {
            MapLayoutType.TREE_RIGHT -> {
                curve(w * 0.24f, h * 0.5f, w * 0.72f, h * 0.18f, branchA)
                curve(w * 0.24f, h * 0.5f, w * 0.72f, h * 0.5f, branchB)
                curve(w * 0.24f, h * 0.5f, w * 0.72f, h * 0.82f, branchC)
                pill(w * 0.18f, h * 0.5f, w * 0.28f, h * 0.26f, rootColor)
                pill(w * 0.78f, h * 0.18f, w * 0.30f, h * 0.19f, branchA)
                pill(w * 0.78f, h * 0.5f, w * 0.30f, h * 0.19f, branchB)
                pill(w * 0.78f, h * 0.82f, w * 0.30f, h * 0.19f, branchC)
            }

            MapLayoutType.TREE_LEFT -> {
                curve(w * 0.76f, h * 0.5f, w * 0.28f, h * 0.18f, branchA)
                curve(w * 0.76f, h * 0.5f, w * 0.28f, h * 0.5f, branchB)
                curve(w * 0.76f, h * 0.5f, w * 0.28f, h * 0.82f, branchC)
                pill(w * 0.82f, h * 0.5f, w * 0.28f, h * 0.26f, rootColor)
                pill(w * 0.22f, h * 0.18f, w * 0.30f, h * 0.19f, branchA)
                pill(w * 0.22f, h * 0.5f, w * 0.30f, h * 0.19f, branchB)
                pill(w * 0.22f, h * 0.82f, w * 0.30f, h * 0.19f, branchC)
            }

            MapLayoutType.RADIAL -> {
                curve(w * 0.5f, h * 0.5f, w * 0.18f, h * 0.24f, branchA)
                curve(w * 0.5f, h * 0.5f, w * 0.18f, h * 0.76f, branchC)
                curve(w * 0.5f, h * 0.5f, w * 0.82f, h * 0.24f, branchB)
                curve(w * 0.5f, h * 0.5f, w * 0.82f, h * 0.76f, branchA)
                pill(w * 0.5f, h * 0.5f, w * 0.26f, h * 0.28f, rootColor)
                pill(w * 0.16f, h * 0.24f, w * 0.26f, h * 0.20f, branchA)
                pill(w * 0.16f, h * 0.76f, w * 0.26f, h * 0.20f, branchC)
                pill(w * 0.84f, h * 0.24f, w * 0.26f, h * 0.20f, branchB)
                pill(w * 0.84f, h * 0.76f, w * 0.26f, h * 0.20f, branchA)
            }

            MapLayoutType.FLOWER -> {
                val cx = w * 0.5f
                val cy = h * 0.5f
                val rx = w * 0.34f
                val ry = h * 0.35f
                val petalColors = listOf(branchA, branchB, branchC, branchA, branchB, branchC)
                for (i in 0 until 6) {
                    val angle = -PI / 2.0 + i * (2.0 * PI / 6.0)
                    val px = cx + (cos(angle) * rx).toFloat()
                    val py = cy + (sin(angle) * ry).toFloat()
                    val mx = (cx + px) / 2f + (-sin(angle) * 3f).toFloat()
                    val my = (cy + py) / 2f + (cos(angle) * 3f).toFloat()
                    val stem = Path().apply {
                        moveTo(cx, cy)
                        quadraticTo(mx, my, px, py)
                    }
                    drawPath(stem, petalColors[i], style = stroke)
                }
                for (i in 0 until 6) {
                    val angle = -PI / 2.0 + i * (2.0 * PI / 6.0)
                    val px = cx + (cos(angle) * rx).toFloat()
                    val py = cy + (sin(angle) * ry).toFloat()
                    pill(px, py, w * 0.20f, h * 0.18f, petalColors[i])
                }
                drawCircle(color = rootColor, radius = minOf(w, h) * 0.18f, center = Offset(cx, cy))
            }

            MapLayoutType.ORG_CHART -> {
                curve(w * 0.5f, h * 0.28f, w * 0.18f, h * 0.78f, branchA, horizontal = false)
                curve(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.78f, branchB, horizontal = false)
                curve(w * 0.5f, h * 0.28f, w * 0.82f, h * 0.78f, branchC, horizontal = false)
                pill(w * 0.5f, h * 0.22f, w * 0.34f, h * 0.26f, rootColor)
                pill(w * 0.18f, h * 0.80f, w * 0.24f, h * 0.22f, branchA)
                pill(w * 0.5f, h * 0.80f, w * 0.24f, h * 0.22f, branchB)
                pill(w * 0.82f, h * 0.80f, w * 0.24f, h * 0.22f, branchC)
            }

            MapLayoutType.TIMELINE -> {
                // Main horizontal spine
                drawLine(
                    color = rootColor.copy(alpha = 0.75f),
                    start = Offset(w * 0.10f, h * 0.5f),
                    end = Offset(w * 0.90f, h * 0.5f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                // Alternating vertical branches
                drawLine(branchA, Offset(w * 0.42f, h * 0.5f), Offset(w * 0.42f, h * 0.18f), strokeWidth = 1.6.dp.toPx())
                drawLine(branchB, Offset(w * 0.65f, h * 0.5f), Offset(w * 0.65f, h * 0.82f), strokeWidth = 1.6.dp.toPx())
                drawLine(branchC, Offset(w * 0.86f, h * 0.5f), Offset(w * 0.86f, h * 0.18f), strokeWidth = 1.6.dp.toPx())
                pill(w * 0.16f, h * 0.5f, w * 0.24f, h * 0.26f, rootColor)
                pill(w * 0.42f, h * 0.5f, w * 0.18f, h * 0.20f, branchA)
                pill(w * 0.42f, h * 0.17f, w * 0.20f, h * 0.18f, branchA)
                pill(w * 0.65f, h * 0.5f, w * 0.18f, h * 0.20f, branchB)
                pill(w * 0.65f, h * 0.83f, w * 0.20f, h * 0.18f, branchB)
                pill(w * 0.86f, h * 0.5f, w * 0.18f, h * 0.20f, branchC)
                pill(w * 0.86f, h * 0.17f, w * 0.20f, h * 0.18f, branchC)
            }

            MapLayoutType.FISHBONE -> {
                // Horizontal spine leading right to problem head
                drawLine(rootColor.copy(alpha = 0.85f), Offset(w * 0.08f, h * 0.5f), Offset(w * 0.78f, h * 0.5f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                // Angled cause ribs
                drawLine(branchA, Offset(w * 0.30f, h * 0.18f), Offset(w * 0.42f, h * 0.5f), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                drawLine(branchB, Offset(w * 0.46f, h * 0.82f), Offset(w * 0.58f, h * 0.5f), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                drawLine(branchC, Offset(w * 0.56f, h * 0.18f), Offset(w * 0.68f, h * 0.5f), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
                pill(w * 0.84f, h * 0.5f, w * 0.24f, h * 0.28f, rootColor)
                pill(w * 0.24f, h * 0.17f, w * 0.26f, h * 0.18f, branchA)
                pill(w * 0.40f, h * 0.83f, w * 0.26f, h * 0.18f, branchB)
                pill(w * 0.54f, h * 0.17f, w * 0.26f, h * 0.18f, branchC)
            }

            MapLayoutType.BRACE_MAP -> {
                // Curly brace path connecting root to children
                val brace = Path().apply {
                    moveTo(w * 0.44f, h * 0.18f)
                    cubicTo(w * 0.36f, h * 0.18f, w * 0.40f, h * 0.5f, w * 0.32f, h * 0.5f)
                    cubicTo(w * 0.40f, h * 0.5f, w * 0.36f, h * 0.82f, w * 0.44f, h * 0.82f)
                }
                drawPath(brace, color = rootColor.copy(alpha = 0.8f), style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                pill(w * 0.18f, h * 0.5f, w * 0.26f, h * 0.28f, rootColor)
                pill(w * 0.66f, h * 0.18f, w * 0.38f, h * 0.19f, branchA)
                pill(w * 0.66f, h * 0.5f, w * 0.38f, h * 0.19f, branchB)
                pill(w * 0.66f, h * 0.82f, w * 0.38f, h * 0.19f, branchC)
            }

            MapLayoutType.MATRIX -> {
                // Clean 2D table cells
                pill(w * 0.20f, h * 0.22f, w * 0.28f, h * 0.20f, branchA)
                pill(w * 0.54f, h * 0.22f, w * 0.30f, h * 0.20f, rootColor.copy(alpha = 0.35f))
                pill(w * 0.86f, h * 0.22f, w * 0.24f, h * 0.20f, rootColor.copy(alpha = 0.25f))
                pill(w * 0.20f, h * 0.51f, w * 0.28f, h * 0.20f, branchB)
                pill(w * 0.54f, h * 0.51f, w * 0.30f, h * 0.20f, branchB.copy(alpha = 0.35f))
                pill(w * 0.86f, h * 0.51f, w * 0.24f, h * 0.20f, branchB.copy(alpha = 0.25f))
                pill(w * 0.20f, h * 0.80f, w * 0.28f, h * 0.20f, branchC)
                pill(w * 0.54f, h * 0.80f, w * 0.30f, h * 0.20f, branchC.copy(alpha = 0.35f))
                pill(w * 0.86f, h * 0.80f, w * 0.24f, h * 0.20f, branchC.copy(alpha = 0.25f))
            }
        }
    }
}
