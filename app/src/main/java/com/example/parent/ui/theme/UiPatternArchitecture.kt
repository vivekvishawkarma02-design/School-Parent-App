package com.example.parent.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.parent.data.ParentUiPattern
import com.example.parent.ui.design.DesignTokens
import kotlin.math.ceil
import com.example.parent.model.i18n.parentUiStr

enum class ParentNavChrome {
    FLOATING_CAPSULE,
    LEDGER_DOCK,
    M3_EXPRESSIVE_BAR,
    COMIC_POP_DOCK,
    BENTO_DOCK,
    SWISS_RULE_BAR,
    CYBER_HUD_BAR,
    SOFT_CLAY_PILL,
    FOLIO_TABS_BAR,
    HORIZON_NOTCH_BAR
}

enum class ParentCardChrome {
    GLASS_INSET,
    DOUBLE_RULE_LEDGER,
    M3_TONAL_EXPRESSIVE,
    COMIC_OFFSET_SHADOW,
    BENTO_MOSAIC_TILE,
    SWISS_HAIRLINE_FLAT,
    HUD_CHAMFERED,
    SOFT_CLAY_PILLOW,
    CAMPUS_FOLIO_HEADER,
    HORIZON_ACCENT_DECK
}

@Immutable
data class ParentPatternPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val elevatedSurface: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val navBg: Color,
    val navIndicator: Color,
    val accentStripe: Color,
    val hardShadow: Color
)

@Immutable
data class ParentPatternArchitectureSpec(
    val pattern: ParentUiPattern,
    val navChrome: ParentNavChrome,
    val cardChrome: ParentCardChrome,
    val cornerSmallDp: Int,
    val cornerMediumDp: Int,
    val cornerLargeDp: Int,
    val cornerButtonDp: Int,
    val cornerNavDp: Int,
    val useCutCorners: Boolean,
    val floatingBottomBarPreferred: Boolean,
    val borderWidthDp: Float,
    val useSerifHeadings: Boolean,
    val useMonospaceMetrics: Boolean,
    val heavyDisplayWeight: Boolean,
    val letterSpacingTight: Boolean,
    val offsetShadowDp: Float,
    val supportsLiquidGlass: Boolean,
    val light: ParentPatternPalette,
    val dark: ParentPatternPalette
)

val LocalParentPatternArchSpec = staticCompositionLocalOf {
    parentArchSpecFor(ParentUiPattern.AURORA_GLASS)
}

val LocalParentPatternPalette = staticCompositionLocalOf {
    parentArchSpecFor(ParentUiPattern.AURORA_GLASS).light
}

fun resolvedParentPatternPalette(
    spec: ParentPatternArchitectureSpec,
    dark: Boolean
): ParentPatternPalette = if (dark) spec.dark else spec.light

