package com.vybe.player.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vybe.player.core.design.AccentChoice
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.design.ThemeMode
import com.vybe.player.core.util.Fmt
import com.vybe.player.data.settings.AspectMode
import com.vybe.player.data.settings.GridSize
import com.vybe.player.data.settings.LibraryLayout
import com.vybe.player.data.settings.OrientationBehavior
import com.vybe.player.data.settings.SettingsRepository
import com.vybe.player.data.settings.VybeSettings
import com.vybe.player.data.media.ScanWorker
import com.vybe.player.playback.EqualizerController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val equalizer: EqualizerController,
    @ApplicationContext private val context: android.content.Context,
) : ViewModel() {

    val settings: StateFlow<VybeSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VybeSettings())

    init { equalizer.initialize() }

    val effects get() = equalizer.availability

    fun setSpeed(v: Float) = viewModelScope.launch { repository.setSpeed(v) }
    fun setSeek(v: Int) = viewModelScope.launch { repository.setSeekInterval(v) }
    fun setAutoPlay(v: Boolean) = viewModelScope.launch { repository.setAutoPlayNext(v) }
    fun setResume(v: Boolean) = viewModelScope.launch { repository.setResumePlayback(v) }
    fun setLockOnStart(v: Boolean) = viewModelScope.launch { repository.setLockOnStart(v) }
    fun setAspect(v: AspectMode) = viewModelScope.launch { repository.setAspect(v) }
    fun setOrientation(v: OrientationBehavior) = viewModelScope.launch { repository.setOrientation(v) }
    fun setBackground(v: Boolean) = viewModelScope.launch { repository.setBackgroundPlayback(v) }

    fun setGestures(v: Boolean) = viewModelScope.launch { repository.setGesturesEnabled(v) }
    fun setBrightnessGesture(v: Boolean) = viewModelScope.launch { repository.setBrightnessGesture(v) }
    fun setVolumeGesture(v: Boolean) = viewModelScope.launch { repository.setVolumeGesture(v) }
    fun setSeekGesture(v: Boolean) = viewModelScope.launch { repository.setSeekGesture(v) }
    fun setDoubleTap(v: Boolean) = viewModelScope.launch { repository.setDoubleTap(v) }
    fun setLongPress(v: Boolean) = viewModelScope.launch { repository.setLongPressSpeed(v) }
    fun setLongPressMultiplier(v: Float) = viewModelScope.launch { repository.setLongPressMultiplier(v) }
    fun setPinch(v: Boolean) = viewModelScope.launch { repository.setPinchZoom(v) }
    fun setSensitivity(v: Float) = viewModelScope.launch { repository.setGestureSensitivity(v) }

    fun setSubtitleFont(v: Float) = viewModelScope.launch { repository.setSubtitleFontScale(v) }
    fun setSubtitleColor(v: Int) = viewModelScope.launch { repository.setSubtitleColor(v) }
    fun setSubtitleOutline(v: Boolean) = viewModelScope.launch { repository.setSubtitleOutline(v) }
    fun setSubtitleBackground(v: Float) = viewModelScope.launch { repository.setSubtitleBackground(v) }
    fun setSubtitlePosition(v: Float) = viewModelScope.launch { repository.setSubtitlePosition(v) }
    fun setSubtitleDelay(v: Long) = viewModelScope.launch { repository.setSubtitleDelay(v) }
    fun setSubtitleLanguage(v: String) = viewModelScope.launch { repository.setSubtitleLanguage(v) }

    fun setTheme(v: ThemeMode) = viewModelScope.launch { repository.setTheme(v) }
    fun setAccent(v: AccentChoice) = viewModelScope.launch { repository.setAccent(v) }
    fun setLayout(v: LibraryLayout) = viewModelScope.launch { repository.setLayout(v) }
    fun setGrid(v: GridSize) = viewModelScope.launch { repository.setGridSize(v) }
    fun setAnimations(v: Boolean) = viewModelScope.launch { repository.setAnimations(v) }

    fun setVaultEnabled(v: Boolean) = viewModelScope.launch { repository.setVaultEnabled(v) }
    fun setVaultBiometric(v: Boolean) = viewModelScope.launch { repository.setVaultBiometric(v) }
    fun setVaultAutoLock(v: Int) = viewModelScope.launch { repository.setVaultAutoLock(v) }

    fun setAudioDelay(v: Long) = viewModelScope.launch { repository.setAudioDelay(v) }

    fun setEqPreset(v: Int) = equalizer.applyPreset(v)
    fun setBass(v: Int) = equalizer.setBassBoost(v)

    fun rescan() = ScanWorker.enqueue(context)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onOpenVault: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    var dialog by remember { mutableStateOf<SettingDialog?>(null) }
    var section by remember { mutableStateOf(SettingsSection.Playback) }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings", style = LocalVybeTypography.current.title) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            LazyRowChips(section) { section = it }

            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                when (section) {
                    SettingsSection.Playback -> {
                        item {
                            ChoiceRow("Default speed", "${s.defaultSpeed}×") {
                                dialog = SettingDialog.Speed(viewModel::setSpeed)
                            }
                            ChoiceRow("Seek interval", "${s.seekIntervalSec}s") {
                                dialog = SettingDialog.Seek(viewModel::setSeek)
                            }
                            ToggleRow("Auto-play next", s.autoPlayNext, viewModel::setAutoPlay)
                            ToggleRow("Resume where I left off", s.resumePlayback, viewModel::setResume)
                            ToggleRow("Start locked", s.lockOnStart, viewModel::setLockOnStart)
                            ToggleRow("Background playback", s.backgroundPlayback, viewModel::setBackground)
                            ChoiceRow("Default aspect", s.defaultAspect.name) {
                                dialog = SettingDialog.Aspect(viewModel::setAspect)
                            }
                            ChoiceRow("Orientation", s.orientation.name) {
                                dialog = SettingDialog.Orientation(viewModel::setOrientation)
                            }
                        }
                    }
                    SettingsSection.Gestures -> {
                        item {
                            ToggleRow("Gestures enabled", s.gesturesEnabled, viewModel::setGestures)
                            ToggleRow("Brightness (left swipe)", s.brightnessGesture, viewModel::setBrightnessGesture)
                            ToggleRow("Volume (right swipe)", s.volumeGesture, viewModel::setVolumeGesture)
                            ToggleRow("Seek (horizontal swipe)", s.seekGesture, viewModel::setSeekGesture)
                            ToggleRow("Double-tap to seek", s.doubleTapGesture, viewModel::setDoubleTap)
                            ToggleRow("Long-press speed boost", s.longPressSpeed, viewModel::setLongPress)
                            ToggleRow("Pinch to zoom", s.pinchZoom, viewModel::setPinch)
                            SliderRow("Gesture sensitivity", s.gestureSensitivity, 0.5f..2f, viewModel::setSensitivity)
                            SliderRow("Boost multiplier", s.longPressSpeedMultiplier, 1.25f..4f, viewModel::setLongPressMultiplier)
                        }
                    }
                    SettingsSection.Subtitles -> {
                        item {
                            SliderRow("Font size", s.subtitleFontScale, 0.6f..2f, viewModel::setSubtitleFont)
                            SliderRow("Background opacity", s.subtitleBackground, 0f..1f, viewModel::setSubtitleBackground)
                            SliderRow("Vertical position", s.subtitlePosition, 0.1f..0.95f, viewModel::setSubtitlePosition)
                            SliderRow(
                                "Timing offset (${s.subtitleDelayMs} ms)",
                                s.subtitleDelayMs.toFloat(),
                                -5000f..5000f,
                                { viewModel.setSubtitleDelay(it.toLong()) },
                            )
                            ToggleRow("Outline", s.subtitleOutline, viewModel::setSubtitleOutline)
                            InfoRow(
                                "Subtitle delay is applied to rendered cues in the player overlay. " +
                                    "Media3 has no per-track timing API, so this is implemented in our renderer."
                            )
                        }
                    }
                    SettingsSection.Audio -> {
                        item {
                            val effects = viewModel.effects
                            if (!effects.equalizer) {
                                InfoRow("Equalizer is not available on this device/output.")
                            } else {
                                Text(
                                    "Audio effects attach to the device output mix (session 0), which is the " +
                                        "supported approach for Media3. They apply to all audio while active.",
                                    style = LocalVybeTypography.current.caption,
                                    color = colors.textTertiary,
                                    modifier = Modifier.padding(16.dp),
                                )
                                effects.presets.forEach { preset ->
                                    ChoiceRow(preset.name, if (s.equalizerPreset == preset.index) "Active" else "") {
                                        viewModel.setEqPreset(preset.index)
                                    }
                                }
                                SliderRow("Bass boost", s.bassBoost.toFloat(), 0f..1000f) {
                                    viewModel.setBass(it.toInt())
                                }
                            }
                            SliderRow(
                                "Audio delay (${s.audioDelayMs} ms)",
                                s.audioDelayMs.toFloat(),
                                -2000f..2000f,
                                { viewModel.setAudioDelay(it.toLong()) },
                            )
                        }
                    }
                    SettingsSection.Appearance -> {
                        item {
                            ChoiceRow("Theme", s.themeMode.name) { dialog = SettingDialog.Theme(viewModel::setTheme) }
                            ChoiceRow("Accent", s.accent.label) { dialog = SettingDialog.Accent(viewModel::setAccent) }
                            ChoiceRow("Layout", s.layout.name) { dialog = SettingDialog.Layout(viewModel::setLayout) }
                            ChoiceRow("Grid size", s.gridSize.label) { dialog = SettingDialog.Grid(viewModel::setGrid) }
                            ToggleRow("Animations", s.animationsEnabled, viewModel::setAnimations)
                        }
                    }
                    SettingsSection.Library -> {
                        item {
                            InfoRow("Last scan: ${if (s.lastScanAt > 0) Fmt.date(s.lastScanAt) else "never"}")
                            ChoiceRow("Rescan now", "Background") { viewModel.rescan() }
                            InfoRow(
                                "VYBE reads media through MediaStore and folders you pick with the system " +
                                    "file picker. It never requests all-files access."
                            )
                        }
                    }
                    SettingsSection.Privacy -> {
                        item {
                            ChoiceRow("Open vault", "PIN protected") { onOpenVault() }
                            ToggleRow("Vault enabled", s.vaultEnabled, viewModel::setVaultEnabled)
                            ToggleRow("Biometric unlock", s.vaultBiometric, viewModel::setVaultBiometric)
                            ChoiceRow("Auto-lock", "${s.vaultAutoLockSeconds}s") {
                                dialog = SettingDialog.AutoLock(viewModel::setVaultAutoLock)
                            }
                            InfoRow(
                                "Vault PINs are never stored. Verification uses a Keystore-held HMAC with " +
                                    "progressive lockout. Files in the vault are hidden from the library, not " +
                                    "encrypted at rest — this is stated rather than implied."
                            )
                        }
                    }
                    SettingsSection.About -> {
                        item {
                            InfoRow("VYBE Player 1.0.0")
                            InfoRow("Built with AndroidX Media3, Jetpack Compose, Room and Hilt.")
                            InfoRow("License: Apache-2.0 for this application code.")
                            InfoRow("Open-source: Media3 (Apache-2.0), Compose (Apache-2.0), Coil (Apache-2.0), Hilt (Apache-2.0).")
                            InfoRow("No analytics, no network telemetry, no crash reporting SDK.")
                        }
                    }
                }
            }
        }
    }

    dialog?.let { d ->
        when (d) {
            is SettingDialog.Speed -> OptionDialog(
                title = "Default speed",
                options = VybeSettings.SPEEDS.map { "$it×" to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Seek -> OptionDialog(
                title = "Seek interval",
                options = VybeSettings.SEEK_INTERVALS.map { "${it}s" to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Aspect -> OptionDialog(
                title = "Default aspect",
                options = AspectMode.entries.map { it.name to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Orientation -> OptionDialog(
                title = "Orientation",
                options = OrientationBehavior.entries.map { it.name to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Theme -> OptionDialog(
                title = "Theme",
                options = ThemeMode.entries.map { it.name to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Accent -> OptionDialog(
                title = "Accent",
                options = AccentChoice.entries.map { it.label to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Layout -> OptionDialog(
                title = "Layout",
                options = LibraryLayout.entries.map { it.name to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.AutoLock -> OptionDialog(
                title = "Auto-lock vault after",
                options = listOf(0 to "Never", 30 to "30 s", 60 to "1 min", 300 to "5 min"),
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
            is SettingDialog.Grid -> OptionDialog(
                title = "Grid size",
                options = GridSize.entries.map { it.label to it },
                onDismiss = { dialog = null },
                onSelect = { d.onSelect(it) },
            )
        }
    }
}

private enum class SettingsSection(val label: String) {
    Playback("Playback"),
    Gestures("Gestures"),
    Subtitles("Subtitles"),
    Audio("Audio"),
    Appearance("Appearance"),
    Library("Library"),
    Privacy("Privacy"),
    About("About"),
}

private sealed interface SettingDialog {
    data class Speed(val onSelect: (Float) -> Unit) : SettingDialog
    data class Seek(val onSelect: (Int) -> Unit) : SettingDialog
    data class Aspect(val onSelect: (AspectMode) -> Unit) : SettingDialog
    data class Orientation(val onSelect: (OrientationBehavior) -> Unit) : SettingDialog
    data class Theme(val onSelect: (ThemeMode) -> Unit) : SettingDialog
    data class Accent(val onSelect: (AccentChoice) -> Unit) : SettingDialog
    data class Layout(val onSelect: (LibraryLayout) -> Unit) : SettingDialog
    data class Grid(val onSelect: (GridSize) -> Unit) : SettingDialog
    data class AutoLock(val onSelect: (Int) -> Unit) : SettingDialog
}

@Composable
private fun <T> OptionDialog(
    title: String,
    options: List<Pair<String, T>>,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                items(options) { (label, value) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value); onDismiss() }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, color = LocalVybeColors.current.textPrimary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun ToggleRow(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(label, color = LocalVybeColors.current.textPrimary) },
        trailingContent = {
            Switch(
                checked = value,
                onCheckedChange = onChange,
                modifier = Modifier.height(32.dp),
            )
        },
        colors = androidx.compose.material3.ListItemDefaults.colors(
            containerColor = LocalVybeColors.current.background,
        ),
    )
}

@Composable
private fun ChoiceRow(label: String, value: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label, color = LocalVybeColors.current.textPrimary) },
        supportingContent = { Text(value, color = LocalVybeColors.current.textTertiary) },
        modifier = Modifier.clickable(onClick = onClick),
        colors = androidx.compose.material3.ListItemDefaults.colors(
            containerColor = LocalVybeColors.current.background,
        ),
    )
}

@Composable
private fun InfoRow(text: String) {
    Text(
        text,
        style = LocalVybeTypography.current.caption,
        color = LocalVybeColors.current.textSecondary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(label, color = LocalVybeColors.current.textPrimary, style = LocalVybeTypography.current.body)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun LazyRowChips(current: SettingsSection, onSelect: (SettingsSection) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(SettingsSection.entries.toList()) { section ->
            AssistChip(
                onClick = { onSelect(section) },
                label = { Text(section.label) },
                leadingIcon = {
                    if (section == current) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(LocalVybeColors.current.accent))
                    }
                },
            )
        }
    }
}
