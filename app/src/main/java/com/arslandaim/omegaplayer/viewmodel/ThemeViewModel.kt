/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arslandaim.omegaplayer.data.AppTheme
import com.arslandaim.omegaplayer.data.EqualizerPreferences
import com.arslandaim.omegaplayer.data.PlaybackPreferences
import com.arslandaim.omegaplayer.data.ThemePreferences
import com.arslandaim.omegaplayer.util.GitHubRelease
import com.arslandaim.omegaplayer.util.UpdateChecker
import com.arslandaim.omegaplayer.util.UpdateNotificationHelper
import com.arslandaim.omegaplayer.util.UpdateWorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ThemeViewModel @Inject constructor(
    private val themePreferences: ThemePreferences
) : ViewModel() {

    val theme: StateFlow<AppTheme> = themePreferences.theme.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppTheme.SYSTEM
    )

    val dynamicColor: StateFlow<Boolean> = themePreferences.dynamicColor.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val playbackPreferences: StateFlow<PlaybackPreferences> = themePreferences.playbackPreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PlaybackPreferences()
    )

    val equalizerPreferences: StateFlow<EqualizerPreferences> = themePreferences.equalizerPreferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EqualizerPreferences()
    )

    val autoUpdateEnabled: StateFlow<Boolean> = themePreferences.autoUpdateEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    private val _availableUpdate = MutableStateFlow<GitHubRelease?>(null)
    val availableUpdate: StateFlow<GitHubRelease?> = _availableUpdate.asStateFlow()

    private var hasCheckedUpdateThisSession = false

    fun setTheme(theme: AppTheme) {
        viewModelScope.launch { themePreferences.saveTheme(theme) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { themePreferences.saveDynamicColor(enabled) }
    }

    fun setAutoResume(enabled: Boolean) {
        viewModelScope.launch { themePreferences.saveAutoResume(enabled) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { themePreferences.saveAutoPlayNext(enabled) }
    }

    fun setAutoPip(enabled: Boolean) {
        viewModelScope.launch { themePreferences.saveAutoPip(enabled) }
    }

    fun setPreferSoftwareDecoder(preferSw: Boolean) {
        viewModelScope.launch { themePreferences.savePreferSoftwareDecoder(preferSw) }
    }

    fun setSeekStepSeconds(seconds: Int) {
        viewModelScope.launch { themePreferences.saveSeekStepSeconds(seconds) }
    }

    fun saveEqualizer(eq: EqualizerPreferences) {
        viewModelScope.launch { themePreferences.saveEqualizer(eq) }
    }

    fun setAutoUpdateEnabled(context: Context, enabled: Boolean) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            themePreferences.saveAutoUpdateEnabled(enabled)
            UpdateWorkScheduler.syncSchedule(appContext, enabled)
            if (enabled) {
                hasCheckedUpdateThisSession = true
                performUpdateCheck(appContext)
            } else {
                _availableUpdate.value = null
            }
        }
    }

    fun syncAndCheckUpdatesOnLaunch(context: Context, forceCheck: Boolean = false) {
        if (hasCheckedUpdateThisSession && !forceCheck) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            val enabled = themePreferences.autoUpdateEnabled.first()
            UpdateWorkScheduler.syncSchedule(appContext, enabled)
            if (!enabled) return@launch
            hasCheckedUpdateThisSession = true
            performUpdateCheck(appContext)
        }
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
    }

    private suspend fun performUpdateCheck(appContext: Context) {
        val release = UpdateChecker.checkForUpdate(appContext) ?: return
        val lastNotified = themePreferences.lastNotifiedUpdateTag.first()
        if (lastNotified != release.tagName) {
            UpdateNotificationHelper.showUpdateNotification(appContext, release)
            themePreferences.saveLastNotifiedUpdateTag(release.tagName)
        }
        _availableUpdate.value = release
    }
}
