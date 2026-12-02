package com.vybe.player.ui.library

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vybe.player.data.db.FolderRow
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.media.MediaFilterState
import com.vybe.player.data.media.MediaRepository
import com.vybe.player.data.media.ScanWorker
import com.vybe.player.data.settings.LibraryLayout
import com.vybe.player.data.settings.SettingsRepository
import com.vybe.player.data.settings.VybeSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val settingsRepository: SettingsRepository,
    @ApplicationContext private val context: android.content.Context,
    private val savedState: SavedStateHandle,
) : ViewModel() {

    data class UiState(
        val items: List<MediaEntity> = emptyList(),
        val folders: List<FolderRow> = emptyList(),
        val filter: MediaFilterState = MediaFilterState(),
        val settings: VybeSettings = VybeSettings(),
        val isRefreshing: Boolean = false,
        val selection: Set<Long> = emptySet(),
        val message: String? = null,
        val error: String? = null,
    )

    private val filterState = MutableStateFlow(MediaFilterState())
    private val refreshing = MutableStateFlow(false)
    private val selection = MutableStateFlow<Set<Long>>(emptySet())
    private val message = MutableStateFlow<String?>(null)
    private val error = MutableStateFlow<String?>(null)

    /** Which media kind this instance shows. Persisted across config changes. */
    val isAudio: Boolean = savedState.get<Boolean>("isAudio") ?: false

    val state: StateFlow<UiState> = combine(
        combine(repository.observeAll(), repository.observeFolders(), ::Pair),
        filterState,
        settingsRepository.settings,
        refreshing,
        selection,
        combine(message, error, ::Pair),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val (all, folders) = values[0] as Pair<List<MediaEntity>, List<FolderRow>>
        val filter = values[1] as MediaFilterState
        val settings = values[2] as VybeSettings
        val isRefreshing = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val selected = values[4] as Set<Long>
        @Suppress("UNCHECKED_CAST")
        val (msg, err) = values[5] as Pair<String?, String?>

        val scoped = all.filter { it.isAudio == isAudio }
        val filtered = repository.applyQuery(scoped, settings, filter)
        UiState(
            items = filtered,
            folders = folders,
            filter = filter,
            settings = settings,
            isRefreshing = isRefreshing,
            selection = selected,
            message = msg,
            error = err,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun setQuery(query: String) { filterState.value = filterState.value.copy(query = query) }
    fun setFolderFilter(folderIds: Set<String>) { filterState.value = filterState.value.copy(folderIds = folderIds) }
    fun toggleOnlyFavorites() {
        filterState.value = filterState.value.copy(onlyFavorites = !filterState.value.onlyFavorites)
    }
    fun setWatchedFilter(watched: Boolean?, showInaccessible: Boolean = filterState.value.showInaccessible) {
        filterState.value = filterState.value.copy(
            onlyWatched = watched == true,
            onlyUnwatched = watched == false,
            showInaccessible = showInaccessible,
        )
    }
    fun clearFilters() { filterState.value = MediaFilterState() }

    fun setSort(field: String, ascending: Boolean) = viewModelScope.launch {
        settingsRepository.setSort(field, ascending)
    }

    fun setLayout(layout: LibraryLayout) = viewModelScope.launch { settingsRepository.setLayout(layout) }

    fun refresh() = viewModelScope.launch {
        refreshing.value = true
        message.value = null
        error.value = null
        runCatching {
            val trees = repository.persistedPermissions()
            val summary = repository.refresh(trees)
            settingsRepository.setLastScanAt(System.currentTimeMillis())
            message.value = if (summary.found == 0) {
                "No media found. Grant access or add a folder."
            } else {
                buildString {
                    append("${summary.found} items · ${summary.added} new")
                    if (summary.inaccessible > 0) append(" · ${summary.inaccessible} unreadable")
                }
            }
            if (summary.errors.isNotEmpty()) error.value = summary.errors.joinToString("\n")
        }.onFailure { e ->
            error.value = e.message ?: "Scan failed"
        }
        refreshing.value = false
    }

    /** Long-running refresh is also available in the background via WorkManager. */
    fun refreshInBackground() = ScanWorker.enqueue(context)

    fun toggleSelection(id: Long) {
        selection.value = selection.value.let { if (id in it) it - id else it + id }
    }

    fun clearSelection() { selection.value = emptySet() }

    fun selectAll() { selection.value = state.value.items.map { it.id }.toSet() }

    fun toggleFavorite(id: Long) = viewModelScope.launch { repository.toggleFavorite(id) }

    /** Moves items into the vault: hidden everywhere in the library, visible after auth. */
    fun setVaulted(ids: List<Long>, vaulted: Boolean) = viewModelScope.launch {
        repository.setVaulted(ids, vaulted)
        message.value = if (vaulted) "Moved ${ids.size} item(s) to the vault"
        else "Moved ${ids.size} item(s) out of the vault"
    }

    fun deleteSelected(onDone: (Int) -> Unit = {}) = viewModelScope.launch {
        val ids = selection.value
        var deleted = 0
        var failure: String? = null
        ids.forEach { id ->
            val item = repository.getById(id) ?: return@forEach
            when (val result = repository.delete(item)) {
                is MediaRepository.DeleteResult.Success -> deleted++
                is MediaRepository.DeleteResult.Failure -> failure = result.reason
            }
        }
        selection.value = emptySet()
        message.value = "Deleted $deleted item(s)"
        if (failure != null) error.value = failure
        onDone(deleted)
    }

    fun rename(id: Long, newName: String) = viewModelScope.launch {
        val item = repository.getById(id) ?: return@launch
        when (val result = repository.rename(item, newName)) {
            is MediaRepository.RenameResult.Success -> message.value = "Renamed to ${result.newTitle}"
            is MediaRepository.RenameResult.Failure -> error.value = result.reason
        }
    }

    fun consumeMessage() { message.value = null; error.value = null }
}

@HiltViewModel
class FolderDetailViewModel @Inject constructor(
    private val repository: MediaRepository,
    settingsRepository: SettingsRepository,
    savedState: SavedStateHandle,
) : ViewModel() {

    val folderId: String = savedState.get<String>("folderId") ?: ""
    val folderName: String = savedState.get<String>("folderName") ?: "Folder"

    val items: StateFlow<List<MediaEntity>> = combine(
        repository.observeAll(),
        settingsRepository.settings,
    ) { all, settings ->
        val scoped = all.filter { it.folderId == folderId }
        withContext(Dispatchers.Default) {
            repository.applyQuery(scoped, settings, MediaFilterState())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
