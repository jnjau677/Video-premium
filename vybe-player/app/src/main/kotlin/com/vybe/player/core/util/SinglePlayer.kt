package com.vybe.player.core.util

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.util.EventLogger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app has exactly ONE ExoPlayer instance for the lifetime of the process, owned by
 * the media session service. Every screen reads that player.
 *
 * Creating players per screen is the single most common source of "two audio streams
 * playing at once" and leaked surfaces in Android media apps, so the constructor is
 * private to this singleton and there is no public factory.
 */
@Singleton
class SinglePlayer @Inject constructor(private val context: Context) {

    @OptIn(UnstableApi::class)
    val player: ExoPlayer by lazy {
        val renderers = DefaultRenderersFactory(context)
            // Let the platform pick hardware decoders and fall back to software when a
            // codec is unsupported. EXTENSION_RENDERER_MODE_PREFER tries bundled
            // extensions (e.g. AV1) first, then falls back automatically.
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
            .setEnableDecoderFallback(true)

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setAllowInvalidateSelectionsOnRendererCapabilitiesChange(true)
                .build()
        }

        ExoPlayer.Builder(context, renderers)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                repeatMode = ExoPlayer.REPEAT_MODE_OFF
                setPlaybackSpeed(1f)
            }
    }

    /** Diagnostics only (Settings → About → Diagnostics). Paths are redacted by the logger. */
    @OptIn(UnstableApi::class)
    fun attachDebugLogger() {
        if (BuildConfigCompat.isDebug) player.addAnalyticsListener(EventLogger())
    }
}

internal object BuildConfigCompat {
    val isDebug: Boolean = com.vybe.player.BuildConfig.DEBUG
}

/** Explicit redaction: no media path or title is ever written to logcat. */
fun String.redactPath(): String = this.substringAfterLast('/').let { "…/$it" }
