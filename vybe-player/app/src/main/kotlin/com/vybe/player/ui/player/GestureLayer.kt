package com.vybe.player.ui.player

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.vybe.player.data.settings.VybeSettings
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Gesture surface for the player.
 *
 * Design decisions that matter for correctness:
 *  - One `pointerInput` block per gesture family, keyed on the settings that affect it, so
 *    toggling a gesture in Settings rebinds immediately instead of requiring a restart.
 *  - Horizontal seek is only claimed after the drag exceeds touch slop *and* is more
 *    horizontal than vertical, so it cannot fight the vertical brightness/volume drags.
 *  - A gesture never fires while controls are locked, except unlock.
 *  - Double-tap zones are computed from real layout bounds, not percentages of the screen
 *    width that ignore system insets.
 */
@Composable
fun GestureLayer(
    settings: VybeSettings,
    locked: Boolean,
    positionMs: Long,
    durationMs: Long,
    brightness: Float,
    volume: Float,
    onSeekPreview: (targetMs: Long, deltaMs: Long) -> Unit,
    onSeekCommit: (targetMs: Long) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDoubleTapLeft: () -> Unit,
    onDoubleTapRight: () -> Unit,
    onDoubleTapCenter: () -> Unit,
    onSingleTap: () -> Unit,
    onZoom: (Float) -> Unit,
    onLongPressStartBoost: () -> Unit,
    onLongPressEndBoost: () -> Unit,
    onFeedback: (FeedbackState) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (locked) {
        // Locked: only unlock is reachable. Nothing else may consume touches.
        Box(modifier.fillMaxSize())
        return
    }

    var accumulatingSeek by remember { mutableStateOf(false) }
    var seekTarget by remember { mutableFloatStateOf(0f) }
    var verticalMode by remember { mutableStateOf(VerticalMode.Idle) }
    var boostActive by remember { mutableStateOf(false) }

    // Long-press speed boost must always release, even if the pointer leaves the surface.
    LaunchedEffect(boostActive) {
        if (boostActive) {
            delay(30_000)
            if (boostActive) { boostActive = false; onLongPressEndBoost() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(settings.doubleTapGesture, settings.gesturesEnabled, durationMs) {
                if (!settings.gesturesEnabled) return@pointerInput
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = { offset ->
                        if (!settings.doubleTapGesture) {
                            onSingleTap()
                            return@detectTapGestures
                        }
                        val third = size.width / 3f
                        when {
                            offset.x < third -> onDoubleTapLeft()
                            offset.x > third * 2 -> onDoubleTapRight()
                            else -> onDoubleTapCenter()
                        }
                    },
                    onLongPress = {
                        if (!settings.longPressSpeed) return@detectTapGestures
                        boostActive = true
                        onLongPressStartBoost()
                    },
                    onPress = {
                        // onPress is the only callback that reliably reports release.
                        tryAwaitRelease()
                        if (boostActive) {
                            boostActive = false
                            onLongPressEndBoost()
                        }
                    },
                )
            }
            .pointerInput(settings.gesturesEnabled, settings.seekGesture, durationMs) {
                if (!settings.gesturesEnabled || !settings.seekGesture || durationMs <= 0) return@pointerInput
                var totalDx = 0f
                detectHorizontalDragGestures(
                    onDragStart = { accumulatingSeek = false; seekTarget = positionMs.toFloat() },
                    onDragEnd = {
                        if (accumulatingSeek) {
                            onSeekCommit(seekTarget.toLong())
                            onFeedback(FeedbackState.Hidden)
                        }
                        accumulatingSeek = false
                    },
                    onDragCancel = { accumulatingSeek = false; onFeedback(FeedbackState.Hidden) },
                    onHorizontalDrag = { change, dragAmount ->
                        totalDx += dragAmount
                        if (!accumulatingSeek && abs(totalDx) > 24.dp.toPx()) {
                            accumulatingSeek = true
                        }
                        if (accumulatingSeek) {
                            change.consume()
                            // Full-width swipe == full duration; sensitivity scales the mapping.
                            val perPx = (durationMs / size.width.toFloat()) * settings.gestureSensitivity
                            seekTarget = (seekTarget + dragAmount * perPx)
                                .coerceIn(0f, durationMs.toFloat())
                            onSeekPreview(seekTarget.toLong(), seekTarget.toLong() - positionMs)
                            onFeedback(FeedbackState.Seeking(seekTarget.toLong(), durationMs))
                        }
                    },
                )
            }
            .pointerInput(settings.gesturesEnabled, settings.volumeGesture, settings.brightnessGesture) {
                if (!settings.gesturesEnabled) return@pointerInput
                var startX = 0f
                detectVerticalDragGestures(
                    onDragStart = { startX = it.x; verticalMode = VerticalMode.Idle },
                    onDragEnd = { verticalMode = VerticalMode.Idle; onFeedback(FeedbackState.Hidden) },
                    onDragCancel = { verticalMode = VerticalMode.Idle; onFeedback(FeedbackState.Hidden) },
                ) { change, dragAmount ->
                    if (verticalMode == VerticalMode.Idle) {
                        val rightSide = startX > size.width / 2f
                        verticalMode = when {
                            rightSide && settings.volumeGesture -> VerticalMode.Volume
                            !rightSide && settings.brightnessGesture -> VerticalMode.Brightness
                            else -> return@detectVerticalDragGestures
                        }
                    }
                    change.consume()
                    val delta = -dragAmount / (size.height * 0.6f) * settings.gestureSensitivity
                    when (verticalMode) {
                        VerticalMode.Volume -> {
                            val next = (volume + delta).coerceIn(0f, 1f)
                            onVolumeChange(next)
                            onFeedback(FeedbackState.Volume(next))
                        }
                        VerticalMode.Brightness -> {
                            val next = (brightness + delta).coerceIn(0.01f, 1f)
                            onBrightnessChange(next)
                            onFeedback(FeedbackState.Brightness(next))
                        }
                        VerticalMode.Idle -> Unit
                    }
                }
            }
            .pointerInput(settings.pinchZoom, settings.gesturesEnabled) {
                if (!settings.gesturesEnabled || !settings.pinchZoom) return@pointerInput
                var zoom = 1f
                detectTransformGestures { _, _, gestureZoom, _ ->
                    zoom = (zoom * gestureZoom).coerceIn(1f, 3f)
                    onZoom(zoom)
                }
            },
    )
}

private enum class VerticalMode { Idle, Volume, Brightness }

/** Transient overlay state; the player renders one of these at a time. */
sealed interface FeedbackState {
    data object Hidden : FeedbackState
    data class Seeking(val targetMs: Long, val durationMs: Long) : FeedbackState
    data class Volume(val level: Float) : FeedbackState
    data class Brightness(val level: Float) : FeedbackState
    data class Speed(val multiplier: Float) : FeedbackState
    data class Zoom(val scale: Float) : FeedbackState
    data object Locked : FeedbackState
}
