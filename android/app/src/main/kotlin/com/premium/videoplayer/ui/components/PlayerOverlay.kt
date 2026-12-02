package com.premium.videoplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.premium.videoplayer.data.model.Video
import com.premium.videoplayer.ui.theme.Accent
import com.premium.videoplayer.util.TimeFormat

/**
 * Custom transport controls drawn over the video — deliberately not PlayerView's
 * controller, so the look matches the web app and every control can be labelled for
 * TalkBack (the web version has ~30 unlabelled icon buttons).
 */
@Composable
fun PlayerOverlay(
    video: Video,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    bufferedFraction: Float,
    volume: Float,
    muted: Boolean,
    speed: Float,
    isFullscreen: Boolean,
    hasSubtitles: Boolean,
    subtitlesOn: Boolean,
    qualities: List<String>,
    selectedQuality: String?,
    onTogglePlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onSelectQuality: (String?) -> Unit,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectiveDuration = if (durationMs > 0) durationMs else video.duration * 1000L

    Box(modifier = modifier.fillMaxWidth()) {
        // Bottom scrim so the controls stay legible on any frame.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Center: skip back 10 / play / skip forward 10
        if (video.isAudio) {
            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(96.dp),
                )
            }
        }

        Row(
            Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            IconButton(
                onClick = { onSeek((positionMs - 10_000).coerceAtLeast(0L)) },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .semantics { contentDescription = "Back 10 seconds" },
            ) {
                Icon(
                    imageVector = Icons.Filled.FastRewind,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }

            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .semantics { contentDescription = if (isPlaying) "Pause" else "Play" },
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp),
                )
            }

            IconButton(
                onClick = {
                    onSeek((positionMs + 10_000).coerceAtMost(effectiveDuration.coerceAtLeast(1L)))
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .semantics { contentDescription = "Forward 10 seconds" },
            ) {
                Icon(
                    imageVector = Icons.Filled.FastForward,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            SeekBar(
                positionMs = positionMs,
                durationMs = effectiveDuration,
                bufferedFraction = bufferedFraction,
                onSeek = onSeek,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.semantics {
                        contentDescription = if (isPlaying) "Pause" else "Play"
                    },
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }

                Text(
                    text = "${TimeFormat.clockMillis(positionMs)} / ${TimeFormat.clockMillis(effectiveDuration)}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )

                Spacer(Modifier.width(8.dp))

                VolumeControl(
                    volume = volume,
                    muted = muted,
                    onToggleMute = onToggleMute,
                    onVolumeChange = onVolumeChange,
                )

                Spacer(Modifier.weight(1f))

                SpeedMenu(speed = speed, onSpeedChange = onSpeedChange)

                if (hasSubtitles) {
                    IconButton(
                        onClick = onToggleSubtitles,
                        modifier = Modifier.semantics {
                            contentDescription = if (subtitlesOn) "Hide subtitles" else "Show subtitles"
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Subtitles,
                            contentDescription = null,
                            tint = if (subtitlesOn) Accent else Color.White,
                        )
                    }
                }

                if (qualities.size > 1) {
                    QualityMenu(
                        qualities = qualities,
                        selected = selectedQuality,
                        onSelect = onSelectQuality,
                    )
                }

                IconButton(
                    onClick = onEnterPip,
                    modifier = Modifier.semantics { contentDescription = "Play in picture-in-picture" },
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureInPictureAlt,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.semantics {
                        contentDescription = if (isFullscreen) "Exit full screen" else "Enter full screen"
                    },
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun VolumeControl(
    volume: Float,
    muted: Boolean,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onToggleMute,
            modifier = Modifier.semantics { contentDescription = if (muted) "Unmute" else "Mute" },
        ) {
            Icon(
                imageVector = if (muted || volume == 0f) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                contentDescription = null,
                tint = Color.White,
            )
        }
        // Always visible on touch — the web version hides it behind a hover state,
        // which makes it unreachable on phones.
        Slider(
            value = if (muted) 0f else volume,
            onValueChange = onVolumeChange,
            modifier = Modifier
                .width(96.dp)
                .semantics { contentDescription = "Volume" },
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
            ),
        )
    }
}

@Composable
private fun SpeedMenu(speed: Float, onSpeedChange: (Float) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.semantics { contentDescription = "Playback speed, ${speed}x" },
        ) {
            Text(
                text = "${speed}x",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            speeds.forEach { rate ->
                DropdownMenuItem(
                    text = { Text("${rate}x") },
                    onClick = {
                        onSpeedChange(rate)
                        expanded = false
                    },
                    trailingIcon = {
                        if (rate == speed) Text("✓", color = Accent)
                    },
                )
            }
        }
    }
}

@Composable
private fun QualityMenu(
    qualities: List<String>,
    selected: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.semantics {
                contentDescription = "Video quality, ${selected ?: "Auto"}"
            },
        ) {
            Text(
                text = selected ?: "Auto",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Auto") },
                onClick = { onSelect(null); expanded = false },
            )
            qualities.forEach { quality ->
                DropdownMenuItem(
                    text = { Text(quality) },
                    onClick = { onSelect(quality); expanded = false },
                    trailingIcon = { if (quality == selected) Text("✓", color = Accent) },
                )
            }
        }
    }
}

@Composable
private fun SeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedFraction: Float,
    onSeek: (Long) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }

    val max = durationMs.coerceAtLeast(1L).toFloat()
    val clamped = positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat()
    val value = if (dragging) dragValue else clamped
    val fraction = (value / max).coerceIn(0f, 1f)
    val buffered = bufferedFraction.coerceIn(0f, 1f)

    Slider(
        value = value,
        onValueChange = {
            dragging = true
            dragValue = it
        },
        onValueChangeFinished = {
            onSeek(dragValue.toLong())
            dragging = false
        },
        valueRange = 0f..max,
        modifier = Modifier.semantics { contentDescription = "Seek bar" },
        colors = SliderDefaults.colors(
            thumbColor = Accent,
            activeTrackColor = Accent,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
        ),
        // Buffered range shown as an explicit track behind the slider.
        track = { _ ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(buffered)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.45f))
                )
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .background(Accent)
                )
            }
        },
    )
}
