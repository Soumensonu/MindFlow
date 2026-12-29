package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.network.GeminiApiClient
import com.example.data.network.GeminiResult
import com.example.data.security.AiChatHistoryStorage
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiChatRole
import com.example.domain.ai.AiChatScope
import com.example.domain.ai.AiCopilotHelper
import com.example.domain.ai.AiSuggestedNodeEdit
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.launch

/**
 * In-map AI Chat Copilot modal bottom sheet scoped to the active map or selected node subtree.
 * Supports quick actions, explicit approval of suggested nodes, and confirmed Clear Chat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatSheet(
    mapId: Long,
    mapTitle: String,
    nodes: List<NodeEntity>,
    checklistByNodeId: Map<Long, List<NodeChecklistItemEntity>>,
    selectedNode: NodeEntity?,
    geminiClient: GeminiApiClient,
    chatHistoryStorage: AiChatHistoryStorage,
    onApplySuggestedNodes: (List<AiSuggestedNodeEdit>) -> Unit,
    onTriggerFindGaps: (targetNodeId: Long, scope: AiChatScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()

    val rootNode = remember(nodes) { nodes.firstOrNull { it.isMainRoot } ?: nodes.firstOrNull() }
    val validParentIds = remember(nodes) { nodes.map { it.id }.toSet() }

    var chatScope by remember {
        mutableStateOf(if (selectedNode != null) AiChatScope.SELECTED_NODE else AiChatScope.WHOLE_MAP)
    }
    var messages by remember(mapId) { mutableStateOf(chatHistoryStorage.loadMessages(mapId)) }
    var inputDraft by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var lastFailedPrompt by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val activeFocusNode = if (chatScope == AiChatScope.SELECTED_NODE && selectedNode != null) {
        selectedNode
    } else {
        rootNode
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun persist(next: List<AiChatMessage>) {
        messages = next
        chatHistoryStorage.saveMessages(mapId, next)
    }

    fun sendPrompt(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty() || isSending) return
        val fallbackId = activeFocusNode?.id ?: return

        val mapContext = AiCopilotHelper.serializeMapContext(
            mapTitle = mapTitle,
            nodes = nodes,
            checklistByNodeId = checklistByNodeId,
            scope = chatScope,
            selectedNodeId = selectedNode?.id,
        )

        val userMsg = AiChatMessage(role = AiChatRole.USER, text = clean)
        val updatedWithUser = messages + userMsg
        persist(updatedWithUser)
        inputDraft = ""
        errorMessage = null
        lastFailedPrompt = null

        scope.launch {
            isSending = true
            when (
                val res = geminiClient.chatWithMap(
                    mapTitle = mapTitle,
                    mapContext = mapContext,
                    history = updatedWithUser.dropLast(1),
                    userMessage = clean,
                    fallbackParentId = fallbackId,
                    validParentIds = validParentIds,
                    focusNodeText = if (chatScope == AiChatScope.SELECTED_NODE) selectedNode?.text else null,
                )
            ) {
                is GeminiResult.Success -> {
                    val aiMsg = AiChatMessage(
                        role = AiChatRole.ASSISTANT,
                        text = res.data.replyText,
                        suggestedNodes = res.data.suggestedNodes,
                    )
                    persist(messages + aiMsg)
                }
                is GeminiResult.Error -> {
                    errorMessage = res.message
                    lastFailedPrompt = clean
                }
            }
            isSending = false
        }
    }

    val summarizePrompt = stringResource(R.string.ai_chat_prompt_summarize)
    val expandPrompt = stringResource(
        R.string.ai_chat_prompt_expand,
        activeFocusNode?.text ?: mapTitle,
    )
    val simplifyPrompt = stringResource(R.string.ai_chat_prompt_simplify)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 640.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ai_chat_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = mapTitle.ifBlank { stringResource(R.string.app_name) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.testTag("ai_chat_clear_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.ai_chat_clear_action),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("ai_chat_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Scope toggle: Whole Map vs Selected Node
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = chatScope == AiChatScope.WHOLE_MAP,
                    onClick = { chatScope = AiChatScope.WHOLE_MAP },
                    label = { Text(stringResource(R.string.ai_chat_scope_whole_map)) },
                    modifier = Modifier.testTag("ai_chat_scope_whole"),
                )
                FilterChip(
                    selected = chatScope == AiChatScope.SELECTED_NODE,
                    onClick = { if (selectedNode != null) chatScope = AiChatScope.SELECTED_NODE },
                    enabled = selectedNode != null,
                    label = {
                        Text(
                            text = selectedNode?.text?.take(18)?.let {
                                stringResource(R.string.ai_chat_scope_node_named, it)
                            } ?: stringResource(R.string.ai_chat_scope_selected_node),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    modifier = Modifier.testTag("ai_chat_scope_node"),
                )
            }

            // Quick action chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = { sendPrompt(summarizePrompt) },
                    enabled = !isSending,
                    leadingIcon = { Icon(Icons.Outlined.Summarize, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.ai_chat_chip_summarize)) },
                    modifier = Modifier.testTag("ai_chat_chip_summarize"),
                )
                AssistChip(
                    onClick = { sendPrompt(expandPrompt) },
                    enabled = !isSending,
                    leadingIcon = { Icon(Icons.Outlined.AddCircleOutline, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.ai_chat_chip_expand)) },
                    modifier = Modifier.testTag("ai_chat_chip_expand"),
                )
                AssistChip(
                    onClick = {
                        val targetId = activeFocusNode?.id ?: return@AssistChip
                        onDismiss()
                        onTriggerFindGaps(targetId, chatScope)
                    },
                    enabled = !isSending && activeFocusNode != null,
                    leadingIcon = { Icon(Icons.Outlined.Psychology, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.ai_chat_chip_find_gaps)) },
                    modifier = Modifier.testTag("ai_chat_chip_find_gaps"),
                )
                AssistChip(
                    onClick = { sendPrompt(simplifyPrompt) },
                    enabled = !isSending,
                    leadingIcon = { Icon(Icons.Outlined.School, null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.ai_chat_chip_simplify)) },
                    modifier = Modifier.testTag("ai_chat_chip_simplify"),
                )
            }

            HorizontalDivider(color = extras.subtleBorder)

            // Message Thread
            if (messages.isEmpty() && !isSending && errorMessage == null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 24.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = stringResource(R.string.ai_chat_empty_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.ai_chat_empty_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 6.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        ChatBubbleItem(
                            message = msg,
                            onApplyNodes = {
                                if (!msg.appliedToMap && msg.suggestedNodes.isNotEmpty()) {
                                    onApplySuggestedNodes(msg.suggestedNodes)
                                    persist(
                                        messages.map {
                                            if (it.id == msg.id) it.copy(appliedToMap = true) else it
                                        }
                                    )
                                }
                            },
                        )
                    }
                    if (isSending) {
                        item(key = "ai_chat_typing") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = stringResource(R.string.ai_status_thinking),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f),
                        )
                        lastFailedPrompt?.let { retryPrompt ->
                            TextButton(
                                onClick = { sendPrompt(retryPrompt) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Outlined.Refresh, null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.action_retry))
                            }
                        }
                    }
                }
            }

            // Input bar
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = inputDraft,
                    onValueChange = { inputDraft = it },
                    placeholder = { Text(stringResource(R.string.ai_chat_input_hint)) },
                    maxLines = 4,
                    enabled = !isSending,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input"),
                )
                Button(
                    onClick = { sendPrompt(inputDraft) },
                    enabled = !isSending && inputDraft.trim().isNotEmpty(),
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_chat_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = stringResource(R.string.ai_chat_send_cd),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.ai_chat_clear_dialog_title)) },
            text = { Text(stringResource(R.string.ai_chat_clear_dialog_body)) },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        messages = emptyList()
                        errorMessage = null
                        lastFailedPrompt = null
                        chatHistoryStorage.clearChat(mapId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("ai_chat_clear_confirm_button"),
                ) {
                    Text(stringResource(R.string.ai_chat_clear_action))
                }
            },
        )
    }
}

@Composable
private fun ChatBubbleItem(
    message: AiChatMessage,
    onApplyNodes: () -> Unit,
) {
    val isUser = message.role == AiChatRole.USER
    val extras = MindFlowTheme.extras

    Column(
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            color = if (isUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            },
            border = if (isUser) null else BorderStroke(1.dp, extras.subtleBorder),
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )

                if (!isUser && message.suggestedNodes.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.ai_chat_suggested_nodes_header, message.suggestedNodes.size),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            message.suggestedNodes.forEach { edit ->
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "• ${listOf(edit.emoji, edit.title).filter { it.isNotBlank() }.joinToString(" ")}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (edit.note.isNotBlank()) {
                                        Text(
                                            text = "  ${edit.note}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            if (message.appliedToMap) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.ai_chat_applied_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = onApplyNodes,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_chat_apply_nodes_button"),
                                ) {
                                    Icon(Icons.Outlined.AddCircleOutline, null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.ai_chat_apply_to_map))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
