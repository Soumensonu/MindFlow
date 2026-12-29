package com.example.ui.canvas

import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.MultimodalMediaHelper
import com.example.data.media.PreparedMultimodalMedia
import com.example.data.network.GeminiApiClient
import com.example.data.network.GeminiResult
import com.example.domain.ai.JsonValidationResult
import com.example.domain.ai.MindFlowJsonCodec
import com.example.domain.ai.ParsedMindMapDocument
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class MultimodalSourceMode {
    IMAGE,
    PDF,
}

/**
 * Gemini Multimodal Image/PDF → Mind Map creator dialog.
 * Zero extra heavy OCR libraries: compresses images to ~1280px JPEG or sends small PDFs (<= 8 MB)
 * directly as `inlineData` to the user's configured Gemini model with cancel & preview/edit title.
 */
@Composable
fun MultimodalImportDialog(
    initialMode: MultimodalSourceMode,
    geminiClient: GeminiApiClient,
    onMapCreated: (ParsedMindMapDocument) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = MindFlowTheme.extras

    var mode by remember { mutableStateOf(initialMode) }
    var preparedMedia by remember { mutableStateOf<PreparedMultimodalMedia?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var instruction by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var isGenerating by remember { mutableStateOf(false) }
    var activeJob by remember { mutableStateOf<Job?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var previewDoc by remember { mutableStateOf<ParsedMindMapDocument?>(null) }
    var editableTitle by remember { mutableStateOf("") }

    fun loadImageUri(uri: Uri) {
        scope.launch {
            isProcessing = true
            errorMessage = null
            previewDoc = null
            MultimodalMediaHelper.prepareImageForGemini(context, uri)
                .onSuccess { preparedMedia = it }
                .onFailure { err -> errorMessage = err.message ?: context.getString(R.string.mm_error_image_load) }
            isProcessing = false
        }
    }

    fun loadPdfUri(uri: Uri) {
        scope.launch {
            isProcessing = true
            errorMessage = null
            previewDoc = null
            MultimodalMediaHelper.preparePdfForGemini(context, uri)
                .onSuccess { preparedMedia = it }
                .onFailure { err -> errorMessage = err.message ?: context.getString(R.string.mm_error_pdf_load) }
            isProcessing = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) loadImageUri(uri) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            loadImageUri(uri)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) loadPdfUri(uri) }

    fun startExtraction() {
        val media = preparedMedia ?: return
        activeJob?.cancel()
        activeJob = scope.launch {
            isGenerating = true
            errorMessage = null
            try {
                when (
                    val res = geminiClient.generateMindMapFromMedia(
                        base64Data = media.base64Data,
                        mimeType = media.mimeType,
                        extraInstruction = instruction,
                    )
                ) {
                    is GeminiResult.Error -> {
                        errorMessage = res.message
                    }
                    is GeminiResult.Success -> {
                        when (val parsed = MindFlowJsonCodec.parseAndValidate(res.data)) {
                            is JsonValidationResult.Valid -> {
                                previewDoc = parsed.document
                                editableTitle = parsed.document.title
                            }
                            is JsonValidationResult.Invalid -> {
                                errorMessage = context.getString(
                                    R.string.mm_error_parse_json,
                                    parsed.message,
                                )
                            }
                            JsonValidationResult.Empty -> {
                                errorMessage = context.getString(R.string.mm_error_empty_response)
                            }
                        }
                    }
                }
            } finally {
                isGenerating = false
            }
        }
    }

    val busy = isProcessing || isGenerating

    AlertDialog(
        onDismissRequest = {
            if (!busy) onDismiss()
        },
        icon = {
            Icon(
                imageVector = if (mode == MultimodalSourceMode.PDF) Icons.Outlined.PictureAsPdf else Icons.Outlined.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(
                    when {
                        previewDoc != null -> R.string.mm_preview_title
                        mode == MultimodalSourceMode.PDF -> R.string.mm_pdf_title
                        else -> R.string.mm_image_title
                    }
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val doc = previewDoc
                if (doc != null) {
                    // Preview & Edit Title step before inserting into Room DB
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.mm_preview_stats,
                                    doc.nodeCount,
                                    doc.root.children.size,
                                    doc.layout.label,
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.mm_preview_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    OutlinedTextField(
                        value = editableTitle,
                        onValueChange = { editableTitle = it },
                        label = { Text(stringResource(R.string.dialog_map_title_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mm_preview_title_input"),
                    )

                    if (doc.root.children.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = stringResource(R.string.mm_preview_branches_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            doc.root.children.take(6).forEach { branch ->
                                Text(
                                    text = "• ${branch.text}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(
                            if (mode == MultimodalSourceMode.PDF) R.string.mm_pdf_subtitle
                            else R.string.mm_image_subtitle
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Source picker buttons
                    if (mode == MultimodalSourceMode.IMAGE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("mm_pick_gallery_button"),
                            ) {
                                Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.mm_action_gallery), maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val uri = MultimodalMediaHelper.createTempCameraUri(context)
                                        pendingCameraUri = uri
                                        cameraLauncher.launch(uri)
                                    }.onFailure { err ->
                                        errorMessage = err.message ?: context.getString(R.string.mm_error_camera)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("mm_take_photo_button"),
                            ) {
                                Icon(Icons.Outlined.CameraAlt, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.mm_action_camera), maxLines = 1)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            enabled = !busy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("mm_pick_pdf_button"),
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.mm_action_choose_pdf))
                        }
                    }

                    // Selected file preview
                    preparedMedia?.let { media ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, extras.subtleBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                media.previewBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = stringResource(R.string.mm_image_preview_cd),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(8.dp)),
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (mode == MultimodalSourceMode.PDF) {
                                            Icons.Outlined.PictureAsPdf
                                        } else {
                                            Icons.Outlined.Image
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = media.displayName,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = Formatter.formatShortFileSize(context, media.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = instruction,
                        onValueChange = { instruction = it },
                        label = { Text(stringResource(R.string.mm_instruction_label)) },
                        placeholder = { Text(stringResource(R.string.mm_instruction_hint)) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (busy) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 4.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(
                                text = stringResource(
                                    if (isProcessing) R.string.mm_status_preparing
                                    else R.string.mm_status_analyzing
                                ),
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
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                if (preparedMedia != null && !busy) {
                                    TextButton(
                                        onClick = ::startExtraction,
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
                }
            }
        },
        dismissButton = {
            if (isGenerating) {
                TextButton(
                    onClick = {
                        activeJob?.cancel()
                        activeJob = null
                        isGenerating = false
                    },
                    modifier = Modifier.testTag("mm_cancel_request_button"),
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
        confirmButton = {
            val doc = previewDoc
            if (doc != null) {
                Button(
                    onClick = {
                        val finalTitle = editableTitle.trim().ifBlank { doc.title }
                        onMapCreated(doc.copy(title = finalTitle))
                    },
                    modifier = Modifier.testTag("mm_create_map_confirm_button"),
                ) {
                    Text(stringResource(R.string.action_create))
                }
            } else {
                Button(
                    onClick = ::startExtraction,
                    enabled = preparedMedia != null && !busy,
                    modifier = Modifier.testTag("mm_extract_button"),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ai_action_generate))
                }
            }
        },
    )
}
