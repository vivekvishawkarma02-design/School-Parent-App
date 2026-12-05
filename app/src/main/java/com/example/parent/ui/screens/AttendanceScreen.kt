package com.example.parent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.ui.theme.AbsentRose
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.HolidaySlate
import com.example.parent.ui.theme.LeaveAmber
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.PresentEmerald

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceScreen(
    summary: AttendanceSummary?,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    isHindi: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.attendance_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                DemoBadge()
            }
        }

        if (summary != null) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    cornerRadius = 24.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.attendance_rate_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${summary.percentage}%",
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.Bold,
                                color = PresentEmerald,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (summary.percentage / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = PresentEmerald,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        StatBadgePill(
                            label = "${stringResource(R.string.attendance_present_label)}: ${summary.presentCount}",
                            color = PresentEmerald,
                        )
                        StatBadgePill(
                            label = "${stringResource(R.string.attendance_absent_label)}: ${summary.absentCount}",
                            color = AbsentRose,
                        )
                        StatBadgePill(
                            label = "${stringResource(R.string.attendance_leave_label)}: ${summary.leaveCount}",
                            color = LeaveAmber,
                        )
                        StatBadgePill(
                            label = "${stringResource(R.string.attendance_holiday_label)}: ${summary.holidayCount}",
                            color = HolidaySlate,
                        )
                    }
                }
            }

            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = onPrevMonth,
                            enabled = canGoPrev,
                            modifier = Modifier.testTag("attendance_prev_month"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_prev_month),
                            )
                        }
                        Text(
                            text = summary.displayMonth(isHindi),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("attendance_month_label"),
                        )
                        IconButton(
                            onClick = onNextMonth,
                            enabled = canGoNext,
                            modifier = Modifier.testTag("attendance_next_month"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_month),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val weekdayLabels = listOf(
                        stringResource(R.string.day_mon),
                        stringResource(R.string.day_tue),
                        stringResource(R.string.day_wed),
                        stringResource(R.string.day_thu),
                        stringResource(R.string.day_fri),
                        stringResource(R.string.day_sat),
                        stringResource(R.string.day_sun),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekdayLabels.forEach { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    AttendanceCalendarGrid(summary = summary)
                }
            }
        }
    }
}

@Composable
private fun StatBadgePill(
    label: String,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AttendanceCalendarGrid(summary: AttendanceSummary) {
    val totalSlots = summary.firstDayOffset + summary.days.size
    val rows = (totalSlots + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (rowIdx in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (colIdx in 0 until 7) {
                    val slot = rowIdx * 7 + colIdx
                    val dayIndex = slot - summary.firstDayOffset
                    if (dayIndex in summary.days.indices) {
                        CalendarDayCell(
                            day = summary.days[dayIndex],
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: AttendanceDay,
    modifier: Modifier = Modifier,
) {
    val (color, code, statusLabel) = when (day.status) {
        AttendanceStatus.PRESENT -> Triple(
            PresentEmerald,
            stringResource(R.string.attendance_code_present),
            stringResource(R.string.status_present),
        )
        AttendanceStatus.ABSENT -> Triple(
            AbsentRose,
            stringResource(R.string.attendance_code_absent),
            stringResource(R.string.status_absent),
        )
        AttendanceStatus.LEAVE -> Triple(
            LeaveAmber,
            stringResource(R.string.attendance_code_leave),
            stringResource(R.string.status_leave),
        )
        AttendanceStatus.HOLIDAY -> Triple(
            HolidaySlate,
            stringResource(R.string.attendance_code_holiday),
            stringResource(R.string.status_holiday),
        )
    }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .aspectRatio(0.92f)
            .clip(shape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.40f), shape)
            .semantics {
                contentDescription = "${day.dayOfMonth}: $statusLabel ($code)"
            }
            .padding(vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = day.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = code,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
            )
        }
    }
}
