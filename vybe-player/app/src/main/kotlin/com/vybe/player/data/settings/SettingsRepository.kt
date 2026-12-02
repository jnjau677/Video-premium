package com.vybe.player.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vybe.player.core.design.AccentChoice
import com.vybe.player.core.design.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore("vybe_settings")

enum class GridSize(val columns: Int, val label: String) {
    Compact(3, "Compact"),
    Comfortable(2, "Comfortable"),
    Large(1, "Large"),
}

enum class LibraryLayout { Grid, List }

enum class AspectMode { Fit, Fill, Stretch, Crop, Ratio16x9, Ratio4x3 }

enum class OrientationBehavior { Auto, ForceLandscape, ForcePortrait }

enum class GestureZone { Left, Right, Full }

/**
 * Every setting here is read by a real consumer — see `SETTINGS_MAP.md`.
 * Values are validated on write so a corrupt DataStore file cannot put the player
 * into an impossible state (e.g. 0.1x speed).
 */
data class VybeSettings(
    // Playback
    val defaultSpeed: Float = 1f,
    val seekIntervalSec: Int = 10,
    val autoPlayNext: Boolean = true,
    val resumePlayback: Boolean = true,
    val lockOnStart: Boolean = false,
    val defaultAspect: AspectMode = AspectMode.Fit,
    val orientation: OrientationBehavior = OrientationBehavior.Auto,
    val repeatMode: Int = 0, // 0 off, 1 one, 2 all
    val shuffle: Boolean = false,
    val backgroundPlayback: Boolean = true,
    // Gestures
    val gesturesEnabled: Boolean = true,
    val brightnessGesture: Boolean = true,
    val volumeGesture: Boolean = true,
    val seekGesture: Boolean = true,
    val doubleTapGesture: Boolean = true,
    val longPressSpeed: Boolean = true,
    val longPressSpeedMultiplier: Float = 2f,
    val pinchZoom: Boolean = true,
    val gestureSensitivity: Float = 1f,
    // Subtitles
    val subtitleLanguage: String = "auto",
    val subtitleFontScale: Float = 1f,
    val subtitleColor: Int = 0xFFFFFFFF.toInt(),
    val subtitleOutline: Boolean = true,
    val subtitleBackground: Float = 0.35f,
    val subtitlePosition: Float = 0.92f,
    val subtitleDelayMs: Long = 0,
    // Audio
    val audioDelayMs: Long = 0,
    val equalizerPreset: Int = -1,
    val bassBoost: Int = 0,
    val audioAmplitude: Int = 0,
    // Appearance
    val themeMode: ThemeMode = ThemeMode.Amoled,
    val accent: AccentChoice = AccentChoice.VybeViolet,
    val layout: LibraryLayout = LibraryLayout.Grid,
    val gridSize: GridSize = GridSize.Comfortable,
    val animationsEnabled: Boolean = true,
    // Library
    val sortField: String = "DATE_ADDED",
    val sortAscending: Boolean = false,
    val lastScanAt: Long = 0,
    // Privacy
    val vaultEnabled: Boolean = false,
    val vaultBiometric: Boolean = true,
    val vaultAutoLockSeconds: Int = 60,
) {
    companion object {
        val SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 3f)
        val SEEK_INTERVALS = listOf(5, 10, 15, 30, 60)
        const val MIN_SPEED = 0.25f
        const val MAX_SPEED = 3f
    }
}

@Singleton
class SettingsRepository @Inject constructor(private val context: Context) {

    private object Keys {
        val speed = floatPreferencesKey("speed")
        val seekInterval = intPreferencesKey("seek_interval")
        val autoPlayNext = booleanPreferencesKey("auto_play_next")
        val resume = booleanPreferencesKey("resume")
        val lockOnStart = booleanPreferencesKey("lock_on_start")
        val aspect = stringPreferencesKey("aspect")
        val orientation = stringPreferencesKey("orientation")
        val repeatMode = intPreferencesKey("repeat_mode")
        val shuffle = booleanPreferencesKey("shuffle")
        val backgroundPlayback = booleanPreferencesKey("background_playback")
        val gesturesEnabled = booleanPreferencesKey("gestures_enabled")
        val brightnessGesture = booleanPreferencesKey("brightness_gesture")
        val volumeGesture = booleanPreferencesKey("volume_gesture")
        val seekGesture = booleanPreferencesKey("seek_gesture")
        val doubleTap = booleanPreferencesKey("double_tap")
        val longPressSpeed = booleanPreferencesKey("long_press_speed")
        val longPressMultiplier = floatPreferencesKey("long_press_multiplier")
        val pinchZoom = booleanPreferencesKey("pinch_zoom")
        val gestureSensitivity = floatPreferencesKey("gesture_sensitivity")
        val subtitleLanguage = stringPreferencesKey("subtitle_language")
        val subtitleFontScale = floatPreferencesKey("subtitle_font_scale")
        val subtitleColor = intPreferencesKey("subtitle_color")
        val subtitleOutline = booleanPreferencesKey("subtitle_outline")
        val subtitleBackground = floatPreferencesKey("subtitle_background")
        val subtitlePosition = floatPreferencesKey("subtitle_position")
        val subtitleDelayLong = intPreferencesKey("subtitle_delay")
        val audioDelay = intPreferencesKey("audio_delay")
        val eqPreset = intPreferencesKey("eq_preset")
        val bassBoost = intPreferencesKey("bass_boost")
        val audioAmplitude = intPreferencesKey("audio_amplitude")
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val layout = stringPreferencesKey("layout")
        val gridSize = stringPreferencesKey("grid_size")
        val animations = booleanPreferencesKey("animations")
        val sortField = stringPreferencesKey("sort_field")
        val sortAscending = booleanPreferencesKey("sort_ascending")
        val lastScan = intPreferencesKey("last_scan_hint")
        val vaultEnabled = booleanPreferencesKey("vault_enabled")
        val vaultBiometric = booleanPreferencesKey("vault_biometric")
        val vaultAutoLock = intPreferencesKey("vault_auto_lock")
    }

