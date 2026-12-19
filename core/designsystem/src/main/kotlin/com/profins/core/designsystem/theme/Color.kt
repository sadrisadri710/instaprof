package com.profins.core.designsystem.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

internal object BrandColors {
    val Indigo = Color(0xFF5B4CF5)
    val IndigoLight = Color(0xFFC6BFFF)
    val IndigoDark = Color(0xFF2A1E9E)
    val Coral = Color(0xFFFF6B5C)
    val CoralLight = Color(0xFFFFB4AA)
    val Teal = Color(0xFF14B8A6)
    val TealLight = Color(0xFF7DE3D6)

    val LightBackground = Color(0xFFF7F7FB)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEDECF5)
    val LightOutline = Color(0xFFD6D4E3)

    val DarkBackground = Color(0xFF0E0E14)
    val DarkSurface = Color(0xFF16161F)
    val DarkSurfaceVariant = Color(0xFF22222E)
    val DarkOutline = Color(0xFF3A3A4A)
}

/** Marka geçişi: logo, birincil butonlar ve vurgu alanları için. */
val ProfinsGradient: Brush = Brush.linearGradient(listOf(BrandColors.Indigo, BrandColors.Coral))
