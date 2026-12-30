package com.example.parent.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewDay
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.FreeBreakfast
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.Timetable
import com.example.parent.model.TimetableDay
import com.example.parent.model.TimetablePeriod
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.SubjectPalette
import com.example.parent.util.ParentReportPdfGenerator
import com.example.parent.util.ParentSchedulePdfExports
import kotlinx.coroutines.delay
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableScreen(
    timetable: Timetable?,
    classLabel: String,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    timetableState: ScreenDataState<Timetable> =
        if (timetable == null || !timetable.hasAnyPeriods) ScreenDataState.Empty else ScreenDataState.Content(timetable),
    childStatus: ChildEnrollmentStatus = ChildEnrollmentStatus.ACTIVE,
    readOnlyUntilMs: Long? = null,
    leftDateLabel: String = "",
    summaryUpdatedAtMs: Long = 0L,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    nowMsProvider: () -> Long = System::currentTimeMillis,
    enableLiveTicker: Boolean = true,
    isOffline: Boolean = false,
    childName: String = "",
    schoolName: String = "",
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var liveNowMs by remember { mutableLongStateOf(nowMsProvider()) }

    if (enableLiveTicker) {
        LaunchedEffect(lifecycleOwner, nowMsProvider) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                liveNowMs = nowMsProvider()
                while (true) {
                    delay(60_000L)
                    liveNowMs = nowMsProvider()
                }
            }
        }
    }

    val todayWeekday = remember(liveNowMs) { LearningScheduleHelpers.istDayOfWeekMon1(liveNowMs) }
    val nowMinutesIst = remember(liveNowMs) { LearningScheduleHelpers.istMinutesOfDay(liveNowMs) }
    var selectedDay by rememberSaveable { mutableIntStateOf(todayWeekday) }
    var isFullWeekMode by rememberSaveable { mutableStateOf(false) }
    var pdfShareError by remember { mutableStateOf(false) }

    val activeTimetable = (timetableState as? ScreenDataState.Content)?.data ?: timetable
    val showSundayTab = activeTimetable?.days?.any { it.day == 7 && it.periods.isNotEmpty() } == true ||
        todayWeekday == 7
    val weekdayTabs = remember(showSundayTab) {
        if (showSundayTab) (1..7).toList() else (1..6).toList()
    }
    val effectiveUpdatedMs = activeTimetable?.updatedAtMs?.takeIf { it > 0L } ?: summaryUpdatedAtMs
    val chooserTitle = stringResource(R.string.timetable_share_chooser)

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("timetable_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("timetable_list"),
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
                        title = stringResource(R.string.timetable_screen_title),
                        subtitle = classLabel.takeIf { it.isNotBlank() },
                        titleStyle = MaterialTheme.typography.titleLarge,
                        onBackClick = onBack,
                        backButtonTestTag = "timetable_back_button",
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "timetable_header",
                        horizontalPadding = 0.dp,
                        topSpacingAfterInset = 0.dp,
                        bottomSpacing = 0.dp,
                    )
                }

                if (isOffline) {
                    item(key = "offline_banner") { OfflineBanner(onRetry = onRefresh) }
                }

                if (childStatus == ChildEnrollmentStatus.LEFT) {
                    item(key = "left_banner") {
                        LeftChildBannerNotice(
                            readOnlyUntilMs = readOnlyUntilMs,
                            leftDateLabel = leftDateLabel,
                            isHindi = isHindi,
                            testTag = "timetable_left_banner",
                        )
                    }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") { DesignUpdateRequiredCard() }
                    return@LazyColumn
                }

                when (timetableState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(testTag = "timetable_loading_skeleton", cardCount = 4)
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "timetable_error_state",
                            retryTestTag = "timetable_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.Schedule,
                            title = stringResource(R.string.timetable_empty_title),
                            subtitle = stringResource(R.string.timetable_empty_subtitle),
                            testTag = "timetable_empty_state",
                        )
                    }

                    is ScreenDataState.Content -> {
                        val data = timetableState.data
                        if (!data.hasAnyPeriods) {
                            item(key = "empty_periods") {
                                EmptyState(
                                    icon = Icons.Rounded.Schedule,
                                    title = stringResource(R.string.timetable_empty_title),
                                    subtitle = stringResource(R.string.timetable_empty_subtitle),
                                    testTag = "timetable_empty_state",
                                )
                            }
                            return@LazyColumn
                        }

                        item(key = "mode_controls") {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
                                ) {
                                    FilterChip(
                                        selected = !isFullWeekMode,
                                        onClick = { isFullWeekMode = false },
                                        label = { Text(stringResource(R.string.timetable_day_view_toggle), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarViewDay,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                        shape = RoundedCornerShape(DesignTokens.Radius.button),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("timetable_mode_day"),
                                    )
                                    FilterChip(
                                        selected = isFullWeekMode,
                                        onClick = { isFullWeekMode = true },
                                        label = { Text(stringResource(R.string.timetable_full_week_toggle), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.CalendarViewWeek,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        },
                                        shape = RoundedCornerShape(DesignTokens.Radius.button),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("timetable_mode_week"),
                                    )
                                }

                            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                                FilledTonalIconButton(
                                    onClick = {
                                        val pdfBytes = ParentSchedulePdfExports.buildTimetablePdfBytes(
                                            childName = childName.ifBlank { classLabel.ifBlank { parentUiStr(isHindi, "छात्र", "Student") } },
                                            schoolName = schoolName.ifBlank { parentUiStr(isHindi, "स्कूल समय-सारिणी", "School Timetable") },
                                            classLabel = classLabel,
                                            timetable = data,
                                            context = context,
                                            isHindi = isHindi,
                                        )
                                        val shared = ParentReportPdfGenerator.writePdfAndShare(
                                            context = context,
                                            fileName = "Timetable_${classLabel.ifBlank { "Class" }}",
                                            pdfBytes = pdfBytes,
                                            chooserTitle = chooserTitle,
                                            shareSubject = parentUiFmt(isHindi, "{0} समय-सारिणी PDF", "{0} Timetable PDF", classLabel),
                                            shareText = parentUiStr(isHindi, "साप्ताहिक समय-सारिणी PDF संलग्न है।", "Weekly timetable PDF attached."),
                                        )
                                        pdfShareError = !shared
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("timetable_pdf_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = stringResource(R.string.timetable_pdf_cd),
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = {
                                        val shareBody = LearningScheduleHelpers.buildShareTimetableText(
                                            classLabel = classLabel,
                                            timetable = data,
                                            isHindi = isHindi,
                                        )
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, shareBody)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("timetable_share_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = stringResource(R.string.timetable_share_cd),
                                    )
                                }
                            }
                        }
                        if (pdfShareError) {
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                            StatusMessageBox(
                                tone = StatusTone.WARNING,
                                message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this timetable."),
                            )
                        }
                    }

                    if (effectiveUpdatedMs > 0L) {
                        val formattedUpdated = ParentDisplayFormatters.formatDateTimeMs(
                            ms = effectiveUpdatedMs,
                            isHindi = isHindi,
                        )
                        if (formattedUpdated.isNotBlank()) {
                            item(key = "last_updated") {
                                DesignStatusChip(
                                    text = stringResource(R.string.timetable_last_updated_format, formattedUpdated),
                                    tone = StatusTone.NEUTRAL,
                                    testTag = "timetable_last_updated",
                                )
                            }
                        }
                    }

                    if (!isFullWeekMode) {
                        item(key = "weekday_tabs") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                items(weekdayTabs, key = { it }) { dayNum ->
                                    val isSelected = selectedDay == dayNum
                                    val label = LearningScheduleHelpers.shortDayName(dayNum, isHindi)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedDay = dayNum },
                                        label = { Text(text = label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        shape = RoundedCornerShape(DesignTokens.Radius.button),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = MaterialTheme.colorScheme.outlineVariant,
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("timetable_day_chip_$dayNum"),
                                    )
                                }
                            }
                        }

                        val dayData = data.days.firstOrNull { it.day == selectedDay }
                        if (dayData == null || dayData.periods.isEmpty()) {
                            item(key = "day_empty_$selectedDay") {
                                EmptyState(
                                    icon = Icons.Rounded.Schedule,
                                    title = if (selectedDay == 7) {
                                        stringResource(R.string.timetable_sunday_title)
                                    } else {
                                        stringResource(R.string.timetable_day_empty_title)
                                    },
                                    subtitle = stringResource(R.string.timetable_sunday_subtitle),
                                    testTag = "timetable_day_empty_state",
                                )
                            }
                        } else {
                            val highlight = if (selectedDay == todayWeekday) {
                                LearningScheduleHelpers.findCurrentAndNextPeriod(dayData, nowMinutesIst)
                            } else {
                                com.example.parent.data.PeriodHighlightStatus()
                            }

                            itemsIndexed(dayData.periods, key = { idx, it -> "${dayData.day}_${it.n}_$idx" }) { _, period ->
                                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                                    TimetablePeriodRowCard(
                                        period = period,
                                        isCurrent = highlight.currentPeriodN == period.n,
                                        isNextUp = highlight.nextUpPeriodN == period.n,
                                        isHindi = isHindi,
                                    )
                                    if (period.breakAfter) {
                                        TimetableBreakDivider()
                                    }
                                }
                            }
                        }
                    } else {
                        item(key = "full_week") {
                            FullWeekTimetableSection(
                                days = data.days.sortedBy { it.day },
                                isHindi = isHindi,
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
private fun TimetablePeriodRowCard(
    period: TimetablePeriod,
    isCurrent: Boolean,
    isNextUp: Boolean,
    isHindi: Boolean,
) {
    val isDark = LocalGlassColors.current.isDark
    val subjectColors = SubjectPalette.colorsForSubject(period.subject, isDark = isDark)
    val timeText = LearningScheduleHelpers.formatPeriodTimeRange12h(period.time, isHindi = isHindi)
    val stackPeriodBadge = LocalDensity.current.fontScale >= 1.5f

    InfoCard(
        elevated = isCurrent || isNextUp,
        testTag = "timetable_period_card_${period.n}",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            verticalAlignment = Alignment.Top,
        ) {
            if (!stackPeriodBadge) {
                Surface(
                    shape = RoundedCornerShape(DesignTokens.Radius.md),
                    color = if (isCurrent) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.timetable_period_chip_format, period.n),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (stackPeriodBadge) {
                        DesignStatusChip(
                            text = stringResource(R.string.timetable_period_chip_format, period.n),
                            tone = if (isCurrent) StatusTone.INFO else StatusTone.NEUTRAL,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(DesignTokens.Radius.sm),
                        color = subjectColors.containerColor,
                        border = BorderStroke(1.dp, subjectColors.borderColor),
                    ) {
                        Text(
                            text = period.subject,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = subjectColors.contentColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }

                    if (isCurrent) {
                        DesignStatusChip(
                            text = stringResource(R.string.timetable_current_badge),
                            tone = StatusTone.SUCCESS,
                            icon = Icons.Rounded.PlayArrow,
                            testTag = "timetable_current_badge_${period.n}",
                        )
                    } else if (isNextUp) {
                        DesignStatusChip(
                            text = stringResource(R.string.timetable_next_up_badge),
                            tone = StatusTone.INFO,
                            icon = Icons.Rounded.Schedule,
                            testTag = "timetable_next_up_badge_${period.n}",
                        )
                    }
                }

                if (timeText.isNotBlank()) {
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimetableBreakDivider() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("timetable_break_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
        Icon(
            imageVector = Icons.Rounded.FreeBreakfast,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.timetable_break_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.tertiary,
            fontWeight = FontWeight.SemiBold,
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FullWeekTimetableSection(
    days: List<TimetableDay>,
    isHindi: Boolean,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val collapseToCards = maxWidth < 360.dp || fontScale >= 1.6f
        if (collapseToCards) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                days.forEach { day ->
                    InfoCard(
                        elevated = false,
                        testTag = "timetable_week_day_card_${day.day}",
                    ) {
                        Text(
                            text = LearningScheduleHelpers.dayName(day.day, isHindi),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { heading() },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        day.periods.forEach { period ->
                            val timeStr = LearningScheduleHelpers.formatPeriodTimeRange12h(period.time, isHindi)
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${period.n}. ${period.subject}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                if (timeStr.isNotBlank()) {
                                    Text(
                                        text = timeStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val allPeriodNumbers = days.flatMap { d -> d.periods.map { it.n } }.distinct().sorted()
            InfoCard(
                elevated = false,
                testTag = "timetable_full_week_grid",
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.timetable_grid_period_col),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(34.dp),
                        )
                        days.forEach { day ->
                            Text(
                                text = LearningScheduleHelpers.shortDayName(day.day, isHindi),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(104.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    allPeriodNumbers.forEach { periodN ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "$periodN",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(34.dp),
                            )
                            days.forEach { day ->
                                val subj = day.periods.firstOrNull { it.n == periodN }?.subject.orEmpty()
                                Text(
                                    text = subj.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(104.dp),
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        )
                    }
                }
            }
        }
    }
}