    val settings: Flow<VybeSettings> = context.dataStore.data.map { p ->
        VybeSettings(
            defaultSpeed = (p[Keys.speed] ?: 1f).coerceIn(VybeSettings.MIN_SPEED, VybeSettings.MAX_SPEED),
            seekIntervalSec = (p[Keys.seekInterval] ?: 10)
                .coerceIn(VybeSettings.SEEK_INTERVALS.first(), VybeSettings.SEEK_INTERVALS.last()),
            autoPlayNext = p[Keys.autoPlayNext] ?: true,
            resumePlayback = p[Keys.resume] ?: true,
            lockOnStart = p[Keys.lockOnStart] ?: false,
            defaultAspect = p[Keys.aspect]?.let { runCatching { AspectMode.valueOf(it) }.getOrNull() } ?: AspectMode.Fit,
            orientation = p[Keys.orientation]?.let { runCatching { OrientationBehavior.valueOf(it) }.getOrNull() }
                ?: OrientationBehavior.Auto,
            repeatMode = (p[Keys.repeatMode] ?: 0).coerceIn(0, 2),
            shuffle = p[Keys.shuffle] ?: false,
            backgroundPlayback = p[Keys.backgroundPlayback] ?: true,
            gesturesEnabled = p[Keys.gesturesEnabled] ?: true,
            brightnessGesture = p[Keys.brightnessGesture] ?: true,
            volumeGesture = p[Keys.volumeGesture] ?: true,
            seekGesture = p[Keys.seekGesture] ?: true,
            doubleTapGesture = p[Keys.doubleTap] ?: true,
            longPressSpeed = p[Keys.longPressSpeed] ?: true,
            longPressSpeedMultiplier = (p[Keys.longPressMultiplier] ?: 2f).coerceIn(1.25f, 4f),
            pinchZoom = p[Keys.pinchZoom] ?: true,
            gestureSensitivity = (p[Keys.gestureSensitivity] ?: 1f).coerceIn(0.5f, 2f),
            subtitleLanguage = p[Keys.subtitleLanguage] ?: "auto",
            subtitleFontScale = (p[Keys.subtitleFontScale] ?: 1f).coerceIn(0.6f, 2f),
            subtitleColor = p[Keys.subtitleColor] ?: 0xFFFFFFFF.toInt(),
            subtitleOutline = p[Keys.subtitleOutline] ?: true,
            subtitleBackground = (p[Keys.subtitleBackground] ?: 0.35f).coerceIn(0f, 1f),
            subtitlePosition = (p[Keys.subtitlePosition] ?: 0.92f).coerceIn(0.1f, 0.95f),
            subtitleDelayMs = (p[Keys.subtitleDelayLong] ?: 0).toLong().coerceIn(-30_000L, 30_000L),
            audioDelayMs = (p[Keys.audioDelay] ?: 0).toLong().coerceIn(-2_000L, 2_000L),
            equalizerPreset = p[Keys.eqPreset] ?: -1,
            bassBoost = (p[Keys.bassBoost] ?: 0).coerceIn(0, 1000),
            audioAmplitude = (p[Keys.audioAmplitude] ?: 0).coerceIn(0, 1000),
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.Amoled,
            accent = p[Keys.accent]?.let { runCatching { AccentChoice.valueOf(it) }.getOrNull() }
                ?: AccentChoice.VybeViolet,
            layout = p[Keys.layout]?.let { runCatching { LibraryLayout.valueOf(it) }.getOrNull() }
                ?: LibraryLayout.Grid,
            gridSize = p[Keys.gridSize]?.let { runCatching { GridSize.valueOf(it) }.getOrNull() }
                ?: GridSize.Comfortable,
            animationsEnabled = p[Keys.animations] ?: true,
            sortField = p[Keys.sortField] ?: "DATE_ADDED",
            sortAscending = p[Keys.sortAscending] ?: false,
            lastScanAt = (p[Keys.lastScan] ?: 0).toLong() * 1000L,
            vaultEnabled = p[Keys.vaultEnabled] ?: false,
            vaultBiometric = p[Keys.vaultBiometric] ?: true,
            vaultAutoLockSeconds = (p[Keys.vaultAutoLock] ?: 60).coerceIn(0, 600),
        )
    }

