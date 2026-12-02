package com.vybe.player.ui.nav

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.vybe.player.ui.audio.AudioScreen
import com.vybe.player.ui.home.HomeScreen
import com.vybe.player.ui.library.FolderDetailScreen
import com.vybe.player.ui.library.FoldersScreen
import com.vybe.player.ui.library.LibraryScreen
import com.vybe.player.ui.playlists.PlaylistDetailScreen
import com.vybe.player.ui.playlists.PlaylistsScreen
import com.vybe.player.ui.search.SearchScreen
import com.vybe.player.ui.settings.SettingsScreen

private data class Tab(
    val route: Any,
    val label: String,
    val icon: ImageVector,
)

private val tabs = listOf(
    Tab(HomeRoute, "Home", Icons.Outlined.Home),
    Tab(VideosRoute, "Videos", Icons.Outlined.VideoLibrary),
    Tab(FoldersRoute, "Folders", Icons.Outlined.Folder),
    Tab(PlaylistsRoute, "Playlists", Icons.Outlined.QueueMusic),
    Tab(AudioRoute, "Audio", Icons.Outlined.GraphicEq),
    Tab(SettingsRoute, "Settings", Icons.Outlined.Settings),
)

@Composable
fun VybeNavHost(
    navController: NavHostController = rememberNavController(),
    onOpenPlayer: (PlayerRoute) -> Unit,
    miniPlayer: @Composable () -> Unit,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.route?.contains(tab.route::class.simpleName ?: "") == true
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(tab.route) {
                                // Keep each tab's own state and avoid stacking duplicates.
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(120)) },
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                    onOpenSearch = { navController.navigate(SearchRoute) },
                    onOpenFolder = { id, name -> navController.navigate(FolderDetailRoute(id, name)) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable<VideosRoute> {
                LibraryScreen(
                    isAudio = false,
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                    onOpenSearch = { navController.navigate(SearchRoute) },
                )
            }
            composable<AudioRoute> {
                LibraryScreen(
                    isAudio = true,
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                    onOpenSearch = { navController.navigate(SearchRoute) },
                )
            }
            composable<FoldersRoute> {
                FoldersScreen(
                    onOpenFolder = { id, name -> navController.navigate(FolderDetailRoute(id, name)) },
                )
            }
            composable<FolderDetailRoute> { entry ->
                val route = entry.toRoute<FolderDetailRoute>()
                FolderDetailScreen(
                    folderId = route.folderId,
                    folderName = route.folderName,
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                )
            }
            composable<PlaylistsRoute> {
                PlaylistsScreen(
                    onOpenPlaylist = { id -> navController.navigate(PlaylistDetailRoute(id)) },
                )
            }
            composable<PlaylistDetailRoute> { entry ->
                val route = entry.toRoute<PlaylistDetailRoute>()
                PlaylistDetailScreen(
                    playlistId = route.playlistId,
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                )
            }
            composable<SettingsRoute> {
                SettingsScreen(onOpenVault = { navController.navigate(VaultRoute) })
            }
            composable<VaultRoute> {
                com.vybe.player.ui.vault.VaultScreen(
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                )
            }
            composable<SearchRoute> {
                SearchScreen(
                    onOpenMedia = { mediaId, queue -> onOpenPlayer(PlayerRoute(mediaId, queue)) },
                    onBack = { navController.popBackStack() },
                )
            }
        }
        miniPlayer()
    }
}
