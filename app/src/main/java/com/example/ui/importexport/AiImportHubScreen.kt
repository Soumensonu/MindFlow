package com.example.ui.importexport

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PlaylistAddCheck
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.network.GeminiApiClient
import com.example.domain.ai.AiPromptMode
import com.example.domain.ai.JsonValidationResult
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.layout.MapLayoutType
import com.example.ui.canvas.MultimodalImportDialog
import com.example.ui.canvas.MultimodalSourceMode
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MindFlowTheme
import com.example.ui.viewmodel.AiImportEvent
import com.example.ui.viewmodel.AiImportHubViewModel
import com.example.ui.viewmodel.ImportTargetMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiImportHubScreen(
    viewModel: AiImportHubViewModel,
    onBack: () -> Unit,
    onOpenNewMap: (Long) -> Unit,
    onAttachToCanvas: (suspend (parentNodeId: Long, document: ParsedMindMapDocument) -> Boolean)? = null,
    geminiClient: GeminiApiClient? = null,
    onImportMultimodalDoc: (suspend (ParsedMindMapDocument) -> Long)? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val extras = MindFlowTheme.extras
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPromptPreview by remember { mutableStateOf(false) }
    var multimodalMode by remember { mutableStateOf<MultimodalSourceMode?>(null) }

    val promptCopiedMsg = stringResource(R.string.ai_hub_prompt_copied)
    val clipboardEmptyMsg = stringResource(R.string.ai_hub_clipboard_empty)
    val fileErrorMsg = stringResource(R.string.ai_hub_file_error)

    val openFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val text = readTextFromUriSafely(context, uri)
                if (text != null) {
                    viewModel.onRawJsonChanged(text)
                } else {
                    snackbarHostState.showSnackbar(fileErrorMsg)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AiImportEvent.OpenNewMap -> onOpenNewMap(event.mapId)
                AiImportEvent.ReturnToCanvas -> onBack()
                is AiImportEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_hub_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.ai_hub_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(11.dp),
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.ai_hub_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // =============================================================
                // OPTIONAL ONLINE — Image / PDF to Mind Map (Gemini Multimodal)
                // =============================================================
                if (geminiClient != null && onImportMultimodalDoc != null) {
                    HubSectionCard(
                        stepTitle = stringResource(R.string.mm_hub_card_title),
                        icon = Icons.Outlined.Image,
                    ) {
                        Text(
                            text = stringResource(R.string.mm_hub_card_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { multimodalMode = MultimodalSourceMode.IMAGE },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_hub_from_image_button"),
                            ) {
                                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.mm_entry_from_image), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = { multimodalMode = MultimodalSourceMode.PDF },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("ai_hub_from_pdf_button"),
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.mm_entry_from_pdf), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // =============================================================
                // STEP 1 — 1-Tap Copy AI Prompt Card
                // =============================================================
                HubSectionCard(
                    stepTitle = stringResource(R.string.ai_hub_step_1),
                    icon = Icons.Outlined.AutoAwesome,
                ) {
                    Text(
                        text = "Choose a prompt template, optionally add an instruction, copy it to your AI app, then paste the JSON below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiPromptMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.promptMode == mode,
                                onClick = { viewModel.onPromptModeSelected(mode) },
                                label = {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                modifier = Modifier.testTag("prompt_mode_${mode.name.lowercase()}"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.customInstruction,
                        onValueChange = viewModel::onCustomInstructionChanged,
                        label = {
                            Text(
                                text = stringResource(R.string.ai_hub_custom_instruction_label),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = extras.canvasBackground,
                            unfocusedContainerColor = extras.canvasBackground,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_hub_custom_instruction"),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = {
                                copyTextToClipboard(
                                    context = context,
                                    label = "MindFlow AI Prompt",
                                    text = uiState.previewPromptText(),
                                )
                                scope.launch {
                                    snackbarHostState.showSnackbar(promptCopiedMsg)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_ai_prompt_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.ai_hub_copy_prompt))
                        }

                        TextButton(
                            onClick = { showPromptPreview = !showPromptPreview },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("toggle_prompt_preview_button"),
                        ) {
                            Icon(
                                imageVector = if (showPromptPreview) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (showPromptPreview) R.string.ai_hub_hide_prompt
                                    else R.string.ai_hub_preview_prompt
                                ),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    AnimatedVisibility(visible = showPromptPreview) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = extras.canvasBackground,
                            border = BorderStroke(1.dp, extras.subtleBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = uiState.previewPromptText(),
                                style = TextStyle(
                                    fontFamily = JetBrainsMono,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp),
                            )
                        }
                    }
                }

                // =============================================================
                // STEP 2 — JSON Paste & File Input Area
                // =============================================================
                HubSectionCard(
                    stepTitle = stringResource(R.string.ai_hub_step_2),
                    icon = Icons.Outlined.ContentPaste,
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        AssistChip(
                            onClick = {
                                val pasted = readTextFromClipboard(context)
                                if (pasted.isNullOrBlank()) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar(clipboardEmptyMsg)
                                    }
                                } else {
                                    viewModel.onRawJsonChanged(pasted)
                                }
                            },
                            label = { Text(stringResource(R.string.ai_hub_paste_clipboard)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.ContentPaste,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("paste_json_chip"),
                        )
                        AssistChip(
                            onClick = {
                                openFileLauncher.launch(
                                    arrayOf("application/json", "text/plain", "*/*")
                                )
                            },
                            label = { Text(stringResource(R.string.ai_hub_load_file)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.FileOpen,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("load_json_file_chip"),
                        )
                        AssistChip(
                            onClick = {
                                openFileLauncher.launch(
                                    arrayOf(
                                        "text/xml",
                                        "application/xml",
                                        "text/x-opml",
                                        "application/x-freemind",
                                        "text/plain",
                                        "*/*",
                                    )
                                )
                            },
                            label = { Text(stringResource(R.string.ai_hub_load_xml)) },
                            leadingIcon = {
                                Icon(
                                    Icons.Outlined.AccountTree,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            modifier = Modifier.testTag("load_xml_file_chip"),
                        )
                        if (uiState.rawJson.isNotEmpty()) {
                            AssistChip(
                                onClick = viewModel::onClearJson,
                                label = { Text(stringResource(R.string.ai_hub_clear)) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Outlined.DeleteSweep,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                modifier = Modifier.testTag("clear_json_chip"),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.rawJson,
                        onValueChange = viewModel::onRawJsonChanged,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.ai_hub_json_placeholder),
                                style = TextStyle(
                                    fontFamily = JetBrainsMono,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                ),
                            )
                        },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMono,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = extras.canvasBackground,
                            unfocusedContainerColor = extras.canvasBackground,
                        ),
                        minLines = 6,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_hub_json_editor"),
                    )

                    // Live Validator Preview Card
                    when {
                        uiState.isValidating -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.ai_hub_validating),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        uiState.validationResult is JsonValidationResult.Valid -> {
                            val doc = (uiState.validationResult as JsonValidationResult.Valid).document
                            ValidationValidCard(document = doc)
                        }

                        uiState.validationResult is JsonValidationResult.Invalid -> {
                            val err = uiState.validationResult as JsonValidationResult.Invalid
                            ValidationErrorCard(error = err)
                        }
                    }
                }

                // =============================================================
                // STEP 3 — Import Options & Auto-Layout CTA
                // =============================================================
                HubSectionCard(
                    stepTitle = stringResource(R.string.ai_hub_step_3),
                    icon = Icons.Outlined.AccountTree,
                ) {
                    if (uiState.canAppendToSelected) {
                        val targetName = uiState.selectedNodeText?.takeIf { it.isNotBlank() } ?: "Selected Node"
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = uiState.importTargetMode == ImportTargetMode.APPEND_BRANCH,
                                onClick = { viewModel.onImportTargetModeChanged(ImportTargetMode.APPEND_BRANCH) },
                                label = {
                                    Text(
                                        text = stringResource(R.string.ai_hub_target_append, targetName),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("import_target_append"),
                            )
                            FilterChip(
                                selected = uiState.importTargetMode == ImportTargetMode.NEW_MAP,
                                onClick = { viewModel.onImportTargetModeChanged(ImportTargetMode.NEW_MAP) },
                                label = { Text(stringResource(R.string.ai_hub_target_new_map)) },
                                modifier = Modifier.testTag("import_target_new_map"),
                            )
                        }
                    }

                    if (uiState.importTargetMode == ImportTargetMode.NEW_MAP) {
                        OutlinedTextField(
                            value = uiState.titleOverride,
                            onValueChange = viewModel::onTitleOverrideChanged,
                            label = { Text(stringResource(R.string.ai_hub_map_title_label)) },
                            placeholder = {
                                Text(uiState.validDocument?.title ?: "Detected automatically from JSON")
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_hub_title_override"),
                        )

                        Text(
                            text = stringResource(R.string.ai_hub_layout_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MapLayoutType.entries.forEach { layout ->
                                FilterChip(
                                    selected = uiState.selectedLayout == layout,
                                    onClick = { viewModel.onLayoutSelected(layout) },
                                    label = { Text(layout.label) },
                                    modifier = Modifier.testTag("import_layout_${layout.name.lowercase()}"),
                                )
                            }
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "The imported JSON root and its children will attach neatly under your selected node. You can revert the entire branch in one tap using Undo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    val canImport = uiState.validDocument != null && !uiState.isImporting && !uiState.isValidating
                    Button(
                        onClick = { viewModel.importMindMap(onAttachToCanvas = onAttachToCanvas) },
                        enabled = canImport,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("ai_hub_import_button"),
                    ) {
                        if (uiState.isImporting) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(stringResource(R.string.ai_hub_importing))
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (uiState.importTargetMode == ImportTargetMode.APPEND_BRANCH && uiState.canAppendToSelected) {
                                        R.string.ai_hub_import_branch_cta
                                    } else {
                                        R.string.ai_hub_import_new_cta
                                    }
                                ),
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    val activeGemini = geminiClient
    val activeImporter = onImportMultimodalDoc
    multimodalMode?.let { mode ->
        if (activeGemini != null && activeImporter != null) {
            MultimodalImportDialog(
                initialMode = mode,
                geminiClient = activeGemini,
                onMapCreated = { doc ->
                    multimodalMode = null
                    scope.launch {
                        val mapId = activeImporter(doc)
                        onOpenNewMap(mapId)
                    }
                },
                onDismiss = { multimodalMode = null },
            )
        }
    }
}

@Composable
private fun HubSectionCard(
    stepTitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    val extras = MindFlowTheme.extras
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.subtleBorder),
        tonalElevation = if (extras.isDark) 2.dp else 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stepTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValidationValidCard(document: ParsedMindMapDocument) {
    val successColor = if (MindFlowTheme.extras.isDark) Color(0xFF34D399) else Color(0xFF059669)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = successColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, successColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("validation_valid_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = successColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (document.sourceFormat == "JSON") {
                        stringResource(R.string.ai_hub_valid_badge)
                    } else {
                        stringResource(R.string.ai_hub_valid_xml_badge, document.sourceFormat)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = successColor,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                ) {
                    Text(
                        text = document.layout.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }

            Text(
                text = "${document.root.emoji.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""}${document.title}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatPill(icon = Icons.Outlined.AccountTree, text = "${document.nodeCount} nodes")
                StatPill(icon = Icons.Outlined.Layers, text = "Depth ${document.maxDepth}")
                if (document.checklistCount > 0) {
                    StatPill(icon = Icons.Outlined.PlaylistAddCheck, text = "${document.checklistCount} tasks")
                }
                if (document.linkCount > 0) {
                    StatPill(icon = Icons.Outlined.Link, text = "${document.linkCount} links")
                }
            }

            if (document.wasSanitized) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.CleaningServices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.ai_hub_sanitized_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ValidationErrorCard(error: JsonValidationResult.Invalid) {
    val errorColor = MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, errorColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("validation_error_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = errorColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = error.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (!error.detail.isNullOrBlank()) {
                Text(
                    text = error.detail,
                    style = TextStyle(
                        fontFamily = JetBrainsMono,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                    ),
                )
            }
        }
    }
}

internal fun copyTextToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun readTextFromClipboard(context: Context): String? {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return null
    val clip = manager.primaryClip ?: return null
    if (clip.itemCount <= 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()
}

private suspend fun readTextFromUriSafely(context: Context, uri: Uri): String? =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }
