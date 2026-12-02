package com.vybe.player.playback

import android.media.MediaPlayer
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.util.Log
import com.vybe.player.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Real audio effects attached to audio session 0 (the global output mix).
 *
 * Important and deliberately stated: Android's `Equalizer`/`BassBoost` APIs attach to an
 * audio *session*, and Media3's ExoPlayer does not publish its session id. The supported
 * approach is session 0 (output mix), which affects all audio on the device output — it
 * does work, but it is device-wide while playing.
 *
 * Every capability is probed; anything unsupported is reported as unsupported instead of
 * showing a slider that silently does nothing.
 */
@Singleton
class EqualizerController @Inject constructor(
    private val settingsRepository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    data class EffectsAvailability(
        val equalizer: Boolean = false,
        val bassBoost: Boolean = false,
        val virtualizer: Boolean = false,
        val reverb: Boolean = false,
        val loudness: Boolean = false,
        val bands: List<Band> = emptyList(),
        val presets: List<Preset> = emptyList(),
        val minLevelMb: Int = -1500,
        val maxLevelMb: Int = 1500,
    )

    data class Band(val index: Short, val centerFreqHz: Int, val levelMb: Int)
    data class Preset(val index: Int, val name: String)

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var reverb: PresetReverb? = null
    private var loudness: LoudnessEnhancer? = null

    var availability: EffectsAvailability = EffectsAvailability()
        private set

    fun initialize() {
        if (equalizer != null) return
        runCatching {
            equalizer = Equalizer(0, SESSION_ID).apply { enabled = true }
            val eq = equalizer!!
            val bands = (0 until eq.numberOfBands).map { i ->
                Band(i, eq.getCenterFreq(i) / 1000, eq.getBandLevel(i))
            }
            val presets = (0 until eq.numberOfPresets).map { i ->
                Preset(i.toInt(), eq.getPresetName(i.toShort()))
            }
            val range = eq.bandLevelRange
            availability = availability.copy(
                equalizer = true,
                bands = bands,
                presets = presets,
                minLevelMb = range[0].toInt(),
                maxLevelMb = range[1].toInt(),
            )
        }.onFailure { Log.w(TAG, "Equalizer unavailable", it) }

        if (availability.equalizer) {
            runCatching {
                bassBoost = BassBoost(0, SESSION_ID).apply { enabled = true }
                availability = availability.copy(bassBoost = true)
            }.onFailure { Log.w(TAG, "BassBoost unavailable", it) }

            runCatching {
                virtualizer = Virtualizer(0, SESSION_ID).apply { enabled = true }
                availability = availability.copy(virtualizer = true)
            }.onFailure { Log.w(TAG, "Virtualizer unavailable", it) }

            runCatching {
                reverb = PresetReverb(0, SESSION_ID).apply { enabled = true }
                availability = availability.copy(reverb = true)
            }.onFailure { Log.w(TAG, "Reverb unavailable", it) }

            runCatching {
                loudness = LoudnessEnhancer(SESSION_ID).apply { enabled = true }
                availability = availability.copy(loudness = true)
            }.onFailure { Log.w(TAG, "LoudnessEnhancer unavailable", it) }
        }
    }

    fun applyPreset(presetIndex: Int) {
        val eq = equalizer ?: return
        if (presetIndex < 0) {
            eq.usePreset(PRESET_NORMAL)
        } else {
            runCatching { eq.usePreset(presetIndex.toShort()) }
        }
        scope.launch { settingsRepository.setEqualizerPreset(presetIndex) }
    }

    fun setBandLevel(index: Short, levelMb: Int) {
        val eq = equalizer ?: return
        val clamped = levelMb.coerceIn(availability.minLevelMb, availability.maxLevelMb)
        runCatching { eq.setBandLevel(index, clamped.toShort()) }
        // Any manual edit moves off the named preset — reflect that honestly.
        scope.launch { settingsRepository.setEqualizerPreset(-1) }
    }

    fun setBassBoost(strength: Int) {
        val bb = bassBoost ?: return
        runCatching { bb.setStrength(strength.toShort().coerceIn(0, 1000)) }
        scope.launch { settingsRepository.setBassBoost(strength) }
    }

    fun setVirtualizer(strength: Int) {
        runCatching { virtualizer?.setStrength(strength.toShort().coerceIn(0, 1000)) }
    }

    fun setLoudness(gainMb: Int) {
        runCatching { loudness?.setTargetGain(gainMb.coerceIn(0, 1000)) }
        scope.launch { settingsRepository.setAudioAmplitude(gainMb) }
    }

    fun setReverb(preset: Int) {
        runCatching { reverb?.preset = preset.toShort() }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { reverb?.release() }
        runCatching { loudness?.release() }
        equalizer = null; bassBoost = null; virtualizer = null; reverb = null; loudness = null
    }

    private companion object {
        const val TAG = "EqualizerController"
        const val SESSION_ID = 0
        const val PRESET_NORMAL: Short = 0
    }
}
