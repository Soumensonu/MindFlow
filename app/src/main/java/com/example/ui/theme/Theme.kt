package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage

@Immutable
data class MindFlowExtras(
    val canvasBackground: Color,
    val dotGridColor: Color,
    val subtleBorder: Color,
    val previewSurface: Color,
    val toolbarSurface: Color,
    val selectionHalo: Color,
    val isDark: Boolean,
)

private val DarkExtras = MindFlowExtras(
    canvasBackground = ObsidianCanvas,
    dotGridColor = ObsidianDotGrid,
    subtleBorder = ObsidianBorder,
    previewSurface = Color(0xFF11151F),
    toolbarSurface = Color(0xFF1A1F2E),
    selectionHalo = Color(0xFF9FB4FF),
    isDark = true,
)

private val LightExtras = MindFlowExtras(
    canvasBackground = PaperCanvas,
    dotGridColor = PaperDotGrid,
    subtleBorder = PaperBorder,
    previewSurface = Color(0xFFF0F3FA),
    toolbarSurface = Color(0xFFFFFFFF),
    selectionHalo = Color(0xFF3B5BDB),
    isDark = false,
)

val LocalMindFlowExtras = staticCompositionLocalOf { DarkExtras }

private val MindFlowDarkColorScheme = darkColorScheme(
    primary = ObsidianPrimary,
    onPrimary = ObsidianOnPrimary,
    primaryContainer = ObsidianPrimaryContainer,
    onPrimaryContainer = ObsidianOnPrimaryContainer,
    secondary = ObsidianSecondary,
    onSecondary = ObsidianOnSecondary,
    secondaryContainer = ObsidianSecondaryContainer,
    onSecondaryContainer = ObsidianOnSecondaryContainer,
    background = ObsidianCanvas,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2E364B),
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF23293A),
    error = ObsidianError,
    onError = Color(0xFF3B090C),
    errorContainer = ObsidianErrorContainer,
    onErrorContainer = Color(0xFFFECACA),
)

private val MindFlowLightColorScheme = lightColorScheme(
    primary = PaperPrimary,
    onPrimary = PaperOnPrimary,
    primaryContainer = PaperPrimaryContainer,
    onPrimaryContainer = PaperOnPrimaryContainer,
    secondary = PaperSecondary,
    onSecondary = PaperOnSecondary,
    secondaryContainer = PaperSecondaryContainer,
    onSecondaryContainer = PaperOnSecondaryContainer,
    background = PaperCanvas,
    onBackground = PaperTextPrimary,
    surface = PaperSurface,
    onSurface = PaperTextPrimary,
    surfaceVariant = PaperSurfaceElevated,
    onSurfaceVariant = PaperTextMuted,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperCanvas,
    surfaceContainer = PaperSurfaceElevated,
    surfaceContainerHigh = PaperSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD6DCEB),
    outline = PaperBorder,
    outlineVariant = Color(0xFFE6EAF4),
    error = PaperError,
    onError = Color.White,
    errorContainer = PaperErrorContainer,
    onErrorContainer = Color(0xFF7F1D1D),
)

private val MindFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

object MindFlowTheme {
    val extras: MindFlowExtras
        @Composable get() = LocalMindFlowExtras.current
}

@Composable
fun MindFlowTheme(
    darkTheme: Boolean = true,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) MindFlowDarkColorScheme else MindFlowLightColorScheme
    val extras = if (darkTheme) DarkExtras else LightExtras
    val typography = mindFlowTypographyFor(language)

    CompositionLocalProvider(LocalMindFlowExtras provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = MindFlowShapes,
            content = content,
        )
    }
}
