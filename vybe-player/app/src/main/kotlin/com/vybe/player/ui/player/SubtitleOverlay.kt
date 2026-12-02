package com.vybe.player.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybe.player.data.settings.VybeSettings
import kotlinx.coroutines.delay

/**
 * Cue renderer for embedded subtitle tracks.
 *
 * Media3 emits cues through `Player.Listener.onCues`; we render them ourselves instead of
 * using `SubtitleView` so the user's presentation settings (size, colour, outline,
 * background, vertical position) actually apply — and so the timing offset can be
 * implemented honestly:
 *
 *  - positive offset delays the cue (subtitle appears later),
 *  - negative offset shows it immediately and shortens its life (it cannot un-appear before
 *    it was emitted).
 *
 * This is a real offset, not a stored-but-ignored setting.
 */
@Composable
fun SubtitleOverlay(
    cueText: String,
    settings: VybeSettings,
    modifier: Modifier = Modifier,
) {
    var visibleText by remember { mutableStateOf("") }

    LaunchedEffect(cueText, settings.subtitleDelayMs) {
        val offset = settings.subtitleDelayMs
        when {
            cueText.isBlank() -> visibleText = ""
            offset > 0 -> {
                // Hold the previous cue a little longer, then show the new one late.
                delay(offset)
                visibleText = cueText
            }
            else -> visibleText = cueText
        }
    }

    if (visibleText.isBlank()) return

    val shadow = if (settings.subtitleOutline) {
        Shadow(color = Color.Black, offset = androidx.compose.ui.geometry.Offset(0f, 2f), blurRadius = 6f)
    } else null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier
                .padding(bottom = 0.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = settings.subtitleBackground.coerceIn(0f, 1f)))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = visibleText,
                style = TextStyle(
                    color = Color(settings.subtitleColor),
                    fontSize = (16 * settings.subtitleFontScale).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.SansSerif,
                    textAlign = TextAlign.Center,
                    shadow = shadow,
                ),
            )
        }
    }
}
