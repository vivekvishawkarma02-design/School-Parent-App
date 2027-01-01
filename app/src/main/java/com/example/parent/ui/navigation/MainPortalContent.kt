package com.example.parent.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.example.parent.R
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.EmptyState
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.BusTrackingScreen
import com.example.parent.ui.screens.CurriculumScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.HomeworkScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.LearningHubScreen
import com.example.parent.ui.screens.LibraryScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.OpenSourceLicensesScreen
import com.example.parent.ui.screens.ParentAiHelperScreen
import com.example.parent.ui.screens.ParentMessengerScreen
import com.example.parent.ui.screens.ParentUserProfileScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.LocalReduceMotion

@Composable
internal fun MainPortalContent(
    uiState: ParentUiState,
    isHindi: Boolean,
    subScreen: SubScreen,
    requestedNoticesSegment: Int,
    env: MainPortalEnvironment,
    callbacks: MainPortalCallbacks,
) {
    val reduceMotion = LocalReduceMotion.current
    val slideOffsetPx = with(LocalDensity.current) { DesignTokens.Motion.SCREEN_SLIDE_OFFSET.roundToPx() }
    val stateHolder = rememberSaveableStateHolder()
    val isOffline = !uiState.isOnline
    val contentModifier = Modifier
        .widthIn(max = DesignTokens.Touch.contentMaxWidth)
        .fillMaxSize()

    BackHandler(enabled = subScreen is SubScreen.None && uiState.currentTab != MainTab.HOME) {
        callbacks.onSelectTab(MainTab.HOME)
    }

    AnimatedContent(
        targetState = subScreen,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(tween(DesignTokens.Motion.INSTANT_MS)) togetherWith
                    fadeOut(tween(DesignTokens.Motion.INSTANT_MS))
            } else {
                val enteringSub = targetState !is SubScreen.None
                val duration = DesignTokens.Motion.SCREEN_TRANSITION_MS
                val easing = DesignTokens.Motion.easing
                val enterSlide = slideInHorizontally(tween(duration, easing = easing)) {
                    if (enteringSub) slideOffsetPx else -slideOffsetPx
                }
                val exitSlide = slideOutHorizontally(tween(duration, easing = easing)) {
                    if (enteringSub) -slideOffsetPx else slideOffsetPx
                }
                (fadeIn(tween(duration, easing = easing)) + enterSlide) togetherWith
                    (fadeOut(tween(duration, easing = easing)) + exitSlide)
            }
        },
        label = "portal_subscreen_transition",
    ) { activeSub ->
        when (activeSub) {
            SubScreen.Homework -> HomeworkScreen(
                diaryEntries = uiState.diaryEntries,
                isHindi = isHindi,
                onBack = callbacks.onCloseHomework,
                onOpenDiaryDetail = { callbacks.onOpenDetail(DetailPayload.Diary(it)) },
                selectedChild = uiState.selectedChild,
                diaryState = uiState.diaryState,
                isRefreshing = uiState.isRefreshing,
                onRefresh = callbacks.onRefresh,
                onRetry = callbacks.onRetry,
                isDemoSession = uiState.isDemoSession,
                requiresAppUpdate = uiState.requiresAppUpdate,
                dataErrorKind = uiState.dataErrorKind,
                nowMsProvider = env.nowMsProvider,
                doneEntryIds = env.homeworkLocalState.doneEntryIds,
                unreadDiaryIds = env.homeworkLocalState.unreadDiaryIds,
                onToggleDone = env.homeworkLocalState.onToggleDone,
                isOffline = isOffline,
                modifier = contentModifier,
            )

            SubScreen.Curriculum -> {
                val selectedChild = uiState.selectedChild
                val curriculumList = selectedChild?.curriculum.orEmpty()
                CurriculumScreen(
                    curriculum = curriculumList,
                    isHindi = isHindi,
                    onBack = callbacks.onCloseSubScreen,
                    curriculumState = mapChildFieldState(uiState.childrenState, curriculumList, curriculumList.isNotEmpty()),
                    childStatus = selectedChild?.child?.status ?: ChildEnrollmentStatus.ACTIVE,
                    readOnlyUntilMs = selectedChild?.child?.readOnlyUntilMs,
                    leftDateLabel = selectedChild?.child?.leftDateLabel.orEmpty(),
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = callbacks.onRefresh,
                    onRetry = callbacks.onRetry,
                    isDemoSession = uiState.isDemoSession,
                    requiresAppUpdate = uiState.requiresAppUpdate,
                    dataErrorKind = uiState.dataErrorKind,
                    isOffline = isOffline,
                    modifier = contentModifier,
                )
            }

            SubScreen.Library -> {
                val selectedChild = uiState.selectedChild
                val libraryData = selectedChild?.library
                LibraryScreen(
                    library = libraryData,
                    isHindi = isHindi,
                    onBack = callbacks.onCloseSubScreen,
                    libraryState = mapChildFieldState(uiState.childrenState, libraryData, libraryData?.hasDisplayableSummary == true),
                    childStatus = selectedChild?.child?.status ?: ChildEnrollmentStatus.ACTIVE,
                    readOnlyUntilMs = selectedChild?.child?.readOnlyUntilMs,
                    leftDateLabel = selectedChild?.child?.leftDateLabel.orEmpty(),
                    isRefreshing = uiState.isRefreshing,
                    onRefresh = callbacks.onRefresh,
                    onRetry = callbacks.onRetry,
                    isDemoSession = uiState.isDemoSession,
                    requiresAppUpdate = uiState.requiresAppUpdate,
                    dataErrorKind = uiState.dataErrorKind,
                    nowMsProvider = env.nowMsProvider,
                    isOffline = isOffline,
                    modifier = contentModifier,
                )
            }

            SubScreen.Results -> ResultsScreen(
                results = uiState.results,
                isHindi = isHindi,
                onResultDetailClosed = callbacks.onTaskCompleted,
                selectedChild = uiState.selectedChild,
                resultsState = uiState.resultsState,
                isRefreshing = uiState.isRefreshing,
                onRefresh = callbacks.onRefresh,
                onRetry = callbacks.onRetry,
                isDemoSession = uiState.isDemoSession,
                requiresAppUpdate = uiState.requiresAppUpdate,
                dataErrorKind = uiState.dataErrorKind,
                isOffline = isOffline,
                onBack = callbacks.onCloseSubScreen,
                modifier = contentModifier,
            )

            SubScreen.BusTracking -> BusTrackingScreen(
                uiState = env.busUiState,
                isHindi = isHindi,
                onBack = callbacks.onCloseBusTracking,
                onSelectShift = callbacks.onBusSelectShift,
                onTapToContinue = callbacks.onBusTapToContinue,
                isOffline = isOffline,
                onRetry = callbacks.onBusTapToContinue,
                selectedChild = uiState.selectedChild,
                modifier = contentModifier,
            )

            SubScreen.Messenger -> ParentMessengerScreen(
                user = uiState.currentUser,
                summary = uiState.selectedChild,
                isHindi = isHindi,
                isOffline = isOffline,
                onBack = callbacks.onCloseSubScreen,
                onOpenUserProfile = callbacks.onOpenUserProfile,
                onOpenAiHelper = callbacks.onOpenAiHelper,
                modifier = contentModifier,
            )

            SubScreen.AiHelper -> ParentAiHelperScreen(
                user = uiState.currentUser,
                summary = uiState.selectedChild,
                isHindi = isHindi,
                onBack = callbacks.onCloseSubScreen,
                onOpenMessenger = callbacks.onOpenMessenger,
                onOpenFees = {
                    callbacks.onCloseSubScreen()
                    callbacks.onSelectTab(MainTab.FEES)
                },
                onOpenBusTracking = callbacks.onOpenBusTracking,
                modifier = contentModifier,
            )

            SubScreen.UserProfile -> ParentUserProfileScreen(
                user = uiState.currentUser,
                isHindi = isHindi,
                onBack = callbacks.onCloseSubScreen,
                modifier = contentModifier,
            )

            SubScreen.Timetable -> TimetableSubScreenContent(
                uiState = uiState,
                isHindi = isHindi,
                onBack = callbacks.onCloseSubScreen,
                onRefresh = callbacks.onRefresh,
                onRetry = callbacks.onRetry,
                nowMsProvider = env.nowMsProvider,
                modifier = contentModifier,
            )

            SubScreen.Calendar -> CalendarSubScreenContent(
                uiState = uiState,
                isHindi = isHindi,
                onBack = callbacks.onCloseSubScreen,
                onRefresh = callbacks.onRefresh,
                onRetry = callbacks.onRetry,
                nowMsProvider = env.nowMsProvider,
                onFeedbackMessage = callbacks.onCalendarFeedback,
                modifier = contentModifier,
            )

            is SubScreen.Detail -> NoticeDiaryDetailScreen(
                payload = activeSub.payload,
                isHindi = isHindi,
                onBack = callbacks.onCloseDetail,
                isDemoSession = uiState.isDemoSession,
                childName = uiState.selectedChild?.child?.displayName(isHindi).orEmpty(),
                schoolName = uiState.selectedChild?.child?.displaySchool(isHindi).orEmpty(),
                modifier = contentModifier,
            )

            SubScreen.Profile -> ProfileSettingsScreen(
                user = uiState.currentUser,
                children = uiState.children,
                language = uiState.language,
                themeMode = uiState.themeMode,
                isHindi = isHindi,
                onBack = callbacks.onCloseProfile,
                onLanguageChange = callbacks.onLanguageChange,
                onThemeChange = callbacks.onThemeChange,
                onSignOut = callbacks.onSignOut,
                onOpenDeleteRequest = { callbacks.onOpenPlaceholder(InfoPlaceholderType.DELETE_ACCOUNT) },
                onOpenPrivacyPolicy = { callbacks.onOpenPlaceholder(InfoPlaceholderType.PRIVACY_POLICY) },
                onOpenTerms = { callbacks.onOpenPlaceholder(InfoPlaceholderType.TERMS_OF_SERVICE) },
                isDebugBuild = uiState.isDebugBuild,
                demoDataMode = uiState.demoDataMode,
                onDemoDataModeChange = callbacks.onDemoDataModeChange,
                isPrivacyOptionsRequired = uiState.isPrivacyOptionsRequired || env.isPrivacyOptionsRequiredOverride,
                onOpenAdPrivacyOptions = callbacks.onOpenAdPrivacyOptions,
                debugConsentGeography = uiState.debugConsentGeography,
                onDebugConsentGeographyChange = callbacks.onDebugConsentGeographyChange,
                appLockEnabled = uiState.appLock.isEnabled,
                appLockGraceDelay = uiState.appLock.graceDelay,
                appLockEnrollmentHelpVisible = uiState.appLockEnrollmentHelpVisible,
                onAppLockToggle = callbacks.onAppLockToggle,
                onAppLockGraceDelayChange = callbacks.onAppLockGraceDelayChange,
                crashReportsEnabled = uiState.crashReportsEnabled,
                onCrashReportsToggle = callbacks.onCrashReportsToggle,
                onDebugTestCrash = callbacks.onDebugTestCrash,
                isDemoSession = uiState.isDemoSession,
                isUsingFirestore = uiState.isUsingFirestore,
                onOpenAddChildDialog = callbacks.onOpenAddChildDialog,
                onRemoveChildAccess = callbacks.onRemoveChildAccess,
                selfUnlinkSupported = uiState.selfUnlinkSupported,
                debugDataSourceOverride = uiState.debugDataSourceOverride,
                onDebugDataSourceOverrideChange = callbacks.onDebugDataSourceOverrideChange,
                onOpenLinkCheck = callbacks.onOpenLinkCheck,
                legalSupportConfig = uiState.legalSupportConfig,
                onOpenLicenses = callbacks.onOpenLicenses,
                onShowExternalLinkError = callbacks.onShowExternalLinkError,
                selectedChildIndex = uiState.selectedChildIndex,
                onOpenUserProfile = callbacks.onOpenUserProfile,
                onSelectChild = callbacks.onSelectChild,
                vibrationEnabled = env.vibrationEnabled,
                onVibrationToggle = callbacks.onVibrationToggle,
                onOpenReportProblem = callbacks.onOpenReportProblem,
                isOffline = !uiState.isOnline,
                onRetrySync = callbacks.onRefresh,
                modifier = contentModifier,
            )

            SubScreen.LinkCheck -> LinkCheckScreen(
                uid = uiState.currentUser?.uid,
                isDemoUser = uiState.currentUser?.isDemoMode ?: true,
                isOnline = uiState.isOnline,
                isUsingFirestore = uiState.isUsingFirestore,
                selectedChildDocumentPath = uiState.selectedChild?.child?.documentPath,
                onRunDiagnostics = callbacks.onRunLinkDiagnostics,
                onBack = callbacks.onCloseLinkCheck,
                onCopyFeedback = callbacks.onLinkCheckCopied,
                isDemoSession = uiState.isDemoSession,
                selectedChildRichFields = env.selectedChildRichFields,
                schoolLookupDiagnostic = env.schoolLookupDiagnostic,
                adDiagnostics = env.adDiagnostics,
                onOpenReportProblem = callbacks.onOpenReportProblem,
                modifier = contentModifier,
            )

            SubScreen.OpenSourceLicenses -> OpenSourceLicensesScreen(
                onBack = callbacks.onCloseLicenses,
                isDemoSession = uiState.isDemoSession,
                modifier = contentModifier,
            )

            is SubScreen.InfoPlaceholder -> InfoPlaceholderScreen(
                type = activeSub.type,
                onBack = callbacks.onClosePlaceholder,
                isDemoSession = uiState.isDemoSession,
                legalSupportConfig = uiState.legalSupportConfig,
                deletionState = uiState.accountDeletion,
                onDeleteAccountConfirm = callbacks.onDeleteAccountConfirm,
                onFinishDeletion = callbacks.onFinishDeletion,
                onResetDeletion = callbacks.onResetDeletion,
                modifier = contentModifier,
            )

            SubScreen.None -> AnimatedContent(
                targetState = uiState.currentTab,
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        val dur = DesignTokens.Motion.TAB_SWITCH_MS
                        fadeIn(tween(dur, easing = DesignTokens.Motion.easing)) togetherWith
                            fadeOut(tween(dur, easing = DesignTokens.Motion.easing))
                    }
                },
                label = "portal_tab_transition",
            ) { tab ->
                stateHolder.SaveableStateProvider(tab.name) {
                    PrimaryTabDestination(
                        tab = tab,
                        uiState = uiState,
                        isHindi = isHindi,
                        requestedNoticesSegment = requestedNoticesSegment,
                        env = env,
                        callbacks = callbacks,
                        contentModifier = contentModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryTabDestination(
    tab: MainTab,
    uiState: ParentUiState,
    isHindi: Boolean,
    requestedNoticesSegment: Int,
    env: MainPortalEnvironment,
    callbacks: MainPortalCallbacks,
    contentModifier: Modifier,
) {
    val twoStep = env.twoStepCallbacks
    val isOffline = !uiState.isOnline
    when (tab) {
        MainTab.HOME -> HomeScreen(
            children = uiState.children,
            selectedChildIndex = uiState.selectedChildIndex,
            isHindi = isHindi,
            onSelectChild = callbacks.onSelectChild,
            onOpenAttendance = { callbacks.onSelectTab(MainTab.ATTENDANCE) },
            onOpenFees = { callbacks.onSelectTab(MainTab.FEES) },
            onOpenNotices = { callbacks.onSelectTab(MainTab.NOTICES) },
            onOpenResults = callbacks.onOpenResults,
            onOpenDiary = callbacks.onOpenHomework,
            onOpenCurriculum = callbacks.onOpenCurriculum,
            onOpenLibrary = callbacks.onOpenLibrary,
            onOpenTimetable = callbacks.onOpenTimetable,
            onOpenCalendar = callbacks.onOpenCalendar,
            onOpenMessenger = callbacks.onOpenMessenger,
            onOpenAiHelper = callbacks.onOpenAiHelper,
            unreadNoticesCount = env.unreadNoticeCount,
            childrenState = uiState.childrenState,
            isRefreshing = uiState.isRefreshing,
            onRefresh = callbacks.onRefresh,
            onRetry = callbacks.onRetry,
            isDemoSession = uiState.isDemoSession,
            isUsingFirestore = uiState.isUsingFirestore,
            requiresAppUpdate = uiState.requiresAppUpdate,
            dataErrorKind = uiState.dataErrorKind,
            isOnline = uiState.isOnline,
            isFromCache = uiState.isFromCache,
            nowMsProvider = env.nowMsProvider,
            linkCodeInput = uiState.linkCodeInput,
            onLinkCodeInputChange = callbacks.onLinkCodeInputChange,
            onSubmitLinkCode = callbacks.onSubmitLinkCode,
            isLinkingChild = uiState.isLinkingChild,
            linkCodeError = uiState.linkCodeError,
            linkCooldownRemainingMinutes = uiState.linkCooldownRemainingMinutes,
            twoStepAddChildState = env.twoStepAddChildState,
            onTwoStepSchoolCodeChange = twoStep.onSchoolCodeChange,
            onTwoStepFindSchool = twoStep.onFindSchool,
            onTwoStepChangeSchool = twoStep.onChangeSchool,
            onTwoStepChildCodeChange = twoStep.onChildCodeChange,
            onTwoStepSubmitChildCode = twoStep.onSubmitChildCode,
            onTwoStepAdvancedTokenChange = twoStep.onAdvancedTokenChange,
            onTwoStepSubmitAdvancedToken = twoStep.onSubmitAdvancedToken,
            onTwoStepOpenAdvancedToken = twoStep.onOpenAdvancedToken,
            onTwoStepBackToSteps = twoStep.onBackToSteps,
            busRowUiState = env.busUiState.toHomeRowState(),
            onOpenBusTracking = callbacks.onOpenBusTracking,
            onOpenAddChild = callbacks.onOpenAddChildDialog,
            doneHomeworkIds = env.homeworkLocalState.doneEntryIds,
            showFirstRunTips = env.showFirstRunTips,
            onDismissFirstRunTips = callbacks.onDismissFirstRunTips,
            isChildUnlinked = uiState.hasUnlinkedChildNotice,
            modifier = contentModifier,
        )

        MainTab.LEARNING -> LearningHubScreen(
            selectedChild = uiState.selectedChild,
            childrenState = uiState.childrenState,
            diaryEntries = uiState.diaryEntries,
            results = uiState.results,
            doneHomeworkIds = env.homeworkLocalState.doneEntryIds,
            isHindi = isHindi,
            isOnline = uiState.isOnline,
            isFromCache = uiState.isFromCache,
            isRefreshing = uiState.isRefreshing,
            isDemoSession = uiState.isDemoSession,
            requiresAppUpdate = uiState.requiresAppUpdate,
            dataErrorKind = uiState.dataErrorKind,
            nowMsProvider = env.nowMsProvider,
            onRefresh = callbacks.onRefresh,
            onRetry = callbacks.onRetry,
            onOpenHomework = callbacks.onOpenHomework,
            onOpenCurriculum = callbacks.onOpenCurriculum,
            onOpenTimetable = callbacks.onOpenTimetable,
            onOpenCalendar = callbacks.onOpenCalendar,
            onOpenResults = callbacks.onOpenResults,
            onOpenLibrary = callbacks.onOpenLibrary,
            onOpenAddChild = callbacks.onOpenAddChildDialog,
            modifier = contentModifier,
            isChildUnlinked = uiState.hasUnlinkedChildNotice,
        )

        else -> {
            val showUnlinked = uiState.hasUnlinkedChildNotice &&
                uiState.children.isEmpty() &&
                !uiState.requiresAppUpdate &&
                uiState.childrenState !is ScreenDataState.Loading
            if (showUnlinked) {
                Box(
                    modifier = contentModifier.padding(DesignTokens.Spacing.screenMargin),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        icon = Icons.Rounded.LinkOff,
                        title = stringResource(R.string.child_unlinked_title),
                        subtitle = stringResource(R.string.child_unlinked_subtitle),
                        actionLabel = stringResource(R.string.child_unlinked_relink_button),
                        onActionClick = callbacks.onOpenAddChildDialog,
                        actionTestTag = "child_unlinked_relink_button",
                        testTag = "child_unlinked_state",
                    )
                }
                return
            }
            when (tab) {
                MainTab.ATTENDANCE -> {
            val months = uiState.availableAttendanceMonths
            val monthIdx = months.indexOf(uiState.selectedAttendanceMonth)
            AttendanceScreen(
                summary = uiState.attendanceByMonth,
                canGoPrev = monthIdx > 0,
                canGoNext = monthIdx in 0 until months.lastIndex,
                isHindi = isHindi,
                onPrevMonth = { callbacks.onShiftMonth(-1) },
                onNextMonth = { callbacks.onShiftMonth(1) },
                selectedChild = uiState.selectedChild,
                attendanceState = uiState.attendanceState,
                isRefreshing = uiState.isRefreshing,
                onRefresh = callbacks.onRefresh,
                onRetry = callbacks.onRetry,
                isDemoSession = uiState.isDemoSession,
                requiresAppUpdate = uiState.requiresAppUpdate,
                dataErrorKind = uiState.dataErrorKind,
                isOffline = isOffline,
                modifier = contentModifier,
            )
        }

        MainTab.FEES -> FeesScreen(
            feesSummary = uiState.fees,
            isHindi = isHindi,
            onReceiptViewCompleted = callbacks.onTaskCompleted,
            feesState = uiState.feesState,
            isRefreshing = uiState.isRefreshing,
            onRefresh = callbacks.onRefresh,
            onRetry = callbacks.onRetry,
            isDemoSession = uiState.isDemoSession,
            requiresAppUpdate = uiState.requiresAppUpdate,
            dataErrorKind = uiState.dataErrorKind,
            isOffline = isOffline,
            orgId = uiState.selectedChild?.child?.orgId.orEmpty(),
            selectedChild = uiState.selectedChild,
            nowMsProvider = env.nowMsProvider,
            modifier = contentModifier,
        )

        MainTab.RESULTS -> ResultsScreen(
            results = uiState.results,
            isHindi = isHindi,
            onResultDetailClosed = callbacks.onTaskCompleted,
            selectedChild = uiState.selectedChild,
            resultsState = uiState.resultsState,
            isRefreshing = uiState.isRefreshing,
            onRefresh = callbacks.onRefresh,
            onRetry = callbacks.onRetry,
            isDemoSession = uiState.isDemoSession,
            requiresAppUpdate = uiState.requiresAppUpdate,
            dataErrorKind = uiState.dataErrorKind,
            isOffline = isOffline,
            modifier = contentModifier,
        )

        MainTab.NOTICES -> NoticesAndDiaryScreen(
            notices = uiState.notices,
            diaryEntries = uiState.diaryEntries,
            isHindi = isHindi,
            onOpenNoticeDetail = { callbacks.onOpenDetail(DetailPayload.Notice(it)) },
            onOpenDiaryDetail = { callbacks.onOpenDetail(DetailPayload.Diary(it)) },
            selectedChild = uiState.selectedChild,
            noticesState = uiState.noticesState,
            diaryState = uiState.diaryState,
            isRefreshing = uiState.isRefreshing,
            onRefresh = callbacks.onRefresh,
            onRetry = callbacks.onRetry,
            isDemoSession = uiState.isDemoSession,
            requiresAppUpdate = uiState.requiresAppUpdate,
            dataErrorKind = uiState.dataErrorKind,
            initialSegment = requestedNoticesSegment,
            readNoticeIds = env.readNoticeIds,
            onMarkAllRead = callbacks.onMarkAllNoticesRead,
            onOpenHomework = callbacks.onOpenHomework,
            isOffline = isOffline,
            modifier = contentModifier,
        )
                MainTab.HOME, MainTab.LEARNING -> Unit
            }
        }
    }
}
