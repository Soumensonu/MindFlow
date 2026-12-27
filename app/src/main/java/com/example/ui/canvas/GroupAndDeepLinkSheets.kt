package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.domain.content.NodeGroupIdsCodec
import com.example.domain.layout.NodePalette
import com.example.ui.theme.MindFlowTheme

private val GROUP_COLORS = listOf(
    "#6366F1", // Indigo
    "#2DD4BF", // Teal
    "#F59E0B", // Amber
    "#38BDF8", // Sky
    "#EC4899", // Pink
    "#10B981", // Emerald
)

/**
 * Bottom sheet to create or manage visual groupings:
 * BOUNDARY (rounded/dashed box), SUMMARY (curly brace + label), CALLOUT (speech bubble).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisualGroupSheet(
    selectedNodeIds: Set<Long>,
    allNodes: List<NodeEntity>,
    existingGroups: List<NodeGroupEntity>,
    onCreateGroup: (type: NodeGroupType, style: NodeGroupStyle, label: String, colorHex: String, memberIds: List<Long>) -> Unit,
    onDeleteGroup: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = MindFlowTheme.extras

    var type by remember { mutableStateOf(NodeGroupType.BOUNDARY) }
    var style by remember { mutableStateOf(NodeGroupStyle.DASHED) }
    var label by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf(GROUP_COLORS.first()) }
    val memberIds = remember(selectedNodeIds, allNodes) {
        if (selectedNodeIds.isNotEmpty()) selectedNodeIds.toList()
        else allNodes.take(1).map { it.id }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_group_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.sheet_group_member_count, memberIds.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Group Type
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NodeGroupType.entries.forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = {
                            type = option
                            style = when (option) {
                                NodeGroupType.BOUNDARY -> NodeGroupStyle.DASHED
                                NodeGroupType.SUMMARY -> NodeGroupStyle.BRACE
                                NodeGroupType.CALLOUT -> NodeGroupStyle.SPEECH
                            }
                        },
                        label = { Text(option.label) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (type == NodeGroupType.BOUNDARY) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(NodeGroupStyle.DASHED, NodeGroupStyle.ROUNDED).forEach { st ->
                        FilterChip(
                            selected = style == st,
                            onClick = { style = st },
                            label = { Text(st.label) },
                        )
                    }
                }
            }

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.sheet_group_label_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("group_label_input"),
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GROUP_COLORS.forEach { hex ->
                    val swatch = NodePalette.parseColor(hex, Color(0xFF6366F1))
                    val active = colorHex == hex
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .clickable { colorHex = hex },
                    ) {
                        if (active) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    if (memberIds.isNotEmpty()) {
                        onCreateGroup(type, style, label.trim(), colorHex, memberIds)
                        onDismiss()
                    }
                },
                enabled = memberIds.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().testTag("group_create_button"),
            ) {
                Text(stringResource(R.string.action_create))
            }

            if (existingGroups.isNotEmpty()) {
                HorizontalDivider(color = extras.subtleBorder)
                Text(
                    text = stringResource(R.string.sheet_group_existing),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                existingGroups.forEach { g ->
                    val gColor = NodePalette.parseColor(g.colorHex, MaterialTheme.colorScheme.primary)
                    val count = NodeGroupIdsCodec.decode(g.memberNodeIdsJson).size
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, gColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(gColor),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = g.label.ifBlank { NodeGroupType.fromKey(g.type).label },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${NodeGroupType.fromKey(g.type).label} • $count node(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteGroup(g.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inter-Map Deep Link Picker allowing a node to jump directly to any node in another mind map
 * (`mindflow://map/{mapId}/node/{nodeId}`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InterMapLinkPickerSheet(
    currentLinkedMapId: Long?,
    currentLinkedNodeId: Long?,
    allMaps: List<MindMapEntity>,
    loadNodesForMap: suspend (Long) -> List<NodeEntity>,
    onSelectTarget: (targetMapId: Long, targetNodeId: Long) -> Unit,
    onClearLink: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMapId by remember { mutableStateOf(currentLinkedMapId ?: allMaps.firstOrNull()?.id) }
    var targetNodes by remember { mutableStateOf<List<NodeEntity>>(emptyList()) }

    LaunchedEffect(selectedMapId) {
        val mId = selectedMapId
        targetNodes = if (mId != null) loadNodesForMap(mId) else emptyList()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sheet_intermap_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (currentLinkedMapId != null && currentLinkedNodeId != null) {
                    TextButton(
                        onClick = {
                            onClearLink()
                            onDismiss()
                        },
                    ) {
                        Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_clear_link))
                    }
                }
            }

            if (allMaps.isEmpty()) {
                Text(
                    text = stringResource(R.string.dashboard_empty_title),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = stringResource(R.string.sheet_intermap_pick_map),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    allMaps.forEach { map ->
                        FilterChip(
                            selected = selectedMapId == map.id,
                            onClick = { selectedMapId = map.id },
                            label = {
                                Text(
                                    text = map.title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.sheet_intermap_pick_node),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(targetNodes, key = { it.id }) { node ->
                        val isCurrent = node.mapId == currentLinkedMapId && node.id == currentLinkedNodeId
                        Surface(
                            onClick = {
                                onSelectTarget(node.mapId, node.id)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(NodePalette.parseColor(node.colorHex, MaterialTheme.colorScheme.primary)),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = listOf(node.iconEmoji, node.text).filter { it.isNotBlank() }.joinToString(" "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}
