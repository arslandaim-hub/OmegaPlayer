/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arslandaim.omegaplayer.data.LockedVideo
import com.arslandaim.omegaplayer.data.LockerDao
import com.arslandaim.omegaplayer.data.LockerSettings
import com.arslandaim.omegaplayer.ui.feature.locker.StagedVaultEntry
import com.arslandaim.omegaplayer.ui.feature.locker.unlockVideo
import com.arslandaim.omegaplayer.util.SecurityUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

sealed class PinState {
    data object Loading : PinState()
    data object NotSet : PinState()
    data object Required : PinState()
    data object Unlocked : PinState()
}

@HiltViewModel
class LockerViewModel @Inject constructor(
    application: Application,
    private val dao: LockerDao
) : AndroidViewModel(application) {

    private val _pinState = MutableStateFlow<PinState>(PinState.Loading)
    val pinState: StateFlow<PinState> = _pinState.asStateFlow()

    val lockedVideos: StateFlow<List<LockedVideo>> = dao.getAllLockedVideosFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _expandedFolder = MutableStateFlow<String?>(null)
    val expandedFolder: StateFlow<String?> = _expandedFolder.asStateFlow()

    val settings: StateFlow<LockerSettings?> = dao.getSettingsFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        checkLockerStatus()
        reconcileOrphanedVaultFiles()
    }

    fun checkLockerStatus() {
        viewModelScope.launch {
            val currentSettings = dao.getSettings()
            if (currentSettings == null) {
                _pinState.value = PinState.NotSet
            } else if (_pinState.value !is PinState.Unlocked) {
                _pinState.value = PinState.Required
            }
        }
    }

    suspend fun verifyPin(pinInput: String): Boolean {
        val current = dao.getSettings() ?: return false
        val isMatch = SecurityUtils.verifySecret(pinInput, current.pin)
        if (isMatch) {
            if (SecurityUtils.needsRehash(current.pin)) {
                dao.saveSettings(current.copy(pin = SecurityUtils.hashSecret(pinInput)))
            }
            _pinState.value = PinState.Unlocked
        }
        return isMatch
    }

    suspend fun verifySecurityAnswer(answerInput: String): Boolean {
        val current = dao.getSettings() ?: return false
        val normalized = SecurityUtils.normalizeSecurityAnswer(answerInput)
        val isMatch = SecurityUtils.verifySecret(normalized, current.securityAnswer)
        if (isMatch && SecurityUtils.needsRehash(current.securityAnswer)) {
            dao.saveSettings(current.copy(securityAnswer = SecurityUtils.hashSecret(normalized)))
        }
        return isMatch
    }

    fun unlockWithBiometric() {
        _pinState.value = PinState.Unlocked
    }

    fun lock() {
        if (_pinState.value is PinState.Unlocked) {
            _pinState.value = PinState.Required
            _expandedFolder.value = null
        }
    }

    fun setExpandedFolder(folderName: String?) {
        _expandedFolder.value = folderName
    }

    suspend fun getSettings(): LockerSettings? = dao.getSettings()

    fun setupLocker(pin: String, question: String, answer: String) {
        viewModelScope.launch {
            val normalizedAnswer = SecurityUtils.normalizeSecurityAnswer(answer)
            val newSettings = LockerSettings(
                id = 1,
                pin = SecurityUtils.hashSecret(pin),
                securityQuestion = question.trim(),
                securityAnswer = SecurityUtils.hashSecret(normalizedAnswer),
                isBiometricEnabled = false
            )
            dao.saveSettings(newSettings)
            _pinState.value = PinState.Unlocked
        }
    }

    suspend fun updatePin(newPin: String): Boolean {
        val current = dao.getSettings() ?: return false
        dao.saveSettings(current.copy(pin = SecurityUtils.hashSecret(newPin)))
        return true
    }

    suspend fun updateBiometricEnabled(enabled: Boolean): Boolean {
        val current = dao.getSettings() ?: return false
        dao.saveSettings(current.copy(isBiometricEnabled = enabled))
        return true
    }

    suspend fun recordLockedEntries(entries: List<StagedVaultEntry>) {
        entries.forEach { entry ->
            dao.insertLockedVideo(
                LockedVideo(
                    originalPath = entry.originalPath,
                    lockerPath = entry.lockerPath,
                    name = entry.name,
                    duration = entry.duration,
                    originFolderName = entry.originFolderName,
                    isAudio = entry.isAudio,
                    mimeType = entry.mimeType
                )
            )
        }
    }

    suspend fun unlockItem(context: Context, item: LockedVideo): Boolean {
        return unlockVideo(context, item, dao)
    }

    suspend fun unlockFolderItems(context: Context, items: List<LockedVideo>): Int {
        var count = 0
        for (item in items) {
            if (unlockVideo(context, item, dao)) count++
        }
        return count
    }

    private fun reconcileOrphanedVaultFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val lockerDir = File(getApplication<Application>().filesDir, "locker")
            if (!lockerDir.exists()) return@launch
            val existingPaths = dao.getAllLockedVideos().map { it.lockerPath }.toSet()
            lockerDir.listFiles()?.forEach { file ->
                if (file.isFile && file.length() > 0L && file.absolutePath !in existingPaths) {
                    val ext = file.extension.lowercase()
                    val isAudio = ext in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus")
                    dao.insertLockedVideo(
                        LockedVideo(
                            originalPath = "",
                            lockerPath = file.absolutePath,
                            name = file.name,
                            duration = 0L,
                            originFolderName = "Recovered",
                            isAudio = isAudio,
                            mimeType = null
                        )
                    )
                }
            }
        }
    }
}
