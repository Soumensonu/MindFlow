package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NodeShape
import com.example.domain.layout.NodePalette
import com.example.domain.layout.NodeShapeGeometry
import com.example.ui.theme.MindFlowTheme

@Composable
fun EditNodeTextDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var fieldValue by remember(initialText) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length),
            )
        )
    }
    val focusRequester = remember { FocusRequester() }
    val isValid = fieldValue.text.trim().isNotEmpty()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_edit_node_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            OutlinedTextField(
                value = fieldValue,
                onValueChange = { fieldValue = it },
                label = { Text(stringResource(R.string.dialog_node_text_label)) },
                minLines = 1,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("edit_node_text_input"),
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(fieldValue.text.trim()) },
                enabled = isValid,
                modifier = Modifier.testTag("edit_node_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("edit_node_cancel_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun QuickNoteDialog(
    nodeTitle: String,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var noteText by remember(initialNote) { mutableStateOf(initialNote) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.quick_note_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = nodeTitle.replace("\n", " ").trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text(stringResource(R.string.quick_note_placeholder)) },
                    minLines = 4,
                    maxLines = 10,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("quick_note_input"),
                )
                if (noteText.isNotEmpty()) {
                    TextButton(
                        onClick = { noteText = "" },
                        modifier = Modifier
                            .align(Alignment.End)
                            .testTag("quick_note_clear_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.quick_note_clear),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(noteText.trim()) },
                modifier = Modifier.testTag("quick_note_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("quick_note_cancel_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun DeleteNodeConfirmDialog(
    nodeText: String,
    descendantCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val cleanLabel = nodeText.replace("\n", " ").trim()
    val message = if (descendantCount > 0) {
        stringResource(R.string.dialog_delete_node_message, cleanLabel, descendantCount)
    } else {
        stringResource(R.string.dialog_delete_single_node_message, cleanLabel)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_delete_node_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("delete_node_confirm_button"),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("delete_node_cancel_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
fun BatchDeleteConfirmDialog(
    deleteCount: Int,
    rootIncluded: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_batch_delete_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.dialog_batch_delete_message, deleteCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (rootIncluded) {
                    Text(
                        text = stringResource(R.string.dialog_batch_delete_root_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.testTag("batch_delete_confirm_button"),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("batch_delete_cancel_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorPickerBottomSheet(
    currentColorHex: String,
    previewText: String,
    onSelectColor: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = MindFlowTheme.extras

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
        ) {
            Text(
                text = stringResource(R.string.sheet_color_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Live contrast preview chip
            val previewBg = NodePalette.parseColor(currentColorHex)
            val previewFg = NodePalette.parseColor(NodePalette.readableTextHex(currentColorHex), Color.White)
            Surface(
                color = previewBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = previewText.replace("\n", " ").ifBlank { "Preview" },
                    style = MaterialTheme.typography.titleSmall,
                    color = previewFg,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(152.dp),
            ) {
                items(NodePalette.swatches) { swatch ->
                    val isSelected = swatch.backgroundHex.equals(currentColorHex, ignoreCase = true)
                    val bgColor = NodePalette.parseColor(swatch.backgroundHex)
                    val checkColor = NodePalette.parseColor(swatch.textHex, Color.White)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectColor(swatch.backgroundHex)
                                onDismiss()
                            }
                            .padding(vertical = 4.dp)
                            .testTag("color_swatch_${swatch.name.lowercase()}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(bgColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.name,
                                    tint = checkColor,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = swatch.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
            if (extras.isDark) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShapePickerBottomSheet(
    currentShape: NodeShape,
    accentColorHex: String,
    onSelectShape: (NodeShape) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = NodePalette.parseColor(accentColorHex)
    val accentText = NodePalette.parseColor(NodePalette.readableTextHex(accentColorHex), Color.White)
    val extras = MindFlowTheme.extras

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
        ) {
            Text(
                text = stringResource(R.string.sheet_shape_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))

            val rows = listOf(
                listOf(
                    NodeShape.ROUNDED to stringResource(R.string.shape_rounded),
                    NodeShape.PILL to stringResource(R.string.shape_pill),
                    NodeShape.RECTANGLE to stringResource(R.string.shape_rectangle),
                ),
                listOf(
                    NodeShape.UNDERLINE_LEAF to stringResource(R.string.shape_underline_leaf),
                    NodeShape.CIRCLE to stringResource(R.string.shape_circle),
                    NodeShape.HEXAGON to stringResource(R.string.shape_hexagon),
                ),
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { (shapeEnum, label) ->
                            val isSelected = shapeEnum == currentShape
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else extras.subtleBorder,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onSelectShape(shapeEnum)
                                        onDismiss()
                                    }
                                    .testTag("shape_option_${shapeEnum.storageKey.lowercase()}"),
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(vertical = 14.dp, horizontal = 6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .height(38.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val leafBarPlaceholder = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.25f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f)
                                        }
                                        Canvas(modifier = Modifier.matchParentSize()) {
                                            val w = size.width
                                            val h = size.height
                                            when (shapeEnum) {
                                                NodeShape.ROUNDED -> drawRoundRect(
                                                    color = accent,
                                                    topLeft = Offset(2f, 2f),
                                                    size = Size(w - 4f, h - 4f),
                                                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                                )
                                                NodeShape.PILL -> drawRoundRect(
                                                    color = accent,
                                                    topLeft = Offset(2f, 2f),
                                                    size = Size(w - 4f, h - 4f),
                                                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                                                )
                                                NodeShape.RECTANGLE -> drawRoundRect(
                                                    color = accent,
                                                    topLeft = Offset(2f, 2f),
                                                    size = Size(w - 4f, h - 4f),
                                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                                )
                                                NodeShape.UNDERLINE_LEAF -> {
                                                    val barY = h * 0.78f
                                                    drawRoundRect(
                                                        color = leafBarPlaceholder,
                                                        topLeft = Offset(w * 0.16f, h * 0.34f),
                                                        size = Size(w * 0.68f, h * 0.22f),
                                                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                                    )
                                                    drawRoundRect(
                                                        color = accent,
                                                        topLeft = Offset(4f, barY),
                                                        size = Size(w - 8f, 4.dp.toPx()),
                                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                                    )
                                                }
                                                NodeShape.CIRCLE -> {
                                                    val r = minOf(w, h) * 0.46f
                                                    drawCircle(
                                                        color = accent,
                                                        radius = r,
                                                        center = Offset(w / 2f, h / 2f),
                                                    )
                                                }
                                                NodeShape.HEXAGON -> {
                                                    val pts = NodeShapeGeometry.hexagonPoints(2f, 2f, w - 4f, h - 4f)
                                                    val hex = Path().apply {
                                                        pts.forEachIndexed { idx, p ->
                                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                                        }
                                                        close()
                                                    }
                                                    drawPath(hex, color = accent)
                                                }
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = if (shapeEnum == NodeShape.UNDERLINE_LEAF) accent else accentText,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
