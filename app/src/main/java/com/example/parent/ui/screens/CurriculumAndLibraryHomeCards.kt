package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.model.CurriculumSubjectProgress
import com.example.parent.model.LibrarySummary
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors

internal fun computeOverallCurriculumPercent(
    curriculum: List<CurriculumSubjectProgress>,
): Int {
    if (curriculum.isEmpty()) return 0
    val totalChaptersSum = curriculum.sumOf { it.totalChapters.toLong().coerceAtLeast(0L) }
    val completedSum = curriculum.sumOf { it.completedChapters.toLong().coerceAtLeast(0L) }
    if (totalChaptersSum > 0L) {
        return ((completedSum * 100L) / totalChaptersSum).coerceIn(0L, 100L).toInt()
    }
    return 0
}

@Composable
internal fun CurriculumHomeSummaryCard(
    curriculum: List<CurriculumSubjectProgress>,
    showDemoBadge: Boolean,
    onClick: () -> Unit,
) {
    val hasAnyPlan = curriculum.any { it.totalChapters > 0 }
    val overallPercent = computeOverallCurriculumPercent(curriculum)
    val title = stringResource(R.string.home_card_curriculum_title)
    val headline = if (hasAnyPlan) {
        stringResource(R.string.home_card_curriculum_headline_format, overallPercent)
    } else {
        stringResource(R.string.home_card_curriculum_no_plan)
    }
    val subtitle = stringResource(R.string.home_card_curriculum_subtitle_format, curriculum.size)

    CompactChapterHomeCard(
        title = title,
        headline = headline,
        subtitle = subtitle,
        icon = Icons.Rounded.AutoStories,
        iconTone = StatusTone.INFO,
        showDemoBadge = showDemoBadge,
        testTag = "home_card_curriculum",
        onClick = onClick,
    )
}

@Composable
internal fun LibraryHomeSummaryCard(
    library: LibrarySummary,
    showDemoBadge: Boolean,
    onClick: () -> Unit,
) {
    val title = stringResource(R.string.home_card_library_title)
    val headline = when {
        library.openCount == 1 -> stringResource(R.string.home_card_library_books_one)
        library.openCount > 1 -> stringResource(R.string.home_card_library_books_many, library.openCount)
        else -> stringResource(R.string.home_card_library_fine_only)
    }
    val subtitle = if (library.pendingFinePaise > 0L) {
        stringResource(
            R.string.home_card_library_fine_subtitle,
            ParentDisplayFormatters.formatRupeesFromPaise(library.pendingFinePaise),
        )
    } else {
        stringResource(R.string.tap_to_view)
    }
    val overdueChipText = if (library.overdueCount > 0) {
        stringResource(R.string.home_card_library_overdue_chip, library.overdueCount)
    } else {
        null
    }

    CompactChapterHomeCard(
        title = title,
        headline = headline,
        subtitle = subtitle,
        icon = Icons.Rounded.LocalLibrary,
        iconTone = if (library.overdueCount > 0) StatusTone.WARNING else StatusTone.INFO,
        showDemoBadge = showDemoBadge,
        badgeText = overdueChipText,
        badgeTone = StatusTone.DANGER,
        badgeIcon = Icons.Rounded.WarningAmber,
        badgeTestTag = "home_library_overdue_chip",
        testTag = "home_card_library",
        onClick = onClick,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactChapterHomeCard(
    title: String,
    headline: String,
    subtitle: String,
    icon: ImageVector,
    iconTone: StatusTone,
    showDemoBadge: Boolean,
    testTag: String,
    onClick: () -> Unit,
    badgeText: String? = null,
    badgeTone: StatusTone = StatusTone.INFO,
    badgeIcon: ImageVector? = null,
    badgeTestTag: String? = null,
) {
    val toneColors = rememberStatusToneColors(iconTone)
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        elevated = true,
        cornerRadius = 24.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = toneColors.containerColor,
                border = BorderStroke(1.dp, toneColors.borderColor),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = toneColors.onContainerColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (!badgeText.isNullOrBlank()) {
                            StatusChip(
                                text = badgeText,
                                tone = badgeTone,
                                icon = badgeIcon,
                                cornerRadius = 10.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                textStyle = MaterialTheme.typography.labelSmall,
                                modifier = if (badgeTestTag != null) Modifier.testTag(badgeTestTag) else Modifier,
                            )
                        }
                        if (showDemoBadge) {
                            DemoBadge()
                        }
                    }
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