fun parentArchSpecFor(pattern: ParentUiPattern): ParentPatternArchitectureSpec = when (pattern) {
    ParentUiPattern.AURORA_GLASS -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.FLOATING_CAPSULE,
        cardChrome = ParentCardChrome.GLASS_INSET,
        cornerSmallDp = 12,
        cornerMediumDp = 16,
        cornerLargeDp = 20,
        cornerButtonDp = 22,
        cornerNavDp = 26,
        useCutCorners = false,
        floatingBottomBarPreferred = true,
        borderWidthDp = 1.0f,
        useSerifHeadings = false,
        useMonospaceMetrics = false,
        heavyDisplayWeight = false,
        letterSpacingTight = false,
        offsetShadowDp = 0f,
        supportsLiquidGlass = true,
        light = ParentPatternPalette(
            primary = SkyPrimaryLight, onPrimary = OnSkyPrimaryLight,
            primaryContainer = SkyContainerLight, onPrimaryContainer = OnSkyContainerLight,
            secondary = TealSecondaryLight, onSecondary = OnTealSecondaryLight,
            secondaryContainer = TealContainerLight, onSecondaryContainer = OnTealContainerLight,
            tertiary = AmberTertiaryLight, background = BackgroundLight,
            surface = SurfaceLight, surfaceVariant = SurfaceVariantLight, elevatedSurface = SurfaceContainerHighLight,
            textPrimary = OnBackgroundLight, textSecondary = OnSurfaceVariantLight, border = OutlineLight,
            navBg = SurfaceLight, navIndicator = SkyContainerLight, accentStripe = SkyPrimaryLight,
            hardShadow = OutlineVariantLight
        ),
        dark = ParentPatternPalette(
            primary = SkyPrimaryDark, onPrimary = OnSkyPrimaryDark,
            primaryContainer = SkyContainerDark, onPrimaryContainer = OnSkyContainerDark,
            secondary = TealSecondaryDark, onSecondary = OnTealSecondaryDark,
            secondaryContainer = TealContainerDark, onSecondaryContainer = OnTealContainerDark,
            tertiary = AmberTertiaryDark, background = BackgroundDark,
            surface = SurfaceDark, surfaceVariant = SurfaceVariantDark, elevatedSurface = SurfaceContainerHighDark,
            textPrimary = OnBackgroundDark, textSecondary = OnSurfaceVariantDark, border = OutlineDark,
            navBg = SurfaceContainerDark, navIndicator = SkyContainerDark, accentStripe = SkyPrimaryDark,
            hardShadow = BackgroundDark
        )
    )

    ParentUiPattern.CLEAN_PAPER -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.LEDGER_DOCK,
        cardChrome = ParentCardChrome.DOUBLE_RULE_LEDGER,
        cornerSmallDp = 2, cornerMediumDp = 2, cornerLargeDp = 4, cornerButtonDp = 4, cornerNavDp = 0,
        useCutCorners = false, floatingBottomBarPreferred = false, borderWidthDp = 1.5f,
        useSerifHeadings = true, useMonospaceMetrics = true, heavyDisplayWeight = false,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFF1B365D), onPrimary = Color(0xFFFAF6EE),
            primaryContainer = Color(0xFFE5DEC9), onPrimaryContainer = Color(0xFF1A1814),
            secondary = Color(0xFF6B3A1E), onSecondary = Color(0xFFFAF6EE),
            secondaryContainer = Color(0xFFEDE2CC), onSecondaryContainer = Color(0xFF2B180B),
            tertiary = Color(0xFF2E5B44), background = Color(0xFFF4EFE4),
            surface = Color(0xFFFAF6EE), surfaceVariant = Color(0xFFEFE8D8), elevatedSurface = Color(0xFFFFFDF7),
            textPrimary = Color(0xFF1A1814), textSecondary = Color(0xFF4A443A), border = Color(0xFF5C5343),
            navBg = Color(0xFFF7F1E3), navIndicator = Color(0xFFE5DEC9), accentStripe = Color(0xFF7F1D1D),
            hardShadow = Color(0xFF3E372C)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFFE6D3A3), onPrimary = Color(0xFF1C1914),
            primaryContainer = Color(0xFF3A3224), onPrimaryContainer = Color(0xFFF7EED6),
            secondary = Color(0xFFD6A87C), onSecondary = Color(0xFF23160A),
            secondaryContainer = Color(0xFF3B2A1A), onSecondaryContainer = Color(0xFFF5E6D3),
            tertiary = Color(0xFF86EFAC), background = Color(0xFF14120F),
            surface = Color(0xFF1D1A16), surfaceVariant = Color(0xFF26221C), elevatedSurface = Color(0xFF29241E),
            textPrimary = Color(0xFFF5EFE2), textSecondary = Color(0xFFB8AF9E), border = Color(0xFF7A705E),
            navBg = Color(0xFF1A1713), navIndicator = Color(0xFF3A3224), accentStripe = Color(0xFFD4AF37),
            hardShadow = Color(0xFF0A0908)
        )
    )

    ParentUiPattern.ROYAL_CAMPUS -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.M3_EXPRESSIVE_BAR,
        cardChrome = ParentCardChrome.M3_TONAL_EXPRESSIVE,
        cornerSmallDp = 14, cornerMediumDp = 18, cornerLargeDp = 24, cornerButtonDp = 20, cornerNavDp = 0,
        useCutCorners = false, floatingBottomBarPreferred = false, borderWidthDp = 1.0f,
        useSerifHeadings = false, useMonospaceMetrics = false, heavyDisplayWeight = true,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFF1D4ED8), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFDBEAFE), onPrimaryContainer = Color(0xFF1E3A8A),
            secondary = Color(0xFFB45309), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF451A03),
            tertiary = Color(0xFF0F766E), background = Color(0xFFF4F6FC),
            surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE8EFFC), elevatedSurface = Color(0xFFEFF4FF),
            textPrimary = Color(0xFF111827), textSecondary = Color(0xFF4B5563), border = Color(0xFF93C5FD),
            navBg = Color(0xFFEFF4FF), navIndicator = Color(0xFFCFE0FF), accentStripe = Color(0xFF1D4ED8),
            hardShadow = Color(0xFF1E3A8A)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFF93C5FD), onPrimary = Color(0xFF0A2259),
            primaryContainer = Color(0xFF1E3A8A), onPrimaryContainer = Color(0xFFE0EEFF),
            secondary = Color(0xFFFBBF24), onSecondary = Color(0xFF2B1B00),
            secondaryContainer = Color(0xFF4D3408), onSecondaryContainer = Color(0xFFFEF3C7),
            tertiary = Color(0xFF5EEAD4), background = Color(0xFF0D1321),
            surface = Color(0xFF151E32), surfaceVariant = Color(0xFF1D2842), elevatedSurface = Color(0xFF1F2B47),
            textPrimary = Color(0xFFF8FAFC), textSecondary = Color(0xFF9CA3AF), border = Color(0xFF3B82F6),
            navBg = Color(0xFF11192B), navIndicator = Color(0xFF1E3A8A), accentStripe = Color(0xFFFBBF24),
            hardShadow = Color(0xFF070A12)
        )
    )

    ParentUiPattern.CARTOON_POP -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.COMIC_POP_DOCK,
        cardChrome = ParentCardChrome.COMIC_OFFSET_SHADOW,
        cornerSmallDp = 12, cornerMediumDp = 16, cornerLargeDp = 22, cornerButtonDp = 16, cornerNavDp = 20,
        useCutCorners = false, floatingBottomBarPreferred = true, borderWidthDp = 2.25f,
        useSerifHeadings = false, useMonospaceMetrics = false, heavyDisplayWeight = true,
        letterSpacingTight = false, offsetShadowDp = 3.5f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFF6D28D9), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFDE047), onPrimaryContainer = Color(0xFF18181B),
            secondary = Color(0xFFDB2777), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFCE7F3), onSecondaryContainer = Color(0xFF831843),
            tertiary = Color(0xFF0284C7), background = Color(0xFFFFFDF0),
            surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFFEF3C7), elevatedSurface = Color(0xFFFEF08A),
            textPrimary = Color(0xFF18181B), textSecondary = Color(0xFF3F3F46), border = Color(0xFF18181B),
            navBg = Color(0xFFFFFBEB), navIndicator = Color(0xFFFDE047), accentStripe = Color(0xFFDB2777),
            hardShadow = Color(0xFF18181B)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFFF472B6), onPrimary = Color(0xFF2E071B),
            primaryContainer = Color(0xFF581C87), onPrimaryContainer = Color(0xFFFCE7F3),
            secondary = Color(0xFFFDE047), onSecondary = Color(0xFF1E1B4B),
            secondaryContainer = Color(0xFF422006), onSecondaryContainer = Color(0xFFFEF08A),
            tertiary = Color(0xFF38BDF8), background = Color(0xFF161229),
            surface = Color(0xFF201B3B), surfaceVariant = Color(0xFF2D2654), elevatedSurface = Color(0xFF2D2654),
            textPrimary = Color(0xFFFEFCE8), textSecondary = Color(0xFFCBD5E1), border = Color(0xFFFDE047),
            navBg = Color(0xFF1E1838), navIndicator = Color(0xFF86198F), accentStripe = Color(0xFF22D3EE),
            hardShadow = Color(0xFF090612)
        )
    )

    ParentUiPattern.EMERALD_SCHOLAR -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.BENTO_DOCK,
        cardChrome = ParentCardChrome.BENTO_MOSAIC_TILE,
        cornerSmallDp = 12, cornerMediumDp = 16, cornerLargeDp = 22, cornerButtonDp = 14, cornerNavDp = 20,
        useCutCorners = false, floatingBottomBarPreferred = true, borderWidthDp = 1.25f,
        useSerifHeadings = false, useMonospaceMetrics = false, heavyDisplayWeight = false,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFF047857), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFD1FAE5), onPrimaryContainer = Color(0xFF064E3B),
            secondary = Color(0xFF0F766E), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFCCFBF1), onSecondaryContainer = Color(0xFF134E4A),
            tertiary = Color(0xFF65A30D), background = Color(0xFFEFFAF5),
            surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFE1F5EB), elevatedSurface = Color(0xFFE8F7F0),
            textPrimary = Color(0xFF09221A), textSecondary = Color(0xFF375A4D), border = Color(0xFF6EE7B7),
            navBg = Color(0xFFF4FBF8), navIndicator = Color(0xFFA7F3D0), accentStripe = Color(0xFF059669),
            hardShadow = Color(0xFF047857)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFF34D399), onPrimary = Color(0xFF03261B),
            primaryContainer = Color(0xFF065F46), onPrimaryContainer = Color(0xFFD1FAE5),
            secondary = Color(0xFF2DD4BF), onSecondary = Color(0xFF042F2E),
            secondaryContainer = Color(0xFF115E59), onSecondaryContainer = Color(0xFFCCFBF1),
            tertiary = Color(0xFFA3E635), background = Color(0xFF071913),
            surface = Color(0xFF0F261E), surfaceVariant = Color(0xFF153429), elevatedSurface = Color(0xFF16362B),
            textPrimary = Color(0xFFECFDF5), textSecondary = Color(0xFF94C4B2), border = Color(0xFF10B981),
            navBg = Color(0xFF0C1F18), navIndicator = Color(0xFF065F46), accentStripe = Color(0xFF34D399),
            hardShadow = Color(0xFF020C08)
        )
    )

    ParentUiPattern.CLASSIC_SLATE -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.SWISS_RULE_BAR,
        cardChrome = ParentCardChrome.SWISS_HAIRLINE_FLAT,
        cornerSmallDp = 2, cornerMediumDp = 3, cornerLargeDp = 4, cornerButtonDp = 2, cornerNavDp = 0,
        useCutCorners = false, floatingBottomBarPreferred = false, borderWidthDp = 1.0f,
        useSerifHeadings = false, useMonospaceMetrics = true, heavyDisplayWeight = true,
        letterSpacingTight = true, offsetShadowDp = 0f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFFB91C1C), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFEE2E2), onPrimaryContainer = Color(0xFF7F1D1D),
            secondary = Color(0xFF111827), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE5E7EB), onSecondaryContainer = Color(0xFF111827),
            tertiary = Color(0xFF2563EB), background = Color(0xFFF8F9FA),
            surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFF1F3F5), elevatedSurface = Color(0xFFF1F3F5),
            textPrimary = Color(0xFF0A0A0A), textSecondary = Color(0xFF4B5563), border = Color(0xFF1F2937),
            navBg = Color(0xFFFFFFFF), navIndicator = Color(0xFFE5E7EB), accentStripe = Color(0xFFB91C1C),
            hardShadow = Color(0xFF111827)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFFF87171), onPrimary = Color(0xFF2E0606),
            primaryContainer = Color(0xFF7F1D1D), onPrimaryContainer = Color(0xFFFEE2E2),
            secondary = Color(0xFFE2E8F0), onSecondary = Color(0xFF0F172A),
            secondaryContainer = Color(0xFF262C36), onSecondaryContainer = Color(0xFFF8FAFC),
            tertiary = Color(0xFF60A5FA), background = Color(0xFF0B0D10),
            surface = Color(0xFF14171C), surfaceVariant = Color(0xFF1C2028), elevatedSurface = Color(0xFF1C2028),
            textPrimary = Color(0xFFF8FAFC), textSecondary = Color(0xFF9CA3AF), border = Color(0xFF64748B),
            navBg = Color(0xFF111419), navIndicator = Color(0xFF262C36), accentStripe = Color(0xFFF87171),
            hardShadow = Color(0xFF000000)
        )
    )

    ParentUiPattern.MIDNIGHT_CYBER -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.CYBER_HUD_BAR,
        cardChrome = ParentCardChrome.HUD_CHAMFERED,
        cornerSmallDp = 6, cornerMediumDp = 10, cornerLargeDp = 14, cornerButtonDp = 8, cornerNavDp = 14,
        useCutCorners = true, floatingBottomBarPreferred = true, borderWidthDp = 1.5f,
        useSerifHeadings = false, useMonospaceMetrics = true, heavyDisplayWeight = false,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = true,
        light = ParentPatternPalette(
            primary = Color(0xFF0369A1), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFCFFAFE), onPrimaryContainer = Color(0xFF083344),
            secondary = Color(0xFF0E7490), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFD6F3F8), onSecondaryContainer = Color(0xFF062C38),
            tertiary = Color(0xFF6366F1), background = Color(0xFFEAF6FB),
            surface = Color(0xFFF5FBFE), surfaceVariant = Color(0xFFDCF2FA), elevatedSurface = Color(0xFFD6EEF8),
            textPrimary = Color(0xFF07202C), textSecondary = Color(0xFF32515E), border = Color(0xFF0284C7),
            navBg = Color(0xFFE6F4FA), navIndicator = Color(0xFFBAE6FD), accentStripe = Color(0xFF0284C7),
            hardShadow = Color(0xFF0369A1)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFF22D3EE), onPrimary = Color(0xFF021F26),
            primaryContainer = Color(0xFF0E4A5C), onPrimaryContainer = Color(0xFFCFFAFE),
            secondary = Color(0xFF38BDF8), onSecondary = Color(0xFF042030),
            secondaryContainer = Color(0xFF0C354C), onSecondaryContainer = Color(0xFFE0F2FE),
            tertiary = Color(0xFFA78BFA), background = Color(0xFF050B14),
            surface = Color(0xFF0A1424), surfaceVariant = Color(0xFF101E33), elevatedSurface = Color(0xFF12243D),
            textPrimary = Color(0xFFE0F7FA), textSecondary = Color(0xFF7EC8D9), border = Color(0xFF06B6D4),
            navBg = Color(0xFF08101C), navIndicator = Color(0xFF164E63), accentStripe = Color(0xFF22D3EE),
            hardShadow = Color(0xFF040912)
        )
    )

    ParentUiPattern.PASTEL_CLOUD -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.SOFT_CLAY_PILL,
        cardChrome = ParentCardChrome.SOFT_CLAY_PILLOW,
        cornerSmallDp = 16, cornerMediumDp = 22, cornerLargeDp = 28, cornerButtonDp = 26, cornerNavDp = 32,
        useCutCorners = false, floatingBottomBarPreferred = true, borderWidthDp = 1.25f,
        useSerifHeadings = false, useMonospaceMetrics = false, heavyDisplayWeight = false,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = true,
        light = ParentPatternPalette(
            primary = Color(0xFF6D28D9), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFEDE9FE), onPrimaryContainer = Color(0xFF3B0764),
            secondary = Color(0xFFBE185D), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFCE7F3), onSecondaryContainer = Color(0xFF831843),
            tertiary = Color(0xFF0E7490), background = Color(0xFFF6F4FF),
            surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFEFEBFF), elevatedSurface = Color(0xFFEDE9FE),
            textPrimary = Color(0xFF261B3E), textSecondary = Color(0xFF574B73), border = Color(0xFFC4B5FD),
            navBg = Color(0xFFFAF8FF), navIndicator = Color(0xFFDDD6FE), accentStripe = Color(0xFF8B5CF6),
            hardShadow = Color(0xFF6D28D9)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFFC4B5FD), onPrimary = Color(0xFF200947),
            primaryContainer = Color(0xFF4C1D95), onPrimaryContainer = Color(0xFFF3E8FF),
            secondary = Color(0xFFF9A8D4), onSecondary = Color(0xFF3E0A26),
            secondaryContainer = Color(0xFF6B1845), onSecondaryContainer = Color(0xFFFCE7F3),
            tertiary = Color(0xFF67E8F9), background = Color(0xFF141024),
            surface = Color(0xFF1D1733), surfaceVariant = Color(0xFF261F42), elevatedSurface = Color(0xFF2C244D),
            textPrimary = Color(0xFFF5F3FF), textSecondary = Color(0xFFB8AED4), border = Color(0xFF8B5CF6),
            navBg = Color(0xFF19142B), navIndicator = Color(0xFF4C1D95), accentStripe = Color(0xFFC4B5FD),
            hardShadow = Color(0xFF0D0A1A)
        )
    )

    ParentUiPattern.WARM_PARCHMENT -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.FOLIO_TABS_BAR,
        cardChrome = ParentCardChrome.CAMPUS_FOLIO_HEADER,
        cornerSmallDp = 6, cornerMediumDp = 8, cornerLargeDp = 12, cornerButtonDp = 8, cornerNavDp = 0,
        useCutCorners = false, floatingBottomBarPreferred = false, borderWidthDp = 1.5f,
        useSerifHeadings = true, useMonospaceMetrics = false, heavyDisplayWeight = false,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFF7C2D12), onPrimary = Color(0xFFFFFBEB),
            primaryContainer = Color(0xFFFDE68A), onPrimaryContainer = Color(0xFF451A03),
            secondary = Color(0xFF92400E), onSecondary = Color(0xFFFFFBEB),
            secondaryContainer = Color(0xFFFEF3C7), onSecondaryContainer = Color(0xFF451A03),
            tertiary = Color(0xFF1E40AF), background = Color(0xFFFBF3DF),
            surface = Color(0xFFFFFDF5), surfaceVariant = Color(0xFFF5E7C4), elevatedSurface = Color(0xFFFAF0D7),
            textPrimary = Color(0xFF2B190E), textSecondary = Color(0xFF5C4433), border = Color(0xFFB45309),
            navBg = Color(0xFFF8EBD0), navIndicator = Color(0xFFFDE68A), accentStripe = Color(0xFF92400E),
            hardShadow = Color(0xFF7C2D12)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFFFBBF24), onPrimary = Color(0xFF291802),
            primaryContainer = Color(0xFF78350F), onPrimaryContainer = Color(0xFFFEF3C7),
            secondary = Color(0xFFFDBA74), onSecondary = Color(0xFF2E1202),
            secondaryContainer = Color(0xFF5E2B0D), onSecondaryContainer = Color(0xFFFFEDD5),
            tertiary = Color(0xFF93C5FD), background = Color(0xFF1B140C),
            surface = Color(0xFF261D13), surfaceVariant = Color(0xFF322619), elevatedSurface = Color(0xFF3A2C1D),
            textPrimary = Color(0xFFFEF3C7), textSecondary = Color(0xFFC9B596), border = Color(0xFFD97706),
            navBg = Color(0xFF20180F), navIndicator = Color(0xFF78350F), accentStripe = Color(0xFFFBBF24),
            hardShadow = Color(0xFF120C06)
        )
    )

    ParentUiPattern.SUNSET_TERRACOTTA -> ParentPatternArchitectureSpec(
        pattern = pattern,
        navChrome = ParentNavChrome.HORIZON_NOTCH_BAR,
        cardChrome = ParentCardChrome.HORIZON_ACCENT_DECK,
        cornerSmallDp = 10, cornerMediumDp = 14, cornerLargeDp = 16, cornerButtonDp = 14, cornerNavDp = 16,
        useCutCorners = false, floatingBottomBarPreferred = false, borderWidthDp = 1.25f,
        useSerifHeadings = false, useMonospaceMetrics = false, heavyDisplayWeight = true,
        letterSpacingTight = false, offsetShadowDp = 0f, supportsLiquidGlass = false,
        light = ParentPatternPalette(
            primary = Color(0xFFC2410C), onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFFFEDD5), onPrimaryContainer = Color(0xFF7C2D12),
            secondary = Color(0xFF9A3412), onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFFED7AA), onSecondaryContainer = Color(0xFF431407),
            tertiary = Color(0xFF0F766E), background = Color(0xFFFFF5EB),
            surface = Color(0xFFFFFFFF), surfaceVariant = Color(0xFFFFEAD7), elevatedSurface = Color(0xFFFFF1E6),
            textPrimary = Color(0xFF27130A), textSecondary = Color(0xFF633B2A), border = Color(0xFFEA580C),
            navBg = Color(0xFFFFF0E0), navIndicator = Color(0xFFFED7AA), accentStripe = Color(0xFFC2410C),
            hardShadow = Color(0xFFC2410C)
        ),
        dark = ParentPatternPalette(
            primary = Color(0xFFFB923C), onPrimary = Color(0xFF2E0E02),
            primaryContainer = Color(0xFF7C2D12), onPrimaryContainer = Color(0xFFFFEDD5),
            secondary = Color(0xFFFDBA74), onSecondary = Color(0xFF331103),
            secondaryContainer = Color(0xFF5C1E0B), onSecondaryContainer = Color(0xFFFFEDD5),
            tertiary = Color(0xFF5EEAD4), background = Color(0xFF1A0F0A),
            surface = Color(0xFF261610), surfaceVariant = Color(0xFF341F17), elevatedSurface = Color(0xFF3D251B),
            textPrimary = Color(0xFFFFF7ED), textSecondary = Color(0xFFD6A993), border = Color(0xFFF97316),
            navBg = Color(0xFF21130D), navIndicator = Color(0xFF7C2D12), accentStripe = Color(0xFFFB923C),
            hardShadow = Color(0xFF120805)
        )
    )
}

