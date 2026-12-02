package com.vybe.player.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.vybe.player.core.util.SinglePlayer
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.PlaybackStateEntity
import com.vybe.player.data.db.PlaybackStateDao
import com.vybe.player.data.settings.SettingsRepository
import com.vybe.player.data.settings.AspectMode
import com.vybe.player.data.settings.VybeSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one place playback state is read and mutated. Screens observe [state] and call the
 * intent methods; nothing else touches ExoPlayer directly.
 *
 * This exists because the previous client let a Compose `var isPlaying` drift out of sync
 * with the engine whenever the player paused itself (audio focus loss, headphones
 * unplugged, end of queue). Here the engine is the single source of truth and the UI only
 * projects it.
 */
@Singleton
@OptIn(UnstableApi::class)
class PlayerController @Inject constructor(
    private val context: Context,
    private val singlePlayer: SinglePlayer,
    private val stateDao: PlaybackStateDao,
    private val settingsRepository: SettingsRepository,
    @com.vybe.player.di.IoDispatcher private val testDispatcher: kotlinx.coroutines.CoroutineDispatcher
        = kotlinx.coroutines.Dispatchers.IO,
) {
    val player: ExoPlayer get() = singlePlayer.player

    @Volatile private var currentMedia: MediaEntity? = null
    @Volatile private var currentQueue: List<MediaEntity> = emptyList()
    private var lastPersistedAt = 0L
    private val scope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + testDispatcher)

    /** Immutable snapshot the UI renders. Includes engine truth, not wishes. */
    data class State(
        val media: MediaEntity? = null,
        val isPlaying: Boolean = false,
        val playWhenReady: Boolean = false,
        val isBuffering: Boolean = false,
        val playbackState: Int = Player.STATE_IDLE,
        val positionMs: Long = 0,
        val durationMs: Long = 0,
        val bufferedMs: Long = 0,
        val speed: Float = 1f,
        val error: PlaybackFailure? = null,
        val queueSize: Int = 0,
        val currentIndex: Int = 0,
        val repeatMode: Int = Player.REPEAT_MODE_OFF,
        val shuffle: Boolean = false,
        val tracks: TrackOptions = TrackOptions(),
        val aspect: AspectMode = AspectMode.Fit,
        val videoSize: Pair<Int, Int> = 0 to 0,
        val capabilities: Capabilities = Capabilities(),
        /** Text of the cue currently on screen; drives the custom subtitle renderer. */
        val cueText: String = "",
    )

    data class PlaybackFailure(val codeName: String, val message: String, val recoverable: Boolean)

    data class TrackOptions(
        val audio: List<TrackChoice> = emptyList(),
        val text: List<TrackChoice> = emptyList(),
        val selectedAudioId: String? = null,
        val selectedTextId: String? = null,
    )

    data class TrackChoice(
        val id: String,
        val label: String,
        val language: String?,
        val isSelected: Boolean,
    )

    /** What the device/decoder can actually do — queried, not assumed. */
    data class Capabilities(
        val maxVideoWidth: Int = 0,
        val maxVideoHeight: Int = 0,
        val hardwareHevc: Boolean = false,
        val hardwareAv1: Boolean = false,
        val hdr10: Boolean = false,
        val dolbyVision: Boolean = false,
        val sefHdr: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Read-only view of the active queue (used by the mini-player to reopen the player). */
    fun currentQueueSnapshot(): List<MediaEntity> = currentQueue

    fun queueIds(): List<Long> = currentQueue.map { it.id }

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) = publish()
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = publish()
            override fun onPlaybackStateChanged(playbackState: Int) {
                publish()
                if (playbackState == Player.STATE_ENDED) onEnded()
            }
            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) = publish()

            override fun onPlayerError(error: PlaybackException) {
                _state.value = _state.value.copy(
                    error = PlaybackFailure(
                        codeName = error.errorCodeName,
                        message = error.localizedMessage ?: "Playback failed",
                        recoverable = isRecoverable(error.errorCode),
                    )
                )
            }

            override fun onTracksChanged(tracks: Tracks) = publish()
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = publish()
            override fun onRepeatModeChanged(repeatMode: Int) = publish()
            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = publish()

            @OptIn(UnstableApi::class)
            override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) {
                _state.value = _state.value.copy(
                    cueText = cueGroup.cues.joinToString("\n") { it.text?.toString().orEmpty() }.trim()
                )
            }
        })
        queryCapabilities()
    }

    private fun isRecoverable(code: Int): Boolean = when (code) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        -> true
        // Decoder/format failures are not fixed by retrying the same bytes.
        else -> false
    }

    private fun publish() {
        val v = player.videoSize
        _state.value = _state.value.copy(
            media = currentMedia,
            isPlaying = player.isPlaying,
            playWhenReady = player.playWhenReady,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            playbackState = player.playbackState,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0,
            bufferedMs = player.bufferedPosition.coerceAtLeast(0),
            queueSize = player.mediaItemCount,
            currentIndex = player.currentMediaItemIndex,
            repeatMode = player.repeatMode,
            shuffle = player.shuffleModeEnabled,
            tracks = readTracks(),
            videoSize = v.width to v.height,
            error = if (player.playerError == null) null else _state.value.error,
        )
    }

    /** Real track inventory from the engine, not a hardcoded list. */
    private fun readTracks(): TrackOptions {
        val audio = mutableListOf<TrackChoice>()
        val text = mutableListOf<TrackChoice>()
        var selectedAudio: String? = null
        var selectedText: String? = null

        player.currentTracks.groups.forEach { group ->
            val type = group.type
            if (type != C.TRACK_TYPE_AUDIO && type != C.TRACK_TYPE_TEXT) return@forEach
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val id = format.id ?: "${type}_${group.mediaTrackGroup.hashCode()}_$i"
                val label = buildTrackLabel(type, format)
                val selected = group.isTrackSelected(i)
                val choice = TrackChoice(id, label, format.language, selected)
                if (type == C.TRACK_TYPE_AUDIO) {
                    audio += choice
                    if (selected) selectedAudio = id
                } else {
                    text += choice
                    if (selected) selectedText = id
                }
            }
        }
        return TrackOptions(audio, text, selectedAudio, selectedText)
    }

    private fun buildTrackLabel(type: Int, format: androidx.media3.common.Format): String {
        val lang = format.language?.let { java.util.Locale(it).displayLanguage } ?: "Unknown"
        val base = when (type) {
            C.TRACK_TYPE_AUDIO -> {
                val ch = when (format.channelCount) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    6 -> "5.1"
                    8 -> "7.1"
                    else -> "${format.channelCount}ch"
                }
                "$lang · $ch"
            }
            else -> lang
        }
        return buildString {
            append(base)
            format.codecs?.let { append(" · ").append(it.substringBefore('.')) }
            if (format.label != null && format.label != base) append(" · ").append(format.label)
        }
    }

    private fun queryCapabilities() {
        val codecs = android.media.MediaCodecList(android.media.MediaCodecList.ALL_CODECS)
        fun supports(mime: String, hardware: Boolean = true): Boolean =
            codecs.codecInfos.any { info ->
                (!hardware || info.isHardwareAccelerated) &&
                    info.supportedTypes.any { it.equals(mime, true) }
            }
        val hevc = supports("video/hevc")
        val av1 = supports("video/av01")
        val display = context.resources.displayMetrics
        _state.value = _state.value.copy(
            capabilities = Capabilities(
                maxVideoWidth = display.widthPixels,
                maxVideoHeight = display.heightPixels,
                hardwareHevc = hevc,
                hardwareAv1 = av1,
                hdr10 = android.os.Build.VERSION.SDK_INT >= 29 && hevc,
                dolbyVision = supports("video/dolby-vision"),
                sefHdr = false,
            )
        )
    }

    // --- intents ---------------------------------------------------------------

    /** Loads a queue and starts at [startIndex]. Replaces any previous queue. */
    fun playQueue(items: List<MediaEntity>, startIndex: Int, settings: VybeSettings) {
        // Defence in depth: a vaulted item must never enter the play queue, even when a
        // stale list hands us its id (e.g. it was queued before being vaulted).
        val playable = items.filterNot { it.isVaulted }
        if (playable.isEmpty()) return
        val index = startIndex.coerceIn(0, playable.lastIndex)
        currentQueue = playable
        player.setMediaItems(playable.map { it.toMediaItem() }, index, C.TIME_UNSET)
        currentMedia = playable[index]
        player.repeatMode = when (settings.repeatMode) {
            1 -> Player.REPEAT_MODE_ONE
            2 -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        player.shuffleModeEnabled = settings.shuffle
        player.setPlaybackSpeed(settings.defaultSpeed)
        player.prepare()
        player.playWhenReady = true
        publish()
    }

    fun playSingle(item: MediaEntity, settings: VybeSettings) = playQueue(listOf(item), 0, settings)

    /** Jump within the current queue (used by the queue sheet). */
    fun playQueueItem(itemId: Long) {
        val index = currentQueue.indexOfFirst { it.id == itemId }
        if (index < 0) return
        currentMedia = currentQueue[index]
        player.seekTo(index, 0L)
        player.play()
        publish()
    }

    /** Reads engine truth, not a UI flag — the reason this class exists. */
    fun playPause() {
        if (player.playWhenReady) player.pause() else player.play()
    }

    fun play() { player.play() }
    fun pause() { player.pause() }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
        player.seekTo(target)
        publish()
    }

    fun seekBy(deltaMs: Long) {
        val duration = player.duration.takeIf { it > 0 } ?: 0L
        seekTo((player.currentPosition + deltaMs).coerceIn(0L, if (duration > 0) duration else Long.MAX_VALUE))
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed.coerceIn(VybeSettings.MIN_SPEED, VybeSettings.MAX_SPEED))
        publish()
    }

    fun setVolume(volume: Float) {
        player.volume = volume.coerceIn(0f, 1f)
    }

    fun next() { if (player.hasNextMediaItem()) { player.seekToNextMediaItem(); player.play() } }

    fun previous() {
        if (player.currentPosition > 3_000) player.seekTo(0) else player.seekToPreviousMediaItem()
        player.play()
    }

    fun setRepeatMode(mode: Int) { player.repeatMode = mode; publish() }
    fun setShuffle(enabled: Boolean) { player.shuffleModeEnabled = enabled; publish() }

    fun selectAudioTrack(id: String?) = selectTrack(C.TRACK_TYPE_AUDIO, id)
    fun selectTextTrack(id: String?) = selectTrack(C.TRACK_TYPE_TEXT, id)

    private fun selectTrack(type: Int, id: String?) {
        val parameters = player.trackSelectionParameters.buildUpon()
        if (id == null) {
            parameters.setTrackTypeDisabled(type, true)
        } else {
            parameters.setTrackTypeDisabled(type, false)
            val group = player.currentTracks.groups.firstOrNull { g ->
                g.type == type && (0 until g.length).any { i ->
                    (g.getTrackFormat(i).id ?: "${type}_${g.mediaTrackGroup.hashCode()}_$i") == id
                }
            }
            if (group != null) {
                parameters.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
            }
        }
        player.trackSelectionParameters = parameters.build()
        publish()
    }

    fun updateAspect(mode: AspectMode) {
        _state.value = _state.value.copy(aspect = mode)
    }

    /** Retry after an I/O failure: re-prepare the current item. */
    fun retry() {
        _state.value = _state.value.copy(error = null)
        player.prepare()
        player.play()
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun stopAndReleaseQueue() {
        player.stop()
        player.clearMediaItems()
        currentMedia = null
        publish()
    }

    private fun onEnded() {
        persistCurrent(force = true)
    }

    /** Called by the UI every few seconds + on dispose; throttled to avoid write storms. */
    fun persistCurrent(force: Boolean = false) {
        val media = currentMedia ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastPersistedAt < 3_000) return
        lastPersistedAt = now
        val duration = player.duration.takeIf { it > 0 } ?: media.durationMs
        val position = player.currentPosition.coerceAtLeast(0)
        val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
        val completed = duration > 0 && fraction >= 0.95f
        scope.launch {
            runCatching {
                stateDao.upsert(
                    PlaybackStateEntity(
                        mediaId = media.id,
                        positionMs = if (completed) 0 else position,
                        durationMs = duration,
                        completedFraction = if (completed) 0f else fraction,
                        completed = completed,
                        lastUpdated = now,
                    )
                )
            }
        }
    }

    /** Resume point for an item, respecting the user's setting. */
    suspend fun resumePosition(item: MediaEntity, settings: VybeSettings): Long {
        if (!settings.resumePlayback) return 0
        val state = runCatching { stateDao.get(item.id) }.getOrNull() ?: return 0
        if (state.completed) return 0
        return state.positionMs.coerceIn(0, (state.durationMs.takeIf { it > 0 } ?: item.durationMs).coerceAtLeast(0))
    }

    private fun MediaEntity.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(folderName)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .build()
        return MediaItem.Builder()
            .setUri(uri)
            .setMediaId(id.toString())
            .setMediaMetadata(metadata)
            .build()
    }
}
