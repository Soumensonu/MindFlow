package com.example.ui.canvas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NodeEntity
import com.example.domain.backup.SafetySnapshotMeta
import com.example.domain.content.LatexMathHelper
import com.example.domain.layout.NodeGeometry
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkTagDialog(
    selectedCount: Int,
    onApplyTag: (tag: String, add: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var tagInput by remember { mutableStateOf("") }
    var isAddMode by remember { mutableStateOf(true) }
    val presets = remember { listOf("Urgent", "Pending", "Done", "Idea", "Review", "Key") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.bulk_tag_dialog_title, selectedCount),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isAddMode,
                        onClick = { isAddMode = true },
                        label = { Text(stringResource(R.string.action_add)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bulk_tag_mode_add"),
                    )
                    FilterChip(
                        selected = !isAddMode,
                        onClick = { isAddMode = false },
                        label = { Text(stringResource(R.string.action_remove)) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("bulk_tag_mode_remove"),
                    )
                }
                OutlinedTextField(
                    value = tagInput,
                    onValueChange = { tagInput = it },
                    label = { Text(stringResource(R.string.bulk_tag_input_label)) },
                    placeholder = { Text("e.g. Urgent") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bulk_tag_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = tagInput.equals(preset, ignoreCase = true),
                            onClick = { tagInput = preset },
                            label = { Text("#$preset") },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = tagInput.trim().removePrefix("#").trim()
                    if (clean.isNotEmpty()) {
                        onApplyTag(clean, isAddMode)
                        onDismiss()
                    }
                },
                enabled = tagInput.trim().removePrefix("#").isNotEmpty(),
                modifier = Modifier.testTag("bulk_tag_confirm_button"),
            ) {
                Text(stringResource(if (isAddMode) R.string.action_add else R.string.action_remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun MoveUnderParentDialog(
    allNodes: List<NodeEntity>,
    selectedNodeIds: Set<Long>,
    onSelectParent: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    // Filter out selected nodes and all their descendants to prevent cycles
    val blockedIds = remember(allNodes, selectedNodeIds) {
        buildSet {
            selectedNodeIds.forEach { id ->
                val node = allNodes.firstOrNull { it.id == id }
                if (node != null && !node.isMainRoot) {
                    addAll(NodeGeometry.computeSubtreeIds(id, allNodes))
                }
            }
        }
    }

    val eligibleTargets = remember(allNodes, blockedIds) {
        val byId = allNodes.associateBy { it.id }
        fun depthOf(node: NodeEntity): Int {
            var depth = 0
            var cursor = node.parentId
            val seen = mutableSetOf(node.id)
            while (cursor != null && seen.add(cursor) && depth < 12) {
                val p = byId[cursor] ?: break
                depth++
                cursor = p.parentId
            }
            return depth
        }
        allNodes
            .filter { it.id !in blockedIds }
            .sortedWith(
                compareBy<NodeEntity> { !it.isMainRoot }
                    .thenBy { depthOf(it) }
                    .thenBy { it.orderIndex }
                    .thenBy { it.id }
            )
            .map { it to depthOf(it) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.move_under_parent_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            if (eligibleTargets.isEmpty()) {
                Text(
                    text = stringResource(R.string.move_under_parent_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(eligibleTargets, key = { it.first.id }) { (node, depth) ->
                        val label = remember(node.text, node.iconEmoji) {
                            val plain = LatexMathHelper.toPlainDisplayString(node.text.ifBlank { "Untitled" })
                            if (node.iconEmoji.isNotBlank()) "${node.iconEmoji} $plain" else plain
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectParent(node.id)
                                    onDismiss()
                                }
                                .testTag("move_target_node_${node.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = (12 + depth.coerceAtMost(5) * 14).dp,
                                        end = 12.dp,
                                        top = 10.dp,
                                        bottom = 10.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Hub,
                                    contentDescription = null,
                                    tint = if (node.isMainRoot) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun RestoreSnapshotConfirmDialog(
    meta: SafetySnapshotMeta,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val formattedDate = remember(meta.createdAtMs) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(meta.createdAtMs))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(R.string.snapshot_restore_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(
                        R.string.snapshot_restore_body,
                        meta.nodeCount,
                        formattedDate,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (meta.reason.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = stringResource(R.string.snapshot_restore_reason, meta.reason),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.snapshot_restore_undo_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                modifier = Modifier.testTag("snapshot_restore_confirm_button"),
            ) {
                Text(stringResource(R.string.action_restore))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
