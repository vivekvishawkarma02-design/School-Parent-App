package com.example.parent.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.CalendarDisplayItem
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.model.CalendarItem
import com.example.parent.model.CalendarKind
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignLoadingSkeletonList
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.ScreenScaffold
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.CalendarMarkerShape
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.SubjectPalette
import com.example.parent.ui.theme.rememberStatusToneColors
import com.example.parent.util.ParentReportPdfGenerator
import com.example.parent.util.ParentSchedulePdfExports
import java.util.Locale
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SchoolCalendarScreen(
    calendarItems: List<CalendarItem>,
    isHindi: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    calendarState: ScreenDataState<List<CalendarItem>> =
        if (calendarItems.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(calendarItems),
    childStatus: ChildEnrollmentStatus = ChildEnrollmentStatus.ACTIVE,
    readOnlyUntilMs: Long? = null,
    leftDateLabel: String = "",
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    nowMsProvider: () -> Long = System::currentTimeMillis,
    onFeedbackMessage: (String) -> Unit = {},
    isOffline: Boolean = false,
    childName: String = "",
    schoolName: String = "",
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val nowMs = nowMsProvider()
    val (initYear, initMonth) = remember(nowMs) { LearningScheduleHelpers.istYearMonth(nowMs) }
    var visibleYear by rememberSaveable { mutableIntStateOf(initYear) }
    var visibleMonth by rememberSaveable { mutableIntStateOf(initMonth) }
    var showPastSection by rememberSaveable { mutableStateOf(false) }
    var selectedKind by rememberSaveable { mutableStateOf<CalendarKind?>(null) }
    var selectedDayItems by remember { mutableStateOf<List<CalendarItem>>(emptyList()) }
    var pdfShareError by remember { mutableStateOf(false) }
    val noCalendarAppMsg = stringResource(R.string.calendar_no_app_error)
    val shareChooserTitle = stringResource(R.string.detail_share_chooser)

    ScreenScaffold(modifier = modifier) { scrollBottomPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .testTag("calendar_pull_refresh"),
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("calendar_list"),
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
                        title = stringResource(R.string.calendar_screen_title),
                        titleStyle = MaterialTheme.typography.titleLarge,
                        onBackClick = onBack,
                        backButtonTestTag = "calendar_back_button",
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "calendar_header",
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
                            testTag = "calendar_left_banner",
                        )
                    }
                }

                if (requiresAppUpdate) {
                    item(key = "app_update") { DesignUpdateRequiredCard() }
                    return@LazyColumn
                }

                when (calendarState) {
                    ScreenDataState.Loading -> item(key = "loading") {
                        DesignLoadingSkeletonList(testTag = "calendar_loading_skeleton", cardCount = 4)
                    }

                    ScreenDataState.Error -> item(key = "error") {
                        DesignDataErrorState(
                            onRetry = onRetry,
                            cardTestTag = "calendar_error_state",
                            retryTestTag = "calendar_retry_button",
                            errorKind = dataErrorKind,
                        )
                    }

                    ScreenDataState.Empty -> item(key = "empty") {
                        EmptyState(
                            icon = Icons.Rounded.CalendarMonth,
                            title = stringResource(R.string.calendar_empty_title),
                            subtitle = stringResource(R.string.calendar_empty_subtitle),
                            testTag = "calendar_empty_state",
                        )
                    }

                    is ScreenDataState.Content -> {
                        val items = calendarState.data
                        if (items.isEmpty()) {
                            item(key = "empty_items") {
                                EmptyState(
                                    icon = Icons.Rounded.CalendarMonth,
                                    title = stringResource(R.string.calendar_empty_title),
                                    subtitle = stringResource(R.string.calendar_empty_subtitle),
                                    testTag = "calendar_empty_state",
                                )
                            }
                            return@LazyColumn
                        }

                    val visibleItems = if (selectedKind == null) items else items.filter { it.kind == selectedKind }

                    item(key = "calendar_filter_and_pdf") {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            ) {
                                FilterChip(
                                    selected = selectedKind == null,
                                    onClick = { selectedKind = null },
                                    label = { Text(stringResource(R.string.calendar_filter_all), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("calendar_filter_all"),
                                )
                                CalendarKind.entries.forEach { kind ->
                                    FilterChip(
                                        selected = selectedKind == kind,
                                        onClick = { selectedKind = if (selectedKind == kind) null else kind },
                                        label = { Text(calendarKindLabel(kind), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("calendar_filter_${kind.name.lowercase()}"),
                                    )
                                }
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    val pdfBytes = ParentSchedulePdfExports.buildCalendarPdfBytes(
                                        childName = childName.ifBlank { parentUiStr(isHindi, "छात्र", "Student") },
                                        schoolName = schoolName.ifBlank { parentUiStr(isHindi, "शैक्षणिक कैलेंडर", "Academic Calendar") },
                                        items = visibleItems,
                                        context = context,
                                        isHindi = isHindi,
                                    )
                                    val shared = ParentReportPdfGenerator.writePdfAndShare(
                                        context = context,
                                        fileName = "Academic_Calendar",
                                        pdfBytes = pdfBytes,
                                        chooserTitle = shareChooserTitle,
                                        shareSubject = "School Academic Calendar PDF",
                                        shareText = "Academic & holiday calendar PDF attached.",
                                    )
                                    pdfShareError = !shared
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("calendar_pdf_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = stringResource(R.string.calendar_pdf_cd),
                                )
                            }
                        }
                        if (pdfShareError) {
                            Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
                            StatusMessageBox(
                                tone = StatusTone.WARNING,
                                message = parentUiStr(isHindi, "PDF साझा करने के लिए कोई ऐप उपलब्ध नहीं है।", "Could not open a PDF app to share this calendar."),
                            )
                        }
                    }

                    item {
                        MonthGridCard(
                            year = visibleYear,
                            monthOneBased = visibleMonth,
                            items = visibleItems,
                            nowMs = nowMs,
                            isHindi = isHindi,
                            onShiftMonth = { delta ->
                                val total = visibleYear * 12 + (visibleMonth - 1) + delta
                                visibleYear = total / 12
                                visibleMonth = (total % 12) + 1
                            },
                            onSelectDayItems = { dayEvents -> selectedDayItems = dayEvents },
                        )
                    }

                    item { CalendarLegendCard() }

                    val grouped = LearningScheduleHelpers.groupCalendarItems(visibleItems, nowMs)
                    val upcomingFlat = grouped.today + grouped.thisWeek + grouped.later
                    val nextHoliday = upcomingFlat.firstOrNull { it.item.kind == CalendarKind.HOLIDAY }
                    val nextExam = upcomingFlat.firstOrNull { it.item.kind == CalendarKind.EXAM }
                    if (nextHoliday != null || nextExam != null) {
                        item(key = "calendar_countdown_chips") {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                            ) {
                                nextHoliday?.let { hol ->
                                    val dayText = if (hol.isOngoingToday || hol.daysUntilStart <= 0L) {
                                        parentUiStr(isHindi, "आज अवकाश", "Holiday Today")
                                    } else {
                                        parentUiFmt(isHindi, "अगला अवकाश: {0} दिन", "Next Holiday: {0}d", hol.daysUntilStart)
                                    }
                                    DesignStatusChip(
                                        text = "$dayText (${hol.item.title})",
                                        tone = StatusTone.SUCCESS,
                                        testTag = "calendar_next_holiday_chip",
                                    )
                                }
                                nextExam?.let { ex ->
                                    val dayText = if (ex.isOngoingToday || ex.daysUntilStart <= 0L) {
                                        parentUiStr(isHindi, "आज परीक्षा", "Exam Today")
                                    } else {
                                        parentUiFmt(isHindi, "अगली परीक्षा: {0} दिन", "Next Exam: {0}d", ex.daysUntilStart)
                                    }
                                    DesignStatusChip(
                                        text = "$dayText (${ex.item.title})",
                                        tone = StatusTone.WARNING,
                                        testTag = "calendar_next_exam_chip",
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            text = stringResource(R.string.calendar_section_upcoming),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .semantics { heading() }
                                .testTag("calendar_upcoming_heading"),
                        )
                    }

                    if (grouped.today.isEmpty() && grouped.thisWeek.isEmpty() && grouped.later.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.calendar_no_upcoming_in_list),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (grouped.today.isNotEmpty()) {
                        item {
                            CalendarSectionHeader(text = stringResource(R.string.calendar_section_today))
                        }
                        itemsIndexed(grouped.today, key = { idx, it -> "today_${it.item.dateIso}_${it.item.title}_$idx" }) { idx, entry ->
                            CalendarEventRowCard(
                                display = entry,
                                isHindi = isHindi,
                                testTag = "calendar_event_today_$idx",
                                onClick = { selectedDayItems = listOf(entry.item) },
                            )
                        }
                    }

                    if (grouped.thisWeek.isNotEmpty()) {
                        item {
                            CalendarSectionHeader(text = stringResource(R.string.calendar_section_this_week))
                        }
                        itemsIndexed(grouped.thisWeek, key = { idx, it -> "week_${it.item.dateIso}_${it.item.title}_$idx" }) { idx, entry ->
                            CalendarEventRowCard(
                                display = entry,
                                isHindi = isHindi,
                                testTag = "calendar_event_week_$idx",
                                onClick = { selectedDayItems = listOf(entry.item) },
                            )
                        }
                    }

                    if (grouped.later.isNotEmpty()) {
                        item {
                            CalendarSectionHeader(text = stringResource(R.string.calendar_section_later))
                        }
                        itemsIndexed(grouped.later, key = { idx, it -> "later_${it.item.dateIso}_${it.item.title}_$idx" }) { idx, entry ->
                            CalendarEventRowCard(
                                display = entry,
                                isHindi = isHindi,
                                testTag = "calendar_event_later_$idx",
                                onClick = { selectedDayItems = listOf(entry.item) },
                            )
                        }
                    }

                    if (grouped.past.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(DesignTokens.Radius.card),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showPastSection = !showPastSection }
                                    .testTag("calendar_past_toggle"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.calendar_section_past, grouped.past.size),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = DesignTokens.Spacing.xs),
                                    )
                                    Icon(
                                        imageVector = if (showPastSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        if (showPastSection) {
                            itemsIndexed(grouped.past, key = { idx, it -> "past_${it.item.dateIso}_${it.item.title}_$idx" }) { idx, entry ->
                                AnimatedVisibility(visible = true) {
                                    CalendarEventRowCard(
                                        display = entry,
                                        isHindi = isHindi,
                                        isPast = true,
                                        testTag = "calendar_event_past_$idx",
                                        onClick = { selectedDayItems = listOf(entry.item) },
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

    if (selectedDayItems.isNotEmpty()) {
        CalendarDetailSheet(
            items = selectedDayItems,
            isHindi = isHindi,
            onDismiss = { selectedDayItems = emptyList() },
            onAddToPhoneCalendar = { targetItem ->
                val intent = LearningScheduleHelpers.buildAddToPhoneCalendarIntent(targetItem)
                if (intent == null) {
                    onFeedbackMessage(noCalendarAppMsg)
                } else {
                    try {
                        context.startActivity(intent)
                    } catch (_: ActivityNotFoundException) {
                        onFeedbackMessage(noCalendarAppMsg)
                    } catch (_: SecurityException) {
                        onFeedbackMessage(noCalendarAppMsg)
                    }
                }
            },
        )
    }
}

@Composable
private fun MonthGridCard(
    year: Int,
    monthOneBased: Int,
    items: List<CalendarItem>,
    nowMs: Long,
    isHindi: Boolean,
    onShiftMonth: (Int) -> Unit,
    onSelectDayItems: (List<CalendarItem>) -> Unit,
) {
    val monthKey = String.format(Locale.US, "%04d-%02d", year, monthOneBased)
    val monthTitle = ParentDisplayFormatters.formatMonthYear(monthKey, isHindi = isHindi, fallback = monthKey)
    val totalDays = remember(year, monthOneBased) { LearningScheduleHelpers.daysInMonth(year, monthOneBased) }
    val firstOffset = remember(year, monthOneBased) { LearningScheduleHelpers.firstDayOffsetMon0(year, monthOneBased) }
    val todayIso = remember(nowMs) { LearningScheduleHelpers.istTodayIso(nowMs) }

    InfoCard(
        elevated = true,
        testTag = "calendar_month_grid_card",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = { onShiftMonth(-1) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_prev_month"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = stringResource(R.string.calendar_prev_month_cd),
                )
            }
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("calendar_month_title"),
            )
            IconButton(
                onClick = { onShiftMonth(1) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("calendar_next_month"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.calendar_next_month_cd),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            for (dayNum in 1..7) {
                Text(
                    text = LearningScheduleHelpers.shortDayName(dayNum, isHindi),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        val totalCells = firstOffset + totalDays
        val rowCount = (totalCells + 6) / 7
        for (row in 0 until rowCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val dayOfMonth = cellIndex - firstOffset + 1
                    if (dayOfMonth !in 1..totalDays) {
                        Box(modifier = Modifier.weight(1f).heightIn(min = 48.dp))
                    } else {
                        val dayIso = String.format(Locale.US, "%04d-%02d-%02d", year, monthOneBased, dayOfMonth)
                        val dayItems = LearningScheduleHelpers.itemsForMonthDay(
                            items = items,
                            year = year,
                            monthOneBased = monthOneBased,
                            dayOfMonth = dayOfMonth,
                        )
                        val isToday = dayIso == todayIso
                        val hasMultiDay = dayItems.any { it.endDateIso != null && it.endDateIso != it.dateIso }

                        Surface(
                            shape = RoundedCornerShape(DesignTokens.Radius.sm),
                            color = when {
                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                hasMultiDay -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.0f)
                            },
                            border = if (isToday) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .then(
                                    if (dayItems.isNotEmpty()) {
                                        Modifier.clickable { onSelectDayItems(dayItems) }
                                    } else {
                                        Modifier
                                    },
                                )
                                .testTag("calendar_day_cell_$dayOfMonth"),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                            ) {
                                Text(
                                    text = "$dayOfMonth",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = true,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isToday) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                if (dayItems.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        dayItems.take(3).forEach { ev ->
                                            KindMarkerShapeGlyph(kind = ev.kind, sizeDp = 7)
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(7.dp))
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
private fun KindMarkerShapeGlyph(kind: CalendarKind, sizeDp: Int = 8) {
    val visual = SubjectPalette.visualForCalendarKind(kind)
    val toneColor = rememberStatusToneColors(visual.tone).onContainerColor
    Canvas(modifier = Modifier.size(sizeDp.dp)) {
        val w = size.width
        val h = size.height
        when (visual.shape) {
            CalendarMarkerShape.CIRCLE -> drawCircle(color = toneColor)
            CalendarMarkerShape.DIAMOND -> {
                val path = Path().apply {
                    moveTo(w / 2f, 0f)
                    lineTo(w, h / 2f)
                    lineTo(w / 2f, h)
                    lineTo(0f, h / 2f)
                    close()
                }
                drawPath(path = path, color = toneColor)
            }
            CalendarMarkerShape.SQUARE -> drawRect(color = toneColor, topLeft = Offset.Zero, size = Size(w, h))
            CalendarMarkerShape.TRIANGLE -> {
                val path = Path().apply {
                    moveTo(w / 2f, 0f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path = path, color = toneColor)
            }
            CalendarMarkerShape.RING -> drawCircle(color = toneColor, style = Stroke(width = 2f))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarLegendCard() {
    InfoCard(
        elevated = false,
        testTag = "calendar_legend_card",
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            CalendarKind.entries.forEach { kind ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    KindMarkerShapeGlyph(kind = kind, sizeDp = 9)
                    Text(
                        text = calendarKindLabel(kind),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(top = 4.dp)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarEventRowCard(
    display: CalendarDisplayItem,
    isHindi: Boolean,
    testTag: String,
    isPast: Boolean = false,
    onClick: () -> Unit,
) {
    val visual = SubjectPalette.visualForCalendarKind(display.item.kind)
    val dateLabel = LearningScheduleHelpers.formatCalendarDateRange(display.item, isHindi = isHindi)
    val countdownText = when {
        isPast -> null
        display.isOngoingToday || display.daysUntilStart == 0L -> stringResource(R.string.home_card_next_calendar_today)
        display.daysUntilStart == 1L -> stringResource(R.string.home_card_next_calendar_tomorrow)
        else -> stringResource(R.string.home_card_next_calendar_days_left, display.daysUntilStart.toInt())
    }

    InfoCard(
        elevated = false,
        onClick = onClick,
        testTag = testTag,
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
        ) {
            DesignStatusChip(
                text = calendarKindLabel(display.item.kind),
                tone = visual.tone,
                icon = visual.icon,
            )
            if (countdownText != null) {
                Text(
                    text = countdownText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = display.item.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CalendarDetailSheet(
    items: List<CalendarItem>,
    isHindi: Boolean,
    onDismiss: () -> Unit,
    onAddToPhoneCalendar: (CalendarItem) -> Unit,
) {
    val first = items.firstOrNull() ?: return
    val sheetTitle = if (items.size > 1) {
        stringResource(R.string.calendar_day_events_count_format, items.size)
    } else {
        first.title
    }

    val detailContext = LocalContext.current
    FormModalSheet(
        title = sheetTitle,
        onDismissRequest = onDismiss,
        testTag = "calendar_detail_sheet",
        actions = {
            if (items.size == 1) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    PrimaryButton(
                        text = stringResource(R.string.calendar_add_to_phone_button),
                        onClick = { onAddToPhoneCalendar(first) },
                        icon = Icons.Rounded.EventAvailable,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "calendar_add_to_phone_button",
                    )
                    SecondaryButton(
                        text = parentUiStr(isHindi, "इवेंट शेयर करें", "Share Event"),
                        icon = Icons.Rounded.Share,
                        onClick = {
                            val dateRange = LearningScheduleHelpers.formatCalendarDateRange(first, isHindi = isHindi)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, first.title)
                                putExtra(Intent.EXTRA_TEXT, "${first.title}\n$dateRange")
                            }
                            runCatching { detailContext.startActivity(Intent.createChooser(sendIntent, null)) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "calendar_share_event_button",
                    )
                }
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
            items.forEachIndexed { idx, item ->
                if (idx > 0) {
                    HorizontalDivider()
                }
                val visual = SubjectPalette.visualForCalendarKind(item.kind)
                val dateRange = LearningScheduleHelpers.formatCalendarDateRange(item, isHindi = isHindi)
                DesignStatusChip(
                    text = calendarKindLabel(item.kind),
                    tone = visual.tone,
                    icon = visual.icon,
                )
                if (items.size > 1) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = dateRange,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (items.size > 1) {
                    PrimaryButton(
                        text = stringResource(R.string.calendar_add_to_phone_button),
                        onClick = { onAddToPhoneCalendar(item) },
                        icon = Icons.Rounded.EventAvailable,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = if (idx == 0) "calendar_add_to_phone_button" else "calendar_add_to_phone_button_$idx",
                    )
                }
            }
        }
    }
}

@Composable
internal fun calendarKindLabel(kind: CalendarKind): String {
    return when (kind) {
        CalendarKind.HOLIDAY -> stringResource(R.string.calendar_kind_holiday)
        CalendarKind.EXAM -> stringResource(R.string.calendar_kind_exam)
        CalendarKind.PTM -> stringResource(R.string.calendar_kind_ptm)
        CalendarKind.EVENT -> stringResource(R.string.calendar_kind_event)
        CalendarKind.OTHER -> stringResource(R.string.calendar_kind_other)
    }
}
