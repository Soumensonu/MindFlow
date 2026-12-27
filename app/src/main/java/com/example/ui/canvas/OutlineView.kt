package com.example.ui.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.outlined.FormatIndentIncrease
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.NodePalette
import com.example.ui.theme.MindFlowTheme
import com.example.ui.viewmodel.OutlineRow

@Composable
fun OutlineView(
    rows: List<OutlineRow>,
    selectedNodeId: Long?,
    searchActive: Boolean,
    searchMatchIds: Set<Long>,
    highlightedNodeId: Long?,
    topContentPaddingDp: Float = 132f,
    onSelectNode: (Long) -> Unit,
    onToggleCollapse: (Long) -> Unit,
    onSaveNodeText: (Long, String) -> Unit,
    onOpenDetails: (Long) -> Unit,
    onAddChild: (Long) -> Unit,
    onIndent: (Long) -> Unit,
    onOutdent: (Long) -> Unit,
    onMoveUp: (Long) -> Unit,
    onMoveDown: (Long) -> Unit,
    onDeleteRequest: (OutlineRow) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    var editingNodeId by remember { mutableStateOf<Long?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(highlightedNodeId, rows) {
        if (highlightedNodeId != null) {
            val idx = rows.indexOfFirst { it.node.id == highlightedNodeId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extras.canvasBackground),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .testTag("outline_list"),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = topContentPaddingDp.dp,
                bottom = 48.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(
                items = rows,
                key = { it.node.id },
            ) { row ->
                val isMatch = row.node.id in searchMatchIds
                OutlineRowCard(
                    row = row,
                    isSelected = row.node.id == selectedNodeId || row.node.id == editingNodeId,
                    isEditing = row.node.id == editingNodeId,
                    isHighlighted = row.node.id == highlightedNodeId,
                    isDimmed = searchActive && !isMatch,
                    onSelect = { onSelectNode(row.node.id) },
                    onStartEdit = {
                        onSelectNode(row.node.id)
                        editingNodeId = row.node.id
                    },
                    onCommitEdit = { newText ->
                        editingNodeId = null
                        onSaveNodeText(row.node.id, newText)
                    },
                    onCancelEdit = { editingNodeId = null },
                    onOpenDetails = { onOpenDetails(row.node.id) },
                    onToggleCollapse = { onToggleCollapse(row.node.id) },
                    onAddChild = { onAddChild(row.node.id) },
                    onIndent = { onIndent(row.node.id) },
                    onOutdent = { onOutdent(row.node.id) },
                    onMoveUp = { onMoveUp(row.node.id) },
                    onMoveDown = { onMoveDown(row.node.id) },
                    onDelete = { onDeleteRequest(row) },
                )
            }
        }
    }
}

@Composable
private fun OutlineRowCard(
    row: OutlineRow,
    isSelected: Boolean,
    isEditing: Boolean,
    isHighlighted: Boolean,
    isDimmed: Boolean,
    onSelect: () -> Unit,
    onStartEdit: () -> Unit,
    onCommitEdit: (String) -> Unit,
    onCancelEdit: () -> Unit,
    onOpenDetails: () -> Unit,
    onToggleCollapse: () -> Unit,
    onAddChild: () -> Unit,
    onIndent: () -> Unit,
    onOutdent: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val node = row.node
    val isMainRoot = node.isMainRoot
    val branchColor = remember(node.colorHex) {
        NodePalette.parseColor(node.colorHex, Color(0xFF7C9BFF))
    }
    val visualDepth = row.depth.coerceAtMost(6)
    val guideColors = remember(row.ancestorColors) {
        row.ancestorColors.take(6).map { NodePalette.parseColor(it, Color(0xFF7C9BFF)) }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isDimmed && !isSelected && !isHighlighted) 0.35f else 1f)
            .drawBehind {
                val indentStepPx = 20.dp.toPx()
                guideColors.forEachIndexed { idx, color ->
                    val x = idx * indentStepPx + 10.dp.toPx()
                    drawLine(
                        color = color.copy(alpha = if (extras.isDark) 0.45f else 0.55f),
                        start = Offset(x, -6.dp.toPx()),
                        end = Offset(x, size.height + 6.dp.toPx()),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            .padding(start = (visualDepth * 20).dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (isHighlighted) 2.dp else if (isSelected) 1.5.dp else 1.dp,
                color = when {
                    isHighlighted -> Color(0xFFFBBF24)
                    isSelected -> branchColor
                    else -> extras.subtleBorder
                },
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onSelect)
                .testTag("outline_row_${node.id}"),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 2.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (row.hasChildren) {
                        IconButton(
                            onClick = onToggleCollapse,
                            modifier = Modifier.testTag("outline_toggle_${node.id}"),
                        ) {
                            Icon(
                                imageVector = if (node.isCollapsed) Icons.Rounded.ChevronRight
                                else Icons.Rounded.ExpandMore,
                                contentDescription = stringResource(
                                    if (node.isCollapsed) R.string.action_expand else R.string.action_collapse
                                ),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (isMainRoot) 12.dp else 9.dp)
                                    .clip(CircleShape)
                                    .background(branchColor),
                            )
                        }
                    }

                    if (isEditing) {
                        InlineOutlineEditor(
                            initialText = node.text,
                            onSave = onCommitEdit,
                            onCancel = onCancelEdit,
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onStartEdit)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (row.hasChildren) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(branchColor),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                val displayTitle = remember(node.iconEmoji, node.text) {
                                    val clean = node.text.replace("\n", " ")
                                    if (node.iconEmoji.isNotBlank()) "${node.iconEmoji} $clean" else clean
                                }
                                LatexRichText(
                                    text = displayTitle,
                                    style = if (isMainRoot) {
                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    } else {
                                        MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isMainRoot) {
                                    SmallTagPill(stringResource(R.string.badge_root), branchColor)
                                } else if (node.isFloating) {
                                    SmallTagPill(stringResource(R.string.badge_floating), branchColor)
                                } else if (node.isCollapsed && row.hiddenDescendantCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        border = BorderStroke(1.dp, branchColor.copy(alpha = 0.6f)),
                                        modifier = Modifier.padding(start = 6.dp),
                                    ) {
                                        Text(
                                            text = "+${row.hiddenDescendantCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }

                            // Compact metadata row: tag dots + voice/reminder + checklist ratio + progress bar
                            if (row.tags.isNotEmpty() || row.progress.hasAnyProgress || node.note.isNotBlank() ||
                                node.hasVoiceNote || node.hasReminder
                            ) {
                                Spacer(modifier = Modifier.height(5.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    row.tags.take(3).forEach { tag ->
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(NodeTagsCodec.tagColor(tag)),
                                        )
                                    }
                                    if (node.hasVoiceNote) {
                                        Icon(
                                            imageVector = Icons.Outlined.Mic,
                                            contentDescription = stringResource(R.string.cd_has_voice_note),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                    if (node.hasReminder) {
                                        Icon(
                                            imageVector = Icons.Outlined.NotificationsActive,
                                            contentDescription = stringResource(R.string.cd_has_reminder),
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                    if (row.progress.hasOwnTasks) {
                                        Text(
                                            text = "${row.progress.ownDone}/${row.progress.ownTotal}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (row.progress.hasAnyProgress) {
                                        LinearProgressIndicator(
                                            progress = { row.progress.fraction },
                                            strokeCap = StrokeCap.Round,
                                            color = if (row.progress.percent == 100) Color(0xFF10B981) else branchColor,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .width(54.dp)
                                                .height(4.dp)
                                                .clip(CircleShape),
                                        )
                                        Text(
                                            text = "${row.progress.percent}%",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = onAddChild,
                            modifier = Modifier.testTag("outline_add_child_${node.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.action_add_child),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isSelected && !isEditing,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlineActionChip(
                            icon = Icons.Outlined.Description,
                            label = stringResource(R.string.action_details),
                            enabled = true,
                            tint = MaterialTheme.colorScheme.secondary,
                            onClick = onOpenDetails,
                            testTag = "outline_action_details_${node.id}",
                        )
                        OutlineActionChip(
                            icon = Icons.Outlined.Add,
                            label = stringResource(R.string.action_add_child),
                            enabled = true,
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = onAddChild,
                            testTag = "outline_action_add_${node.id}",
                        )
                        OutlineActionChip(
                            icon = Icons.AutoMirrored.Outlined.FormatIndentIncrease,
                            label = stringResource(R.string.action_indent),
                            enabled = row.canIndent,
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = onIndent,
                            testTag = "outline_action_indent_${node.id}",
                        )
                        OutlineActionChip(
                            icon = Icons.AutoMirrored.Outlined.FormatIndentDecrease,
                            label = stringResource(R.string.action_outdent),
                            enabled = row.canOutdent,
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = onOutdent,
                            testTag = "outline_action_outdent_${node.id}",
                        )
                        OutlineActionChip(
                            icon = Icons.Outlined.ArrowUpward,
                            label = stringResource(R.string.action_move_up),
                            enabled = row.canMoveUp,
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = onMoveUp,
                            testTag = "outline_action_up_${node.id}",
                        )
                        OutlineActionChip(
                            icon = Icons.Outlined.ArrowDownward,
                            label = stringResource(R.string.action_move_down),
                            enabled = row.canMoveDown,
                            tint = MaterialTheme.colorScheme.onSurface,
                            onClick = onMoveDown,
                            testTag = "outline_action_down_${node.id}",
                        )
                        OutlineActionChip(
                            icon = Icons.Outlined.Delete,
                            label = stringResource(R.string.action_delete),
                            enabled = !isMainRoot,
                            tint = if (isMainRoot) MaterialTheme.colorScheme.onSurfaceVariant
                            else MaterialTheme.colorScheme.error,
                            onClick = onDelete,
                            testTag = "outline_action_delete_${node.id}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallTagPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.2f),
        modifier = Modifier.padding(start = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun InlineOutlineEditor(
    initialText: String,
    onSave: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var value by remember(initialText) {
        mutableStateOf(
            TextFieldValue(
                text = initialText.replace("\n", " "),
                selection = TextRange(0, initialText.replace("\n", " ").length),
            )
        )
    }
    val focusRequester = remember { FocusRequester() }
    val isValid = value.text.trim().isNotEmpty()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Row(
        modifier = modifier.padding(end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (isValid) onSave(value.text.trim()) },
            ),
            textStyle = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .testTag("outline_inline_input"),
        )
        IconButton(
            onClick = { if (isValid) onSave(value.text.trim()) },
            enabled = isValid,
            modifier = Modifier.testTag("outline_inline_save"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.action_save),
                tint = if (isValid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(
            onClick = onCancel,
            modifier = Modifier.testTag("outline_inline_cancel"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = stringResource(R.string.action_cancel),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OutlineActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .alpha(if (enabled) 1f else 0.34f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            maxLines = 1,
        )
    }
}
