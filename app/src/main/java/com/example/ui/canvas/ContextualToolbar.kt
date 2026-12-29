package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MindFlowTheme

@Composable
fun ContextualToolbar(
    isMainRootNode: Boolean,
    isStandaloneNode: Boolean,
    hasChildren: Boolean,
    isCollapsed: Boolean,
    isLayoutLocked: Boolean = false,
    onAddChild: () -> Unit,
    onAddSibling: () -> Unit,
    onEdit: () -> Unit,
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
    val extras = MindFlowTheme.extras
    val scrollState = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = extras.toolbarSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, extras.subtleBorder),
        shadowElevation = 10.dp,
        tonalElevation = 4.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("contextual_toolbar"),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarActionButton(
                icon = Icons.Outlined.SubdirectoryArrowRight,
                label = stringResource(R.string.action_add_child),
                enabled = !isLayoutLocked,
                tint = MaterialTheme.colorScheme.primary,
                onClick = onAddChild,
                testTag = "toolbar_add_child",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.AddCircleOutline,
                label = stringResource(R.string.action_add_sibling),
                enabled = !isStandaloneNode && !isLayoutLocked,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onAddSibling,
                testTag = "toolbar_add_sibling",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Edit,
                label = stringResource(R.string.action_edit),
                enabled = !isLayoutLocked,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onEdit,
                testTag = "toolbar_edit",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Description,
                label = stringResource(R.string.action_details),
                enabled = true,
                tint = MaterialTheme.colorScheme.secondary,
                onClick = onDetails,
                testTag = "toolbar_details",
            )
            if (onAiExpand != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.AutoAwesome,
                    label = stringResource(R.string.action_ai_short),
                    enabled = !isLayoutLocked,
                    tint = MaterialTheme.colorScheme.primary,
                    onClick = onAiExpand,
                    testTag = "toolbar_ai_expand",
                )
            }
            if (onFindGaps != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.Psychology,
                    label = stringResource(R.string.ghost_toolbar_action),
                    enabled = !isLayoutLocked,
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = onFindGaps,
                    testTag = "toolbar_find_gaps",
                )
            }
            if (onGroup != null) {
                ToolbarActionButton(
                    icon = Icons.Outlined.Workspaces,
                    label = stringResource(R.string.action_group),
                    enabled = !isLayoutLocked,
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onGroup,
                    testTag = "toolbar_group",
                )
            }
            ToolbarActionButton(
                icon = Icons.Outlined.Link,
                label = stringResource(R.string.action_link),
                enabled = !isLayoutLocked,
                tint = MaterialTheme.colorScheme.secondary,
                onClick = onLink,
                testTag = "toolbar_link",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Palette,
                label = stringResource(R.string.action_color),
                enabled = !isLayoutLocked,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onColor,
                testTag = "toolbar_color",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.RoundedCorner,
                label = stringResource(R.string.action_shape),
                enabled = !isLayoutLocked,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onShape,
                testTag = "toolbar_shape",
            )
            if (hasChildren) {
                ToolbarActionButton(
                    icon = if (isCollapsed) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                    label = stringResource(
                        if (isCollapsed) R.string.action_expand else R.string.action_collapse
                    ),
                    enabled = true,
                    tint = MaterialTheme.colorScheme.secondary,
                    onClick = onToggleCollapse,
                    testTag = "toolbar_collapse_expand",
                )
            }
            ToolbarActionButton(
                icon = Icons.Outlined.Delete,
                label = stringResource(R.string.action_delete),
                enabled = !isMainRootNode && !isLayoutLocked,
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
    val extras = MindFlowTheme.extras
    val scrollState = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = extras.toolbarSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shadowElevation = 10.dp,
        tonalElevation = 4.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .testTag("multiselect_contextual_toolbar"),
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
                tint = MaterialTheme.colorScheme.primary,
                onClick = onColor,
                testTag = "batch_toolbar_color",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.RoundedCorner,
                label = stringResource(R.string.action_shape),
                enabled = selectedCount > 0,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onShape,
                testTag = "batch_toolbar_shape",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Label,
                label = stringResource(R.string.action_tag),
                enabled = selectedCount > 0,
                tint = MaterialTheme.colorScheme.secondary,
                onClick = onTag,
                testTag = "batch_toolbar_tag",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.DriveFileMove,
                label = stringResource(R.string.action_move),
                enabled = canDeleteAny,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onMove,
                testTag = "batch_toolbar_move",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.ContentCopy,
                label = stringResource(R.string.action_duplicate),
                enabled = canDeleteAny,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onDuplicate,
                testTag = "batch_toolbar_duplicate",
            )
            ToolbarActionButton(
                icon = Icons.Outlined.Delete,
                label = stringResource(R.string.action_delete),
                enabled = canDeleteAny,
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
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .widthIn(min = 58.dp)
            .height(54.dp)
            .clip(RoundedCornerShape(14.dp))
            .alpha(if (enabled) 1f else 0.36f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (tint == MaterialTheme.colorScheme.onSurface) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                tint
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
