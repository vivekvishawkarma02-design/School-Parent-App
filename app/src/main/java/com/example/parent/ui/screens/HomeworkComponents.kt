package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DiaryDueBadge
import com.example.parent.data.DiaryDueClassifier
import com.example.parent.data.HomeworkSummaryCounts
import com.example.parent.data.HomeworkSummaryFilter
import com.example.parent.data.HomeworkWeeklyProgress
import com.example.parent.model.DiaryEntry
import com.example.parent.model.DiaryKind
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.SubjectPalette
import com.example.parent.ui.theme.rememberStatusToneColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeworkSummaryHeaderCard(
    counts: HomeworkSummaryCounts,
    weeklyProgress: HomeworkWeeklyProgress,
    activeSummaryFilter: HomeworkSummaryFilter,
    onSelectSummaryFilter: (HomeworkSummaryFilter) -> Unit,
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("homework_summary_strip"),
        elevated = true,
        cornerRadius = 22.dp,
    ) {
        if (weeklyProgress.totalCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("homework_weekly_progress"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val clampedFraction = weeklyProgress.fraction.coerceIn(0f, 1f)
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                val progressColor = MaterialTheme.colorScheme.primary
                Canvas(
                    modifier = Modifier
                        .size(34.dp)
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo(
                                current = clampedFraction,
                                range = 0f..1f,
                            )
                        },
                ) {
                    val strokePx = 4.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (clampedFraction > 0f) {
                        drawArc(
                            color = progressColor,
                            startAngle = -90f,
                            sweepAngle = 360f * clampedFraction,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        R.string.homework_weekly_progress_format,
                        weeklyProgress.completedCount,
                        weeklyProgress.totalCount,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SummaryMetricPill(
                label = stringResource(R.string.homework_summary_due_today),
                count = counts.dueToday,
                tone = if (counts.dueToday > 0) StatusTone.WARNING else StatusTone.NEUTRAL,
                selected = activeSummaryFilter == HomeworkSummaryFilter.DUE_TODAY,
                testTag = "homework_stat_due_today",
                onClick = {
                    onSelectSummaryFilter(
                        if (activeSummaryFilter == HomeworkSummaryFilter.DUE_TODAY) {
                            HomeworkSummaryFilter.ALL
                        } else {
                            HomeworkSummaryFilter.DUE_TODAY
                        },
                    )
                },
            )
            SummaryMetricPill(
                label = stringResource(R.string.homework_summary_due_tomorrow),
                count = counts.dueTomorrow,
                tone = StatusTone.INFO,
                selected = activeSummaryFilter == HomeworkSummaryFilter.DUE_TOMORROW,
                testTag = "homework_stat_due_tomorrow",
                onClick = {
                    onSelectSummaryFilter(
                        if (activeSummaryFilter == HomeworkSummaryFilter.DUE_TOMORROW) {
                            HomeworkSummaryFilter.ALL
                        } else {
                            HomeworkSummaryFilter.DUE_TOMORROW
                        },
                    )
                },
            )
            SummaryMetricPill(
                label = stringResource(R.string.homework_summary_overdue),
                count = counts.overdue,
                tone = if (counts.overdue > 0) StatusTone.DANGER else StatusTone.NEUTRAL,
                selected = activeSummaryFilter == HomeworkSummaryFilter.OVERDUE,
                testTag = "homework_stat_overdue",
                onClick = {
                    onSelectSummaryFilter(
                        if (activeSummaryFilter == HomeworkSummaryFilter.OVERDUE) {
                            HomeworkSummaryFilter.ALL
                        } else {
                            HomeworkSummaryFilter.OVERDUE
                        },
                    )
                },
            )
            SummaryMetricPill(
                label = stringResource(R.string.homework_summary_this_week),
                count = counts.thisWeek,
                tone = StatusTone.SUCCESS,
                selected = activeSummaryFilter == HomeworkSummaryFilter.THIS_WEEK,
                testTag = "homework_stat_this_week",
                onClick = {
                    onSelectSummaryFilter(
                        if (activeSummaryFilter == HomeworkSummaryFilter.THIS_WEEK) {
                            HomeworkSummaryFilter.ALL
                        } else {
                            HomeworkSummaryFilter.THIS_WEEK
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun SummaryMetricPill(
    label: String,
    count: Int,
    tone: StatusTone,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val toneColors = rememberStatusToneColors(tone)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) toneColors.containerColor else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) toneColors.onContainerColor else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected || count > 0) toneColors.onContainerColor else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) toneColors.onContainerColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun HomeworkGroupHeader(
    title: String,
    testTag: String,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 4.dp)
            .semantics { heading() }
            .testTag(testTag),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpgradedHomeworkEntryCard(
    entry: DiaryEntry,
    isHindi: Boolean,
    isDemoSession: Boolean,
    nowMs: Long,
    isDone: Boolean,
    isUnread: Boolean,
    onToggleDone: (Boolean) -> Unit,
    onClick: () -> Unit,
) {
    val isDark = LocalGlassColors.current.isDark
    val subjectLabel = (if (isHindi) entry.subjectHi else entry.subjectEn)
        .ifBlank { if (isHindi) entry.subjectEn else entry.subjectHi }
        .trim()
    val subjectColors = SubjectPalette.colorsForSubject(subjectLabel, isDark = isDark)

    val kindLabel = when (entry.kind) {
        DiaryKind.HOMEWORK -> stringResource(R.string.homework_kind_homework)
        DiaryKind.NOTE -> stringResource(R.string.homework_kind_note)
        DiaryKind.UNSPECIFIED -> stringResource(R.string.homework_kind_diary)
    }
    val dueBadge = DiaryDueClassifier.classifyDueDate(rawDueDate = entry.dueDate, nowMs = nowMs)
    val formattedDueDate = ParentDisplayFormatters.formatDate(raw = entry.dueDate, isHindi = isHindi)
        .takeIf { it.isNotBlank() && it != "—" }
    val formattedAssignedDate = ParentDisplayFormatters.formatDate(raw = entry.assignedDate, isHindi = isHindi)
        .takeIf { it.isNotBlank() && it != "—" }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("homework_card_${entry.id}"),
        cornerRadius = 22.dp,
        onClick = onClick,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (isUnread && !isDone) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(10.dp)
                        .align(Alignment.CenterVertically)
                        .testTag("homework_unread_dot_${entry.id}"),
                ) {}
            }
            if (subjectLabel.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = subjectColors.containerColor,
                    border = BorderStroke(1.dp, subjectColors.borderColor),
                ) {
                    Text(
                        text = subjectLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = subjectColors.contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            StatusChip(
                text = kindLabel,
                tone = if (entry.kind == DiaryKind.HOMEWORK) StatusTone.INFO else StatusTone.NEUTRAL,
                cornerRadius = 10.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                textStyle = MaterialTheme.typography.labelSmall,
                modifier = Modifier.testTag("homework_kind_badge_${entry.id}"),
            )
            if (!isDone) {
                when (dueBadge) {
                    DiaryDueBadge.DUE_TODAY -> StatusChip(
                        text = stringResource(R.string.homework_due_today),
                        tone = StatusTone.WARNING,
                        icon = Icons.Rounded.Schedule,
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        textStyle = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.testTag("homework_due_badge_${entry.id}"),
                    )
                    DiaryDueBadge.DUE_TOMORROW -> StatusChip(
                        text = stringResource(R.string.homework_due_tomorrow),
                        tone = StatusTone.INFO,
                        icon = Icons.Rounded.Event,
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        textStyle = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.testTag("homework_due_badge_${entry.id}"),
                    )
                    DiaryDueBadge.OVERDUE -> StatusChip(
                        text = stringResource(R.string.homework_overdue),
                        tone = StatusTone.DANGER,
                        icon = Icons.Rounded.WarningAmber,
                        cornerRadius = 10.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        textStyle = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.testTag("homework_due_badge_${entry.id}"),
                    )
                    DiaryDueBadge.NONE -> Unit
                }
            }
            if (entry.hasAttachment) {
                StatusChip(
                    text = stringResource(R.string.homework_attachment_badge),
                    tone = StatusTone.NEUTRAL,
                    icon = Icons.Rounded.AttachFile,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    textStyle = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isHindi) entry.titleHi else entry.titleEn,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textDecoration = if (isDone) TextDecoration.LineThrough else null,
            color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )

        val description = (if (isHindi) entry.descriptionHi else entry.descriptionEn).trim()
        if (description.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        val metaParts = listOfNotNull(
            formattedAssignedDate?.let { stringResource(R.string.posted_on_format, it) },
            formattedDueDate?.let { stringResource(R.string.diary_due_date_format, it) },
        ).joinToString(" • ")
        if (metaParts.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = metaParts,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val doneToneColors = rememberStatusToneColors(
                    if (isDone) StatusTone.SUCCESS else StatusTone.NEUTRAL,
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDone) doneToneColors.containerColor else MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, if (isDone) doneToneColors.borderColor else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(role = Role.Checkbox) { onToggleDone(!isDone) }
                        .testTag("homework_done_toggle_${entry.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = stringResource(R.string.homework_mark_done_label),
                            tint = if (isDone) doneToneColors.onContainerColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.homework_mark_done_label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDone) doneToneColors.onContainerColor else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                if (isDemoSession) {
                    DemoBadge()
                }
            }

            Box(modifier = Modifier.padding(start = 8.dp)) {
                Text(
                    text = stringResource(R.string.homework_read_more),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
