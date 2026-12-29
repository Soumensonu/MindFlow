package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.example.data.local.NodePriority
import com.example.domain.content.NodeProgress
import com.example.ui.theme.MindFlowTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val PROGRESS_PRESETS = listOf(0, 25, 50, 75, 100)

/**
 * Modular Task Tracking editor section inside [NodeDetailsBottomSheet]:
 * - Done toggle
 * - Priority chips (None / Low / Medium / High / Urgent)
 * - Manual Progress slider (0%–100%) + presets + Auto checklist mode
 * - Optional Due Date picker with overdue highlight
 * - Parent subtask roll-up (`2/4`) visibility toggle
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NodeTaskTrackingSection(
    priority: NodePriority,
    manualProgress: Int?,
    dueDateMs: Long?,
    isTaskDone: Boolean,
    showSubtaskRollup: Boolean,
    hasChildren: Boolean,
    progress: NodeProgress,
    onPriorityChanged: (NodePriority) -> Unit,
    onManualProgressChanged: (Int?) -> Unit,
    onDueDateChanged: (Long?) -> Unit,
    onTaskDoneChanged: (Boolean) -> Unit,
    onShowSubtaskRollupChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    var showDatePicker by remember { mutableStateOf(false) }

    val effectiveSliderValue = when {
        isTaskDone -> 100f
        manualProgress != null -> manualProgress.toFloat()
        progress.hasAnyProgress -> progress.percent.toFloat()
        else -> 0f
    }
    val isOverdue = dueDateMs != null && dueDateMs > 0L && !isTaskDone && dueDateMs < System.currentTimeMillis()
    val formattedDue = remember(dueDateMs) {
        dueDateMs?.takeIf { it > 0L }?.let { ms ->
            SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, extras.subtleBorder),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Flag,
                        contentDescription = null,
                        tint = if (priority.isVisibleBadge) priority.badgeColor else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.task_section_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                FilterChip(
                    selected = isTaskDone,
                    onClick = { onTaskDoneChanged(!isTaskDone) },
                    leadingIcon = {
                        Icon(
                            imageVector = if (isTaskDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(stringResource(R.string.task_done_label)) },
                    modifier = Modifier.testTag("task_done_chip"),
                )
            }

            // Priority Chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.task_priority_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NodePriority.entries.forEach { option ->
                        val labelText = when (option) {
                            NodePriority.NONE -> stringResource(R.string.priority_none)
                            NodePriority.LOW -> stringResource(R.string.priority_low)
                            NodePriority.MEDIUM -> stringResource(R.string.priority_medium)
                            NodePriority.HIGH -> stringResource(R.string.priority_high)
                            NodePriority.URGENT -> stringResource(R.string.priority_urgent)
                        }
                        val selected = priority == option
                        FilterChip(
                            selected = selected,
                            onClick = { onPriorityChanged(option) },
                            leadingIcon = if (option.isVisibleBadge) {
                                {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(option.badgeColor),
                                    )
                                }
                            } else null,
                            colors = if (selected && option.isVisibleBadge) {
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = option.badgeColor.copy(alpha = 0.22f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                )
                            } else FilterChipDefaults.filterChipColors(),
                            label = { Text(labelText) },
                            modifier = Modifier.testTag("priority_chip_${option.storageKey.lowercase()}"),
                        )
                    }
                }
            }

            // Progress Slider + Presets
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.task_progress_label, effectiveSliderValue.roundToInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (manualProgress != null || isTaskDone) {
                        TextButton(
                            onClick = {
                                onTaskDoneChanged(false)
                                onManualProgressChanged(null)
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.task_progress_auto),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                Slider(
                    value = effectiveSliderValue,
                    onValueChange = { raw ->
                        val pct = raw.roundToInt().coerceIn(0, 100)
                        onManualProgressChanged(pct)
                        if (pct < 100 && isTaskDone) onTaskDoneChanged(false)
                    },
                    valueRange = 0f..100f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_progress_slider"),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PROGRESS_PRESETS.forEach { preset ->
                        val selected = !isTaskDone && manualProgress == preset
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onManualProgressChanged(preset)
                                onTaskDoneChanged(preset == 100)
                            },
                            label = { Text("$preset%") },
                            modifier = Modifier.testTag("task_preset_$preset"),
                        )
                    }
                }
            }

            // Due Date Picker
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(12.dp),
                    border = if (isOverdue) BorderStroke(1.dp, Color(0xFFEF4444)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("task_due_date_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = if (isOverdue) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formattedDue?.let {
                            if (isOverdue) stringResource(R.string.task_due_overdue, it)
                            else stringResource(R.string.task_due_prefix, it)
                        } ?: stringResource(R.string.task_due_set),
                        color = if (isOverdue) Color(0xFFEF4444) else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
                if (dueDateMs != null && dueDateMs > 0L) {
                    IconButton(
                        onClick = { onDueDateChanged(null) },
                        modifier = Modifier.testTag("task_due_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.task_due_clear_cd),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Parent Subtask Roll-up Toggle
            if (hasChildren) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.task_rollup_toggle_title),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (progress.hasSubtaskRollup) {
                            Text(
                                text = stringResource(
                                    R.string.task_rollup_toggle_summary,
                                    progress.childDoneCount,
                                    progress.childTotalCount,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Switch(
                        checked = showSubtaskRollup,
                        onCheckedChange = onShowSubtaskRollupChanged,
                        modifier = Modifier.testTag("task_rollup_switch"),
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueDateMs ?: System.currentTimeMillis(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        // Store end-of-day UTC so selected calendar date is not prematurely overdue
                        val selected = pickerState.selectedDateMillis
                        if (selected != null) {
                            onDueDateChanged(selected + (23L * 60L + 59L) * 60L * 1000L)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}
