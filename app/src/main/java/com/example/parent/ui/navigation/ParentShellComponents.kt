package com.example.parent.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.R
import com.example.parent.ads.AdDiagnosticsSnapshot
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.ads.ProtectedAdScreens
import com.example.parent.bus.BusShift
import com.example.parent.data.PreferencesRepository
import com.example.parent.data.SchoolLookupDiagnosticSnapshot
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.model.AppLanguage
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.model.ChildSummary
import com.example.parent.model.DebugDataSourceOverride
import com.example.parent.model.DemoDataMode
import com.example.parent.model.RichFieldsPresence
import com.example.parent.model.ThemeMode
import com.example.parent.ui.design.AppTopBar
import com.example.parent.ui.screens.AddChildDialog
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.LinkChildConfirmationDialog
import com.example.parent.ui.screens.OfflineBlockingDialog
import com.example.parent.ui.screens.SchoolConfirmationDialog
import com.example.parent.ui.screens.ScreenViewStateMappers
import com.example.parent.ui.screens.TwoStepAddChildDialog
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.state.AddChildFlowViewModel
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.BusTrackingUiState
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.state.ScreenDataState
import kotlinx.coroutines.launch

internal data class TwoStepAddChildCallbacks(
    val onSchoolCodeChange: (String) -> Unit,
    val onFindSchool: () -> Unit,
    val onChangeSchool: () -> Unit,
    val onChildCodeChange: (String) -> Unit,
    val onSubmitChildCode: () -> Unit,
    val onAdvancedTokenChange: (String) -> Unit,
    val onSubmitAdvancedToken: () -> Unit,
    val onOpenAdvancedToken: () -> Unit,
    val onBackToSteps: () -> Unit,
)

internal data class MainPortalEnvironment(
    val adDiagnostics: AdDiagnosticsSnapshot,
    val isPrivacyOptionsRequiredOverride: Boolean,
    val readNoticeIds: Set<String>,
    val unreadNoticeCount: Int,
    val homeworkLocalState: HomeworkLocalState,
    val selectedChildRichFields: RichFieldsPresence?,
    val schoolLookupDiagnostic: SchoolLookupDiagnosticSnapshot,
    val twoStepAddChildState: AddChildFlowUiState,
    val twoStepCallbacks: TwoStepAddChildCallbacks,
    val busUiState: BusTrackingUiState,
    val vibrationEnabled: Boolean,
    val nowMsProvider: () -> Long,
    val showFirstRunTips: Boolean = false,
)

internal data class MainPortalCallbacks(
    val onSelectTab: (MainTab) -> Unit,
    val onOpenHomework: () -> Unit,
    val onCloseHomework: () -> Unit,
    val onOpenCurriculum: () -> Unit,
    val onOpenLibrary: () -> Unit,
    val onOpenTimetable: () -> Unit,
    val onOpenCalendar: () -> Unit,
    val onOpenResults: () -> Unit,
    val onCalendarFeedback: (String) -> Unit,
    val onCloseSubScreen: () -> Unit,
    val onMarkAllNoticesRead: () -> Unit,
    val onOpenProfile: () -> Unit,
    val onOpenMessenger: () -> Unit = {},
    val onOpenAiHelper: () -> Unit = {},
    val onOpenUserProfile: () -> Unit = {},
    val onOpenLinkCheck: () -> Unit,
    val onCloseLinkCheck: () -> Unit,
    val onRunLinkDiagnostics: suspend (String) -> LinkCheckReport,
    val onLinkCheckCopied: () -> Unit,
    val onOpenDetail: (DetailPayload) -> Unit,
    val onCloseDetail: () -> Unit,
    val onCloseProfile: () -> Unit,
    val onOpenLicenses: () -> Unit,
    val onCloseLicenses: () -> Unit,
    val onShowExternalLinkError: () -> Unit,
    val onOpenPlaceholder: (InfoPlaceholderType) -> Unit,
    val onClosePlaceholder: () -> Unit,
    val onDeleteAccountConfirm: () -> Unit,
    val onFinishDeletion: () -> Unit,
    val onResetDeletion: () -> Unit,
    val onSelectChild: (Int) -> Unit,
    val onShiftMonth: (Int) -> Unit,
    val onRefresh: () -> Unit,
    val onRetry: () -> Unit,
    val onTaskCompleted: () -> Unit,
    val onOpenBusTracking: () -> Unit,
    val onCloseBusTracking: () -> Unit,
    val onBusSelectShift: (BusShift) -> Unit,
    val onBusTapToContinue: () -> Unit,
    val onLanguageChange: (AppLanguage) -> Unit,
    val onThemeChange: (ThemeMode) -> Unit,
    val onVibrationToggle: (Boolean) -> Unit,
    val onDemoDataModeChange: (DemoDataMode) -> Unit,
    val onOpenAdPrivacyOptions: () -> Unit,
    val onDebugConsentGeographyChange: (DebugConsentGeography) -> Unit,
    val onAppLockToggle: (Boolean) -> Unit,
    val onAppLockGraceDelayChange: (AppLockGraceDelay) -> Unit,
    val onCrashReportsToggle: (Boolean) -> Unit,
    val onDebugTestCrash: () -> Unit,
    val onLinkCodeInputChange: (String) -> Unit,
    val onSubmitLinkCode: () -> Unit,
    val onOpenAddChildDialog: () -> Unit,
    val onRemoveChildAccess: (ChildSummary) -> Unit,
    val onDebugDataSourceOverrideChange: (DebugDataSourceOverride) -> Unit,
    val onSignOut: () -> Unit,
    val onDismissFirstRunTips: () -> Unit = {},
    val onOpenReportProblem: () -> Unit = {},
)

