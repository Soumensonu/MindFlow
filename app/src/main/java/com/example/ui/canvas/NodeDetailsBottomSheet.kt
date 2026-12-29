package com.example.ui.canvas

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodePriority
import com.example.data.media.ImageAttachmentStorage
import com.example.data.media.VoiceNoteStorage
import com.example.data.network.LinkPreviewFetcher
import com.example.domain.content.LatexMathHelper
import com.example.domain.content.NodeProgress
import com.example.domain.content.NodeTagsCodec
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NodeDetailsBottomSheet(
    node: NodeEntity,
    checklistItems: List<NodeChecklistItemEntity>,
    progress: NodeProgress,
    imageStorage: ImageAttachmentStorage,
    voiceNoteStorage: VoiceNoteStorage,
    onSaveDetails: (iconEmoji: String, note: String, url: String, tags: List<String>, imagePath: String?) -> Unit,
    onSaveVoiceNote: (path: String?, durationMs: Long) -> Unit,
    onSetReminder: (triggerAtMs: Long) -> Unit,
    onClearReminder: () -> Unit,
    onSaveMath: ((numericValue: Double?, numericUnit: String) -> Unit)? = null,
    hasChildren: Boolean = false,
    onSaveTaskTracking: ((priority: String, manualProgress: Int?, dueDateMs: Long?, isTaskDone: Boolean, showSubtaskRollup: Boolean) -> Unit)? = null,
    onOpenInterMapLinkPicker: (() -> Unit)? = null,
    onJumpToLinkedNode: ((targetMapId: Long, targetNodeId: Long) -> Unit)? = null,
    onAddChecklistItem: (String) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onUpdateChecklistItemText: (Long, String) -> Unit,
    onMoveChecklistItem: (Long, Boolean) -> Unit,
    onDeleteChecklistItem: (Long) -> Unit,
    onOpenFullscreenImage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = MindFlowTheme.extras
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var iconEmoji by remember(node.id) { mutableStateOf(node.iconEmoji) }
    var noteText by remember(node.id) { mutableStateOf(node.note) }
    var urlText by remember(node.id) { mutableStateOf(node.url) }
    var numericValueInput by remember(node.id) { mutableStateOf(node.numericValue?.toString().orEmpty()) }
    var numericUnitInput by remember(node.id) { mutableStateOf(node.numericUnit) }
    var tags by remember(node.id) { mutableStateOf(NodeTagsCodec.decode(node.tagsJson)) }
    var imagePath by remember(node.id) { mutableStateOf(node.imagePath) }
    var priority by remember(node.id) { mutableStateOf(node.priorityEnum) }
    var manualProgress by remember(node.id) { mutableStateOf(node.manualProgress) }
    var dueDateMs by remember(node.id) { mutableStateOf(node.dueDateMs) }
    var isTaskDone by remember(node.id) { mutableStateOf(node.isTaskDone) }
    var showSubtaskRollup by remember(node.id) { mutableStateOf(node.showSubtaskRollup) }
    var customTagInput by remember { mutableStateOf("") }
    var newTaskInput by remember { mutableStateOf("") }
    var editingTaskId by remember { mutableStateOf<Long?>(null) }
    var editingTaskDraft by remember { mutableStateOf("") }
    var thumbnail by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(imagePath) {
        thumbnail = imagePath?.let { imageStorage.loadImageBitmap(it, maxDimensionPx = 720) }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = imageStorage.copyPickedImageToInternal(uri)
                if (copied != null) {
                    imagePath = copied
                } else {
                    Toast.makeText(context, "Could not save selected image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun persistAndClose() {
        onSaveDetails(iconEmoji, noteText, urlText, tags, imagePath)
        onSaveMath?.invoke(numericValueInput.trim().toDoubleOrNull(), numericUnitInput.trim())
        onSaveTaskTracking?.invoke(
            priority.storageKey,
            manualProgress,
            dueDateMs,
            isTaskDone,
            showSubtaskRollup,
        )
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = { persistAndClose() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sheet_details_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = listOf(iconEmoji, node.text.replace("\n", " "))
                            .filter { it.isNotBlank() }
                            .joinToString(" "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = { persistAndClose() },
                    modifier = Modifier.testTag("details_save_button"),
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            // 1. Emoji / Icon Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_details_emoji),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Clear emoji option
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (iconEmoji.isEmpty()) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { iconEmoji = "" },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "No emoji",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    NodeTagsCodec.quickEmojis.forEach { emoji ->
                        val selected = iconEmoji == emoji
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { iconEmoji = emoji },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 20.sp)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = iconEmoji,
                    onValueChange = { if (it.length <= 4) iconEmoji = it },
                    placeholder = { Text("Custom emoji or icon…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_emoji_input"),
                )
            }

            HorizontalDivider(color = extras.subtleBorder)

            // 2. Status Tags
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_details_tags),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val customTags = tags.filter { existing ->
                        NodeTagsCodec.presetTags.none { it.equals(existing, ignoreCase = true) }
                    }
                    NodeTagsCodec.presetTags.forEach { preset ->
                        val selected = tags.any { it.equals(preset, ignoreCase = true) }
                        val tagColor = NodeTagsCodec.tagColor(preset)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                tags = if (selected) {
                                    tags.filterNot { it.equals(preset, ignoreCase = true) }
                                } else {
                                    tags + preset
                                }
                            },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(tagColor),
                                )
                            },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tagColor.copy(alpha = 0.22f),
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            modifier = Modifier.testTag("details_tag_${preset.lowercase().replace(' ', '_')}"),
                        )
                    }
                    customTags.forEach { custom ->
                        FilterChip(
                            selected = true,
                            onClick = { tags = tags.filterNot { it == custom } },
                            label = { Text(custom) },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Remove $custom",
                                    modifier = Modifier.size(14.dp),
                                )
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customTagInput,
                        onValueChange = { if (it.length <= 18) customTagInput = it },
                        placeholder = { Text("Custom tag…") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                val clean = customTagInput.trim()
                                if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
                                    tags = tags + clean
                                    customTagInput = ""
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            val clean = customTagInput.trim()
                            if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
                                tags = tags + clean
                                customTagInput = ""
                            }
                        },
                        enabled = customTagInput.trim().isNotEmpty(),
                    ) {
                        Text(stringResource(R.string.action_add_tag))
                    }
                }
            }

            HorizontalDivider(color = extras.subtleBorder)

            // 3. Detailed Notes
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_details_notes),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    placeholder = { Text(stringResource(R.string.sheet_details_notes_hint)) },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("details_notes_input"),
                )
                val noteHasLatex = remember(noteText) { LatexMathHelper.containsLatex(noteText) }
                val titleHasLatex = remember(node.text) { LatexMathHelper.containsLatex(node.text) }
                if (titleHasLatex) {
                    LatexPreviewCard(
                        text = node.text,
                        label = stringResource(R.string.latex_title_preview_label),
                    )
                }
                if (noteHasLatex) {
                    LatexPreviewCard(
                        text = noteText,
                        label = stringResource(R.string.latex_notes_preview_label),
                    )
                }
            }

            HorizontalDivider(color = extras.subtleBorder)

            // 3b. Voice Note Recording (Per Node, Offline .m4a)
            VoiceNoteSection(
                voiceNotePath = node.voiceNotePath,
                voiceNoteDurationMs = node.voiceNoteDurationMs,
                voiceNoteStorage = voiceNoteStorage,
                onVoiceNoteChanged = onSaveVoiceNote,
            )

            HorizontalDivider(color = extras.subtleBorder)

            // 3c. Node Reminder & Local Notification
            NodeReminderSection(
                reminderAtMs = node.reminderAtMs,
                onSetReminder = onSetReminder,
                onClearReminder = onClearReminder,
            )

            HorizontalDivider(color = extras.subtleBorder)

            // 3.5 Task Priority, Progress, Due Date & Parent Subtask Roll-up
            NodeTaskTrackingSection(
                priority = priority,
                manualProgress = manualProgress,
                dueDateMs = dueDateMs,
                isTaskDone = isTaskDone,
                showSubtaskRollup = showSubtaskRollup,
                hasChildren = hasChildren,
                progress = progress,
                onPriorityChanged = { priority = it },
                onManualProgressChanged = { manualProgress = it },
                onDueDateChanged = { dueDateMs = it },
                onTaskDoneChanged = { isTaskDone = it },
                onShowSubtaskRollupChanged = { showSubtaskRollup = it },
            )

            HorizontalDivider(color = extras.subtleBorder)

            // 4. Sub-Checklist with Live Progress
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.sheet_details_checklist),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (progress.hasAnyProgress) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${progress.percent}% (${progress.rolledDone}/${progress.rolledTotal})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                if (progress.hasAnyProgress) {
                    LinearProgressIndicator(
                        progress = { progress.fraction },
                        strokeCap = StrokeCap.Round,
                        color = if (progress.percent == 100) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                    )
                }

                checklistItems.forEachIndexed { index, item ->
                    val isEditingThis = editingTaskId == item.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = item.isDone,
                                onCheckedChange = { onToggleChecklistItem(item.id, it) },
                                modifier = Modifier.testTag("checklist_checkbox_${item.id}"),
                            )
                            if (isEditingThis) {
                                OutlinedTextField(
                                    value = editingTaskDraft,
                                    onValueChange = { editingTaskDraft = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        if (editingTaskDraft.trim().isNotEmpty()) {
                                            onUpdateChecklistItemText(item.id, editingTaskDraft)
                                        }
                                        editingTaskId = null
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = stringResource(R.string.action_save),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                Text(
                                    text = item.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (item.isDone) TextDecoration.LineThrough else null,
                                    ),
                                    color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            editingTaskId = item.id
                                            editingTaskDraft = item.text
                                        }
                                        .padding(vertical = 8.dp),
                                )
                                IconButton(
                                    onClick = { onMoveChecklistItem(item.id, true) },
                                    enabled = index > 0,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowUpward,
                                        contentDescription = "Move task up",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveChecklistItem(item.id, false) },
                                    enabled = index < checklistItems.lastIndex,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDownward,
                                        contentDescription = "Move task down",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteChecklistItem(item.id) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = "Delete task",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Add new checklist item row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newTaskInput,
                        onValueChange = { newTaskInput = it },
                        placeholder = { Text(stringResource(R.string.sheet_details_task_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (newTaskInput.trim().isNotEmpty()) {
                                    onAddChecklistItem(newTaskInput)
                                    newTaskInput = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("details_new_task_input"),
                    )
                    Button(
                        onClick = {
                            if (newTaskInput.trim().isNotEmpty()) {
                                onAddChecklistItem(newTaskInput)
                                newTaskInput = ""
                            }
                        },
                        enabled = newTaskInput.trim().isNotEmpty(),
                        modifier = Modifier.testTag("details_add_task_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.action_add_task),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = extras.subtleBorder)

            // 5. URL / Phone Link
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_details_url),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        placeholder = { Text(stringResource(R.string.sheet_details_url_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("details_url_input"),
                    )
                    OutlinedButton(
                        onClick = { openExternalLinkSafely(context, urlText) },
                        enabled = urlText.trim().isNotEmpty(),
                        modifier = Modifier.testTag("details_open_url_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_open_url))
                    }
                }
                val detectedUrls = remember(urlText, noteText) {
                    LinkPreviewFetcher.extractUrls(urlText, noteText)
                }
                if (detectedUrls.isNotEmpty()) {
                    LinkPreviewCardList(
                        urls = detectedUrls,
                        onOpenUrl = { clicked -> openExternalLinkSafely(context, clicked) },
                    )
                }
            }

            HorizontalDivider(color = extras.subtleBorder)

            // 5b. Numeric Value (SUM Roll-up)
            if (onSaveMath != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.sheet_details_math),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = numericValueInput,
                            onValueChange = { numericValueInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                            placeholder = { Text("0") },
                            label = { Text(stringResource(R.string.sheet_details_math_value)) },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f).testTag("details_math_value_input"),
                        )
                        OutlinedTextField(
                            value = numericUnitInput,
                            onValueChange = { if (it.length <= 10) numericUnitInput = it },
                            placeholder = { Text("hrs, $, pts") },
                            label = { Text(stringResource(R.string.sheet_details_math_unit)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("details_math_unit_input"),
                        )
                    }
                }
                HorizontalDivider(color = extras.subtleBorder)
            }

            // 5c. Inter-Map Deep Link (mindflow://map/{mapId}/node/{nodeId})
            if (onOpenInterMapLinkPicker != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.sheet_intermap_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (node.hasInterMapLink) {
                        Text(
                            text = node.interMapDeepLinkUri.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenInterMapLinkPicker,
                            modifier = Modifier.weight(1f).testTag("details_intermap_pick_button"),
                        ) {
                            Text(
                                stringResource(
                                    if (node.hasInterMapLink) R.string.action_change_link
                                    else R.string.action_link_another_map
                                )
                            )
                        }
                        if (node.hasInterMapLink && onJumpToLinkedNode != null) {
                            Button(
                                onClick = {
                                    persistAndClose()
                                    onJumpToLinkedNode(node.linkedMapId!!, node.linkedNodeId!!)
                                },
                                modifier = Modifier.weight(1f).testTag("details_intermap_jump_button"),
                            ) {
                                Text(stringResource(R.string.action_jump))
                            }
                        }
                    }
                }
                HorizontalDivider(color = extras.subtleBorder)
            }

            // 6. Image Attachment (Zero-Permission Android Photo Picker -> Internal Storage)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.sheet_details_image),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (thumbnail != null && imagePath != null) {
                    Image(
                        bitmap = thumbnail!!,
                        contentDescription = stringResource(R.string.cd_node_image),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenFullscreenImage(imagePath!!) }
                            .testTag("details_image_preview"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_replace_image))
                        }
                        TextButton(
                            onClick = { imagePath = null },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_remove_image),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("details_pick_image_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_pick_image))
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenImageDialog(
    imagePath: String,
    imageStorage: ImageAttachmentStorage,
    onDismiss: () -> Unit,
) {
    var bitmap by remember(imagePath) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(imagePath) {
        bitmap = imageStorage.loadImageBitmap(imagePath, maxDimensionPx = 1280)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss),
        ) {
            bitmap?.let { img ->
                Image(
                    bitmap = img,
                    contentDescription = stringResource(R.string.cd_node_image),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 40.dp, end = 16.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.cd_close_fullscreen),
                    tint = Color.White,
                )
            }
        }
    }
}

private fun openExternalLinkSafely(context: android.content.Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return
    val normalized = when {
        trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("tel:", ignoreCase = true) ||
            trimmed.startsWith("mailto:", ignoreCase = true) -> trimmed
        trimmed.matches(Regex("^[+]?[0-9\\-() ]{6,}$")) -> "tel:${trimmed.replace(" ", "")}"
        else -> "https://$trimmed"
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "No app available to open this link.", Toast.LENGTH_SHORT).show()
    }
}
