package com.premium.videoplayer.ui.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.premium.videoplayer.data.model.Video
import com.premium.videoplayer.ui.theme.PlayerBlack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * ExoPlayer wrapped in an AndroidView. All playback state lives in ExoPlayer itself;
 * Compose only observes it — the native equivalent of the web app's `useVideoPlayer`
 * hook, without a re-render per `timeupdate`.
 *
 * Changing [video] (or [quality]) re-prepares the player. That is the fix for the web
 * app's biggest bug, where the playlist updates the title but the `<video>` element
 * never reloads.
 *
 * @param startPositionMs resume point, applied only when the item changes.
 */
@OptIn(UnstableApi::class)
@Composable
fun PlayerSurface(
    video: Video,
    quality: String?,
    playWhenReady: Boolean,
    speed: Float,
    volume: Float,
    startPositionMs: Long,
    subtitlesOn: Boolean = false,
    modifier: Modifier = Modifier,
    onProgress: (positionMs: Long, durationMs: Long) -> Unit = { _, _ -> },
    onBufferFraction: (Float) -> Unit = {},
    onEnded: () -> Unit = {},
    onError: (String) -> Unit = {},
    playerHolder: (ExoPlayer) -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val player = remember {
        ExoPlayer.Builder(context)
            .setHandleAudioBecomingNoisy(true) // pause when headphones unplug
            .build()
            .apply { repeatMode = Player.REPEAT_MODE_OFF }
    }

    // Fresh lambdas without restarting the player.
    val currentOnProgress by rememberUpdatedState(onProgress)
    val currentOnEnded by rememberUpdatedState(onEnded)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnBuffer by rememberUpdatedState(onBufferFraction)

    DisposableEffect(player) {
        playerHolder(player)

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                reportBuffer(player, currentOnBuffer)
                currentOnProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
                if (playbackState == Player.STATE_ENDED) currentOnEnded()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                reportBuffer(player, currentOnBuffer)
                currentOnProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
            }

            override fun onPlayerError(error: PlaybackException) {
                currentOnError(error.errorCodeName)
            }
        }
        player.addListener(listener)

        // 2 Hz progress ticks while playing — plenty for a scrub bar.
        val ticker = scope.launch {
            while (true) {
                if (player.isPlaying) {
                    currentOnProgress(player.currentPosition, player.duration.coerceAtLeast(0L))
                    reportBuffer(player, currentOnBuffer)
                }
                delay(500)
            }
        }

        onDispose {
            ticker.cancel()
            player.removeListener(listener)
            player.release()
        }
    }

    val sourceUrl = video.sourceFor(quality)?.src ?: video.playableUrl
    LaunchedEffect(video.id, sourceUrl) {
        if (sourceUrl.isNullOrBlank()) {
            currentOnError("No playable source")
            return@LaunchedEffect
        }
        player.setMediaItem(buildMediaItem(sourceUrl, video.subtitles.orEmpty().map { track ->
            SubtitleTrackConfig(track.src, track.label, track.srclang)
        }))
        player.prepare()
        if (startPositionMs > 0) player.seekTo(startPositionMs)
    }

    // Caption on/off, wired to the real text track rather than to UI state only.
    LaunchedEffect(subtitlesOn) {
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesOn)
            .build()
    }

    LaunchedEffect(playWhenReady) { player.playWhenReady = playWhenReady }
    LaunchedEffect(speed) { player.setPlaybackSpeed(speed) }
    LaunchedEffect(volume) { player.volume = volume }

    // Pause when the app leaves the foreground; resuming is the user's decision.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(modifier = modifier.background(PlayerBlack)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false // we draw our own controls
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                }
            },
            update = { view -> view.player = player },
        )
    }
}

/** Minimal projector for the API's subtitle shape, keeps Media3 types out of callers. */
private data class SubtitleTrackConfig(val src: String, val label: String, val lang: String)

private fun buildMediaItem(url: String, subtitles: List<SubtitleTrackConfig>): MediaItem {
    val builder = MediaItem.Builder().setUri(url)
    if (subtitles.isNotEmpty()) {
        builder.setSubtitleConfigurations(
            subtitles.map { track ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(track.src))
                    .setMimeType(
                        if (track.src.contains(".vtt", ignoreCase = true)) MimeTypes.TEXT_VTT
                        else MimeTypes.APPLICATION_SUBRIP
                    )
                    .setLanguage(track.lang)
                    .setLabel(track.label)
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            }
        )
    }
    return builder.build()
}

/** Buffered fraction of the current item, for the buffered track under the seek bar. */
private fun reportBuffer(player: ExoPlayer, sink: (Float) -> Unit) {
    val duration = player.duration
    if (duration <= 0L) return
    val buffered = player.bufferedPosition.coerceAtLeast(0L)
    sink((buffered.toFloat() / duration.toFloat()).coerceIn(0f, 1f))
}
