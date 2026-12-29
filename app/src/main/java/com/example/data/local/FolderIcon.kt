package com.example.data.local

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector

enum class FolderIcon(val storageKey: String, val icon: ImageVector) {
    FOLDER("folder", Icons.Outlined.Folder),
    WORK("work", Icons.Outlined.WorkOutline),
    SCHOOL("school", Icons.Outlined.School),
    LIGHTBULB("lightbulb", Icons.Outlined.Lightbulb),
    BOOK("book", Icons.Outlined.Book),
    STAR("star", Icons.Outlined.StarOutline),
    FAVORITE("favorite", Icons.Outlined.FavoriteBorder),
    ROCKET("rocket", Icons.Outlined.RocketLaunch);

    companion object {
        fun fromKey(key: String?): FolderIcon =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: FOLDER
    }
}
