package com.vybe.player.core.design

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * VYBE design tokens. One source of truth — screens never hardcode colours.
 *
 * AMOLED black is the default surface (#000000) so OLED pixels switch off; the
 * "dim" variant uses a near-black card layer so cards are still separable.
 */

@Immutable
data class VybeColors(
    val isAmoled: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val scrim: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val outline: Color,
    val progressTrack: Color,
    val bufferedTrack: Color,
)

val AmoledColors = VybeColors(
    isAmoled = true,
    background = Color.Black,
    surface = Color(0xFF0A0A0B),
    surfaceElevated = Color(0xFF141416),
    scrim = Color(0xE6000000),
    textPrimary = Color(0xFFF7F7F8),
    textSecondary = Color(0xFFA9A9B2),
    textTertiary = Color(0xFF6E6E78),
    accent = Color(0xFF7C5CFF),
    onAccent = Color.White,
    danger = Color(0xFFFF5C5C),
    outline = Color(0xFF232327),
    progressTrack = Color(0x33FFFFFF),
    bufferedTrack = Color(0x59FFFFFF),
)

val DimColors = AmoledColors.copy(
    background = Color(0xFF131316),
    surface = Color(0xFF1A1A1F),
    surfaceElevated = Color(0xFF232329),
)

val LightColors = VybeColors(
    isAmoled = false,
    background = Color(0xFFFDFDFE),
    surface = Color(0xFFF4F4F6),
    surfaceElevated = Color(0xFFEBEBEF),
    scrim = Color(0xCC000000),
    textPrimary = Color(0xFF121216),
    textSecondary = Color(0xFF5A5A66),
    textTertiary = Color(0xFF8A8A96),
    accent = Color(0xFF6A45F5),
    onAccent = Color.White,
    danger = Color(0xFFC62828),
    outline = Color(0xFFDDDDE2),
    progressTrack = Color(0x33000000),
    bufferedTrack = Color(0x66000000),
)

/** User-selectable accent palette (Settings → Appearance). */
enum class AccentChoice(val label: String, val color: Color) {
    VybeViolet("Violet", Color(0xFF7C5CFF)),
    Aurora("Aurora", Color(0xFF3DDC97)),
    Sunset("Sunset", Color(0xFFFF7A59)),
    Ocean("Ocean", Color(0xFF3B82F6)),
    Rose("Rose", Color(0xFFF25F8B)),
}

val LocalVybeColors = compositionLocalOf { AmoledColors }
val LocalVybeSpacing = staticCompositionLocalOf { VybeSpacing() }
val LocalVybeTypography = staticCompositionLocalOf { VybeTypography() }

@Immutable
data class VybeSpacing(
    val xs: androidx.compose.ui.unit.Dp = 4.dp,
    val sm: androidx.compose.ui.unit.Dp = 8.dp,
    val md: androidx.compose.ui.unit.Dp = 16.dp,
    val lg: androidx.compose.ui.unit.Dp = 24.dp,
    val xl: androidx.compose.ui.unit.Dp = 32.dp,
    val cardRadius: androidx.compose.ui.unit.Dp = 14.dp,
    val sheetRadius: androidx.compose.ui.unit.Dp = 28.dp,
    val minTouchTarget: androidx.compose.ui.unit.Dp = 48.dp,
)

@Immutable
data class VybeTypography(
    val display: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.6).sp,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    val sectionLabel: TextStyle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        letterSpacing = 0.6.sp,
    ),
    val body: TextStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    val caption: TextStyle = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    val mono: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp,
    ),
)

private fun toColorScheme(c: VybeColors, dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = c.accent,
        onPrimary = c.onAccent,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.surface,
        onSurface = c.textPrimary,
        surfaceVariant = c.surfaceElevated,
        onSurfaceVariant = c.textSecondary,
        outline = c.outline,
        error = c.danger,
        scrim = c.scrim,
    )
} else {
    lightColorScheme(
        primary = c.accent,
        onPrimary = c.onAccent,
        background = c.background,
        onBackground = c.textPrimary,
        surface = c.surface,
        onSurface = c.textPrimary,
        surfaceVariant = c.surfaceElevated,
        onSurfaceVariant = c.textSecondary,
        outline = c.outline,
        error = c.danger,
        scrim = c.scrim,
    )
}

enum class ThemeMode { System, Dark, Amoled, Light }

@Composable
fun VybeTheme(
    mode: ThemeMode = ThemeMode.Amoled,
    accent: AccentChoice = AccentChoice.VybeViolet,
    /** When true, animations are skipped. Bound to Settings.Global.ANIMATOR_DURATION_SCALE. */
    reduceMotion: Boolean = rememberSystemReduceMotion(),
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Dark, ThemeMode.Amoled -> true
        ThemeMode.Light -> false
    }
    val base = when (mode) {
        ThemeMode.Amoled -> AmoledColors
        ThemeMode.Dark -> DimColors
        ThemeMode.Light -> LightColors
        ThemeMode.System -> if (dark) DimColors else LightColors
    }
    val colors = base.copy(accent = accent.color)

    CompositionLocalProvider(
        LocalVybeColors provides colors,
        LocalVybeSpacing provides VybeSpacing(),
        LocalVybeTypography provides VybeTypography(),
        LocalMotion provides if (reduceMotion) MotionPolicy.Reduced else MotionPolicy.Full,
    ) {
        MaterialTheme(
            colorScheme = toColorScheme(colors, dark),
            typography = Typography(
                displayLarge = LocalVybeTypography.current.title,
                bodyLarge = VybeTypography().body,
            ),
            content = content,
        )
    }
}

/** Respects the system "remove animations" accessibility setting. */
@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    val scale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    return scale == 0f
}

@Immutable
enum class MotionPolicy { Full, Reduced }

val LocalMotion = staticCompositionLocalOf { MotionPolicy.Full }

/** Duration helper so every animation short-circuits under reduce-motion. */
@Composable
fun motionDuration(fullMillis: Int): Int =
    if (LocalMotion.current == MotionPolicy.Reduced) 0 else fullMillis
