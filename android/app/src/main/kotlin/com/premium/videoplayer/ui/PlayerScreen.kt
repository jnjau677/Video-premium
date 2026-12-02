package com.premium.videoplayer.ui

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.util.Rational
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.premium.videoplayer.data.model.Video
import com.premium.videoplayer.ui.components.PlayerOverlay
import com.premium.videoplayer.ui.components.PlayerSurface
import com.premium.videoplayer.ui.theme.Accent
import com.premium.videoplayer.ui.theme.Hairline
import com.premium.videoplayer.ui.theme.Muted
import com.premium.videoplayer.ui.theme.SurfaceElevated
import com.premium.videoplayer.util.TimeFormat

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(viewModel: PlayerViewModel = viewModel()) {
    val state = viewModel.state
    val context = LocalContext.current
    val activity = context.findActivity()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // --- playback state (mirrors page state, not per-frame Compose state) ---
    var isPlaying by rememberSaveable { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferFraction by remember { mutableStateOf(0f) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var volume by remember { mutableStateOf(viewModel.initialVolume()) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var subtitlesOn by rememberSaveable { mutableStateOf(false) }
    var showPlaylist by rememberSaveable { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var playerRef by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }

    val video = state.current
    val effectiveVolume = if (muted) 0f else volume

    // Reset transport state when the item changes.
    LaunchedEffect(video?.id) {
        positionMs = 0L
        durationMs = 0L
        isPlaying = false
        playerError = null
        if (video != null) {
            positionMs = viewModel.resumePositionFor(video.id)
        }
    }

    // Persist the resume point when leaving.
    DisposableEffect(video?.id) {
        val id = video?.id
        onDispose {
            if (id != null) viewModel.savePosition(id, positionMs)
        }
    }

    // Fullscreen = landscape + hidden system bars (native equivalent of the web API).
    DisposableEffect(fullscreen) {
        activity?.requestedOrientation = if (fullscreen) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (fullscreen) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (fullscreen) {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    BackHandler(enabled = fullscreen) { fullscreen = false }

    if (state.isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Accent)
        }
        return
    }

    if (video == null) {
        EmptyState(onRetry = viewModel::load)
        return
    }

    if (isLandscape || fullscreen) {
        // --- immersive player: video only ---
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            PlayerSurface(
                video = video,
                quality = state.selectedQuality,
                playWhenReady = isPlaying,
                speed = viewModel.playbackSpeed,
                volume = effectiveVolume,
                startPositionMs = positionMs,
                subtitlesOn = subtitlesOn,
                modifier = Modifier.fillMaxSize(),
                onProgress = { pos, dur ->
                    positionMs = pos
                    if (dur > 0) durationMs = dur
                },

                onBufferFraction = { bufferFraction = it },
                onEnded = { isPlaying = false; viewModel.onEnded() },
                onError = { playerError = it },
                playerHolder = { playerRef = it },
            )
            PlayerOverlay(
                video = video,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                bufferedFraction = bufferFraction,
                volume = volume,
                muted = muted,
                speed = viewModel.playbackSpeed,
                isFullscreen = true,
                hasSubtitles = !video.subtitles.isNullOrEmpty(),
                subtitlesOn = subtitlesOn,
                qualities = video.qualities,
                selectedQuality = state.selectedQuality,
                onTogglePlayPause = { isPlaying = !isPlaying },
                onSeek = { target ->
                    playerRef?.seekTo(target)
                    positionMs = target
                },
                onToggleMute = { muted = !muted },
                onVolumeChange = { v ->
                    volume = v
                    if (v > 0f) muted = false
                    viewModel.saveVolume(v)
                },
                onSpeedChange = viewModel::setPlaybackSpeed,
                onToggleFullscreen = { fullscreen = false },
                onToggleSubtitles = { subtitlesOn = !subtitlesOn },
                onSelectQuality = viewModel::selectQuality,
                onEnterPip = { activity?.enterPip(isPlaying) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }

    // --- portrait: player on top, details + up-next below ---
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(Color.Black),
        ) {
            PlayerSurface(
                video = video,
                quality = state.selectedQuality,
                playWhenReady = isPlaying,
                speed = viewModel.playbackSpeed,
                volume = effectiveVolume,
                startPositionMs = positionMs,
                subtitlesOn = subtitlesOn,
                modifier = Modifier.fillMaxSize(),
                onProgress = { pos, dur ->
                    positionMs = pos
                    if (dur > 0) durationMs = dur
                },

                onBufferFraction = { bufferFraction = it },
                onEnded = { isPlaying = false; viewModel.onEnded() },
                onError = { playerError = it },
                playerHolder = { playerRef = it },
            )
            PlayerOverlay(
                video = video,
                isPlaying = isPlaying,
                positionMs = positionMs,
                durationMs = durationMs,
                bufferedFraction = bufferFraction,
                volume = volume,
                muted = muted,
                speed = viewModel.playbackSpeed,
                isFullscreen = false,
                hasSubtitles = !video.subtitles.isNullOrEmpty(),
                subtitlesOn = subtitlesOn,
                qualities = video.qualities,
                selectedQuality = state.selectedQuality,
                onTogglePlayPause = { isPlaying = !isPlaying },
                onSeek = { target ->
                    playerRef?.seekTo(target)
                    positionMs = target
                },
                onToggleMute = { muted = !muted },
                onVolumeChange = { v ->
                    volume = v
                    if (v > 0f) muted = false
                    viewModel.saveVolume(v)
                },
                onSpeedChange = viewModel::setPlaybackSpeed,
                onToggleFullscreen = { fullscreen = true },
                onToggleSubtitles = { subtitlesOn = !subtitlesOn },
                onSelectQuality = viewModel::selectQuality,
                onEnterPip = { activity?.enterPip(isPlaying) },
                modifier = Modifier.fillMaxSize(),
            )

            if (playerError != null) {
                ErrorBanner(
                    message = playerError!!,
                    onRetry = {
                        playerError = null
                        isPlaying = true
                    },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        if (state.isOffline) {
            OfflineBanner(onRetry = viewModel::load)
        }

        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${video.views} views · ${video.uploadedAgo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Muted,
                )
                Spacer(Modifier.weight(1f))
                StatChip(icon = { Icon(Icons.Filled.ThumbUp, null, Modifier.size(16.dp), tint = Muted) }, value = video.likes)
                Spacer(Modifier.width(12.dp))
                StatChip(icon = { Icon(Icons.Filled.ThumbDown, null, Modifier.size(16.dp), tint = Muted) }, value = video.dislikes)
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Hairline)

            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SurfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = video.channel.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Accent,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(video.channel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (video.isAudio) "Audio · ${TimeFormat.clock(video.duration)}" else "Video",
                        style = MaterialTheme.typography.bodySmall,
                        color = Muted,
                    )
                }
            }

            Text(
                text = video.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                modifier = Modifier.padding(horizontal = 16.dp),
            )

            Spacer(Modifier.height(20.dp))
            UpNextRow(
                videos = state.videos,
                currentIndex = state.currentIndex,
                onSelect = viewModel::select,
                onSeeAll = { showPlaylist = true },
            )
        }
    }

    if (showPlaylist) {
        ModalBottomSheet(
            onDismissRequest = { showPlaylist = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            UpNextList(
                videos = state.videos,
                currentIndex = state.currentIndex,
                autoplay = viewModel.autoplay,
                onAutoplayChange = viewModel::setAutoplay,
                onSelect = {
                    viewModel.select(it)
                    showPlaylist = false
                },
            )
        }
    }
}

@Composable
private fun UpNextRow(
    videos: List<Video>,
    currentIndex: Int,
    onSelect: (Int) -> Unit,
    onSeeAll: () -> Unit,
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Up next", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onSeeAll) { Text("See all", color = Accent) }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(videos) { index, item ->
                if (index != currentIndex) {
                    UpNextCard(video = item, onClick = { onSelect(index) })
                }
            }
        }
    }
}

