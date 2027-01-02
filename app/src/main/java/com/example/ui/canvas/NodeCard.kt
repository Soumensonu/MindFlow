package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.NodeEntity
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.data.media.ImageAttachmentStorage
import com.example.domain.content.NodeMathSummary
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.WorldPoint
import com.example.domain.layout.WorldSizeDp
import com.example.ui.theme.MindFlowTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MindMapNodeCard(
    node: NodeEntity,
    worldPosition: WorldPoint,
    viewportCenterPx: IntOffset,
    panOffsetPx: Offset,
    scale: Float,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    isLinkSource: Boolean,
    isSearchHighlighted: Boolean,
    isDimmedBySearch: Boolean,
    isDimmedByPresentation: Boolean = false,
    hasCrossLink: Boolean,
    progress: NodeProgress,
    autoNumber: String? = null,
    sumSummary: NodeMathSummary? = null,
    handDrawnStyle: Boolean = false,
    isLayoutLocked: Boolean = false,
    isExploreMode: Boolean = false,
    hasChildren: Boolean = false,
    hiddenDescendantCount: Int,
    transitionAlpha: Float = 1f,
    transitionScale: Float = 1f,
    imageStorage: ImageAttachmentStorage,
    onMeasuredSizeDp: (WorldSizeDp) -> Unit,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
    onDragByWorldDp: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onExpandBadgeClick: () -> Unit,
    onImageClick: (String) -> Unit,
    onInterMapLinkTap: ((Long, Long) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val densityValue = density.density
    val haptics = LocalHapticFeedback.current
    val extras = MindFlowTheme.extras
    val isRoot = node.isMainRoot

    val latestScale by rememberUpdatedState(scale)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnDragBy by rememberUpdatedState(onDragByWorldDp)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)
    val latestLocked by rememberUpdatedState(isLayoutLocked)

    var measuredPx by remember { mutableStateOf(IntSize.Zero) }
    var thumbnail by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(node.imagePath) {
        thumbnail = node.imagePath?.let { imageStorage.loadImageBitmap(it, maxDimensionPx = 360) }
    }

    val tags = remember(node.tagsJson) { NodeTagsCodec.decode(node.tagsJson) }
    val hasNote = node.note.isNotBlank()
    val hasUrl = node.url.isNotBlank()
    val hasVoice = node.hasVoiceNote
    val hasReminder = node.hasReminder
    val hasSum = sumSummary?.hasAnyNumeric == true
    val hasPriorityBadge = node.priorityEnum.isVisibleBadge
    val hasDueDate = node.hasDueDate
    val hasSubtaskRollupBadge = node.showSubtaskRollup && progress.hasSubtaskRollup
    val showIndicators = hasNote || hasUrl || hasVoice || hasReminder || hasCrossLink ||
        node.hasInterMapLink || tags.isNotEmpty() || progress.hasAnyProgress || hasSum ||
        hasPriorityBadge || hasDueDate || hasSubtaskRollupBadge || node.isTaskDone

    val nodeShapeEnum = NodeShape.fromKey(node.shape)
    val isUnderlineLeaf = nodeShapeEnum == NodeShape.UNDERLINE_LEAF
    val isCircleNode = nodeShapeEnum == NodeShape.CIRCLE
    val isHexagonNode = nodeShapeEnum == NodeShape.HEXAGON

    val hexagonShape = remember {
        androidx.compose.foundation.shape.GenericShape { size, _ ->
            val pts = com.example.domain.layout.NodeShapeGeometry.hexagonPoints(0f, 0f, size.width, size.height)
            pts.forEachIndexed { idx, p ->
                if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
            close()
        }
    }

    val nodeShape: Shape = when (nodeShapeEnum) {
        NodeShape.ROUNDED -> RoundedCornerShape(if (isRoot) 20.dp else 14.dp)
        NodeShape.PILL -> CircleShape
        NodeShape.RECTANGLE -> RoundedCornerShape(4.dp)
        NodeShape.UNDERLINE_LEAF -> RoundedCornerShape(8.dp)
        NodeShape.CIRCLE -> CircleShape
        NodeShape.HEXAGON -> hexagonShape
    }

    val backgroundColor = remember(node.colorHex) {
        NodePalette.parseColor(node.colorHex, Color(0xFF5B7CFA))
    }
    val surfaceFillColor = if (isUnderlineLeaf) {
        when {
            isSearchHighlighted -> Color(0xFFFBBF24).copy(alpha = if (extras.isDark) 0.16f else 0.18f)
            isLinkSource -> Color(0xFF38BDF8).copy(alpha = if (extras.isDark) 0.14f else 0.14f)
            isSelected -> backgroundColor.copy(alpha = if (extras.isDark) 0.18f else 0.12f)
            else -> Color.Transparent
        }
    } else {
        backgroundColor
    }
    val textColor = if (isUnderlineLeaf) {
        MaterialTheme.colorScheme.onBackground
    } else {
        remember(node.textColorHex, node.colorHex) {
            NodePalette.parseColor(node.textColorHex, NodePalette.parseColor(NodePalette.readableTextHex(node.colorHex)))
        }
    }

    val borderStroke = when {
        isUnderlineLeaf || isHexagonNode -> null
        isSearchHighlighted -> BorderStroke(3.dp, Color(0xFFFBBF24))
        isLinkSource -> BorderStroke(2.5.dp, Color(0xFF38BDF8))
        isSelected -> BorderStroke(2.25.dp, extras.selectionHalo)
        handDrawnStyle -> null
        isRoot -> BorderStroke(1.dp, Color.White.copy(alpha = if (extras.isDark) 0.34f else 0.45f))
        node.isFloating -> BorderStroke(1.dp, Color.White.copy(alpha = if (extras.isDark) 0.36f else 0.42f))
        else -> BorderStroke(0.75.dp, Color.White.copy(alpha = if (extras.isDark) 0.22f else 0.30f))
    }

    val worldCenterX = worldPosition.x * densityValue
    val worldCenterY = worldPosition.y * densityValue
    val screenCenterX = viewportCenterPx.x + panOffsetPx.x + worldCenterX * scale
    val screenCenterY = viewportCenterPx.y + panOffsetPx.y + worldCenterY * scale

    val finalAlpha = when {
        isDimmedByPresentation -> 0.20f
        isDimmedBySearch && !isSelected && !isSearchHighlighted -> 0.32f
        else -> 1f
    } * transitionAlpha.coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .zIndex(
                when {
                    isSearchHighlighted -> 15f
                    isSelected -> 10f
                    isRoot -> 5f
                    else -> 1f
                }
            )
            .offset {
                IntOffset(
                    x = (screenCenterX - measuredPx.width / 2f).roundToInt(),
                    y = (screenCenterY - measuredPx.height / 2f).roundToInt(),
                )
            }
            .graphicsLayer {
                val combinedScale = scale * transitionScale.coerceIn(0.1f, 1.5f)
                scaleX = combinedScale
                scaleY = combinedScale
                transformOrigin = TransformOrigin.Center
            }
            .alpha(finalAlpha),
        contentAlignment = Alignment.Center,
    ) {
        val sketchyModifier = if (handDrawnStyle && !isUnderlineLeaf) {
            Modifier.drawWithContent {
                drawContent()
                val sketchColor = if (isSelected) extras.selectionHalo else textColor.copy(alpha = 0.72f)
                val path = buildSketchyBorderPath(size.width, size.height, node.id, wobblePx = 2.6f)
                drawPath(
                    path = path,
                    color = sketchColor,
                    style = Stroke(width = if (isSelected) 4.2f else 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        } else {
            Modifier
        }

        val shapeOutlineModifier = when {
            isHexagonNode -> Modifier.drawWithContent {
                drawContent()
                val pts = com.example.domain.layout.NodeShapeGeometry.hexagonPoints(0f, 0f, size.width, size.height)
                val hexPath = Path().apply {
                    pts.forEachIndexed { idx, p -> if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                    close()
                }
                val strokeColor = when {
                    isSearchHighlighted -> Color(0xFFFBBF24)
                    isLinkSource -> Color(0xFF38BDF8)
                    isSelected -> extras.selectionHalo
                    extras.isDark -> Color.White.copy(alpha = 0.28f)
                    else -> Color.Black.copy(alpha = 0.16f)
                }
                val strokeW = when {
                    isSearchHighlighted -> 3.5.dp.toPx()
                    isLinkSource || isSelected -> 3.dp.toPx()
                    else -> 1.25.dp.toPx()
                }
                drawPath(
                    path = hexPath,
                    color = strokeColor,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            isUnderlineLeaf -> Modifier.drawWithContent {
                drawContent()
                val lineColor = when {
                    isSearchHighlighted -> Color(0xFFFBBF24)
                    isLinkSource -> Color(0xFF38BDF8)
                    isSelected -> extras.selectionHalo
                    else -> backgroundColor
                }
                val lineH = if (isSelected || isSearchHighlighted || isLinkSource) 3.8.dp.toPx() else 2.6.dp.toPx()
                val y = size.height - lineH / 2f
                drawLine(
                    color = lineColor.copy(alpha = if (progress.hasAnyProgress) 0.30f else 0.95f),
                    start = Offset(2.dp.toPx(), y),
                    end = Offset(size.width - 2.dp.toPx(), y),
                    strokeWidth = lineH,
                    cap = StrokeCap.Round,
                )
                if (progress.hasAnyProgress) {
                    val fillColor = if (progress.percent == 100) Color(0xFF10B981) else lineColor
                    val endX = 2.dp.toPx() + (size.width - 4.dp.toPx()) * progress.fraction.coerceIn(0f, 1f)
                    drawLine(
                        color = fillColor,
                        start = Offset(2.dp.toPx(), y),
                        end = Offset(endX, y),
                        strokeWidth = lineH,
                        cap = StrokeCap.Round,
                    )
                }
            }

            else -> Modifier
        }

        val nodeSurfaceModifier = Modifier
            .onSizeChanged { size ->
                if (size != measuredPx) {
                    measuredPx = size
                    onMeasuredSizeDp(
                        WorldSizeDp(
                            widthDp = size.width / densityValue,
                            heightDp = size.height / densityValue,
                        )
                    )
                }
            }
            .pointerInput(node.id) {
                detectTapGestures(
                    onTap = { latestOnTap() },
                    onDoubleTap = {
                        if (!latestLocked) latestOnDoubleTap()
                    },
                    onLongPress = {
                        if (!latestLocked) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            latestOnLongPress()
                        }
                    },
                )
            }
            .then(
                if (isSelected && !isLayoutLocked && !isExploreMode) {
                    Modifier.pointerInput(node.id, true, false) {
                        detectDragGestures(
                            onDragEnd = { latestOnDragEnd() },
                            onDragCancel = { latestOnDragCancel() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val dxDp = dragAmount.x / densityValue
                                val dyDp = dragAmount.y / densityValue
                                if (dxDp.isFinite() && dyDp.isFinite() && latestScale > 0f) {
                                    latestOnDragBy(dxDp, dyDp)
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                }
            )
            .then(sketchyModifier)
            .then(shapeOutlineModifier)
            .testTag("node_card_${node.id}")

        val glassSheenModifier = if (!isUnderlineLeaf && !isHexagonNode && !handDrawnStyle) {
            Modifier.drawWithContent {
                val topSheen = androidx.compose.ui.graphics.Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (extras.isDark) 0.16f else 0.22f),
                        Color.Transparent,
                        Color.Black.copy(alpha = if (extras.isDark) 0.12f else 0.04f),
                    ),
                )
                drawContent()
                drawRect(brush = topSheen)
            }
        } else {
            Modifier
        }

        val progressBarModifier = if (progress.hasAnyProgress && !isUnderlineLeaf && !isCircleNode) {
            val barColor = if (progress.percent == 100) Color(0xFF10B981) else textColor.copy(alpha = 0.96f)
            val barTrack = textColor.copy(alpha = 0.18f)
            val barFraction = progress.fraction.coerceIn(0f, 1f)
            Modifier.drawWithContent {
                drawContent()
                val barHeight = 2.8.dp.toPx()
                val topY = size.height - barHeight
                drawRect(
                    color = barTrack,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, barHeight),
                )
                drawRect(
                    color = barColor,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * barFraction, barHeight),
                )
            }
        } else {
            Modifier
        }

        val hPad = when {
            isHexagonNode -> if (isRoot) 30.dp else 24.dp
            isCircleNode -> 18.dp
            isUnderlineLeaf -> 8.dp
            isRoot -> 20.dp
            else -> 14.dp
        }
        val vTopPad = when {
            isCircleNode -> 18.dp
            isUnderlineLeaf -> 6.dp
            isRoot -> 12.dp
            else -> 9.dp
        }
        val vBottomPad = when {
            isCircleNode -> 18.dp
            isUnderlineLeaf -> 8.dp
            progress.hasAnyProgress -> if (isRoot) 14.dp else 12.dp
            isRoot -> 12.dp
            else -> 9.dp
        }

        val glowShadowColor = when {
            isSearchHighlighted -> Color(0xFFFBBF24)
            isLinkSource -> Color(0xFF38BDF8)
            isSelected -> extras.selectionHalo
            isRoot -> backgroundColor
            else -> if (extras.isDark) backgroundColor.copy(alpha = 0.45f) else Color(0xFF0F172A).copy(alpha = 0.25f)
        }

        Surface(
            shape = nodeShape,
            color = surfaceFillColor,
            border = borderStroke,
            shadowElevation = when {
                isUnderlineLeaf -> 0.dp
                isSelected || isSearchHighlighted || isLinkSource -> 16.dp
                isRoot -> 12.dp
                else -> 6.dp
            },
            modifier = nodeSurfaceModifier
                .then(
                    if (!isUnderlineLeaf && (isSelected || isSearchHighlighted || isLinkSource || isRoot)) {
                        Modifier.graphicsLayer {
                            ambientShadowColor = glowShadowColor
                            spotShadowColor = glowShadowColor
                        }
                    } else {
                        Modifier
                    },
                )
                .then(glassSheenModifier)
                .then(progressBarModifier),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(
                        min = if (isCircleNode) 82.dp else NodeGeometry.NODE_MIN_WIDTH_DP.dp,
                        max = when {
                            isCircleNode -> 136.dp
                            isRoot -> NodeGeometry.ROOT_MAX_WIDTH_DP.dp
                            else -> NodeGeometry.NODE_MAX_WIDTH_DP.dp
                        },
                    )
                    .padding(
                        start = hPad,
                        end = hPad,
                        top = vTopPad,
                        bottom = vBottomPad,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Attached Image Thumbnail (offline internal storage)
                if (thumbnail != null && node.imagePath != null) {
                    Image(
                        bitmap = thumbnail!!,
                        contentDescription = stringResource(R.string.cd_node_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onImageClick(node.imagePath) },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // Title with optional Auto-Number & Emoji prefix
                val displayText = remember(autoNumber, node.iconEmoji, node.text) {
                    buildString {
                        if (!autoNumber.isNullOrBlank()) {
                            append(autoNumber)
                            append(' ')
                        }
                        if (node.iconEmoji.isNotBlank()) {
                            append(node.iconEmoji)
                            append(' ')
                        }
                        append(node.text)
                    }
                }
                LatexRichText(
                    text = displayText,
                    style = if (isRoot) {
                        MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                        )
                    } else {
                        MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp,
                        )
                    },
                    color = textColor,
                    textAlign = TextAlign.Center,
                    mathBlockBackground = Color.Black.copy(alpha = 0.16f),
                )

                // Compact Rich Indicators, Priority/Due/Roll-up chips & SUM Roll-up
                if (showIndicators) {
                    if (hasPriorityBadge || hasDueDate || hasSubtaskRollupBadge || node.isTaskDone) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (node.isTaskDone) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = stringResource(R.string.task_done_label),
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                            if (hasPriorityBadge) {
                                val pColor = node.priorityEnum.badgeColor
                                val pLabelRes = when (node.priorityEnum) {
                                    NodePriority.LOW -> R.string.priority_low
                                    NodePriority.MEDIUM -> R.string.priority_medium
                                    NodePriority.HIGH -> R.string.priority_high
                                    NodePriority.URGENT -> R.string.priority_urgent
                                    NodePriority.NONE -> R.string.priority_none
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = pColor.copy(alpha = 0.24f),
                                    border = BorderStroke(0.75.dp, pColor.copy(alpha = 0.7f)),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(pColor),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = stringResource(pLabelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = textColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            if (hasDueDate && node.dueDateMs != null) {
                                val overdue = node.isOverdue
                                val shortDate = remember(node.dueDateMs) {
                                    SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(node.dueDateMs))
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (overdue) Color(0xFFEF4444).copy(alpha = 0.28f)
                                    else Color.Black.copy(alpha = 0.20f),
                                    border = if (overdue) BorderStroke(0.75.dp, Color(0xFFEF4444)) else null,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CalendarToday,
                                            contentDescription = null,
                                            tint = if (overdue) Color(0xFFFCA5A5) else textColor.copy(alpha = 0.9f),
                                            modifier = Modifier.size(9.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = shortDate,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = if (overdue) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (overdue) Color(0xFFFEE2E2) else textColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                            if (hasSubtaskRollupBadge) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.20f),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AccountTree,
                                            contentDescription = null,
                                            tint = textColor.copy(alpha = 0.85f),
                                            modifier = Modifier.size(9.dp),
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "${progress.childDoneCount}/${progress.childTotalCount}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                            color = textColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (progress.hasAnyProgress) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${progress.percent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = textColor.copy(alpha = 0.88f),
                        )
                    }

                    if (hasSum && sumSummary != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.22f),
                        ) {
                            Text(
                                text = "Σ ${sumSummary.formattedTotal()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = textColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (hasNote || hasUrl || hasVoice || hasReminder || hasCrossLink || tags.isNotEmpty() || node.hasInterMapLink) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            tags.take(3).forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .size(6.5.dp)
                                        .clip(CircleShape)
                                        .background(NodeTagsCodec.tagColor(tag)),
                                )
                            }
                            if (hasNote) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = "Has note",
                                    tint = textColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (hasVoice) {
                                Icon(
                                    imageVector = Icons.Outlined.Mic,
                                    contentDescription = stringResource(R.string.cd_has_voice_note),
                                    tint = textColor.copy(alpha = 0.92f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (hasReminder) {
                                val isPast = (node.reminderAtMs ?: 0L) < System.currentTimeMillis()
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = stringResource(R.string.cd_has_reminder),
                                    tint = if (isPast) Color(0xFFFBBF24) else textColor.copy(alpha = 0.92f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (progress.hasOwnTasks) {
                                Icon(
                                    imageVector = Icons.Outlined.Checklist,
                                    contentDescription = "Has checklist",
                                    tint = textColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (hasUrl) {
                                Icon(
                                    imageVector = Icons.Outlined.Public,
                                    contentDescription = "Has URL",
                                    tint = textColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (hasCrossLink) {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = "Linked node",
                                    tint = textColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            if (node.hasInterMapLink && onInterMapLinkTap != null) {
                                Surface(
                                    shape = CircleShape,
                                    color = textColor.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            onInterMapLinkTap(node.linkedMapId!!, node.linkedNodeId!!)
                                        }
                                        .testTag("intermap_link_chip_${node.id}"),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                            contentDescription = stringResource(R.string.cd_jump_linked_map),
                                            tint = textColor,
                                            modifier = Modifier.size(10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Small Floating badge
        if (node.isFloating) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.dp, backgroundColor),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-12).dp),
            ) {
                Text(
                    text = stringResource(R.string.badge_floating),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
        }

        // Crisp high-contrast corner Note indicator badge dot for instant visual scanning
        if (hasNote) {
            val noteCd = stringResource(R.string.cd_node_has_note)
            Surface(
                shape = CircleShape,
                color = extras.glassSurfaceStrong,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.80f)),
                shadowElevation = 5.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-6).dp)
                    .size(20.dp)
                    .semantics { contentDescription = noteCd }
                    .testTag("node_note_badge_${node.id}"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.StickyNote2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }

        // Multi-select checkmark pill badge
        if (isMultiSelectMode && isSelected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-6).dp, y = (-6).dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .testTag("multiselect_badge_${node.id}"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Compact frosted glass collapse / expand count pills: "+N" when collapsed, "−" when expanded with children
        if (node.isCollapsed && hiddenDescendantCount > 0) {
            val badgeDescription = stringResource(R.string.cd_node_collapse_badge, hiddenDescendantCount)
            Surface(
                shape = CircleShape,
                color = extras.glassSurfaceStrong,
                border = BorderStroke(1.dp, backgroundColor.copy(alpha = 0.90f)),
                shadowElevation = 5.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 18.dp)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onExpandBadgeClick)
                    .semantics { contentDescription = badgeDescription }
                    .testTag("collapse_badge_${node.id}"),
            ) {
                Text(
                    text = "+$hiddenDescendantCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                )
            }
        } else if (!node.isCollapsed && hasChildren && !isDimmedByPresentation && (!isLayoutLocked || isExploreMode)) {
            val collapseCd = stringResource(R.string.cd_node_collapse_action)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 16.dp)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onExpandBadgeClick)
                    .semantics { contentDescription = collapseCd }
                    .testTag("collapse_minus_badge_${node.id}"),
            ) {
                Surface(
                    shape = CircleShape,
                    color = extras.glassSurfaceStrong,
                    border = BorderStroke(0.9.dp, backgroundColor.copy(alpha = 0.78f)),
                    shadowElevation = 4.dp,
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(20.dp),
                    ) {
                        Text(
                            text = "−",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                lineHeight = 13.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

private fun buildSketchyBorderPath(width: Float, height: Float, seed: Long, wobblePx: Float): Path {
    val path = Path()
    val s = (seed * 31L).toFloat()
    fun wob(idx: Int): Float = sin(s + idx * 1.73f) * wobblePx
    val inset = 2f
    path.moveTo(inset + wob(1), inset + wob(2))
    path.quadraticTo(width * 0.5f, inset + wob(3) * 1.2f, width - inset + wob(4), inset + wob(5))
    path.quadraticTo(width - inset + wob(6) * 1.2f, height * 0.5f, width - inset + wob(7), height - inset + wob(8))
    path.quadraticTo(width * 0.5f, height - inset + wob(9) * 1.2f, inset + wob(10), height - inset + wob(11))
    path.quadraticTo(inset + wob(12) * 1.2f, height * 0.5f, inset + wob(1), inset + wob(2))
    path.close()
    return path
}
