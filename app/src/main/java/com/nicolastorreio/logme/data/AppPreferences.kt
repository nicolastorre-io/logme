package com.nicolastorreio.logme.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Light or dark page; [SYSTEM] follows the phone's setting. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * The few settings kept outside the encrypted database, readable while locked. Ids and display
 * settings only: nothing here may reveal a name or a value.
 */
class AppPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("logme", Context.MODE_PRIVATE)

    private val _selectedNotebookId = MutableStateFlow(preferences.getLong(KEY_NOTEBOOK, NONE).takeIf { it != NONE })

    /** The notebook shown in the Log and Dashboard tabs; null until one is chosen. */
    val selectedNotebookId: StateFlow<Long?> = _selectedNotebookId.asStateFlow()

    fun selectNotebook(id: Long) {
        preferences.edit().putLong(KEY_NOTEBOOK, id).apply()
        _selectedNotebookId.value = id
    }

    private val _themeMode = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == preferences.getString(KEY_THEME, null) } ?: ThemeMode.SYSTEM,
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        preferences.edit().putString(KEY_THEME, mode.name).apply()
        _themeMode.value = mode
    }

    /** Forgets what refers to the database (at reset). The display settings are kept. */
    fun clear() {
        preferences.edit().remove(KEY_NOTEBOOK).apply()
        _selectedNotebookId.value = null
    }

    private companion object {
        const val KEY_NOTEBOOK = "selected_notebook_id"
        const val KEY_THEME = "theme_mode"
        const val NONE = -1L
    }
}
