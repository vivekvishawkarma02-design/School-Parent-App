package com.example.parent.ui.navigation

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.parent.R
import com.example.parent.ads.AdDiagnosticsSnapshot
import com.example.parent.ads.AdManager
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.ProtectedAdScreens
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.SchoolLookupDiagnosticSnapshot
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.diagnostics.RichFieldsInspector
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.model.RichFieldsPresence
import com.example.parent.model.ThemeMode
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.bus.BusShift
import com.example.parent.ui.screens.AddChildDialog
import com.example.parent.ui.screens.AppLockScreen
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.BusTrackingScreen
import com.example.parent.ui.screens.CurriculumScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.HomeworkScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.LibraryScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.LinkChildConfirmationDialog
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.OfflineBlockingDialog
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.screens.SchoolConfirmationDialog
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.screens.SplashScreen
import com.example.parent.ui.screens.TwoStepAddChildDialog
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.AddChildFlowViewModel
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.state.BusTrackingViewModel
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.LocalAdBannerHeightDp
import com.example.parent.ui.theme.LocalAdBottomReservedByHost
import com.example.parent.ui.theme.LocalBottomInsetsConsumed
import com.example.parent.ui.theme.LocalHorizontalInsetsConsumed
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.LocalTopInsetsConsumed
import com.example.parent.ui.theme.LogoLoadingFullScreen
import com.example.parent.ui.theme.TopStatusBarScrim
import com.example.parent.ui.theme.rememberNavigationAndCutoutBottomInsets
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets

private sealed interface SubScreen {
    data object None : SubScreen
    data object Homework : SubScreen
    data object Curriculum : SubScreen
    data object Library : SubScreen
    data object Timetable : SubScreen
    data object Calendar : SubScreen
    data object BusTracking : SubScreen
    data class Detail(val payload: DetailPayload) : SubScreen
    data object Profile : SubScreen
    data object LinkCheck : SubScreen
    data object OpenSourceLicenses : SubScreen
    data class InfoPlaceholder(val type: InfoPlaceholderType) : SubScreen
}

