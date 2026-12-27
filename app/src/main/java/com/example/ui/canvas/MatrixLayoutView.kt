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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.NodeEntity
import com.example.domain.content.NodeMathSummary
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.NodePalette
import com.example.ui.theme.MindFlowTheme

/**
 * Structured 2D table/grid view for the MATRIX layout.
 * Columns represent main branches directly under Root; stacked cards represent sub-branches & descendants.
 */
@Composable
fun MatrixLayoutView(
    allNodes: List<NodeEntity>,
    selectedNodeId: Long?,
    progressByNodeId: Map<Long, NodeProgress>,
    autoNumbering: Boolean,
    autoNumbers: Map<Long, String>,
    showSumRollup: Boolean,
    sumRollups: Map<Long, NodeMathSummary>,
    searchActive: Boolean,
    searchMatchIds: Set<Long>,
    highlightedNodeId: Long?,
    isLayoutLocked: Boolean,
    topContentPaddingDp: Float,
    onSelectNode: (Long) -> Unit,
    onOpenDetails: (Long) -> Unit,
    onAddChild: (Long) -> Unit,
    onInterMapLinkTap: (Long, Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val root = remember(allNodes) { allNodes.firstOrNull { it.isMainRoot } }
    val childrenByParent = remember(allNodes) {
        allNodes
            .sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
            .groupBy { it.parentId }
    }
    val mainBranches = remember(root, childrenByParent) {
        if (root == null) emptyList() else childrenByParent[root.id].orEmpty()
    }
    val floatingNodes = remember(allNodes) {
        allNodes.filter { it.isFloating }.sortedWith(compareBy<NodeEntity> { it.orderIndex }.thenBy { it.id })
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(extras.canvasBackground)
            .verticalScroll(rememberScrollState())
            .padding(
                top = topContentPaddingDp.dp,
                bottom = 120.dp,
                start = 14.dp,
                end = 14.dp,
            )
            .testTag("matrix_layout_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Root banner header
        if (root != null) {
            val rootColor = NodePalette.parseColor(root.colorHex, MaterialTheme.colorScheme.primary)
            val rootProgress = progressByNodeId[root.id]
            val rootSum = sumRollups[root.id]
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (selectedNodeId == root.id || highlightedNodeId == root.id) 2.5.dp else 1.dp,
                    color = if (selectedNodeId == root.id || highlightedNodeId == root.id) extras.selectionHalo else rootColor.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectNode(root.id) }
                    .testTag("matrix_root_card"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = listOf(root.iconEmoji, root.text).filter { it.isNotBlank() }.joinToString(" "),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (rootProgress?.hasAnyProgress == true || (showSumRollup && rootSum?.hasAnyNumeric == true)) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (rootProgress?.hasAnyProgress == true) {
                                    Text(
                                        text = "${rootProgress.percent}% done",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (showSumRollup && rootSum?.hasAnyNumeric == true) {
                                    Text(
                                        text = "Σ ${rootSum.formattedTotal()}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                }
                            }
                        }
                    }
                    if (!isLayoutLocked) {
                        Surface(
                            onClick = { onAddChild(root.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = rootColor.copy(alpha = 0.16f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = stringResource(R.string.matrix_add_column),
                                    tint = rootColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.matrix_add_column),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = rootColor,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Scrollable 2D columns for main branches
        if (mainBranches.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.matrix_empty_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                mainBranches.forEach { branch ->
                    val branchColor = NodePalette.parseColor(branch.colorHex, MaterialTheme.colorScheme.primary)
                    val branchSelected = selectedNodeId == branch.id
                    val branchHighlighted = highlightedNodeId == branch.id
                    val branchDimmed = searchActive && branch.id !in searchMatchIds && !branchSelected
                    val descendants = remember(branch.id, childrenByParent) {
                        buildList {
                            fun dfs(parentId: Long, depth: Int) {
                                childrenByParent[parentId].orEmpty().forEach { child ->
                                    add(child to depth)
                                    dfs(child.id, depth + 1)
                                }
                            }
                            dfs(branch.id, 0)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, branchColor.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .widthIn(min = 216.dp, max = 256.dp)
                            .width(236.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            // Column header (top-level branch)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = branchColor.copy(alpha = if (extras.isDark) 0.22f else 0.14f),
                                border = BorderStroke(
                                    width = if (branchSelected || branchHighlighted) 2.dp else 1.dp,
                                    color = if (branchSelected || branchHighlighted) extras.selectionHalo else branchColor.copy(alpha = 0.5f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (branchDimmed) 0.35f else 1f)
                                    .clickable { onSelectNode(branch.id) },
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (autoNumbering) {
                                            autoNumbers[branch.id]?.let { num ->
                                                Text(
                                                    text = "$num.",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = branchColor,
                                                    modifier = Modifier.padding(end = 5.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = listOf(branch.iconEmoji, branch.text).filter { it.isNotBlank() }.joinToString(" "),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    val branchSum = sumRollups[branch.id]
                                    val branchProgress = progressByNodeId[branch.id]
                                    if (branchProgress?.hasAnyProgress == true || (showSumRollup && branchSum?.hasAnyNumeric == true)) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            if (branchProgress?.hasAnyProgress == true) {
                                                LinearProgressIndicator(
                                                    progress = { branchProgress.fraction },
                                                    strokeCap = StrokeCap.Round,
                                                    color = branchColor,
                                                    trackColor = branchColor.copy(alpha = 0.2f),
                                                    modifier = Modifier.weight(1f).height(4.dp).clip(CircleShape),
                                                )
                                                Text(
                                                    text = "${branchProgress.percent}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                            if (showSumRollup && branchSum?.hasAnyNumeric == true) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = branchColor.copy(alpha = 0.2f),
                                                ) {
                                                    Text(
                                                        text = "Σ ${branchSum.formattedTotal()}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Descendant rows inside this column
                            descendants.forEach { (node, depth) ->
                                MatrixCellCard(
                                    node = node,
                                    depth = depth,
                                    accentColor = branchColor,
                                    isSelected = selectedNodeId == node.id,
                                    isHighlighted = highlightedNodeId == node.id,
                                    isDimmed = searchActive && node.id !in searchMatchIds && selectedNodeId != node.id,
                                    progress = progressByNodeId[node.id],
                                    autoNumber = if (autoNumbering) autoNumbers[node.id] else null,
                                    sumSummary = if (showSumRollup) sumRollups[node.id] else null,
                                    onSelect = { onSelectNode(node.id) },
                                    onOpenDetails = { onOpenDetails(node.id) },
                                    onInterMapLinkTap = onInterMapLinkTap,
                                )
                            }

                            if (!isLayoutLocked) {
                                Surface(
                                    onClick = { onAddChild(branch.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.action_add_child),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Optional floating nodes band
        if (floatingNodes.isNotEmpty()) {
            Text(
                text = stringResource(R.string.badge_floating),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                floatingNodes.forEach { fn ->
                    Box(modifier = Modifier.width(210.dp)) {
                        MatrixCellCard(
                            node = fn,
                            depth = 0,
                            accentColor = NodePalette.parseColor(fn.colorHex, MaterialTheme.colorScheme.secondary),
                            isSelected = selectedNodeId == fn.id,
                            isHighlighted = highlightedNodeId == fn.id,
                            isDimmed = searchActive && fn.id !in searchMatchIds && selectedNodeId != fn.id,
                            progress = progressByNodeId[fn.id],
                            autoNumber = null,
                            sumSummary = if (showSumRollup) sumRollups[fn.id] else null,
                            onSelect = { onSelectNode(fn.id) },
                            onOpenDetails = { onOpenDetails(fn.id) },
                            onInterMapLinkTap = onInterMapLinkTap,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MatrixCellCard(
    node: NodeEntity,
    depth: Int,
    accentColor: Color,
    isSelected: Boolean,
    isHighlighted: Boolean,
    isDimmed: Boolean,
    progress: NodeProgress?,
    autoNumber: String?,
    sumSummary: NodeMathSummary?,
    onSelect: () -> Unit,
    onOpenDetails: () -> Unit,
    onInterMapLinkTap: (Long, Long) -> Unit,
) {
    val extras = MindFlowTheme.extras
    val tags = remember(node.tagsJson) { NodeTagsCodec.decode(node.tagsJson) }

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f),
        border = BorderStroke(
            width = if (isSelected || isHighlighted) 2.dp else 1.dp,
            color = if (isSelected || isHighlighted) extras.selectionHalo else extras.subtleBorder,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (depth.coerceAtMost(3) * 10).dp)
            .alpha(if (isDimmed) 0.35f else 1f)
            .clickable(onClick = onSelect),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accentColor),
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (!autoNumber.isNullOrBlank()) {
                    Text(
                        text = autoNumber,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = accentColor,
                        modifier = Modifier.padding(end = 5.dp),
                    )
                }
                Text(
                    text = listOf(node.iconEmoji, node.text).filter { it.isNotBlank() }.joinToString(" "),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            if (node.note.isNotBlank() || node.url.isNotBlank() || tags.isNotEmpty() ||
                progress?.hasAnyProgress == true || sumSummary?.hasAnyNumeric == true || node.hasInterMapLink
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tags.take(2).forEach { tag ->
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(NodeTagsCodec.tagColor(tag)),
                        )
                    }
                    if (node.note.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Outlined.Description,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp).clickable(onClick = onOpenDetails),
                        )
                    }
                    if (node.url.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    if (progress?.hasAnyProgress == true) {
                        Text(
                            text = "${progress.percent}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = accentColor,
                        )
                    }
                    if (sumSummary?.hasAnyNumeric == true) {
                        Text(
                            text = "Σ ${sumSummary.formattedTotal()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    if (node.hasInterMapLink) {
                        Surface(
                            onClick = { onInterMapLinkTap(node.linkedMapId!!, node.linkedNodeId!!) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = stringResource(R.string.cd_jump_linked_map),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(4.dp).size(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