fun parentShapeFor(spec: ParentPatternArchitectureSpec, radiusDp: Int): CornerBasedShape =
    if (spec.useCutCorners && radiusDp > 0) {
        CutCornerShape(
            topStart = (radiusDp / 2).coerceAtLeast(3).dp,
            topEnd = radiusDp.dp,
            bottomEnd = (radiusDp / 2).coerceAtLeast(3).dp,
            bottomStart = radiusDp.dp
        )
    } else {
        RoundedCornerShape(radiusDp.dp)
    }

fun parentCardShape(spec: ParentPatternArchitectureSpec): Shape =
    parentShapeFor(spec, spec.cornerLargeDp)

fun parentButtonShape(spec: ParentPatternArchitectureSpec): Shape =
    parentShapeFor(spec, spec.cornerButtonDp)

fun parentNavBarShape(spec: ParentPatternArchitectureSpec): Shape = when {
    !spec.floatingBottomBarPreferred -> if (spec.cornerNavDp == 0) RoundedCornerShape(0.dp) else RoundedCornerShape(topStart = spec.cornerLargeDp.dp, topEnd = spec.cornerLargeDp.dp)
    spec.useCutCorners -> CutCornerShape(spec.cornerNavDp.dp)
    else -> RoundedCornerShape(spec.cornerNavDp.dp)
}

