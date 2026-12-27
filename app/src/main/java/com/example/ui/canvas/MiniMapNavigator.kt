package com.example.ui.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NodeEntity
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.WorldSizeDp
import com.example.ui.theme.MindFlowTheme
import kotlin.math.max

/**
 * Interactive collapsible corner mini-map overlay showing the full node layout,
 * current viewport rectangle, and supporting tap/drag to pan the main canvas.
 */
@Composable
fun MiniMapNavigator(
    expanded: Boolean,
    nodes: List<NodeEntity>,
    measuredSizesDp: Map<Long, WorldSizeDp>,
    panOffsetPx: Offset,
    scale: Float,
    viewportSize: IntSize,
    onToggleExpanded: () -> Unit,
    onPanToWorldPoint: (worldX: Float, worldY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val density = LocalDensity.current.density
    val latestOnPan by rememberUpdatedState(onPanToWorldPoint)

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = !expanded,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Surface(
                onClick = onToggleExpanded,
                shape = RoundedCornerShape(14.dp),
                color = extras.toolbarSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, extras.subtleBorder),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("minimap_toggle_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Map,
                        contentDescription = stringResource(R.string.cd_toggle_minimap),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val bounds = remember(nodes, measuredSizesDp) {
                NodeGeometry.computeBounds(nodes, measuredSizesDp, extraPaddingDp = 120f)
            }
            val mapById = remember(nodes) { nodes.associateBy { it.id } }
            val primaryColor = MaterialTheme.colorScheme.primary

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extras.toolbarSurface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, extras.subtleBorder),
                shadowElevation = 8.dp,
                modifier = Modifier
                    .width(156.dp)
                    .testTag("minimap_overlay"),
            ) {
                Column(modifier = Modifier.padding(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.label_minimap),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        IconButton(
                            onClick = onToggleExpanded,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_toggle_minimap),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                            .pointerInput(bounds) {
                                if (bounds == null) return@pointerInput
                                val mapTapToWorld: (Offset) -> Unit = { local ->
                                    val pad = 8f
                                    val drawW = (size.width - pad * 2f).coerceAtLeast(1f)
                                    val drawH = (size.height - pad * 2f).coerceAtLeast(1f)
                                    val fitScale = minOf(drawW / max(bounds.width, 1f), drawH / max(bounds.height, 1f))
                                    val offsetX = (size.width - bounds.width * fitScale) / 2f
                                    val offsetY = (size.height - bounds.height * fitScale) / 2f
                                    val wx = bounds.left + (local.x - offsetX) / fitScale
                                    val wy = bounds.top + (local.y - offsetY) / fitScale
                                    if (wx.isFinite() && wy.isFinite()) {
                                        latestOnPan(wx, wy)
                                    }
                                }
                                detectTapGestures { offset -> mapTapToWorld(offset) }
                            }
                            .pointerInput(bounds) {
                                if (bounds == null) return@pointerInput
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val local = change.position
                                    val pad = 8f
                                    val drawW = (size.width - pad * 2f).coerceAtLeast(1f)
                                    val drawH = (size.height - pad * 2f).coerceAtLeast(1f)
                                    val fitScale = minOf(drawW / max(bounds.width, 1f), drawH / max(bounds.height, 1f))
                                    val offsetX = (size.width - bounds.width * fitScale) / 2f
                                    val offsetY = (size.height - bounds.height * fitScale) / 2f
                                    val wx = bounds.left + (local.x - offsetX) / fitScale
                                    val wy = bounds.top + (local.y - offsetY) / fitScale
                                    if (wx.isFinite() && wy.isFinite()) {
                                        latestOnPan(wx, wy)
                                    }
                                }
                            },
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            if (bounds == null || nodes.isEmpty()) return@Canvas
                            val pad = 8f
                            val drawW = (size.width - pad * 2f).coerceAtLeast(1f)
                            val drawH = (size.height - pad * 2f).coerceAtLeast(1f)
                            val fitScale = minOf(drawW / max(bounds.width, 1f), drawH / max(bounds.height, 1f))
                            val offsetX = (size.width - bounds.width * fitScale) / 2f
                            val offsetY = (size.height - bounds.height * fitScale) / 2f

                            fun toMini(wx: Float, wy: Float) = Offset(
                                x = offsetX + (wx - bounds.left) * fitScale,
                                y = offsetY + (wy - bounds.top) * fitScale,
                            )

                            // Tiny connector lines
                            for (node in nodes) {
                                val pId = node.parentId ?: continue
                                val parent = mapById[pId] ?: continue
                                drawLine(
                                    color = NodePalette.parseColor(node.colorHex, primaryColor).copy(alpha = 0.55f),
                                    start = toMini(parent.posX, parent.posY),
                                    end = toMini(node.posX, node.posY),
                                    strokeWidth = 1.4f,
                                )
                            }

                            // Node dots
                            for (node in nodes) {
                                val pt = toMini(node.posX, node.posY)
                                val r = if (node.isMainRoot) 4f else 2.6f
                                drawCircle(
                                    color = NodePalette.parseColor(node.colorHex, primaryColor),
                                    radius = r,
                                    center = pt,
                                )
                            }

                            // Current viewport rectangle
                            if (viewportSize.width > 0 && viewportSize.height > 0 && scale > 0f && density > 0f) {
                                val worldLeft = (-viewportSize.width / 2f - panOffsetPx.x) / (density * scale)
                                val worldTop = (-viewportSize.height / 2f - panOffsetPx.y) / (density * scale)
                                val worldRight = (viewportSize.width / 2f - panOffsetPx.x) / (density * scale)
                                val worldBottom = (viewportSize.height / 2f - panOffsetPx.y) / (density * scale)

                                val tl = toMini(worldLeft, worldTop)
                                val br = toMini(worldRight, worldBottom)
                                val rectLeft = tl.x.coerceIn(0f, size.width - 6f)
                                val rectTop = tl.y.coerceIn(0f, size.height - 6f)
                                val rectW = (br.x - tl.x).coerceIn(10f, size.width - rectLeft)
                                val rectH = (br.y - tl.y).coerceIn(8f, size.height - rectTop)

                                drawRoundRect(
                                    color = primaryColor.copy(alpha = 0.14f),
                                    topLeft = Offset(rectLeft, rectTop),
                                    size = Size(rectW, rectH),
                                    cornerRadius = CornerRadius(4f, 4f),
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = if (extras.isDark) 0.85f else 0.7f),
                                    topLeft = Offset(rectLeft, rectTop),
                                    size = Size(rectW, rectH),
                                    cornerRadius = CornerRadius(4f, 4f),
                                    style = Stroke(width = 1.6f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
