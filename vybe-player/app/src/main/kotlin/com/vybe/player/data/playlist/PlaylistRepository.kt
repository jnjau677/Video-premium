package com.vybe.player.data.playlist

import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.PlaylistDao
import com.vybe.player.data.db.PlaylistEntity
import com.vybe.player.data.db.PlaylistWithCount
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepository @Inject constructor(private val dao: PlaylistDao) {

    sealed interface Outcome {
        data class Created(val id: Long) : Outcome
        data object Ok : Outcome
        data class Failure(val reason: String) : Outcome
    }

    fun observePlaylists(): Flow<List<PlaylistWithCount>> = dao.observeWithItems()

    fun observeItems(playlistId: Long): Flow<List<MediaEntity>> = dao.observeItems(playlistId)

    suspend fun create(name: String): Outcome {
        val clean = name.trim()
        if (clean.isEmpty()) return Outcome.Failure("Playlist name cannot be empty")
        if (clean.length > MAX_NAME) return Outcome.Failure("Name is too long (max $MAX_NAME)")
        return runCatching {
            Outcome.Created(dao.insert(PlaylistEntity(name = clean)))
        }.getOrElse {
            // Unique index on name: a duplicate is a user error, reported as such.
            Outcome.Failure("A playlist called \"$clean\" already exists")
        }
    }

    suspend fun rename(id: Long, name: String): Outcome {
        val clean = name.trim()
        if (clean.isEmpty()) return Outcome.Failure("Playlist name cannot be empty")
        return runCatching {
            dao.rename(id, clean)
            dao.touch(id)
            Outcome.Ok
        }.getOrElse { Outcome.Failure("Could not rename playlist") }
    }

    suspend fun delete(id: Long): Outcome = runCatching {
        dao.delete(id) // playlist_items cascade
        Outcome.Ok
    }.getOrElse { Outcome.Failure("Could not delete playlist") }

    suspend fun addToPlaylist(playlistId: Long, mediaIds: List<Long>): Outcome {
        if (mediaIds.isEmpty()) return Outcome.Failure("Nothing selected")
        return runCatching {
            mediaIds.forEach { dao.addItem(playlistId, it) }
            Outcome.Ok
        }.getOrElse { Outcome.Failure("Could not add to playlist") }
    }

    suspend fun remove(playlistId: Long, mediaId: Long): Outcome = runCatching {
        dao.removeItem(playlistId, mediaId)
        dao.touch(playlistId)
        Outcome.Ok
    }.getOrElse { Outcome.Failure("Could not remove item") }

    /** Reorder by explicit ids — the UI's drag result is the authority. */
    suspend fun reorder(playlistId: Long, orderedIds: List<Long>): Outcome = runCatching {
        dao.reorder(playlistId, orderedIds)
        Outcome.Ok
    }.getOrElse { Outcome.Failure("Could not save new order") }

    suspend fun move(playlistId: Long, from: Int, to: Int): Outcome {
        val items = dao.items(playlistId)
        if (from !in items.indices) return Outcome.Failure("Invalid position")
        val ids = items.map { it.mediaId }.toMutableList()
        val target = to.coerceIn(0, ids.lastIndex)
        ids.add(target, ids.removeAt(from))
        return reorder(playlistId, ids)
    }

    /**
     * M3U export (the de-facto open playlist format). Only the display name is written —
     * absolute paths are not available under scoped storage and would be a privacy leak
     * anyway, so an import maps by name where possible and reports what it skipped.
     */
    fun exportM3u(name: String, items: List<MediaEntity>): String = buildString {
        appendLine("#EXTM3U")
        appendLine("#PLAYLIST:$name")
        items.forEach { item ->
            appendLine("#EXTINF:${item.durationMs / 1000},${item.title}")
            appendLine(item.displayName)
        }
    }

    suspend fun importM3u(playlistId: Long, content: String, resolve: (String) -> MediaEntity?): ImportResult {
        var imported = 0
        var skipped = 0
        val ids = mutableListOf<Long>()
        content.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .forEach { line ->
                val match = resolve(line.trim())
                if (match != null) {
                    ids += match.id
                    imported++
                } else {
                    skipped++
                }
            }
        if (ids.isNotEmpty()) addToPlaylist(playlistId, ids)
        return ImportResult(imported, skipped)
    }

    data class ImportResult(val imported: Int, val skipped: Int)

    private companion object {
        const val MAX_NAME = 60
    }
}
