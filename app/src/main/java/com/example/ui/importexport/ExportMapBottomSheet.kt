package com.example.ui.importexport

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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Polyline
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.domain.content.NodeProgress
import com.example.domain.export.MarkdownExportOptions
import com.example.domain.export.MindMapExportRenderer
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class ExportFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    PDF("PDF", "pdf", "application/pdf"),
    SVG("SVG", "svg", "image/svg+xml"),
    MARKDOWN("Markdown", "md", "text/markdown"),
    CSV("CSV", "csv", "text/csv"),
    JSON("JSON", "json", "application/json"),
    OPML("OPML 2.0", "opml", "text/xml"),
    FREEMIND("FreeMind (.mm)", "mm", "application/x-freemind"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportMapBottomSheet(
    map: MindMapEntity,
    allNodes: List<NodeEntity>,
    links: List<NodeLinkEntity>,
    progressByNodeId: Map<Long, NodeProgress>,
    checklistCount: Int,
    includeDotGrid: Boolean,
    loadExportJson: suspend () -> String?,
    loadExportMarkdown: suspend (MarkdownExportOptions) -> String?,
    loadExportSvg: suspend (lightBackground: Boolean) -> String?,
    loadExportCsv: suspend () -> String?,
    loadExportOpml: suspend () -> String?,
    loadExportFreeMind: suspend () -> String?,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extras = MindFlowTheme.extras
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFormat by remember { mutableStateOf(ExportFormat.PNG) }
    var lightBackground by remember { mutableStateOf(!extras.isDark) }
    var mdUseHeadings by remember { mutableStateOf(true) }
    var mdIncludeNotes by remember { mutableStateOf(true) }
    var mdIncludeTaskMeta by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }

    var previewText by remember { mutableStateOf<String?>(null) }
    var loadingPreview by remember { mutableStateOf(false) }

    val safeBaseName = remember(map.title) { MindMapExportRenderer.sanitizeFileName(map.title) }

    val copiedJsonMsg = stringResource(R.string.export_copied)
    val copiedMdMsg = stringResource(R.string.export_md_copied)
    val copiedSvgMsg = stringResource(R.string.export_svg_copied)
    val copiedCsvMsg = stringResource(R.string.export_csv_copied)
    val copiedXmlMsg = stringResource(R.string.export_xml_copied)
    val savedGenericMsg = stringResource(R.string.export_saved_generic)
    val failedGenericMsg = stringResource(R.string.export_failed_generic)
    val tooLargeMsg = stringResource(R.string.export_too_large)

    val currentMdOptions = remember(mdUseHeadings, mdIncludeNotes, mdIncludeTaskMeta) {
        MarkdownExportOptions(
            useHeadings = mdUseHeadings,
            includeNotes = mdIncludeNotes,
            includeTaskMetadata = mdIncludeTaskMeta,
        )
    }

    LaunchedEffect(selectedFormat, lightBackground, currentMdOptions) {
        when (selectedFormat) {
            ExportFormat.MARKDOWN -> {
                loadingPreview = true
                previewText = loadExportMarkdown(currentMdOptions)
                loadingPreview = false
            }
            ExportFormat.SVG -> {
                loadingPreview = true
                previewText = loadExportSvg(lightBackground)
                loadingPreview = false
            }
            ExportFormat.CSV -> {
                loadingPreview = true
                previewText = loadExportCsv()
                loadingPreview = false
            }
            ExportFormat.JSON -> {
                loadingPreview = true
                previewText = loadExportJson()
                loadingPreview = false
            }
            ExportFormat.OPML -> {
                loadingPreview = true
                previewText = loadExportOpml()
                loadingPreview = false
            }
            ExportFormat.FREEMIND -> {
                loadingPreview = true
                previewText = loadExportFreeMind()
                loadingPreview = false
            }
            else -> {
                previewText = null
            }
        }
    }

    suspend fun generateBinaryExportFile(format: ExportFormat): File? {
        return try {
            val bitmap = MindMapExportRenderer.renderToBitmap(
                map = map,
                allNodes = allNodes,
                links = links,
                progressByNodeId = progressByNodeId,
                lightBackground = lightBackground,
                includeDotGrid = includeDotGrid && format != ExportFormat.PDF,
            )
            try {
                when (format) {
                    ExportFormat.PNG -> MindMapExportRenderer.saveBitmapToCache(context, bitmap, safeBaseName, isJpg = false)
                    ExportFormat.JPG -> MindMapExportRenderer.saveBitmapToCache(context, bitmap, safeBaseName, isJpg = true)
                    ExportFormat.PDF -> MindMapExportRenderer.renderToPdfCache(context, map, bitmap, safeBaseName, lightBackground)
                    else -> null
                }
            } finally {
                bitmap.recycle()
            }
        } catch (_: OutOfMemoryError) {
            onFeedback(tooLargeMsg)
            null
        } catch (_: Exception) {
            onFeedback(failedGenericMsg)
            null
        }
    }

    var pendingSaveFormat by remember { mutableStateOf<ExportFormat?>(null) }

    suspend fun handleSaveUri(uri: Uri?) {
        val fmt = pendingSaveFormat ?: selectedFormat
        pendingSaveFormat = null
        if (uri == null) return

        isWorking = true
        try {
            val ok = when (fmt) {
                ExportFormat.MARKDOWN -> {
                    val content = loadExportMarkdown(currentMdOptions) ?: return
                    writeTextToUriSafely(context, uri, content)
                }
                ExportFormat.SVG -> {
                    val content = loadExportSvg(lightBackground) ?: return
                    writeTextToUriSafely(context, uri, content)
                }
                ExportFormat.CSV -> {
                    val content = loadExportCsv() ?: return
                    writeTextToUriSafely(context, uri, content)
                }
                ExportFormat.JSON -> {
                    val content = loadExportJson() ?: return
                    writeTextToUriSafely(context, uri, content)
                }
                ExportFormat.OPML -> {
                    val content = loadExportOpml() ?: return
                    writeTextToUriSafely(context, uri, content)
                }
                ExportFormat.FREEMIND -> {
                    val content = loadExportFreeMind() ?: return
                    writeTextToUriSafely(context, uri, content)
                }
                ExportFormat.PNG, ExportFormat.JPG, ExportFormat.PDF -> {
                    val file = generateBinaryExportFile(fmt) ?: return
                    copyFileToUriSafely(context, file, uri)
                }
            }
            onFeedback(if (ok) savedGenericMsg else failedGenericMsg)
            if (ok) onDismiss()
        } finally {
            isWorking = false
        }
    }

    val saveMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri -> scope.launch { handleSaveUri(uri) } }

    val saveSvgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri -> scope.launch { handleSaveUri(uri) } }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> scope.launch { handleSaveUri(uri) } }

    val saveGenericLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri -> scope.launch { handleSaveUri(uri) } }

    val isRasterOrPdf = selectedFormat in listOf(ExportFormat.PNG, ExportFormat.JPG, ExportFormat.PDF)
    val supportsBgToggle = isRasterOrPdf || selectedFormat == ExportFormat.SVG

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.export_suite_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.export_suite_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Format Selector Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExportFormat.entries.forEach { fmt ->
                    FilterChip(
                        selected = fmt == selectedFormat,
                        onClick = { if (!isWorking) selectedFormat = fmt },
                        leadingIcon = {
                            val icon = when (fmt) {
                                ExportFormat.PNG, ExportFormat.JPG -> Icons.Outlined.Image
                                ExportFormat.PDF -> Icons.Outlined.PictureAsPdf
                                ExportFormat.SVG -> Icons.Outlined.Polyline
                                ExportFormat.MARKDOWN -> Icons.Outlined.Description
                                ExportFormat.CSV -> Icons.Outlined.TableChart
                                ExportFormat.JSON -> Icons.Outlined.DataObject
                                ExportFormat.OPML, ExportFormat.FREEMIND -> Icons.Outlined.Code
                            }
                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(fmt.label) },
                        modifier = Modifier.testTag("export_format_${fmt.name.lowercase()}"),
                    )
                }
            }

            // Stats Pills
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportStatChip("${allNodes.size} nodes")
                if (checklistCount > 0) ExportStatChip("$checklistCount tasks")
                if (links.isNotEmpty()) ExportStatChip("${links.size} links")
            }

            // Markdown format options (Headings + Bullets vs Nested Bullets Only, notes, task meta)
            AnimatedVisibility(visible = selectedFormat == ExportFormat.MARKDOWN) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            FilterChip(
                                selected = mdUseHeadings,
                                onClick = { mdUseHeadings = true },
                                label = { Text(stringResource(R.string.export_md_headings_mode)) },
                                modifier = Modifier.testTag("export_md_mode_headings"),
                            )
                            FilterChip(
                                selected = !mdUseHeadings,
                                onClick = { mdUseHeadings = false },
                                label = { Text(stringResource(R.string.export_md_bullets_mode)) },
                                modifier = Modifier.testTag("export_md_mode_bullets"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.export_md_include_notes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Switch(
                                checked = mdIncludeNotes,
                                onCheckedChange = { mdIncludeNotes = it },
                                modifier = Modifier.testTag("export_md_notes_switch"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.export_md_include_tasks),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Switch(
                                checked = mdIncludeTaskMeta,
                                onCheckedChange = { mdIncludeTaskMeta = it },
                                modifier = Modifier.testTag("export_md_tasks_switch"),
                            )
                        }
                    }
                }
            }

            // Light / Print background option for PNG / JPG / PDF / SVG
            AnimatedVisibility(visible = supportsBgToggle) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.export_light_bg),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    if (lightBackground) R.string.export_bg_print_desc
                                    else R.string.export_bg_theme_desc
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = lightBackground,
                            onCheckedChange = { lightBackground = it },
                            modifier = Modifier.testTag("export_light_bg_switch"),
                        )
                    }
                }
            }

            // Live monospace preview for text-based formats (Markdown / SVG / CSV / JSON / OPML / FreeMind)
            AnimatedVisibility(visible = !isRasterOrPdf) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extras.canvasBackground,
                    border = BorderStroke(1.dp, extras.subtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 110.dp, max = 210.dp),
                ) {
                    if (loadingPreview) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        }
                    } else {
                        Text(
                            text = previewText.orEmpty().take(6000),
                            style = TextStyle(
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                        )
                    }
                }
            }

            if (isWorking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.export_rendering),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isRasterOrPdf) {
                    OutlinedButton(
                        onClick = {
                            val content = previewText ?: return@OutlinedButton
                            copyTextToClipboard(context, map.title, content)
                            onFeedback(
                                when (selectedFormat) {
                                    ExportFormat.MARKDOWN -> copiedMdMsg
                                    ExportFormat.SVG -> copiedSvgMsg
                                    ExportFormat.CSV -> copiedCsvMsg
                                    ExportFormat.OPML, ExportFormat.FREEMIND -> copiedXmlMsg
                                    else -> copiedJsonMsg
                                }
                            )
                            onDismiss()
                        },
                        enabled = !isWorking && !previewText.isNullOrBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_copy_button"),
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(stringResource(R.string.export_copy), maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isWorking = true
                            try {
                                val file = when (selectedFormat) {
                                    ExportFormat.PNG, ExportFormat.JPG, ExportFormat.PDF ->
                                        generateBinaryExportFile(selectedFormat)
                                    ExportFormat.MARKDOWN -> {
                                        val md = loadExportMarkdown(currentMdOptions) ?: return@launch
                                        MindMapExportRenderer.writeTextToCache(context, md, "${safeBaseName}.md")
                                    }
                                    ExportFormat.SVG -> {
                                        val svg = loadExportSvg(lightBackground) ?: return@launch
                                        MindMapExportRenderer.writeTextToCache(context, svg, "${safeBaseName}.svg")
                                    }
                                    ExportFormat.CSV -> {
                                        val csv = loadExportCsv() ?: return@launch
                                        MindMapExportRenderer.writeTextToCache(context, csv, "${safeBaseName}.csv")
                                    }
                                    ExportFormat.JSON -> {
                                        val json = loadExportJson() ?: return@launch
                                        MindMapExportRenderer.writeTextToCache(context, json, "${safeBaseName}.json")
                                    }
                                    ExportFormat.OPML -> {
                                        val xml = loadExportOpml() ?: return@launch
                                        MindMapExportRenderer.writeTextToCache(context, xml, "${safeBaseName}.opml")
                                    }
                                    ExportFormat.FREEMIND -> {
                                        val mm = loadExportFreeMind() ?: return@launch
                                        MindMapExportRenderer.writeTextToCache(context, mm, "${safeBaseName}.mm")
                                    }
                                } ?: return@launch
                                MindMapExportRenderer.shareFile(
                                    context = context,
                                    file = file,
                                    mimeType = selectedFormat.mimeType,
                                    chooserTitle = "Share ${map.title}",
                                )
                                onDismiss()
                            } finally {
                                isWorking = false
                            }
                        }
                    },
                    enabled = !isWorking,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_share_button"),
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(stringResource(R.string.export_share), maxLines = 1)
                }

                Button(
                    onClick = {
                        pendingSaveFormat = selectedFormat
                        val fileName = "${safeBaseName}.${selectedFormat.extension}"
                        when (selectedFormat) {
                            ExportFormat.MARKDOWN -> saveMdLauncher.launch(fileName)
                            ExportFormat.SVG -> saveSvgLauncher.launch(fileName)
                            ExportFormat.CSV -> saveCsvLauncher.launch(fileName)
                            else -> saveGenericLauncher.launch(fileName)
                        }
                    },
                    enabled = !isWorking,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 48.dp)
                        .testTag("export_save_button"),
                ) {
                    Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(stringResource(R.string.export_save_device), maxLines = 1)
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun ExportStatChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

private suspend fun writeTextToUriSafely(context: Context, uri: Uri, content: String): Boolean =
    withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(content.toByteArray(Charsets.UTF_8))
                stream.flush()
            } != null
        } catch (_: Exception) {
            false
        }
    }

private suspend fun copyFileToUriSafely(context: Context, file: File, uri: Uri): Boolean =
    withContext(Dispatchers.IO) {
        try {
            file.inputStream().use { input ->
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    input.copyTo(out)
                    out.flush()
                }
            } != null
        } catch (_: Exception) {
            false
        }
    }
