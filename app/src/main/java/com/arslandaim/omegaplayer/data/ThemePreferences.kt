/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppTheme {
    SYSTEM, LIGHT, DARK
}

data class PlaybackPreferences(
    val autoResume: Boolean = true,
    val autoPlayNext: Boolean = true,
    val autoPipEnabled: Boolean = true,
    val preferSoftwareDecoder: Boolean = false,
    val seekStepSeconds: Int = 10
)

data class EqualizerPreferences(
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val bandLevels: List<Int> = listOf(0, 0, 0, 0, 0), // millibels (-1500..1500)
    val bassBoostStrength: Int = 0 // 0..1000
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class ThemePreferences(private val context: Context) {

    private val THEME_KEY = stringPreferencesKey("app_theme")
    private val DYNAMIC_COLOR_KEY = booleanPreferencesKey("dynamic_color")
    private val HISTORY_PAUSED_KEY = booleanPreferencesKey("history_paused")
    private val AUTO_RESUME_KEY = booleanPreferencesKey("auto_resume")
    private val AUTO_PLAY_NEXT_KEY = booleanPreferencesKey("auto_play_next")
    private val AUTO_PIP_KEY = booleanPreferencesKey("auto_pip")
    private val PREFER_SW_DECODER_KEY = booleanPreferencesKey("prefer_sw_decoder")
    private val SEEK_STEP_SECONDS_KEY = intPreferencesKey("seek_step_seconds")
    private val EQ_ENABLED_KEY = booleanPreferencesKey("eq_enabled")
    private val EQ_PRESET_KEY = stringPreferencesKey("eq_preset")
    private val EQ_BANDS_KEY = stringPreferencesKey("eq_bands")
    private val EQ_BASS_KEY = intPreferencesKey("eq_bass_strength")
    private val AUTO_UPDATE_ENABLED_KEY = booleanPreferencesKey("auto_update_enabled")
    private val LAST_NOTIFIED_UPDATE_TAG_KEY = stringPreferencesKey("last_notified_update_tag")

    val theme: Flow<AppTheme> = context.dataStore.data.map { preferences ->
        val themeName = preferences[THEME_KEY] ?: AppTheme.SYSTEM.name
        try {
            AppTheme.valueOf(themeName)
        } catch (_: Exception) {
            AppTheme.SYSTEM
        }
    }

    val dynamicColor: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[DYNAMIC_COLOR_KEY] ?: false
    }

    val isHistoryPaused: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[HISTORY_PAUSED_KEY] ?: false
    }

    val autoUpdateEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[AUTO_UPDATE_ENABLED_KEY] ?: false
    }

    val lastNotifiedUpdateTag: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[LAST_NOTIFIED_UPDATE_TAG_KEY] ?: ""
    }

    val playbackPreferences: Flow<PlaybackPreferences> = context.dataStore.data.map { prefs ->
        PlaybackPreferences(
            autoResume = prefs[AUTO_RESUME_KEY] ?: true,
            autoPlayNext = prefs[AUTO_PLAY_NEXT_KEY] ?: true,
            autoPipEnabled = prefs[AUTO_PIP_KEY] ?: true,
            preferSoftwareDecoder = prefs[PREFER_SW_DECODER_KEY] ?: false,
            seekStepSeconds = (prefs[SEEK_STEP_SECONDS_KEY] ?: 10).coerceIn(5, 30)
        )
    }

    val equalizerPreferences: Flow<EqualizerPreferences> = context.dataStore.data.map { prefs ->
        val bandsStr = prefs[EQ_BANDS_KEY]
        val bands = bandsStr?.split(",")?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(0, 0, 0, 0, 0)
        EqualizerPreferences(
            enabled = prefs[EQ_ENABLED_KEY] ?: false,
            presetName = prefs[EQ_PRESET_KEY] ?: "Flat",
            bandLevels = bands,
            bassBoostStrength = (prefs[EQ_BASS_KEY] ?: 0).coerceIn(0, 1000)
        )
    }

    suspend fun saveTheme(theme: AppTheme) {
        context.dataStore.edit { it[THEME_KEY] = theme.name }
    }

    suspend fun saveDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[DYNAMIC_COLOR_KEY] = enabled }
    }

    suspend fun saveHistoryPaused(paused: Boolean) {
        context.dataStore.edit { it[HISTORY_PAUSED_KEY] = paused }
    }

    suspend fun saveAutoResume(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_RESUME_KEY] = enabled }
    }

    suspend fun saveAutoPlayNext(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_PLAY_NEXT_KEY] = enabled }
    }

    suspend fun saveAutoPip(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_PIP_KEY] = enabled }
    }

    suspend fun savePreferSoftwareDecoder(preferSw: Boolean) {
        context.dataStore.edit { it[PREFER_SW_DECODER_KEY] = preferSw }
    }

    suspend fun saveSeekStepSeconds(seconds: Int) {
        context.dataStore.edit { it[SEEK_STEP_SECONDS_KEY] = seconds.coerceIn(5, 30) }
    }

    suspend fun saveEqualizer(eq: EqualizerPreferences) {
        context.dataStore.edit { prefs ->
            prefs[EQ_ENABLED_KEY] = eq.enabled
            prefs[EQ_PRESET_KEY] = eq.presetName
            prefs[EQ_BANDS_KEY] = eq.bandLevels.joinToString(",")
            prefs[EQ_BASS_KEY] = eq.bassBoostStrength.coerceIn(0, 1000)
        }
    }

    suspend fun saveAutoUpdateEnabled(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_UPDATE_ENABLED_KEY] = enabled }
    }

    suspend fun saveLastNotifiedUpdateTag(tag: String) {
        context.dataStore.edit { it[LAST_NOTIFIED_UPDATE_TAG_KEY] = tag }
    }
}
