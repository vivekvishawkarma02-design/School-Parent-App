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
private data class AttendanceDayDetailSelection(
    val day: AttendanceDay,
    val monthKey: String,
    val monthFallback: String,
)

@Immutable
private data class AttendanceStatusVisual(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceSummaryCard(
    data: AttendanceSummary,
    isHindi: Boolean,
) {
    val semantics = LocalSemanticColors.current
    val clampedPct = data.percentage.coerceIn(0, 100)
    val monthTitle = ParentDisplayFormatters.formatMonthYear(
        monthKeyOrLabel = data.monthKey.ifBlank { data.displayMonth(isHindi) },
        isHindi = isHindi,
        fallback = data.displayMonth(isHindi),
    )
    val rateLabel = if (data.days.isEmpty() && data.has30DaySummary) {
        stringResource(R.string.attendance_30d_summary_label)
    } else {
        stringResource(R.string.attendance_rate_label)
    }

    InfoCard(
        elevated = true,
        testTag = "attendance_summary_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md),
        ) {
            ProgressRing(
                progress = clampedPct / 100f,
                size = 68.dp,
                strokeWidth = 6.dp,
                indicatorColor = semantics.present,
                contentDescriptionText = "$rateLabel: $clampedPct%",
                testTag = "attendance_progress_ring",
            ) {
                Text(
                    text = "$clampedPct%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = semantics.present,
                    maxLines = 1,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (data.days.isEmpty() && monthTitle.isNotBlank()) {
                    Text(
                        text = monthTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = rateLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (data.totalDays30d > 0 || data.lastMarkedDate.isNotBlank()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .padding(top = DesignTokens.Spacing.xxs)
                            .testTag("attendance_30d_meta_row"),
                    ) {
                        if (data.totalDays30d > 0) {
                            Text(
                                text = stringResource(R.string.attendance_total_days_format, data.totalDays30d),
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
                                text = stringResource(R.string.attendance_last_marked_format, formattedLastMarked),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            DesignStatusChip(
                text = "${stringResource(R.string.attendance_present_label)}: ${data.presentCount}",
                tone = StatusTone.SUCCESS,
                icon = Icons.Rounded.CheckCircle,
            )
            DesignStatusChip(
                text = "${stringResource(R.string.attendance_absent_label)}: ${data.absentCount}",
                tone = StatusTone.DANGER,
                icon = Icons.Rounded.Cancel,
            )
            DesignStatusChip(
                text = "${stringResource(R.string.attendance_leave_label)}: ${data.leaveCount}",
                tone = StatusTone.WARNING,
                icon = Icons.Rounded.Schedule,
            )
            if (data.days.isNotEmpty() || data.holidayCount > 0) {
                DesignStatusChip(
                    text = "${stringResource(R.string.attendance_holiday_label)}: ${data.holidayCount}",
                    tone = StatusTone.NEUTRAL,
                    icon = Icons.Rounded.Event,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceEligibilityAndExportCard(
    data: AttendanceSummary,
    selectedChild: ChildSummary? = null,
    isHindi: Boolean,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showLeaveSheet by remember { mutableStateOf(false) }
    var pdfShareError by remember { mutableStateOf(false) }
    val eligibility = remember(data) {
        ParentReportPdfGenerator.calculateAttendanceEligibility(data, targetPct = 75)
    }
    val realChildName = selectedChild?.child?.displayName(isHindi)?.takeIf { it.isNotBlank() }
        ?: data.childId.ifBlank { "Student" }
    val realSchoolName = selectedChild?.child?.displaySchool(isHindi)?.takeIf { it.isNotBlank() }
        ?: "School Parent Suite"
    InfoCard(
        elevated = false,
        testTag = "attendance_eligibility_banner",
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            val eligibilityText = when (eligibility.statusKind) {
                1 -> parentUiFmt(isHindi, "75% पात्रता स्थिति: सुरक्षित — अभी {0} दिन का सुरक्षित बफ़र उपलब्ध है।", "75% Eligibility: On Track — {0} safe buffer day(s) remaining.", eligibility.safeAbsencesRemaining)
                -1 -> parentUiFmt(isHindi, "75% पात्रता चेतावनी: लक्ष्य पाने के लिए लगातार {0} दिन उपस्थिति ज़रूरी है।", "75% Target Alert: Attend {0} consecutive school day(s) to qualify.", eligibility.neededConsecutivePresent)
                else -> parentUiStr(isHindi, "75% पात्रता कैलकुलेटर: दैनिक रजिस्टर सिंक होते ही लक्ष्य स्थिति अपडेट होगी।", "75% Eligibility Tracker: Automatically calculates safe buffer once daily register syncs.")
            }
            Text(
                text = eligibilityText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                SecondaryButton(
                    text = parentUiStr(isHindi, "अवकाश अनुरोध", "Apply Leave"),
                    onClick = { showLeaveSheet = true },
                    testTag = "attendance_apply_leave_button",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "सारांश शेयर करें", "Share Summary"),
                    onClick = {
                        val summaryText = buildString {
                            appendLine("$realSchoolName · $realChildName")
                            appendLine(parentUiFmt(isHindi, "उपस्थिति सारांश ({0})", "Attendance Summary ({0})", data.displayMonth(isHindi)))
                            appendLine("${data.percentage}% | Present: ${data.presentCount}, Absent: ${data.absentCount}, Leave: ${data.leaveCount}")
                            appendLine(eligibilityText)
                        }
                        runCatching {
                            val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Attendance Summary")
                                putExtra(android.content.Intent.EXTRA_TEXT, summaryText)
                            }
                            context.startActivity(android.content.Intent.createChooser(sendIntent, parentUiStr(isHindi, "उपस्थिति साझा करें", "Share Attendance")))
                        }
                    },
                    testTag = "attendance_share_summary_btn",
                )
                SecondaryButton(
                    text = parentUiStr(isHindi, "रिपोर्ट PDF", "Export PDF"),
                    onClick = {
                        val pdfBytes = ParentReportPdfGenerator.buildAttendanceReportPdfBytes(
                            childName = realChildName,
                            schoolName = realSchoolName,
                            summary = data,
                            targetPct = 75,
                            context = context,
                            isHindi = isHindi,
                        )
                        val shared = ParentReportPdfGenerator.writePdfAndShare(
                            context = context,
                            fileName = "attendance_${data.monthKey.ifBlank { "summary" }}.pdf",
                            pdfBytes = pdfBytes,
                            chooserTitle = parentUiStr(isHindi, "उपस्थिति PDF साझा करें", "Share Attendance PDF"),
                            shareSubject = "Attendance Report PDF",
                            shareText = parentUiStr(isHindi, "छात्र की उपस्थिति रिपोर्ट PDF संलग्न है।", "Attached student attendance summary PDF."),
                        )
                        pdfShareError = !shared
                    },
                    testTag = "attendance_export_pdf_btn",
                )
            }
            if (pdfShareError) {
                StatusMessageBox(
                    tone = StatusTone.WARNING,
                    message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this report."),
                )
            }
        }
    }
    if (showLeaveSheet) {
        ParentFeedbackModalSheet(
            summary = selectedChild,
            isHindi = isHindi,
            initialCategory = ParentFeedbackCategory.LEAVE,
            onDismiss = { showLeaveSheet = false },
        )
    }
}

@Composable
private fun AttendanceRecentCalendarCard(
    grid: AttendanceMonthGrid,
    gridIdx: Int,
    recentCount: Int,
    isHindi: Boolean,
    onSelectDay: (AttendanceDay) -> Unit,
) {
    InfoCard(
        elevated = false,
        testTag = if (gridIdx == 0) {
            "attendance_recent_calendar_card"
        } else {
            "attendance_recent_calendar_card_$gridIdx"
        },
    ) {
        Text(
            text = stringResource(R.string.attendance_recent_calendar_title, recentCount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        val gridMonthTitle = ParentDisplayFormatters.formatMonthYear(
            monthKeyOrLabel = grid.monthKey,
            isHindi = isHindi,
            fallback = parentUiStr(isHindi, grid.monthLabelHi, grid.monthLabelEn),
        )
        if (gridMonthTitle.isNotBlank()) {
            Text(
                text = gridMonthTitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        AttendanceWeekdayHeader()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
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
                cellTagPrefix = if (gridIdx == 0) "attendance_day_cell_" else "attendance_recent_day_cell_${gridIdx}_",
                onSelectDay = onSelectDay,
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        AttendanceLegendRow(showTestTag = gridIdx == 0)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceRecentDaysChipCard(
    data: AttendanceSummary,
    isHindi: Boolean,
) {
    InfoCard(
        elevated = false,
        testTag = "attendance_recent_days_card",
    ) {
        Text(
            text = stringResource(R.string.attendance_recent_days_title, data.recentDays.size),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        ) {
            data.recentDays.forEachIndexed { idx, recentDay ->
                val visual = rememberAttendanceStatusVisual(recentDay.status)
                val dateText = ParentDisplayFormatters.formatDate(
                    raw = recentDay.date,
                    isHindi = isHindi,
                    compact = true,
                )
                val codeLabel = recentDay.rawStatus.ifBlank { visual.code }
                val chipLabel = if (dateText.isNotBlank() && dateText != "—") {
                    "$dateText • $codeLabel"
                } else {
                    codeLabel
                }
                DesignStatusChip(
                    text = chipLabel,
                    tone = visual.tone,
                    icon = visual.icon,
                    testTag = "attendance_recent_day_chip_$idx",
                )
            }
        }
    }
}

@Composable
private fun AttendanceMonthCalendarCard(
    data: AttendanceSummary,
    canGoPrev: Boolean,
    canGoNext: Boolean,
    isHindi: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (AttendanceDay) -> Unit,
) {
    InfoCard(
        elevated = false,
        testTag = "attendance_month_card",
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
                    monthKeyOrLabel = data.monthKey.ifBlank { data.displayMonth(isHindi) },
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
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        AttendanceWeekdayHeader()
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        AttendanceCalendarGrid(
            firstDayOffset = data.firstDayOffset,
            days = data.days,
            cellTagPrefix = "attendance_day_cell_",
            onSelectDay = onSelectDay,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
        Text(
            text = stringResource(R.string.attendance_tap_day_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        AttendanceLegendRow(showTestTag = true)
    }
}

@Composable
private fun AttendanceWeekdayHeader() {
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
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        weekdayLabels.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttendanceLegendRow(showTestTag: Boolean) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (showTestTag) Modifier.testTag("attendance_legend_row") else Modifier),
    ) {
        DesignStatusChip(
            text = "${stringResource(R.string.attendance_code_present)} • ${stringResource(R.string.attendance_present_label)}",
            tone = StatusTone.SUCCESS,
            icon = Icons.Rounded.CheckCircle,
        )
        DesignStatusChip(
            text = "${stringResource(R.string.attendance_code_absent)} • ${stringResource(R.string.attendance_absent_label)}",
            tone = StatusTone.DANGER,
            icon = Icons.Rounded.Cancel,
        )
        DesignStatusChip(
            text = "${stringResource(R.string.attendance_code_leave)} • ${stringResource(R.string.attendance_leave_label)}",
            tone = StatusTone.WARNING,
            icon = Icons.Rounded.Schedule,
        )
        DesignStatusChip(
            text = "${stringResource(R.string.attendance_code_holiday)} • ${stringResource(R.string.attendance_holiday_label)}",
            tone = StatusTone.NEUTRAL,
            icon = Icons.Rounded.Event,
        )
    }
}

@Composable
private fun AttendanceAbsentDaysCard(
    absentEntries: List<AttendanceAbsentEntry>,
    monthFallback: String,
    isHindi: Boolean,
    onSelectAbsent: (AttendanceAbsentEntry) -> Unit,
) {
    InfoCard(
        elevated = false,
        testTag = "attendance_absent_days_card",
    ) {
        Text(
            text = stringResource(R.string.attendance_absent_days_title, absentEntries.size),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        if (absentEntries.isEmpty()) {
            Text(
                text = stringResource(R.string.attendance_no_absent_days),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            absentEntries.forEachIndexed { idx, entry ->
                val dateLabel = if (entry.rawDate.isNotBlank()) {
                    ParentDisplayFormatters.formatDate(entry.rawDate, isHindi = isHindi)
                } else {
                    ScreenViewStateMappers.formatDaySheetDate(
                        day = AttendanceDay(entry.dayOfMonth, AttendanceStatus.ABSENT),
                        monthKey = entry.monthKey,
                        monthFallback = monthFallback,
                        isHindi = isHindi,
                    )
                }
                ListItemRow(
                    title = dateLabel,
                    leadingIcon = Icons.Rounded.Cancel,
                    leadingTint = MaterialTheme.colorScheme.error,
                    trailing = {
                        DesignStatusChip(
                            text = stringResource(R.string.status_absent),
                            tone = StatusTone.DANGER,
                            icon = Icons.Rounded.Cancel,
                        )
                    },
                    onClick = if (entry.dayOfMonth > 0) ({ onSelectAbsent(entry) }) else null,
                    testTag = "attendance_absent_row_$idx",
                )
            }
        }
    }
}

@Composable
private fun AttendanceCalendarGrid(
    firstDayOffset: Int,
    days: List<AttendanceDay>,
    cellTagPrefix: String,
    onSelectDay: (AttendanceDay) -> Unit,
) {
    val totalSlots = firstDayOffset + days.size
    val rows = (totalSlots + 6) / 7
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)) {
        for (rowIdx in 0 until rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            ) {
                for (colIdx in 0 until 7) {
                    val slot = rowIdx * 7 + colIdx
                    val dayIndex = slot - firstDayOffset
                    if (dayIndex in days.indices) {
                        val day = days[dayIndex]
                        CalendarDayCell(
                            day = day,
                            testTag = "$cellTagPrefix${day.dayOfMonth}",
                            onClick = { onSelectDay(day) },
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
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visual = rememberAttendanceStatusVisual(day.status)
    val toneColors = rememberStatusToneColors(visual.tone)
    val shape = RoundedCornerShape(DesignTokens.Radius.sm)
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = DesignTokens.Touch.minTarget)
            .clip(shape)
            .background(toneColors.containerColor)
            .border(1.dp, toneColors.borderColor, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = "${day.dayOfMonth}: ${visual.label} (${visual.code})"
            }
            .testTag(testTag)
            .padding(vertical = DesignTokens.Spacing.xxs, horizontal = 1.dp),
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
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = visual.code,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = toneColors.onContainerColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun rememberAttendanceStatusVisual(status: AttendanceStatus): AttendanceStatusVisual {
    return when (status) {
        AttendanceStatus.PRESENT -> AttendanceStatusVisual(
            tone = StatusTone.SUCCESS,
            code = stringResource(R.string.attendance_code_present),
            label = stringResource(R.string.status_present),
            icon = Icons.Rounded.CheckCircle,
        )
        AttendanceStatus.ABSENT -> AttendanceStatusVisual(
            tone = StatusTone.DANGER,
            code = stringResource(R.string.attendance_code_absent),
            label = stringResource(R.string.status_absent),
            icon = Icons.Rounded.Cancel,
        )
        AttendanceStatus.LEAVE -> AttendanceStatusVisual(
            tone = StatusTone.WARNING,
            code = stringResource(R.string.attendance_code_leave),
            label = stringResource(R.string.status_leave),
            icon = Icons.Rounded.Schedule,
        )
        AttendanceStatus.HOLIDAY -> AttendanceStatusVisual(
            tone = StatusTone.NEUTRAL,
            code = stringResource(R.string.attendance_code_holiday),
            label = stringResource(R.string.status_holiday),
            icon = Icons.Rounded.Event,
        )
        AttendanceStatus.NO_DATA -> AttendanceStatusVisual(
            tone = StatusTone.NEUTRAL,
            code = stringResource(R.string.attendance_code_no_data),
            label = stringResource(R.string.status_no_data),
            icon = Icons.Rounded.Event,
        )
    }
}
