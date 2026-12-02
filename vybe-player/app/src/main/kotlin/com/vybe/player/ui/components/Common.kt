package com.vybe.player.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.videoFrameMillis
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeSpacing
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.util.Fmt
import com.vybe.player.data.db.MediaEntity

/** Media thumbnail: the real video frame, decoded by Coil with disk caching. */
@Composable
fun MediaThumb(
    item: MediaEntity,
    modifier: Modifier = Modifier,
    frameMs: Long = 2_000,
    showResumeBar: Float = 0f,
    contentDescriptionOverride: String? = null,
) {
    val colors = LocalVybeColors.current
    val context = androidx.compose.ui.platform.LocalContext.current

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(LocalVybeSpacing.current.cardRadius))
            .background(colors.surfaceElevated),
    ) {
        if (item.isInaccessible) {
            Column(
                Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Outlined.FolderOff, contentDescription = null, tint = colors.textTertiary)
                Text(
                    "Unavailable",
                    style = LocalVybeTypography.current.caption,
                    color = colors.textTertiary,
                )
            }
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(item.uri)
                    .videoFrameMillis(frameMs)
                    .build(),
                contentDescription = contentDescriptionOverride ?: item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = null,
                placeholder = null,
            )
            // Duration badge — real value from the media file, "—" when unknown.
            if (item.durationMs > 0) {
                Text(
                    text = Fmt.duration(item.durationMs),
                    style = LocalVybeTypography.current.caption,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            if (item.isAudio) {
                Icon(
                    imageVector = androidx.compose.material.icons.Icons.Outlined.GraphicEq,
                    contentDescription = "Audio",
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(16.dp),
                )
            }
            if (showResumeBar > 0.01f) {
                LinearProgressIndicator(
                    progress = { showResumeBar.coerceIn(0f, 1f) },
                    color = colors.accent,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LocalVybeSpacing.current.md, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = LocalVybeTypography.current.title,
            color = LocalVybeColors.current.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, color = LocalVybeColors.current.accent)
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    icon: ImageVector = Icons.Outlined.BrokenImage,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = LocalVybeColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(40.dp))
        Text(title, style = LocalVybeTypography.current.title, color = colors.textPrimary)
        Text(
            body,
            style = LocalVybeTypography.current.body,
            color = colors.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)? = null) {
    val colors = LocalVybeColors.current
    Column(
        Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Something went wrong", style = LocalVybeTypography.current.title, color = colors.danger)
        Text(message, style = LocalVybeTypography.current.body, color = colors.textSecondary)
        if (onRetry != null) TextButton(onClick = onRetry) { Text("Try again", color = colors.accent) }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = LocalVybeColors.current.accent)
    }
}

/** Search entry that behaves like a field but reads as a card. */
@Composable
fun SearchPill(query: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalVybeColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(colors.surfaceElevated)
            .clickable(onClick = onClick)
            .semantics { contentDescription = "Search library" }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.textTertiary)
        Box(Modifier.width(12.dp))
        Text(
            text = query.ifEmpty { "Search titles, files, folders" },
            style = LocalVybeTypography.current.body,
            color = if (query.isEmpty()) colors.textTertiary else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Small animated pill used for gesture feedback and transient confirmations. */
@Composable
fun FeedbackPill(text: String, visible: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalVybeColors.current
    val alpha by animateFloatAsState(if (visible) 1f else 0f, label = "feedbackAlpha")
    if (alpha > 0.01f || visible) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colors.scrim.copy(alpha = colors.scrim.alpha * alpha))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(text, color = Color.White, style = LocalVybeTypography.current.body)
        }
    }
}

@Composable
fun MediaRow(item: MediaEntity, onClick: () -> Unit) {
    val colors = LocalVybeColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumb(item, Modifier.width(112.dp).aspectRatio(16f / 9f))
        Box(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title,
                style = LocalVybeTypography.current.body,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    item.folderName.takeIf { it.isNotBlank() },
                    if (item.sizeBytes > 0) Fmt.bytes(item.sizeBytes) else null,
                    if (item.durationMs > 0) Fmt.duration(item.durationMs) else null,
                ).joinToString(" · "),
                style = LocalVybeTypography.current.caption,
                color = colors.textTertiary,
                maxLines = 1,
            )
        }
    }
}
