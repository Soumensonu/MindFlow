package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PlaylistAddCheck
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.FolderEntity
import com.example.data.local.FolderIcon
import com.example.data.preferences.AppLanguage
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodePalette
import com.example.domain.templates.MindFlowTemplate
import com.example.domain.templates.MindFlowTemplates
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.text.font.FontWeight
import com.example.domain.templates.TemplateCategory
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassFilterPill
import com.example.ui.theme.GlassIconWell
import com.example.ui.theme.GlassSearchBar
import com.example.ui.theme.GlassSpecs
import com.example.ui.theme.MindFlowTheme

@Composable
fun TemplatesTabContent(
    folders: List<FolderEntity>,
    initialFolderId: Long?,
    appLanguage: AppLanguage,
    isCreating: Boolean,
    onCreateFromTemplate: (MindFlowTemplate, String, MapLayoutType, Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allTemplates = remember { MindFlowTemplates.all }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TemplateCategory?>(null) }
    var selectedTemplate by remember { mutableStateOf<MindFlowTemplate?>(null) }
    val extras = MindFlowTheme.extras

    val categoryCounts = remember(allTemplates) {
        allTemplates.groupingBy { it.category }.eachCount()
    }

    val filteredTemplates = remember(selectedCategory, searchQuery, appLanguage) {
        MindFlowTemplates.filter(
            category = selectedCategory,
            query = searchQuery,
            language = appLanguage,
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Editorial Header + Glass Search Bar + Translucent Category Filter Pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.templates_header_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.templates_header_subtitle_count, allTemplates.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            GlassSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = stringResource(R.string.templates_search_placeholder),
                clearContentDescription = stringResource(R.string.action_clear_search),
                testTag = "templates_search_input",
                clearTestTag = "templates_clear_search_button",
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassFilterPill(
                    label = "${stringResource(R.string.templates_category_all)} (${allTemplates.size})",
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    testTag = "template_cat_all",
                )
                TemplateCategory.entries.forEach { cat ->
                    val accent = remember(cat.accentHex) { NodePalette.parseColor(cat.accentHex) }
                    val count = categoryCounts[cat] ?: 0
                    GlassFilterPill(
                        label = "${cat.localizedLabel(appLanguage)} ($count)",
                        selected = selectedCategory == cat,
                        accentColor = accent,
                        onClick = {
                            selectedCategory = if (selectedCategory == cat) null else cat
                        },
                        leadingContent = {
                            Icon(
                                imageVector = cat.iconVector(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(15.dp),
                            )
                        },
                        testTag = "template_cat_${cat.id}",
                    )
                }
            }
        }

        if (filteredTemplates.isEmpty()) {
            TemplatesEmptyState(
                onReset = {
                    searchQuery = ""
                    selectedCategory = null
                },
                modifier = Modifier.weight(1f),
            )
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val gridColumns = if (maxWidth >= 600.dp) {
                    GridCells.Adaptive(minSize = 188.dp)
                } else {
                    GridCells.Fixed(2)
                }
                LazyVerticalGrid(
                    columns = gridColumns,
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 112.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("templates_grid"),
                ) {
                    if (selectedCategory != null || searchQuery.isNotBlank()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = stringResource(R.string.templates_showing_count, filteredTemplates.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 2.dp),
                            )
                        }
                    }
                    items(
                        items = filteredTemplates,
                        key = { it.id },
                    ) { template ->
                        TemplateCard(
                            template = template,
                            appLanguage = appLanguage,
                            onClick = { if (!isCreating) selectedTemplate = template },
                        )
                    }
                }
            }
        }
    }

    selectedTemplate?.let { template ->
        TemplatePreviewDialog(
            template = template,
            folders = folders,
            initialFolderId = initialFolderId,
            appLanguage = appLanguage,
            isCreating = isCreating,
            onDismiss = { if (!isCreating) selectedTemplate = null },
            onConfirm = { customTitle, chosenLayout, chosenFolderId ->
                selectedTemplate = null
                onCreateFromTemplate(template, customTitle, chosenLayout, chosenFolderId)
            },
        )
    }
}

