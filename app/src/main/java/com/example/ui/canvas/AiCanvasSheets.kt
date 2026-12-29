package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.network.AiTopicSuggestion
import com.example.data.network.GeminiApiClient
import com.example.data.network.GeminiResult
import com.example.domain.ai.AiPromptMode
import com.example.domain.ai.JsonValidationResult
import com.example.domain.ai.MindFlowJsonCodec
import com.example.domain.ai.ParsedMindMapDocument
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.launch

/**
 * Dialog to generate a brand-new mind map from a topic or raw notes via the user's configured Gemini API key.
 */
@Composable
fun AiGenerateMapDialog(
    geminiClient: GeminiApiClient,
    onMapGenerated: (ParsedMindMapDocument) -> Unit,
    onOpenOfflineImportHub: (() -> Unit)? = null,
    onOpenFromImage: (() -> Unit)? = null,
    onOpenFromPdf: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var topicInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = { Text(stringResource(R.string.ai_generate_map_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.ai_generate_map_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = {
                        topicInput = it
                        errorMessage = null
                    },
                    placeholder = { Text(stringResource(R.string.ai_generate_map_hint)) },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_generate_topic_input"),
                )
                if (isLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            text = stringResource(R.string.ai_status_thinking),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                if (onOpenFromImage != null || onOpenFromPdf != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (onOpenFromImage != null) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenFromImage()
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_generate_from_image_button"),
                            ) {
                                Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.mm_entry_from_image), maxLines = 1)
                            }
                        }
                        if (onOpenFromPdf != null) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    onOpenFromPdf()
                                },
                                enabled = !isLoading,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_generate_from_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.mm_entry_from_pdf), maxLines = 1)
                            }
                        }
                    }
                }
                if (onOpenOfflineImportHub != null) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenOfflineImportHub()
                        },
                        enabled = !isLoading,
                    ) {
                        Text(stringResource(R.string.ai_use_offline_hub_instead))
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prompt = topicInput.trim()
                    if (prompt.isEmpty()) return@Button
                    scope.launch {
                        isLoading = true
                        errorMessage = null
                        when (val res = geminiClient.generateMindMapJson(prompt, AiPromptMode.STANDARD)) {
                            is GeminiResult.Error -> {
                                errorMessage = res.message
                                isLoading = false
                            }
                            is GeminiResult.Success -> {
                                when (val parsed = MindFlowJsonCodec.parseAndValidate(res.data)) {
                                    is JsonValidationResult.Valid -> {
                                        isLoading = false
                                        onMapGenerated(parsed.document)
                                    }
                                    is JsonValidationResult.Invalid -> {
                                        errorMessage = "${parsed.title}: ${parsed.message}"
                                        isLoading = false
                                    }
                                    JsonValidationResult.Empty -> {
                                        errorMessage = "AI returned an empty response."
                                        isLoading = false
                                    }
                                }
                            }
                        }
                    }
                },
                enabled = !isLoading && topicInput.trim().isNotEmpty(),
                modifier = Modifier.testTag("ai_generate_confirm_button"),
            ) {
                Text(stringResource(R.string.ai_action_generate))
            }
        },
    )
}

/**
 * Preview/confirm bottom sheet for AI Expand Node: calls Gemini for 3–6 sub-topics,
 * lets the user toggle/review items, then attaches selected ones with 1-step Undo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiExpandNodeSheet(
    nodeText: String,
    mapTitle: String,
    parentText: String?,
    geminiClient: GeminiApiClient,
    onAttachSelected: (List<AiTopicSuggestion>) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var suggestions by remember { mutableStateOf<List<AiTopicSuggestion>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasRequested by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun fetchSuggestions() {
        scope.launch {
            isLoading = true
            hasRequested = true
            errorMessage = null
            when (
                val res = geminiClient.expandNodeTopics(
                    nodeText = nodeText,
                    mapTitle = mapTitle,
                    parentContext = parentText,
                )
            ) {
                is GeminiResult.Error -> {
                    errorMessage = res.message
                    suggestions = emptyList()
                }
                is GeminiResult.Success -> {
                    suggestions = res.data
                }
            }
            isLoading = false
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_expand_node_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = nodeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!hasRequested && !isLoading) {
                Button(
                    onClick = ::fetchSuggestions,
                    modifier = Modifier.fillMaxWidth().testTag("ai_expand_fetch_button"),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ai_action_suggest_children))
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.ai_status_thinking))
                }
            }

            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                OutlinedButton(onClick = ::fetchSuggestions, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_retry))
                }
            }

            if (suggestions.isNotEmpty()) {
                suggestions.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            1.dp,
                            if (item.selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else extras.subtleBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { checked ->
                                    suggestions = suggestions.mapIndexed { i, old ->
                                        if (i == idx) old.copy(selected = checked) else old
                                    }
                                },
                            )
                            Column(modifier = Modifier.weight(1f).padding(top = 6.dp, end = 8.dp)) {
                                Text(
                                    text = listOf(item.emoji, item.text).filter { it.isNotBlank() }.joinToString(" "),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (item.note.isNotBlank()) {
                                    Text(
                                        text = item.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                val selectedList = suggestions.filter { it.selected }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = ::fetchSuggestions,
                        enabled = !isLoading,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_regenerate))
                    }
                    Button(
                        onClick = {
                            onAttachSelected(selectedList)
                            onDismiss()
                        },
                        enabled = selectedList.isNotEmpty() && !isLoading,
                        modifier = Modifier.weight(1.3f).testTag("ai_expand_attach_button"),
                    ) {
                        Text(stringResource(R.string.ai_action_attach_selected, selectedList.size))
                    }
                }
            }
        }
    }
}

/**
 * Bottom sheet summarizing a branch via Gemini, offering 1-tap save to Note or Callout bubble.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSummarizeBranchSheet(
    branchTitle: String,
    branchOutline: String,
    geminiClient: GeminiApiClient,
    onSaveToNote: (String) -> Unit,
    onAddAsCallout: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var summary by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun generateSummary() {
        scope.launch {
            isLoading = true
            errorMessage = null
            when (val res = geminiClient.summarizeBranch(branchTitle, branchOutline)) {
                is GeminiResult.Error -> errorMessage = res.message
                is GeminiResult.Success -> summary = res.data
            }
            isLoading = false
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.ai_summarize_branch_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = branchTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (summary.isBlank() && !isLoading) {
                Button(
                    onClick = ::generateSummary,
                    modifier = Modifier.fillMaxWidth().testTag("ai_summarize_fetch_button"),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ai_action_summarize))
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.ai_status_thinking))
                }
            }

            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (summary.isNotBlank()) {
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveToNote(summary.trim())
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.ai_save_to_note))
                    }
                    Button(
                        onClick = {
                            onAddAsCallout(summary.trim())
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.ai_add_callout))
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
