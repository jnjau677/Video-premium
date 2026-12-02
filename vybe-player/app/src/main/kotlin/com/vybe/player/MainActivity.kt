package com.vybe.player

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.vybe.player.core.design.VybeTheme
import com.vybe.player.data.settings.SettingsRepository
import com.vybe.player.playback.PlaybackService
import com.vybe.player.playback.PlayerController
import com.vybe.player.ui.components.MiniPlayer
import com.vybe.player.ui.nav.PlayerRoute
import com.vybe.player.ui.nav.VybeNavHost
import com.vybe.player.ui.player.PlayerScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Single activity. Hosts navigation + the persistent mini-player and hands the one
 * shared player to screens. No screen ever constructs its own ExoPlayer.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var playerController: PlayerController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleViewIntent(intent)

        lifecycleScope.launch {
            val settings = settingsRepository.settings.first()
            setContent {
                VybeTheme(mode = settings.themeMode, accent = settings.accent) {
                    VybeRoot(controller = playerController)
                }
            }
        }
    }

    /**
     * Handles `VIEW` intents from other apps safely:
     *  - only content/file URIs whose resolved type is video/* or audio/*,
     *  - never persists a grant from an untrusted sender,
     *  - rejects unparseable/no-type intents instead of crashing.
     */
    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        if (uri.scheme != "content" && uri.scheme != "file") return
        val type = intent.type ?: runCatching { contentResolver.getType(uri) }.getOrNull() ?: return
        if (!type.startsWith("video/") && !type.startsWith("audio/")) return
        externalMediaUri = uri.toString()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    fun setSleepTimer(minutes: Int) {
        startService(
            Intent(this, PlaybackService::class.java)
                .setAction("${PlaybackService.ACTION_SET_SLEEP_TIMER}:$minutes")
        )
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && playerController.state.value.isPlaying) {
            runCatching {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .setAutoEnterEnabled(true)
                        .build()
                )
            }
        }
    }

    companion object {
        /** Set when the app is opened with an external media URI, consumed by the library. */
        @Volatile
        var externalMediaUri: String? = null
    }
}

@Composable
private fun VybeRoot(controller: PlayerController) {
    var route by remember { mutableStateOf<PlayerRoute?>(null) }
    val state by controller.state.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize()) {
        if (route != null) {
            PlayerScreen(
                onBack = { route = null },
                onOpenInfo = { },
                controller = controller,
                onSetSleepTimer = { minutes -> setSleepTimer(minutes) },
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                VybeNavHost(
                    onOpenPlayer = { route = it },
                    miniPlayer = {
                        Box(Modifier.navigationBarsPadding()) {
                            MiniPlayer(
                                state = state,
                                onExpand = {
                                    state.media?.let { media ->
                                        route = PlayerRoute(media.id, controller.queueIds())
                                    }
                                },
                                onPlayPause = controller::playPause,
                                onClose = {
                                    controller.pause()
                                    controller.stopAndReleaseQueue()
                                },
                            )
                        }
                    },
                )
            }
        }
    }
}