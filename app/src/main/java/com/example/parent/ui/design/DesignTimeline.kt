package com.example.parent.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors

@Immutable
data class DesignStatusTimelineItem(
    val title: String,
    val subtitle: String? = null,
    val trailingValue: String? = null,
    val statusLabel: String,
    val tone: StatusTone,
    val completed: Boolean = false,
    val rowTestTag: String? = null,
    val statusTestTag: String? = null,
)

/**
 * Vertical semantic timeline pairing step markers, status pills, and optional trailing values.
 * Adapts layout automatically on narrow screens and large font scales.
 */
@Composable
fun DesignStatusTimeline(
    items: List<DesignStatusTimelineItem>,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    ) {
        val stack = maxWidth < 292.dp || fontScale >= 1.6f
        Column(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
            val isLast = index == items.lastIndex
            val toneColors = rememberStatusToneColors(item.tone)
            val markerFill = if (item.completed) {
                toneColors.onContainerColor
            } else {
                toneColors.containerColor
            }
            val markerBorder = if (item.completed) {
                toneColors.onContainerColor
            } else {
                toneColors.borderColor
            }
            val connectorColor = if (item.completed) {
                toneColors.borderColor
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .then(if (item.rowTestTag != null) Modifier.testTag(item.rowTestTag) else Modifier),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(markerFill)
                            .border(1.5.dp, markerBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (item.completed) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = toneColors.containerColor,
                                modifier = Modifier.size(12.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(toneColors.onContainerColor),
                            )
                        }
                    }
                    if (!isLast) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .weight(1f)
                                .padding(vertical = 2.dp)
                                .background(connectorColor),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = if (isLast) 0.dp else DesignTokens.Spacing.md),
                ) {
                    val valueColor = if (item.completed) {
                        toneColors.onContainerColor
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                    if (stack) {
                        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (!item.subtitle.isNullOrBlank()) {
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!item.trailingValue.isNullOrBlank()) {
                                Text(
                                    text = item.trailingValue,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = valueColor,
                                )
                            }
                            DesignStatusChip(
                                text = item.statusLabel,
                                tone = item.tone,
                                testTag = item.statusTestTag,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = DesignTokens.Spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (!item.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                            ) {
                                if (!item.trailingValue.isNullOrBlank()) {
                                    Text(
                                        text = item.trailingValue,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = valueColor,
                                    )
                                }
                                DesignStatusChip(
                                    text = item.statusLabel,
                                    tone = item.tone,
                                    testTag = item.statusTestTag,
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
