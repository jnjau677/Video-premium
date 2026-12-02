package com.vybe.player.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.util.Rational
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.util.Fmt
import com.vybe.player.data.settings.AspectMode
import com.vybe.player.data.settings.VybeSettings
import kotlinx.coroutines.delay

/**
 * Full-screen immersive player.
 *
 * The surface itself is Media3's `PlayerView` in an `AndroidView` (hardware secure
 * rendering, correct HDR/tonemapping, no extra frame copies). Everything overlaying it is
 * Compose, which owns visibility, gestures and chrome.
 */
@Composable
fun PlayerScreen(
    onBack: () -> Unit,
    onOpenInfo: () -> Unit = {},
    controller: com.vybe.player.playback.PlayerController,
    onSetSleepTimer: (Int) -> Unit = {},
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val player = remember { controller.player }

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(settings.lockOnStart) }
    var feedback by remember { mutableStateOf<FeedbackState>(FeedbackState.Hidden) }
    // Initialise from the saved system brightness rather than an invented 50%.
    var brightness by remember {
        mutableFloatStateOf(
            runCatching {
                AndroidSettings.System.getInt(context.contentResolver, AndroidSettings.System.SCREEN_BRIGHTNESS) / 255f
            }.getOrDefault(0.6f)
        )
    }
    var zoom by remember { mutableFloatStateOf(1f) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showAspectMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    val info by viewModel.info.collectAsStateWithLifecycle()
    var seekPreviewMs by remember { mutableLongStateOf(-1L) }

    LaunchedEffect(Unit) { viewModel.prepareIfNeeded() }

    // ---- orientation, insets, keep-screen-on -------------------------------------
    DisposableEffect(settings.orientation, isLandscape) {
        activity?.requestedOrientation = when (settings.orientation) {
            com.vybe.player.data.settings.OrientationBehavior.ForceLandscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            com.vybe.player.data.settings.OrientationBehavior.ForcePortrait -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            com.vybe.player.data.settings.OrientationBehavior.Auto ->
                if (isLandscape) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window?.attributes = window?.attributes?.apply { screenBrightness = brightness }
        onDispose {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.window?.attributes = activity?.window?.attributes?.apply {
                screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            viewModel.persist()
        }
    }

    LaunchedEffect(brightness) {
        activity?.window?.attributes = activity?.window?.attributes?.apply { screenBrightness = brightness }
    }

    // ---- chrome auto-hide --------------------------------------------------------
    LaunchedEffect(controlsVisible, playback.isPlaying, locked) {
        if (!controlsVisible || !playback.isPlaying || locked) return@LaunchedEffect
        delay(4_000)
        controlsVisible = false
    }

    // Persist progress periodically so history is accurate without a write per frame.
    LaunchedEffect(playback.positionMs) {
        if (playback.positionMs % 5_000 < 600) viewModel.persist()
    }

    BackHandler {
        if (locked) { locked = false } else { viewModel.onLeavePlayer(settings.backgroundPlayback); onBack() }
    }

    val media = playback.media
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = when (playback.aspect) {
                            AspectMode.Fill -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectMode.Stretch -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                            AspectMode.Crop -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                        this.player = player
                    }
                },
                update = { view ->
                    view.resizeMode = when (playback.aspect) {
                        AspectMode.Fill, AspectMode.Stretch -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectMode.Crop -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (zoom > 1f) Modifier.scale(zoom) else Modifier),
            )
        }

        // Audio-only presentation: no black rectangle pretending to be video.
        if (media?.isAudio == true) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(96.dp),
                )
                Text(media.title, color = Color.White, style = LocalVybeTypography.current.title)
            }
        }

        GestureLayer(
            settings = settings,
            locked = locked,
            positionMs = playback.positionMs,
            durationMs = playback.durationMs,
            brightness = brightness,
            volume = (context.getSystemService(AudioManager::class.java)?.let { am ->
                am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            } ?: 0.5f),
            onSeekPreview = { target, _ -> seekPreviewMs = target },
            onSeekCommit = { target ->
                viewModel.seekTo(target)
                seekPreviewMs = -1L
            },
            onBrightnessChange = { brightness = it },
            onVolumeChange = { level ->
                val am = context.getSystemService(AudioManager::class.java)
                am?.let {
                    val max = it.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    it.setStreamVolume(AudioManager.STREAM_MUSIC, (level * max).toInt(), 0)
                }
            },
            onDoubleTapLeft = { viewModel.seekBy(-settings.seekIntervalSec * 1000L); feedback = FeedbackState.Seeking(0, 0) },
            onDoubleTapRight = { viewModel.seekBy(settings.seekIntervalSec * 1000L); feedback = FeedbackState.Seeking(0, 0) },
            onDoubleTapCenter = { viewModel.playPause() },
            onSingleTap = { controlsVisible = !controlsVisible },
            onZoom = { zoom = it; feedback = FeedbackState.Zoom(it) },
            onLongPressStartBoost = {
                viewModel.setSpeed(settings.longPressSpeedMultiplier)
                feedback = FeedbackState.Speed(settings.longPressSpeedMultiplier)
            },
            onLongPressEndBoost = {
                viewModel.setSpeed(settings.defaultSpeed)
                feedback = FeedbackState.Hidden
            },
            onFeedback = { feedback = it },
        )

        // ---- transient feedback -------------------------------------------------
        when (val f = feedback) {
            is FeedbackState.Seeking -> FeedbackPillText(
                if (seekPreviewMs >= 0) "${Fmt.duration(seekPreviewMs)} / ${Fmt.duration(playback.durationMs)}"
                else "±${settings.seekIntervalSec}s",
                Modifier.align(Alignment.Center),
            )
            is FeedbackState.Volume -> FeedbackPillText("Volume ${(f.level * 100).toInt()}%", Modifier.align(Alignment.Center))
            is FeedbackState.Brightness -> FeedbackPillText("Brightness ${(f.level * 100).toInt()}%", Modifier.align(Alignment.Center))
            is FeedbackState.Speed -> FeedbackPillText("${f.multiplier}× speed", Modifier.align(Alignment.Center))
            is FeedbackState.Zoom -> FeedbackPillText("${"%.1f".format(f.scale)}× zoom", Modifier.align(Alignment.Center))
            else -> Unit
        }

        SubtitleOverlay(
            cueText = playback.cueText,
            settings = settings,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (100 * settings.subtitlePosition).dp),
        )

        if (playback.isBuffering) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center).size(48.dp),
            )
        }

        // ---- error + recovery ----------------------------------------------------
        playback.error?.let { error ->
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 120.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE61A1A1D))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "Playback failed (${error.codeName})",
                    color = Color.White,
                    style = LocalVybeTypography.current.body,
                )
                Text(
                    error.message.take(160),
                    color = Color.White.copy(alpha = 0.7f),
                    style = LocalVybeTypography.current.caption,
                )
                if (error.recoverable) {
                    TextButton(onClick = viewModel::retry) { Text("Retry", color = Color.White) }
                }
            }
        }

        // ---- locked indicator ----------------------------------------------------
        AnimatedVisibility(visible = locked, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(24.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(8.dp)
                    .semantics { contentDescription = "Controls locked. Tap to unlock." }
                    .clickable(onClick = { locked = false }),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color.White)
            }
        }

        // ---- chrome --------------------------------------------------------------
        AnimatedVisibility(
            visible = controlsVisible && !locked,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(Modifier.fillMaxSize()) {
                // top scrim
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                        .align(Alignment.TopCenter),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { viewModel.onLeavePlayer(settings.backgroundPlayback); onBack() },
                        modifier = Modifier.semantics { contentDescription = "Close player" },
                    ) { Text("✕", color = Color.White) }
                    Text(
                        media?.title ?: "",
                        color = Color.White,
                        style = LocalVybeTypography.current.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { locked = true },
                        modifier = Modifier.semantics { contentDescription = "Lock controls" },
                    ) { Icon(Icons.Filled.LockOpen, contentDescription = null, tint = Color.White) }
                }

                // bottom chrome
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    SeekBarRow(
                        positionMs = if (seekPreviewMs >= 0) seekPreviewMs else playback.positionMs,
                        durationMs = playback.durationMs,
                        bufferedMs = playback.bufferedMs,
                        onSeek = { viewModel.seekTo(it) },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = viewModel::playPause,
                            modifier = Modifier.semantics {
                                contentDescription = if (playback.isPlaying) "Pause" else "Play"
                            },
                        ) {
                            Icon(
                                if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.seekBy(-settings.seekIntervalSec * 1000L)
                                feedback = FeedbackState.Seeking(playback.positionMs, playback.durationMs)
                            },
                            modifier = Modifier.semantics { contentDescription = "Rewind ${settings.seekIntervalSec} seconds" },
                        ) { Icon(Icons.Outlined.FastRewind, null, tint = Color.White) }
                        IconButton(
                            onClick = {
                                viewModel.seekBy(settings.seekIntervalSec * 1000L)
                                feedback = FeedbackState.Seeking(playback.positionMs, playback.durationMs)
                            },
                            modifier = Modifier.semantics { contentDescription = "Forward ${settings.seekIntervalSec} seconds" },
                        ) { Icon(Icons.Outlined.FastForward, null, tint = Color.White) }

                        Text(
                            "${Fmt.duration(playback.positionMs)} / ${Fmt.duration(playback.durationMs)}",
                            color = Color.White,
                            style = LocalVybeTypography.current.caption,
                        )
                        Spacer(Modifier.weight(1f))

                        // speed
                        Box {
                            IconButton(
                                onClick = { showSpeedMenu = true },
                                modifier = Modifier.semantics { contentDescription = "Playback speed ${playback.speed}×" },
                            ) { Icon(Icons.Outlined.Speed, null, tint = Color.White) }
                            DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                                VybeSettings.SPEEDS.forEach { speed ->
                                    DropdownMenuItem(
                                        text = { Text("${speed}×") },
                                        onClick = { viewModel.setSpeed(speed); showSpeedMenu = false },
                                        trailingIcon = { if (speed == playback.speed) Text("✓") },
                                    )
                                }
                            }
                        }
                        // subtitles
                        Box {
                            IconButton(
                                onClick = { showSubtitleMenu = true },
                                modifier = Modifier.semantics { contentDescription = "Subtitles" },
                            ) { Icon(Icons.Outlined.ClosedCaption, null, tint = Color.White) }
                            DropdownMenu(expanded = showSubtitleMenu, onDismissRequest = { showSubtitleMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Off") },
                                    onClick = { viewModel.selectText(null); showSubtitleMenu = false },
                                    trailingIcon = {
                                        if (playback.tracks.selectedTextId == null) Text("✓")
                                    },
                                )
                                playback.tracks.text.forEach { track ->
                                    DropdownMenuItem(
                                        text = { Text(track.label) },
                                        onClick = { viewModel.selectText(track.id); showSubtitleMenu = false },
                                        trailingIcon = { if (track.isSelected) Text("✓") },
                                    )
                                }
                            }
                        }
                        // audio
                        Box {
                            IconButton(
                                onClick = { showAudioMenu = true },
                                modifier = Modifier.semantics { contentDescription = "Audio track" },
                            ) { Icon(Icons.Outlined.VolumeUp, null, tint = Color.White) }
                            DropdownMenu(expanded = showAudioMenu, onDismissRequest = { showAudioMenu = false }) {
                                if (playback.tracks.audio.isEmpty()) {
                                    DropdownMenuItem(text = { Text("No alternate tracks") }, onClick = { showAudioMenu = false })
                                }
                                playback.tracks.audio.forEach { track ->
                                    DropdownMenuItem(
                                        text = { Text(track.label) },
                                        onClick = { viewModel.selectAudio(track.id); showAudioMenu = false },
                                        trailingIcon = { if (track.isSelected) Text("✓") },
                                    )
                                }
                            }
                        }
                        // aspect
                        Box {
                            IconButton(
                                onClick = { showAspectMenu = true },
                                modifier = Modifier.semantics { contentDescription = "Aspect ratio" },
                            ) { Icon(Icons.Outlined.AspectRatio, null, tint = Color.White) }
                            DropdownMenu(expanded = showAspectMenu, onDismissRequest = { showAspectMenu = false }) {
                                AspectMode.entries.forEach { mode ->
                                    DropdownMenuItem(
                                        text = { Text(mode.name) },
                                        onClick = { viewModel.setAspect(mode); showAspectMenu = false },
                                        trailingIcon = { if (mode == playback.aspect) Text("✓") },
                                    )
                                }
                            }
                        }
                        // queue
                        IconButton(
                            onClick = { showQueue = !showQueue },
                            modifier = Modifier.semantics { contentDescription = "Playback queue" },
                        ) { Icon(Icons.Outlined.PlaylistPlay, null, tint = Color.White) }
                        // sleep timer
                        Box {
                            IconButton(
                                onClick = { showSleepMenu = true },
                                modifier = Modifier.semantics { contentDescription = "Sleep timer" },
                            ) { Icon(Icons.Outlined.Bedtime, null, tint = Color.White) }
                            DropdownMenu(expanded = showSleepMenu, onDismissRequest = { showSleepMenu = false }) {
                                listOf(15, 30, 45, 60).forEach { minutes ->
                                    DropdownMenuItem(
                                        text = { Text("$minutes min") },
                                        onClick = {
                                            onSetSleepTimer(minutes)
                                            showSleepMenu = false
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Off") },
                                    onClick = {
                                        onSetSleepTimer(0)
                                        showSleepMenu = false
                                    },
                                )
                            }
                        }
                        IconButton(
                            onClick = { showInfo = true },
                            modifier = Modifier.semantics { contentDescription = "Video information" },
                        ) { Icon(Icons.Outlined.Info, null, tint = Color.White) }
                        IconButton(
                            onClick = { showAddToPlaylist = true },
                            modifier = Modifier.semantics { contentDescription = "Add to playlist" },
                        ) { Icon(Icons.Outlined.PlaylistAdd, null, tint = Color.White) }
                        IconButton(
                            onClick = { activity?.enterPip(playback.isPlaying) },
                            modifier = Modifier.semantics { contentDescription = "Picture-in-picture" },
                        ) { Icon(Icons.Outlined.PictureInPictureAlt, null, tint = Color.White) }
                        IconButton(
                            onClick = {
                                fullscreenToggle(activity, isLandscape)
                            },
                            modifier = Modifier.semantics { contentDescription = "Toggle fullscreen" },
                        ) {
                            Icon(
                                if (isLandscape) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                                null,
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }

        if (showQueue) {
            QueueSheet(
                queue = queue,
                currentId = media?.id,
                onSelect = { item ->
                    viewModel.playQueueItem(item.id)
                    showQueue = false
                },
                onDismiss = { showQueue = false },
            )
        }

        if (showInfo && media != null) {
            com.vybe.player.ui.components.MediaInfoSheet(
                item = media,
                probe = info?.probe,
                decoderNote = info?.decoderNote ?: "",
                onDismiss = { showInfo = false },
            )
        }

        if (showAddToPlaylist && media != null) {
            com.vybe.player.ui.playlists.AddToPlaylistSheet(
                mediaId = media.id,
                onDismiss = { showAddToPlaylist = false },
            )
        }

        notice?.let {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xE62A2A2E))
                    .padding(12.dp),
            ) {
                Text(it, color = Color.White, style = LocalVybeTypography.current.body)
            }
            LaunchedEffect(it) { delay(3_000); viewModel.consumeNotice() }
        }
    }
}

