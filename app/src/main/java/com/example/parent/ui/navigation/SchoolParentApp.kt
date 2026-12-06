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
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.parent.R
import com.example.parent.ads.DebugConsentGeography
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.model.AppLanguage
import com.example.parent.model.DemoDataMode
import com.example.parent.model.ThemeMode
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.OfflineBlockingDialog
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.screens.SplashScreen
import com.example.parent.ui.state.AppScreen
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.state.ParentAppViewModel
import com.example.parent.ui.state.ParentUiState
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.LocalGlassColors
import com.example.parent.ui.theme.LocalReduceMotion

private sealed interface SubScreen {
    data object None : SubScreen
    data class Detail(val payload: DetailPayload) : SubScreen
    data object Profile : SubScreen
    data class InfoPlaceholder(val type: InfoPlaceholderType) : SubScreen
}

@Composable
fun SchoolParentApp(
    uiState: ParentUiState,
    viewModel: ParentAppViewModel,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isHindi = uiState.language == AppLanguage.HINDI
    val reduceMotion = LocalReduceMotion.current
    val isBlockingOverlayActive by viewModel.feedbackController.isBlockingOverlayActive.collectAsStateWithLifecycle()
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }

    val showBannerOnCurrentDestination =
        uiState.currentScreen == AppScreen.MAIN && subScreen is SubScreen.None

    val signOutTitle = stringResource(R.string.feedback_sign_out_title)
    val signOutMessage = stringResource(R.string.feedback_sign_out_message)
    val signOutConfirm = stringResource(R.string.sign_out_button)
    val signOutCancel = stringResource(R.string.cancel_label)

    LaunchedEffect(showBannerOnCurrentDestination) {
        viewModel.setBannerRouteVisible(showBannerOnCurrentDestination)
    }

    LaunchedEffect(uiState.currentScreen) {
        if (uiState.currentScreen != AppScreen.MAIN) {
            subScreen = SubScreen.None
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
                ) {
                    SplashScreen()
                }

                AppScreen.SIGN_IN -> CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides 0.dp,
                ) {
                    SignInScreen(
                        isSigningIn = uiState.isSigningIn,
                        isFirebaseConfigured = uiState.isFirebaseConfigured,
                        signInMessage = uiState.signInMessage,
                        onGoogleSignInClick = { viewModel.signInWithGoogle(context) },
                        onEnterDemoClick = { viewModel.enterDemoMode() },
                    )
                }

                AppScreen.MAIN -> MainPortalShell(
                    uiState = uiState,
                    isHindi = isHindi,
                    subScreen = subScreen,
                    showBanner = showBannerOnCurrentDestination,
                    bannerAdUnitId = viewModel.adsController.bannerAdUnitId,
                    isBottomBarInteractionBlocked = isBlockingOverlayActive,
                    onSelectTab = { tab ->
                        subScreen = SubScreen.None
                        viewModel.selectTab(tab)
                    },
                    onOpenProfile = { subScreen = SubScreen.Profile },
                    onOpenDetail = { payload -> subScreen = SubScreen.Detail(payload) },
                    onCloseDetail = {
                        subScreen = SubScreen.None
                        viewModel.notifyTaskCompletedForInterstitial(activity)
                    },
                    onCloseProfile = { subScreen = SubScreen.None },
                    onOpenPlaceholder = { type -> subScreen = SubScreen.InfoPlaceholder(type) },
                    onClosePlaceholder = { subScreen = SubScreen.Profile },
                    onSelectChild = viewModel::selectChild,
                    onShiftMonth = viewModel::shiftAttendanceMonth,
                    onRefresh = viewModel::refreshData,
                    onRetry = viewModel::retryLoad,
                    onTaskCompleted = { viewModel.notifyTaskCompletedForInterstitial(activity) },
                    onLanguageChange = viewModel::setLanguage,
                    onThemeChange = viewModel::setThemeMode,
                    onDemoDataModeChange = viewModel::setDemoDataMode,
                    onOpenAdPrivacyOptions = { viewModel.showAdPrivacyOptions(activity) },
                    onDebugConsentGeographyChange = { mode ->
                        viewModel.setDebugConsentGeography(mode, activity)
                    },
                    onSignOut = {
                        viewModel.feedbackController.showConfirm(
                            title = signOutTitle,
                            message = signOutMessage,
                            confirmLabel = signOutConfirm,
                            cancelLabel = signOutCancel,
                            isDestructive = true,
                            onConfirm = {
                                subScreen = SubScreen.None
                                viewModel.signOut()
                            },
                        )
                    },
                )
            }
        }

        // Top banner, centered confirm dialog, centered loading card
        AppFeedbackHost(controller = viewModel.feedbackController)

        // Online-only blocking dialog ALWAYS renders above AppFeedbackHost
        if (!uiState.isOnline) {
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
    showBanner: Boolean,
    bannerAdUnitId: String,
    isBottomBarInteractionBlocked: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenDetail: (DetailPayload) -> Unit,
    onCloseDetail: () -> Unit,
    onCloseProfile: () -> Unit,
    onOpenPlaceholder: (InfoPlaceholderType) -> Unit,
    onClosePlaceholder: () -> Unit,
    onSelectChild: (Int) -> Unit,
    onShiftMonth: (Int) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onTaskCompleted: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onDemoDataModeChange: (DemoDataMode) -> Unit,
    onOpenAdPrivacyOptions: () -> Unit,
    onDebugConsentGeographyChange: (DebugConsentGeography) -> Unit,
    onSignOut: () -> Unit,
) {
    val glass = LocalGlassColors.current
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
            val showFloatingBottomBar = !useNavigationRail && subScreen is SubScreen.None && !isImeVisible
            val bottomBarClearance = if (showFloatingBottomBar) FLOATING_BOTTOM_BAR_CLEARANCE else 0.dp
            val isAdBannerVisible = uiState.bannerAdsEnabled && showBanner && uiState.isOnline && bannerAdUnitId.isNotBlank()

            CompositionLocalProvider(LocalFloatingBottomBarClearance provides bottomBarClearance) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail && subScreen is SubScreen.None) {
                        NavigationRail(
                            containerColor = glass.navBarFill,
                            modifier = Modifier.fillMaxHeight(),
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
                            contentWindowInsets = WindowInsets.safeDrawing,
                            topBar = {
                                if (subScreen is SubScreen.None) {
                                    MainTopBar(
                                        activeChildName = uiState.selectedChild?.child?.displayName(isHindi),
                                        onOpenProfile = onOpenProfile,
                                    )
                                }
                            },
                        ) { innerPadding ->
                            val bannerReservedBottom = if (isAdBannerVisible) 62.dp else 0.dp
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(
                                        top = innerPadding.calculateTopPadding(),
                                        start = innerPadding.calculateStartPadding(layoutDirection),
                                        end = innerPadding.calculateEndPadding(layoutDirection),
                                        bottom = bannerReservedBottom,
                                    )
                                    .navigationBarsPadding(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                val contentModifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxSize()

                                when (subScreen) {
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
                                        isPrivacyOptionsRequired = uiState.isPrivacyOptionsRequired,
                                        onOpenAdPrivacyOptions = onOpenAdPrivacyOptions,
                                        debugConsentGeography = uiState.debugConsentGeography,
                                        onDebugConsentGeographyChange = onDebugConsentGeographyChange,
                                        isDemoSession = uiState.isDemoSession,
                                        modifier = contentModifier,
                                    )

                                    is SubScreen.InfoPlaceholder -> InfoPlaceholderScreen(
                                        type = subScreen.type,
                                        onBack = onClosePlaceholder,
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
                                                childrenState = uiState.childrenState,
                                                isRefreshing = uiState.isRefreshing,
                                                onRefresh = onRefresh,
                                                onRetry = onRetry,
                                                isDemoSession = uiState.isDemoSession,
                                                isUsingFirestore = uiState.isUsingFirestore,
                                                requiresAppUpdate = uiState.requiresAppUpdate,
                                                dataErrorKind = uiState.dataErrorKind,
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
                                                modifier = contentModifier,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Ad banner sits cleanly above the floating pill via LocalFloatingBottomBarClearance
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                        ) {
                            LiquidGlassAdBannerSlot(
                                adUnitId = bannerAdUnitId,
                                refreshTick = uiState.bannerRefreshTick,
                                adsEnabled = uiState.bannerAdsEnabled && showBanner,
                                isOnline = uiState.isOnline,
                            )
                        }

                        // Floating glass pill bottom navigation bar
                        val noticeBadgeCount = uiState.notices.count { it.isImportant }
                        val floatingItems = navItems.map { item ->
                            FloatingBarItem(
                                id = item.tab.name,
                                label = stringResource(item.labelRes),
                                selectedIcon = item.selectedIcon,
                                unselectedIcon = item.unselectedIcon,
                                testTag = item.testTag,
                                badgeCount = if (item.tab == MainTab.NOTICES) noticeBadgeCount else 0,
                            )
                        }
                        val selectedIndex = navItems.indexOfFirst { it.tab == uiState.currentTab }
                            .coerceAtLeast(0)

                        FloatingGlassBottomBar(
                            items = floatingItems,
                            selectedIndex = selectedIndex,
                            onSelect = { idx ->
                                navItems.getOrNull(idx)?.let { onSelectTab(it.tab) }
                            },
                            visible = showFloatingBottomBar,
                            interactionBlocked = isBottomBarInteractionBlocked,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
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
) {
    val glass = LocalGlassColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!activeChildName.isNullOrBlank()) {
                Text(
                    text = activeChildName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(
            onClick = onOpenProfile,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(glass.cardElevatedFill)
                .testTag("profile_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.cd_open_profile),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)
