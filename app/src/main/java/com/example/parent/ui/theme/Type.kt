package com.example.parent.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.parent.R
import com.example.parent.ui.design.DesignTokens
import kotlin.math.ceil

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val NotoDevanagariFontFamily = FontFamily(
    Font(R.font.noto_sans_devanagari, FontWeight.Normal),
    Font(R.font.noto_sans_devanagari, FontWeight.Medium),
    Font(R.font.noto_sans_devanagari, FontWeight.SemiBold),
    Font(R.font.noto_sans_devanagari, FontWeight.Bold),
)

private fun scaledLineHeight(size: TextUnit, isHindi: Boolean): TextUnit {
    val multiplier = if (isHindi) {
        DesignTokens.TypeScale.HINDI_LINE_HEIGHT_MULTIPLIER
    } else {
        DesignTokens.TypeScale.LATIN_LINE_HEIGHT_MULTIPLIER
    }
    return ceil(size.value * multiplier).sp
}

fun schoolParentTypography(isHindi: Boolean): Typography {
    val family = if (isHindi) NotoDevanagariFontFamily else PlusJakartaFontFamily

    return Typography(
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = DesignTokens.TypeScale.display,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.display, isHindi),
            letterSpacing = (-0.25).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = DesignTokens.TypeScale.headline,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.headline, isHindi),
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = DesignTokens.TypeScale.headline,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.headline, isHindi),
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = DesignTokens.TypeScale.title,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.title, isHindi),
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = DesignTokens.TypeScale.bodyLarge,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.bodyLarge, isHindi),
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = DesignTokens.TypeScale.body,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.body, isHindi),
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = DesignTokens.TypeScale.bodyLarge,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.bodyLarge, isHindi),
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = DesignTokens.TypeScale.body,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.body, isHindi),
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = DesignTokens.TypeScale.label,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.label, isHindi),
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = DesignTokens.TypeScale.body,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.body, isHindi),
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = DesignTokens.TypeScale.label,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.label, isHindi),
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = DesignTokens.TypeScale.label,
            lineHeight = scaledLineHeight(DesignTokens.TypeScale.label, isHindi),
        ),
    )
}
