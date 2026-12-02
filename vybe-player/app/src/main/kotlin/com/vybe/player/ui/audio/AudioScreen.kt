package com.vybe.player.ui.audio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.ui.components.EmptyState
import com.vybe.player.ui.components.MediaRow
import com.vybe.player.ui.library.LibraryViewModel

/**
 * Audio tab. Reuses the library pipeline (same filtering/sorting) scoped to audio files,
 * and opens the same player — the player is media-type agnostic by design.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioScreen(
    onOpenMedia: (Long, List<Long>) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val queue = state.items.map { it.id }

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("Audio", style = LocalVybeTypography.current.title) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            )
        },
    ) { padding ->
        if (state.items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(
                    title = "No audio found",
                    body = "Grant audio access and refresh, or add a folder with music.",
                    actionLabel = "Refresh",
                    onAction = { viewModel.refresh() },
                )
            }
        } else {
            LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(bottom = 96.dp)) {
                items(state.items, key = { it.id }) { item ->
                    MediaRow(item) { onOpenMedia(item.id, queue) }
                }
            }
        }
    }
}