internal fun resolveAdScreenName(
    uiState: ParentUiState,
    addChildUiState: AddChildFlowUiState,
    subScreen: SubScreen,
): String = when {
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
    subScreen is SubScreen.Messenger -> "MESSENGER"
    subScreen is SubScreen.AiHelper -> "AI_HELPER"
    subScreen is SubScreen.UserProfile -> "USER_PROFILE"
    subScreen is SubScreen.Homework -> "HOMEWORK"
    subScreen is SubScreen.Curriculum -> "CURRICULUM"
    subScreen is SubScreen.Library -> "LIBRARY"
    subScreen is SubScreen.Timetable -> "TIMETABLE"
    subScreen is SubScreen.Calendar -> "CALENDAR"
    subScreen is SubScreen.Results -> "RESULTS"
    subScreen is SubScreen.Detail -> "DETAIL"
    else -> uiState.currentTab.name
}

internal fun resolveCrashScreenLabel(
    uiState: ParentUiState,
    subScreen: SubScreen,
): String = when {
    uiState.currentScreen != AppScreen.MAIN -> uiState.currentScreen.name
    uiState.appLock.isLocked -> "APP_LOCK"
    subScreen is SubScreen.Homework -> "HOMEWORK"
    subScreen is SubScreen.Curriculum -> "CURRICULUM"
    subScreen is SubScreen.Library -> "LIBRARY"
    subScreen is SubScreen.Timetable -> "TIMETABLE"
    subScreen is SubScreen.Calendar -> "CALENDAR"
    subScreen is SubScreen.Results -> "RESULTS"
    subScreen is SubScreen.BusTracking -> "BUS_TRACKING"
    subScreen is SubScreen.Messenger -> "MESSENGER"
    subScreen is SubScreen.AiHelper -> "AI_HELPER"
    subScreen is SubScreen.UserProfile -> "USER_PROFILE"
    subScreen is SubScreen.Profile -> "PROFILE"
    subScreen is SubScreen.LinkCheck -> "LINK_CHECK"
    subScreen is SubScreen.OpenSourceLicenses -> "LICENSES"
    subScreen is SubScreen.Detail -> "DETAIL"
    subScreen is SubScreen.InfoPlaceholder -> "LEGAL_OR_DELETE"
    else -> uiState.currentTab.name
}

@Composable
internal fun rememberVibrationPreference(): Pair<Boolean, (Boolean) -> Unit> {
    val context = LocalContext.current
    val prefsRepo = remember(context.applicationContext) {
        PreferencesRepository(context.applicationContext)
    }
    val enabled by prefsRepo.vibrationEnabledFlow.collectAsStateWithLifecycle(initialValue = true)
    val scope = rememberCoroutineScope()
    val setEnabled: (Boolean) -> Unit = remember(prefsRepo, scope) {
        { next -> scope.launch { prefsRepo.setVibrationEnabled(next) } }
    }
    return enabled to setEnabled
}

internal data class FirstRunTipsState(
    val showOnHome: Boolean,
    val markFirstChildLinked: () -> Unit,
    val dismiss: () -> Unit,
)

