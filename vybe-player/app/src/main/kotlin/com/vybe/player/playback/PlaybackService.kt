package com.vybe.player.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.vybe.player.MainActivity
import com.vybe.player.core.util.SinglePlayer
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Hosts the MediaSession that owns the single ExoPlayer. This is what gives VYBE:
 *  - playback that survives the UI (background audio),
 *  - the media notification and lock-screen controls,
 *  - Bluetooth/headset transport buttons,
 *  - Android Auto / Wear browse surfaces.
 *
 * The UI never starts this service directly; `MediaSession` + the player entry point do.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var singlePlayer: SinglePlayer

    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val player: ExoPlayer = singlePlayer.player

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(SessionCommand(COMMAND_SLEEP_TIMER, android.os.Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: android.os.Bundle,
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == COMMAND_SLEEP_TIMER) {
                    val minutes = args.getInt(ARG_SLEEP_MINUTES, 0)
                    sleepTimer(minutes)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
            }
        }

        session = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(callback)
            .build()

        // The service never crashes on a bad file: the error reaches the UI through
        // PlayerController's error state.
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                android.util.Log.w("PlaybackService", "Playback error: ${error.errorCodeName}")
            }
        })
    }

    private var sleepTimerHandle: Runnable? = null

    /** Real sleep timer: pauses the player after N minutes, or cancels when minutes == 0. */
    fun sleepTimer(minutes: Int) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        sleepTimerHandle?.let { handler.removeCallbacks(it) }
        if (minutes <= 0) {
            sleepTimerHandle = null
            return
        }
        val r = Runnable {
            singlePlayer.player.pause()
            sleepTimerHandle = null
        }
        sleepTimerHandle = r
        handler.postDelayed(r, minutes * 60_000L)
    }

    /** Intent-driven sleep timer (from the player UI). Intents are the only entry point. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.action?.let { action ->
            if (action.startsWith(ACTION_SET_SLEEP_TIMER)) {
                val minutes = action.substringAfterLast(':').toIntOrNull() ?: 0
                sleepTimer(minutes)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * Foreground policy: keep the service alive only while something is actually playing
     * or prepared. Returning false lets the system reclaim it, which is what prevents a
     * permanent notification for a paused, abandoned session.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = singlePlayer.player
        if (!player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        sleepTimerHandle?.let { android.os.Handler(android.os.Looper.getMainLooper()).removeCallbacks(it) }
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    companion object {
        const val COMMAND_SLEEP_TIMER = "com.vybe.player.SLEEP_TIMER"
        const val ARG_SLEEP_MINUTES = "minutes"
        const val ACTION_SET_SLEEP_TIMER = "com.vybe.player.SET_SLEEP"
    }
}
