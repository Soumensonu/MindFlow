package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.repository.MindFlowRepository
import com.example.domain.backup.MapSafetySnapshotStorage

class DashboardViewModelFactory(
    private val repository: MindFlowRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DashboardViewModel::class.java)) {
            return DashboardViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class CanvasViewModelFactory(
    private val mapId: Long,
    private val repository: MindFlowRepository,
    private val safetySnapshotStorage: MapSafetySnapshotStorage? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CanvasViewModel::class.java)) {
            return CanvasViewModel(mapId, repository, safetySnapshotStorage) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}

class AiImportHubViewModelFactory(
    private val repository: MindFlowRepository,
    private val sourceMapId: Long? = null,
    private val selectedNodeId: Long? = null,
    private val selectedNodeText: String? = null,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AiImportHubViewModel::class.java)) {
            return AiImportHubViewModel(
                repository = repository,
                sourceMapId = sourceMapId,
                selectedNodeId = selectedNodeId,
                selectedNodeText = selectedNodeText,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
