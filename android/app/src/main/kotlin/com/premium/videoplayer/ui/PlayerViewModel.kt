package com.premium.videoplayer.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.premium.videoplayer.data.SampleVideos
import com.premium.videoplayer.data.VideoRepository
import com.premium.videoplayer.data.model.Video
import com.premium.videoplayer.util.PlayerPreferences
import kotlinx.coroutines.launch

data class PlayerUiState(
    val videos: List<Video> = emptyList(),
    val currentIndex: Int = 0,
    val isLoading: Boolean = true,
    val isOffline: Boolean = false,
    val error: String? = null,
    val selectedQuality: String? = null,
) {
    val current: Video? get() = videos.getOrNull(currentIndex)
}

class PlayerViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = VideoRepository()
    private val prefs = PlayerPreferences(app)

    var state by mutableStateOf(PlayerUiState())
        private set

    var autoplay by mutableStateOf(prefs.autoplay)
        private set

    var playbackSpeed by mutableStateOf(prefs.playbackSpeed)
        private set

    init {
        load()
    }

    fun load() {
        state = state.copy(isLoading = true, error = null)
        viewModelScope.launch {
            repository.loadVideos()
                .onSuccess { videos ->
                    state = state.copy(
                        videos = videos,
                        isLoading = false,
                        isOffline = false,
                        currentIndex = state.currentIndex.coerceIn(0, videos.lastIndex),
                    )
                }
                .onFailure { error ->
                    // Backend unreachable: keep the app usable with the bundled playlist.
                    state = state.copy(
                        videos = SampleVideos.all,
                        isLoading = false,
                        isOffline = true,
                        error = error.message,
                    )
                }
        }
    }

    fun select(index: Int) {
        if (index !in state.videos.indices) return
        state = state.copy(currentIndex = index, selectedQuality = null)
    }

    fun next() {
        if (state.videos.isEmpty()) return
        select((state.currentIndex + 1) % state.videos.size)
    }

    fun previous() {
        if (state.videos.isEmpty()) return
        val target = if (state.currentIndex == 0) state.videos.lastIndex else state.currentIndex - 1
        select(target)
    }

    fun onEnded() {
        if (autoplay) next()
    }

    fun setAutoplay(enabled: Boolean) {
        autoplay = enabled
        prefs.autoplay = enabled
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackSpeed = speed
        prefs.playbackSpeed = speed
    }

    fun selectQuality(quality: String?) {
        state = state.copy(selectedQuality = quality)
    }

    fun saveVolume(volume: Float) {
        prefs.volume = volume
    }

    fun initialVolume(): Float = prefs.volume

    fun resumePositionFor(videoId: Int): Long = prefs.resumePosition(videoId)
    fun savePosition(videoId: Int, positionMs: Long) = prefs.saveResumePosition(videoId, positionMs)
    fun clearPosition(videoId: Int) = prefs.clearResumePosition(videoId)
}
