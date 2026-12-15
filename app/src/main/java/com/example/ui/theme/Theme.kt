package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AnimeGalaxyDarkColorScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = StarlightWhite,
    primaryContainer = GalaxySurfaceVariant,
    onPrimaryContainer = SakuraPink,
    secondary = NeonMagenta,
    onSecondary = StarlightWhite,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = StarlightWhite,
    tertiary = NeonPink,
    onTertiary = StarlightWhite,
    background = MidnightBg,
    onBackground = StarlightWhite,
    surface = GalaxySurface,
    onSurface = StarlightWhite,
    surfaceVariant = GalaxySurfaceVariant,
    onSurfaceVariant = LavenderMuted,
    outline = GalaxyBorder,
    error = CrimsonError,
    onError = StarlightWhite
)

private object ColorTokens {
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFF3A1244)
}

val AnimeGalaxyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AnimeGalaxyTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AnimeGalaxyDarkColorScheme,
        typography = AppTypography,
        shapes = AnimeGalaxyShapes,
        content = content
    )
}
