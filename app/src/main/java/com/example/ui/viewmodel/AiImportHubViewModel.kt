package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.MindFlowRepository
import com.example.domain.ai.AiPromptMode
import com.example.domain.ai.JsonValidationResult
import com.example.domain.ai.MindFlowJsonCodec
import com.example.domain.ai.MindFlowPromptBuilder
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.export.MindMapXmlCodec
import com.example.domain.layout.MapLayoutType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ImportTargetMode {
    NEW_MAP,
    APPEND_BRANCH,
}

data class AiImportHubUiState(
    val promptMode: AiPromptMode = AiPromptMode.STANDARD,
    val customInstruction: String = "",
    val rawJson: String = "",
    val isValidating: Boolean = false,
    val validationResult: JsonValidationResult = JsonValidationResult.Empty,
    val importTargetMode: ImportTargetMode = ImportTargetMode.NEW_MAP,
    val titleOverride: String = "",
    val selectedLayout: MapLayoutType = MapLayoutType.TREE_RIGHT,
    val userPickedLayout: Boolean = false,
    val isImporting: Boolean = false,
    val sourceMapId: Long? = null,
    val selectedNodeId: Long? = null,
    val selectedNodeText: String? = null,
) {
    val canAppendToSelected: Boolean
        get() = sourceMapId != null && selectedNodeId != null

    val validDocument: ParsedMindMapDocument?
        get() = (validationResult as? JsonValidationResult.Valid)?.document

    fun previewPromptText(): String = MindFlowPromptBuilder.buildPrompt(
        mode = promptMode,
        customInstruction = customInstruction,
        selectedNodeText = selectedNodeText,
    )
}

sealed interface AiImportEvent {
    data class OpenNewMap(val mapId: Long) : AiImportEvent
    data object ReturnToCanvas : AiImportEvent
    data class ShowMessage(val message: String) : AiImportEvent
}

@OptIn(FlowPreview::class)
class AiImportHubViewModel(
    private val repository: MindFlowRepository,
    sourceMapId: Long?,
    selectedNodeId: Long?,
    selectedNodeText: String?,
) : ViewModel() {

    private val initialCanAppend = sourceMapId != null && selectedNodeId != null

    private val _uiState = MutableStateFlow(
        AiImportHubUiState(
            promptMode = if (initialCanAppend) AiPromptMode.APPEND_BRANCH else AiPromptMode.STANDARD,
            importTargetMode = if (initialCanAppend) ImportTargetMode.APPEND_BRANCH else ImportTargetMode.NEW_MAP,
            sourceMapId = sourceMapId,
            selectedNodeId = selectedNodeId,
            selectedNodeText = selectedNodeText,
        )
    )
    val uiState: StateFlow<AiImportHubUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AiImportEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<AiImportEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            _uiState
                .map { it.rawJson }
                .distinctUntilChanged()
                .debounce(180)
                .collectLatest { raw ->
                    if (raw.isBlank()) {
                        _uiState.update {
                            it.copy(
                                isValidating = false,
                                validationResult = JsonValidationResult.Empty,
                                userPickedLayout = false,
                            )
                        }
                        return@collectLatest
                    }
                    _uiState.update { it.copy(isValidating = true) }
                    val result = withContext(Dispatchers.Default) {
                        if (MindMapXmlCodec.looksLikeXml(raw)) {
                            MindMapXmlCodec.parseAuto(raw)
                        } else {
                            MindFlowJsonCodec.parseAndValidate(raw)
                        }
                    }
                    _uiState.update { current ->
                        if (result is JsonValidationResult.Valid) {
                            val doc = result.document
                            current.copy(
                                isValidating = false,
                                validationResult = result,
                                titleOverride = if (current.titleOverride.isBlank() ||
                                    current.titleOverride == current.validDocument?.title
                                ) doc.title else current.titleOverride,
                                selectedLayout = if (current.userPickedLayout) current.selectedLayout else doc.layout,
                            )
                        } else {
                            current.copy(
                                isValidating = false,
                                validationResult = result,
                            )
                        }
                    }
                }
        }
    }

    fun onPromptModeSelected(mode: AiPromptMode) {
        _uiState.update { it.copy(promptMode = mode) }
    }

    fun onCustomInstructionChanged(text: String) {
        _uiState.update { it.copy(customInstruction = text) }
    }

    fun onRawJsonChanged(json: String) {
        _uiState.update {
            it.copy(
                rawJson = json,
                isValidating = json.isNotBlank(),
            )
        }
    }

    fun onClearJson() {
        _uiState.update {
            it.copy(
                rawJson = "",
                isValidating = false,
                validationResult = JsonValidationResult.Empty,
                titleOverride = "",
                userPickedLayout = false,
            )
        }
    }

    fun onImportTargetModeChanged(mode: ImportTargetMode) {
        if (mode == ImportTargetMode.APPEND_BRANCH && !_uiState.value.canAppendToSelected) return
        _uiState.update { it.copy(importTargetMode = mode) }
    }

    fun onTitleOverrideChanged(title: String) {
        _uiState.update { it.copy(titleOverride = title) }
    }

    fun onLayoutSelected(layout: MapLayoutType) {
        _uiState.update { it.copy(selectedLayout = layout, userPickedLayout = true) }
    }

    fun importMindMap(
        onAttachToCanvas: (suspend (parentNodeId: Long, document: ParsedMindMapDocument) -> Boolean)? = null,
    ) {
        val state = _uiState.value
        val doc = state.validDocument ?: run {
            _events.tryEmit(AiImportEvent.ShowMessage("Please fix format errors before importing."))
            return
        }
        if (state.isImporting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            try {
                if (state.importTargetMode == ImportTargetMode.APPEND_BRANCH && state.canAppendToSelected) {
                    val parentId = state.selectedNodeId!!
                    val mapId = state.sourceMapId!!
                    val ok = if (onAttachToCanvas != null) {
                        onAttachToCanvas(parentId, doc)
                    } else {
                        repository.importBranchUnderNode(mapId, parentId, doc) != null
                    }
                    if (ok) {
                        _events.tryEmit(AiImportEvent.ReturnToCanvas)
                    } else {
                        _events.tryEmit(AiImportEvent.ShowMessage("Failed to attach branch."))
                    }
                } else {
                    val newMapId = repository.importMindMapAsNewMap(
                        document = doc,
                        titleOverride = state.titleOverride.trim().ifEmpty { doc.title },
                        layoutOverride = state.selectedLayout,
                    )
                    _events.tryEmit(AiImportEvent.OpenNewMap(newMapId))
                }
            } catch (ex: Exception) {
                _events.tryEmit(
                    AiImportEvent.ShowMessage(ex.message ?: "Import failed. No changes were saved.")
                )
            } finally {
                _uiState.update { it.copy(isImporting = false) }
            }
        }
    }
}
