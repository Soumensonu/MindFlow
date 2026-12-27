package com.example.domain.layout

enum class MapLayoutType(
    val storageKey: String,
    val label: String,
    val subtitle: String,
) {
    TREE_RIGHT(
        storageKey = "TREE_RIGHT",
        label = "Tree Right",
        subtitle = "Branches flow right from Root",
    ),
    TREE_LEFT(
        storageKey = "TREE_LEFT",
        label = "Tree Left",
        subtitle = "Branches flow left from Root",
    ),
    RADIAL(
        storageKey = "RADIAL",
        label = "Radial",
        subtitle = "Balanced left & right around Root",
    ),
    ORG_CHART(
        storageKey = "ORG_CHART",
        label = "Org Chart",
        subtitle = "Top-down centered hierarchy",
    ),
    TIMELINE(
        storageKey = "TIMELINE",
        label = "Timeline",
        subtitle = "Horizontal spine with vertical branches",
    );

    companion object {
        fun fromKey(key: String?): MapLayoutType =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: TREE_RIGHT
    }
}
