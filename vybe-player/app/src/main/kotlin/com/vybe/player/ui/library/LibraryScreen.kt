package com.vybe.player.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import com.vybe.player.core.util.shareIntentFor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeSpacing
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.settings.LibraryLayout
import com.vybe.player.ui.components.EmptyState
import com.vybe.player.ui.components.ErrorState
import com.vybe.player.ui.components.MediaThumb
import com.vybe.player.ui.components.SearchPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    isAudio: Boolean,
    onOpenMedia: (Long, List<Long>) -> Unit,
    onOpenSearch: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val spacing = LocalVybeSpacing.current
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    var showFilters by remember { mutableStateOf(false) }
    var showSort by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaEntity?>(null) }
    var playlistTarget by remember { mutableStateOf<MediaEntity?>(null) }

    LaunchedEffect(state.message, state.error) {
        val text = state.error ?: state.message
        if (text != null) {
            snackbar.showSnackbar(text)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.background(colors.background)) {
                TopAppBar(
                    title = { Text(if (isAudio) "Audio" else "Videos", style = LocalVybeTypography.current.title) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
                    actions = {
                        IconButton(onClick = { showSort = true }) {
                            Icon(Icons.Outlined.Sort, contentDescription = "Sort", tint = colors.textSecondary)
                        }
                        IconButton(onClick = { showFilters = true }) {
                            Icon(Icons.Outlined.FilterList, contentDescription = "Filter", tint = colors.textSecondary)
                        }
                        IconButton(onClick = {
                            viewModel.setLayout(
                                if (state.settings.layout == LibraryLayout.Grid) LibraryLayout.List
                                else LibraryLayout.Grid
                            )
                        }) {
                            Icon(
                                if (state.settings.layout == LibraryLayout.Grid) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                                contentDescription = "Toggle layout",
                                tint = colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { viewModel.refresh() }) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh library", tint = colors.textSecondary)
                        }
                    },
                )
                SearchPill(
                    query = state.filter.query,
                    onClick = onOpenSearch,
                    modifier = Modifier.padding(horizontal = spacing.md, vertical = 4.dp),
                )
                // Active filter summary — every filter is visible, never a hidden state.
                if (state.filter != com.vybe.player.data.media.MediaFilterState()) {
                    Row(
                        Modifier.padding(horizontal = spacing.md, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AssistChip(onClick = viewModel::clearFilters, label = { Text("Clear filters") })
                        Text(
                            "${state.items.size} results",
                            style = LocalVybeTypography.current.caption,
                            color = colors.textTertiary,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .background(colors.background)
                .padding(padding),
        ) {
            when {
                state.isRefreshing -> com.vybe.player.ui.components.LoadingState()
                state.items.isEmpty() -> EmptyState(
                    title = if (state.filter != com.vybe.player.data.media.MediaFilterState()) "No matches"
                    else "No ${if (isAudio) "audio" else "videos"} yet",
                    body = if (state.filter != com.vybe.player.data.media.MediaFilterState())
                        "Try clearing filters or searching something else."
                    else "Grant media access, then refresh to scan this device.",
                    actionLabel = "Refresh",
                    onAction = { viewModel.refresh() },
                )
                else -> {
                    val queue = state.items.map { it.id }
                    if (state.settings.layout == LibraryLayout.Grid) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(state.settings.gridSize.columns),
                            contentPadding = PaddingValues(spacing.md),
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            items(state.items, key = { it.id }) { item ->
                                MediaCell(
                                    item = item,
                                    selected = item.id in state.selection,
                                    onClick = {
                                        if (state.selection.isNotEmpty()) viewModel.toggleSelection(item.id)
                                        else onOpenMedia(item.id, queue)
                                    },
                                    onLongClick = { viewModel.toggleSelection(item.id) },
                                    showCheckbox = state.selection.isNotEmpty(),
                                )
                            }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                            items(state.items, key = { it.id }) { item ->
                                com.vybe.player.ui.components.MediaRow(item) {
                                    if (state.selection.isNotEmpty()) viewModel.toggleSelection(item.id)
                                    else onOpenMedia(item.id, queue)
                                }
                            }
                        }
                    }
                }
            }

            if (state.selection.isNotEmpty()) {
                SelectionBar(
                    count = state.selection.size,
                    onClear = viewModel::clearSelection,
                    onDelete = { showDeleteConfirm = true },
                    onFavorite = { state.selection.forEach(viewModel::toggleFavorite); viewModel.clearSelection() },
                            onVault = {
                        val ids = state.selection.toList()
                        viewModel.setVaulted(ids, true)
                        viewModel.clearSelection()
                    },
                    onShare = {
                        val intent = context.shareIntentFor(state.items.filter { it.id in state.selection })
                        if (intent != null) {
                            context.startActivity(Intent.createChooser(intent, "Share via"))
                        }
                        viewModel.clearSelection()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    if (showSort) {
        SortSheet(
            currentField = state.settings.sortField,
            ascending = state.settings.sortAscending,
            onSelect = { field, asc ->
                viewModel.setSort(field, asc)
                showSort = false
            },
            onDismiss = { showSort = false },
        )
    }

    if (showFilters) {
        FilterSheet(
            filter = state.filter,
            folders = state.folders,
            availableCount = state.items.size,
            onFolderToggle = { id ->
                val next = state.filter.folderIds.toMutableSet()
                if (!next.add(id)) next.remove(id)
                viewModel.setFolderFilter(next)
            },
            onFavorites = viewModel::toggleOnlyFavorites,
            onWatched = { viewModel.setWatchedFilter(it) },
            onClear = viewModel::clearFilters,
            onDismiss = { showFilters = false },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${state.selection.size} item(s)?") },
            text = { Text("This removes the files from your device. It cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteSelected()
                }) { Text("Delete", color = colors.danger) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }

    if (renameTarget != null) {
        RenameDialog(
            initial = renameTarget!!.displayName,
            onConfirm = { newName ->
                viewModel.rename(renameTarget!!.id, newName)
                renameTarget = null
            },
            onDismiss = { renameTarget = null },
        )
    }
}

@Composable
private fun MediaCell(
    item: MediaEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    showCheckbox: Boolean,
) {
    val colors = LocalVybeColors.current
    Column(
        Modifier
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .then(
                if (selected) Modifier.background(colors.accent.copy(alpha = 0.18f))
                else Modifier
            )
            .padding(4.dp),
    ) {
        MediaThumb(item, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showCheckbox) {
                androidx.compose.material3.Checkbox(
                    checked = selected,
                    onCheckedChange = { onLongClick() },
                    modifier = Modifier.semantics { contentDescription = "Select ${item.title}" },
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = LocalVybeTypography.current.caption,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onClear: () -> Unit,
    onDelete: () -> Unit,
    onFavorite: () -> Unit,
    onVault: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVybeColors.current
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceElevated)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onClear) { Text("Clear") }
        Text("$count selected", style = LocalVybeTypography.current.body, color = colors.textPrimary)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onFavorite) {
            Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Favorite", tint = colors.textPrimary)
        }
        IconButton(onClick = onVault) {
            Icon(Icons.Outlined.Lock, contentDescription = "Move to vault", tint = colors.textPrimary)
        }
        IconButton(onClick = onShare) {
            Icon(Icons.Outlined.Share, contentDescription = "Share", tint = colors.textPrimary)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = colors.danger)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(
    currentField: String,
    ascending: Boolean,
    onSelect: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val fields = listOf(
        "NAME" to "Name",
        "DATE_ADDED" to "Date added",
        "DATE_MODIFIED" to "Date modified",
        "DURATION" to "Duration",
        "SIZE" to "File size",
        "LAST_PLAYED" to "Last played",
    )
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text("Sort by", style = LocalVybeTypography.current.title)
            fields.forEach { (key, label) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onSelect(key, if (key == currentField) !ascending else false) },
                            onLongClick = {},
                        )
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, color = LocalVybeColors.current.textPrimary, modifier = Modifier.weight(1f))
                    if (key == currentField) {
                        Text(
                            if (ascending) "↑ ascending" else "↓ descending",
                            color = LocalVybeColors.current.accent,
                            style = LocalVybeTypography.current.caption,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSheet(
    filter: com.vybe.player.data.media.MediaFilterState,
    folders: List<com.vybe.player.data.db.FolderRow>,
    availableCount: Int,
    onFolderToggle: (String) -> Unit,
    onFavorites: () -> Unit,
    onWatched: (Boolean?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Filters", style = LocalVybeTypography.current.title)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filter.onlyFavorites,
                    onClick = onFavorites,
                    label = { Text("Favorites") },
                )
                FilterChip(
                    selected = filter.onlyUnwatched,
                    onClick = { onWatched(if (filter.onlyUnwatched) null else false) },
                    label = { Text("Unwatched") },
                )
                FilterChip(
                    selected = filter.onlyWatched,
                    onClick = { onWatched(if (filter.onlyWatched) null else true) },
                    label = { Text("Watched") },
                )
            }
            Text("Folders", style = LocalVybeTypography.current.sectionLabel, color = LocalVybeColors.current.textSecondary)
            folders.forEach { folder ->
                FilterChip(
                    selected = folder.folderId in filter.folderIds,
                    onClick = { onFolderToggle(folder.folderId) },
                    label = { Text(folder.folderName) },
                    modifier = Modifier.padding(end = 8.dp),
                )
            }
            TextButton(onClick = onClear) { Text("Reset filters", color = LocalVybeColors.current.accent) }
        }
    }
}

@Composable
private fun RenameDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text("File name") },
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderDetailScreen(
    folderId: String,
    folderName: String,
    onOpenMedia: (Long, List<Long>) -> Unit,
    viewModel: FolderDetailViewModel = hiltViewModel(),
) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val queue = items.map { it.id }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(folderName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
    ) { padding ->
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState("Folder is empty", "No playable files were found in this folder.")
            }
        } else {
            LazyColumn(Modifier.padding(padding)) {
                items(items, key = { it.id }) { item ->
                    com.vybe.player.ui.components.MediaRow(item) { onOpenMedia(item.id, queue) }
                }
            }
        }
    }
}

@Composable
fun FoldersScreen(onOpenFolder: (String, String) -> Unit, viewModel: LibraryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val folders = state.folders.distinctBy { it.folderId }

    LazyColumn(Modifier.fillMaxSize().background(colors.background)) {
        if (folders.isEmpty()) {
            item { EmptyState("No folders", "Scanned media will be grouped by folder here.") }
        }
        items(folders, key = { it.folderId }) { folder ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = { onOpenFolder(folder.folderId, folder.folderName) }, onLongClick = {})
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(folder.folderName, style = LocalVybeTypography.current.body, color = colors.textPrimary)
            }
        }
    }
}
