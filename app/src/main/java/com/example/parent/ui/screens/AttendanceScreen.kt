package com.example.parent.ui.screens

import com.example.parent.util.ParentReportPdfGenerator

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.AttendanceCalendarBuilder
import com.example.parent.data.AttendanceMonthGrid
import com.example.parent.data.DataErrorKind
import com.example.parent.model.AttendanceDay
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.AttendanceSummary
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentFeedbackCategory
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignKeyValueRow
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.ListItemRow
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ProgressRing
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LocalSemanticColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberStatusToneColors
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

@Immutable
internal data class AttendanceDayDetailSelection(
    val day: AttendanceDay,
    val monthKey: String,
    val monthFallback: String,
)

@Immutable
internal data class AttendanceStatusVisual(
    val tone: StatusTone,
    val code: String,
    val label: String,
    val icon: ImageVector,
)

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
    selectedChild: ChildSummary? = null,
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
    isOffline: Boolean = false,
) {
    var selectedDayDetail by remember { mutableStateOf<AttendanceDayDetailSelection?>(null) }

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("attendance_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("attendance_list"),
                contentPadding = PaddingValues(
                    start = DesignTokens.Spacing.screenMargin,
                    end = DesignTokens.Spacing.screenMargin,
                    top = DesignTokens.Spacing.sm,
                    bottom = scrollBottomPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            ) {
                item(key = "header") {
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

                if (isOffline) {
                    item(key = "offline_banner") {
                        OfflineBanner(onRetry = onRefresh)
                    }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") {
                        DesignUpdateRequiredCard()
                    }
                    return@LazyColumn
                }

                when (attendanceState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(
                            testTag = "attendance_loading_skeleton",
                            cardCount = 3,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.EventBusy,
                            title = stringResource(R.string.empty_attendance_title),
                            subtitle = stringResource(R.string.empty_attendance_subtitle),
                            testTag = "attendance_empty_state",
                        )
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "attendance_error_state",
                            retryTestTag = "attendance_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    is ScreenDataState.Content -> {
                        val data = attendanceState.data
                        item(key = "summary") {
                            AttendanceSummaryCard(data = data, isHindi = isHindi)
                        }

                        if (data.days.isEmpty() && data.recentDays.isNotEmpty()) {
                            val recentGrids = AttendanceCalendarBuilder.buildGrids(data)
                            if (recentGrids.isNotEmpty()) {
                                itemsIndexed(
                                    items = recentGrids,
                                    key = { idx, grid -> "recent_grid_${grid.monthKey}_$idx" },
                                ) { gridIdx, grid ->
                                    AttendanceRecentCalendarCard(
                                        grid = grid,
                                        gridIdx = gridIdx,
                                        recentCount = data.recentDays.size,
                                        isHindi = isHindi,
                                        onSelectDay = { day ->
                                            selectedDayDetail = AttendanceDayDetailSelection(
                                                day = day,
                                                monthKey = grid.monthKey,
                                                monthFallback = parentUiStr(isHindi, grid.monthLabelHi, grid.monthLabelEn),
                                            )
                                        },
                                    )
                                }
                            } else {
                                item(key = "recent_days_chips") {
                                    AttendanceRecentDaysChipCard(data = data, isHindi = isHindi)
                                }
                            }
                        }

                        if (data.days.isNotEmpty()) {
                            item(key = "month_calendar") {
                                AttendanceMonthCalendarCard(
                                    data = data,
                                    canGoPrev = canGoPrev,
                                    canGoNext = canGoNext,
                                    isHindi = isHindi,
                                    onPrevMonth = onPrevMonth,
                                    onNextMonth = onNextMonth,
                                    onSelectDay = { day ->
                                        selectedDayDetail = AttendanceDayDetailSelection(
                                            day = day,
                                            monthKey = data.monthKey,
                                            monthFallback = data.displayMonth(isHindi),
                                        )
                                    },
                                )
                            }
                        }

                        val absentEntries = ScreenViewStateMappers.extractAbsentDays(data)
                        item(key = "absent_days") {
                            AttendanceAbsentDaysCard(
                                absentEntries = absentEntries,
                                monthFallback = data.displayMonth(isHindi),
                                isHindi = isHindi,
                                onSelectAbsent = { entry ->
                                    if (entry.dayOfMonth > 0) {
                                        selectedDayDetail = AttendanceDayDetailSelection(
                                            day = AttendanceDay(entry.dayOfMonth, AttendanceStatus.ABSENT),
                                            monthKey = entry.monthKey.ifBlank { data.monthKey },
                                            monthFallback = data.displayMonth(isHindi),
                                        )
                                    }
                                },
                            )
                        }

                        item(key = "eligibility_and_export") {
                            AttendanceEligibilityAndExportCard(
                                data = data,
                                selectedChild = selectedChild,
                                isHindi = isHindi,
                            )
                        }
                    }
                }
            }
        }
    }

    val activeDetail = selectedDayDetail
    if (activeDetail != null) {
        val visual = rememberAttendanceStatusVisual(activeDetail.day.status)
        val formattedDate = ScreenViewStateMappers.formatDaySheetDate(
            day = activeDetail.day,
            monthKey = activeDetail.monthKey,
            monthFallback = activeDetail.monthFallback,
            isHindi = isHindi,
        )
        val monthLabel = ParentDisplayFormatters.formatMonthYear(
            monthKeyOrLabel = activeDetail.monthKey.ifBlank { activeDetail.monthFallback },
            isHindi = isHindi,
            fallback = activeDetail.monthFallback,
        )
        FormModalSheet(
            title = stringResource(R.string.attendance_day_detail_title),
            subtitle = formattedDate,
            onDismissRequest = { selectedDayDetail = null },
            testTag = "attendance_day_detail_sheet",
            actions = {
                PrimaryButton(
                    text = stringResource(R.string.close_label),
                    onClick = { selectedDayDetail = null },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "attendance_day_detail_close_button",
                )
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
                DesignStatusChip(
                    text = visual.label,
                    tone = visual.tone,
                    icon = visual.icon,
                    testTag = "attendance_day_detail_status_chip",
                )
                DesignKeyValueRow(
                    label = stringResource(R.string.attendance_day_detail_status_label),
                    value = visual.label,
                )
                DesignKeyValueRow(
                    label = stringResource(R.string.attendance_day_detail_code_label),
                    value = visual.code,
                )
                if (monthLabel.isNotBlank()) {
                    DesignKeyValueRow(
                        label = stringResource(R.string.attendance_day_detail_month_label),
                        value = monthLabel,
                    )
                }
            }
        }
    }
}