    suspend fun setSpeed(value: Float) = put { it[Keys.speed] = value.coerceIn(VybeSettings.MIN_SPEED, VybeSettings.MAX_SPEED) }
    suspend fun setSeekInterval(value: Int) = put { it[Keys.seekInterval] = value }
    suspend fun setAutoPlayNext(value: Boolean) = put { it[Keys.autoPlayNext] = value }
    suspend fun setResumePlayback(value: Boolean) = put { it[Keys.resume] = value }
    suspend fun setLockOnStart(value: Boolean) = put { it[Keys.lockOnStart] = value }
    suspend fun setAspect(value: AspectMode) = put { it[Keys.aspect] = value.name }
    suspend fun setOrientation(value: OrientationBehavior) = put { it[Keys.orientation] = value.name }
    suspend fun setRepeatMode(value: Int) = put { it[Keys.repeatMode] = value.coerceIn(0, 2) }
    suspend fun setShuffle(value: Boolean) = put { it[Keys.shuffle] = value }
    suspend fun setBackgroundPlayback(value: Boolean) = put { it[Keys.backgroundPlayback] = value }

    suspend fun setGesturesEnabled(value: Boolean) = put { it[Keys.gesturesEnabled] = value }
    suspend fun setBrightnessGesture(value: Boolean) = put { it[Keys.brightnessGesture] = value }
    suspend fun setVolumeGesture(value: Boolean) = put { it[Keys.volumeGesture] = value }
    suspend fun setSeekGesture(value: Boolean) = put { it[Keys.seekGesture] = value }
    suspend fun setDoubleTap(value: Boolean) = put { it[Keys.doubleTap] = value }
    suspend fun setLongPressSpeed(value: Boolean) = put { it[Keys.longPressSpeed] = value }
    suspend fun setLongPressMultiplier(value: Float) = put { it[Keys.longPressMultiplier] = value }
    suspend fun setPinchZoom(value: Boolean) = put { it[Keys.pinchZoom] = value }
    suspend fun setGestureSensitivity(value: Float) = put { it[Keys.gestureSensitivity] = value }

    suspend fun setSubtitleLanguage(value: String) = put { it[Keys.subtitleLanguage] = value }
    suspend fun setSubtitleFontScale(value: Float) = put { it[Keys.subtitleFontScale] = value }
    suspend fun setSubtitleColor(value: Int) = put { it[Keys.subtitleColor] = value }
    suspend fun setSubtitleOutline(value: Boolean) = put { it[Keys.subtitleOutline] = value }
    suspend fun setSubtitleBackground(value: Float) = put { it[Keys.subtitleBackground] = value }
    suspend fun setSubtitlePosition(value: Float) = put { it[Keys.subtitlePosition] = value }
    suspend fun setSubtitleDelay(ms: Long) = put { it[Keys.subtitleDelayLong] = ms.toInt() }

    suspend fun setAudioDelay(ms: Long) = put { it[Keys.audioDelay] = ms.toInt() }
    suspend fun setEqualizerPreset(preset: Int) = put { it[Keys.eqPreset] = preset }
    suspend fun setBassBoost(value: Int) = put { it[Keys.bassBoost] = value.coerceIn(0, 1000) }
    suspend fun setAudioAmplitude(value: Int) = put { it[Keys.audioAmplitude] = value.coerceIn(0, 1000) }

    suspend fun setTheme(mode: ThemeMode) = put { it[Keys.theme] = mode.name }
    suspend fun setAccent(accent: AccentChoice) = put { it[Keys.accent] = accent.name }
    suspend fun setLayout(value: LibraryLayout) = put { it[Keys.layout] = value.name }
    suspend fun setGridSize(value: GridSize) = put { it[Keys.gridSize] = value.name }
    suspend fun setAnimations(value: Boolean) = put { it[Keys.animations] = value }

    suspend fun setSort(field: String, ascending: Boolean) = put {
        it[Keys.sortField] = field
        it[Keys.sortAscending] = ascending
    }
    suspend fun setLastScanAt(epochMillis: Long) = put { it[Keys.lastScan] = (epochMillis / 1000).toInt() }

    suspend fun setVaultEnabled(value: Boolean) = put { it[Keys.vaultEnabled] = value }
    suspend fun setVaultBiometric(value: Boolean) = put { it[Keys.vaultBiometric] = value }
    suspend fun setVaultAutoLock(seconds: Int) = put { it[Keys.vaultAutoLock] = seconds.coerceIn(0, 600) }

    private suspend fun put(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(block)
    }
}
