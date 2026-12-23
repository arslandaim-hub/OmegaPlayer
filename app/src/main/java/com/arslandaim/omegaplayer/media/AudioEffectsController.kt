/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.media

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.arslandaim.omegaplayer.data.EqualizerPreferences
import com.arslandaim.omegaplayer.data.ThemePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class EqualizerPreset(
    val name: String,
    val bandLevels: List<Int>, // 5 bands in millibels (-1500..1500)
    val bassBoost: Int = 0     // 0..1000
)

@OptIn(UnstableApi::class)
@Singleton
class AudioEffectsController @Inject constructor(
    private val themePreferences: ThemePreferences
) {
    companion object {
        private const val TAG = "AudioEffectsController"
        val PRESETS = listOf(
            EqualizerPreset("Flat", listOf(0, 0, 0, 0, 0), 0),
            EqualizerPreset("Bass Boost", listOf(900, 600, 100, 0, 0), 650),
            EqualizerPreset("Treble Boost", listOf(0, 0, 200, 700, 950), 0),
            EqualizerPreset("Cinema", listOf(600, 250, 400, 350, 500), 400),
            EqualizerPreset("Rock", listOf(650, 300, -150, 450, 750), 300),
            EqualizerPreset("Pop", listOf(-150, 300, 600, 400, -100), 150),
            EqualizerPreset("Vocal", listOf(-400, 100, 750, 550, 100), 0)
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private val _eqState = MutableStateFlow(EqualizerPreferences())
    val eqState: StateFlow<EqualizerPreferences> = _eqState.asStateFlow()

    private val _bandLabels = MutableStateFlow(listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"))
    val bandLabels: StateFlow<List<String>> = _bandLabels.asStateFlow()

    private val _bandRange = MutableStateFlow(-1500 to 1500)
    val bandRange: StateFlow<Pair<Int, Int>> = _bandRange.asStateFlow()

    // 0..100 representing 100%..200% software volume boost
    private val _volumeBoostPercent = MutableStateFlow(0)
    val volumeBoostPercent: StateFlow<Int> = _volumeBoostPercent.asStateFlow()

    init {
        scope.launch {
            _eqState.value = themePreferences.equalizerPreferences.first()
        }
    }

    @Synchronized
    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        if (audioSessionId == attachedSessionId && equalizer != null) {
            applyCurrentSettings()
            return
        }

        releaseEffects()
        attachedSessionId = audioSessionId

        try {
            equalizer = Equalizer(0, audioSessionId).apply {
                val range = bandLevelRange
                if (range.size >= 2) {
                    _bandRange.value = range[0].toInt() to range[1].toInt()
                }
                val numBands = numberOfBands.toInt()
                if (numBands > 0) {
                    val labels = (0 until minOf(numBands, 5)).map { bandIdx ->
                        val hz = getCenterFreq(bandIdx.toShort()) / 1000
                        if (hz >= 1000) "${String.format(Locale.getDefault(), "%.1f", hz / 1000f)}kHz" else "${hz}Hz"
                    }
                    if (labels.size == 5) _bandLabels.value = labels
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Equalizer unsupported on this device/session", e)
            equalizer = null
        }

        try {
            bassBoost = BassBoost(0, audioSessionId)
        } catch (e: Exception) {
            Log.w(TAG, "BassBoost unsupported on this device/session", e)
            bassBoost = null
        }

        try {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId)
        } catch (e: Exception) {
            Log.w(TAG, "LoudnessEnhancer unsupported on this device/session", e)
            loudnessEnhancer = null
        }

        applyCurrentSettings()
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        updateEq(_eqState.value.copy(enabled = enabled))
    }

    fun applyPreset(preset: EqualizerPreset) {
        updateEq(
            _eqState.value.copy(
                enabled = true,
                presetName = preset.name,
                bandLevels = preset.bandLevels,
                bassBoostStrength = preset.bassBoost
            )
        )
    }

    fun setBandLevel(bandIndex: Int, levelMillibels: Int) {
        val current = _eqState.value
        if (bandIndex !in current.bandLevels.indices) return
        val (minLevel, maxLevel) = _bandRange.value
        val updated = current.bandLevels.toMutableList().apply {
            this[bandIndex] = levelMillibels.coerceIn(minLevel, maxLevel)
        }
        updateEq(current.copy(enabled = true, presetName = "Custom", bandLevels = updated))
    }

    fun setBassBoost(strength: Int) {
        val current = _eqState.value
        updateEq(
            current.copy(
                enabled = true,
                presetName = "Custom",
                bassBoostStrength = strength.coerceIn(0, 1000)
            )
        )
    }

    fun setVolumeBoostPercent(boostPercent: Int) {
        val clamped = boostPercent.coerceIn(0, 100)
        _volumeBoostPercent.value = clamped
        applyVolumeBoost(clamped)
    }

    private fun updateEq(newState: EqualizerPreferences) {
        _eqState.value = newState
        applyCurrentSettings()
        scope.launch {
            themePreferences.saveEqualizer(newState)
        }
    }

    @Synchronized
    private fun applyCurrentSettings() {
        val eqPrefs = _eqState.value
        try {
            equalizer?.let { eq ->
                eq.enabled = eqPrefs.enabled
                if (eqPrefs.enabled) {
                    val bands = eq.numberOfBands.toInt()
                    val (minLevel, maxLevel) = _bandRange.value
                    for (i in 0 until minOf(bands, eqPrefs.bandLevels.size)) {
                        val level = eqPrefs.bandLevels[i].coerceIn(minLevel, maxLevel).toShort()
                        eq.setBandLevel(i.toShort(), level)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed applying Equalizer settings", e)
        }

        try {
            bassBoost?.let { bb ->
                bb.enabled = eqPrefs.enabled && eqPrefs.bassBoostStrength > 0
                if (bb.enabled && bb.strengthSupported) {
                    bb.setStrength(eqPrefs.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed applying BassBoost settings", e)
        }

        applyVolumeBoost(_volumeBoostPercent.value)
    }

    @Synchronized
    private fun applyVolumeBoost(boostPercent: Int) {
        try {
            loudnessEnhancer?.let { le ->
                if (boostPercent > 0) {
                    // Up to +1200 mB (+12 dB) clean software gain at 200%
                    val targetGainMb = (boostPercent * 12).coerceIn(0, 1200)
                    le.setTargetGain(targetGainMb)
                    le.enabled = true
                } else {
                    le.setTargetGain(0)
                    le.enabled = false
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed applying LoudnessEnhancer", e)
        }
    }

    @Synchronized
    fun releaseEffects() {
        try { equalizer?.release() } catch (_: Exception) {}
        try { bassBoost?.release() } catch (_: Exception) {}
        try { loudnessEnhancer?.release() } catch (_: Exception) {}
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }
}
