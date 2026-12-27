package com.example.data.preferences

import android.content.Context
import android.content.res.Configuration
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.mindFlowDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mindflow_preferences"
)

enum class ThemeMode(val storageKey: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    DARK("DARK", "Dark Obsidian"),
    LIGHT("LIGHT", "Light");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: DARK
    }
}

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    BENGALI("bn", "বাংলা"),
    HINDI("hi", "हिन्दी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
    }
}

data class MindFlowSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val defaultLayout: MapLayoutType = MapLayoutType.TREE_RIGHT,
    val showDotGrid: Boolean = true,
    val defaultNodeShape: NodeShape = NodeShape.ROUNDED,
    val language: AppLanguage = AppLanguage.ENGLISH,
)

/**
 * Lightweight synchronous locale helper used inside `Activity.attachBaseContext`
 * so Android resolves `values`, `values-bn`, and `values-hi` before Compose inflates.
 */
object LocaleStorage {
    private const val PREFS_NAME = "mindflow_locale_prefs"
    private const val KEY_LANG = "language_code"

    fun getLanguageCode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromCode(prefs.getString(KEY_LANG, AppLanguage.ENGLISH.code)).code
    }

    fun setLanguageCode(context: Context, code: String) {
        val normalized = AppLanguage.fromCode(code).code
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, normalized)
            .apply()
    }

    fun wrapContext(base: Context): Context {
        val langCode = getLanguageCode(base)
        val locale = Locale(langCode)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }
}

class ThemePreferences(private val context: Context) {

    val settingsFlow: Flow<MindFlowSettings> = context.mindFlowDataStore.data.map { prefs ->
        val legacyDark = prefs[KEY_DARK_MODE]
        val themeMode = prefs[KEY_THEME_MODE]?.let { ThemeMode.fromKey(it) }
            ?: when (legacyDark) {
                false -> ThemeMode.LIGHT
                else -> ThemeMode.DARK
            }
        val langCode = prefs[KEY_LANGUAGE] ?: LocaleStorage.getLanguageCode(context)
        MindFlowSettings(
            themeMode = themeMode,
            defaultLayout = MapLayoutType.fromKey(prefs[KEY_DEFAULT_LAYOUT]),
            showDotGrid = prefs[KEY_SHOW_DOT_GRID] ?: true,
            defaultNodeShape = NodeShape.fromKey(prefs[KEY_DEFAULT_SHAPE]),
            language = AppLanguage.fromCode(langCode),
        )
    }

    val darkModeEnabled: Flow<Boolean> = settingsFlow.map { settings ->
        settings.themeMode != ThemeMode.LIGHT
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.mindFlowDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.storageKey
            prefs[KEY_DARK_MODE] = mode != ThemeMode.LIGHT
        }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    suspend fun setDefaultLayout(layout: MapLayoutType) {
        context.mindFlowDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_LAYOUT] = layout.storageKey
        }
    }

    suspend fun setShowDotGrid(enabled: Boolean) {
        context.mindFlowDataStore.edit { prefs ->
            prefs[KEY_SHOW_DOT_GRID] = enabled
        }
    }

    suspend fun setDefaultNodeShape(shape: NodeShape) {
        context.mindFlowDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_SHAPE] = shape.storageKey
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        LocaleStorage.setLanguageCode(context, language.code)
        context.mindFlowDataStore.edit { prefs ->
            prefs[KEY_LANGUAGE] = language.code
        }
    }

    suspend fun hasSeededWelcomeMap(): Boolean {
        return context.mindFlowDataStore.data.first()[KEY_WELCOME_SEEDED] ?: false
    }

    suspend fun markWelcomeMapSeeded() {
        context.mindFlowDataStore.edit { prefs ->
            prefs[KEY_WELCOME_SEEDED] = true
        }
    }

    companion object {
        private val KEY_DARK_MODE = booleanPreferencesKey("dark_mode_enabled")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DEFAULT_LAYOUT = stringPreferencesKey("default_layout_type")
        private val KEY_SHOW_DOT_GRID = booleanPreferencesKey("show_dot_grid")
        private val KEY_DEFAULT_SHAPE = stringPreferencesKey("default_node_shape")
        private val KEY_LANGUAGE = stringPreferencesKey("app_language_code")
        private val KEY_WELCOME_SEEDED = booleanPreferencesKey("welcome_map_seeded")
    }
}
