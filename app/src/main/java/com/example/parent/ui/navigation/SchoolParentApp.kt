package com.example.parent.ui.navigation

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.parent.R
import com.example.parent.ads.AdManager
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.bus.BusConfigRegistry
import com.example.parent.data.NoticeUnreadStore
import com.example.parent.data.SchoolLookupDiagnosticsStore
import com.example.parent.diagnostics.LastSyncTracker
import com.example.parent.diagnostics.MaskedErrorLogRegistry
import com.example.parent.diagnostics.RichFieldsInspector
import com.example.parent.model.AppLanguage
import com.example.parent.model.DemoDataMode
import com.example.parent.ui.design.FeedbackHost
import com.example.parent.ui.design.LocalVibrationEnabled
import com.example.parent.ui.design.rememberDesignFeedbackController
import com.example.parent.ui.screens.AppLockScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.ReportProblemSheet
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.screens.SplashScreen
import com.example.parent.ui.screens.buildSupportReportInput
import com.example.parent.ui.state.AddChildFlowViewModel
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.BusTrackingViewModel
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.state.ScreenDataState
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

@Composable
fun SchoolParentApp(
    uiState: ParentUiState,
    viewModel: ParentAppViewModel,
    addChildViewModel: AddChildFlowViewModel = viewModel(),
    busViewModel: BusTrackingViewModel = viewModel(),
) {
    val navStateViewModel: ParentNavigationStateViewModel = viewModel()
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .firstOrNull { it is Activity } as? Activity
    }
    val fragmentActivity = activity as? FragmentActivity
    val isHindi = uiState.language == AppLanguage.HINDI
    val reduceMotion = LocalReduceMotion.current
    val (vibrationEnabled, onVibrationToggle) = rememberVibrationPreference()
    val firstRunTipsState = rememberFirstRunTipsState(
        hasLinkedChild = uiState.children.isNotEmpty(),
        isDemoSession = uiState.isDemoSession,
    )
    val designFeedback = rememberDesignFeedbackController(viewModel.feedbackController)

    val isBlockingOverlayActive by viewModel.feedbackController.isBlockingOverlayActive.collectAsStateWithLifecycle()
    val addChildUiState by addChildViewModel.uiState.collectAsStateWithLifecycle()
    val busUiState by busViewModel.uiState.collectAsStateWithLifecycle()
    val schoolLookupDiagnostic by SchoolLookupDiagnosticsStore.snapshot.collectAsStateWithLifecycle()
    val navState by navStateViewModel.navState.collectAsStateWithLifecycle()
    val subScreen = navState.subScreen
    val detailReturnSubScreen = navState.detailReturnSubScreen
    val requestedNoticesSegment = navState.requestedNoticesSegment
    var pendingAddedChildId by remember { mutableStateOf<String?>(null) }
    var pendingSignOutNotice by remember { mutableStateOf(false) }
    var pendingDeleteNotice by remember { mutableStateOf(false) }
    var showReportProblemSheet by remember { mutableStateOf(false) }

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
    val homeworkLocalState = rememberHomeworkLocalState(
        activeUid, activeChildId, uiState.diaryEntries, unreadStore, unreadRevision, viewModel.feedbackController,
    )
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
            addChildUiState.pendingSchoolConfirmation == null &&
            !showReportProblemSheet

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

    var lastBusSessionUid by remember { mutableStateOf<String?>(null) }
    var lastLinkedChildIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(uiState.currentUser?.uid, uiState.children, uiState.childrenState) {
        val currentUid = uiState.currentUser?.uid
        val isContentLoaded = uiState.childrenState is com.example.parent.ui.state.ScreenDataState.Content
        val currentChildIds = uiState.children.map { it.child.id }.toSet()
        val childRemoved = isContentLoaded &&
            lastLinkedChildIds.isNotEmpty() &&
            !currentChildIds.containsAll(lastLinkedChildIds)
        if (currentUid == null || (lastBusSessionUid != null && lastBusSessionUid != currentUid) || childRemoved) {
            busViewModel.clearSessionCaches()
        }
        lastBusSessionUid = currentUid
        if (currentUid == null) {
            lastLinkedChildIds = emptySet()
        } else if (isContentLoaded) {
            lastLinkedChildIds = currentChildIds
        }
    }

    LaunchedEffect(
        uiState.selectedChild, uiState.isOnline, uiState.isDemoSession, uiState.isUsingFirestore,
        uiState.currentScreen, uiState.appLock.isLocked, uiState.currentTab, subScreen,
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

    val isTypingOrDialogForAds = uiState.isSigningIn ||
        uiState.isLinkingChild ||
        uiState.showAddChildDialog ||
        uiState.pendingLinkConfirmation != null ||
        addChildUiState.showDialog ||
        addChildUiState.pendingSchoolConfirmation != null ||
        uiState.accountDeletion.isBusy ||
        showReportProblemSheet

    val currentAdScreenName = resolveAdScreenName(uiState, addChildUiState, subScreen)
    LaunchedEffect(currentAdScreenName, uiState.isOnline, uiState.isDemoSession, isTypingOrDialogForAds, activity) {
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
        navStateViewModel.navigateTo(SubScreen.None)
        viewModel.selectTab(MainTab.HOME)
        if (!event.isDemo) {
            firstRunTipsState.markFirstChildLinked()
            viewModel.retryLoad()
        }
        designFeedback.showSuccess(event.message)
    }

    var wasLinkingLegacyChild by remember { mutableStateOf(false) }
    var childCountBeforeLegacyLink by remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.isLinkingChild, uiState.children.size, uiState.isDemoSession) {
        if (uiState.isLinkingChild && !wasLinkingLegacyChild) {
            wasLinkingLegacyChild = true
            childCountBeforeLegacyLink = uiState.children.size
        } else if (!uiState.isLinkingChild && wasLinkingLegacyChild) {
            wasLinkingLegacyChild = false
            if (!uiState.isDemoSession && uiState.children.size > childCountBeforeLegacyLink) {
                firstRunTipsState.markFirstChildLinked()
            }
        }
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
        viewModel.updateCrashScreenName(resolveCrashScreenLabel(uiState, subScreen))
    }

    var prevChildIds by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(alreadyLinkedChildKeys) {
        if ((prevChildIds - alreadyLinkedChildKeys).isNotEmpty()) {
            busViewModel.clearChildStatusCache()
        }
        prevChildIds = alreadyLinkedChildKeys
    }

    LaunchedEffect(uiState.currentUser?.uid, uiState.currentScreen) {
        if (uiState.currentScreen != AppScreen.MAIN) {
            busViewModel.clearSessionCaches()
        }
    }

    LaunchedEffect(uiState.currentScreen) {
        if (uiState.currentScreen != AppScreen.MAIN) {
            navStateViewModel.reset()
            showReportProblemSheet = false
        }
        if (uiState.currentScreen == AppScreen.SIGN_IN) {
            if (pendingDeleteNotice) {
                pendingDeleteNotice = false
                pendingSignOutNotice = false
                designFeedback.showSuccess(context.getString(R.string.feedback_account_deleted))
            } else if (pendingSignOutNotice) {
                pendingSignOutNotice = false
                designFeedback.showInfo(context.getString(R.string.feedback_signed_out))
            }
        }
    }

    val confirmSignOut: () -> Unit = {
        viewModel.feedbackController.showConfirm(
            title = signOutTitle,
            message = signOutMessage,
            confirmLabel = signOutConfirm,
            cancelLabel = signOutCancel,
            isDestructive = true,
            onConfirm = {
                pendingSignOutNotice = true
                busViewModel.clearSessionCaches()
                navStateViewModel.reset()
                addChildViewModel.onSignedOut()
                viewModel.signOut()
            },
        )
    }

    val twoStepCallbacks = TwoStepAddChildCallbacks(
        onSchoolCodeChange = addChildViewModel::onSchoolCodeInputChange,
        onFindSchool = {
            addChildViewModel.findSchool(uiState.language, uiState.isOnline, uiState.isDemoSession)
        },
        onChangeSchool = addChildViewModel::changeSchool,
        onChildCodeChange = addChildViewModel::onChildCodeInputChange,
        onSubmitChildCode = {
            addChildViewModel.submitChildCode(
                uiState.currentUser?.uid, uiState.isOnline, uiState.isDemoSession,
                alreadyLinkedChildKeys, uiState.language,
            )
        },
        onAdvancedTokenChange = addChildViewModel::onAdvancedTokenInputChange,
        onSubmitAdvancedToken = {
            addChildViewModel.submitAdvancedFullToken(
                uiState.currentUser?.uid, uiState.isOnline, uiState.isDemoSession,
                alreadyLinkedChildKeys, uiState.language,
            )
        },
        onOpenAdvancedToken = addChildViewModel::openAdvancedFullToken,
        onBackToSteps = addChildViewModel::returnToTwoStepFlow,
    )

    val portalEnv = MainPortalEnvironment(
        adDiagnostics = adDiagnostics,
        isPrivacyOptionsRequiredOverride = adConsentSnapshot.isPrivacyOptionsRequired,
        readNoticeIds = readNoticeIds,
        unreadNoticeCount = unreadNoticeCount,
        homeworkLocalState = homeworkLocalState,
        selectedChildRichFields = selectedChildRichFields,
        schoolLookupDiagnostic = schoolLookupDiagnostic,
        twoStepAddChildState = addChildUiState,
        twoStepCallbacks = twoStepCallbacks,
        busUiState = busUiState,
        vibrationEnabled = vibrationEnabled,
        nowMsProvider = viewModel::currentTimeMs,
        showFirstRunTips = firstRunTipsState.showOnHome,
    )

    val portalCallbacks = MainPortalCallbacks(
        onSelectTab = { tab ->
            navStateViewModel.updateNoticesSegment(0)
            navStateViewModel.updateDetailReturn(SubScreen.None)
            navStateViewModel.navigateTo(SubScreen.None)
            viewModel.selectTab(tab)
        },
        onOpenHomework = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.Homework) },
        onCloseHomework = {
            navStateViewModel.updateDetailReturn(SubScreen.None)
            navStateViewModel.navigateTo(SubScreen.None)
            adManager.maybeShowInterstitialOnTransition(activity)
        },
        onOpenCurriculum = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.Curriculum) },
        onOpenLibrary = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.Library) },
        onOpenTimetable = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.Timetable) },
        onOpenCalendar = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.Calendar) },
        onOpenResults = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.Results) },
        onCalendarFeedback = designFeedback::showInfo,
        onCloseSubScreen = {
            navStateViewModel.updateDetailReturn(SubScreen.None)
            navStateViewModel.navigateTo(SubScreen.None)
            adManager.maybeShowInterstitialOnTransition(activity)
        },
        onMarkAllNoticesRead = {
            if (activeChildId.isNotBlank()) {
                unreadStore.markAllRead(activeUid, activeChildId, uiState.notices.map { it.id })
            }
        },
        onOpenProfile = { navStateViewModel.navigateTo(SubScreen.Profile) },
        onOpenMessenger = { navStateViewModel.navigateTo(SubScreen.Messenger) },
        onOpenAiHelper = { navStateViewModel.navigateTo(SubScreen.AiHelper) },
        onOpenUserProfile = { navStateViewModel.navigateTo(SubScreen.UserProfile) },
        onOpenLinkCheck = { navStateViewModel.navigateTo(SubScreen.LinkCheck) },
        onCloseLinkCheck = { navStateViewModel.navigateTo(SubScreen.Profile) },
        onRunLinkDiagnostics = { optionalCode ->
            viewModel.createLinkCheckRunner().runDiagnostics(
                uid = uiState.currentUser?.uid,
                isDemoUser = uiState.currentUser?.isDemoMode ?: true,
                isOnline = uiState.isOnline,
                effectiveUsingFirestore = uiState.isUsingFirestore,
                selectedChildDocumentPath = uiState.selectedChild?.child?.documentPath,
                optionalRawLinkCode = optionalCode,
            )
        },
        onLinkCheckCopied = { designFeedback.showInfo(linkCheckCopiedMsg) },
        onOpenDetail = { payload ->
            navStateViewModel.updateDetailReturn(if (subScreen is SubScreen.Homework) SubScreen.Homework else SubScreen.None)
            if (payload is DetailPayload.Notice && activeChildId.isNotBlank()) {
                unreadStore.markRead(activeUid, activeChildId, payload.item.id)
            } else if (payload is DetailPayload.Diary && activeChildId.isNotBlank()) {
                unreadStore.markDiaryRead(activeUid, activeChildId, payload.item.id)
            }
            navStateViewModel.navigateTo(SubScreen.Detail(payload))
        },
        onCloseDetail = {
            navStateViewModel.navigateTo(detailReturnSubScreen)
            navStateViewModel.updateDetailReturn(SubScreen.None)
            adManager.maybeShowInterstitialOnTransition(activity)
        },
        onCloseProfile = { navStateViewModel.navigateTo(SubScreen.None) },
        onOpenLicenses = { navStateViewModel.navigateTo(SubScreen.OpenSourceLicenses) },
        onCloseLicenses = { navStateViewModel.navigateTo(SubScreen.Profile) },
        onShowExternalLinkError = {
            designFeedback.showInfo(context.getString(R.string.legal_open_link_failed))
        },
        onOpenPlaceholder = { navStateViewModel.navigateTo(SubScreen.InfoPlaceholder(it)) },
        onClosePlaceholder = { navStateViewModel.navigateTo(SubScreen.Profile) },
        onDeleteAccountConfirm = { viewModel.deleteAccount(activity ?: context) },
        onFinishDeletion = {
            pendingDeleteNotice = true
            navStateViewModel.reset()
            addChildViewModel.onSignedOut()
            viewModel.completeAccountDeletion()
        },
        onResetDeletion = viewModel::resetAccountDeletion,
        onSelectChild = { index ->
            val changed = index != uiState.selectedChildIndex
            viewModel.selectChild(index)
            if (changed) {
                val chosenName = uiState.children.getOrNull(index)?.child?.displayName(isHindi).orEmpty()
                if (chosenName.isNotBlank()) {
                    designFeedback.showInfo(context.getString(R.string.feedback_child_switched_format, chosenName))
                }
            }
        },
        onShiftMonth = viewModel::shiftAttendanceMonth,
        onRefresh = {
            if (!uiState.isOnline) {
                designFeedback.showError(
                    message = context.getString(R.string.offline_cached_banner_subtitle),
                    retryLabel = context.getString(R.string.retry_button),
                    onRetry = viewModel::refreshData,
                )
            }
            viewModel.refreshData()
            if (subScreen is SubScreen.None && uiState.currentTab == MainTab.HOME) {
                busViewModel.refreshBoardingStatus()
            }
        },
        onRetry = {
            if (!uiState.isOnline) {
                designFeedback.showError(
                    message = context.getString(R.string.offline_cached_banner_subtitle),
                    retryLabel = context.getString(R.string.retry_button),
                    onRetry = viewModel::retryLoad,
                )
            }
            viewModel.retryLoad()
        },
        onTaskCompleted = { adManager.maybeShowInterstitialOnTransition(activity) },
        onOpenBusTracking = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.BusTracking) },
        onCloseBusTracking = { navStateViewModel.updateDetailReturn(SubScreen.None); navStateViewModel.navigateTo(SubScreen.None) },
        onBusSelectShift = busViewModel::selectShift,
        onBusTapToContinue = busViewModel::retryRouteAndResume,
        onLanguageChange = { newLang ->
            if (newLang != uiState.language) {
                viewModel.setLanguage(newLang)
                designFeedback.showSuccess(context.getString(R.string.feedback_language_updated))
            }
        },
        onThemeChange = viewModel::setThemeMode,
        onVibrationToggle = onVibrationToggle,
        onDemoDataModeChange = viewModel::setDemoDataMode,
        onOpenAdPrivacyOptions = {
            if (uiState.isPrivacyOptionsRequired) {
                viewModel.showAdPrivacyOptions(activity)
            } else {
                adManager.showPrivacyOptions(activity)
            }
        },
        onDebugConsentGeographyChange = { viewModel.setDebugConsentGeography(it, activity) },
        onAppLockToggle = { viewModel.requestToggleAppLock(fragmentActivity, it) },
        onAppLockGraceDelayChange = viewModel::setAppLockGraceDelay,
        onCrashReportsToggle = viewModel::setCrashReportsEnabled,
        onDebugTestCrash = viewModel::triggerDebugTestCrash,
        onLinkCodeInputChange = viewModel::onLinkCodeInputChange,
        onSubmitLinkCode = viewModel::submitLinkChildCode,
        onOpenAddChildDialog = addChildViewModel::openAddChildDialog,
        onRemoveChildAccess = { summary ->
            viewModel.feedbackController.showConfirm(
                title = removeChildTitle,
                message = context.getString(R.string.remove_child_confirm_message, summary.child.displayName(isHindi)),
                confirmLabel = removeChildConfirmLabel,
                cancelLabel = signOutCancel,
                isDestructive = true,
                onConfirm = { viewModel.removeChildAccess(summary) },
            )
        },
        onDebugDataSourceOverrideChange = viewModel::setDebugDataSourceOverride,
        onSignOut = confirmSignOut,
        onDismissFirstRunTips = firstRunTipsState.dismiss,
        onOpenReportProblem = { showReportProblemSheet = true },
    )

    CompositionLocalProvider(LocalVibrationEnabled provides vibrationEnabled) {
        Box(modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = uiState.currentScreen,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else fadeIn() togetherWith fadeOut()
                },
                label = "app_screen_transition",
            ) { screen ->
                when (screen) {
                    AppScreen.SPLASH -> ZeroChromeContainer { SplashScreen() }
                    AppScreen.SIGN_IN -> ZeroChromeContainer {
                        SignInScreen(
                            isSigningIn = uiState.isSigningIn,
                            isFirebaseConfigured = uiState.isFirebaseConfigured,
                            signInMessage = uiState.signInMessage,
                            onGoogleSignInClick = { viewModel.signInWithGoogle(context) },
                            onEnterDemoClick = { viewModel.enterDemoMode() },
                        )
                    }
                    AppScreen.MAIN -> if (uiState.appLock.isLocked) {
                        ZeroChromeContainer {
                            AppLockScreen(
                                lockState = uiState.appLock,
                                onUnlockClick = { viewModel.unlockApp(fragmentActivity, allowDeviceCredentialOnly = false) },
                                onDeviceCredentialClick = { viewModel.unlockApp(fragmentActivity, allowDeviceCredentialOnly = true) },
                                onSignOutClick = confirmSignOut,
                                onAutoPrompt = { viewModel.autoPromptAppLockIfNeeded(fragmentActivity) },
                            )
                        }
                    } else {
                        val effectiveBannerEnabled = uiState.bannerAdsEnabled &&
                            parentAdsConfig.adsEnabled &&
                            adDiagnostics.adsDisabledReason.orEmpty().isBlank() &&
                            (!adConsentSnapshot.hasCompletedInitialCheck || adConsentSnapshot.canRequestAds)
                        MainPortalShell(
                            uiState = uiState,
                            isHindi = isHindi,
                            subScreen = subScreen,
                            requestedNoticesSegment = requestedNoticesSegment,
                            showBanner = showBannerOnCurrentDestination && effectiveBannerEnabled,
                            bannerAdUnitId = adManager.resolveBannerAdUnitId(isDemoMode = uiState.isDemoSession),
                            bannerRefreshSec = parentAdsConfig.bannerRefreshSec,
                            bannerNonPersonalizedOnly = adConsentSnapshot.useNonPersonalizedAdsOnly,
                            onBannerError = adManager::recordBannerError,
                            isBottomBarInteractionBlocked = isBlockingOverlayActive,
                            env = portalEnv,
                            callbacks = portalCallbacks,
                        )
                    }
                }
            }

            TopStatusBarScrim(modifier = Modifier.align(Alignment.TopCenter))

            val showFirstLoadFullScreen = uiState.currentScreen == AppScreen.MAIN &&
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

            ParentShellDialogs(
                uiState = uiState,
                addChildUiState = addChildUiState,
                alreadyLinkedChildKeys = alreadyLinkedChildKeys,
                viewModel = viewModel,
                addChildViewModel = addChildViewModel,
            )

            if (showReportProblemSheet && uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked) {
                val maskedEntries by MaskedErrorLogRegistry.entries.collectAsStateWithLifecycle()
                val busConfig by BusConfigRegistry.config.collectAsStateWithLifecycle()
                val reportNowMs = remember(showReportProblemSheet) { viewModel.currentTimeMs() }
                val baseInput = remember(uiState, busConfig, maskedEntries, reportNowMs) {
                    buildSupportReportInput(
                        uiState = uiState,
                        busConfig = busConfig,
                        lastSyncAtMs = LastSyncTracker.current(),
                        nowMs = reportNowMs,
                        entries = maskedEntries,
                    )
                }
                ReportProblemSheet(
                    baseInput = baseInput,
                    supportEmail = uiState.legalSupportConfig.supportEmail,
                    onClearDiagnostics = MaskedErrorLogRegistry::clear,
                    onShowSuccess = { designFeedback.showSuccess(it) },
                    onShowInfo = { designFeedback.showInfo(it) },
                    onDismiss = { showReportProblemSheet = false },
                )
            }

            FeedbackHost(
                controller = viewModel.feedbackController,
                vibrationEnabled = vibrationEnabled,
            )
        }
    }
}

