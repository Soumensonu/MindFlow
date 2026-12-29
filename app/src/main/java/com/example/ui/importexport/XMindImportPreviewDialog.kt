package com.example.ui.importexport

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderEntity
import com.example.data.local.FolderIcon
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.export.XMindErrorReason
import com.example.domain.export.XMindImporter
import com.example.domain.export.XMindParseResult
import com.example.domain.export.XMindSheet
import com.example.domain.layout.NodePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Safely reads and parses a user-selected `.xmind` archive from an Android SAF [Uri]
 * on `Dispatchers.IO`, enforcing file-size limits before streaming into [XMindImporter].
 */
suspend fun readAndParseXMindUri(context: Context, uri: Uri): XMindParseResult =
    withContext(Dispatchers.IO) {
        try {
            val sizeBytes = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
                        } else null
                    }
            }.getOrNull()

            if (sizeBytes != null && sizeBytes > XMindImporter.MAX_ARCHIVE_BYTES) {
                return@withContext XMindParseResult.Error(XMindErrorReason.FILE_TOO_LARGE)
            }
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext XMindParseResult.Error(XMindErrorReason.READ_FAILED)
            stream.use { XMindImporter.parseStream(it, sizeBytes) }
        } catch (e: Exception) {
            XMindParseResult.Error(XMindErrorReason.READ_FAILED, e.message.orEmpty())
        }
    }

fun XMindErrorReason.toLocalizedMessage(context: Context): String = when (this) {
    XMindErrorReason.FILE_TOO_LARGE -> context.getString(R.string.xmind_err_too_large)
    XMindErrorReason.EMPTY_ARCHIVE -> context.getString(R.string.xmind_err_empty)
    XMindErrorReason.UNSAFE_ENTRY -> context.getString(R.string.xmind_err_unsafe)
    XMindErrorReason.NO_CONTENT_FILE -> context.getString(R.string.xmind_err_no_content)
    XMindErrorReason.MALFORMED_CONTENT -> context.getString(R.string.xmind_err_malformed)
    XMindErrorReason.READ_FAILED -> context.getString(R.string.xmind_err_read_failed)
}

/**
 * Preview & confirmation dialog for imported `.xmind` archives.
 * Lets the user pick a sheet (when multi-sheet), edit the title, and choose a Group 10 folder.
 */
@Composable
fun XMindImportPreviewDialog(
    sheets: List<XMindSheet>,
    folders: List<FolderEntity>,
    initialFolderId: Long? = null,
    onConfirmImport: (document: ParsedMindMapDocument, title: String, folderId: Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedSheetIndex by remember(sheets) { mutableIntStateOf(0) }
    val activeSheet = sheets.getOrElse(selectedSheetIndex) { sheets.first() }
    var mapTitle by remember(selectedSheetIndex, sheets) { mutableStateOf(activeSheet.document.title) }
    var selectedFolderId by remember(sheets, initialFolderId) { mutableStateOf(initialFolderId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.AccountTree,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.xmind_preview_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Summary pill
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.xmind_preview_stats,
                                activeSheet.document.nodeCount,
                                activeSheet.document.maxDepth,
                                activeSheet.document.sourceFormat,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (activeSheet.document.wasSanitized) {
                            Text(
                                text = stringResource(R.string.xmind_preview_truncated_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                    }
                }

                // Multi-sheet picker
                if (sheets.size > 1) {
                    Text(
                        text = stringResource(R.string.xmind_pick_sheet_label, sheets.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sheets.forEachIndexed { idx, sheet ->
                            FilterChip(
                                selected = idx == selectedSheetIndex,
                                onClick = { selectedSheetIndex = idx },
                                label = {
                                    Text(
                                        text = sheet.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("xmind_sheet_chip_$idx"),
                            )
                        }
                    }
                }

                // Editable title
                OutlinedTextField(
                    value = mapTitle,
                    onValueChange = { mapTitle = it },
                    label = { Text(stringResource(R.string.dialog_map_title_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("xmind_title_input"),
                )

                // Optional Group 10 Folder Picker
                if (folders.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.folder_new_map_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = selectedFolderId == null,
                            onClick = { selectedFolderId = null },
                            label = { Text(stringResource(R.string.folder_unfiled)) },
                            modifier = Modifier.testTag("xmind_folder_unfiled"),
                        )
                        folders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolderId == folder.id,
                                onClick = { selectedFolderId = folder.id },
                                leadingIcon = {
                                    Icon(
                                        imageVector = FolderIcon.fromKey(folder.iconKey).icon,
                                        contentDescription = null,
                                        tint = NodePalette.parseColor(folder.colorHex),
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = folder.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("xmind_folder_${folder.id}"),
                            )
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
                onClick = {
                    val clean = mapTitle.trim().ifEmpty { activeSheet.document.title }
                    onConfirmImport(activeSheet.document, clean, selectedFolderId)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("xmind_import_confirm_button"),
            ) {
                Text(stringResource(R.string.action_import))
            }
        },
    )
}
