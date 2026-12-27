package com.example.data.repository

import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeShape
import com.example.domain.layout.NodePalette

object WelcomeMapSeeder {

    data class SeedNodeSpec(
        val key: String,
        val parentKey: String?,
        val text: String,
        val note: String,
        val colorHex: String,
        val shape: NodeShape,
        val isCollapsed: Boolean = false,
        val orderIndex: Int = 0,
    )

    fun buildWelcomeMap(): MindMapEntity {
        val now = System.currentTimeMillis()
        return MindMapEntity(
            title = "Welcome Mind Map",
            layoutType = MindMapEntity.DEFAULT_LAYOUT_TREE_RIGHT,
            isPinned = true,
            createdAt = now,
            updatedAt = now,
        )
    }

    fun buildWelcomeNodes(): List<SeedNodeSpec> = listOf(
        SeedNodeSpec(
            key = "root",
            parentKey = null,
            text = "Welcome to\nMindFlow",
            note = "Your private offline mind mapping studio.",
            colorHex = "#5B7CFA",
            shape = NodeShape.PILL,
        ),
        SeedNodeSpec(
            key = "gestures",
            parentKey = "root",
            text = "Quick Gestures",
            note = "",
            colorHex = "#0EA5E9",
            shape = NodeShape.ROUNDED,
            orderIndex = 0,
        ),
        SeedNodeSpec(
            key = "g1",
            parentKey = "gestures",
            text = "Drag canvas to pan",
            note = "",
            colorHex = "#0EA5E9",
            shape = NodeShape.PILL,
            orderIndex = 0,
        ),
        SeedNodeSpec(
            key = "g2",
            parentKey = "gestures",
            text = "Pinch to zoom (30%–250%)",
            note = "",
            colorHex = "#0EA5E9",
            shape = NodeShape.PILL,
            orderIndex = 1,
        ),
        SeedNodeSpec(
            key = "g3",
            parentKey = "gestures",
            text = "Double-tap node to edit",
            note = "",
            colorHex = "#0EA5E9",
            shape = NodeShape.PILL,
            orderIndex = 2,
        ),
        SeedNodeSpec(
            key = "organize",
            parentKey = "root",
            text = "Organize Ideas",
            note = "",
            colorHex = "#10B981",
            shape = NodeShape.ROUNDED,
            orderIndex = 1,
        ),
        SeedNodeSpec(
            key = "o1",
            parentKey = "organize",
            text = "Add child & sibling nodes",
            note = "",
            colorHex = "#10B981",
            shape = NodeShape.ROUNDED,
            orderIndex = 0,
        ),
        SeedNodeSpec(
            key = "o2",
            parentKey = "organize",
            text = "Auto-Arrange tree layout",
            note = "",
            colorHex = "#10B981",
            shape = NodeShape.ROUNDED,
            orderIndex = 1,
        ),
        SeedNodeSpec(
            key = "style",
            parentKey = "root",
            text = "Visual Style",
            note = "",
            colorHex = "#8B5CF6",
            shape = NodeShape.ROUNDED,
            isCollapsed = true,
            orderIndex = 2,
        ),
        SeedNodeSpec(
            key = "s1",
            parentKey = "style",
            text = "10 curated color swatches",
            note = "",
            colorHex = "#8B5CF6",
            shape = NodeShape.PILL,
            orderIndex = 0,
        ),
        SeedNodeSpec(
            key = "s2",
            parentKey = "style",
            text = "Rounded, Pill & Rect shapes",
            note = "",
            colorHex = "#8B5CF6",
            shape = NodeShape.RECTANGLE,
            orderIndex = 1,
        ),
        SeedNodeSpec(
            key = "s3",
            parentKey = "style",
            text = "Dark obsidian & Light themes",
            note = "",
            colorHex = "#8B5CF6",
            shape = NodeShape.ROUNDED,
            orderIndex = 2,
        ),
        SeedNodeSpec(
            key = "offline",
            parentKey = "root",
            text = "100% Offline First",
            note = "",
            colorHex = "#F59E0B",
            shape = NodeShape.ROUNDED,
            orderIndex = 3,
        ),
        SeedNodeSpec(
            key = "f1",
            parentKey = "offline",
            text = "Instant Room SQLite saves",
            note = "",
            colorHex = "#F59E0B",
            shape = NodeShape.ROUNDED,
            orderIndex = 0,
        ),
        SeedNodeSpec(
            key = "f2",
            parentKey = "offline",
            text = "No cloud or internet needed",
            note = "",
            colorHex = "#F59E0B",
            shape = NodeShape.ROUNDED,
            orderIndex = 1,
        ),
    )

    fun toNodeEntity(mapId: Long, parentId: Long?, spec: SeedNodeSpec): NodeEntity {
        return NodeEntity(
            mapId = mapId,
            parentId = parentId,
            text = spec.text,
            note = spec.note,
            posX = 0f,
            posY = 0f,
            colorHex = spec.colorHex,
            textColorHex = NodePalette.readableTextHex(spec.colorHex),
            shape = spec.shape.storageKey,
            isCollapsed = spec.isCollapsed,
            orderIndex = spec.orderIndex,
        )
    }
}
