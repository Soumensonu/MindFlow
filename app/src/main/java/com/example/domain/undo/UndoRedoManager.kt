package com.example.domain.undo

import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeLinkEntity

data class MapSnapshot(
    val layoutType: String,
    val nodes: List<NodeEntity>,
    val checklistItems: List<NodeChecklistItemEntity> = emptyList(),
    val links: List<NodeLinkEntity> = emptyList(),
    val groups: List<NodeGroupEntity> = emptyList(),
    val connectorStyle: String = "CURVED",
)

/**
 * In-memory Undo/Redo snapshot manager scoped to the currently open mind map.
 * Capped at [maxHistory] steps so memory usage remains tiny and predictable.
 */
class UndoRedoManager(
    private val maxHistory: Int = 30,
) {
    private val undoStack = ArrayDeque<MapSnapshot>()
    private val redoStack = ArrayDeque<MapSnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun recordBeforeMutation(snapshot: MapSnapshot) {
        if (snapshot.nodes.isEmpty()) return
        undoStack.addLast(snapshot)
        while (undoStack.size > maxHistory) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    fun undo(current: MapSnapshot): MapSnapshot? {
        if (undoStack.isEmpty()) return null
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        while (redoStack.size > maxHistory) {
            redoStack.removeFirst()
        }
        return previous
    }

    fun redo(current: MapSnapshot): MapSnapshot? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        while (undoStack.size > maxHistory) {
            undoStack.removeFirst()
        }
        return next
    }

    fun discardLastUndo() {
        if (undoStack.isNotEmpty()) {
            undoStack.removeLast()
        }
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
