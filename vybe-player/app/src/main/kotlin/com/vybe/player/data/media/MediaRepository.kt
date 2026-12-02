package com.vybe.player.data.media

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import com.vybe.player.data.db.FolderRow
import com.vybe.player.data.db.LibraryDao
import com.vybe.player.data.db.MediaDao
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.MediaWithState
import com.vybe.player.data.db.ExcludedFolderEntity
import com.vybe.player.data.db.PlaybackStateDao
import com.vybe.player.data.settings.VybeSettings
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Library use-cases. UI talks to this, never to DAOs or the scanner directly.
 *
 * All filtering/sorting happens here so the same logic is unit-tested once and every
 * screen (grid, list, search, folders) behaves identically.
 */
@Singleton
class MediaRepository @Inject constructor(
    private val context: Context,
    private val mediaDao: MediaDao,
    private val stateDao: PlaybackStateDao,
    private val libraryDao: LibraryDao,
    private val scanner: MediaScanner,
    @com.vybe.player.di.IoDispatcher private val dispatcher: CoroutineDispatcher,
) {

    data class ScanSummary(
        val found: Int,
        val added: Int,
        val updated: Int,
        val inaccessible: Int,
        val errors: List<String>,
        val durationMs: Long,
    )

    fun observeVideos(): Flow<List<MediaEntity>> = mediaDao.observeByType(isAudio = false)
    fun observeAudio(): Flow<List<MediaEntity>> = mediaDao.observeByType(isAudio = true)
    fun observeFavorites(): Flow<List<MediaEntity>> = mediaDao.observeFavorites()
    fun observeContinueWatching(limit: Int = 12): Flow<List<MediaWithState>> =
        mediaDao.observeContinueWatching(limit)
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<MediaWithState>> =
        mediaDao.observeRecentlyPlayed(limit)
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<MediaEntity>> =
        mediaDao.observeRecentlyAdded(limit)
    fun observeFolders(): Flow<List<FolderRow>> = mediaDao.observeFolders()
    fun observeInaccessible(): Flow<List<MediaEntity>> = mediaDao.observeInaccessible()
    fun observeAll(): Flow<List<MediaEntity>> = mediaDao.observeAll()
    fun observeVaulted(): Flow<List<MediaEntity>> = mediaDao.observeVaulted()

    suspend fun setVaulted(ids: List<Long>, vaulted: Boolean) = withContext(dispatcher) {
        if (ids.isNotEmpty()) mediaDao.setVaulted(ids, vaulted)
    }

    suspend fun getById(id: Long): MediaEntity? = mediaDao.getById(id)
    fun observeById(id: Long): Flow<MediaEntity?> = mediaDao.observeById(id)

    fun observeExcluded(): Flow<List<ExcludedFolderEntity>> = libraryDao.observeExcluded()

    /**
     * Applies filter + sort in memory. The dataset is a personal media library (hundreds
     * to low thousands of rows), so this is cheaper than maintaining N SQL variants and
     * guarantees the same ordering everywhere. It runs off the main thread in callers.
     */
    fun applyQuery(
        items: List<MediaEntity>,
        settings: VybeSettings,
        filter: MediaFilterState = MediaFilterState(),
        states: Map<Long, com.vybe.player.data.db.PlaybackStateEntity> = emptyMap(),
    ): List<MediaEntity> {
        val q = filter.query.trim()
        val filtered = items.asSequence()
            .filter { item ->
                q.isEmpty() || item.title.contains(q, true) ||
                    item.displayName.contains(q, true) ||
                    item.folderName.contains(q, true)
            }
            .filter { if (filter.onlyFavorites) it.isFavorite else true }
            .filter { if (filter.onlyInaccessible) it.isInaccessible else !it.isInaccessible || filter.showInaccessible }
            .filter { item ->
                when {
                    filter.folderIds.isEmpty() -> true
                    else -> item.folderId in filter.folderIds
                }
            }
            .filter { item ->
                val state = states[item.id]
                when {
                    filter.onlyWatched -> state?.completed == true
                    filter.onlyUnwatched -> state?.completed != true
                    else -> true
                }
            }
            .filter { item ->
                val mime = filter.mimePrefix ?: return@filter true
                item.mimeType.startsWith(mime, true)
            }
            .toList()

        val comparator: Comparator<MediaEntity> = when (settings.sortField) {
            "NAME" -> compareBy { it.title.lowercase() }
            "DURATION" -> compareBy { it.durationMs }
            "SIZE" -> compareBy { it.sizeBytes }
            "LAST_PLAYED" -> compareBy { it.lastPlayedAt }
            "DATE_MODIFIED" -> compareBy { it.dateModified }
            else -> compareBy { it.dateAdded }
        }
        return if (settings.sortAscending) filtered.sortedWith(comparator)
        else filtered.sortedWith(comparator.reversed())
    }

    /** Incremental refresh: only touches rows whose signature changed, never wipes history. */
    suspend fun refresh(
        safTrees: List<Uri>,
        onProgress: (Int) -> Unit = {},
    ): ScanSummary = withContext(dispatcher) {
        val started = System.currentTimeMillis()
        val excluded = libraryDao.excluded().map { it.treeUri }.toSet()
        val scan = scanner.scan(safTrees, excluded, onProgress)

        val existing = mediaDao.getAll().associateBy { it.uri }
        val toUpsert = mutableListOf<MediaEntity>()
        var added = 0
        var updated = 0

        for (candidate in scan.items) {
            val prior = existing[candidate.uri]
            if (prior == null) {
                toUpsert += candidate
                added++
            } else {
                // Signature: size + modified time + title/folder. Cheap and stable.
                val changed = prior.sizeBytes != candidate.sizeBytes ||
                    prior.dateModified != candidate.dateModified ||
                    prior.folderName != candidate.folderName ||
                    prior.isInaccessible != candidate.isInaccessible
                if (changed) {
                    toUpsert += candidate.copy(
                        id = prior.id,
                        isFavorite = prior.isFavorite,
                        lastPlayedAt = prior.lastPlayedAt,
                        addedToLibraryAt = prior.addedToLibraryAt,
                    )
                    updated++
                }
            }
        }

        // Remove rows whose underlying file disappeared — but keep playlists/history rows
        // for files that are merely inaccessible, so a permission blip doesn't lose data.
        val seenUris = scan.items.map { it.uri }.toSet()
        val staleIds = existing.values
            .filter { it.uri !in seenUris && !it.isInaccessible }
            .filter { !it.uri.startsWith("content://com.android.providers.media.documents") || scan.scannedMediaStore }
            .map { it.id }

        if (toUpsert.isNotEmpty()) mediaDao.upsertAll(toUpsert)
        if (staleIds.isNotEmpty()) runCatching { mediaDao.deleteByIds(staleIds) }

        ScanSummary(
            found = scan.items.size,
            added = added,
            updated = updated,
            inaccessible = scan.inaccessible,
            errors = scan.errors,
            durationMs = System.currentTimeMillis() - started,
        )
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = withContext(dispatcher) {
        mediaDao.setFavorite(id, favorite)
    }

    suspend fun toggleFavorite(id: Long) = withContext(dispatcher) {
        val item = mediaDao.getById(id) ?: return@withContext
        mediaDao.setFavorite(id, !item.isFavorite)
    }

    // --- destructive operations -------------------------------------------------

    /**
     * Deletes through MediaStore (own files, no permission needed on API 30+) or via the
     * SAF DocumentsProvider. Returns a result the UI must show; never silent.
     */
    suspend fun delete(item: MediaEntity): DeleteResult = withContext(dispatcher) {
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            ?: return@withContext DeleteResult.Failure("Malformed URI")
        try {
            when {
                item.uri.startsWith("content://media/") -> {
                    val rows = context.contentResolver.delete(uri, null, null)
                    if (rows > 0) {
                        mediaDao.deleteByIds(listOf(item.id))
                        DeleteResult.Success
                    } else {
                        DeleteResult.Failure("The system denied deletion (RecoverableSecurityException)")
                    }
                }
                item.uri.startsWith("content://com.android.externalstorage") ||
                    item.uri.contains("documents") -> {
                    val deleted = DocumentsContract.deleteDocument(context.contentResolver, uri)
                    if (deleted) {
                        mediaDao.deleteByIds(listOf(item.id))
                        DeleteResult.Success
                    } else {
                        DeleteResult.Failure("Document provider refused deletion")
                    }
                }
                else -> DeleteResult.Failure("Unsupported source for deletion")
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Delete denied", e)
            DeleteResult.Failure("Permission denied — re-grant folder access and retry")
        } catch (e: Exception) {
            Log.w(TAG, "Delete failed", e)
            DeleteResult.Failure(e.message ?: "Delete failed")
        }
    }

    suspend fun rename(item: MediaEntity, newName: String): RenameResult = withContext(dispatcher) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@withContext RenameResult.Failure("Name cannot be empty")
        if (trimmed.contains('/') || trimmed.contains('\u0000')) {
            return@withContext RenameResult.Failure("Invalid characters in name")
        }
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull()
            ?: return@withContext RenameResult.Failure("Malformed URI")
        try {
            if (item.uri.startsWith("content://media/")) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, trimmed)
                }
                val rows = context.contentResolver.update(uri, values, null, null)
                if (rows == 0) return@withContext RenameResult.Failure("Rename not permitted by the system")
                val newTitle = trimmed.substringBeforeLast('.')
                mediaDao.update(item.copy(displayName = trimmed, title = newTitle))
                RenameResult.Success(newTitle)
            } else {
                val renamed = DocumentsContract.renameDocument(context.contentResolver, uri, trimmed)
                if (renamed == null) return@withContext RenameResult.Failure("Document provider refused rename")
                val newTitle = trimmed.substringBeforeLast('.')
                mediaDao.update(item.copy(uri = renamed.toString(), displayName = trimmed, title = newTitle))
                RenameResult.Success(newTitle)
            }
        } catch (e: SecurityException) {
            RenameResult.Failure("Permission denied for rename")
        } catch (e: Exception) {
            RenameResult.Failure(e.message ?: "Rename failed")
        }
    }

    /** Share via the system chooser; the receiving app gets a temporary read grant. */
    fun shareIntent(item: MediaEntity): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Multi-select share: ACTION_SEND_MULTIPLE, capped to avoid TransactionTooLarge. */
    fun shareManyIntent(items: List<MediaEntity>): Intent? {
        if (items.isEmpty()) return null
        val capped = items.take(MAX_SHARE_ITEMS)
        val uris = ArrayList(capped.map { Uri.parse(it.uri) })
        return Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = if (capped.all { it.isAudio }) "audio/*" else "video/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun excludeFolder(folderId: String, folderName: String) = withContext(dispatcher) {
        libraryDao.exclude(ExcludedFolderEntity(treeUri = folderId, displayName = folderName))
    }

    suspend fun includeFolder(folderId: String) = withContext(dispatcher) {
        libraryDao.include(folderId)
    }

    suspend fun persistedPermissions(): List<Uri> = withContext(dispatcher) {
        context.contentResolver.persistedUriPermissions
            .filter { it.isReadPermission }
            .map { it.uri }
    }

    suspend fun sortWith(settings: VybeSettings): List<MediaEntity> = withContext(dispatcher) {
        applyQuery(mediaDao.getAll(), settings)
    }

    sealed interface DeleteResult {
        data object Success : DeleteResult
        data class Failure(val reason: String) : DeleteResult
    }

    sealed interface RenameResult {
        data class Success(val newTitle: String) : RenameResult
        data class Failure(val reason: String) : RenameResult
    }

    private companion object {
        const val TAG = "MediaRepository"
        const val MAX_SHARE_ITEMS = 100
    }
}

/** Cross-screen library filter, owned by the library view model. */
data class MediaFilterState(
    val query: String = "",
    val folderIds: Set<String> = emptySet(),
    val onlyFavorites: Boolean = false,
    val onlyWatched: Boolean = false,
    val onlyUnwatched: Boolean = false,
    val onlyInaccessible: Boolean = false,
    val showInaccessible: Boolean = false,
    val mimePrefix: String? = null,
)
