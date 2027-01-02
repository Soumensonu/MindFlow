package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LinkArrowMode
import com.example.data.local.LinkLineStyle
import com.example.data.local.NodeLinkEntity
import com.example.domain.layout.NodePalette
import com.example.ui.theme.MindFlowTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditLinkBottomSheet(
    link: NodeLinkEntity,
    onSave: (NodeLinkEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = MindFlowTheme.extras

    var label by remember(link.id) { mutableStateOf(link.label) }
    var style by remember(link.id) { mutableStateOf(LinkLineStyle.fromKey(link.lineStyle)) }
    var arrowMode by remember(link.id) { mutableStateOf(LinkArrowMode.fromKey(link.arrowMode)) }
    var colorHex by remember(link.id) { mutableStateOf(link.colorHex) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.sheet_link_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text(stringResource(R.string.sheet_link_label)) },
                placeholder = { Text(stringResource(R.string.sheet_link_label_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("link_label_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_link_style),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val activeColor = NodePalette.parseColor(colorHex, Color(0xFF38BDF8))
                    LinkLineStyle.entries.forEach { option ->
                        val selected = option == style
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else extras.subtleBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { style = option }
                                .testTag("link_style_${option.storageKey.lowercase()}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp),
                                ) {
                                    val effect = when (option) {
                                        LinkLineStyle.SOLID -> null
                                        LinkLineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                                        LinkLineStyle.DOTTED -> PathEffect.dashPathEffect(floatArrayOf(2f, 10f), 0f)
                                    }
                                    drawLine(
                                        color = activeColor,
                                        start = Offset(4f, size.height / 2f),
                                        end = Offset(size.width - 4f, size.height / 2f),
                                        strokeWidth = 3.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        pathEffect = effect,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_link_arrow_mode),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val activeColor = NodePalette.parseColor(colorHex, Color(0xFF38BDF8))
                    LinkArrowMode.entries.forEach { mode ->
                        val selected = mode == arrowMode
                        val labelRes = when (mode) {
                            LinkArrowMode.ONE_WAY -> R.string.link_arrow_one_way
                            LinkArrowMode.TWO_WAY -> R.string.link_arrow_two_way
                            LinkArrowMode.NONE -> R.string.link_arrow_none
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else extras.subtleBorder,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { arrowMode = mode }
                                .testTag("link_arrow_${mode.storageKey.lowercase()}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp),
                                ) {
                                    val midY = size.height / 2f
                                    val startX = 6f
                                    val endX = size.width - 6f
                                    drawLine(
                                        color = activeColor,
                                        start = Offset(startX, midY),
                                        end = Offset(endX, midY),
                                        strokeWidth = 2.5.dp.toPx(),
                                        cap = StrokeCap.Round,
                                    )
                                    val head = 5.dp.toPx()
                                    if (mode == LinkArrowMode.ONE_WAY || mode == LinkArrowMode.TWO_WAY) {
                                        val rightHead = Path().apply {
                                            moveTo(endX + 2f, midY)
                                            lineTo(endX - head, midY - head * 0.7f)
                                            lineTo(endX - head, midY + head * 0.7f)
                                            close()
                                        }
                                        drawPath(rightHead, color = activeColor)
                                    }
                                    if (mode == LinkArrowMode.TWO_WAY) {
                                        val leftHead = Path().apply {
                                            moveTo(startX - 2f, midY)
                                            lineTo(startX + head, midY - head * 0.7f)
                                            lineTo(startX + head, midY + head * 0.7f)
                                            close()
                                        }
                                        drawPath(leftHead, color = activeColor)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_link_color),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NodePalette.swatches.forEach { swatch ->
                        val isSelected = swatch.backgroundHex.equals(colorHex, ignoreCase = true)
                        val fill = NodePalette.parseColor(swatch.backgroundHex)
                        val checkColor = NodePalette.parseColor(swatch.textHex, Color.White)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(fill)
                                .clickable { colorHex = swatch.backgroundHex },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = swatch.name,
                                    tint = checkColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.testTag("link_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Button(
                    onClick = {
                        onSave(
                            link.copy(
                                label = label.trim(),
                                lineStyle = style.storageKey,
                                colorHex = colorHex,
                                arrowMode = arrowMode.storageKey,
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.testTag("link_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.dialog_delete_link_title)) },
            text = { Text(stringResource(R.string.dialog_delete_link_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.testTag("link_confirm_delete_button"),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.testTag("link_cancel_delete_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
