package com.example.parent.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class StatusTone {
    DANGER,
    WARNING,
    INFO,
    SUCCESS,
    NEUTRAL,
}

@Immutable
data class StatusToneColors(
    val containerColor: Color,
    val onContainerColor: Color,
    val borderColor: Color,
)

/**
 * Resolves paired container, on-container, and 1dp hairline border colors for [tone]
 * with guaranteed WCAG AA contrast in both light and dark modes and zero low-alpha speckle.
 */
fun resolveStatusToneColors(
    tone: StatusTone,
    isDark: Boolean,
): StatusToneColors {
    val (container, onContainer) = when (tone) {
        StatusTone.DANGER -> if (isDark) {
            Color(0xFF4D1518) to Color(0xFFFFE4E6)
        } else {
            Color(0xFFFEE2E2) to Color(0xFF5F0F12)
        }

        StatusTone.WARNING -> if (isDark) {
            Color(0xFF472108) to Color(0xFFFFEDD5)
        } else {
            Color(0xFFFFEDD5) to Color(0xFF4E2207)
        }

        StatusTone.INFO -> if (isDark) {
            Color(0xFF173D5C) to Color(0xFFD6E9F8)
        } else {
            Color(0xFFD6E9F8) to Color(0xFF092A42)
        }

        StatusTone.SUCCESS -> if (isDark) {
            Color(0xFF113A24) to Color(0xFFDCFCE7)
        } else {
            Color(0xFFDDF5E6) to Color(0xFF0B3B21)
        }

        StatusTone.NEUTRAL -> if (isDark) {
            Color(0xFF1B2B3D) to Color(0xFFB8C7D9)
        } else {
            Color(0xFFEDF2F7) to Color(0xFF3E5066)
        }
    }
    val border = lerp(container, onContainer, 0.24f)
    return StatusToneColors(
        containerColor = container,
        onContainerColor = onContainer,
        borderColor = border,
    )
}

@Composable
fun rememberStatusToneColors(tone: StatusTone): StatusToneColors {
    val isDark = LocalGlassColors.current.isDark ||
        MaterialTheme.colorScheme.background.luminance() < 0.5f
    return resolveStatusToneColors(tone = tone, isDark = isDark)
}

/**
 * Shared readable status box with flat paired container/on-container colors and a crisp 1dp border.
 * Safe at 320dp width and 1.3x font scale.
 */
@Composable
fun StatusMessageBox(
    tone: StatusTone,
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    iconContentDescription: String? = title,
    cornerRadius: Dp = 18.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    testTag: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = rememberStatusToneColors(tone)
    val baseModifier = if (testTag != null) {
        modifier.fillMaxWidth().testTag(testTag)
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = colors.containerColor,
        border = BorderStroke(1.dp, colors.borderColor),
        modifier = baseModifier,
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onContainerColor) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = if (title.isNullOrBlank()) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = iconContentDescription,
                            tint = colors.onContainerColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!title.isNullOrBlank()) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.onContainerColor,
                            )
                        }
                        if (message.isNotBlank()) {
                            Text(
                                text = message,
                                style = if (title.isNullOrBlank()) {
                                    MaterialTheme.typography.bodyMedium
                                } else {
                                    MaterialTheme.typography.bodySmall
                                },
                                fontWeight = if (title.isNullOrBlank()) FontWeight.Medium else FontWeight.Normal,
                                color = colors.onContainerColor,
                            )
                        }
                    }
                }
                if (action != null) {
                    action()
                }
            }
        }
    }
}

/**
 * Shared readable chip/pill with paired container/on-container colors and a crisp 1dp border.
 */
@Composable
fun StatusChip(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false,
    icon: ImageVector? = null,
    cornerRadius: Dp = 12.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 5.dp),
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
    fontWeight: FontWeight = FontWeight.SemiBold,
    maxLines: Int = 2,
) {
    val colors = rememberStatusToneColors(tone)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = colors.containerColor,
        border = BorderStroke(1.dp, colors.borderColor),
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.onContainerColor),
                )
                Spacer(modifier = Modifier.width(5.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onContainerColor,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = text,
                style = textStyle,
                fontWeight = fontWeight,
                color = colors.onContainerColor,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
