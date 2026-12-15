package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Deep Midnight Black-Violet Palette matching Anime Galaxy Network logo
val MidnightBg = Color(0xFF0B0614)
val MidnightBgElevated = Color(0xFF120A22)
val GalaxySurface = Color(0xFF170E2B)
val GalaxySurfaceVariant = Color(0xFF21143D)
val GalaxyBorder = Color(0xFF332059)

// Neon Accents
val NeonPurple = Color(0xFF7B2FF7)
val NeonMagenta = Color(0xFFF107A3)
val NeonPink = Color(0xFFFF4D8D)
val SakuraPink = Color(0xFFFFB3D1)
val StarlightWhite = Color(0xFFFFFFFF)
val LavenderMuted = Color(0xFFC4B5DF)
val LavenderSubtle = Color(0xFF8E7BAE)

// Status Colors
val EmeraldSuccess = Color(0xFF2CE69B)
val AmberStar = Color(0xFFFFC857)
val CrimsonError = Color(0xFFFF4B6E)

val BrandGradientBrush = Brush.horizontalGradient(
    colors = listOf(NeonPurple, NeonMagenta)
)

val BrandVerticalGradientBrush = Brush.verticalGradient(
    colors = listOf(NeonPurple, NeonMagenta)
)

val SakuraGradientBrush = Brush.horizontalGradient(
    colors = listOf(NeonMagenta, NeonPink, SakuraPink)
)

val MidnightBackdropBrush = Brush.verticalGradient(
    colors = listOf(MidnightBgElevated, MidnightBg, Color(0xFF07030D))
)
