package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.ChildAvatarImage
import com.example.parent.ui.theme.DemoBadge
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
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.rememberStatusToneColors
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    children: List<ChildSummary>,
    selectedChildIndex: Int,
    isHindi: Boolean,
    onSelectChild: (Int) -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenFees: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenResults: () -> Unit,
    modifier: Modifier = Modifier,
    childrenState: ScreenDataState<List<ChildSummary>> =
        if (children.isEmpty()) ScreenDataState.Empty else ScreenDataState.Content(children),
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onRetry: () -> Unit = {},
    isDemoSession: Boolean = true,
    isUsingFirestore: Boolean = false,
    requiresAppUpdate: Boolean = false,
    dataErrorKind: DataErrorKind = DataErrorKind.GENERIC,
    isOnline: Boolean = true,
    isFromCache: Boolean = false,
    linkCodeInput: String? = null,
    onLinkCodeInputChange: ((String) -> Unit)? = null,
    onSubmitLinkCode: () -> Unit = {},
    isLinkingChild: Boolean = false,
    linkCodeError: String? = null,
    linkCooldownRemainingMinutes: Int = 0,
    onOpenDiary: () -> Unit = onOpenNotices,
    onOpenCurriculum: () -> Unit = {},
    onOpenLibrary: () -> Unit = {},
    unreadNoticesCount: Int = 0,
    nowMsProvider: () -> Long = System::currentTimeMillis,
    twoStepAddChildState: com.example.parent.ui.state.AddChildFlowUiState? = null,
    onTwoStepSchoolCodeChange: (String) -> Unit = {},
    onTwoStepFindSchool: () -> Unit = {},
    onTwoStepChangeSchool: () -> Unit = {},
    onTwoStepChildCodeChange: (String) -> Unit = {},
    onTwoStepSubmitChildCode: () -> Unit = {},
    onTwoStepAdvancedTokenChange: (String) -> Unit = {},
    onTwoStepSubmitAdvancedToken: () -> Unit = {},
    onTwoStepOpenAdvancedToken: () -> Unit = {},
    onTwoStepBackToSteps: () -> Unit = {},
    busRowUiState: com.example.parent.ui.state.HomeBusRowState? = null,
    onOpenBusTracking: () -> Unit = {},
    onOpenTimetable: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
) {
    val reduceMotion = LocalReduceMotion.current
    val semantics = LocalSemanticColors.current
    val scrollBottomPadding = rememberScrollBottomPadding()
    var fallbackCodeInput by rememberSaveable { mutableStateOf("") }
    val resolvedCodeInput = linkCodeInput ?: fallbackCodeInput
    val resolvedCodeChange: (String) -> Unit = onLinkCodeInputChange ?: { fallbackCodeInput = it }
    val activeHeaderChild = (childrenState as? ScreenDataState.Content)?.data?.getOrNull(
        selectedChildIndex.coerceIn(0, (children.size - 1).coerceAtLeast(0)),
    ) ?: children.getOrNull(selectedChildIndex)

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed()
            .testTag("home_pull_refresh"),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                val childClassText = activeHeaderChild?.let { summary ->
                    val cls = summary.child.className.trim()
                    val sec = summary.child.section.trim()
                    val classLabel = listOf(cls, sec).filter { it.isNotEmpty() }.joinToString("-")
                    if (classLabel.isNotEmpty()) {
                        stringResource(
                            R.string.home_child_class_format,
                            summary.child.displayName(isHindi),
                            classLabel,
                        )
                    } else {
                        summary.child.displayName(isHindi).takeIf { it.isNotBlank() }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AppTopHeader(
                        title = stringResource(R.string.home_greeting),
                        subtitle = childClassText,
                        titleStyle = MaterialTheme.typography.headlineSmall,
                        subtitleTestTag = "home_header_child_class",
                        showDemoBadge = isDemoSession,
                        applySystemTopInsets = true,
                        headerTestTag = "home_section_header",
                        horizontalPadding = 0.dp,
                        topSpacingAfterInset = 0.dp,
                        bottomSpacing = 0.dp,
                    )
                    if (isDemoSession) {
                        Text(
                            text = stringResource(R.string.demo_mode_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if ((!isOnline || isFromCache) && children.isNotEmpty()) {
                        OfflineCachedDataBanner(isOffline = !isOnline)
                    }
                }
            }

            item {
                if (requiresAppUpdate) {
                    GlassAppUpdateRequiredCard()
                    return@item
                }

                AnimatedContent(
                    targetState = childrenState,
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            fadeIn() togetherWith fadeOut()
                        }
                    },
                    label = "home_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> GlassLoadingStateList(
                            testTag = "home_loading_skeleton",
                            cardCount = 4,
                        )

                        ScreenDataState.Empty -> {
                            if (isUsingFirestore && !isDemoSession) {
                                if (twoStepAddChildState != null) {
                                    TwoStepAddChildCard(
                                        state = twoStepAddChildState,
                                        isDemoSession = isDemoSession,
                                        onSchoolCodeChange = onTwoStepSchoolCodeChange,
                                        onFindSchool = onTwoStepFindSchool,
                                        onChangeSchool = onTwoStepChangeSchool,
                                        onChildCodeChange = onTwoStepChildCodeChange,
                                        onSubmitChildCode = onTwoStepSubmitChildCode,
                                        onAdvancedTokenChange = onTwoStepAdvancedTokenChange,
                                        onSubmitAdvancedToken = onTwoStepSubmitAdvancedToken,
                                        onOpenAdvancedToken = onTwoStepOpenAdvancedToken,
                                        onBackToTwoStep = onTwoStepBackToSteps,
                                        cardTestTag = "link_child_empty_screen",
                                    )
                                } else {
                                    LinkChildFormCard(
                                        codeInput = resolvedCodeInput,
                                        onCodeInputChange = resolvedCodeChange,
                                        onSubmitCode = onSubmitLinkCode,
                                        isSubmitting = isLinkingChild,
                                        errorMessage = linkCodeError,
                                        cooldownRemainingMinutes = linkCooldownRemainingMinutes,
                                        cardTestTag = "link_child_empty_screen",
                                    )
                                }
                            } else {
                                GlassEmptyStateCard(
                                    icon = Icons.Rounded.FamilyRestroom,
                                    title = stringResource(R.string.empty_children_title),
                                    subtitle = stringResource(R.string.empty_children_subtitle),
                                    testTag = "home_empty_state",
                                )
                            }
                        }

                        ScreenDataState.Error -> GlassErrorStateCard(
                            onRetry = onRetry,
                            cardTestTag = "home_error_state",
                            retryTestTag = "home_retry_button",
                            errorKind = dataErrorKind,
                        )

                        is ScreenDataState.Content -> {
                            val loadedChildren = state.data
                            val activeSummary = loadedChildren.getOrNull(
                                selectedChildIndex.coerceIn(0, (loadedChildren.size - 1).coerceAtLeast(0)),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                if (loadedChildren.size == 1 && activeSummary != null) {
                                    SingleChildInfoCard(
                                        summary = activeSummary,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                    )
                                } else if (loadedChildren.size > 1 && activeSummary != null) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = stringResource(R.string.select_child_label),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.semantics { heading() },
                                        )
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            itemsIndexed(loadedChildren) { index, summary ->
                                                val selected = index == selectedChildIndex
                                                val chipClassLabel = listOf(
                                                    summary.child.className.trim(),
                                                    summary.child.section.trim(),
                                                ).filter { it.isNotEmpty() }.joinToString("-")
                                                val chipLabel = if (chipClassLabel.isNotEmpty()) {
                                                    "${summary.child.displayName(isHindi)} • $chipClassLabel"
                                                } else {
                                                    summary.child.displayName(isHindi)
                                                }
                                                FilterChip(
                                                    selected = selected,
                                                    onClick = { onSelectChild(index) },
                                                    label = {
                                                        Text(
                                                            text = chipLabel,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Person,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    border = FilterChipDefaults.filterChipBorder(
                                                        enabled = true,
                                                        selected = selected,
                                                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                                                    ),
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("child_chip_${summary.child.id}"),
                                                )
                                            }
                                        }
                                    }

                                    SchoolMetaBannerCard(
                                        summary = activeSummary,
                                        isHindi = isHindi,
                                        isDemoSession = isDemoSession,
                                    )
                                }

                                if (activeSummary != null) {
                                    if (activeSummary.child.status == ChildEnrollmentStatus.LEFT) {
                                        ChildLeftStatusBanner(
                                            readOnlyUntilMs = activeSummary.child.readOnlyUntilMs,
                                            leftDateLabel = ParentDisplayFormatters.formatDate(
                                                raw = activeSummary.child.leftDateLabel,
                                                isHindi = isHindi,
                                            ),
                                            isHindi = isHindi,
                                        )
                                    }

                                    StaggeredGlassEntrance(index = 0) {
                                        TodayAtAGlanceCard(
                                            summary = activeSummary,
                                            isHindi = isHindi,
                                            presentColor = semantics.present,
                                        )
                                    }

                                    val attendance = activeSummary.attendanceSummary
                                    val (todayText, attendanceTone) = when (attendance.todayStatus) {
                                        AttendanceStatus.PRESENT ->
                                            stringResource(R.string.status_present) to StatusTone.SUCCESS
                                        AttendanceStatus.ABSENT ->
                                            stringResource(R.string.status_absent) to StatusTone.DANGER
                                        AttendanceStatus.LEAVE ->
                                            stringResource(R.string.status_leave) to StatusTone.WARNING
                                        AttendanceStatus.HOLIDAY ->
                                            stringResource(R.string.status_holiday) to StatusTone.NEUTRAL
                                        AttendanceStatus.NO_DATA ->
                                            stringResource(R.string.status_no_data) to StatusTone.NEUTRAL
                                    }
                                    StaggeredGlassEntrance(index = 1) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_today_attendance),
                                            headline = todayText,
                                            subtitle = stringResource(
                                                R.string.monthly_percentage_format,
                                                attendance.percentage,
                                            ),
                                            icon = Icons.Rounded.CheckCircle,
                                            iconTone = attendanceTone,
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            testTag = "home_card_attendance",
                                            onClick = onOpenAttendance,
                                        )
                                    }

                                    val fees = activeSummary.feesSummary
                                    val hasDueFees = fees.effectiveDuePaise > 0L
                                    val formattedFeeDueDate = ParentDisplayFormatters.formatDate(
                                        raw = fees.dueDateLabel,
                                        isHindi = isHindi,
                                    )
                                    val feeHeadline = if (hasDueFees) {
                                        ParentDisplayFormatters.formatRupeesFromPaise(fees.effectiveDuePaise)
                                    } else {
                                        stringResource(R.string.no_pending_fees)
                                    }
                                    val feeSubtitle = if (hasDueFees && formattedFeeDueDate.isNotBlank() && formattedFeeDueDate != "—") {
                                        stringResource(R.string.due_by_format, formattedFeeDueDate)
                                    } else {
                                        stringResource(R.string.tap_to_view)
                                    }
                                    StaggeredGlassEntrance(index = 2) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_pending_fees),
                                            headline = feeHeadline,
                                            subtitle = feeSubtitle,
                                            icon = Icons.Rounded.AccountBalanceWallet,
                                            iconTone = if (hasDueFees) StatusTone.WARNING else StatusTone.SUCCESS,
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            testTag = "home_card_fees",
                                            onClick = onOpenFees,
                                        )
                                    }

                                    val latestNotice = activeSummary.latestNotices.firstOrNull()
                                    val formattedNoticeDate = latestNotice?.let {
                                        ParentDisplayFormatters.formatDate(
                                            raw = it.dateLabel,
                                            isHindi = isHindi,
                                        )
                                    }?.takeIf { it.isNotBlank() && it != "—" }
                                    val unreadBadgeLabel = if (unreadNoticesCount > 0) {
                                        stringResource(R.string.home_unread_count_format, unreadNoticesCount)
                                    } else {
                                        null
                                    }
                                    StaggeredGlassEntrance(index = 3) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_latest_notice),
                                            headline = if (latestNotice != null) {
                                                (if (isHindi) latestNotice.titleHi else latestNotice.titleEn)
                                                    .ifBlank { stringResource(R.string.card_latest_notice) }
                                            } else {
                                                stringResource(R.string.empty_notices_title)
                                            },
                                            subtitle = formattedNoticeDate ?: stringResource(R.string.tap_to_view),
                                            icon = Icons.Rounded.Campaign,
                                            iconTone = StatusTone.INFO,
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            badgeText = unreadBadgeLabel,
                                            badgeTestTag = "home_notices_unread_badge",
                                            testTag = "home_card_notice",
                                            onClick = onOpenNotices,
                                        )
                                    }

                                    val latestDiary = activeSummary.diaryEntries.firstOrNull()
                                    val formattedDiaryDate = latestDiary?.let {
                                        ParentDisplayFormatters.formatDate(
                                            raw = it.assignedDate,
                                            isHindi = isHindi,
                                        )
                                    }?.takeIf { it.isNotBlank() && it != "—" }
                                    val diaryTitlePreview = latestDiary?.let { entry ->
                                        val desc = (if (isHindi) entry.descriptionHi else entry.descriptionEn).trim()
                                        val subject = (if (isHindi) entry.subjectHi else entry.subjectEn).trim()
                                        val firstSegment = ParentDisplayFormatters.parseDiaryLines(desc)
                                            .firstOrNull()
                                            ?.let { seg ->
                                                if (seg.prefix != null) "${seg.prefix} ${seg.text}" else seg.text
                                            }
                                            .orEmpty()
                                        listOf(subject, firstSegment.ifBlank { desc })
                                            .filter { s -> s.isNotBlank() }
                                            .joinToString(" • ")
                                            .ifBlank { if (isHindi) entry.titleHi else entry.titleEn }
                                    }
                                    StaggeredGlassEntrance(index = 4) {
                                        SummaryGlassCard(
                                            title = stringResource(R.string.card_latest_diary),
                                            headline = diaryTitlePreview?.ifBlank {
                                                stringResource(R.string.home_no_diary)
                                            } ?: stringResource(R.string.home_no_diary),
                                            subtitle = formattedDiaryDate ?: stringResource(R.string.tap_to_view),
                                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                                            iconTone = StatusTone.INFO,
                                            showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                            testTag = "home_card_diary",
                                            onClick = onOpenDiary,
                                        )
                                    }

                                    val event = activeSummary.upcomingEvent
                                    if (event.titleEn.isNotBlank() || event.titleHi.isNotBlank()) {
                                        val formattedEventDate = ParentDisplayFormatters.formatDate(
                                            raw = event.dateLabel,
                                            isHindi = isHindi,
                                        )
                                        StaggeredGlassEntrance(index = 5) {
                                            SummaryGlassCard(
                                                title = stringResource(R.string.card_upcoming_event),
                                                headline = if (isHindi) event.titleHi else event.titleEn,
                                                subtitle = listOfNotNull(
                                                    formattedEventDate.takeIf { it.isNotBlank() },
                                                    (if (isHindi) event.subtitleHi else event.subtitleEn)
                                                        .takeIf { it.isNotBlank() },
                                                ).joinToString(" • ").ifBlank { stringResource(R.string.tap_to_view) },
                                                icon = Icons.Rounded.Event,
                                                iconTone = StatusTone.SUCCESS,
                                                showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                                testTag = "home_card_event",
                                                onClick = onOpenResults,
                                            )
                                        }
                                    }

                                    if (activeSummary.curriculum.isNotEmpty()) {
                                        StaggeredGlassEntrance(index = 6) {
                                            CurriculumHomeSummaryCard(
                                                curriculum = activeSummary.curriculum,
                                                showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                                onClick = onOpenCurriculum,
                                            )
                                        }
                                    }

                                    val libraryInfo = activeSummary.library
                                    if (libraryInfo != null && libraryInfo.hasDisplayableSummary) {
                                        StaggeredGlassEntrance(index = 7) {
                                            LibraryHomeSummaryCard(
                                                library = libraryInfo,
                                                showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                                onClick = onOpenLibrary,
                                            )
                                        }
                                    }

                                    val timetableInfo = activeSummary.timetable
                                    if (timetableInfo != null && timetableInfo.hasAnyPeriods) {
                                        StaggeredGlassEntrance(index = 8) {
                                            HomeTimetableCard(
                                                timetable = timetableInfo,
                                                isHindi = isHindi,
                                                showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                                nowMs = nowMsProvider(),
                                                onClick = onOpenTimetable,
                                            )
                                        }
                                    }

                                    if (com.example.parent.data.LearningScheduleHelpers.nextUpcomingCalendarItem(
                                            activeSummary.calendar,
                                            nowMsProvider(),
                                        ) != null
                                    ) {
                                        StaggeredGlassEntrance(index = 9) {
                                            HomeCalendarNextCard(
                                                calendarItems = activeSummary.calendar,
                                                isHindi = isHindi,
                                                showDemoBadge = isDemoSession && activeSummary.child.isDemo,
                                                nowMs = nowMsProvider(),
                                                onClick = onOpenCalendar,
                                            )
                                        }
                                    }

                                    val transportInfo = activeSummary.child.transport
                                    if (transportInfo != null) {
                                        StaggeredGlassEntrance(index = 10) {
                                            TransportSummaryCard(
                                                transport = transportInfo,
                                                busRowUiState = busRowUiState,
                                                isHindi = isHindi,
                                                onOpenBusTracking = onOpenBusTracking,
                                            )
                                        }
                                    }

                                    val effectiveUpdatedMs = activeSummary.child.publishedAtMs
                                        ?.takeIf { it > 0L }
                                        ?: activeSummary.child.updatedAtMs
                                    if (effectiveUpdatedMs > 0L) {
                                        val formattedTimestamp = ParentDisplayFormatters.formatDateTimeMs(
                                            ms = effectiveUpdatedMs,
                                            isHindi = isHindi,
                                        )
                                        val ageMs = nowMsProvider() - effectiveUpdatedMs
                                        val isStale = effectiveUpdatedMs > 0L && ageMs > STALE_THRESHOLD_MS
                                        if (formattedTimestamp.isNotBlank() || isStale) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                if (formattedTimestamp.isNotBlank()) {
                                                    StatusChip(
                                                        text = stringResource(R.string.last_updated_format, formattedTimestamp),
                                                        tone = StatusTone.NEUTRAL,
                                                        modifier = Modifier.testTag("home_last_updated_text"),
                                                    )
                                                }
                                                if (isStale) {
                                                    StatusChip(
                                                        text = stringResource(R.string.home_stale_data_chip),
                                                        tone = StatusTone.WARNING,
                                                        modifier = Modifier.testTag("home_stale_data_chip"),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (activeSummary.child.truncated) {
                                        StatusMessageBox(
                                            tone = StatusTone.INFO,
                                            message = stringResource(R.string.truncated_list_note),
                                            icon = Icons.Rounded.Info,
                                            testTag = "home_truncated_note",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TransportSummaryCard(
    transport: com.example.parent.model.TransportInfo,
    busRowUiState: com.example.parent.ui.state.HomeBusRowState? = null,
    isHindi: Boolean = true,
    onOpenBusTracking: () -> Unit = {},
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_transport_card"),
        cornerRadius = 22.dp,
    ) {
        Text(
            text = stringResource(R.string.home_transport_title),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (transport.busName.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_bus_format, transport.busName),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (transport.busNumber.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_bus_number_format, transport.busNumber),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (transport.stopName.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_stop_format, transport.stopName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (transport.pickupTime.isNotBlank()) {
            Text(
                text = stringResource(R.string.transport_pickup_time_format, transport.pickupTime),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (busRowUiState != null && busRowUiState.visible) {
            Spacer(modifier = Modifier.height(10.dp))
            androidx.compose.material3.HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_bus_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.bus_row_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val boarding = busRowUiState.boardingStatus
                    val boardingLabel = if (boarding != null) {
                        com.example.parent.bus.BusTrackingEngine.formatBoardingSummary(boarding, isHindi)
                    } else {
                        stringResource(R.string.bus_boarding_waiting)
                    }
                    val boardingTone = when (boarding?.status) {
                        com.example.parent.bus.BusBoardingStatus.BOARDED -> StatusTone.INFO
                        com.example.parent.bus.BusBoardingStatus.DROPPED -> StatusTone.SUCCESS
                        else -> StatusTone.NEUTRAL
                    }
                    StatusChip(
                        text = boardingLabel,
                        tone = boardingTone,
                        cornerRadius = 10.dp,
                        modifier = Modifier.testTag("home_bus_boarding_chip"),
                    )
                }

                androidx.compose.material3.FilledTonalButton(
                    onClick = onOpenBusTracking,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("home_track_bus_button"),
                ) {
                    val eta = busRowUiState.liveEta
                    val etaSuffix = when {
                        eta?.arrivingNow == true -> " • ${com.example.parent.bus.BusTrackingEngine.formatEtaLabel(eta, isHindi)}"
                        eta?.minutes != null -> " • ${stringResource(R.string.bus_eta_short_format, eta.minutes)}"
                        else -> ""
                    }
                    Text(
                        text = "${stringResource(R.string.track_bus_button)}$etaSuffix",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChildLeftStatusBanner(
    readOnlyUntilMs: Long?,
    leftDateLabel: String,
    isHindi: Boolean,
) {
    val untilLabel = readOnlyUntilMs
        ?.takeIf { it > 0L }
        ?.let { ParentDisplayFormatters.formatDateMs(it, isHindi = isHindi) }
        .orEmpty()
    val bannerTitle = if (untilLabel.isNotBlank()) {
        stringResource(R.string.child_left_view_only_until_format, untilLabel)
    } else {
        stringResource(R.string.child_left_banner_title)
    }
    val bannerSubtitle = if (untilLabel.isBlank() && leftDateLabel.isNotBlank()) {
        stringResource(R.string.child_left_date_format, leftDateLabel)
    } else {
        ""
    }
    StatusMessageBox(
        tone = StatusTone.DANGER,
        title = bannerTitle,
        message = bannerSubtitle,
        icon = Icons.Rounded.WarningAmber,
        cornerRadius = 18.dp,
        testTag = "child_left_banner",
    )
}

@Composable
private fun SingleChildInfoCard(
    summary: ChildSummary,
    isHindi: Boolean,
    isDemoSession: Boolean,
) {
    val schoolName = ParentDisplayFormatters.formatSchoolName(
        child = summary.child,
        isHindi = isHindi,
        emptyFallback = stringResource(R.string.school_fallback_name),
    )
    val classRoll = ParentDisplayFormatters.formatClassAndRoll(
        className = summary.child.className,
        section = summary.child.section,
        rollNumber = summary.child.rollNumber,
        isHindi = isHindi,
    )

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("single_child_card"),
        elevated = true,
        cornerRadius = 24.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ChildAvatarImage(
                photoUrl = summary.child.photoUrl,
                contentDescription = stringResource(R.string.single_child_label),
                size = 46.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.child.displayName(isHindi),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = schoolName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (classRoll.isNotBlank()) {
                    Text(
                        text = classRoll,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isDemoSession && summary.child.isDemo) {
                DemoBadge()
            }
        }
    }
}

@Composable
private fun SchoolMetaBannerCard(
    summary: ChildSummary,
    isHindi: Boolean,
    isDemoSession: Boolean,
) {
    val schoolName = ParentDisplayFormatters.formatSchoolName(
        child = summary.child,
        isHindi = isHindi,
        emptyFallback = stringResource(R.string.school_fallback_name),
    )
    val classRoll = ParentDisplayFormatters.formatClassAndRoll(
        className = summary.child.className,
        section = summary.child.section,
        rollNumber = summary.child.rollNumber,
        isHindi = isHindi,
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = schoolName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (classRoll.isNotBlank()) {
                    Text(
                        text = classRoll,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (isDemoSession && summary.child.isDemo) {
                Spacer(modifier = Modifier.width(8.dp))
                DemoBadge()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SummaryGlassCard(
    title: String,
    headline: String,
    subtitle: String,
    icon: ImageVector,
    iconTone: StatusTone,
    showDemoBadge: Boolean,
    testTag: String,
    onClick: () -> Unit,
    badgeText: String? = null,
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
                                tone = StatusTone.INFO,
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

@Composable
private fun TodayAtAGlanceCard(
    summary: ChildSummary,
    isHindi: Boolean,
    presentColor: Color,
) {
    val event = summary.upcomingEvent
    val formattedEventDate = ParentDisplayFormatters.formatDate(
        raw = event.dateLabel,
        isHindi = isHindi,
        compact = true,
    )
    val eventText = if (event.titleEn.isNotBlank() || event.titleHi.isNotBlank()) {
        formattedEventDate.ifBlank { if (isHindi) event.titleHi else event.titleEn }
    } else {
        stringResource(R.string.glance_no_event)
    }
    val duesText = ParentDisplayFormatters.formatRupeesFromPaise(summary.feesSummary.effectiveDuePaise)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_glance_card"),
        elevated = true,
        cornerRadius = 24.dp,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.home_today_glance_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlanceMetricTile(
                label = stringResource(R.string.glance_attendance_label),
                value = "${summary.attendanceSummary.percentage}%",
                valueColor = presentColor,
                modifier = Modifier.weight(1f),
            )
            GlanceMetricTile(
                label = stringResource(R.string.glance_dues_label),
                value = duesText,
                valueColor = if (summary.feesSummary.effectiveDuePaise > 0L) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    presentColor
                },
                modifier = Modifier.weight(1f),
            )
            GlanceMetricTile(
                label = stringResource(R.string.glance_next_event_label),
                value = eventText,
                valueColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GlanceMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private const val STALE_THRESHOLD_MS = 48L * 60L * 60L * 1000L
