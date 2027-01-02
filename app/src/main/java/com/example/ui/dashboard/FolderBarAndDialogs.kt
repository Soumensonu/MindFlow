package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderEntity
import com.example.data.local.FolderIcon
import com.example.domain.layout.NodePalette
import com.example.ui.theme.MindFlowTheme

sealed interface FolderFilter {
    data object All : FolderFilter
    data object Unfiled : FolderFilter
    data class Folder(val folderId: Long) : FolderFilter
}

@Composable
fun FolderFilterChipRow(
    folders: List<FolderEntity>,
    totalMapCount: Int,
    unfiledMapCount: Int,
    folderMapCounts: Map<Long, Int>,
    selectedFilter: FolderFilter,
    onSelectFilter: (FolderFilter) -> Unit,
    onCreateFolderClick: () -> Unit,
    onRenameFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.example.ui.theme.GlassFilterPill(
            label = "${stringResource(R.string.folder_all)} ($totalMapCount)",
            selected = selectedFilter is FolderFilter.All,
            onClick = { onSelectFilter(FolderFilter.All) },
            testTag = "folder_chip_all",
        )
        com.example.ui.theme.GlassFilterPill(
            label = "${stringResource(R.string.folder_unfiled)} ($unfiledMapCount)",
            selected = selectedFilter is FolderFilter.Unfiled,
            onClick = { onSelectFilter(FolderFilter.Unfiled) },
            testTag = "folder_chip_unfiled",
        )

        folders.forEach { folder ->
            val selected = (selectedFilter as? FolderFilter.Folder)?.folderId == folder.id
            var menuOpen by remember { mutableStateOf(false) }
            val folderColor = NodePalette.parseColor(folder.colorHex)
            val folderIcon = FolderIcon.fromKey(folder.iconKey).icon
            val count = folderMapCounts[folder.id] ?: 0

            Box {
                com.example.ui.theme.GlassFilterPill(
                    label = "${folder.name} ($count)",
                    selected = selected,
                    accentColor = folderColor,
                    onClick = { onSelectFilter(FolderFilter.Folder(folder.id)) },
                    leadingContent = {
                        Icon(
                            imageVector = folderIcon,
                            contentDescription = null,
                            tint = folderColor,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    trailingContent = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Outlined.MoreHoriz,
                                contentDescription = stringResource(R.string.folder_options_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { menuOpen = true },
                            )
                        }
                    } else null,
                    testTag = "folder_chip_${folder.id}",
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.folder_edit_action)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRenameFolder(folder)
                        },
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDeleteFolder(folder)
                        },
                    )
                }
            }
        }

        // "+" quick folder creation glass button
        IconButton(
            onClick = onCreateFolderClick,
            modifier = Modifier.testTag("create_folder_button"),
        ) {
            com.example.ui.theme.GlassSurface(
                shape = CircleShape,
                accentColor = MaterialTheme.colorScheme.primary,
                borderWidth = 0.75.dp,
                elevation = 4.dp,
                modifier = Modifier.size(34.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.folder_new),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(18.dp)
                        .align(Alignment.Center),
                )
            }
        }
    }
}

@Composable
fun FolderEditorDialog(
    dialogTitle: String,
    initialName: String,
    initialColorHex: String,
    initialIconKey: String = FolderIcon.FOLDER.storageKey,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorHex: String, iconKey: String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var colorHex by remember { mutableStateOf(initialColorHex) }
    var iconKey by remember { mutableStateOf(initialIconKey) }
    val colorOptions = remember { NodePalette.branchCycleHexes.take(6) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.folder_name_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_name_input"),
                )

                Text(
                    text = stringResource(R.string.folder_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorOptions.forEach { hex ->
                        val color = NodePalette.parseColor(hex)
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Surface(
                            shape = CircleShape,
                            color = color,
                            border = if (selected) BorderStroke(2.5.dp, MaterialTheme.colorScheme.onSurface) else null,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { colorHex = hex },
                        ) {
                            if (selected) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = NodePalette.parseColor(NodePalette.readableTextHex(hex)),
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = stringResource(R.string.folder_icon_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val accentColor = NodePalette.parseColor(colorHex)
                    FolderIcon.entries.forEach { option ->
                        val selected = iconKey.equals(option.storageKey, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) accentColor.copy(alpha = 0.22f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = if (selected) BorderStroke(1.5.dp, accentColor)
                            else BorderStroke(1.dp, MindFlowTheme.extras.subtleBorder),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { iconKey = option.storageKey }
                                .testTag("folder_icon_${option.storageKey}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = option.icon,
                                    contentDescription = option.storageKey,
                                    tint = if (selected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), colorHex, iconKey) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("folder_confirm_button"),
            ) {
                Text(confirmLabel)
            }
        },
    )
}

@Composable
fun DeleteFolderConfirmDialog(
    folderName: String,
    mapCount: Int = 0,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folder_delete_title)) },
        text = {
            Text(
                if (mapCount > 0) {
                    stringResource(R.string.folder_delete_message_with_count, folderName, mapCount)
                } else {
                    stringResource(R.string.folder_delete_message, folderName)
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
    )
}

@Composable
fun MoveToFolderDialog(
    mapTitle: String,
    currentFolderId: Long?,
    folders: List<FolderEntity>,
    folderMapCounts: Map<Long, Int> = emptyMap(),
    onDismiss: () -> Unit,
    onSelectFolder: (Long?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null) },
        title = {
            Text(
                text = stringResource(R.string.dialog_move_folder_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "“$mapTitle”",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp),
                )

                FolderPickRow(
                    label = stringResource(R.string.folder_unfiled),
                    count = null,
                    icon = Icons.Outlined.FolderOff,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = currentFolderId == null,
                    onClick = { onSelectFolder(null) },
                )

                folders.forEach { folder ->
                    FolderPickRow(
                        label = folder.name,
                        count = folderMapCounts[folder.id] ?: 0,
                        icon = FolderIcon.fromKey(folder.iconKey).icon,
                        iconTint = NodePalette.parseColor(folder.colorHex),
                        selected = currentFolderId == folder.id,
                        onClick = { onSelectFolder(folder.id) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun FolderPickRow(
    label: String,
    count: Int?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(1.dp, MindFlowTheme.extras.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (count != null) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            if (selected) {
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
