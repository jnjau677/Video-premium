package com.vybe.player

import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.settings.VybeSettings
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Filtering + sorting is the one piece of library logic every screen depends on, so it is
 * tested directly against the repository's pure query function.
 */
class MediaQueryTest {

    private fun item(
        id: Long,
        title: String,
        folder: String = "f1",
        duration: Long = 60_000,
        size: Long = 1_000,
        favorite: Boolean = false,
        audio: Boolean = false,
        added: Long = id * 1_000,
        name: String = "$title.mp4",
    ) = MediaEntity(
        id = id,
        uri = "content://media/$id",
        folderId = folder,
        folderName = folder,
        displayName = name,
        title = title,
        mimeType = if (audio) "audio/mpeg" else "video/mp4",
        durationMs = duration,
        sizeBytes = size,
        width = 1920,
        height = 1080,
        dateAdded = added,
        dateModified = added,
        isFavorite = favorite,
        isAudio = audio,
    )

    private fun repository(): com.vybe.player.data.media.MediaRepository {
        val ctx = mockk<android.content.Context>(relaxed = true)
        return com.vybe.player.data.media.MediaRepository(
            context = ctx,
            mediaDao = mockk(relaxed = true),
            stateDao = mockk(relaxed = true),
            libraryDao = mockk(relaxed = true),
            scanner = mockk(relaxed = true),
            dispatcher = Dispatchers.Unconfined,
        )
    }

    private val items = listOf(
        item(1, "Alpha", folder = "Movies", favorite = true, duration = 30_000, size = 500),
        item(2, "Beta", folder = "Music", audio = true, duration = 120_000, size = 2_000),
        item(3, "Gamma", folder = "Movies", duration = 90_000, size = 1_000),
        item(4, "delta", folder = "Clips", duration = 5_000, size = 100),
    )

    @Test
    fun `sorts by name ascending case-insensitively`() = runTest {
        val result = repository().applyQuery(
            items,
            VybeSettings(sortField = "NAME", sortAscending = true),
        )
        assertEquals(listOf("Alpha", "Beta", "delta", "Gamma"), result.map { it.title })
    }

    @Test
    fun `sorts by duration and size`() = runTest {
        val repo = repository()
        assertEquals(
            listOf(4L, 1L, 3L, 2L),
            repo.applyQuery(items, VybeSettings(sortField = "DURATION", sortAscending = true)).map { it.id },
        )
        assertEquals(
            listOf(2L, 3L, 1L, 4L),
            repo.applyQuery(items, VybeSettings(sortField = "SIZE")).map { it.id },
        )
    }

    @Test
    fun `search matches title, file name and folder`() = runTest {
        val repo = repository()
        val byTitle = repo.applyQuery(items, VybeSettings(), com.vybe.player.data.media.MediaFilterState(query = "gam"))
        assertEquals(listOf(3L), byTitle.map { it.id })

        val byFolder = repo.applyQuery(items, VybeSettings(), com.vybe.player.data.media.MediaFilterState(query = "movies"))
        assertEquals(setOf(1L, 3L), byFolder.map { it.id }.toSet())

        val byFile = repo.applyQuery(items, VybeSettings(), com.vybe.player.data.media.MediaFilterState(query = "delta.mp4"))
        assertEquals(listOf(4L), byFile.map { it.id })
    }

    @Test
    fun `filters by favorites folder and media type`() = runTest {
        val repo = repository()
        assertEquals(
            listOf(1L),
            repo.applyQuery(items, VybeSettings(), com.vybe.player.data.media.MediaFilterState(onlyFavorites = true)).map { it.id },
        )
        assertEquals(
            setOf(1L, 3L),
            repo.applyQuery(items, VybeSettings(), com.vybe.player.data.media.MediaFilterState(folderIds = setOf("Movies"))).map { it.id }.toSet(),
        )
        val audioOnly = repo.applyQuery(items, VybeSettings(), com.vybe.player.data.media.MediaFilterState(mimePrefix = "audio/"))
        assertEquals(listOf(2L), audioOnly.map { it.id })
    }

    @Test
    fun `inaccessible items are excluded unless explicitly requested`() = runTest {
        val repo = repository()
        val withBroken = items + item(9, "Broken").copy(isInaccessible = true)
        assertEquals(4, repo.applyQuery(withBroken, VybeSettings()).size)
        assertEquals(5, repo.applyQuery(withBroken, VybeSettings(), com.vybe.player.data.media.MediaFilterState(showInaccessible = true)).size)
        assertEquals(
            listOf(9L),
            repo.applyQuery(withBroken, VybeSettings(), com.vybe.player.data.media.MediaFilterState(onlyInaccessible = true, showInaccessible = true)).map { it.id },
        )
    }

    @Test
    fun `combined filters intersect rather than stack loosely`() = runTest {
        val repo = repository()
        val result = repo.applyQuery(
            items,
            VybeSettings(sortField = "NAME", sortAscending = true),
            com.vybe.player.data.media.MediaFilterState(query = "a", folderIds = setOf("Movies"), onlyFavorites = true),
        )
        assertEquals(listOf(1L), result.map { it.id })
    }
}
