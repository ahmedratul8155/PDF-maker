package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.PageSizeOption
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pdfly_prefs")

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val displayName: String = "Creator",
    val privacyBlurThumbnails: Boolean = false,
    val autoCaptureEnabled: Boolean = false,
    val defaultPageSize: PageSizeOption = PageSizeOption.A4,
    val defaultQuality: Int = 85
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val PRIVACY_BLUR = booleanPreferencesKey("privacy_blur")
        val AUTO_CAPTURE = booleanPreferencesKey("auto_capture")
        val DEFAULT_PAGE_SIZE = stringPreferencesKey("default_page_size")
        val DEFAULT_QUALITY = intPreferencesKey("default_quality")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            language = prefs[Keys.LANGUAGE]?.let { code ->
                AppLanguage.entries.firstOrNull { it.code == code }
            } ?: AppLanguage.ENGLISH,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Creator",
            privacyBlurThumbnails = prefs[Keys.PRIVACY_BLUR] ?: false,
            autoCaptureEnabled = prefs[Keys.AUTO_CAPTURE] ?: false,
            defaultPageSize = prefs[Keys.DEFAULT_PAGE_SIZE]?.let {
                runCatching { PageSizeOption.valueOf(it) }.getOrNull()
            } ?: PageSizeOption.A4,
            defaultQuality = prefs[Keys.DEFAULT_QUALITY] ?: 85
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDisplayName(name: String) {
        context.dataStore.edit { it[Keys.DISPLAY_NAME] = name.ifBlank { "Creator" } }
    }

    suspend fun setPrivacyBlur(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PRIVACY_BLUR] = enabled }
    }

    suspend fun setAutoCapture(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_CAPTURE] = enabled }
    }

    suspend fun setDefaultPageSize(size: PageSizeOption) {
        context.dataStore.edit { it[Keys.DEFAULT_PAGE_SIZE] = size.name }
    }

    suspend fun setDefaultQuality(quality: Int) {
        context.dataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.coerceIn(40, 100) }
    }
}
