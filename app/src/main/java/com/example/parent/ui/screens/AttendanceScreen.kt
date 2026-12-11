package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.AttendanceCalendarBuilder
import com.example.parent.data.DataErrorKind
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.GlassAppUpdateRequiredCard
import com.example.parent.ui.theme.GlassEmptyStateCard
import com.example.parent.ui.theme.GlassErrorStateCard
import com.example.parent.ui.theme.GlassLoadingStateList
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusChip
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.rememberStatusToneColors
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    summary: AttendanceSummary?,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    isHindi: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
    attendanceState: ScreenDataState<AttendanceSummary> = when {
        summary == null -> ScreenDataState.Empty
        !summary.hasAnyData -> ScreenDataState.Empty
        else -> ScreenDataState.Content(summary)
    },
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
) {
    val reduceMotion = LocalReduceMotion.current
    val semantics = LocalSemanticColors.current
    val scrollBottomPadding = rememberScrollBottomPadding()

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("attendance_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("attendance_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                AppTopHeader(
                    title = stringResource(R.string.attendance_title),
                    titleStyle = MaterialTheme.typography.headlineSmall,
                    showDemoBadge = isDemoSession,
                    applySystemTopInsets = true,
                    headerTestTag = "attendance_section_header",
                    horizontalPadding = 0.dp,
                    topSpacingAfterInset = 0.dp,
                    bottomSpacing = 0.dp,
                )
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }
                AnimatedContent(
                    targetState = attendanceState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "attendance_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "attendance_loading_skeleton",
                            cardCount = 3,
                        )

                        ScreenDataState.Empty -> GlassEmptyStateCard(
                            icon = Icons.Rounded.EventBusy,
                            title = stringResource(R.string.empty_attendance_title),
                            subtitle = stringResource(R.string.empty_attendance_subtitle),
                            testTag = "attendance_empty_state",
                        )

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "attendance_error_state",
                            retryTestTag = "attendance_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            val data = state.data
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                StaggeredGlassEntrance(index = 0) {
                                    LiquidGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        elevated = true,
                                        cornerRadius = 24.dp,
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            val monthTitle = ParentDisplayFormatters.formatMonthYear(
                                                monthKeyOrLabel = data.monthKey.ifBlank { data.displayMonth(isHindi) },
                                                isHindi = isHindi,
                                                fallback = data.displayMonth(isHindi),
                                            )
                                            if (data.days.isEmpty() && monthTitle.isNotBlank()) {
                                                Text(
                                                    text = monthTitle,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                            }
                                            val rateLabel = if (data.days.isEmpty() && data.has30DaySummary) {
                                                stringResource(R.string.attendance_30d_summary_label)
                                            } else {
                                                stringResource(R.string.attendance_rate_label)
                                            }
                                            Text(
                                                text = rateLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = "${data.percentage}%",
                                                style = MaterialTheme.typography.displaySmall,
                                                fontWeight = FontWeight.Bold,
                                                color = semantics.present,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { (data.percentage / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(50)),
                                            color = semantics.present,
                                        )
                                        Spacer(modifier = Modifier.height(14.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            StatusChip(
                                                text = "${stringResource(R.string.attendance_present_label)}: ${data.presentCount}",
                                                tone = StatusTone.SUCCESS,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                            StatusChip(
                                                text = "${stringResource(R.string.attendance_absent_label)}: ${data.absentCount}",
                                                tone = StatusTone.DANGER,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                            StatusChip(
                                                text = "${stringResource(R.string.attendance_leave_label)}: ${data.leaveCount}",
                                                tone = StatusTone.WARNING,
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                            if (data.days.isNotEmpty() || data.holidayCount > 0) {
                                                StatusChip(
                                                    text = "${stringResource(R.string.attendance_holiday_label)}: ${data.holidayCount}",
                                                    tone = StatusTone.NEUTRAL,
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                        if (data.totalDays30d > 0 || data.lastMarkedDate.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.testTag("attendance_30d_meta_row"),
                                            ) {
                                                if (data.totalDays30d > 0) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.attendance_total_days_format,
                                                            data.totalDays30d,
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                val formattedLastMarked = ParentDisplayFormatters.formatDate(
                                                    raw = data.lastMarkedDate,
                                                    isHindi = isHindi,
                                                )
                                                if (formattedLastMarked.isNotBlank() && formattedLastMarked != "—") {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.attendance_last_marked_format,
                                                            formattedLastMarked,
                                                        ),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (data.days.isEmpty() && data.recentDays.isNotEmpty()) {
                                    val recentGrids = AttendanceCalendarBuilder.buildGrids(data)
                                    if (recentGrids.isNotEmpty()) {
                                        val weekdayLabels = listOf(
                                            stringResource(R.string.day_mon),
                                            stringResource(R.string.day_tue),
                                            stringResource(R.string.day_wed),
                                            stringResource(R.string.day_thu),
                                            stringResource(R.string.day_fri),
                                            stringResource(R.string.day_sat),
                                            stringResource(R.string.day_sun),
                                        )
                                        recentGrids.forEachIndexed { gridIdx, grid ->
                                            StaggeredGlassEntrance(index = gridIdx + 1) {
                                                LiquidGlassCard(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag(
                                                            if (gridIdx == 0) {
                                                                "attendance_recent_calendar_card"
                                                            } else {
                                                                "attendance_recent_calendar_card_$gridIdx"
                                                            },
                                                        ),
                                                    cornerRadius = 24.dp,
                                                ) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.attendance_recent_calendar_title,
                                                            data.recentDays.size,
                                                        ),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                    )
                                                    val gridMonthTitle = ParentDisplayFormatters.formatMonthYear(
                                                        monthKeyOrLabel = grid.monthKey,
                                                        isHindi = isHindi,
                                                        fallback = if (isHindi) grid.monthLabelHi else grid.monthLabelEn,
                                                    )
                                                    if (gridMonthTitle.isNotBlank()) {
                                                        Text(
                                                            text = gridMonthTitle,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.SemiBold,
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.height(10.dp))
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp),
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
                                                    Column(
                                                        modifier = Modifier.testTag(
                                                            if (gridIdx == 0) {
                                                                "attendance_recent_calendar_grid"
                                                            } else {
                                                                "attendance_recent_calendar_grid_$gridIdx"
                                                            },
                                                        ),
                                                    ) {
                                                        AttendanceCalendarGrid(
                                                            firstDayOffset = grid.firstDayOffset,
                                                            days = grid.days,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        StaggeredGlassEntrance(index = 1) {
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("attendance_recent_days_card"),
                                                cornerRadius = 24.dp,
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.attendance_recent_days_title,
                                                        data.recentDays.size,
                                                    ),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                FlowRow(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    data.recentDays.forEachIndexed { idx, recentDay ->
                                                        val chipTone = when (recentDay.status) {
                                                            AttendanceStatus.PRESENT -> StatusTone.SUCCESS
                                                            AttendanceStatus.ABSENT -> StatusTone.DANGER
                                                            AttendanceStatus.LEAVE -> StatusTone.WARNING
                                                            AttendanceStatus.HOLIDAY,
                                                            AttendanceStatus.NO_DATA,
                                                            -> StatusTone.NEUTRAL
                                                        }
                                                        val dateText = ParentDisplayFormatters.formatDate(
                                                            raw = recentDay.date,
                                                            isHindi = isHindi,
                                                            compact = true,
                                                        )
                                                        val codeLabel = recentDay.rawStatus.ifBlank {
                                                            stringResource(R.string.attendance_code_no_data)
                                                        }
                                                        val chipLabel = if (dateText.isNotBlank()) {
                                                            "$dateText • $codeLabel"
                                                        } else {
                                                            codeLabel
                                                        }
                                                        StatusChip(
                                                            text = chipLabel,
                                                            tone = chipTone,
                                                            cornerRadius = 12.dp,
                                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                            modifier = Modifier.testTag("attendance_recent_day_chip_$idx"),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (data.days.isNotEmpty()) {
                                    StaggeredGlassEntrance(index = 1) {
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
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("attendance_prev_month"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                        contentDescription = stringResource(R.string.cd_prev_month),
                                                    )
                                                }
                                                Text(
                                                    text = ParentDisplayFormatters.formatMonthYear(
                                                        monthKeyOrLabel = data.monthKey.ifBlank {
                                                            data.displayMonth(isHindi)
                                                        },
                                                        isHindi = isHindi,
                                                        fallback = data.displayMonth(isHindi),
                                                    ),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("attendance_month_label"),
                                                )
                                                IconButton(
                                                    onClick = onNextMonth,
                                                    enabled = canGoNext,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("attendance_next_month"),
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
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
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
                                            AttendanceCalendarGrid(
                                                firstDayOffset = data.firstDayOffset,
                                                days = data.days,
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
    }
}



@Composable
private fun AttendanceCalendarGrid(
    firstDayOffset: Int,
    days: List<AttendanceDay>,
) {
    val totalSlots = firstDayOffset + days.size
    val rows = (totalSlots + 6) / 7

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (rowIdx in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (colIdx in 0 until 7) {
                    val slot = rowIdx * 7 + colIdx
                    val dayIndex = slot - firstDayOffset
                    if (dayIndex in days.indices) {
                        CalendarDayCell(
                            day = days[dayIndex],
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
    val (tone, code, statusLabel) = when (day.status) {
        AttendanceStatus.PRESENT -> Triple(
            StatusTone.SUCCESS,
            stringResource(R.string.attendance_code_present),
            stringResource(R.string.status_present),
        )
        AttendanceStatus.ABSENT -> Triple(
            StatusTone.DANGER,
            stringResource(R.string.attendance_code_absent),
            stringResource(R.string.status_absent),
        )
        AttendanceStatus.LEAVE -> Triple(
            StatusTone.WARNING,
            stringResource(R.string.attendance_code_leave),
            stringResource(R.string.status_leave),
        )
        AttendanceStatus.HOLIDAY -> Triple(
            StatusTone.NEUTRAL,
            stringResource(R.string.attendance_code_holiday),
            stringResource(R.string.status_holiday),
        )
        AttendanceStatus.NO_DATA -> Triple(
            StatusTone.NEUTRAL,
            stringResource(R.string.attendance_code_no_data),
            stringResource(R.string.status_no_data),
        )
    }

    val toneColors = rememberStatusToneColors(tone)
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .clip(shape)
            .background(toneColors.containerColor)
            .border(1.dp, toneColors.borderColor, shape)
            .semantics {
                contentDescription = "${day.dayOfMonth}: $statusLabel ($code)"
            }
            .padding(vertical = 4.dp, horizontal = 2.dp),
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
                color = toneColors.onContainerColor,
                maxLines = 1,
            )
            Text(
                text = code,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = toneColors.onContainerColor,
                maxLines = 1,
            )
        }
    }
}