fun parentNavIndicatorShape(spec: ParentPatternArchitectureSpec): Shape = when (spec.navChrome) {
    ParentNavChrome.LEDGER_DOCK,
    ParentNavChrome.SWISS_RULE_BAR,
    ParentNavChrome.HORIZON_NOTCH_BAR -> RoundedCornerShape(2.dp)
    ParentNavChrome.CYBER_HUD_BAR -> CutCornerShape(6.dp)
    else -> RoundedCornerShape(spec.cornerMediumDp.dp)
}

fun parentShapesFor(spec: ParentPatternArchitectureSpec): Shapes = Shapes(
    extraSmall = parentShapeFor(spec, spec.cornerSmallDp),
    small = parentShapeFor(spec, spec.cornerSmallDp),
    medium = parentShapeFor(spec, spec.cornerMediumDp),
    large = parentShapeFor(spec, spec.cornerLargeDp),
    extraLarge = parentShapeFor(spec, (spec.cornerLargeDp + 6).coerceAtMost(32))
)

fun parentTypographyFor(spec: ParentPatternArchitectureSpec, isHindi: Boolean): Typography {
    val headingFamily = when {
        isHindi -> NotoDevanagariFontFamily
        spec.useSerifHeadings -> FontFamily.Serif
        else -> PlusJakartaFontFamily
    }
    val bodyFamily = if (isHindi) NotoDevanagariFontFamily else FontFamily.SansSerif
    val labelFamily = if (!isHindi && spec.useMonospaceMetrics) FontFamily.Monospace else headingFamily
    val titleWeight = if (spec.heavyDisplayWeight) FontWeight.ExtraBold else FontWeight.Bold
    val titleTrack = if (spec.letterSpacingTight) (-0.4).sp else 0.sp
    val mult = if (isHindi) DesignTokens.TypeScale.HINDI_LINE_HEIGHT_MULTIPLIER else DesignTokens.TypeScale.LATIN_LINE_HEIGHT_MULTIPLIER
    fun lh(size: androidx.compose.ui.unit.TextUnit) = ceil(size.value * mult).sp

    return Typography(
        displaySmall = TextStyle(fontFamily = headingFamily, fontWeight = titleWeight, fontSize = DesignTokens.TypeScale.display, lineHeight = lh(DesignTokens.TypeScale.display), letterSpacing = titleTrack),
        headlineMedium = TextStyle(fontFamily = headingFamily, fontWeight = titleWeight, fontSize = DesignTokens.TypeScale.headline, lineHeight = lh(DesignTokens.TypeScale.headline), letterSpacing = titleTrack),
        headlineSmall = TextStyle(fontFamily = headingFamily, fontWeight = titleWeight, fontSize = DesignTokens.TypeScale.headline, lineHeight = lh(DesignTokens.TypeScale.headline)),
        titleLarge = TextStyle(fontFamily = headingFamily, fontWeight = titleWeight, fontSize = DesignTokens.TypeScale.title, lineHeight = lh(DesignTokens.TypeScale.title), letterSpacing = titleTrack),
        titleMedium = TextStyle(fontFamily = headingFamily, fontWeight = if (spec.heavyDisplayWeight) FontWeight.Bold else FontWeight.SemiBold, fontSize = DesignTokens.TypeScale.bodyLarge, lineHeight = lh(DesignTokens.TypeScale.bodyLarge)),
        titleSmall = TextStyle(fontFamily = headingFamily, fontWeight = FontWeight.SemiBold, fontSize = DesignTokens.TypeScale.body, lineHeight = lh(DesignTokens.TypeScale.body)),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = DesignTokens.TypeScale.bodyLarge, lineHeight = lh(DesignTokens.TypeScale.bodyLarge)),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = DesignTokens.TypeScale.body, lineHeight = lh(DesignTokens.TypeScale.body)),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = FontWeight.Normal, fontSize = DesignTokens.TypeScale.label, lineHeight = lh(DesignTokens.TypeScale.label)),
        labelLarge = TextStyle(fontFamily = labelFamily, fontWeight = FontWeight.SemiBold, fontSize = DesignTokens.TypeScale.body, lineHeight = lh(DesignTokens.TypeScale.body)),
        labelMedium = TextStyle(fontFamily = labelFamily, fontWeight = FontWeight.Medium, fontSize = DesignTokens.TypeScale.label, lineHeight = lh(DesignTokens.TypeScale.label)),
        labelSmall = TextStyle(fontFamily = labelFamily, fontWeight = FontWeight.Medium, fontSize = DesignTokens.TypeScale.badge, lineHeight = DesignTokens.TypeScale.badgeLineHeight)
    )
}

