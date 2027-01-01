package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "castdeck_settings"
)

data class UserSettings(
    val seekStepSeconds: Int = 15,
    val slideshowIntervalSeconds: Int = 6
)

/**
 * Preferencias locales del usuario almacenadas en DataStore.
 */
class SettingsRepository(private val context: Context) {
    private val seekStepKey = intPreferencesKey("seek_step_seconds")
    private val slideshowIntervalKey = intPreferencesKey("slideshow_interval_seconds")

    val settings: Flow<UserSettings> = context.settingsDataStore.data.map { prefs ->
        UserSettings(
            seekStepSeconds = (prefs[seekStepKey] ?: 15).coerceIn(5, 60),
            slideshowIntervalSeconds = (prefs[slideshowIntervalKey] ?: 6).coerceIn(2, 60)
        )
    }

    suspend fun setSeekStepSeconds(seconds: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[seekStepKey] = seconds.coerceIn(5, 60)
        }
    }

    suspend fun setSlideshowIntervalSeconds(seconds: Int) {
        context.settingsDataStore.edit { prefs ->
            prefs[slideshowIntervalKey] = seconds.coerceIn(2, 60)
        }
    }
}
