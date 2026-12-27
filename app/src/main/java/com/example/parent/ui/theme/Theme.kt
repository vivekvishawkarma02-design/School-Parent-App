package com.example.parent.ui.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentUiPattern

data class GlassColors(
    val isDark: Boolean,
    val cardFill: Color,
    val cardElevatedFill: Color,
    val borderTop: Color,
    val borderBottom: Color,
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
val LocalParentUiPattern = staticCompositionLocalOf { ParentUiPattern.AURORA_GLASS }

@Composable
fun rememberPatternCardStyle(): Pair<RoundedCornerShape, BorderStroke> {
    val pattern = LocalParentUiPattern.current
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f
    return when (pattern) {
        ParentUiPattern.AURORA_GLASS -> RoundedCornerShape(16.dp) to BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ParentUiPattern.CLEAN_PAPER -> RoundedCornerShape(10.dp) to BorderStroke(1.25.dp, if (isDark) Color(0xFF475569) else Color(0xFF94A3B8))
        ParentUiPattern.ROYAL_CAMPUS -> RoundedCornerShape(14.dp) to BorderStroke(1.5.dp, if (isDark) Color(0xFFD9B25F) else Color(0xFFB48228))
    }
}

@Composable
fun rememberPatternCardContainerColor(elevated: Boolean): Color {
    val pattern = LocalParentUiPattern.current
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f
    return when (pattern) {
        ParentUiPattern.AURORA_GLASS -> if (elevated) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
        ParentUiPattern.CLEAN_PAPER -> if (isDark) {
            if (elevated) Color(0xFF1E293B) else Color(0xFF0F172A)
        } else {
            Color(0xFFFFFFFF)
        }
        ParentUiPattern.ROYAL_CAMPUS -> if (isDark) {
            if (elevated) Color(0xFF1A2540) else Color(0xFF141D33)
        } else {
            if (elevated) Color(0xFFFFFDF7) else Color(0xFFFFFCF3)
        }
    }
}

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
        cardFill = SurfaceContainerLowLight,
        cardElevatedFill = SurfaceLight,
        borderTop = OutlineVariantLight,
        borderBottom = OutlineVariantLight,
        navBarFill = Color.White.copy(alpha = 0.84f),
        shimmerBase = SurfaceVariantLight,
        shimmerHighlight = SurfaceContainerLowLight,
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
    val resolvedUiPattern by ParentSuiteLocalPrefs.rememberParentUiPattern(context)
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
            cardFill = SurfaceContainerDark,
            cardElevatedFill = SurfaceContainerHighDark,
            borderTop = OutlineVariantDark,
            borderBottom = OutlineVariantDark,
            navBarFill = Color(0xFF0E172B).copy(alpha = 0.84f),
            shimmerBase = SurfaceVariantDark,
            shimmerHighlight = SurfaceContainerHighDark,
        )
    } else {
        GlassColors(
            isDark = false,
            cardFill = SurfaceContainerLowLight,
            cardElevatedFill = SurfaceLight,
            borderTop = OutlineVariantLight,
            borderBottom = OutlineVariantLight,
            navBarFill = Color.White.copy(alpha = 0.84f),
            shimmerBase = SurfaceVariantLight,
            shimmerHighlight = SurfaceContainerLowLight,
        )
    }

    val patternShapes = remember(resolvedUiPattern) {
        when (resolvedUiPattern) {
            ParentUiPattern.AURORA_GLASS -> GlassShapes
            ParentUiPattern.CLEAN_PAPER -> Shapes(
                small = RoundedCornerShape(6.dp),
                medium = RoundedCornerShape(10.dp),
                large = RoundedCornerShape(12.dp),
                extraLarge = RoundedCornerShape(16.dp),
            )
            ParentUiPattern.ROYAL_CAMPUS -> Shapes(
                small = RoundedCornerShape(8.dp),
                medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(18.dp),
                extraLarge = RoundedCornerShape(22.dp),
            )
        }
    }

    CompositionLocalProvider(
        LocalGlassColors provides glassColors,
        LocalSemanticColors provides semanticColors,
        LocalReduceMotion provides resolvedReduceMotion,
        LocalGlassCapability provides resolvedGlassCapability,
        LocalParentUiPattern provides resolvedUiPattern,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = schoolParentTypography(isHindi = isHindi),
            shapes = patternShapes,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content,
            )
        }
    }
}
