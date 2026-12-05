package com.example.parent.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

data class GlassColors(
    val isDark: Boolean,
    val cardFill: Color,
    val cardElevatedFill: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val navBarFill: Color,
)

val LocalGlassColors = staticCompositionLocalOf {
    GlassColors(
        isDark = false,
        cardFill = Color.White.copy(alpha = 0.64f),
        cardElevatedFill = Color.White.copy(alpha = 0.80f),
        borderTop = Color.White.copy(alpha = 0.85f),
        borderBottom = Color(0xFF94A3B8).copy(alpha = 0.25f),
        orbPrimary = Color(0xFF60A5FA).copy(alpha = 0.30f),
        orbSecondary = Color(0xFF2DD4BF).copy(alpha = 0.26f),
        orbTertiary = Color(0xFFFBBF24).copy(alpha = 0.20f),
        navBarFill = Color.White.copy(alpha = 0.78f),
    )
}

private val LightColorScheme = lightColorScheme(
    primary = SkyPrimaryLight,
    onPrimary = OnSkyPrimaryLight,
    primaryContainer = SkyContainerLight,
    onPrimaryContainer = OnSkyContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = OnTealSecondaryLight,
    secondaryContainer = TealContainerLight,
    onSecondaryContainer = OnTealContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = OnAmberTertiaryLight,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = OnAmberContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = SkyPrimaryDark,
    onPrimary = OnSkyPrimaryDark,
    primaryContainer = SkyContainerDark,
    onPrimaryContainer = OnSkyContainerDark,
    secondary = TealSecondaryDark,
    onSecondary = OnTealSecondaryDark,
    secondaryContainer = TealContainerDark,
    onSecondaryContainer = OnTealContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = OnAmberTertiaryDark,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = OnAmberContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
)

private val GlassShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SchoolParentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHindi: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val glassColors = if (darkTheme) {
        GlassColors(
            isDark = true,
            cardFill = Color(0xFF152038).copy(alpha = 0.66f),
            cardElevatedFill = Color(0xFF1B2846).copy(alpha = 0.78f),
            borderTop = Color.White.copy(alpha = 0.24f),
            borderBottom = Color.White.copy(alpha = 0.06f),
            orbPrimary = Color(0xFF2563EB).copy(alpha = 0.34f),
            orbSecondary = Color(0xFF0D9488).copy(alpha = 0.28f),
            orbTertiary = Color(0xFF7C3AED).copy(alpha = 0.24f),
            navBarFill = Color(0xFF0E172B).copy(alpha = 0.84f),
        )
    } else {
        GlassColors(
            isDark = false,
            cardFill = Color.White.copy(alpha = 0.68f),
            cardElevatedFill = Color.White.copy(alpha = 0.84f),
            borderTop = Color.White.copy(alpha = 0.92f),
            borderBottom = Color(0xFF64748B).copy(alpha = 0.18f),
            orbPrimary = Color(0xFF60A5FA).copy(alpha = 0.32f),
            orbSecondary = Color(0xFF2DD4BF).copy(alpha = 0.25f),
            orbTertiary = Color(0xFFFCD34D).copy(alpha = 0.22f),
            navBarFill = Color.White.copy(alpha = 0.82f),
        )
    }

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = schoolParentTypography(isHindi = isHindi),
            shapes = GlassShapes,
            content = content,
        )
    }
}
