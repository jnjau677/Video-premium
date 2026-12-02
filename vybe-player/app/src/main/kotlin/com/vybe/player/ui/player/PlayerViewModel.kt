package com.vybe.player.ui.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.media.MediaRepository
import com.vybe.player.data.media.MetadataProbe
import com.vybe.player.data.settings.SettingsRepository
import com.vybe.player.data.settings.VybeSettings
import com.vybe.player.playback.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.util.ArrayList

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val controller: PlayerController,
    private val probe: MetadataProbe,
    private val settingsRepository: SettingsRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    private val mediaId: Long = savedState.get<Long>(KEY_MEDIA_ID) ?: -1L
    private val queueIds: List<Long> = savedState.get<ArrayList<Long>>(KEY_QUEUE_IDS)?.toList() ?: emptyList()
    private val startPositionMs: Long = savedState.get<Long>(KEY_START_POSITION) ?: 0L

    val playback: StateFlow<PlayerController.State> = controller.state
    val settings: StateFlow<VybeSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, VybeSettings())

    private val _info = MutableStateFlow<MediaInfo?>(null)
    val info: StateFlow<MediaInfo?> = _info.asStateFlow()

    private val _queue = MutableStateFlow<List<MediaEntity>>(emptyList())
    val queue: StateFlow<List<MediaEntity>> = _queue.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    data class MediaInfo(
        val item: MediaEntity,
        val probe: MetadataProbe.Info,
        val decoderNote: String,
    )

    /** Prepares the queue once. Re-entrant calls are ignored so rotation never restarts media. */
    private var prepared = false

    fun prepareIfNeeded() {
        if (prepared || mediaId < 0) return
        prepared = true
        viewModelScope.launch {
            val settingsNow = kotlinx.coroutines.flow.first(settingsRepository.settings)
            val ids = queueIds.ifEmpty { listOf(mediaId) }
            val items = ids.mapNotNull { repository.getById(it) }
            if (items.isEmpty()) {
                _notice.value = "This file is no longer available"
                return@launch
            }
            _queue.value = items
            val index = items.indexOfFirst { it.id == mediaId }.coerceAtLeast(0)

            // Resume point: explicit route position wins, then stored history.
            val target = items[index]
            val resume = if (startPositionMs > 0) startPositionMs
            else controller.resumePosition(target, settingsNow)

            val current = controller.state.value.media
            if (current?.id != target.id) {
                controller.playQueue(items, index, settingsNow)
                if (resume > 0) controller.seekTo(resume)
                controller.pause() // entering the player should not auto-play a resumed file
            }
            loadInfo(target)
        }
    }

    fun loadInfo(item: MediaEntity) = viewModelScope.launch {
        val details = probe.probeDetailed(android.net.Uri.parse(item.uri))
        val capabilities = controller.state.value.capabilities
        val note = buildString {
            if (details.videoCodec != null) {
                val hw = when {
                    details.videoCodec!!.contains("H.265", true) && capabilities.hardwareHevc -> "hardware decode"
                    details.videoCodec!!.contains("AV1", true) && capabilities.hardwareAv1 -> "hardware decode"
                    else -> "decoder chosen by the platform"
                }
                append(hw)
            }
            if (details.isHdr == true) append(" · HDR metadata present")
        }
        _info.value = MediaInfo(item, details, note.ifBlank { "Platform decoder" })
    }

    fun playPause() = controller.playPause()
    fun playQueueItem(itemId: Long) = controller.playQueueItem(itemId)
    fun seekTo(ms: Long) = controller.seekTo(ms)
    fun seekBy(ms: Long) = controller.seekBy(ms)
    fun next() = controller.next()
    fun previous() = controller.previous()

    fun setSpeed(speed: Float) {
        controller.setSpeed(speed)
        viewModelScope.launch { settingsRepository.setSpeed(speed) }
    }

    fun selectAudio(id: String?) = controller.selectAudioTrack(id)
    fun selectText(id: String?) = controller.selectTextTrack(id)
    fun setAspect(mode: com.vybe.player.data.settings.AspectMode) = controller.updateAspect(mode)
    fun setRepeat(mode: Int) {
        controller.setRepeatMode(mode)
        viewModelScope.launch { settingsRepository.setRepeatMode(mode) }
    }
    fun setShuffle(enabled: Boolean) {
        controller.setShuffle(enabled)
        viewModelScope.launch { settingsRepository.setShuffle(enabled) }
    }

    fun retry() = controller.retry()
    fun persist() = controller.persistCurrent(force = true)
    fun consumeNotice() { _notice.value = null }

    /** Called when the player screen leaves; never leaves duplicate playback running. */
    fun onLeavePlayer(keepPlayingInBackground: Boolean) {
        if (!keepPlayingInBackground) controller.pause()
        controller.persistCurrent(force = true)
    }

    companion object {
        const val KEY_MEDIA_ID = "mediaId"
        const val KEY_QUEUE_IDS = "queueIds"
        const val KEY_START_POSITION = "startPositionMs"
    }
}