@Composable
private fun TemplateCard(
    template: MindFlowTemplate,
    appLanguage: AppLanguage,
    onClick: () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val accentColor = remember(template.category.accentHex) {
        NodePalette.parseColor(template.category.accentHex)
    }
    val previewNodes = remember(template.id, appLanguage) {
        template.previewNodes(appLanguage)
    }

    GlassCard(
        onClick = onClick,
        shape = GlassSpecs.CardShape,
        borderWidth = GlassSpecs.RimWidthThin,
        elevation = if (extras.isDark) 10.dp else 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("template_card_${template.id}"),
    ) {
        Column {
            // High-contrast glowing live mini-map preview matching template layout
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .padding(start = 8.dp, end = 8.dp, top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 0.75.dp,
                        color = accentColor.copy(alpha = if (extras.isDark) 0.24f else 0.16f),
                        shape = RoundedCornerShape(14.dp),
                    ),
            ) {
                MiniMapPreviewCanvas(
                    nodes = previewNodes,
                    layoutTypeKey = template.layout.storageKey,
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(
                            if (extras.isDark) Color(0xB80B0E14) else Color(0xE0FFFFFF),
                        )
                        .border(
                            width = 0.5.dp,
                            color = if (extras.isDark) Color.White.copy(alpha = 0.18f) else extras.subtleBorder,
                            shape = CircleShape,
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = template.layout.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Translucent tinted category badge pill
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (extras.isDark) 0.16f else 0.11f))
                        .border(
                            width = 0.5.dp,
                            color = accentColor.copy(alpha = if (extras.isDark) 0.36f else 0.24f),
                            shape = CircleShape,
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = template.category.iconVector(),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(11.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = template.category.localizedLabel(appLanguage),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = accentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = "${template.emoji} ${template.localizedTitle(appLanguage)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = template.localizedDescription(appLanguage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TemplateMetaChip(
                        icon = Icons.Outlined.AccountTree,
                        text = "${template.nodeCount}",
                    )
                    if (template.checklistCount > 0) {
                        TemplateMetaChip(
                            icon = Icons.Outlined.PlaylistAddCheck,
                            text = "${template.checklistCount}",
                        )
                    }
                    if (template.groupCount > 0) {
                        TemplateMetaChip(
                            icon = Icons.Outlined.SelectAll,
                            text = "${template.groupCount}",
                            tint = accentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateMetaChip(
    icon: ImageVector,
    text: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val isDark = MindFlowTheme.extras.isDark
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (isDark) Color.White.copy(alpha = 0.06f) else Color(0xFF0F172A).copy(alpha = 0.05f))
            .border(
                width = 0.5.dp,
                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.08f),
                shape = CircleShape,
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TemplatesEmptyState(
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GlassIconWell(
            icon = Icons.Outlined.Search,
            tint = MaterialTheme.colorScheme.primary,
            size = 68.dp,
            iconSize = 28.dp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.templates_empty_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.templates_empty_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(14.dp))
        TextButton(
            onClick = onReset,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.templates_reset_filters))
        }
    }
}

@Composable
private fun TemplatePreviewDialog(
    template: MindFlowTemplate,
    folders: List<FolderEntity>,
    initialFolderId: Long?,
    appLanguage: AppLanguage,
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, MapLayoutType, Long?) -> Unit,
) {
    val localizedTitle = remember(template.id, appLanguage) { template.localizedTitle(appLanguage) }
    var title by remember(template.id, appLanguage) { mutableStateOf(localizedTitle) }
    var chosenLayout by remember(template.id) { mutableStateOf(template.layout) }
    var selectedFolderId by remember(template.id, initialFolderId) { mutableStateOf(initialFolderId) }
    val accentColor = remember(template.category.accentHex) {
        NodePalette.parseColor(template.category.accentHex)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "${template.emoji} $localizedTitle",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = "${template.category.localizedLabel(appLanguage)} • ${template.nodeCount} nodes • ${template.layout.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = template.localizedDescription(appLanguage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.template_preview_title_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("template_title_input"),
                )

                Text(
                    text = stringResource(R.string.template_preview_layout_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MapLayoutType.entries.forEach { layout ->
                        FilterChip(
                            selected = chosenLayout == layout,
                            onClick = { chosenLayout = layout },
                            label = { Text(layout.label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("template_layout_${layout.name.lowercase()}"),
                        )
                    }
                }

                if (folders.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.folder_new_map_label),
                        style = MaterialTheme.typography.labelLarge,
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
                            modifier = Modifier.testTag("template_folder_unfiled"),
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
                                modifier = Modifier.testTag("template_folder_${folder.id}"),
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
                    onConfirm(
                        title.trim().ifEmpty { localizedTitle },
                        chosenLayout,
                        selectedFolderId,
                    )
                },
                enabled = !isCreating,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("template_confirm_create_button"),
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(stringResource(R.string.template_create_map_button))
            }
        },
    )
}

private fun TemplateCategory.iconVector(): ImageVector = when (this) {
    TemplateCategory.WORK -> Icons.Outlined.WorkOutline
    TemplateCategory.PROJECT -> Icons.Outlined.RocketLaunch
    TemplateCategory.IDEATION -> Icons.Outlined.Lightbulb
    TemplateCategory.STUDY -> Icons.Outlined.School
    TemplateCategory.LIFE -> Icons.Outlined.FavoriteBorder
    TemplateCategory.CREATIVE_AI -> Icons.Outlined.AutoAwesome
}
