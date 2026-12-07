package com.example.parent.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
    val shimmerBase: Color,
    val shimmerHighlight: Color,
)

data class SemanticColors(
    val present: Color,
    val absent: Color,
    val leave: Color,
    val holiday: Color,
)

val LocalReduceMotion = staticCompositionLocalOf { false }

val LocalSemanticColors = staticCompositionLocalOf {
    SemanticColors(
        present = PresentTextLight,
        absent = AbsentTextLight,
        leave = LeaveTextLight,
        holiday = HolidayTextLight,
    )
}

val LocalGlassColors = staticCompositionLocalOf {
    GlassColors(
        isDark = false,
        cardFill = Color.White.copy(alpha = 0.84f),
        cardElevatedFill = Color.White.copy(alpha = 0.92f),
        borderTop = Color(0xFF94A3B8).copy(alpha = 0.32f),
        borderBottom = Color(0xFF64748B).copy(alpha = 0.22f),
        orbPrimary = Color(0xFF60A5FA).copy(alpha = 0.22f),
        orbSecondary = Color(0xFF2DD4BF).copy(alpha = 0.18f),
        orbTertiary = Color(0xFFFCD34D).copy(alpha = 0.16f),
        navBarFill = Color.White.copy(alpha = 0.96f),
        shimmerBase = Color(0xFFE2E8F0).copy(alpha = 0.75f),
        shimmerHighlight = Color.White.copy(alpha = 0.92f),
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
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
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
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

private val GlassShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun SchoolParentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHindi: Boolean = true,
    dynamicColor: Boolean = false,
    reduceMotion: Boolean? = null,
    glassCapability: GlassCapability? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val resolvedReduceMotion = reduceMotion ?: rememberSystemReduceMotion()
    val resolvedGlassCapability = glassCapability ?: remember(context) {
        GlassCapabilityResolver.detect(context)
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semanticColors = if (darkTheme) {
        SemanticColors(
            present = PresentTextDark,
            absent = AbsentTextDark,
            leave = LeaveTextDark,
            holiday = HolidayTextDark,
        )
    } else {
        SemanticColors(
            present = PresentTextLight,
            absent = AbsentTextLight,
            leave = LeaveTextLight,
            holiday = HolidayTextLight,
        )
    }

    val glassColors = if (darkTheme) {
        GlassColors(
            isDark = true,
            cardFill = Color(0xFF16223B).copy(alpha = 0.86f),
            cardElevatedFill = Color(0xFF1B2947).copy(alpha = 0.90f),
            borderTop = Color.White.copy(alpha = 0.16f),
            borderBottom = Color.White.copy(alpha = 0.10f),
            orbPrimary = Color(0xFF2563EB).copy(alpha = 0.22f),
            orbSecondary = Color(0xFF0D9488).copy(alpha = 0.18f),
            orbTertiary = Color(0xFF7C3AED).copy(alpha = 0.16f),
            navBarFill = Color(0xFF0E172B).copy(alpha = 0.96f),
            shimmerBase = Color(0xFF1E293B).copy(alpha = 0.78f),
            shimmerHighlight = Color(0xFF334155).copy(alpha = 0.86f),
        )
    } else {
        GlassColors(
            isDark = false,
            cardFill = Color.White.copy(alpha = 0.84f),
            cardElevatedFill = Color.White.copy(alpha = 0.92f),
            borderTop = Color.White.copy(alpha = 0.94f),
            borderBottom = Color(0xFF64748B).copy(alpha = 0.22f),
            orbPrimary = Color(0xFF60A5FA).copy(alpha = 0.22f),
            orbSecondary = Color(0xFF2DD4BF).copy(alpha = 0.18f),
            orbTertiary = Color(0xFFFCD34D).copy(alpha = 0.16f),
            navBarFill = Color.White.copy(alpha = 0.96f),
            shimmerBase = Color(0xFFDCE6F4).copy(alpha = 0.80f),
            shimmerHighlight = Color.White.copy(alpha = 0.95f),
        )
    }

    CompositionLocalProvider(
        LocalGlassColors provides glassColors,
        LocalSemanticColors provides semanticColors,
        LocalReduceMotion provides resolvedReduceMotion,
        LocalGlassCapability provides resolvedGlassCapability,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = schoolParentTypography(isHindi = isHindi),
            shapes = GlassShapes,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content,
            )
        }
    }
}