fun parentColorSchemeFor(spec: ParentPatternArchitectureSpec, dark: Boolean): ColorScheme {
    val p = resolvedParentPatternPalette(spec, dark)
    return if (dark) {
        darkColorScheme(
            primary = p.primary, onPrimary = p.onPrimary,
            primaryContainer = p.primaryContainer, onPrimaryContainer = p.onPrimaryContainer,
            secondary = p.secondary, onSecondary = p.onSecondary,
            secondaryContainer = p.secondaryContainer, onSecondaryContainer = p.onSecondaryContainer,
            tertiary = p.tertiary, onTertiary = OnAmberTertiaryDark,
            error = ErrorDark, onError = OnErrorDark, errorContainer = ErrorContainerDark, onErrorContainer = OnErrorContainerDark,
            background = p.background, onBackground = p.textPrimary,
            surface = p.surface, onSurface = p.textPrimary,
            surfaceVariant = p.surfaceVariant, onSurfaceVariant = p.textSecondary,
            surfaceContainerLow = p.surface, surfaceContainer = p.surfaceVariant, surfaceContainerHigh = p.elevatedSurface,
            outline = p.border, outlineVariant = p.border.copy(alpha = 0.5f)
        )
    } else {
        lightColorScheme(
            primary = p.primary, onPrimary = p.onPrimary,
            primaryContainer = p.primaryContainer, onPrimaryContainer = p.onPrimaryContainer,
            secondary = p.secondary, onSecondary = p.onSecondary,
            secondaryContainer = p.secondaryContainer, onSecondaryContainer = p.onSecondaryContainer,
            tertiary = p.tertiary, onTertiary = OnAmberTertiaryLight,
            error = ErrorLight, onError = OnErrorLight, errorContainer = ErrorContainerLight, onErrorContainer = OnErrorContainerLight,
            background = p.background, onBackground = p.textPrimary,
            surface = p.surface, onSurface = p.textPrimary,
            surfaceVariant = p.surfaceVariant, onSurfaceVariant = p.textSecondary,
            surfaceContainerLow = p.surface, surfaceContainer = p.surfaceVariant, surfaceContainerHigh = p.elevatedSurface,
            outline = p.border, outlineVariant = p.border.copy(alpha = 0.5f)
        )
    }
}

