package com.vybe.player

import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.db.PlaylistDao
import com.vybe.player.data.db.PlaylistEntity
import com.vybe.player.data.db.PlaylistItemEntity
import com.vybe.player.data.playlist.PlaylistRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistLogicTest {

    private val media = (1L..5L).map { id ->
        MediaEntity(
            id = id,
            uri = "content://media/$id",
            folderId = "f",
            folderName = "f",
            displayName = "file$id.mp4",
            title = "Title $id",
            mimeType = "video/mp4",
            durationMs = id * 10_000,
            sizeBytes = id * 100,
            width = 0, height = 0,
            dateAdded = id, dateModified = id,
        )
    }

    @Test
    fun `move renumbers positions contiguously`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        coEvery { dao.items(1) } returns listOf(1L, 2L, 3L, 4L).mapIndexed { index, id ->
            PlaylistItemEntity(1, id, index)
        }
        val captured = slot<List<Long>>()
        coEvery { dao.reorder(1, capture(captured)) } returns Unit

        PlaylistRepository(dao).move(playlistId = 1, from = 0, to = 2)

        assertEquals(listOf(2L, 3L, 1L, 4L), captured.captured)
    }

    @Test
    fun `move clamps an out-of-range destination instead of throwing`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        coEvery { dao.items(1) } returns listOf(1L, 2L).mapIndexed { i, id -> PlaylistItemEntity(1, id, i) }
        val captured = slot<List<Long>>()
        coEvery { dao.reorder(1, capture(captured)) } returns Unit

        PlaylistRepository(dao).move(1, from = 0, to = 99)
        assertEquals(listOf(2L, 1L), captured.captured)

        val result = PlaylistRepository(dao).move(1, from = 7, to = 0)
        assertTrue(result is PlaylistRepository.Outcome.Failure)
    }

    @Test
    fun `duplicate playlist name is reported not swallowed`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        coEvery { dao.insert(any()) } throws IllegalStateException("UNIQUE constraint failed")
        val result = PlaylistRepository(dao).create("Watch later")
        assertTrue(result is PlaylistRepository.Outcome.Failure)
        assertTrue((result as PlaylistRepository.Outcome.Failure).reason.contains("already exists"))
    }

    @Test
    fun `blank and overlong names are rejected before touching the database`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        val repo = PlaylistRepository(dao)
        assertTrue(repo.create("   ") is PlaylistRepository.Outcome.Failure)
        assertTrue(repo.create("x".repeat(61)) is PlaylistRepository.Outcome.Failure)
        coVerify(exactly = 0) { dao.insert(any()) }
    }

    @Test
    fun `m3u export is parseable and imports resolve by file name`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        val repo = PlaylistRepository(dao)
        val exported = repo.exportM3u("Roadtrip", media.take(3))

        assertTrue(exported.startsWith("#EXTM3U"))
        assertTrue(exported.contains("#PLAYLIST:Roadtrip"))
        assertTrue(exported.contains("#EXTINF:10,Title 1"))
        assertTrue(exported.contains("file1.mp4"))

        val added = slot<List<Long>>()
        coEvery { dao.addItem(any(), any()) } returns Unit
        coEvery { dao.items(9) } returns emptyList()
        val result = repo.importM3u(9, exported) { name ->
            media.firstOrNull { it.displayName == name }
        }
        assertEquals(3, result.imported)
        assertEquals(0, result.skipped)
    }

    @Test
    fun `m3u import reports unresolved entries instead of silently dropping them`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        coEvery { dao.items(1) } returns emptyList()
        val repo = PlaylistRepository(dao)
        val result = repo.importM3u(1, "file1.mp4\nmissing.mp4\n") { name ->
            media.firstOrNull { it.displayName == name }
        }
        assertEquals(1, result.imported)
        assertEquals(1, result.skipped)
    }

    @Test
    fun `playlist names are trimmed`() = runTest {
        val dao = mockk<PlaylistDao>(relaxed = true)
        val captured = slot<PlaylistEntity>()
        coEvery { dao.insert(capture(captured)) } returns 5L
        val result = PlaylistRepository(dao).create("  Chill  ")
        assertTrue(result is PlaylistRepository.Outcome.Created)
        assertEquals("Chill", captured.captured.name)
    }
}
