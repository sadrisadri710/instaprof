package com.profins.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = BrandColors.Indigo,
    onPrimary = Color.White,
    primaryContainer = BrandColors.IndigoLight,
    onPrimaryContainer = BrandColors.IndigoDark,
    secondary = BrandColors.Coral,
    onSecondary = Color.White,
    secondaryContainer = BrandColors.CoralLight,
    tertiary = BrandColors.Teal,
    background = BrandColors.LightBackground,
    surface = BrandColors.LightSurface,
    surfaceVariant = BrandColors.LightSurfaceVariant,
    surfaceContainer = BrandColors.LightSurface,
    surfaceContainerLow = BrandColors.LightSurface,
    outline = BrandColors.LightOutline,
    outlineVariant = BrandColors.LightOutline,
)

private val DarkColors = darkColorScheme(
    primary = BrandColors.IndigoLight,
    onPrimary = BrandColors.IndigoDark,
    primaryContainer = BrandColors.IndigoDark,
    onPrimaryContainer = BrandColors.IndigoLight,
    secondary = BrandColors.CoralLight,
    tertiary = BrandColors.TealLight,
    background = BrandColors.DarkBackground,
    surface = BrandColors.DarkSurface,
    surfaceVariant = BrandColors.DarkSurfaceVariant,
    surfaceContainer = BrandColors.DarkSurface,
    surfaceContainerLow = BrandColors.DarkSurface,
    outline = BrandColors.DarkOutline,
    outlineVariant = BrandColors.DarkOutline,
)

private val base = Typography()

val ProfinsTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
)

/** Kartlar 20 dp köşe yarıçapı kullanır (tasarım dili). */
val ProfinsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ProfinsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ProfinsTypography,
        shapes = ProfinsShapes,
        content = content,
    )
}