fun Modifier.parentCardChrome(
    spec: ParentPatternArchitectureSpec,
    palette: ParentPatternPalette
): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind
    when (spec.cardChrome) {
        ParentCardChrome.DOUBLE_RULE_LEDGER -> {
            val inset = 4.dp.toPx()
            if (w > inset * 3 && h > inset * 3) {
                drawRect(
                    color = palette.border.copy(alpha = 0.35f),
                    topLeft = Offset(inset, inset),
                    size = Size(w - inset * 2f, h - inset * 2f),
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }
        }
        ParentCardChrome.COMIC_OFFSET_SHADOW -> {
            val shift = spec.offsetShadowDp.dp.toPx()
            val rad = spec.cornerLargeDp.dp.toPx()
            drawRoundRect(
                color = palette.hardShadow,
                topLeft = Offset(shift, shift),
                size = Size((w - shift * 0.4f).coerceAtLeast(1f), (h - shift * 0.4f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(rad, rad),
                style = Stroke(width = 2.dp.toPx())
            )
        }
        ParentCardChrome.SWISS_HAIRLINE_FLAT -> {
            drawRect(palette.accentStripe, Offset.Zero, Size(w, 2.5.dp.toPx()))
        }
        ParentCardChrome.HUD_CHAMFERED -> {
            val tick = 10.dp.toPx().coerceAtMost(w * 0.25f)
            val stroke = 2.dp.toPx()
            val c = palette.accentStripe
            drawLine(c, Offset(0f, 0f), Offset(tick, 0f), strokeWidth = stroke)
            drawLine(c, Offset(0f, 0f), Offset(0f, tick), strokeWidth = stroke)
            drawLine(c, Offset(w, h), Offset(w - tick, h), strokeWidth = stroke)
            drawLine(c, Offset(w, h), Offset(w, h - tick), strokeWidth = stroke)
        }
        ParentCardChrome.CAMPUS_FOLIO_HEADER -> {
            drawRect(palette.accentStripe, Offset.Zero, Size(w, 3.dp.toPx()))
        }
        ParentCardChrome.HORIZON_ACCENT_DECK -> {
            drawRect(palette.accentStripe, Offset.Zero, Size(4.dp.toPx(), h))
        }
        ParentCardChrome.BENTO_MOSAIC_TILE -> {
            drawCircle(
                color = palette.accentStripe.copy(alpha = 0.45f),
                radius = 3.dp.toPx(),
                center = Offset(w - 10.dp.toPx(), 10.dp.toPx())
            )
        }
        ParentCardChrome.GLASS_INSET -> {
            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(spec.cornerLargeDp.dp.toPx(), 0.75.dp.toPx()),
                end = Offset((w - spec.cornerLargeDp.dp.toPx()).coerceAtLeast(1f), 0.75.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }
        ParentCardChrome.M3_TONAL_EXPRESSIVE,
        ParentCardChrome.SOFT_CLAY_PILLOW -> Unit
    }
}

fun Modifier.parentTopBarChrome(
    spec: ParentPatternArchitectureSpec,
    palette: ParentPatternPalette
): Modifier = drawBehind {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@drawBehind
    when (spec.cardChrome) {
        ParentCardChrome.DOUBLE_RULE_LEDGER -> {
            drawLine(palette.border, Offset(0f, h - 1.5.dp.toPx()), Offset(w, h - 1.5.dp.toPx()), 1.5.dp.toPx())
            drawLine(palette.accentStripe, Offset(0f, h - 4.5.dp.toPx()), Offset(w, h - 4.5.dp.toPx()), 0.8.dp.toPx())
        }
        ParentCardChrome.COMIC_OFFSET_SHADOW -> {
            drawLine(palette.border, Offset(0f, h - 2.dp.toPx()), Offset(w, h - 2.dp.toPx()), 2.5.dp.toPx())
        }
        ParentCardChrome.SWISS_HAIRLINE_FLAT -> {
            drawLine(palette.accentStripe, Offset(0f, h - 2.dp.toPx()), Offset(w, h - 2.dp.toPx()), 2.dp.toPx())
        }
        ParentCardChrome.HUD_CHAMFERED -> {
            drawRect(palette.accentStripe, Offset.Zero, Size(4.dp.toPx(), h))
            drawLine(palette.border, Offset(0f, h - 1.dp.toPx()), Offset(w, h - 1.dp.toPx()), 1.25.dp.toPx())
        }
        ParentCardChrome.CAMPUS_FOLIO_HEADER -> {
            drawRect(palette.accentStripe, Offset(0f, h - 3.dp.toPx()), Size(w, 3.dp.toPx()))
        }
        ParentCardChrome.HORIZON_ACCENT_DECK -> {
            drawRect(palette.accentStripe, Offset(0f, 4.dp.toPx()), Size(4.dp.toPx(), (h - 8.dp.toPx()).coerceAtLeast(1f)))
        }
        else -> Unit
    }
}

@Composable
fun ParentPatternMiniMockup(
    pattern: ParentUiPattern,
    darkMode: Boolean,
    isHindi: Boolean,
    modifier: Modifier = Modifier
) {
    val spec = parentArchSpecFor(pattern)
    val palette = resolvedParentPatternPalette(spec, darkMode)
    val frameShape = parentCardShape(spec)
    val tileShape = parentShapeFor(spec, spec.cornerSmallDp)
    val navShape = parentNavIndicatorShape(spec)
    val badgeLabel = when (spec.pattern) {
        ParentUiPattern.CLEAN_PAPER -> "LEDGER"
        ParentUiPattern.CLASSIC_SLATE -> "SWISS"
        ParentUiPattern.MIDNIGHT_CYBER -> "HUD"
        ParentUiPattern.WARM_PARCHMENT -> "FOLIO"
        else -> "GLASS"
    }

    Surface(
        shape = frameShape,
        color = palette.background,
        border = BorderStroke(spec.borderWidthDp.coerceAtMost(2f).dp, palette.border),
        modifier = modifier
            .fillMaxWidth()
            .parentCardChrome(spec, palette)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface, tileShape)
                    .parentTopBarChrome(spec, palette)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = parentUiStr(isHindi, pattern.labelHi, pattern.labelEn),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = if (spec.useSerifHeadings) FontFamily.Serif else PlusJakartaFontFamily,
                        fontWeight = if (spec.heavyDisplayWeight) FontWeight.ExtraBold else FontWeight.Bold
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = badgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = if (spec.useMonospaceMetrics) FontFamily.Monospace else PlusJakartaFontFamily
                    ),
                    color = palette.onPrimaryContainer,
                    modifier = Modifier
                        .clip(tileShape)
                        .background(palette.primaryContainer)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(palette.primaryContainer to "96%", palette.surface to "₹0").forEachIndexed { idx, (bg, v) ->
                    Column(
                        modifier = Modifier
                            .weight(if (spec.cardChrome == ParentCardChrome.BENTO_MOSAIC_TILE && idx == 0) 1.4f else 1f)
                            .clip(tileShape)
                            .background(bg)
                            .border(1.dp, palette.border.copy(alpha = 0.5f), tileShape)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = v,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = if (spec.useMonospaceMetrics) FontFamily.Monospace else PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.65f)
                                .height(3.dp)
                                .background(palette.accentStripe, CircleShape)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(parentNavBarShape(spec))
                    .background(palette.navBg)
                    .border(1.dp, palette.border.copy(alpha = 0.5f), parentNavBarShape(spec))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .height(10.dp)
                            .width(if (idx == 0) 28.dp else 14.dp)
                            .clip(navShape)
                            .background(if (idx == 0) palette.primary else palette.textSecondary.copy(alpha = 0.35f))
                    )
                }
            }
        }
    }
}