@Composable
fun SchoolParentApp(
    uiState: ParentUiState,
    viewModel: ParentAppViewModel,
    addChildViewModel: AddChildFlowViewModel = viewModel(),
    busViewModel: BusTrackingViewModel = viewModel(),
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val fragmentActivity = context as? FragmentActivity
    val isHindi = uiState.language == AppLanguage.HINDI
    val reduceMotion = LocalReduceMotion.current
    val isBlockingOverlayActive by viewModel.feedbackController.isBlockingOverlayActive.collectAsStateWithLifecycle()
    val addChildUiState by addChildViewModel.uiState.collectAsStateWithLifecycle()
    val busUiState by busViewModel.uiState.collectAsStateWithLifecycle()
    val schoolLookupDiagnostic by SchoolLookupDiagnosticsStore.snapshot.collectAsStateWithLifecycle()
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var detailReturnSubScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var requestedNoticesSegment by remember { mutableIntStateOf(0) }
    var pendingAddedChildId by remember { mutableStateOf<String?>(null) }

    val unreadStore = remember(context) { NoticeUnreadStore(context) }
    val unreadRevision by unreadStore.revision.collectAsStateWithLifecycle()
    val activeUid = uiState.currentUser?.uid
    val activeChildId = uiState.selectedChild?.child?.id.orEmpty()
    val readNoticeIds = remember(unreadRevision, activeUid, activeChildId) {
        if (activeChildId.isBlank()) emptySet() else unreadStore.readIds(activeUid, activeChildId)
    }
    val unreadNoticeCount = remember(readNoticeIds, uiState.notices, activeChildId) {
        if (activeChildId.isBlank()) 0 else uiState.notices.count { it.id.isNotBlank() && it.id !in readNoticeIds }
    }
    val homeworkLocalState = rememberHomeworkLocalState(activeUid, activeChildId, uiState.diaryEntries, unreadStore, unreadRevision, viewModel.feedbackController)
    val selectedChildRichFields = remember(uiState.selectedChild) {
        uiState.selectedChild?.let { RichFieldsInspector.fromChildSummary(it) }
    }
    val alreadyLinkedChildKeys = remember(uiState.children) {
        uiState.children.map { it.child.id }.toSet()
    }

    val adManager = remember(context.applicationContext) { AdManager.getInstance(context.applicationContext) }
    val parentAdsConfig by adManager.parentConfig.collectAsStateWithLifecycle()
    val adConsentSnapshot by adManager.consentSnapshot.collectAsStateWithLifecycle()
    val adDiagnostics by adManager.diagnostics.collectAsStateWithLifecycle()

    val showBannerOnCurrentDestination =
        uiState.currentScreen == AppScreen.MAIN &&
            !uiState.appLock.isLocked &&
            (subScreen is SubScreen.None || subScreen is SubScreen.BusTracking) &&
            !uiState.showAddChildDialog &&
            uiState.pendingLinkConfirmation == null &&
            !addChildUiState.showDialog &&
            addChildUiState.pendingSchoolConfirmation == null

    val signOutTitle = stringResource(R.string.feedback_sign_out_title)
    val signOutMessage = stringResource(R.string.feedback_sign_out_message)
    val signOutConfirm = stringResource(R.string.sign_out_button)
    val signOutCancel = stringResource(R.string.cancel_label)
    val removeChildTitle = stringResource(R.string.remove_child_confirm_title)
    val removeChildConfirmLabel = stringResource(R.string.remove_child_access_button)
    val linkCheckCopiedMsg = stringResource(R.string.link_check_copied_banner)

    LaunchedEffect(showBannerOnCurrentDestination) {
        viewModel.setBannerRouteVisible(showBannerOnCurrentDestination)
    }

    LaunchedEffect(
        uiState.selectedChild,
        uiState.isOnline,
        uiState.isDemoSession,
        uiState.isUsingFirestore,
        uiState.currentScreen,
        uiState.appLock.isLocked,
        uiState.currentTab,
        subScreen,
    ) {
        val unlocked = uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked
        busViewModel.updateEnvironment(
            selectedChild = uiState.selectedChild,
            isOnline = uiState.isOnline,
            isDemoSession = uiState.isDemoSession,
            isUsingFirestore = uiState.isUsingFirestore,
            isUnlocked = unlocked,
            isHomeVisible = unlocked && subScreen is SubScreen.None && uiState.currentTab == MainTab.HOME,
            isBusScreenVisible = unlocked && subScreen is SubScreen.BusTracking,
        )
    }

    val isTypingOrDialogForAds =
        uiState.isSigningIn ||
            uiState.isLinkingChild ||
            uiState.showAddChildDialog ||
            uiState.pendingLinkConfirmation != null ||
            addChildUiState.showDialog ||
            addChildUiState.pendingSchoolConfirmation != null ||
            uiState.accountDeletion.isBusy

    val currentAdScreenName = when {
        uiState.currentScreen == AppScreen.SPLASH -> ProtectedAdScreens.SPLASH
        uiState.currentScreen == AppScreen.SIGN_IN -> ProtectedAdScreens.SIGN_IN
        uiState.appLock.isLocked -> ProtectedAdScreens.APP_LOCK
        !uiState.isOnline && uiState.children.isEmpty() -> ProtectedAdScreens.OFFLINE_DIALOG
        uiState.showAddChildDialog || addChildUiState.showDialog -> ProtectedAdScreens.ADD_CHILD
        uiState.pendingLinkConfirmation != null -> ProtectedAdScreens.LINK_CHILD
        addChildUiState.pendingSchoolConfirmation != null -> ProtectedAdScreens.SCHOOL_CONFIRMATION
        subScreen is SubScreen.Profile -> ProtectedAdScreens.PROFILE
        subScreen is SubScreen.LinkCheck -> ProtectedAdScreens.LINK_CHECK
        subScreen is SubScreen.OpenSourceLicenses -> ProtectedAdScreens.OPEN_SOURCE_LICENSES
        subScreen is SubScreen.InfoPlaceholder -> ProtectedAdScreens.LEGAL_OR_DELETE
        subScreen is SubScreen.BusTracking -> ProtectedAdScreens.BUS_TRACKING
        subScreen is SubScreen.Homework -> "HOMEWORK"
        subScreen is SubScreen.Curriculum -> "CURRICULUM"
        subScreen is SubScreen.Library -> "LIBRARY"
        subScreen is SubScreen.Timetable -> "TIMETABLE"
        subScreen is SubScreen.Calendar -> "CALENDAR"
        subScreen is SubScreen.Detail -> "DETAIL"
        else -> uiState.currentTab.name
    }

    LaunchedEffect(
        currentAdScreenName,
        uiState.isOnline,
        uiState.isDemoSession,
        isTypingOrDialogForAds,
        activity,
    ) {
        adManager.updateUiContext(
            screenName = currentAdScreenName,
            isOnline = uiState.isOnline,
            isDemoMode = uiState.isDemoSession,
            isTypingOrDialog = isTypingOrDialogForAds,
            activity = activity,
        )
    }

    LaunchedEffect(addChildUiState.completedEvent) {
        val event = addChildUiState.completedEvent ?: return@LaunchedEffect
        pendingAddedChildId = event.childId
        addChildViewModel.consumeCompletedEvent()
        subScreen = SubScreen.None
        viewModel.selectTab(MainTab.HOME)
        if (!event.isDemo) {
            viewModel.retryLoad()
        }
        viewModel.feedbackController.showSuccess(event.message)
    }

    LaunchedEffect(uiState.children, pendingAddedChildId) {
        val targetId = pendingAddedChildId ?: return@LaunchedEffect
        val idx = uiState.children.indexOfFirst { it.child.id == targetId }
        if (idx >= 0) {
            viewModel.selectChild(idx)
            pendingAddedChildId = null
        }
    }

    LaunchedEffect(uiState.currentScreen, uiState.appLock.isLocked, uiState.currentTab, subScreen) {
        val screenLabel = when {
            uiState.currentScreen != AppScreen.MAIN -> uiState.currentScreen.name
            uiState.appLock.isLocked -> "APP_LOCK"
            subScreen is SubScreen.Homework -> "HOMEWORK"
            subScreen is SubScreen.Curriculum -> "CURRICULUM"
            subScreen is SubScreen.Library -> "LIBRARY"
            subScreen is SubScreen.Timetable -> "TIMETABLE"
            subScreen is SubScreen.Calendar -> "CALENDAR"
            subScreen is SubScreen.BusTracking -> "BUS_TRACKING"
            subScreen is SubScreen.Profile -> "PROFILE"
            subScreen is SubScreen.LinkCheck -> "LINK_CHECK"
            subScreen is SubScreen.OpenSourceLicenses -> "LICENSES"
            subScreen is SubScreen.Detail -> "DETAIL"
            subScreen is SubScreen.InfoPlaceholder -> "LEGAL_OR_DELETE"
            else -> uiState.currentTab.name
        }
        viewModel.updateCrashScreenName(screenLabel)
    }

    LaunchedEffect(uiState.currentScreen) {
        if (uiState.currentScreen != AppScreen.MAIN) {
            subScreen = SubScreen.None
            detailReturnSubScreen = SubScreen.None
            requestedNoticesSegment = 0
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = uiState.currentScreen,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                    fadeIn() togetherWith fadeOut()
                }
            },
            label = "app_screen_transition",
        ) { screen ->
            when (screen) {
                AppScreen.SPLASH -> CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides 0.dp,
                    LocalAdBannerHeightDp provides 0.dp,
                    LocalAdBottomReservedByHost provides false,
                ) {
                    SplashScreen()
                }

                AppScreen.SIGN_IN -> CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides 0.dp,
                    LocalAdBannerHeightDp provides 0.dp,
                    LocalAdBottomReservedByHost provides false,
                ) {
                    SignInScreen(
                        isSigningIn = uiState.isSigningIn,
                        isFirebaseConfigured = uiState.isFirebaseConfigured,
                        signInMessage = uiState.signInMessage,
                        onGoogleSignInClick = { viewModel.signInWithGoogle(context) },
                        onEnterDemoClick = { viewModel.enterDemoMode() },
                    )
                }

                AppScreen.MAIN -> {
                    if (uiState.appLock.isLocked) {
                        CompositionLocalProvider(
                            LocalFloatingBottomBarClearance provides 0.dp,
                            LocalAdBannerHeightDp provides 0.dp,
                            LocalAdBottomReservedByHost provides false,
                        ) {
                            AppLockScreen(
                                lockState = uiState.appLock,
                                onUnlockClick = {
                                    viewModel.unlockApp(
                                        activity = fragmentActivity,
                                        allowDeviceCredentialOnly = false,
                                    )
                                },
                                onDeviceCredentialClick = {
                                    viewModel.unlockApp(
                                        activity = fragmentActivity,
                                        allowDeviceCredentialOnly = true,
                                    )
                                },
                                onSignOutClick = {
                                    viewModel.feedbackController.showConfirm(
                                        title = signOutTitle,
                                        message = signOutMessage,
                                        confirmLabel = signOutConfirm,
                                        cancelLabel = signOutCancel,
                                        isDestructive = true,
                                        onConfirm = {
                                            subScreen = SubScreen.None
                                            addChildViewModel.onSignedOut()
                                            viewModel.signOut()
                                        },
                                    )
                                },
                                onAutoPrompt = {
                                    viewModel.autoPromptAppLockIfNeeded(fragmentActivity)
                                },
                            )
                        }
                    } else {
                        val resolvedBannerUnit = adManager.resolveBannerAdUnitId(
                            isDemoMode = uiState.isDemoSession,
                        )
                        val effectiveBannerEnabled = uiState.bannerAdsEnabled &&
                            parentAdsConfig.adsEnabled &&
                            !adDiagnostics.adsDisabledReason.orEmpty().isNotBlank() &&
                            (!adConsentSnapshot.hasCompletedInitialCheck || adConsentSnapshot.canRequestAds)
                        MainPortalShell(
                            uiState = uiState,
                            isHindi = isHindi,
                            subScreen = subScreen,
                            requestedNoticesSegment = requestedNoticesSegment,
                            showBanner = showBannerOnCurrentDestination && effectiveBannerEnabled,
                            bannerAdUnitId = resolvedBannerUnit,
                            bannerRefreshSec = parentAdsConfig.bannerRefreshSec,
                            bannerNonPersonalizedOnly = adConsentSnapshot.useNonPersonalizedAdsOnly,
                            onBannerError = adManager::recordBannerError,
                            adDiagnostics = adDiagnostics,
                            isPrivacyOptionsRequiredOverride = adConsentSnapshot.isPrivacyOptionsRequired,
                            isBottomBarInteractionBlocked = isBlockingOverlayActive,
                            readNoticeIds = readNoticeIds,
                            unreadNoticeCount = unreadNoticeCount,
                            homeworkLocalState = homeworkLocalState,
                            selectedChildRichFields = selectedChildRichFields,
                            schoolLookupDiagnostic = schoolLookupDiagnostic,
                            twoStepAddChildState = addChildUiState,
                            onTwoStepSchoolCodeChange = addChildViewModel::onSchoolCodeInputChange,
                            onTwoStepFindSchool = {
                                addChildViewModel.findSchool(
                                    language = uiState.language,
                                    isOnline = uiState.isOnline,
                                    isDemoSession = uiState.isDemoSession,
                                )
                            },
                            onTwoStepChangeSchool = addChildViewModel::changeSchool,
                            onTwoStepChildCodeChange = addChildViewModel::onChildCodeInputChange,
                            onTwoStepSubmitChildCode = {
                                addChildViewModel.submitChildCode(
                                    guardianUid = uiState.currentUser?.uid,
                                    isOnline = uiState.isOnline,
                                    isDemoSession = uiState.isDemoSession,
                                    alreadyLinkedChildKeys = alreadyLinkedChildKeys,
                                    language = uiState.language,
                                )
                            },
                            onTwoStepAdvancedTokenChange = addChildViewModel::onAdvancedTokenInputChange,
                            onTwoStepSubmitAdvancedToken = {
                                addChildViewModel.submitAdvancedFullToken(
                                    guardianUid = uiState.currentUser?.uid,
                                    isOnline = uiState.isOnline,
                                    isDemoSession = uiState.isDemoSession,
                                    alreadyLinkedChildKeys = alreadyLinkedChildKeys,
                                    language = uiState.language,
                                )
                            },
                            onTwoStepOpenAdvancedToken = addChildViewModel::openAdvancedFullToken,
                            onTwoStepBackToSteps = addChildViewModel::returnToTwoStepFlow,
                            nowMsProvider = viewModel::currentTimeMs,
                            onSelectTab = { tab ->
                                requestedNoticesSegment = 0
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.None
                                viewModel.selectTab(tab)
                            },
                            onOpenHomework = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.Homework
                            },
                            onCloseHomework = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.None
                                adManager.maybeShowInterstitialOnTransition(activity)
                            },
                            onOpenCurriculum = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.Curriculum
                            },
                            onOpenLibrary = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.Library
                            },
                            onOpenTimetable = { detailReturnSubScreen = SubScreen.None; subScreen = SubScreen.Timetable },
                            onOpenCalendar = { detailReturnSubScreen = SubScreen.None; subScreen = SubScreen.Calendar },
                            onCalendarFeedback = viewModel.feedbackController::showInfo,
                            onCloseSubScreen = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.None
                                adManager.maybeShowInterstitialOnTransition(activity)
                            },
                            onMarkAllNoticesRead = {
                                if (activeChildId.isNotBlank()) {
                                    unreadStore.markAllRead(
                                        uid = activeUid,
                                        childId = activeChildId,
                                        noticeIds = uiState.notices.map { it.id },
                                    )
                                }
                            },
                            onOpenProfile = { subScreen = SubScreen.Profile },
                            onOpenLinkCheck = { subScreen = SubScreen.LinkCheck },
                            onCloseLinkCheck = { subScreen = SubScreen.Profile },
                            onRunLinkDiagnostics = { optionalCode ->
                                val runner = viewModel.createLinkCheckRunner()
                                runner.runDiagnostics(
                                    uid = uiState.currentUser?.uid,
                                    isDemoUser = uiState.currentUser?.isDemoMode ?: true,
                                    isOnline = uiState.isOnline,
                                    effectiveUsingFirestore = uiState.isUsingFirestore,
                                    selectedChildDocumentPath = uiState.selectedChild?.child?.documentPath,
                                    optionalRawLinkCode = optionalCode,
                                )
                            },
                            onLinkCheckCopied = {
                                viewModel.feedbackController.showInfo(linkCheckCopiedMsg)
                            },
                            onOpenDetail = { payload ->
                                detailReturnSubScreen = if (subScreen is SubScreen.Homework) {
                                    SubScreen.Homework
                                } else {
                                    SubScreen.None
                                }
                                if (payload is DetailPayload.Notice && activeChildId.isNotBlank()) {
                                    unreadStore.markRead(activeUid, activeChildId, payload.item.id)
                                } else if (payload is DetailPayload.Diary && activeChildId.isNotBlank()) {
                                    unreadStore.markDiaryRead(activeUid, activeChildId, payload.item.id)
                                }
                                subScreen = SubScreen.Detail(payload)
                            },
                            onCloseDetail = {
                                subScreen = detailReturnSubScreen
                                detailReturnSubScreen = SubScreen.None
                                adManager.maybeShowInterstitialOnTransition(activity)
                            },
                            onCloseProfile = { subScreen = SubScreen.None },
                            onOpenLicenses = { subScreen = SubScreen.OpenSourceLicenses },
                            onCloseLicenses = { subScreen = SubScreen.Profile },
                            onShowExternalLinkError = {
                                viewModel.feedbackController.showInfo(
                                    context.getString(R.string.legal_open_link_failed),
                                )
                            },
                            onOpenPlaceholder = { type -> subScreen = SubScreen.InfoPlaceholder(type) },
                            onClosePlaceholder = { subScreen = SubScreen.Profile },
                            onDeleteAccountConfirm = { viewModel.deleteAccount(activity ?: context) },
                            onFinishDeletion = {
                                subScreen = SubScreen.None
                                addChildViewModel.onSignedOut()
                                viewModel.completeAccountDeletion()
                            },
                            onResetDeletion = viewModel::resetAccountDeletion,
                            onSelectChild = viewModel::selectChild,
                            onShiftMonth = viewModel::shiftAttendanceMonth,
                            onRefresh = {
                                viewModel.refreshData()
                                if (subScreen is SubScreen.None && uiState.currentTab == MainTab.HOME) {
                                    busViewModel.refreshBoardingStatus()
                                }
                            },
                            onRetry = viewModel::retryLoad,
                            onTaskCompleted = { adManager.maybeShowInterstitialOnTransition(activity) },
                            busUiState = busUiState,
                            onOpenBusTracking = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.BusTracking
                            },
                            onCloseBusTracking = {
                                detailReturnSubScreen = SubScreen.None
                                subScreen = SubScreen.None
                            },
                            onBusSelectShift = busViewModel::selectShift,
                            onBusTapToContinue = busViewModel::retryRouteAndResume,
                            onLanguageChange = viewModel::setLanguage,
                            onThemeChange = viewModel::setThemeMode,
                            onDemoDataModeChange = viewModel::setDemoDataMode,
                            onOpenAdPrivacyOptions = {
                                if (uiState.isPrivacyOptionsRequired) {
                                    viewModel.showAdPrivacyOptions(activity)
                                } else {
                                    adManager.showPrivacyOptions(activity)
                                }
                            },
                            onDebugConsentGeographyChange = { mode ->
                                viewModel.setDebugConsentGeography(mode, activity)
                            },
                            onAppLockToggle = { enabled ->
                                viewModel.requestToggleAppLock(fragmentActivity, enabled)
                            },
                            onAppLockGraceDelayChange = viewModel::setAppLockGraceDelay,
                            onCrashReportsToggle = viewModel::setCrashReportsEnabled,
                            onDebugTestCrash = viewModel::triggerDebugTestCrash,
                            onLinkCodeInputChange = viewModel::onLinkCodeInputChange,
                            onSubmitLinkCode = viewModel::submitLinkChildCode,
                            onOpenAddChildDialog = addChildViewModel::openAddChildDialog,
                            onRemoveChildAccess = { summary ->
                                viewModel.feedbackController.showConfirm(
                                    title = removeChildTitle,
                                    message = context.getString(
                                        R.string.remove_child_confirm_message,
                                        summary.child.displayName(isHindi),
                                    ),
                                    confirmLabel = removeChildConfirmLabel,
                                    cancelLabel = signOutCancel,
                                    isDestructive = true,
                                    onConfirm = { viewModel.removeChildAccess(summary) },
                                )
                            },
                            onDebugDataSourceOverrideChange = viewModel::setDebugDataSourceOverride,
                            onSignOut = {
                                viewModel.feedbackController.showConfirm(
                                    title = signOutTitle,
                                    message = signOutMessage,
                                    confirmLabel = signOutConfirm,
                                    cancelLabel = signOutCancel,
                                    isDestructive = true,
                                    onConfirm = {
                                        subScreen = SubScreen.None
                                        addChildViewModel.onSignedOut()
                                        viewModel.signOut()
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }

        // Shared translucent scrim beneath system status bar / cutout across all destinations
        TopStatusBarScrim(modifier = Modifier.align(Alignment.TopCenter))

        // Fullscreen branded loading cover for initial post-sign-in load when data is still pending
        val showFirstLoadFullScreen =
            uiState.currentScreen == AppScreen.MAIN &&
                !uiState.appLock.isLocked &&
                uiState.isFirstLoadPending &&
                uiState.childrenState is ScreenDataState.Loading &&
                uiState.demoDataMode == DemoDataMode.NORMAL
        LogoLoadingFullScreen(
            visible = showFirstLoadFullScreen,
            message = stringResource(R.string.loading_first_load),
            lockBackWhenNonCancellable = false,
            testTag = "first_load_fullscreen_loading",
        )

        if (uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked && uiState.showAddChildDialog) {
            AddChildDialog(
                codeInput = uiState.linkCodeInput,
                onCodeInputChange = viewModel::onLinkCodeInputChange,
                onSubmitCode = viewModel::submitLinkChildCode,
                onDismiss = viewModel::dismissAddChildDialog,
                isSubmitting = uiState.isLinkingChild,
                errorMessage = uiState.linkCodeError,
                cooldownRemainingMinutes = uiState.linkCooldownRemainingMinutes,
            )
        }

        val pendingConfirmation = uiState.pendingLinkConfirmation
        if (uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked && pendingConfirmation != null) {
            LinkChildConfirmationDialog(
                prepared = pendingConfirmation,
                isSubmitting = uiState.isLinkingChild,
                onConfirm = viewModel::confirmPendingLink,
                onDismiss = viewModel::dismissPendingLinkConfirmation,
            )
        }

        if (uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked && addChildUiState.showDialog) {
            TwoStepAddChildDialog(
                state = addChildUiState,
                isDemoSession = uiState.isDemoSession,
                onSchoolCodeChange = addChildViewModel::onSchoolCodeInputChange,
                onFindSchool = {
                    addChildViewModel.findSchool(
                        language = uiState.language,
                        isOnline = uiState.isOnline,
                        isDemoSession = uiState.isDemoSession,
                    )
                },
                onChangeSchool = addChildViewModel::changeSchool,
                onChildCodeChange = addChildViewModel::onChildCodeInputChange,
                onSubmitChildCode = {
                    addChildViewModel.submitChildCode(
                        guardianUid = uiState.currentUser?.uid,
                        isOnline = uiState.isOnline,
                        isDemoSession = uiState.isDemoSession,
                        alreadyLinkedChildKeys = alreadyLinkedChildKeys,
                        language = uiState.language,
                    )
                },
                onAdvancedTokenChange = addChildViewModel::onAdvancedTokenInputChange,
                onSubmitAdvancedToken = {
                    addChildViewModel.submitAdvancedFullToken(
                        guardianUid = uiState.currentUser?.uid,
                        isOnline = uiState.isOnline,
                        isDemoSession = uiState.isDemoSession,
                        alreadyLinkedChildKeys = alreadyLinkedChildKeys,
                        language = uiState.language,
                    )
                },
                onOpenAdvancedToken = addChildViewModel::openAdvancedFullToken,
                onBackToTwoStep = addChildViewModel::returnToTwoStepFlow,
                onDismiss = addChildViewModel::dismissAddChildDialog,
            )
        }

        val pendingSchool = addChildUiState.pendingSchoolConfirmation
        if (uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked && pendingSchool != null) {
            SchoolConfirmationDialog(
                school = pendingSchool,
                onConfirm = addChildViewModel::confirmPendingSchool,
                onSearchAgain = addChildViewModel::rejectPendingSchool,
            )
        }

        // Top banner, centered confirm dialog, centered loading card
        AppFeedbackHost(controller = viewModel.feedbackController)

        // Allow browsing cached records offline once unlocked in MAIN when children are cached;
        // block everywhere else when offline.
        val canBrowseCachedOffline =
            uiState.currentScreen == AppScreen.MAIN &&
                !uiState.appLock.isLocked &&
                uiState.children.isNotEmpty()
        if (!uiState.isOnline && !canBrowseCachedOffline) {
            OfflineBlockingDialog(
                onRetry = { viewModel.refreshConnectivity() },
            )
        }
    }
}

