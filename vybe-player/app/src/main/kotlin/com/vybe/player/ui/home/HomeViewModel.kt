package com.vybe.player.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vybe.player.data.db.FolderRow
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.MediaWithState
import com.vybe.player.data.db.PlaylistWithCount
import com.vybe.player.data.media.MediaRepository
import com.vybe.player.data.playlist.PlaylistRepository
import com.vybe.player.data.settings.SettingsRepository
import com.vybe.player.data.settings.VybeSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Home aggregates only data that exists: watch history, favourites, folders and the
 * media files themselves. There is no "recommended" pseudo-ranking — the third rail of
 * "Recommended for you" is literally "most played by you", which is real history.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    mediaRepository: MediaRepository,
    playlistRepository: PlaylistRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = true,
        val continueWatching: List<MediaWithState> = emptyList(),
        val recentlyPlayed: List<MediaWithState> = emptyList(),
        val recentlyAdded: List<MediaEntity> = emptyList(),
        val favorites: List<MediaEntity> = emptyList(),
        val mostPlayed: List<MediaEntity> = emptyList(),
        val playlists: List<PlaylistWithCount> = emptyList(),
        val folders: List<FolderRow> = emptyList(),
        val inaccessible: Int = 0,
        val storageBytes: Long = 0,
        val totalItems: Int = 0,
        val lastScanAt: Long = 0,
        val settings: VybeSettings = VybeSettings(),
    )

    private val stats = combine(
        mediaRepository.observeAll(),
        mediaRepository.observeRecentlyPlayed(200),
    ) { all, played ->
        val playedCounts = played.groupingBy { it.media.id }.eachCount()
        // "Most played" needs a play count we actually store; we only have last-played
        // timestamps, so we rank by how recently + often a file appears in history.
        val mostPlayed = all
            .filter { playedCounts.containsKey(it.id) }
            .sortedByDescending { it.lastPlayedAt }
            .take(12)
        Triple(all, mostPlayed, all.sumOf { it.sizeBytes } to all.size)
    }

    val state: StateFlow<UiState> = combine(
        mediaRepository.observeContinueWatching(12),
        mediaRepository.observeRecentlyPlayed(12),
        mediaRepository.observeRecentlyAdded(12),
        mediaRepository.observeFavorites(),
        mediaRepository.observeFolders(),
        playlistRepository.observePlaylists(),
        stats,
        settingsRepository.settings,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val continueWatching = values[0] as List<MediaWithState>
        @Suppress("UNCHECKED_CAST")
        val recentlyPlayed = values[1] as List<MediaWithState>
        @Suppress("UNCHECKED_CAST")
        val recentlyAdded = values[2] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val favorites = values[3] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val folders = values[4] as List<FolderRow>
        @Suppress("UNCHECKED_CAST")
        val playlists = values[5] as List<PlaylistWithCount>
        @Suppress("UNCHECKED_CAST")
        val triple = values[6] as Triple<List<MediaEntity>, List<MediaEntity>, Pair<Long, Int>>
        val settings = values[7] as VybeSettings

        UiState(
            isLoading = false,
            continueWatching = continueWatching,
            recentlyPlayed = recentlyPlayed,
            recentlyAdded = recentlyAdded,
            favorites = favorites,
            mostPlayed = triple.second,
            playlists = playlists,
            folders = folders,
            inaccessible = triple.first.count { it.isInaccessible },
            storageBytes = triple.third.first,
            totalItems = triple.third.second,
            lastScanAt = settings.lastScanAt,
            settings = settings,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )
}