@Composable
private fun ZeroChromeContainer(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalFloatingBottomBarClearance provides 0.dp,
        LocalAdBannerHeightDp provides 0.dp,
        LocalAdBottomReservedByHost provides false,
        content = content,
    )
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
    isBottomBarInteractionBlocked: Boolean,
    env: MainPortalEnvironment,
    callbacks: MainPortalCallbacks,
) {
    val layoutDirection = LocalLayoutDirection.current
    val isImeVisible = rememberIsImeVisible()
    val navItems = remember { buildPrimaryNavItems() }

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
                if (!isAdBannerVisible) loadedAdSlotHeight = 0.dp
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
                        ParentNavigationRail(
                            navItems = navItems,
                            currentTab = uiState.currentTab,
                            interactionBlocked = isBottomBarInteractionBlocked,
                            windowInsets = railWindowInsets,
                            onSelectTab = callbacks.onSelectTab,
                        )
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
                                        onOpenProfile = callbacks.onOpenProfile,
                                        excludeStartInset = showRail,
                                    )
                                }
                            },
                        ) { innerPadding ->
                            val bottomAndImeInsets = rememberNavigationAndCutoutBottomInsets(excludeStart = showRail)
                                .union(WindowInsets.ime)
                                .only(WindowInsetsSides.Bottom)
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        top = innerPadding.calculateTopPadding(),
                                        start = innerPadding.calculateStartPadding(layoutDirection),
                                        end = innerPadding.calculateEndPadding(layoutDirection),
                                        bottom = 0.dp,
                                    )
                                    .windowInsetsPadding(bottomAndImeInsets),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                CompositionLocalProvider(
                                    LocalTopInsetsConsumed provides true,
                                    LocalHorizontalInsetsConsumed provides true,
                                    LocalBottomInsetsConsumed provides true,
                                    LocalAdBottomReservedByHost provides false,
                                ) {
                                    MainPortalContent(
                                        uiState = uiState,
                                        isHindi = isHindi,
                                        subScreen = subScreen,
                                        requestedNoticesSegment = requestedNoticesSegment,
                                        env = env,
                                        callbacks = callbacks,
                                    )
                                }
                            }
                        }

                        val floatingItems = navItems.map { item ->
                            FloatingBarItem(
                                id = item.tab.name,
                                label = stringResource(item.labelRes),
                                selectedIcon = item.selectedIcon,
                                unselectedIcon = item.unselectedIcon,
                                testTag = item.testTag,
                                badgeCount = if (item.tab == MainTab.NOTICES) env.unreadNoticeCount else 0,
                            )
                        }
                        val highlightedTab = resolveHighlightedNavTab(uiState.currentTab)
                        val selectedIndex = navItems.indexOfFirst { it.tab == highlightedTab }.coerceAtLeast(0)

                        FloatingGlassBottomBar(
                            items = floatingItems,
                            selectedIndex = selectedIndex,
                            onSelect = { idx -> navItems.getOrNull(idx)?.let { callbacks.onSelectTab(it.tab) } },
                            visible = showFloatingBottomBar,
                            interactionBlocked = isBottomBarInteractionBlocked,
                            adClusterHeight = effectiveAdHeight,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )

                        // Frameless banner ad sits directly above floating pill; surrounding region stays 100% transparent.
                        val overlayBottomInsets = rememberNavigationAndCutoutBottomInsets(excludeStart = showRail)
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
