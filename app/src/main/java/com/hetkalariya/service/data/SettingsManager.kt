package com.hetkalariya.service.data

import android.content.Context
import com.hetkalariya.service.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SettingsManager(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(loadThemeMode())
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _defaultQuality = MutableStateFlow(prefs.getInt(KEY_QUALITY, 80))
    val defaultQuality: StateFlow<Int> = _defaultQuality.asStateFlow()

    private val _autoSaveToDownloads = MutableStateFlow(prefs.getBoolean(KEY_AUTO_DOWNLOADS, false))
    val autoSaveToDownloads: StateFlow<Boolean> = _autoSaveToDownloads.asStateFlow()

    private fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name)
        return ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setDefaultQuality(quality: Int) {
        val clamped = quality.coerceIn(20, 100)
        prefs.edit().putInt(KEY_QUALITY, clamped).apply()
        _defaultQuality.value = clamped
    }

    fun setAutoSaveToDownloads(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_DOWNLOADS, enabled).apply()
        _autoSaveToDownloads.value = enabled
    }

    companion object {
        private const val PREFS_NAME = "hetkalariya_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_QUALITY = "default_quality"
        private const val KEY_AUTO_DOWNLOADS = "auto_save_downloads"
    }
}
