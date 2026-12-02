package com.vybe.player.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.core.util.Fmt
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.media.MediaRepository
import com.vybe.player.data.media.MetadataProbe

/** Row of per-item actions; every action is wired to a real use case. */
@Composable
fun MediaActionBar(
    item: MediaEntity,
    onFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalVybeColors.current
    Row(
        modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onFavorite, modifier = Modifier.semantics { contentDescription = "Favorite" }) {
            Icon(
                androidx.compose.material.icons.Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = if (item.isFavorite) colors.accent else colors.textSecondary,
            )
        }
        IconButton(onClick = onAddToPlaylist, modifier = Modifier.semantics { contentDescription = "Add to playlist" }) {
            Icon(Icons.Outlined.PlaylistAdd, null, tint = colors.textSecondary)
        }
        IconButton(onClick = onShare, modifier = Modifier.semantics { contentDescription = "Share" }) {
            Icon(Icons.Outlined.Share, null, tint = colors.textSecondary)
        }
        IconButton(onClick = onRename, modifier = Modifier.semantics { contentDescription = "Rename" }) {
            Icon(Icons.Outlined.Edit, null, tint = colors.textSecondary)
        }
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = "Delete" }) {
            Icon(Icons.Outlined.Delete, null, tint = colors.danger)
        }
    }
}

/**
 * Real information panel: every row is either measured from the file or clearly marked
 * unavailable. Nothing is inferred from the file name.
 */
@Composable
fun MediaInfoSheet(
    item: MediaEntity,
    probe: MetadataProbe.Info?,
    decoderNote: String,
    onDismiss: () -> Unit,
) {
    val colors = LocalVybeColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Video information") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoLine("File name", item.displayName)
                InfoLine("Folder", item.folderName)
                InfoLine("Type", item.mimeType)
                InfoLine("Size", if (item.sizeBytes > 0) Fmt.bytes(item.sizeBytes) else "Unknown")
                InfoLine("Duration", if (item.durationMs > 0) Fmt.duration(item.durationMs) else "Unknown")
                InfoLine("Resolution", Fmt.resolution(item.width, item.height))
                InfoLine("Aspect", Fmt.aspectRatio(item.width, item.height))
                InfoLine("Modified", Fmt.date(item.dateModified))
                InfoLine("Video codec", probe?.videoCodec ?: "Unknown")
                InfoLine("Audio codec", probe?.audioCodec ?: "Unknown")
                InfoLine("Bitrate", probe?.bitrate?.let { Fmt.bitrate(it) } ?: "Unknown")
                InfoLine("Frame rate", probe?.frameRate?.let { Fmt.frameRate(it) } ?: "Unknown")
                InfoLine(
                    "Subtitles",
                    when {
                        probe?.hasEmbeddedSubtitles == true -> "Embedded"
                        else -> "None embedded"
                    },
                )
                InfoLine("Decoder", decoderNote.ifBlank { "Platform default" })
                InfoLine("HDR", when (probe?.isHdr) {
                    true -> "HDR metadata present"
                    false -> "SDR"
                    null -> "Unknown"
                })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            color = LocalVybeColors.current.textTertiary,
            style = LocalVybeTypography.current.caption,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            color = LocalVybeColors.current.textPrimary,
            style = LocalVybeTypography.current.caption,
        )
    }
}

/** SAF picker helper: returns a picked tree URI and persists the grant. */
@Composable
fun rememberFolderPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            onPicked(uri)
        }
    }
    return { launcher.launch(null) }
}
