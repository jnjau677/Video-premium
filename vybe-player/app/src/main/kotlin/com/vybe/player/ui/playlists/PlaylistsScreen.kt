package com.vybe.player.ui.playlists

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.util.Fmt
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.PlaylistWithCount
import com.vybe.player.data.playlist.PlaylistRepository
import com.vybe.player.ui.components.EmptyState
import com.vybe.player.ui.components.MediaThumb
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PlaylistsViewModel @Inject constructor(
    private val repository: PlaylistRepository,
    @ApplicationContext private val context: android.content.Context,
) : ViewModel() {

    val playlists: StateFlow<List<PlaylistWithCount>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun create(name: String) = viewModelScope.launch {
        when (val r = repository.create(name)) {
            is PlaylistRepository.Outcome.Created -> _message.value = "Playlist created"
            is PlaylistRepository.Outcome.Failure -> _message.value = r.reason
            else -> Unit
        }
    }

    fun rename(id: Long, name: String) = viewModelScope.launch {
        when (val r = repository.rename(id, name)) {
            is PlaylistRepository.Outcome.Failure -> _message.value = r.reason
            else -> _message.value = "Renamed"
        }
    }

    fun delete(id: Long) = viewModelScope.launch {
        when (val r = repository.delete(id)) {
            is PlaylistRepository.Outcome.Failure -> _message.value = r.reason
            else -> _message.value = "Playlist deleted"
        }
    }

    /**
     * Writes a real .m3u file into the app's external files dir and reports the path.
     * No fake "share to cloud" — the file exists and the user is told where.
     */
    fun exportM3u(playlist: PlaylistWithCount) = viewModelScope.launch {
        val content = repository.exportM3u(playlist.playlist.name, playlist.items)
        val dir = File(context.getExternalFilesDir(null), "playlists").apply { mkdirs() }
        val safeName = playlist.playlist.name.replace(Regex("[^A-Za-z0-9 _-]"), "_")
        val file = File(dir, "$safeName.m3u")
        runCatching {
            file.writeText(content)
            _message.value = "Exported to ${file.absolutePath}"
        }.onFailure { _message.value = "Export failed: ${it.message}" }
    }

    fun addTo(playlistId: Long, mediaId: Long) = viewModelScope.launch {
        when (val r = repository.addToPlaylist(playlistId, listOf(mediaId))) {
            is PlaylistRepository.Outcome.Failure -> _message.value = r.reason
            else -> _message.value = "Added to playlist"
        }
    }

    fun createAndAdd(name: String, mediaId: Long) = viewModelScope.launch {
        when (val created = repository.create(name)) {
            is PlaylistRepository.Outcome.Created -> repository.addToPlaylist(created.id, listOf(mediaId))
            is PlaylistRepository.Outcome.Failure -> _message.value = created.reason
            else -> Unit
        }
    }

    fun consumeMessage() { _message.value = null }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    onOpenPlaylist: (Long) -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val colors = LocalVybeColors.current
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistWithCount?>(null) }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("Playlists", style = LocalVybeTypography.current.title) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                containerColor = colors.accent,
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("New playlist") },
            )
        },
    ) { padding ->
        if (playlists.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(
                    title = "No playlists yet",
                    body = "Create a playlist, then add videos from the library using multi-select.",
                    actionLabel = "Create playlist",
                    onAction = { showCreate = true },
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(playlists, key = { it.playlist.id }) { playlist ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onOpenPlaylist(playlist.playlist.id) },
                                onLongClick = { renameTarget = playlist },
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val cover = playlist.items.firstOrNull()
                        if (cover != null) {
                            MediaThumb(cover, Modifier.fillMaxWidth(0.28f).aspectRatio(1f))
                        } else {
                            Box(
                                Modifier
                                    .fillMaxWidth(0.28f)
                                    .aspectRatio(1f)
                                    .background(colors.surfaceElevated, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Outlined.QueueMusic, contentDescription = null, tint = colors.textTertiary) }
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(playlist.playlist.name, style = LocalVybeTypography.current.body, color = colors.textPrimary)
                            Text(
                                "${playlist.count} items · ${Fmt.date(playlist.playlist.updatedAt)}",
                                style = LocalVybeTypography.current.caption,
                                color = colors.textTertiary,
                            )
                        }
                        IconButton(onClick = { viewModel.exportM3u(playlist) }) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = "Export as M3U", tint = colors.textSecondary)
                        }
                        IconButton(onClick = { renameTarget = playlist }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Rename playlist", tint = colors.textSecondary)
                        }
                        IconButton(onClick = { deleteTarget = playlist }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete playlist", tint = colors.danger)
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        NameDialog(
            title = "New playlist",
            initial = "",
            onConfirm = { viewModel.create(it); showCreate = false },
            onDismiss = { showCreate = false },
        )
    }
    renameTarget?.let { target ->
        NameDialog(
            title = "Rename playlist",
            initial = target.playlist.name,
            onConfirm = { viewModel.rename(target.playlist.id, it); renameTarget = null },
            onDismiss = { renameTarget = null },
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${target.playlist.name}\"?") },
            text = { Text("The playlist is removed. Your media files are not affected.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(target.playlist.id); deleteTarget = null }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name") },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/**
 * Bottom sheet for "add this item to a playlist". Creates a playlist inline when the user
 * has none, so the action never dead-ends.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    mediaId: Long,
    onDismiss: () -> Unit,
    viewModel: PlaylistsViewModel = hiltViewModel(),
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    var newName by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(true) }

    if (shown) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { shown = false; onDismiss() },
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Add to playlist", style = LocalVybeTypography.current.title)
                if (playlists.isEmpty()) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                    TextButton(onClick = {
                        viewModel.createAndAdd(newName, mediaId)
                        shown = false
                        onDismiss()
                    }) { Text("Create and add", color = colors.accent) }
                } else {
                    playlists.forEach { playlist ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.addTo(playlist.playlist.id, mediaId)
                                    shown = false
                                    onDismiss()
                                }
                                .padding(vertical = 14.dp),
                        ) {
                            Text(playlist.playlist.name, color = colors.textPrimary)
                            Spacer(Modifier.weight(1f))
                            Text("${playlist.count}", color = colors.textTertiary)
                        }
                    }
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Or create a new playlist") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                    TextButton(onClick = {
                        viewModel.createAndAdd(newName, mediaId)
                        shown = false
                        onDismiss()
                    }) { Text("Create and add", color = colors.accent) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: Long,
    onOpenMedia: (Long, List<Long>) -> Unit,
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val queue = items.map { it.id }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text(name, style = LocalVybeTypography.current.title) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(
                    title = "Empty playlist",
                    body = "Add videos from the library using multi-select.",
                )
            }
        } else {
            LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
                item {
                    TextButton(onClick = { items.firstOrNull()?.let { onOpenMedia(it.id, queue) } }) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = colors.accent)
                        Text("Play all", color = colors.accent)
                    }
                }
                items(items, key = { it.id }) { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.vybe.player.ui.components.MediaRow(item) { onOpenMedia(item.id, queue) }
                    }
                }
            }
        }
    }
}

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val repository: PlaylistRepository,
    savedState: androidx.lifecycle.SavedStateHandle,
) : ViewModel() {
    private val id: Long = savedState.get<Long>("playlistId") ?: -1L

    val items: StateFlow<List<MediaEntity>> = repository.observeItems(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val name: StateFlow<String> = repository.observePlaylists()
        .map { list -> list.firstOrNull { it.playlist.id == id }?.playlist?.name ?: "Playlist" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "Playlist")
}