@Composable
private fun FeedbackPillText(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Text(text, color = Color.White, style = LocalVybeTypography.current.body)
    }
}

@Composable
private fun SeekBarRow(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onSeek: (Long) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }
    val max = durationMs.coerceAtLeast(1L).toFloat()
    val value = if (dragging) dragValue else positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat()

    Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.Center) {
        // buffered track
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.25f)),
        ) {
            if (durationMs > 0) {
                Box(
                    Modifier
                        .fillMaxWidth((bufferedMs.toFloat() / max).coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(Color.White.copy(alpha = 0.5f)),
                )
            }
        }
        Slider(
            value = value,
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = {
                onSeek(dragValue.toLong())
                dragging = false
            },
            valueRange = 0f..max,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Seek bar" },
        )
    }
}

@Composable
private fun QueueSheet(
    queue: List<com.vybe.player.data.db.MediaEntity>,
    currentId: Long?,
    onSelect: (com.vybe.player.data.db.MediaEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(16.dp)) {
            Text("Queue", style = LocalVybeTypography.current.title)
            queue.forEach { item ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clickable { onSelect(item) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        item.title,
                        color = if (item.id == currentId) MaterialTheme.colorScheme.primary else Color.White,
                        style = LocalVybeTypography.current.body,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(Fmt.duration(item.durationMs), style = LocalVybeTypography.current.caption, color = Color.White.copy(alpha = 0.6f))
                }
            }
        }
    }
}

// --- helpers ------------------------------------------------------------------

private fun fullscreenToggle(activity: Activity?, isLandscape: Boolean) {
    activity?.requestedOrientation = if (isLandscape) {
        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    } else {
        ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
}

private fun android.content.Context.findActivity(): Activity? {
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
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(isPlaying)
            }
            .build()
        enterPictureInPictureMode(params)
    }.getOrDefault(false)
}

private fun Modifier.scale(scale: Float): Modifier =
    this.then(androidx.compose.ui.draw.scale(scale))
