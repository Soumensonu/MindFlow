package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.FolderEntity
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.preferences.AppLanguage
import com.example.data.repository.MindFlowRepository
import com.example.data.repository.MindMapCardSummary
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.MapLayoutType
import com.example.domain.templates.MindFlowTemplate
import com.example.ui.dashboard.FolderFilter
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class DashboardTab {
    MY_MAPS,
    TEMPLATES,
    SETTINGS,
}

data class GlobalNodeSearchResult(
    val map: MindMapEntity,
    val node: NodeEntity,
    val matchedInNote: Boolean,
    val matchedTag: String?,
)

data class DashboardUiState(
    val selectedTab: DashboardTab = DashboardTab.MY_MAPS,
    val searchQuery: String = "",
    val folders: List<FolderEntity> = emptyList(),
    val selectedFolderFilter: FolderFilter = FolderFilter.All,
    val pinnedMaps: List<MindMapCardSummary> = emptyList(),
    val otherMaps: List<MindMapCardSummary> = emptyList(),
    val nodeSearchResults: List<GlobalNodeSearchResult> = emptyList(),
    val totalMapCount: Int = 0,
    val unfiledMapCount: Int = 0,
    val folderMapCounts: Map<Long, Int> = emptyMap(),
    val isDarkMode: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
    val isLoading: Boolean = true,
    val isCreatingFromTemplate: Boolean = false,
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class DashboardViewModel(
    private val repository: MindFlowRepository,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(DashboardTab.MY_MAPS)
    private val _searchQuery = MutableStateFlow("")
    private val _folderFilter = MutableStateFlow<FolderFilter>(FolderFilter.All)
    private val _isSeedComplete = MutableStateFlow(false)
    private val _isCreatingFromTemplate = MutableStateFlow(false)

    private val _openMapEvent = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val openMapEvent: SharedFlow<Long> = _openMapEvent.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureWelcomeMapSeeded()
            _isSeedComplete.value = true
        }
    }

    private val matchedNodesFlow = _searchQuery
        .debounce(180L)
        .distinctUntilChanged()
        .mapLatest { rawQuery ->
            val trimmed = rawQuery.trim()
            if (trimmed.isEmpty()) {
                emptyList()
            } else {
                repository.searchNodesAcrossMaps(trimmed)
            }
        }

    val uiState: StateFlow<DashboardUiState> = combine(
        repository.observeMapSummaries(),
        combine(repository.observeFolders(), _folderFilter) { folders, filter -> folders to filter },
        combine(_searchQuery, matchedNodesFlow) { query, nodes -> query to nodes },
        combine(repository.darkModeEnabled, repository.settingsFlow) { isDark, settings -> isDark to settings.language },
        combine(_selectedTab, _isCreatingFromTemplate, _isSeedComplete) { tab, creating, seeded ->
            Triple(tab, creating, seeded)
        },
    ) { summaries, (folders, folderFilter), (query, matchedNodes), (isDark, appLanguage), (tab, creating, seedDone) ->
        val validFilter = when (folderFilter) {
            is FolderFilter.Folder -> if (folders.any { it.id == folderFilter.folderId }) folderFilter else FolderFilter.All
            else -> folderFilter
        }
        val folderFiltered = when (validFilter) {
            FolderFilter.All -> summaries
            FolderFilter.Unfiled -> summaries.filter { it.map.folderId == null }
            is FolderFilter.Folder -> summaries.filter { it.map.folderId == validFilter.folderId }
        }
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            folderFiltered
        } else {
            folderFiltered.filter { it.map.title.contains(trimmed, ignoreCase = true) }
        }
        val mapById = summaries.associateBy { it.map.id }
        val nodeResults = if (trimmed.isEmpty()) {
            emptyList()
        } else {
            val allowedMapIds = folderFiltered.map { it.map.id }.toSet()
            matchedNodes.mapNotNull { node ->
                val mapSummary = mapById[node.mapId] ?: return@mapNotNull null
                if (validFilter !is FolderFilter.All && node.mapId !in allowedMapIds) return@mapNotNull null
                val matchedTitle = node.text.contains(trimmed, ignoreCase = true)
                val matchedNote = !matchedTitle && node.note.contains(trimmed, ignoreCase = true)
                val matchedTag = NodeTagsCodec.decode(node.tagsJson).firstOrNull { it.contains(trimmed, ignoreCase = true) }
                GlobalNodeSearchResult(
                    map = mapSummary.map,
                    node = node,
                    matchedInNote = matchedNote,
                    matchedTag = matchedTag,
                )
            }
        }
        val (pinned, others) = filtered.partition { it.map.isPinned }
        val folderCounts = summaries
            .mapNotNull { it.map.folderId }
            .groupingBy { it }
            .eachCount()
        val unfiledCount = summaries.count { it.map.folderId == null }
        DashboardUiState(
            selectedTab = tab,
            searchQuery = query,
            folders = folders,
            selectedFolderFilter = validFilter,
            pinnedMaps = pinned,
            otherMaps = others,
            nodeSearchResults = nodeResults,
            totalMapCount = summaries.size,
            unfiledMapCount = unfiledCount,
            folderMapCounts = folderCounts,
            isDarkMode = isDarkModeOrFallback(isDark),
            appLanguage = appLanguage,
            isLoading = !seedDone && summaries.isEmpty(),
            isCreatingFromTemplate = creating,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState(),
    )

    fun onSelectTab(tab: DashboardTab) {
        _selectedTab.value = tab
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun onSelectFolderFilter(filter: FolderFilter) {
        _folderFilter.value = filter
    }

    fun onCreateFolder(name: String, colorHex: String, iconKey: String = "folder") {
        viewModelScope.launch {
            val newId = repository.createFolder(name, colorHex, iconKey)
            if (newId != null) {
                _folderFilter.value = FolderFilter.Folder(newId)
            }
        }
    }

    fun onRenameFolder(folderId: Long, name: String, colorHex: String, iconKey: String = "folder") {
        viewModelScope.launch {
            repository.renameFolder(folderId, name, colorHex, iconKey)
        }
    }

    fun onDeleteFolder(folderId: Long) {
        val current = _folderFilter.value
        if (current is FolderFilter.Folder && current.folderId == folderId) {
            _folderFilter.value = FolderFilter.All
        }
        viewModelScope.launch {
            repository.deleteFolderSafely(folderId)
        }
    }

    fun onMoveMapToFolder(mapId: Long, folderId: Long?) {
        viewModelScope.launch {
            repository.moveMapToFolder(mapId, folderId)
        }
    }

    fun onCreateFromTemplate(
        template: MindFlowTemplate,
        customTitle: String,
        layout: MapLayoutType,
        folderId: Long? = null,
    ) {
        if (_isCreatingFromTemplate.value) return
        val lang = uiState.value.appLanguage
        viewModelScope.launch {
            _isCreatingFromTemplate.value = true
            try {
                val newMapId = repository.createMapFromTemplate(
                    template = template,
                    titleOverride = customTitle,
                    layoutOverride = layout,
                    folderId = folderId,
                    language = lang,
                )
                _openMapEvent.tryEmit(newMapId)
            } finally {
                _isCreatingFromTemplate.value = false
            }
        }
    }

    fun onToggleTheme() {
        val next = !uiState.value.isDarkMode
        viewModelScope.launch {
            repository.setDarkModeEnabled(next)
        }
    }

    fun onCreateMap(title: String, folderIdOverride: Long? = null, useOverride: Boolean = false) {
        val activeFolderId = if (useOverride) {
            folderIdOverride
        } else {
            (_folderFilter.value as? FolderFilter.Folder)?.folderId
        }
        viewModelScope.launch {
            val newMapId = repository.createMapWithRoot(title, folderId = activeFolderId)
            _openMapEvent.tryEmit(newMapId)
        }
    }

    fun onRenameMap(mapId: Long, newTitle: String) {
        viewModelScope.launch {
            repository.renameMap(mapId, newTitle)
        }
    }

    fun onTogglePin(map: MindMapEntity) {
        viewModelScope.launch {
            repository.togglePinned(map)
        }
    }

    fun onDuplicateMap(mapId: Long) {
        viewModelScope.launch {
            repository.duplicateMap(mapId)
        }
    }

    fun onDeleteMap(mapId: Long) {
        viewModelScope.launch {
            repository.deleteMap(mapId)
        }
    }

    private fun isDarkModeOrFallback(value: Boolean): Boolean = value
}
