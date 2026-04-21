package com.codex.iskraworlds.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.codex.iskraworlds.model.AppLanguage
import com.codex.iskraworlds.model.GameTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "iskra_settings")

class AppSettingsRepository(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val language = stringPreferencesKey("language")
        val soundEnabled = booleanPreferencesKey("sound_enabled")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { preferences ->
        AppSettings(
            theme = GameTheme.fromKey(preferences[Keys.theme]),
            language = AppLanguage.fromKey(preferences[Keys.language]),
            soundEnabled = preferences[Keys.soundEnabled] ?: true,
        )
    }

    suspend fun updateTheme(theme: GameTheme) {
        context.settingsDataStore.edit { it[Keys.theme] = theme.key }
    }

    suspend fun updateLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { it[Keys.language] = language.key }
    }

    suspend fun updateSoundEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.soundEnabled] = enabled }
    }
}
