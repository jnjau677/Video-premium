package com.vybe.player.data.media

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.vybe.player.data.db.MediaEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Discovers playable media from two legitimate sources only:
 *
 *  1. MediaStore (system scanner) — requires READ_MEDIA_VIDEO/AUDIO.
 *  2. SAF trees the user explicitly picked — requires a persisted URI grant.
 *
 * Deliberately no `MANAGE_EXTERNAL_STORAGE` and no raw filesystem walks: both break
 * scoped storage guarantees and get apps removed from Play.
 */
@Singleton
class MediaScanner @Inject constructor(
    private val context: Context,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    data class Result(
        val items: List<MediaEntity>,
        val inaccessible: Int,
        val errors: List<String>,
        val scannedMediaStore: Boolean,
        val scannedSafTrees: Int,
    )

    private val videoExtensions = setOf(
        "mp4", "mkv", "webm", "m4v", "mov", "avi", "3gp", "ts", "m2ts", "flv", "wmv",
        "mpg", "mpeg", "ogv",
    )
    private val audioExtensions = setOf(
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav", "wma", "mka", "amr",
    )

    suspend fun scan(
        safTrees: List<Uri>,
        excludedTreeIds: Set<String>,
        onProgress: (found: Int) -> Unit = {},
    ): Result = withContext(dispatcher) {
        val errors = mutableListOf<String>()
        val items = mutableListOf<MediaEntity>()
        var inaccessible = 0
        var scannedStore = false

        // --- MediaStore ---
        runCatching {
            val video = queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, isAudio = false)
            val audio = queryMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, isAudio = true)
            items += video + audio
            scannedStore = true
            onProgress(items.size)
        }.onFailure { e ->
            // A missing grant is normal on first run; anything else is reported to the user.
            if (e !is SecurityException) errors += "MediaStore: ${e.message ?: "scan failed"}"
            else errors += "Media access not granted — system library skipped"
            Log.w(TAG, "MediaStore scan failed", e)
        }

        // --- SAF trees ---
        var trees = 0
        for (tree in safTrees) {
            if (tree.toString() in excludedTreeIds) continue
            runCatching {
                val root = DocumentFile.fromTreeUri(context, tree)
                if (root == null || !root.canRead()) {
                    inaccessible++
                    errors += "Folder not readable: ${tree.lastPathSegment ?: tree}"
                    return@runCatching
                }
                trees++
                collectFromTree(
                    root = root,
                    folderId = tree.toString(),
                    folderName = root.name ?: "Selected folder",
                    out = items,
                    onInaccessible = { inaccessible++ },
                    onFound = { onProgress(items.size) },
                    excludedTreeIds = excludedTreeIds,
                )
            }.onFailure { e ->
                errors += "Folder failed: ${e.message ?: "unknown"}"
                Log.w(TAG, "SAF scan failed for $tree", e)
            }
            ensureActive()
        }

        val deduped = items
            .filter { it.uri.isNotBlank() }
            .distinctBy { it.uri }

        Result(
            items = deduped,
            inaccessible = inaccessible,
            errors = errors.distinct().take(5),
            scannedMediaStore = scannedStore,
            scannedSafTrees = trees,
        )
    }

    private fun queryMediaStore(collection: Uri, isAudio: Boolean): List<MediaEntity> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.TITLE,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        )
        val selection = "${MediaStore.MediaColumns.SIZE} > 0"
        val out = mutableListOf<MediaEntity>()
        context.contentResolver.query(
            collection, projection, selection, null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val titleCol = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
            val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
            val durCol = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)
            val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
            val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
            val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
            val addedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
            val modifiedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
            val bucketCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol) ?: "Unknown"
                val mime = cursor.getString(mimeCol)
                    ?: MimeTypeMap.getSingleton()
                        .getMimeTypeFromExtension(displayName.substringAfterLast('.', "").lowercase())
                    ?: if (isAudio) "audio/*" else "video/*"
                val uri = ContentUris.withAppendedId(collection, id)
                val bucketId = if (bucketCol >= 0) cursor.getString(bucketCol) else null
                val bucketName = if (bucketNameCol >= 0) cursor.getString(bucketNameCol) else null

                out += MediaEntity(
                    uri = uri.toString(),
                    folderId = "mediastore:${bucketId ?: "root"}",
                    folderName = bucketName ?: "Device",
                    displayName = displayName,
                    title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.'),
                    mimeType = mime,
                    durationMs = if (durCol >= 0) cursor.getLong(durCol) else 0L,
                    sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L,
                    width = if (widthCol >= 0) cursor.getInt(widthCol) else 0,
                    height = if (heightCol >= 0) cursor.getInt(heightCol) else 0,
                    dateAdded = if (addedCol >= 0) cursor.getLong(addedCol) * 1000L else 0L,
                    dateModified = if (modifiedCol >= 0) cursor.getLong(modifiedCol) * 1000L else 0L,
                    mediaStoreId = id,
                    isAudio = isAudio,
                )
            }
        }
        return out
    }

    private fun collectFromTree(
        root: DocumentFile,
        folderId: String,
        folderName: String,
        out: MutableList<MediaEntity>,
        onInaccessible: () -> Unit,
        onFound: (Int) -> Unit,
        excludedTreeIds: Set<String>,
        depth: Int = 0,
    ) {
        // Depth cap protects against pathological trees and keeps the scan bounded.
        if (depth > MAX_DEPTH) return
        val children = runCatching { root.listFiles() }.getOrElse {
            onInaccessible()
            return
        }
        for (child in children) {
            if (child.uri.toString() in excludedTreeIds) continue
            if (child.isDirectory) {
                collectFromTree(child, child.uri.toString(), child.name ?: folderName, out, onInaccessible, onFound, excludedTreeIds, depth + 1)
                continue
            }
            if (!child.isFile) continue
            val name = child.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            val isVideo = ext in videoExtensions
            val isAudio = ext in audioExtensions
            if (!isVideo && !isAudio) continue

            val type = child.type
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: if (isAudio) "audio/*" else "video/*"
            // Guard against providers that report a type we cannot play.
            if (!type.startsWith("video/") && !type.startsWith("audio/")) continue

            val size = runCatching { child.length() }.getOrDefault(0L)
            val modified = runCatching { child.lastModified() }.getOrDefault(0L)
            if (!child.canRead()) {
                out += MediaEntity(
                    uri = child.uri.toString(),
                    folderId = folderId,
                    folderName = folderName,
                    displayName = name,
                    title = name.substringBeforeLast('.'),
                    mimeType = type,
                    durationMs = 0,
                    sizeBytes = size,
                    width = 0,
                    height = 0,
                    dateAdded = modified,
                    dateModified = modified,
                    isAudio = isAudio,
                    isInaccessible = true,
                    inaccessibleReason = "Document provider denied read access",
                )
                onInaccessible()
                continue
            }
            out += MediaEntity(
                uri = child.uri.toString(),
                folderId = folderId,
                folderName = folderName,
                displayName = name,
                title = name.substringBeforeLast('.'),
                mimeType = type,
                durationMs = 0, // filled by MetadataProbe on demand, not guessed
                sizeBytes = size,
                width = 0,
                height = 0,
                dateAdded = modified,
                dateModified = modified,
                isAudio = isAudio,
            )
            onFound(out.size)
        }
    }

    private companion object {
        const val TAG = "MediaScanner"
        const val MAX_DEPTH = 24
    }
}
