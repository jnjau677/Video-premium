package com.vybe.player.ui.nav

import kotlinx.serialization.Serializable

/**
 * Type-safe routes. Each tab keeps its own back stack (see VybeNavHost), which is what
 * makes "switch section, come back, still scrolled where you were" work.
 */
@Serializable data object HomeRoute
@Serializable data object VideosRoute
@Serializable data object FoldersRoute
@Serializable data object PlaylistsRoute
@Serializable data object AudioRoute
@Serializable data object SettingsRoute
@Serializable data object SearchRoute
@Serializable data object VaultRoute

@Serializable data class FolderDetailRoute(val folderId: String, val folderName: String)
@Serializable data class PlaylistDetailRoute(val playlistId: Long)
@Serializable data class VideoInfoRoute(val mediaId: Long)

/** Player route. `queueIds` is passed explicitly so playback survives process death. */
@Serializable data class PlayerRoute(
    val mediaId: Long,
    val queueIds: List<Long> = emptyList(),
    val startIndex: Int = 0,
    val startPositionMs: Long = 0L,
)

object Routes {
    const val HOME = "home"
    const val VIDEOS = "videos"
    const val FOLDERS = "folders"
    const val PLAYLISTS = "playlists"
    const val AUDIO = "audio"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
}
