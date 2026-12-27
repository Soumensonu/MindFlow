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
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import com.example.data.local.NodeShape
import com.example.data.media.ImageAttachmentStorage
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.NodePalette
import com.example.domain.layout.WorldPoint
import com.example.domain.layout.WorldSizeDp
import com.example.ui.theme.MindFlowTheme
import kotlin.math.roundToInt

@Composable
fun MindMapNodeCard(
    node: NodeEntity,
    worldPosition: WorldPoint,
    viewportCenterPx: IntOffset,
    panOffsetPx: androidx.compose.ui.geometry.Offset,
    scale: Float,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    isLinkSource: Boolean,
    isSearchHighlighted: Boolean,
    isDimmedBySearch: Boolean,
    hasCrossLink: Boolean,
    progress: NodeProgress,
    hiddenDescendantCount: Int,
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
) {
    val density = LocalDensity.current
    val densityValue = density.density
    val extras = MindFlowTheme.extras
    val isRoot = node.isMainRoot

    val latestScale by rememberUpdatedState(scale)
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnDragBy by rememberUpdatedState(onDragByWorldDp)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val latestOnDragCancel by rememberUpdatedState(onDragCancel)

    var measuredPx by remember { mutableStateOf(IntSize.Zero) }
    var thumbnail by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(node.imagePath) {
        thumbnail = node.imagePath?.let { imageStorage.loadImageBitmap(it, maxDimensionPx = 360) }
    }

    val tags = remember(node.tagsJson) { NodeTagsCodec.decode(node.tagsJson) }
    val hasNote = node.note.isNotBlank()
    val hasUrl = node.url.isNotBlank()
    val showIndicators = hasNote || hasUrl || hasCrossLink || tags.isNotEmpty() || progress.hasAnyProgress

    val nodeShape: Shape = when (NodeShape.fromKey(node.shape)) {
        NodeShape.ROUNDED -> RoundedCornerShape(if (isRoot) 20.dp else 14.dp)
        NodeShape.PILL -> CircleShape
        NodeShape.RECTANGLE -> RoundedCornerShape(4.dp)
    }

    val backgroundColor = remember(node.colorHex) {
        NodePalette.parseColor(node.colorHex, Color(0xFF5B7CFA))
    }
    val textColor = remember(node.textColorHex, node.colorHex) {
        NodePalette.parseColor(node.textColorHex, NodePalette.parseColor(NodePalette.readableTextHex(node.colorHex)))
    }

    val borderStroke = when {
        isSearchHighlighted -> BorderStroke(3.5.dp, Color(0xFFFBBF24))
        isLinkSource -> BorderStroke(3.dp, Color(0xFF38BDF8))
        isSelected -> BorderStroke(3.dp, extras.selectionHalo)
        isRoot -> BorderStroke(1.5.dp, Color.White.copy(alpha = 0.28f))
        node.isFloating -> BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f))
        else -> BorderStroke(1.dp, Color.Black.copy(alpha = if (extras.isDark) 0.28f else 0.10f))
    }

    val worldCenterX = worldPosition.x * densityValue
    val worldCenterY = worldPosition.y * densityValue
    val screenCenterX = viewportCenterPx.x + panOffsetPx.x + worldCenterX * scale
    val screenCenterY = viewportCenterPx.y + panOffsetPx.y + worldCenterY * scale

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
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .alpha(if (isDimmedBySearch && !isSelected && !isSearchHighlighted) 0.32f else 1f),
        contentAlignment = Alignment.Center,
    ) {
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
                    onDoubleTap = { latestOnDoubleTap() },
                    onLongPress = { latestOnLongPress() },
                )
            }
            .then(
                if (isSelected) {
                    Modifier.pointerInput(node.id, true) {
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
            .testTag("node_card_${node.id}")

        Surface(
            shape = nodeShape,
            color = backgroundColor,
            border = borderStroke,
            shadowElevation = if (isSelected || isSearchHighlighted) 12.dp else if (isRoot) 8.dp else 4.dp,
            modifier = nodeSurfaceModifier,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(
                        min = NodeGeometry.NODE_MIN_WIDTH_DP.dp,
                        max = if (isRoot) NodeGeometry.ROOT_MAX_WIDTH_DP.dp else NodeGeometry.NODE_MAX_WIDTH_DP.dp,
                    )
                    .padding(
                        horizontal = if (isRoot) 20.dp else 14.dp,
                        vertical = if (isRoot) 12.dp else 9.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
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

                // Title with optional Emoji prefix
                val displayText = remember(node.iconEmoji, node.text) {
                    if (node.iconEmoji.isNotBlank()) "${node.iconEmoji} ${node.text}" else node.text
                }
                Text(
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
                )

                // Compact Rich Indicators & Auto Progress Roll-up Bar
                if (showIndicators) {
                    Spacer(modifier = Modifier.height(6.dp))
                    if (progress.hasAnyProgress) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { progress.fraction },
                                strokeCap = StrokeCap.Round,
                                color = textColor,
                                trackColor = textColor.copy(alpha = 0.25f),
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(4.dp)
                                    .clip(CircleShape),
                            )
                            Text(
                                text = "${progress.percent}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = textColor.copy(alpha = 0.9f),
                            )
                        }
                    }

                    if (hasNote || hasUrl || hasCrossLink || tags.isNotEmpty()) {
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

        // Collapse / Expand count badge (e.g., "+3") when node is collapsed
        if (node.isCollapsed && hiddenDescendantCount > 0) {
            val badgeDescription = stringResource(R.string.cd_node_collapse_badge, hiddenDescendantCount)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                border = BorderStroke(1.5.dp, backgroundColor),
                shadowElevation = 4.dp,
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
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
}
