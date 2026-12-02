package com.vybe.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeSpacing
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.util.Fmt
import com.vybe.player.playback.PlayerController

/**
 * Persistent mini-player. Reads the shared controller state, so it stays truthful even
 * when playback was changed from the notification or a headset button.
 */
@Composable
fun MiniPlayer(
    state: PlayerController.State,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val media = state.media ?: return
    val colors = LocalVybeColors.current
    val progress = if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surfaceElevated,
        tonalElevation = 3.dp,
    ) {
        Column {
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = colors.accent,
                trackColor = colors.progressTrack,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onExpand)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MediaThumb(media, Modifier.width(72.dp).aspectRatio(16f / 9f))
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        media.title,
                        style = LocalVybeTypography.current.body,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${Fmt.duration(state.positionMs)} / ${Fmt.duration(state.durationMs)}",
                        style = LocalVybeTypography.current.caption,
                        color = colors.textTertiary,
                    )
                }
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.semantics {
                        contentDescription = if (state.isPlaying) "Pause" else "Play"
                    },
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = colors.textPrimary,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.semantics { contentDescription = "Stop playback" },
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, tint = colors.textTertiary)
                }
            }
        }
    }
}