@Composable
private fun MainPortalShell(
    uiState: ParentUiState,
    isHindi: Boolean,
    subScreen: SubScreen,
    requestedNoticesSegment: Int,
    showBanner: Boolean,
    bannerAdUnitId: String,
    bannerRefreshSec: Long,
    bannerNonPersonalizedOnly: Boolean,
    onBannerError: (Int) -> Unit,
    adDiagnostics: AdDiagnosticsSnapshot,
    isPrivacyOptionsRequiredOverride: Boolean,
    isBottomBarInteractionBlocked: Boolean,
    readNoticeIds: Set<String>,
    unreadNoticeCount: Int,
    homeworkLocalState: HomeworkLocalState,
    selectedChildRichFields: RichFieldsPresence?,
    schoolLookupDiagnostic: SchoolLookupDiagnosticSnapshot,
    twoStepAddChildState: AddChildFlowUiState,
    onTwoStepSchoolCodeChange: (String) -> Unit,
    onTwoStepFindSchool: () -> Unit,
    onTwoStepChangeSchool: () -> Unit,
    onTwoStepChildCodeChange: (String) -> Unit,
    onTwoStepSubmitChildCode: () -> Unit,
    onTwoStepAdvancedTokenChange: (String) -> Unit,
    onTwoStepSubmitAdvancedToken: () -> Unit,
    onTwoStepOpenAdvancedToken: () -> Unit,
    onTwoStepBackToSteps: () -> Unit,
    onSelectTab: (MainTab) -> Unit,
    onOpenHomework: () -> Unit,
    onCloseHomework: () -> Unit,
    onOpenCurriculum: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenTimetable: () -> Unit,
    onOpenCalendar: () -> Unit,
    onCalendarFeedback: (String) -> Unit,
    onCloseSubScreen: () -> Unit,
    onMarkAllNoticesRead: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenLinkCheck: () -> Unit,
    onCloseLinkCheck: () -> Unit,
    onRunLinkDiagnostics: suspend (String) -> com.example.parent.diagnostics.LinkCheckReport,
    onLinkCheckCopied: () -> Unit,
    onOpenDetail: (DetailPayload) -> Unit,
    onCloseDetail: () -> Unit,
    onCloseProfile: () -> Unit,
    onOpenLicenses: () -> Unit,
    onCloseLicenses: () -> Unit,
    onShowExternalLinkError: () -> Unit,
    onOpenPlaceholder: (InfoPlaceholderType) -> Unit,
    onClosePlaceholder: () -> Unit,
    onDeleteAccountConfirm: () -> Unit,
    onFinishDeletion: () -> Unit,
    onResetDeletion: () -> Unit,
    onSelectChild: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onTaskCompleted: () -> Unit,
    busUiState: BusTrackingUiState,
    onOpenBusTracking: () -> Unit,
    onCloseBusTracking: () -> Unit,
    onBusSelectShift: (BusShift) -> Unit,
    onBusTapToContinue: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDemoDataModeChange: (DemoDataMode) -> Unit,
    onOpenAdPrivacyOptions: () -> Unit,
    onDebugConsentGeographyChange: (DebugConsentGeography) -> Unit,
    onAppLockToggle: (Boolean) -> Unit,
    onAppLockGraceDelayChange: (AppLockGraceDelay) -> Unit,
    onCrashReportsToggle: (Boolean) -> Unit,
    onDebugTestCrash: () -> Unit,
    onLinkCodeInputChange: (String) -> Unit,
    onSubmitLinkCode: () -> Unit,
    onOpenAddChildDialog: () -> Unit,
    onRemoveChildAccess: (ChildSummary) -> Unit,
    onDebugDataSourceOverrideChange: (DebugDataSourceOverride) -> Unit,
    onSignOut: () -> Unit,
    nowMsProvider: () -> Long,
) {
    val layoutDirection = LocalLayoutDirection.current
    val isImeVisible = rememberIsImeVisible()

    val navItems = remember {
        listOf(
            NavItemSpec(MainTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            NavItemSpec(MainTab.ATTENDANCE, R.string.nav_attendance, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_attendance"),
            NavItemSpec(MainTab.FEES, R.string.nav_fees, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_fees"),
            NavItemSpec(MainTab.RESULTS, R.string.nav_results, Icons.Rounded.School, Icons.Outlined.School, "nav_results"),
            NavItemSpec(MainTab.NOTICES, R.string.nav_notices, Icons.Rounded.Campaign, Icons.Outlined.Campaign, "nav_notices"),
        )
    }

    LiquidGlassBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp
            val showRail = useNavigationRail && subScreen is SubScreen.None
            val showFloatingBottomBar = !useNavigationRail && subScreen is SubScreen.None && !isImeVisible
            val bottomBarClearance = if (showFloatingBottomBar) FLOATING_BOTTOM_BAR_CLEARANCE else 0.dp
            val isAdBannerVisible = uiState.bannerAdsEnabled &&
                uiState.canRequestAds &&
                showBanner &&
                uiState.isOnline &&
                !isImeVisible &&
                bannerAdUnitId.isNotBlank()
            var loadedAdSlotHeight by remember { mutableStateOf(0.dp) }
            LaunchedEffect(isAdBannerVisible) {
                if (!isAdBannerVisible) {
                    loadedAdSlotHeight = 0.dp
                }
            }
            val effectiveAdHeight = if (isAdBannerVisible) loadedAdSlotHeight else 0.dp
            val paneSafeInsets = rememberSafeDrawingWindowInsets(excludeStart = showRail)
            val railWindowInsets = rememberSafeDrawingWindowInsets().only(
                WindowInsetsSides.Vertical + WindowInsetsSides.Start,
            )

            CompositionLocalProvider(
                LocalFloatingBottomBarClearance provides bottomBarClearance,
                LocalAdBannerHeightDp provides effectiveAdHeight,
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (showRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            windowInsets = railWindowInsets,
                            modifier = Modifier
                                .fillMaxHeight()
                                .testTag("main_navigation_rail"),
                        ) {
                            navItems.forEach { item ->
                                val selected = uiState.currentTab == item.tab
                                val label = stringResource(item.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        if (!isBottomBarInteractionBlocked) {
                                            onSelectTab(item.tab)
                                        }
                                    },
                                    enabled = !isBottomBarInteractionBlocked,
                                    alwaysShowLabel = true,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag(item.testTag),
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Scaffold(
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onBackground,
                            contentWindowInsets = paneSafeInsets,
                            topBar = {
                                if (subScreen is SubScreen.None) {
                                    MainTopBar(
                                        activeChildName = uiState.selectedChild?.child?.displayName(isHindi),
                                        onOpenProfile = onOpenProfile,
                                        excludeStartInset = showRail,
                                    )
                                }
                            },
                        ) { innerPadding ->
                            val bannerReservedBottom = effectiveAdHeight
                            val bottomAndImeInsets = rememberNavigationAndCutoutBottomInsets(
                                excludeStart = showRail,
                            )
                                .union(WindowInsets.ime)
                                .only(WindowInsetsSides.Bottom)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        top = innerPadding.calculateTopPadding(),
                                        start = innerPadding.calculateStartPadding(layoutDirection),
                                        end = innerPadding.calculateEndPadding(layoutDirection),
                                        bottom = bannerReservedBottom,
                                    )
                                    .windowInsetsPadding(bottomAndImeInsets),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                CompositionLocalProvider(
                                    LocalTopInsetsConsumed provides true,
                                    LocalHorizontalInsetsConsumed provides true,
                                    LocalBottomInsetsConsumed provides true,
                                    LocalAdBottomReservedByHost provides true,
                                ) {
                                    val contentModifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxSize()

                                when (subScreen) {
                                    SubScreen.Homework -> HomeworkScreen(
                                        diaryEntries = uiState.diaryEntries,
                                        isHindi = isHindi,
                                        onBack = onCloseHomework,
                                        onOpenDiaryDetail = { onOpenDetail(DetailPayload.Diary(it)) },
                                        diaryState = uiState.diaryState,
                                        isRefreshing = uiState.isRefreshing,
                                        onRefresh = onRefresh,
                                        onRetry = onRetry,
                                        isDemoSession = uiState.isDemoSession,
                                        requiresAppUpdate = uiState.requiresAppUpdate,
                                        dataErrorKind = uiState.dataErrorKind,
                                        nowMsProvider = nowMsProvider,
                                        doneEntryIds = homeworkLocalState.doneEntryIds,
                                        unreadDiaryIds = homeworkLocalState.unreadDiaryIds,
                                        onToggleDone = homeworkLocalState.onToggleDone,
                                        modifier = contentModifier,
                                    )

                                    SubScreen.Curriculum -> {
                                        val selectedChild = uiState.selectedChild
                                        val curriculumList = selectedChild?.curriculum.orEmpty()
                                        CurriculumScreen(
                                            curriculum = curriculumList,
                                            isHindi = isHindi,
                                            onBack = onCloseSubScreen,
                                            curriculumState = mapChildFieldState(uiState.childrenState, curriculumList, curriculumList.isNotEmpty()),
                                            childStatus = selectedChild?.child?.status ?: com.example.parent.model.ChildEnrollmentStatus.ACTIVE,
                                            readOnlyUntilMs = selectedChild?.child?.readOnlyUntilMs,
                                            leftDateLabel = selectedChild?.child?.leftDateLabel.orEmpty(),
                                            isRefreshing = uiState.isRefreshing,
                                            onRefresh = onRefresh,
                                            onRetry = onRetry,
                                            isDemoSession = uiState.isDemoSession,
                                            requiresAppUpdate = uiState.requiresAppUpdate,
                                            dataErrorKind = uiState.dataErrorKind,
                                            modifier = contentModifier,
                                        )
                                    }

                                    SubScreen.Library -> {
                                        val selectedChild = uiState.selectedChild
                                        val libraryData = selectedChild?.library
                                        LibraryScreen(
                                            library = libraryData,
                                            isHindi = isHindi,
                                            onBack = onCloseSubScreen,
                                            libraryState = mapChildFieldState(uiState.childrenState, libraryData, libraryData?.hasDisplayableSummary == true),
                                            childStatus = selectedChild?.child?.status ?: com.example.parent.model.ChildEnrollmentStatus.ACTIVE,
                                            readOnlyUntilMs = selectedChild?.child?.readOnlyUntilMs,
                                            leftDateLabel = selectedChild?.child?.leftDateLabel.orEmpty(),
                                            isRefreshing = uiState.isRefreshing,
                                            onRefresh = onRefresh,
                                            onRetry = onRetry,
                                            isDemoSession = uiState.isDemoSession,
                                            requiresAppUpdate = uiState.requiresAppUpdate,
                                            dataErrorKind = uiState.dataErrorKind,
                                            nowMsProvider = nowMsProvider,
                                            modifier = contentModifier,
                                        )
                                    }

                                    SubScreen.BusTracking -> BusTrackingScreen(
                                        uiState = busUiState,
                                        isHindi = isHindi,
                                        onBack = onCloseBusTracking,
                                        onSelectShift = onBusSelectShift,
                                        onTapToContinue = onBusTapToContinue,
                                        modifier = contentModifier,
                                    )

                                    SubScreen.Timetable -> TimetableSubScreenContent(
                                        uiState = uiState, isHindi = isHindi, onBack = onCloseSubScreen,
                                        onRefresh = onRefresh, onRetry = onRetry, nowMsProvider = nowMsProvider, modifier = contentModifier,
                                    )

                                    SubScreen.Calendar -> CalendarSubScreenContent(
                                        uiState = uiState, isHindi = isHindi, onBack = onCloseSubScreen,
                                        onRefresh = onRefresh, onRetry = onRetry, nowMsProvider = nowMsProvider,
                                        onFeedbackMessage = onCalendarFeedback, modifier = contentModifier,
                                    )

                                    is SubScreen.Detail -> NoticeDiaryDetailScreen(
                                        payload = subScreen.payload,
                                        isHindi = isHindi,
                                        onBack = onCloseDetail,
                                        isDemoSession = uiState.isDemoSession,
                                        modifier = contentModifier,
                                    )

                                    SubScreen.Profile -> ProfileSettingsScreen(
                                        user = uiState.currentUser,
                                        children = uiState.children,
                                        language = uiState.language,
                                        themeMode = uiState.themeMode,
                                        isHindi = isHindi,
                                        onBack = onCloseProfile,
                                        onLanguageChange = onLanguageChange,
                                        onThemeChange = onThemeChange,
                                        onSignOut = onSignOut,
                                        onOpenDeleteRequest = {
                                            onOpenPlaceholder(InfoPlaceholderType.DELETE_ACCOUNT)
                                        },
                                        onOpenPrivacyPolicy = {
                                            onOpenPlaceholder(InfoPlaceholderType.PRIVACY_POLICY)
                                        },
                                        onOpenTerms = {
                                            onOpenPlaceholder(InfoPlaceholderType.TERMS_OF_SERVICE)
                                        },
                                        isDebugBuild = uiState.isDebugBuild,
                                        demoDataMode = uiState.demoDataMode,
                                        onDemoDataModeChange = onDemoDataModeChange,
                                        isPrivacyOptionsRequired = uiState.isPrivacyOptionsRequired || isPrivacyOptionsRequiredOverride,
                                        onOpenAdPrivacyOptions = onOpenAdPrivacyOptions,
                                        debugConsentGeography = uiState.debugConsentGeography,
                                        onDebugConsentGeographyChange = onDebugConsentGeographyChange,
                                        appLockEnabled = uiState.appLock.isEnabled,
                                        appLockGraceDelay = uiState.appLock.graceDelay,
                                        appLockEnrollmentHelpVisible = uiState.appLockEnrollmentHelpVisible,
                                        onAppLockToggle = onAppLockToggle,
                                        onAppLockGraceDelayChange = onAppLockGraceDelayChange,
                                        crashReportsEnabled = uiState.crashReportsEnabled,
                                        onCrashReportsToggle = onCrashReportsToggle,
                                        onDebugTestCrash = onDebugTestCrash,
                                        isDemoSession = uiState.isDemoSession,
                                        isUsingFirestore = uiState.isUsingFirestore,
                                        onOpenAddChildDialog = onOpenAddChildDialog,
                                        onRemoveChildAccess = onRemoveChildAccess,
                                        selfUnlinkSupported = uiState.selfUnlinkSupported,
                                        debugDataSourceOverride = uiState.debugDataSourceOverride,
                                        onDebugDataSourceOverrideChange = onDebugDataSourceOverrideChange,
                                        onOpenLinkCheck = onOpenLinkCheck,
                                        legalSupportConfig = uiState.legalSupportConfig,
                                        onOpenLicenses = onOpenLicenses,
                                        onShowExternalLinkError = onShowExternalLinkError,
                                        modifier = contentModifier,
                                    )

                                    SubScreen.LinkCheck -> LinkCheckScreen(
                                        uid = uiState.currentUser?.uid,
                                        isDemoUser = uiState.currentUser?.isDemoMode ?: true,
                                        isOnline = uiState.isOnline,
                                        isUsingFirestore = uiState.isUsingFirestore,
                                        selectedChildDocumentPath = uiState.selectedChild?.child?.documentPath,
                                        onRunDiagnostics = onRunLinkDiagnostics,
                                        onBack = onCloseLinkCheck,
                                        onCopyFeedback = onLinkCheckCopied,
                                        isDemoSession = uiState.isDemoSession,
                                        selectedChildRichFields = selectedChildRichFields,
                                        schoolLookupDiagnostic = schoolLookupDiagnostic,
                                        adDiagnostics = adDiagnostics,
                                        modifier = contentModifier,
                                    )

                                    SubScreen.OpenSourceLicenses -> com.example.parent.ui.screens.OpenSourceLicensesScreen(
                                        onBack = onCloseLicenses,
                                        isDemoSession = uiState.isDemoSession,
                                        modifier = contentModifier,
                                    )

                                    is SubScreen.InfoPlaceholder -> InfoPlaceholderScreen(
                                        type = subScreen.type,
                                        onBack = onClosePlaceholder,
                                        isDemoSession = uiState.isDemoSession,
                                        legalSupportConfig = uiState.legalSupportConfig,
                                        deletionState = uiState.accountDeletion,
                                        onDeleteAccountConfirm = onDeleteAccountConfirm,
                                        onFinishDeletion = onFinishDeletion,
                                        onResetDeletion = onResetDeletion,
                                        modifier = contentModifier,
                                    )

                                    SubScreen.None -> {
                                        when (uiState.currentTab) {
                                            MainTab.HOME -> HomeScreen(
                                                children = uiState.children,
                                                selectedChildIndex = uiState.selectedChildIndex,
                                                isHindi = isHindi,
                                                onSelectChild = onSelectChild,
                                                onOpenAttendance = { onSelectTab(MainTab.ATTENDANCE) },
                                                onOpenFees = { onSelectTab(MainTab.FEES) },
                                                onOpenNotices = { onSelectTab(MainTab.NOTICES) },
                                                onOpenResults = { onSelectTab(MainTab.RESULTS) },
                                                onOpenDiary = onOpenHomework,
                                                onOpenCurriculum = onOpenCurriculum,
                                                onOpenLibrary = onOpenLibrary,
                                                onOpenTimetable = onOpenTimetable,
                                                onOpenCalendar = onOpenCalendar,
                                                unreadNoticesCount = unreadNoticeCount,
                                                childrenState = uiState.childrenState,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = onRefresh,
                                                onRetry = onRetry,
                                                isDemoSession = uiState.isDemoSession,
                                                isUsingFirestore = uiState.isUsingFirestore,
                                                requiresAppUpdate = uiState.requiresAppUpdate,
                                                dataErrorKind = uiState.dataErrorKind,
                                                isOnline = uiState.isOnline,
                                                isFromCache = uiState.isFromCache,
                                                nowMsProvider = nowMsProvider,
                                                linkCodeInput = uiState.linkCodeInput,
                                                onLinkCodeInputChange = onLinkCodeInputChange,
                                                onSubmitLinkCode = onSubmitLinkCode,
                                                isLinkingChild = uiState.isLinkingChild,
                                                linkCodeError = uiState.linkCodeError,
                                                linkCooldownRemainingMinutes = uiState.linkCooldownRemainingMinutes,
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
                                                busRowUiState = busUiState.toHomeRowState(),
                                                onOpenBusTracking = onOpenBusTracking,
                                                modifier = contentModifier,
                                            )

                                            MainTab.ATTENDANCE -> {
                                                val months = uiState.availableAttendanceMonths
                                                val monthIdx = months.indexOf(
                                                    uiState.selectedAttendanceMonth,
                                                )
                                                AttendanceScreen(
                                                    summary = uiState.attendanceByMonth,
                                                    canGoPrev = monthIdx > 0,
                                                    canGoNext = monthIdx in 0 until months.lastIndex,
                                                    isHindi = isHindi,
                                                    onPrevMonth = { onShiftMonth(-1) },
                                                    onNextMonth = { onShiftMonth(1) },
                                                    attendanceState = uiState.attendanceState,
                                                    isRefreshing = uiState.isRefreshing,
                                                    onRefresh = onRefresh,
                                                    onRetry = onRetry,
                                                    isDemoSession = uiState.isDemoSession,
                                                    requiresAppUpdate = uiState.requiresAppUpdate,
                                                    dataErrorKind = uiState.dataErrorKind,
                                                    modifier = contentModifier,
                                                )
                                            }

                                            MainTab.FEES -> FeesScreen(
                                                feesSummary = uiState.fees,
                                                isHindi = isHindi,
                                                onReceiptViewCompleted = onTaskCompleted,
                                                feesState = uiState.feesState,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = onRefresh,
                                                onRetry = onRetry,
                                                isDemoSession = uiState.isDemoSession,
                                                requiresAppUpdate = uiState.requiresAppUpdate,
                                                dataErrorKind = uiState.dataErrorKind,
                                                modifier = contentModifier,
                                            )

                                            MainTab.RESULTS -> ResultsScreen(
                                                results = uiState.results,
                                                isHindi = isHindi,
                                                onResultDetailClosed = onTaskCompleted,
                                                resultsState = uiState.resultsState,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = onRefresh,
                                                onRetry = onRetry,
                                                isDemoSession = uiState.isDemoSession,
                                                requiresAppUpdate = uiState.requiresAppUpdate,
                                                dataErrorKind = uiState.dataErrorKind,
                                                modifier = contentModifier,
                                            )

                                            MainTab.NOTICES -> NoticesAndDiaryScreen(
                                                notices = uiState.notices,
                                                diaryEntries = uiState.diaryEntries,
                                                isHindi = isHindi,
                                                onOpenNoticeDetail = { notice ->
                                                    onOpenDetail(DetailPayload.Notice(notice))
                                                },
                                                onOpenDiaryDetail = { entry ->
                                                    onOpenDetail(DetailPayload.Diary(entry))
                                                },
                                                noticesState = uiState.noticesState,
                                                diaryState = uiState.diaryState,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = onRefresh,
                                                onRetry = onRetry,
                                                isDemoSession = uiState.isDemoSession,
                                                requiresAppUpdate = uiState.requiresAppUpdate,
                                                dataErrorKind = uiState.dataErrorKind,
                                                initialSegment = requestedNoticesSegment,
                                                readNoticeIds = readNoticeIds,
                                                onMarkAllRead = onMarkAllNoticesRead,
                                                onOpenHomework = onOpenHomework,
                                                modifier = contentModifier,
                                            )
                                        }
                                    }
                                }
                                }
                            }
                        }

                        // Floating glass pill bottom navigation bar + single bottom scrim behind bar & ad cluster
                        val floatingItems = navItems.map { item ->
                            FloatingBarItem(
                                id = item.tab.name,
                                label = stringResource(item.labelRes),
                                selectedIcon = item.selectedIcon,
                                unselectedIcon = item.unselectedIcon,
                                testTag = item.testTag,
                                badgeCount = if (item.tab == MainTab.NOTICES) unreadNoticeCount else 0,
                            )
                        }
                        val selectedIndex = navItems.indexOfFirst { it.tab == uiState.currentTab }
                            .coerceAtLeast(0)

                        if (!showFloatingBottomBar && effectiveAdHeight > 0.dp) {
                            val density = androidx.compose.ui.platform.LocalDensity.current
                            val railBottomInset = rememberNavigationAndCutoutBottomInsets(excludeStart = showRail)
                            val railBottomInsetDp = with(density) { railBottomInset.getBottom(density).toDp() }
                            BottomClusterScrim(
                                extraClusterHeight = effectiveAdHeight,
                                bottomInsetDp = railBottomInsetDp,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }

                        FloatingGlassBottomBar(
                            items = floatingItems,
                            selectedIndex = selectedIndex,
                            onSelect = { idx ->
                                navItems.getOrNull(idx)?.let { onSelectTab(it.tab) }
                            },
                            visible = showFloatingBottomBar,
                            interactionBlocked = isBottomBarInteractionBlocked,
                            adClusterHeight = effectiveAdHeight,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )

                        // Frameless banner ad sits 4dp above floating pill with matching left/right edges when loaded
                        val overlayBottomInsets = rememberNavigationAndCutoutBottomInsets(
                            excludeStart = showRail,
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .windowInsetsPadding(overlayBottomInsets),
                        ) {
                            LiquidGlassAdBannerSlot(
                                adUnitId = bannerAdUnitId,
                                refreshTick = uiState.bannerRefreshTick,
                                adsEnabled = uiState.bannerAdsEnabled && showBanner,
                                canRequestAds = uiState.canRequestAds,
                                refreshIntervalSec = bannerRefreshSec,
                                nonPersonalizedOnly = bannerNonPersonalizedOnly,
                                onBannerError = onBannerError,
                                isOnline = uiState.isOnline,
                                onSlotHeightChanged = { loadedAdSlotHeight = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTopBar(
    activeChildName: String?,
    onOpenProfile: () -> Unit,
    excludeStartInset: Boolean = false,
) {
    AppTopHeader(
        title = stringResource(R.string.app_name),
        subtitle = activeChildName,
        reserveSubtitleSpace = true,
        isHeading = false,
        onSettingsClick = onOpenProfile,
        settingsButtonTestTag = "profile_settings_button",
        titleTestTag = "main_top_bar_title",
        subtitleTestTag = "main_top_bar_child_name",
        applySystemTopInsets = true,
        excludeStartInset = excludeStartInset,
        headerTestTag = "main_top_bar",
        horizontalPadding = 16.dp,
        topSpacingAfterInset = 8.dp,
        bottomSpacing = 8.dp,
    )
}

private data class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)
