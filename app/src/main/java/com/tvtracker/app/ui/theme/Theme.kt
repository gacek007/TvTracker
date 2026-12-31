package com.tvtracker.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val TvYellow = Color(0xFFFFC107)
val TvYellowContainer = Color(0xFF4A3800)
val TvTeal = Color(0xFF4DD0E1)
val TvGreen = Color(0xFF66BB6A)
val TvBg = Color(0xFF101318)
val TvSurface = Color(0xFF181C23)
val TvSurfaceHigh = Color(0xFF222832)
val TvOutline = Color(0xFF333B48)

private val DarkColorScheme = darkColorScheme(
    primary = TvYellow,
    onPrimary = Color(0xFF221A00),
    primaryContainer = TvYellowContainer,
    onPrimaryContainer = Color(0xFFFFE082),
    secondary = TvTeal,
    onSecondary = Color(0xFF00363D),
    secondaryContainer = Color(0xFF004F58),
    onSecondaryContainer = Color(0xFFB2EBF2),
    tertiary = TvGreen,
    background = TvBg,
    onBackground = Color(0xFFECEFF4),
    surface = TvSurface,
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = TvSurfaceHigh,
    onSurfaceVariant = Color(0xFFAAB4C3),
    outline = TvOutline,
    error = Color(0xFFEF5350)
)

private val TvTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun TvTrackerTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = TvTypography,
        content = content
    )
}
