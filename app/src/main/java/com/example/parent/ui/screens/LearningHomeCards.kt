package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.model.CalendarItem
import com.example.parent.model.Timetable
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.SubjectPalette
import com.example.parent.ui.theme.rememberStatusToneColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeTimetableCard(
    timetable: Timetable,
    isHindi: Boolean,
    showDemoBadge: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val todayWeekday = LearningScheduleHelpers.istDayOfWeekMon1(nowMs)
    val todaySchedule = timetable.days.firstOrNull { it.day == todayWeekday }
    val previewPeriods = todaySchedule?.periods?.take(3).orEmpty()
    val toneColors = rememberStatusToneColors(StatusTone.INFO)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_card_timetable"),
        elevated = true,
        cornerRadius = 24.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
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
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = stringResource(R.string.home_card_timetable_title),
                        tint = toneColors.onContainerColor,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_card_timetable_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_card_timetable_view_all),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (showDemoBadge) {
                            DemoBadge()
                        }
                    }
                }

                if (previewPeriods.isEmpty()) {
                    Text(
                        text = if (todayWeekday == 7) {
                            stringResource(R.string.home_card_timetable_sunday_note)
                        } else {
                            stringResource(R.string.tap_to_view)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    previewPeriods.forEach { period ->
                        val timeText = LearningScheduleHelpers.formatPeriodTimeRange12h(period.time, isHindi)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${period.n}. ${period.subject}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (timeText.isNotBlank()) {
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeCalendarNextCard(
    calendarItems: List<CalendarItem>,
    isHindi: Boolean,
    showDemoBadge: Boolean,
    nowMs: Long,
    onClick: () -> Unit,
) {
    val nextItem = LearningScheduleHelpers.nextUpcomingCalendarItem(calendarItems, nowMs) ?: return
    val visual = SubjectPalette.visualForCalendarKind(nextItem.item.kind)
    val toneColors = rememberStatusToneColors(visual.tone)
    val dateText = LearningScheduleHelpers.formatCalendarDateRange(nextItem.item, isHindi = isHindi)
    val daysBadge = when {
        nextItem.isOngoingToday || nextItem.daysUntilStart == 0L -> stringResource(R.string.home_card_next_calendar_today)
        nextItem.daysUntilStart == 1L -> stringResource(R.string.home_card_next_calendar_tomorrow)
        else -> stringResource(R.string.home_card_next_calendar_days_left, nextItem.daysUntilStart.toInt())
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_card_calendar"),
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
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = stringResource(R.string.home_card_next_calendar_title),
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
                        text = stringResource(R.string.home_card_next_calendar_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StatusChip(
                            text = daysBadge,
                            tone = visual.tone,
                            icon = visual.icon,
                            cornerRadius = 10.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            textStyle = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.testTag("home_calendar_days_badge"),
                        )
                        if (showDemoBadge) {
                            DemoBadge()
                        }
                    }
                }
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = nextItem.item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$dateText • ${calendarKindLabel(nextItem.item.kind)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
