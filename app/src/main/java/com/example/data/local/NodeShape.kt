package com.example.data.local

enum class NodeShape(val storageKey: String) {
    ROUNDED("ROUNDED"),
    PILL("PILL"),
    RECTANGLE("RECTANGLE");

    companion object {
        fun fromKey(key: String?): NodeShape =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: ROUNDED
    }
}
