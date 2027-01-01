package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.data.DataErrorKind
import com.example.parent.data.LearningScheduleHelpers
import com.example.parent.data.ParentSuiteCloudSync
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.data.ParentSyncedSuitePolicy
import com.example.parent.model.AttendanceStatus
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildSummary
import com.example.parent.ui.design.ChildSwitcherBottomSheet
import com.example.parent.ui.design.DesignDataErrorState
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.DesignUpdateRequiredCard
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.design.OfflineBanner
import com.example.parent.ui.design.SkeletonCard
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.HomeBusRowState
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.ParentDisplayFormatters
import com.example.parent.ui.theme.StaggeredGlassEntrance
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed
import kotlinx.coroutines.delay
import com.example.parent.model.i18n.parentUiStr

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
    twoStepAddChildState: AddChildFlowUiState? = null,
    onTwoStepSchoolCodeChange: (String) -> Unit = {},
    onTwoStepFindSchool: () -> Unit = {},
    onTwoStepChangeSchool: () -> Unit = {},
    onTwoStepChildCodeChange: (String) -> Unit = {},
    onTwoStepSubmitChildCode: () -> Unit = {},
    onTwoStepAdvancedTokenChange: (String) -> Unit = {},
    onTwoStepSubmitAdvancedToken: () -> Unit = {},
    onTwoStepOpenAdvancedToken: () -> Unit = {},
    onTwoStepBackToSteps: () -> Unit = {},
    busRowUiState: HomeBusRowState? = null,
    onOpenBusTracking: () -> Unit = {},
    onOpenTimetable: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenMessenger: () -> Unit = {},
    onOpenAiHelper: () -> Unit = {},
    onOpenAddChild: (() -> Unit)? = null,
    doneHomeworkIds: Set<String> = emptySet(),
    showFirstRunTips: Boolean = false,
    onDismissFirstRunTips: () -> Unit = {},
    isChildUnlinked: Boolean = false,
) {
    val reduceMotion = LocalReduceMotion.current
    val scrollBottomPadding = rememberScrollBottomPadding(extraGap = DesignTokens.Spacing.md)
    var fallbackCodeInput by rememberSaveable { mutableStateOf("") }
    var showChildSwitcher by rememberSaveable { mutableStateOf(false) }
    var wasRefreshing by remember { mutableStateOf(false) }
    var showJustUpdated by remember { mutableStateOf(false) }

    LaunchedEffect(isRefreshing, isOnline) {
        if (isRefreshing) {
            wasRefreshing = true
            showJustUpdated = false
        } else if (wasRefreshing) {
            wasRefreshing = false
            if (isOnline) {
                showJustUpdated = true
            }
        }
    }
    LaunchedEffect(showJustUpdated) {
        if (showJustUpdated) {
            delay(JUST_UPDATED_DURATION_MS)
            showJustUpdated = false
        }
    }

    val resolvedCodeInput = linkCodeInput ?: fallbackCodeInput
    val resolvedCodeChange: (String) -> Unit = onLinkCodeInputChange ?: { fallbackCodeInput = it }
    val loadedList = (childrenState as? ScreenDataState.Content)?.data ?: children
    val activeHeaderChild = loadedList.getOrNull(
        selectedChildIndex.coerceIn(0, (loadedList.size - 1).coerceAtLeast(0)),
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
                start = DesignTokens.Spacing.screenMargin,
                end = DesignTokens.Spacing.screenMargin,
                top = DesignTokens.Spacing.sm,
                bottom = scrollBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
        ) {
            item(key = "home_header") {
                val childClassText = activeHeaderChild?.let { summary ->
                    val classLabel = listOf(summary.child.className.trim(), summary.child.section.trim())
                        .filter { it.isNotEmpty() }
                        .joinToString("-")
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
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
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
                            modifier = Modifier.weight(1f),
                        )
                        androidx.compose.material3.IconButton(
                            onClick = onOpenAiHelper,
                            modifier = Modifier.testTag("parent_home_ai_helper_btn"),
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.AutoAwesome,
                                contentDescription = parentUiStr(isHindi, "AI सहायक", "AI Helper"),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        androidx.compose.material3.IconButton(
                            onClick = onOpenMessenger,
                            modifier = Modifier.testTag("parent_home_messenger_btn"),
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = androidx.compose.material.icons.Icons.Rounded.Forum,
                                contentDescription = parentUiStr(isHindi, "कैंपस मैसेंजर", "Campus Messenger"),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    AnimatedVisibility(visible = showJustUpdated) {
                        Text(
                            text = stringResource(R.string.ui_just_updated),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("home_just_updated_caption"),
                        )
                    }
                    if (isDemoSession) {
                        Text(
                            text = stringResource(R.string.demo_mode_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if ((!isOnline || isFromCache) && children.isNotEmpty()) {
                        OfflineBanner(isOffline = !isOnline, onRetry = onRefresh)
                    }
                }
            }

            if (showFirstRunTips && childrenState is ScreenDataState.Content && !requiresAppUpdate) {
                item(key = "first_run_tips") {
                    HomeFirstRunTipsCard(onDismiss = onDismissFirstRunTips)
                }
            }

            item(key = "home_content") {
                if (requiresAppUpdate) {
                    DesignUpdateRequiredCard()
                    return@item
                }

                AnimatedContent(
                    targetState = childrenState,
                    transitionSpec = {
                        if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                        else fadeIn() togetherWith fadeOut()
                    },
                    label = "home_state_transition",
                ) { state ->
                    when (state) {
                        ScreenDataState.Loading -> Column(
                            modifier = Modifier.testTag("home_loading_skeleton"),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                        ) {
                            repeat(4) { SkeletonCard() }
                        }

                        ScreenDataState.Empty -> if (isChildUnlinked) {
                            EmptyState(
                                icon = Icons.Rounded.LinkOff,
                                title = stringResource(R.string.child_unlinked_title),
                                subtitle = stringResource(R.string.child_unlinked_subtitle),
                                actionLabel = stringResource(R.string.child_unlinked_relink_button),
                                onActionClick = onOpenAddChild ?: onRetry,
                                actionTestTag = "child_unlinked_relink_button",
                                testTag = "child_unlinked_state",
                            )
                        } else {
                            HomeEmptyStateContent(
                                isUsingFirestore = isUsingFirestore,
                                isDemoSession = isDemoSession,
                                twoStepAddChildState = twoStepAddChildState,
                                onTwoStepSchoolCodeChange = onTwoStepSchoolCodeChange,
                                onTwoStepFindSchool = onTwoStepFindSchool,
                                onTwoStepChangeSchool = onTwoStepChangeSchool,
                                onTwoStepChildCodeChange = onTwoStepChildCodeChange,
                                onTwoStepSubmitChildCode = onTwoStepSubmitChildCode,
                                onTwoStepAdvancedTokenChange = onTwoStepAdvancedTokenChange,
                                onTwoStepSubmitAdvancedToken = onTwoStepSubmitAdvancedToken,
                                onTwoStepOpenAdvancedToken = onTwoStepOpenAdvancedToken,
                                onTwoStepBackToSteps = onTwoStepBackToSteps,
                                resolvedCodeInput = resolvedCodeInput,
                                resolvedCodeChange = resolvedCodeChange,
                                onSubmitLinkCode = onSubmitLinkCode,
                                isLinkingChild = isLinkingChild,
                                linkCodeError = linkCodeError,
                                linkCooldownRemainingMinutes = linkCooldownRemainingMinutes,
                                onOpenAddChild = onOpenAddChild,
                            )
                        }

                        ScreenDataState.Error -> if (isChildUnlinked && dataErrorKind == DataErrorKind.PERMISSION_DENIED) {
                            EmptyState(
                                icon = Icons.Rounded.LinkOff,
                                title = stringResource(R.string.child_unlinked_title),
                                subtitle = stringResource(R.string.child_unlinked_subtitle),
                                actionLabel = stringResource(R.string.child_unlinked_relink_button),
                                onActionClick = onOpenAddChild ?: onRetry,
                                actionTestTag = "child_unlinked_relink_button",
                                testTag = "child_unlinked_state",
                            )
                        } else {
                            DesignDataErrorState(
                                onRetry = onRetry,
                                cardTestTag = "home_error_state",
                                retryTestTag = "home_retry_button",
                                errorKind = dataErrorKind,
                                onRelink = onOpenAddChild,
                            )
                        }

                        is ScreenDataState.Content -> {
                            val loadedChildren = state.data
                            val activeSummary = loadedChildren.getOrNull(
                                selectedChildIndex.coerceIn(0, (loadedChildren.size - 1).coerceAtLeast(0)),
                            )
                            HomeLoadedBody(
                                loadedChildren = loadedChildren,
                                selectedChildIndex = selectedChildIndex,
                                activeSummary = activeSummary,
                                isHindi = isHindi,
                                isOffline = !isOnline,
                                isDemoSession = isDemoSession,
                                unreadNoticesCount = unreadNoticesCount,
                                doneHomeworkIds = doneHomeworkIds,
                                nowMs = nowMsProvider(),
                                busRowUiState = busRowUiState,
                                canOpenSwitcher = loadedChildren.size > 1 || onOpenAddChild != null,
                                onOpenSwitcher = { showChildSwitcher = true },
                                onSelectChild = onSelectChild,
                                onOpenAttendance = onOpenAttendance,
                                onOpenFees = onOpenFees,
                                onOpenNotices = onOpenNotices,
                                onOpenResults = onOpenResults,
                                onOpenDiary = onOpenDiary,
                                onOpenCurriculum = onOpenCurriculum,
                                onOpenLibrary = onOpenLibrary,
                                onOpenTimetable = onOpenTimetable,
                                onOpenCalendar = onOpenCalendar,
                                onOpenBusTracking = onOpenBusTracking,
                                onOpenMessenger = onOpenMessenger,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showChildSwitcher && loadedList.isNotEmpty()) {
        ChildSwitcherBottomSheet(
            children = loadedList,
            selectedChildIndex = selectedChildIndex,
            isHindi = isHindi,
            onSelectChild = onSelectChild,
            onDismiss = { showChildSwitcher = false },
            onAddChild = onOpenAddChild,
        )
    }
}

@Composable
private fun HomeEmptyStateContent(
    isUsingFirestore: Boolean,
    isDemoSession: Boolean,
    twoStepAddChildState: AddChildFlowUiState?,
    onTwoStepSchoolCodeChange: (String) -> Unit,
    onTwoStepFindSchool: () -> Unit,
    onTwoStepChangeSchool: () -> Unit,
    onTwoStepChildCodeChange: (String) -> Unit,
    onTwoStepSubmitChildCode: () -> Unit,
    onTwoStepAdvancedTokenChange: (String) -> Unit,
    onTwoStepSubmitAdvancedToken: () -> Unit,
    onTwoStepOpenAdvancedToken: () -> Unit,
    onTwoStepBackToSteps: () -> Unit,
    resolvedCodeInput: String,
    resolvedCodeChange: (String) -> Unit,
    onSubmitLinkCode: () -> Unit,
    isLinkingChild: Boolean,
    linkCodeError: String?,
    linkCooldownRemainingMinutes: Int,
    onOpenAddChild: (() -> Unit)?,
) {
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
        EmptyState(
            icon = Icons.Rounded.FamilyRestroom,
            title = stringResource(R.string.empty_children_title),
            subtitle = stringResource(R.string.empty_children_subtitle),
            actionLabel = if (onOpenAddChild != null) stringResource(R.string.add_child_button) else null,
            onActionClick = onOpenAddChild,
            actionTestTag = "home_empty_add_child_button",
            testTag = "home_empty_state",
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeLoadedBody(
    loadedChildren: List<ChildSummary>,
    selectedChildIndex: Int,
    activeSummary: ChildSummary?,
    isHindi: Boolean,
    isOffline: Boolean = false,
    isDemoSession: Boolean,
    unreadNoticesCount: Int,
    doneHomeworkIds: Set<String>,
    nowMs: Long,
    busRowUiState: HomeBusRowState?,
    canOpenSwitcher: Boolean,
    onOpenSwitcher: () -> Unit,
    onSelectChild: (Int) -> Unit,
    onOpenAttendance: () -> Unit,
    onOpenFees: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenResults: () -> Unit,
    onOpenDiary: () -> Unit,
    onOpenCurriculum: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBusTracking: () -> Unit,
    onOpenMessenger: () -> Unit = {},
) {
    val context = LocalContext.current
    var showChessSheet by rememberSaveable { mutableStateOf(false) }
    var showCommunityAiSheet by rememberSaveable { mutableStateOf(false) }
    var activeFeedbackEffect by remember { mutableStateOf<com.example.parent.model.ParentFeedbackEffectSpec?>(null) }
    val orgId = activeSummary?.child?.orgId.orEmpty()
    var syncedPolicy by remember(orgId) {
        val cachedBanner = ParentSuiteLocalPrefs.getCachedSuiteBanner(context)
        mutableStateOf(ParentSyncedSuitePolicy(announcementBanner = cachedBanner))
    }
    var policyNotice by remember(orgId) { mutableStateOf<String?>(null) }
    LaunchedEffect(orgId) {
        if (orgId.isNotBlank()) {
            ParentSuiteCloudSync.fetchSuitePolicy(context, orgId).onSuccess { remote ->
                syncedPolicy = remote
                ParentSuiteLocalPrefs.setSchoolDefaultUiPattern(context, remote.uiPattern)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)) {
        if (syncedPolicy.announcementBanner.isNotBlank()) {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = syncedPolicy.announcementBanner,
                icon = Icons.Rounded.Campaign,
                testTag = "home_synced_announcement_banner",
            )
        }
        if (activeSummary != null) {
            HomeSelectedChildCard(
                summary = activeSummary,
                isSingleChild = loadedChildren.size == 1,
                isHindi = isHindi,
                isDemoSession = isDemoSession,
                onOpenSwitcher = if (canOpenSwitcher) onOpenSwitcher else null,
            )
            if (loadedChildren.size > 1) {
                HomeChildChipRow(
                    children = loadedChildren,
                    selectedChildIndex = selectedChildIndex,
                    isHindi = isHindi,
                    onSelectChild = onSelectChild,
                )
            }

            if (activeSummary.child.status == ChildEnrollmentStatus.LEFT) {
                HomeChildLeftStatusBanner(
                    readOnlyUntilMs = activeSummary.child.readOnlyUntilMs,
                    leftDateLabel = ParentDisplayFormatters.formatDate(
                        raw = activeSummary.child.leftDateLabel,
                        isHindi = isHindi,
                    ),
                    isHindi = isHindi,
                )
            }

            val attendance = activeSummary.attendanceSummary
            val (todayText, attendanceTone) = when (attendance.todayStatus) {
                AttendanceStatus.PRESENT -> stringResource(R.string.status_present) to StatusTone.SUCCESS
                AttendanceStatus.ABSENT -> stringResource(R.string.status_absent) to StatusTone.DANGER
                AttendanceStatus.LEAVE -> stringResource(R.string.status_leave) to StatusTone.WARNING
                AttendanceStatus.HOLIDAY -> stringResource(R.string.status_holiday) to StatusTone.NEUTRAL
                AttendanceStatus.NO_DATA -> stringResource(R.string.status_no_data) to StatusTone.NEUTRAL
            }
            val fees = activeSummary.feesSummary
            val hasDueFees = fees.effectiveDuePaise > 0L
            val formattedFeeDueDate = ParentDisplayFormatters.formatDate(raw = fees.dueDateLabel, isHindi = isHindi)
            val dueAmountText = ParentDisplayFormatters.formatRupeesFromPaise(fees.effectiveDuePaise)
            val feeHeadline = if (hasDueFees) dueAmountText else stringResource(R.string.no_pending_fees)
            val feeSubtitle = if (hasDueFees && formattedFeeDueDate.isNotBlank() && formattedFeeDueDate != "—") {
                stringResource(R.string.due_by_format, formattedFeeDueDate)
            } else {
                stringResource(R.string.tap_to_view)
            }
            val hwCounts = remember(activeSummary.diaryEntries, doneHomeworkIds, nowMs) {
                LearningScheduleHelpers.computeHomeworkSummaryCounts(
                    activeSummary.diaryEntries, doneHomeworkIds, nowMs,
                )
            }

            StaggeredGlassEntrance(index = 0) {
                HomeTodayStatsGrid(
                    attendanceText = todayText,
                    attendanceTone = attendanceTone,
                    homeworkDueToday = hwCounts.dueToday,
                    feeDueText = if (hasDueFees) dueAmountText else stringResource(R.string.no_pending_fees),
                    hasDueFees = hasDueFees,
                    unreadNoticesCount = unreadNoticesCount,
                    onOpenAttendance = onOpenAttendance,
                    onOpenDiary = onOpenDiary,
                    onOpenFees = onOpenFees,
                    onOpenNotices = onOpenNotices,
                )
            }

            if (hasDueFees) {
                StaggeredGlassEntrance(index = 1) {
                    HomeFeeDueBanner(
                        amountText = dueAmountText,
                        dueDateText = formattedFeeDueDate,
                        onClick = onOpenFees,
                    )
                }
            }

            val transportInfo = activeSummary.child.transport
            if (transportInfo != null) {
                StaggeredGlassEntrance(index = 2) {
                    HomeTransportSummaryCard(
                        transport = transportInfo,
                        busRowUiState = busRowUiState,
                        isHindi = isHindi,
                        onOpenBusTracking = onOpenBusTracking,
                    )
                }
            }

            StaggeredGlassEntrance(index = 3) {
                HomeSummaryCard(
                    title = stringResource(R.string.card_today_attendance),
                    headline = todayText,
                    subtitle = stringResource(R.string.monthly_percentage_format, attendance.percentage),
                    icon = Icons.Rounded.CheckCircle,
                    iconTone = attendanceTone,
                    showDemoBadge = false,
                    testTag = "home_card_attendance",
                    onClick = onOpenAttendance,
                )
            }

            StaggeredGlassEntrance(index = 4) {
                HomeSummaryCard(
                    title = stringResource(R.string.card_pending_fees),
                    headline = feeHeadline,
                    subtitle = feeSubtitle,
                    icon = Icons.Rounded.AccountBalanceWallet,
                    iconTone = if (hasDueFees) StatusTone.WARNING else StatusTone.SUCCESS,
                    showDemoBadge = false,
                    testTag = "home_card_fees",
                    onClick = onOpenFees,
                )
            }

            val timetableInfo = activeSummary.timetable
            if (timetableInfo != null && timetableInfo.hasAnyPeriods) {
                StaggeredGlassEntrance(index = 5) {
                    HomeTimetableCard(
                        timetable = timetableInfo,
                        isHindi = isHindi,
                        showDemoBadge = false,
                        nowMs = nowMs,
                        onClick = onOpenTimetable,
                    )
                }
            }

            if (LearningScheduleHelpers.nextUpcomingCalendarItem(activeSummary.calendar, nowMs) != null) {
                StaggeredGlassEntrance(index = 6) {
                    HomeCalendarNextCard(
                        calendarItems = activeSummary.calendar,
                        isHindi = isHindi,
                        showDemoBadge = false,
                        nowMs = nowMs,
                        onClick = onOpenCalendar,
                    )
                }
            }

            val latestNotice = activeSummary.latestNotices.firstOrNull()
            val formattedNoticeDate = latestNotice?.let {
                ParentDisplayFormatters.formatDate(raw = it.dateLabel, isHindi = isHindi)
            }?.takeIf { it.isNotBlank() && it != "—" }
            val unreadBadgeLabel = if (unreadNoticesCount > 0) {
                stringResource(R.string.home_unread_count_format, unreadNoticesCount)
            } else {
                null
            }
            StaggeredGlassEntrance(index = 7) {
                HomeSummaryCard(
                    title = stringResource(R.string.card_latest_notice),
                    headline = if (latestNotice != null) {
                        (parentUiStr(isHindi, latestNotice.titleHi, latestNotice.titleEn))
                            .ifBlank { stringResource(R.string.card_latest_notice) }
                    } else {
                        stringResource(R.string.empty_notices_title)
                    },
                    subtitle = formattedNoticeDate ?: stringResource(R.string.tap_to_view),
                    icon = Icons.Rounded.Campaign,
                    iconTone = StatusTone.INFO,
                    showDemoBadge = false,
                    badgeText = unreadBadgeLabel,
                    badgeTestTag = "home_notices_unread_badge",
                    testTag = "home_card_notice",
                    onClick = onOpenNotices,
                )
            }

            val latestDiary = activeSummary.diaryEntries.firstOrNull()
            val formattedDiaryDate = latestDiary?.let {
                ParentDisplayFormatters.formatDate(raw = it.assignedDate, isHindi = isHindi)
            }?.takeIf { it.isNotBlank() && it != "—" }
            val diaryTitlePreview = latestDiary?.let { entry ->
                val desc = (parentUiStr(isHindi, entry.descriptionHi, entry.descriptionEn)).trim()
                val subject = (parentUiStr(isHindi, entry.subjectHi, entry.subjectEn)).trim()
                val firstSegment = ParentDisplayFormatters.parseDiaryLines(desc)
                    .firstOrNull()
                    ?.let { seg -> if (seg.prefix != null) "${seg.prefix} ${seg.text}" else seg.text }
                    .orEmpty()
                listOf(subject, firstSegment.ifBlank { desc })
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { parentUiStr(isHindi, entry.titleHi, entry.titleEn) }
            }
            StaggeredGlassEntrance(index = 8) {
                HomeSummaryCard(
                    title = stringResource(R.string.card_latest_diary),
                    headline = diaryTitlePreview?.ifBlank { stringResource(R.string.home_no_diary) }
                        ?: stringResource(R.string.home_no_diary),
                    subtitle = formattedDiaryDate ?: stringResource(R.string.tap_to_view),
                    icon = Icons.AutoMirrored.Rounded.MenuBook,
                    iconTone = StatusTone.INFO,
                    showDemoBadge = false,
                    testTag = "home_card_diary",
                    onClick = onOpenDiary,
                )
            }

            val event = activeSummary.upcomingEvent
            if (event.titleEn.isNotBlank() || event.titleHi.isNotBlank()) {
                val formattedEventDate = ParentDisplayFormatters.formatDate(raw = event.dateLabel, isHindi = isHindi)
                StaggeredGlassEntrance(index = 9) {
                    HomeSummaryCard(
                        title = stringResource(R.string.card_upcoming_event),
                        headline = parentUiStr(isHindi, event.titleHi, event.titleEn),
                        subtitle = listOfNotNull(
                            formattedEventDate.takeIf { it.isNotBlank() },
                            (parentUiStr(isHindi, event.subtitleHi, event.subtitleEn)).takeIf { it.isNotBlank() },
                        ).joinToString(" • ").ifBlank { stringResource(R.string.tap_to_view) },
                        icon = Icons.Rounded.Event,
                        iconTone = StatusTone.SUCCESS,
                        showDemoBadge = false,
                        testTag = "home_card_event",
                        onClick = onOpenCalendar,
                    )
                }
            }

            if (activeSummary.curriculum.isNotEmpty()) {
                StaggeredGlassEntrance(index = 10) {
                    CurriculumHomeSummaryCard(
                        curriculum = activeSummary.curriculum,
                        showDemoBadge = false,
                        onClick = onOpenCurriculum,
                    )
                }
            }

            val libraryInfo = activeSummary.library
            if (libraryInfo != null && libraryInfo.hasDisplayableSummary) {
                StaggeredGlassEntrance(index = 11) {
                    LibraryHomeSummaryCard(
                        library = libraryInfo,
                        showDemoBadge = false,
                        onClick = onOpenLibrary,
                    )
                }
            }

            if (syncedPolicy.allowParentChildWiki || syncedPolicy.allowParentOfflineChess || syncedPolicy.allowParentCommunityAccess) {
                StaggeredGlassEntrance(index = 12) {
                    ChildKnowledgeWikiAndOfflineChessCard(
                        summary = activeSummary,
                        isOffline = isOffline,
                        isHindi = isHindi,
                        showChessButton = syncedPolicy.allowParentOfflineChess,
                        showAiLabel = syncedPolicy.allowParentAiHelper,
                        onOpenChessGame = {
                            if (syncedPolicy.allowParentOfflineChess) {
                                policyNotice = null
                                showChessSheet = true
                            }
                        },
                        onOpenCommunityHub = onOpenMessenger,
                    )
                }
            }
            policyNotice?.let { msg ->
                StatusMessageBox(
                    tone = StatusTone.WARNING,
                    message = msg,
                    testTag = "home_policy_restricted_banner",
                )
            }

            val effectiveUpdatedMs = activeSummary.child.publishedAtMs
                ?.takeIf { it > 0L }
                ?: activeSummary.child.updatedAtMs
            if (effectiveUpdatedMs > 0L) {
                val formattedTimestamp = ParentDisplayFormatters.formatDateTimeMs(effectiveUpdatedMs, isHindi = isHindi)
                val isStale = (nowMs - effectiveUpdatedMs) > STALE_THRESHOLD_MS
                if (formattedTimestamp.isNotBlank() || isStale) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (formattedTimestamp.isNotBlank()) {
                            DesignStatusChip(
                                text = stringResource(R.string.last_updated_format, formattedTimestamp),
                                tone = StatusTone.NEUTRAL,
                                testTag = "home_last_updated_text",
                            )
                        }
                        if (isStale) {
                            DesignStatusChip(
                                text = stringResource(R.string.home_stale_data_chip),
                                tone = StatusTone.WARNING,
                                testTag = "home_stale_data_chip",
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

    if (showChessSheet) {
        OfflineChessModalSheet(
            isOffline = isOffline,
            isHindi = isHindi,
            onDismiss = { showChessSheet = false },
        )
    }

    if (showCommunityAiSheet) {
        ParentCommunityAndAiModalSheet(
            summary = activeSummary,
            isHindi = isHindi,
            onDismiss = { showCommunityAiSheet = false },
        )
    }

    com.example.parent.ui.components.ParentFeedbackBurstOverlay(
        effect = activeFeedbackEffect,
        isHindi = isHindi,
        reduceMotion = com.example.parent.ui.theme.LocalReduceMotion.current,
        onFinished = { activeFeedbackEffect = null },
    )
}

private const val STALE_THRESHOLD_MS = 48L * 60L * 60L * 1000L
private const val JUST_UPDATED_DURATION_MS = 4_000L
