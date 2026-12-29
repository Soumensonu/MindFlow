package com.example.ui.canvas

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.MindFlowTheme

private val ToolbarShape = RoundedCornerShape(26.dp)
private val ActionPillShape = RoundedCornerShape(16.dp)

@Composable
private fun Floating3DToolbarContainer(
    accentBorder: Boolean = false,
    testTag: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val isDark = extras.isDark
    val containerBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xF5252B3E),
                Color(0xF5171C29),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFCFFFFFF),
                Color(0xFCF2F5FC),
            ),
        )
    }
    val rimBrush = if (accentBorder) {
        Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
            ),
        )
    } else if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                extras.subtleBorder.copy(alpha = 0.75f),
                Color.Black.copy(alpha = 0.28f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFD8E0F0),
                Color(0xFFC5D0E8),
            ),
        )
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .shadow(
                elevation = if (isDark) 20.dp else 14.dp,
                shape = ToolbarShape,
                ambientColor = if (isDark) Color.Black else Color(0xFF334155),
                spotColor = if (isDark) Color.Black else Color(0xFF1E3A8A).copy(alpha = 0.26f),
            )
            .clip(ToolbarShape)
            .background(containerBrush)
            .border(width = 1.dp, brush = rimBrush, shape = ToolbarShape)
            .testTag(testTag),
    ) {
        content()
    }
}

@Composable
fun ContextualToolbar(
    isMainRootNode: Boolean,
    isStandaloneNode: Boolean,
    hasChildren: Boolean,
    isCollapsed: Boolean,
    hasNote: Boolean = false,
    isLayoutLocked: Boolean = false,
    onAddChild: () -> Unit,
    onAddSibling: () -> Unit,
    onEdit: () -> Unit,
    onNote: (() -> Unit)? = null,
    onDetails: () -> Unit,
    onAiExpand: (() -> Unit)? = null,
    onFindGaps: (() -> Unit)? = null,
    onGroup: (() -> Unit)? = null,
    onLink: () -> Unit,
    onColor: () -> Unit,
    onShape: () -> Unit,
    onToggleCollapse: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    var lastTappedKey by remember { mutableStateOf<String?>(null) }

    Floating3DToolbarContainer(
        testTag = "contextual_toolbar",
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarActionButton(
                icon = Icons.Outlined.SubdirectoryArrowRight,
                label = stringResource(R.string.action_add_child),
                enabled = !isLayoutLocked,
                isHighlighted = lastTappedKey == "add_child",
                tint = MaterialTheme.colorScheme.primary,
                onClick = {
                    lastTappedKey = "add_child"
                    onAddChild()
                },
                testTag = "toolbar_add_child",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.AddCircleOutline,
                label = stringResource(R.string.action_add_sibling),
                enabled = !isStandaloneNode && !isLayoutLocked,
                isHighlighted = lastTappedKey == "add_sibling",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "add_sibling"
                    onAddSibling()
                },
                testTag = "toolbar_add_sibling",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Edit,
                label = stringResource(R.string.action_edit),
                enabled = !isLayoutLocked,
                isHighlighted = lastTappedKey == "edit",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "edit"
                    onEdit()
                },
                testTag = "toolbar_edit",
            )
            if (onNote != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.StickyNote2,
                    label = stringResource(R.string.action_note),
                    enabled = true,
                    isHighlighted = hasNote || lastTappedKey == "note",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        lastTappedKey = "note"
                        onNote()
                    },
                    testTag = "toolbar_note",
                )
            }
            ToolbarActionButton(
                icon = Icons.Outlined.Description,
                label = stringResource(R.string.action_details),
                enabled = true,
                isHighlighted = lastTappedKey == "details",
                tint = MaterialTheme.colorScheme.secondary,
                onClick = {
                    lastTappedKey = "details"
                    onDetails()
                },
                testTag = "toolbar_details",
            )
            if (onAiExpand != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.AutoAwesome,
                    label = stringResource(R.string.action_ai_short),
                    enabled = !isLayoutLocked,
                    isHighlighted = lastTappedKey == "ai",
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = {
                        lastTappedKey = "ai"
                        onAiExpand()
                    },
                    testTag = "toolbar_ai_expand",
                )
            }
            if (onFindGaps != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.Psychology,
                    label = stringResource(R.string.ghost_toolbar_action),
                    enabled = !isLayoutLocked,
                    isHighlighted = lastTappedKey == "gaps",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = {
                        lastTappedKey = "gaps"
                        onFindGaps()
                    },
                    testTag = "toolbar_find_gaps",
                )
            }
            if (onGroup != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.Workspaces,
                    label = stringResource(R.string.action_group),
                    enabled = !isLayoutLocked,
                    isHighlighted = lastTappedKey == "group",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = {
                        lastTappedKey = "group"
                        onGroup()
                    },
                    testTag = "toolbar_group",
                )
            }
            ToolbarActionButton(
                icon = Icons.Outlined.Link,
                label = stringResource(R.string.action_link),
                enabled = !isLayoutLocked,
                isHighlighted = lastTappedKey == "link",
                tint = MaterialTheme.colorScheme.secondary,
                onClick = {
                    lastTappedKey = "link"
                    onLink()
                },
                testTag = "toolbar_link",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Palette,
                label = stringResource(R.string.action_color),
                enabled = !isLayoutLocked,
                isHighlighted = lastTappedKey == "color",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "color"
                    onColor()
                },
                testTag = "toolbar_color",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.RoundedCorner,
                label = stringResource(R.string.action_shape),
                enabled = !isLayoutLocked,
                isHighlighted = lastTappedKey == "shape",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "shape"
                    onShape()
                },
                testTag = "toolbar_shape",
            )
            if (hasChildren) {
                ToolbarActionButton(
                    icon = if (isCollapsed) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                    label = stringResource(
                        if (isCollapsed) R.string.action_expand else R.string.action_collapse
                    ),
                    enabled = true,
                    isHighlighted = lastTappedKey == "collapse",
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = {
                        lastTappedKey = "collapse"
                        onToggleCollapse()
                    },
                    testTag = "toolbar_collapse_expand",
                )
            }
            ToolbarActionButton(
                icon = Icons.Outlined.Delete,
                label = stringResource(R.string.action_delete),
                enabled = !isMainRootNode && !isLayoutLocked,
                isHighlighted = false,
                tint = if (isMainRootNode || isLayoutLocked) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.error,
                onClick = onDelete,
                testTag = "toolbar_delete",
            )
        }
    }
}

