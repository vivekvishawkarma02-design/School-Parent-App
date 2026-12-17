package com.example.parent.ui.design

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parent.ui.theme.GlassCapability
import com.example.parent.ui.theme.LocalGlassCapability
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.SkyPrimaryDark
import com.example.parent.ui.theme.SkyPrimaryLight
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.StatusToneColors
import com.example.parent.ui.theme.resolveStatusToneColors
import kotlin.math.pow

/**
 * Shared design tokens for the School Parent app.
 * No gradient brushes are defined here; all surfaces are flat tonal colors with >= 4.5:1 contrast.
 */
object DesignTokens {

    object Spacing {
        val xxs = 4.dp
        val xs = 8.dp
        val sm = 12.dp
        val md = 16.dp
        val lg = 24.dp
        val xl = 32.dp
        val xxl = 48.dp
        val screenMargin = 16.dp
        val buttonGap = 8.dp
    }

    object Radius {
        val xs = 8.dp
        val sm = 10.dp
        val md = 12.dp
        val card = 16.dp
        val button = 14.dp
        val chip = 999.dp
        val dialog = 28.dp
        val sheet = 28.dp
        val floatingBottomBar = 24.dp
        val indicator = 20.dp
        val input = 14.dp
        val skeleton = 10.dp
    }

    object Elevation {
        val none = 0.dp
        val low = 1.dp
        val medium = 3.dp
        val high = 6.dp
    }

    object TypeScale {
        val display = 28.sp
        val headline = 22.sp
        val title = 18.sp
        val bodyLarge = 16.sp
        val body = 14.sp
        val label = 12.sp
        val badge = 9.sp
        val badgeLineHeight = 10.sp
        const val HINDI_LINE_HEIGHT_MULTIPLIER = 1.4f
        const val LATIN_LINE_HEIGHT_MULTIPLIER = 1.3f
    }

    object Touch {
        val minTarget = 48.dp
        val buttonGap = 8.dp
        val dialogMaxWidth = 560.dp
        val dialogSideMargin = 24.dp
        val contentMaxWidth = 680.dp
        const val SCRIM_ALPHA = 0.40f
        const val TWO_LINE_TAB_FONT_SCALE = 1.6f
    }

    object Motion {
        const val INSTANT_MS = 120
        const val TAB_SWITCH_MS = 250
        const val INDICATOR_MS = 250
        const val SCREEN_TRANSITION_MS = 300
        const val EMPHASIZED_MS = 400
        const val PROGRESS_MS = 600
        const val SKELETON_PULSE_MS = 1200
        const val SUCCESS_BANNER_DURATION_MS = 3_000L
        const val ERROR_BANNER_DURATION_MS = 4_500L
        const val INFO_BANNER_DURATION_MS = 3_000L
        const val UNDO_BANNER_DURATION_MS = 4_000L
        val SCREEN_SLIDE_OFFSET = 24.dp
        val easing: Easing = FastOutSlowInEasing
    }

    object Brand {
        val primaryLight: Color = SkyPrimaryLight
        val primaryDark: Color = SkyPrimaryDark
    }

    @Immutable
    data class SemanticPalette(
        val success: StatusToneColors,
        val warning: StatusToneColors,
        val error: StatusToneColors,
        val info: StatusToneColors,
        val neutral: StatusToneColors,
        val successOnSurface: Color,
        val warningOnSurface: Color,
        val errorOnSurface: Color,
        val infoOnSurface: Color,
    )

    object Semantic {
        val light = SemanticPalette(
            success = resolveStatusToneColors(StatusTone.SUCCESS, isDark = false),
            warning = resolveStatusToneColors(StatusTone.WARNING, isDark = false),
            error = resolveStatusToneColors(StatusTone.DANGER, isDark = false),
            info = resolveStatusToneColors(StatusTone.INFO, isDark = false),
            neutral = resolveStatusToneColors(StatusTone.NEUTRAL, isDark = false),
            successOnSurface = Color(0xFF066C4F),
            warningOnSurface = Color(0xFF8A3B05),
            errorOnSurface = Color(0xFFB91C1C),
            infoOnSurface = Color(0xFF095AB0),
        )

        val dark = SemanticPalette(
            success = resolveStatusToneColors(StatusTone.SUCCESS, isDark = true),
            warning = resolveStatusToneColors(StatusTone.WARNING, isDark = true),
            error = resolveStatusToneColors(StatusTone.DANGER, isDark = true),
            info = resolveStatusToneColors(StatusTone.INFO, isDark = true),
            neutral = resolveStatusToneColors(StatusTone.NEUTRAL, isDark = true),
            successOnSurface = Color(0xFF34D399),
            warningOnSurface = Color(0xFFFBBF24),
            errorOnSurface = Color(0xFFFCA5A5),
            infoOnSurface = Color(0xFF7CC4FF),
        )

        fun forTheme(isDark: Boolean): SemanticPalette = if (isDark) dark else light

        val dialogScrim: Color = Color(0xFF000000).copy(alpha = Touch.SCRIM_ALPHA)
        val loadingScrimGlass: Color = Color(0xFF000000).copy(alpha = 0.42f)
        val loadingScrimOpaque: Color = Color(0xFF000000).copy(alpha = 0.68f)
    }
}

/**
 * Global toggle for subtle tactile haptics, controlled from Settings -> Preferences -> Vibration.
 */
val LocalVibrationEnabled = staticCompositionLocalOf { true }

/**
 * Returns whether the current device is classified as low-RAM (< 3 GB or ActivityManager low-RAM).
 */
fun GlassCapability.isLowRamDevice(): Boolean =
    reason == GlassCapability.REASON_LOW_RAM_FLAG ||
        reason == GlassCapability.REASON_LOW_TOTAL_RAM

@Composable
fun rememberIsLowRamDevice(): Boolean = LocalGlassCapability.current.isLowRamDevice()

/**
 * True when decorative motion (staggered entrances, skeleton pulse shimmer) should be skipped.
 */
@Composable
fun rememberShouldSkipHeavyMotion(): Boolean =
    LocalReduceMotion.current || rememberIsLowRamDevice()

@Composable
fun rememberSemanticPalette(): DesignTokens.SemanticPalette =
    DesignTokens.Semantic.forTheme(isDark = LocalGlassColors.current.isDark)

@Composable
fun <T> rememberMotionSpec(durationMs: Int): FiniteAnimationSpec<T> {
    return if (LocalReduceMotion.current) {
        snap()
    } else {
        tween(durationMillis = durationMs, easing = DesignTokens.Motion.easing)
    }
}

/**
 * Performs a subtle Compose haptic tick when [enabled] is true; requires no VIBRATE permission.
 */
fun performLightHapticIfEnabled(
    hapticFeedback: HapticFeedback,
    enabled: Boolean,
) {
    if (enabled) {
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
}

/**
 * WCAG 2.1 contrast ratio helper used by unit tests and token checks.
 */
fun wcagContrastRatio(foreground: Color, background: Color): Double {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

private fun relativeLuminance(color: Color): Double {
    fun linearize(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * linearize(color.red) +
        0.7152 * linearize(color.green) +
        0.0722 * linearize(color.blue)
}