@Composable
internal fun rememberFirstRunTipsState(
    hasLinkedChild: Boolean,
    isDemoSession: Boolean,
): FirstRunTipsState {
    val context = LocalContext.current
    val prefsRepo = remember(context.applicationContext) {
        PreferencesRepository(context.applicationContext)
    }
    val dismissed by prefsRepo.firstRunTipsDismissedFlow.collectAsStateWithLifecycle(initialValue = false)
    val hasCompleted by prefsRepo.hasCompletedFirstChildLinkFlow.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val markCompleted: () -> Unit = remember(prefsRepo, scope) {
        { scope.launch { prefsRepo.markFirstChildLinkCompleted() } }
    }
    val dismiss: () -> Unit = remember(prefsRepo, scope) {
        { scope.launch { prefsRepo.setFirstRunTipsDismissed(true) } }
    }
    return FirstRunTipsState(
        showOnHome = ScreenViewStateMappers.shouldShowFirstRunTips(
            hasLinkedChild = hasLinkedChild,
            hasCompletedFirstLink = hasCompleted,
            dismissed = dismissed,
            isDemoSession = isDemoSession,
        ),
        markFirstChildLinked = markCompleted,
        dismiss = dismiss,
    )
}

@Composable
internal fun MainTopBar(
    activeChildName: String?,
    onOpenProfile: () -> Unit,
    excludeStartInset: Boolean = false,
) {
    AppTopBar(
        title = stringResource(R.string.app_name),
        subtitle = activeChildName,
        reserveSubtitleSpace = true,
        isHeading = false,
        onProfileClick = onOpenProfile,
        profileButtonTestTag = "profile_settings_button",
        titleTestTag = "main_top_bar_title",
        subtitleTestTag = "main_top_bar_child_name",
        applySystemTopInsets = true,
        excludeStartInset = excludeStartInset,
        headerTestTag = "main_top_bar",
    )
}

@Composable
internal fun ParentNavigationRail(
    navItems: List<NavItemSpec>,
    currentTab: MainTab,
    interactionBlocked: Boolean,
    windowInsets: WindowInsets,
    onSelectTab: (MainTab) -> Unit,
) {
    val highlightedTab = resolveHighlightedNavTab(currentTab)
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = windowInsets,
        modifier = Modifier
            .fillMaxHeight()
            .testTag("main_navigation_rail"),
    ) {
        navItems.forEach { item ->
            val selected = highlightedTab == item.tab
            val label = stringResource(item.labelRes)
            NavigationRailItem(
                selected = selected,
                onClick = {
                    if (!interactionBlocked) {
                        onSelectTab(item.tab)
                    }
                },
                enabled = !interactionBlocked,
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

@Composable
internal fun ParentShellDialogs(
    uiState: ParentUiState,
    addChildUiState: AddChildFlowUiState,
    alreadyLinkedChildKeys: Set<String>,
    viewModel: ParentAppViewModel,
    addChildViewModel: AddChildFlowViewModel,
) {
    val isUnlockedMain = uiState.currentScreen == AppScreen.MAIN && !uiState.appLock.isLocked
    if (isUnlockedMain && uiState.showAddChildDialog) {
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
    if (isUnlockedMain && pendingConfirmation != null) {
        LinkChildConfirmationDialog(
            prepared = pendingConfirmation,
            isSubmitting = uiState.isLinkingChild,
            onConfirm = viewModel::confirmPendingLink,
            onDismiss = viewModel::dismissPendingLinkConfirmation,
        )
    }

    if (isUnlockedMain && addChildUiState.showDialog) {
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
    if (isUnlockedMain && pendingSchool != null) {
        SchoolConfirmationDialog(
            school = pendingSchool,
            onConfirm = addChildViewModel::confirmPendingSchool,
            onSearchAgain = addChildViewModel::rejectPendingSchool,
        )
    }

    val canBrowseCachedOffline = isUnlockedMain && uiState.children.isNotEmpty()
    if (!uiState.isOnline && !canBrowseCachedOffline) {
        OfflineBlockingDialog(
            onRetry = {
                val online = viewModel.refreshConnectivity()
                if (online && uiState.currentUser != null && uiState.childrenState is ScreenDataState.Error) {
                    viewModel.retryLoad()
                }
            },
        )
    }
}