@Composable
private fun UpNextCard(video: Video, onClick: () -> Unit) {
    Column(
        Modifier
            .width(180.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Play ${video.title}" },
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceElevated),
        ) {
            AsyncImage(
                model = video.thumbnail.ifBlank { video.poster },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (video.isAudio) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = "Audio",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(16.dp),
                )
            }
            Text(
                text = TimeFormat.clock(video.duration),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = video.title,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = video.channel, style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}

@Composable
private fun UpNextList(
    videos: List<Video>,
    currentIndex: Int,
    autoplay: Boolean,
    onAutoplayChange: (Boolean) -> Unit,
    onSelect: (Int) -> Unit,
) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Up next", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text("Autoplay", style = MaterialTheme.typography.bodySmall, color = Muted)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = autoplay,
                onCheckedChange = onAutoplayChange,
                modifier = Modifier.semantics { contentDescription = "Autoplay next video" },
            )
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn {
            itemsIndexed(videos) { index, item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelect(index) }
                        .background(if (index == currentIndex) SurfaceElevated else Color.Transparent)
                        .padding(8.dp)
                        .semantics { contentDescription = "Play ${item.title}" },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = item.thumbnail.ifBlank { item.poster },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(112.dp)
                            .height(63.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(SurfaceElevated),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${item.channel} · ${item.views} views",
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted,
                        )
                        Text(TimeFormat.clock(item.duration), style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                    if (index == currentIndex) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Now playing", tint = Accent)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatChip(icon: @Composable () -> Unit, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        icon()
        Spacer(Modifier.width(4.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

@Composable
private fun OfflineBanner(onRetry: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(SurfaceElevated)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.WifiOff, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "Backend unreachable — showing the bundled playlist",
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onRetry, modifier = Modifier.semantics { contentDescription = "Retry" }) {
            Icon(Icons.Filled.Refresh, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Color(0xCC7F1D1D))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Playback failed ($message)",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
        )
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text("Retry", color = Color.White) }
    }
}

@Composable
private fun EmptyState(onRetry: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No videos available", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onRetry) { Text("Retry", color = Accent) }
        }
    }
}

// --- helpers -------------------------------------------------------------

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun Activity.enterPip(isPlaying: Boolean): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    return runCatching {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(isPlaying) }
            .build()
        enterPictureInPictureMode(params)
    }.getOrDefault(false)
}
