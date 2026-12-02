package com.vybe.player.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

enum class SortField { NAME, DATE_ADDED, DATE_MODIFIED, DURATION, SIZE, LAST_PLAYED }

data class MediaFilter(
    val query: String = "",
    val folderIds: Set<String> = emptySet(),
    val onlyFavorites: Boolean = false,
    val onlyUnwatched: Boolean = false,
    val onlyCompleted: Boolean = false,
    val mimePrefix: String? = null, // "video/" or "audio/"
)

@Dao
interface MediaDao {

    @Query("SELECT * FROM media_items WHERE isVaulted = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id")
    fun observeById(id: Long): Flow<MediaEntity?>

    @Query("SELECT * FROM media_items WHERE id = :id")
    suspend fun getById(id: Long): MediaEntity?

    @Query("SELECT * FROM media_items WHERE uri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaEntity?

    @Query("SELECT * FROM media_items")
    suspend fun getAll(): List<MediaEntity>

    @Upsert
    suspend fun upsertAll(items: List<MediaEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: MediaEntity): Long

    @Update
    suspend fun update(item: MediaEntity)

    @Query("DELETE FROM media_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM media_items")
    suspend fun deleteAll()

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE media_items SET title = :title WHERE id = :id")
    suspend fun setTitle(id: Long, title: String)

    /** Home: continue watching — in progress, most recent first, excluding finished. */
    @Query(
        """
        SELECT m.*, s.* FROM media_items m
        INNER JOIN playback_state s ON s.mediaId = m.id
        WHERE s.completed = 0 AND s.positionMs > 15000 AND m.isAudio = 0 AND m.isVaulted = 0
        ORDER BY s.lastUpdated DESC LIMIT :limit
        """
    )
    fun observeContinueWatching(limit: Int = 12): Flow<List<MediaWithState>>

    @Query(
        """
        SELECT m.*, s.* FROM media_items m
        INNER JOIN playback_state s ON s.mediaId = m.id
        WHERE m.isVaulted = 0
        ORDER BY s.lastUpdated DESC LIMIT :limit
        """
    )
    fun observeRecentlyPlayed(limit: Int = 20): Flow<List<MediaWithState>>

    @Query(
        """
        SELECT COUNT(s.mediaId) FROM playback_state s
        INNER JOIN media_items m ON m.id = s.mediaId WHERE m.isAudio = :isAudio
        """
    )
    fun observePlayedCount(isAudio: Boolean): Flow<Int>

    /**
     * "Recently added" is real data: rows ordered by the media file's own dateAdded.
     * Nothing is synthesised or ranked.
     */
    @Query("SELECT * FROM media_items WHERE isAudio = 0 AND isVaulted = 0 ORDER BY dateAdded DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 AND isVaulted = 0 ORDER BY dateModified DESC")
    fun observeFavorites(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE isAudio = :isAudio AND isVaulted = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeByType(isAudio: Boolean): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE isInaccessible = 1")
    fun observeInaccessible(): Flow<List<MediaEntity>>

    @Query("SELECT DISTINCT folderId, folderName FROM media_items WHERE isVaulted = 0")
    fun observeFolders(): Flow<List<FolderRow>>

    @Query("SELECT * FROM media_items WHERE isVaulted = 1 ORDER BY title COLLATE NOCASE")
    fun observeVaulted(): Flow<List<MediaEntity>>

    @Query("UPDATE media_items SET isVaulted = :vaulted WHERE id IN (:ids)")
    suspend fun setVaulted(ids: List<Long>, vaulted: Boolean)

    @Query("SELECT DISTINCT folderId, folderName FROM media_items WHERE isAudio = :isAudio AND isVaulted = 0")
    fun observeFoldersByType(isAudio: Boolean): Flow<List<FolderRow>>
}

data class FolderRow(val folderId: String, val folderName: String)

@Dao
interface PlaybackStateDao {

    @Query("SELECT * FROM playback_state WHERE mediaId = :mediaId")
    suspend fun get(mediaId: Long): PlaybackStateEntity?

    @Query("SELECT * FROM playback_state WHERE mediaId = :mediaId")
    fun observe(mediaId: Long): Flow<PlaybackStateEntity?>

    @Upsert
    suspend fun upsert(state: PlaybackStateEntity)

    @Query("DELETE FROM playback_state WHERE mediaId = :mediaId")
    suspend fun clear(mediaId: Long)

    @Query("SELECT * FROM playback_state ORDER BY lastUpdated DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<PlaybackStateEntity>>
}

@Dao
interface PlaylistDao {

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observeWithItems(): Flow<List<PlaylistWithCount>>

    @Query("SELECT * FROM playlists WHERE id = :id")
    suspend fun get(id: Long): PlaylistEntity?

    @Insert
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun items(playlistId: Long): List<PlaylistItemEntity>

    @Transaction
    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN playlist_items pi ON pi.mediaId = m.id
        WHERE pi.playlistId = :playlistId ORDER BY pi.position ASC
        """
    )
    fun observeItems(playlistId: Long): Flow<List<MediaEntity>>

    @Transaction
    suspend fun addItem(playlistId: Long, mediaId: Long) {
        val existing = items(playlistId)
        if (existing.any { it.mediaId == mediaId }) return
        insertItem(PlaylistItemEntity(playlistId, mediaId, existing.size))
        touch(playlistId)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: PlaylistItemEntity)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removeItem(playlistId: Long, mediaId: Long)

    /** Persist a full reorder atomically; positions are renumbered 0..n-1. */
    @Transaction
    suspend fun reorder(playlistId: Long, orderedMediaIds: List<Long>) {
        clearItems(playlistId)
        orderedMediaIds.forEachIndexed { index, mediaId ->
            insertItem(PlaylistItemEntity(playlistId, mediaId, index))
        }
        touch(playlistId)
    }

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun clearItems(playlistId: Long)

    @Query("UPDATE playlists SET updatedAt = :now WHERE id = :playlistId")
    suspend fun touch(playlistId: Long, now: Long = System.currentTimeMillis())
}

@Dao
interface LibraryDao {

    @Query("SELECT * FROM excluded_folders ORDER BY displayName")
    fun observeExcluded(): Flow<List<ExcludedFolderEntity>>

    @Query("SELECT * FROM excluded_folders")
    suspend fun excluded(): List<ExcludedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun exclude(folder: ExcludedFolderEntity)

    @Query("DELETE FROM excluded_folders WHERE treeUri = :treeUri")
    suspend fun include(treeUri: String)
}
