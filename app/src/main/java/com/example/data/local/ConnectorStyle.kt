package com.example.data.local

/**
 * Per-map branch connector line style stored in `mind_maps.connectorStyle`.
 */
enum class ConnectorStyle(val storageKey: String) {
    CURVED("CURVED"),
    ORTHOGONAL("ORTHOGONAL"),
    TAPERED("TAPERED"),
    DASHED("DASHED"),
    DOTTED("DOTTED");

    companion object {
        fun fromKey(key: String?): ConnectorStyle =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: CURVED
    }
}
