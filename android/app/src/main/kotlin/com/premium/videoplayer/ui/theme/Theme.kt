package com.premium.videoplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Design tokens ported from the web app's missing `index.css` variables — the palette
 * that only existed inside theme.json, plus the blue the web volume slider hardcodes.
 */
val PlayerBlack = Color(0xFF000000)
val Surface = Color(0xFF0B0F17)
val SurfaceElevated = Color(0xFF141A24)
val Accent = Color(0xFF3B82F6)
val OnSurface = Color(0xFFF8FAFC)
val Muted = Color(0xFF94A3B8)
val Hairline = Color(0xFF1F2937)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = SurfaceElevated,
    onSecondary = OnSurface,
    background = Surface,
    onBackground = OnSurface,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = Muted,
    outline = Hairline,
    error = Color(0xFFF87171),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1E293B),
    secondary = Color(0xFFE2E8F0),
    background = Color.White,
    surface = Color.White,
    error = Color(0xFFB91C1C),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun PremiumVideoTheme(
    darkTheme: Boolean = true, // player chrome is intentionally dark-immersive
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
