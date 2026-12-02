package com.vybe.player.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * A media item discovered on the device.
 *
 * `uri` is the canonical identity (a MediaStore or SAF document URI). We never key on a
 * file path — paths are not stable under scoped storage and are not unique across
 * volumes. Paths are stored only for display.
 */
@Entity(
    tableName = "media_items",
    indices = [
        Index(value = ["uri"], unique = true),
        Index(value = ["isFavorite"]),
        Index(value = ["lastPlayedAt"]),
        Index(value = ["folderId"]),
        Index(value = ["dateModified"]),
        Index(value = ["title"]),
        Index(value = ["isVaulted"]),
    ],
)
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    /** SAF tree/document id, or MediaStore bucket id, used for folder grouping. */
    val folderId: String,
    val folderName: String,
    val displayName: String,
    val title: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val dateAdded: Long,
    val dateModified: Long,
    /** MediaStore bucket id from the system scanner, when known. */
    val mediaStoreId: Long? = null,
    val isAudio: Boolean = false,
    val isFavorite: Boolean = false,
    /** Hidden from the library behind the vault gate. Not an encryption claim. */
    val isVaulted: Boolean = false,
    /** Files the scanner could not stat/read; surfaced, not hidden. */
    val isInaccessible: Boolean = false,
    val inaccessibleReason: String? = null,
    val lastPlayedAt: Long = 0,
    val addedToLibraryAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playback_state",
    foreignKeys = [
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["mediaId"], unique = true), Index(value = ["lastUpdated"])],
)
data class PlaybackStateEntity(
    @PrimaryKey val mediaId: Long,
    val positionMs: Long,
    val durationMs: Long,
    /** 0f..1f — stored so lists can draw a resume bar without joining. */
    val completedFraction: Float,
    val completed: Boolean,
    val lastUpdated: Long,
)

@Entity(
    tableName = "playlists",
    indices = [Index(value = ["name"], unique = true), Index(value = ["updatedAt"])],
)
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["mediaId"]), Index(value = ["playlistId", "position"])],
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaId: Long,
    val position: Int,
)

@Entity(
    tableName = "excluded_folders",
    indices = [Index(value = ["treeUri"], unique = true)],
)
data class ExcludedFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** SAF tree URI string, or "mediastore:<bucketId>" for system-scanned folders. */
    val treeUri: String,
    val displayName: String,
    val excludedAt: Long = System.currentTimeMillis(),
)

// --- projection models (read-only, assembled with @Relation) -----------------

data class MediaWithState(
    @Embedded val media: MediaEntity,
    @Relation(parentColumn = "id", entityColumn = "mediaId")
    val state: PlaybackStateEntity?,
) {
    val resumeFraction: Float get() = state?.completedFraction ?: 0f
    val isCompleted: Boolean get() = state?.completed == true
    val lastPositionMs: Long get() = state?.positionMs ?: 0L
}

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistItemEntity::class,
            parentColumn = "playlistId",
            entityColumn = "mediaId",
        ),
    )
    val items: List<MediaEntity>,
) {
    val count: Int get() = items.size
    /** Artwork from the first item that has a thumbnail source. */
    val coverUri: String? get() = items.firstOrNull()?.uri
}
