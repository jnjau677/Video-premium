package com.vybe.player.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vybe.player.R
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeSpacing
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.util.Fmt
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.MediaWithState
import com.vybe.player.ui.components.MediaThumb
import com.vybe.player.ui.components.SectionHeader
import com.vybe.player.ui.components.SearchPill
import com.vybe.player.ui.components.EmptyState as SharedEmpty

@Composable
fun HomeScreen(
    onOpenMedia: (mediaId: Long, queue: List<Long>) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFolder: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val spacing = LocalVybeSpacing.current
    val configuration = LocalConfiguration.current
    val isWide = configuration.screenWidthDp >= 600

    val allIds = state.recentlyAdded.map { it.id }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item {
            Column(Modifier.padding(horizontal = spacing.md, vertical = spacing.md)) {
                Text(
                    "VYBE",
                    style = LocalVybeTypography.current.display,
                    color = colors.textPrimary,
                )
                Text(
                    buildString {
                        append("${state.totalItems} items · ${Fmt.bytes(state.storageBytes)}")
                        if (state.inaccessible > 0) append(" · ${state.inaccessible} unavailable")
                    },
                    style = LocalVybeTypography.current.caption,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(12.dp))
                SearchPill(query = "", onClick = onOpenSearch)
            }
        }

        if (state.isLoading) {
            item { com.vybe.player.ui.components.LoadingState() }
            return@LazyColumn
        }

        if (state.totalItems == 0) {
            item {
                SharedEmpty(
                    title = stringResource(R.string.empty_library_title),
                    body = stringResource(R.string.empty_library_body),
                    actionLabel = "Open settings",
                    onAction = onOpenSettings,
                )
            }
            return@LazyColumn
        }

        if (state.continueWatching.isNotEmpty()) {
            item {
                SectionHeader("Continue watching")
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.continueWatching, key = { it.media.id }) { entry ->
                        ContinueCard(entry) {
                            onOpenMedia(entry.media.id, state.continueWatching.map { it.media.id })
                        }
                    }
                }
            }
        }

        if (state.recentlyAdded.isNotEmpty()) {
            item { SectionHeader("Recently added") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.recentlyAdded, key = { it.id }) { item ->
                        GridCard(item, Modifier.width(if (isWide) 220.dp else 164.dp)) {
                            onOpenMedia(item.id, allIds)
                        }
                    }
                }
            }
        }

        if (state.mostPlayed.isNotEmpty()) {
            item { SectionHeader("Most played") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.mostPlayed, key = { it.id }) { item ->
                        GridCard(item, Modifier.width(if (isWide) 220.dp else 164.dp)) {
                            onOpenMedia(item.id, state.mostPlayed.map { it.id })
                        }
                    }
                }
            }
        }

        if (state.favorites.isNotEmpty()) {
            item { SectionHeader("Favorites") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.favorites, key = { it.id }) { item ->
                        GridCard(item, Modifier.width(if (isWide) 220.dp else 164.dp)) {
                            onOpenMedia(item.id, state.favorites.map { it.id })
                        }
                    }
                }
            }
        }

        if (state.playlists.isNotEmpty()) {
            item { SectionHeader("Your playlists") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    items(state.playlists, key = { it.playlist.id }) { playlist ->
                        Column(Modifier.width(140.dp)) {
                            val cover = playlist.items.firstOrNull()
                            if (cover != null) {
                                MediaThumb(cover, Modifier.fillMaxWidth().aspectRatio(1f))
                            } else {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(spacing.cardRadius))
                                        .background(colors.surfaceElevated),
                                )
                            }
                            Text(
                                playlist.playlist.name,
                                style = LocalVybeTypography.current.body,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                            Text(
                                "${playlist.count} items",
                                style = LocalVybeTypography.current.caption,
                                color = colors.textTertiary,
                            )
                        }
                    }
                }
            }
        }

        if (state.folders.isNotEmpty()) {
            item { SectionHeader("Folders") }
            items(state.folders.take(6), key = { it.folderId }) { folder ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFolder(folder.folderId, folder.folderName) }
                        .padding(horizontal = spacing.md, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = colors.accent)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        folder.folderName,
                        style = LocalVybeTypography.current.body,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ContinueCard(entry: MediaWithState, onClick: () -> Unit) {
    val colors = LocalVybeColors.current
    Column(
        Modifier
            .width(180.dp)
            .clickable(onClick = onClick),
    ) {
        MediaThumb(entry.media, Modifier.fillMaxWidth().aspectRatio(16f / 9f), showResumeBar = entry.resumeFraction)
        Text(
            entry.media.title,
            style = LocalVybeTypography.current.body,
            color = colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            "${Fmt.duration(entry.lastPositionMs)} watched",
            style = LocalVybeTypography.current.caption,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun GridCard(item: MediaEntity, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick)) {
        MediaThumb(item, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Text(
            item.title,
            style = LocalVybeTypography.current.body,
            color = LocalVybeColors.current.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}