@Composable
fun MultiSelectContextualToolbar(
    selectedCount: Int,
    canDeleteAny: Boolean,
    onColor: () -> Unit,
    onShape: () -> Unit,
    onTag: () -> Unit,
    onMove: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    var lastTappedKey by remember { mutableStateOf<String?>(null) }

    Floating3DToolbarContainer(
        accentBorder = true,
        testTag = "multiselect_contextual_toolbar",
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarActionButton(
                icon = Icons.Outlined.Palette,
                label = stringResource(R.string.action_color),
                enabled = selectedCount > 0,
                isHighlighted = lastTappedKey == "color",
                tint = MaterialTheme.colorScheme.primary,
                onClick = {
                    lastTappedKey = "color"
                    onColor()
                },
                testTag = "batch_toolbar_color",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.RoundedCorner,
                label = stringResource(R.string.action_shape),
                enabled = selectedCount > 0,
                isHighlighted = lastTappedKey == "shape",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "shape"
                    onShape()
                },
                testTag = "batch_toolbar_shape",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Label,
                label = stringResource(R.string.action_tag),
                enabled = selectedCount > 0,
                isHighlighted = lastTappedKey == "tag",
                tint = MaterialTheme.colorScheme.secondary,
                onClick = {
                    lastTappedKey = "tag"
                    onTag()
                },
                testTag = "batch_toolbar_tag",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.DriveFileMove,
                label = stringResource(R.string.action_move),
                enabled = canDeleteAny,
                isHighlighted = lastTappedKey == "move",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "move"
                    onMove()
                },
                testTag = "batch_toolbar_move",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.ContentCopy,
                label = stringResource(R.string.action_duplicate),
                enabled = canDeleteAny,
                isHighlighted = lastTappedKey == "dup",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    lastTappedKey = "dup"
                    onDuplicate()
                },
                testTag = "batch_toolbar_duplicate",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Delete,
                label = stringResource(R.string.action_delete),
                enabled = canDeleteAny,
                isHighlighted = false,
                tint = if (canDeleteAny) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onDelete,
                testTag = "batch_toolbar_delete",
            )
        }
    }
}

@Composable
private fun ToolbarActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    isHighlighted: Boolean,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val isDark = MindFlowTheme.extras.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.6f),
        label = "toolbar_btn_scale",
    )
    val liftY by animateDpAsState(
        targetValue = if (isHighlighted && enabled) (-1.5).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.7f),
        label = "toolbar_btn_lift",
    )

    val activeBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF5A7CFF), Color(0xFF6366F1), Color(0xFF3B82F6)),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF3B5BDB), Color(0xFF4F46E5), Color(0xFF2563EB)),
        )
    }
    val activeRim = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.08f)),
    )
    val glowColor = if (isDark) Color(0xFF6366F1) else Color(0xFF3B5BDB)
    val showPill = isHighlighted && enabled
    val resolvedTint = if (showPill) Color.White else tint
    val labelColor = when {
        showPill -> Color.White
        tint == MaterialTheme.colorScheme.onSurface -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> tint
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .widthIn(min = 58.dp)
            .height(54.dp)
            .offset(y = liftY)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (showPill) {
                    Modifier
                        .shadow(
                            elevation = if (isDark) 10.dp else 8.dp,
                            shape = ActionPillShape,
                            ambientColor = glowColor.copy(alpha = 0.7f),
                            spotColor = glowColor.copy(alpha = 0.8f),
                        )
                        .background(activeBrush, ActionPillShape)
                        .border(width = 1.dp, brush = activeRim, shape = ActionPillShape)
                } else {
                    Modifier
                },
            )
            .clip(ActionPillShape)
            .alpha(if (enabled) 1f else 0.36f)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = resolvedTint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.5.sp,
                fontWeight = if (showPill) FontWeight.Bold else FontWeight.Medium,
            ),
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
