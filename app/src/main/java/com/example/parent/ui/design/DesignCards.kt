package com.example.parent.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.data.ParentUiPattern
import com.example.parent.ui.theme.LocalParentUiPattern
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors

/**
 * Calm flat card container with 16 dp radius and subtle hairline outline (never card-in-card).
 */
@Composable
fun InfoCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(DesignTokens.Spacing.md),
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val uiPattern = LocalParentUiPattern.current
    val cornerRadius = when (uiPattern) {
        ParentUiPattern.AURORA_GLASS -> DesignTokens.Radius.card
        ParentUiPattern.CLEAN_PAPER -> 10.dp
        ParentUiPattern.ROYAL_CAMPUS -> 14.dp
    }
    val shape = RoundedCornerShape(cornerRadius)
    val isDark = MaterialTheme.colorScheme.background.red < 0.25f
    val borderStroke = when (uiPattern) {
        ParentUiPattern.AURORA_GLASS -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ParentUiPattern.CLEAN_PAPER -> BorderStroke(
            1.dp,
            if (isDark) Color(0xFF475569) else Color(0xFF94A3B8),
        )
        ParentUiPattern.ROYAL_CAMPUS -> BorderStroke(
            1.25.dp,
            if (isDark) Color(0xFFD9B25F) else Color(0xFFB48228),
        )
    }
    val containerColor = if (elevated) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val clickMod = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        shape = shape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = DesignTokens.Elevation.none,
        shadowElevation = DesignTokens.Elevation.none,
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(clickMod)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                content = content,
            )
        }
    }
}

/**
 * Compact KPI tile for summary rows (safe at 320 dp and 2.0x font scale).
 */
@Composable
fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.INFO,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val toneColors = rememberStatusToneColors(tone)
    InfoCard(
        modifier = modifier,
        elevated = false,
        contentPadding = PaddingValues(DesignTokens.Spacing.sm),
        onClick = onClick,
        testTag = testTag,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = toneColors.containerColor,
                modifier = Modifier.size(28.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = toneColors.onContainerColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = DesignTokens.Spacing.xs),
        )
    }
}

/**
 * Tappable destination card with icon badge, title, subtitle, optional status pill, and chevron.
 */
@Composable
fun ActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.INFO,
    prominent: Boolean = false,
    badgeText: String? = null,
    badgeTone: StatusTone = tone,
    trailing: (@Composable () -> Unit)? = null,
    testTag: String? = null,
) {
    val toneColors = rememberStatusToneColors(tone)
    InfoCard(
        modifier = modifier,
        elevated = prominent,
        onClick = onClick,
        testTag = testTag,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
        ) {
            Surface(
                shape = RoundedCornerShape(DesignTokens.Radius.button),
                color = toneColors.containerColor,
                modifier = Modifier.size(if (prominent) 48.dp else 44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = toneColors.onContainerColor,
                        modifier = Modifier.size(if (prominent) 24.dp else 22.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                Text(
                    text = title,
                    style = if (prominent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    DesignStatusChip(
                        text = badgeText,
                        tone = badgeTone,
                        modifier = Modifier.padding(top = DesignTokens.Spacing.xxs),
                    )
                }
            }
            if (trailing != null) {
                trailing()
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Full-pill semantic chip pairing text + icon so meaning is never conveyed by colour alone.
 */
@Composable
fun DesignStatusChip(
    text: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String? = null,
) {
    val resolvedIcon = icon ?: when (tone) {
        StatusTone.SUCCESS -> Icons.Rounded.CheckCircle
        StatusTone.WARNING -> Icons.Rounded.WarningAmber
        StatusTone.DANGER -> Icons.Rounded.ErrorOutline
        StatusTone.INFO -> Icons.Rounded.Info
        StatusTone.NEUTRAL -> Icons.Rounded.RadioButtonUnchecked
    }
    val colors = rememberStatusToneColors(tone)
    Surface(
        shape = RoundedCornerShape(DesignTokens.Radius.chip),
        color = colors.containerColor,
        border = BorderStroke(1.dp, colors.borderColor),
        modifier = modifier.then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            Icon(
                imageVector = resolvedIcon,
                contentDescription = null,
                tint = colors.onContainerColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onContainerColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            AppTextButton(text = actionLabel, onClick = onActionClick)
        }
    }
}

/**
 * Single accessible list row with leading icon/avatar, title, optional subtitle, and trailing slot.
 */
@Composable
fun ListItemRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = MaterialTheme.colorScheme.primary,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
) {
    val clickMod = if (onClick != null) {
        Modifier
            .clip(RoundedCornerShape(DesignTokens.Radius.input))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.Touch.minTarget)
            .then(clickMod)
            .padding(vertical = DesignTokens.Spacing.xs, horizontal = DesignTokens.Spacing.xxs)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
    ) {
        if (leading != null) {
            leading()
        } else if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (enabled) leadingTint else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) titleColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else if (onClick != null && enabled) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
