package com.example.parent

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Home
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.parent.ads.BannerAdLoadState
import com.example.parent.ads.BannerAdSlotMetrics
import com.example.parent.ads.LiquidGlassAdBannerSlot
import com.example.parent.ads.LocalBannerAdTestState
import com.example.parent.ads.computeAdaptiveBannerAdSize
import com.example.parent.ads.resolveBannerCreativeHeightDp
import com.example.parent.auth.AuthUser
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.ui.navigation.FLOATING_BOTTOM_BAR_CLEARANCE
import com.example.parent.ui.navigation.FloatingBarItem
import com.example.parent.ui.navigation.FloatingGlassBottomBar
import com.example.parent.ui.navigation.LocalFloatingBottomBarClearance
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.DetailPayload
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.NoticeDiaryDetailScreen
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.theme.LocalAdBannerHeightDp
import com.example.parent.ui.theme.LocalAdBottomReservedByHost
import com.example.parent.ui.theme.SchoolParentTheme
import com.example.parent.ui.theme.rememberScrollBottomPadding
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w450dp-h900dp")
class AdCardAndScrollExtentParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `frameless ad creative shares left and right edges with floating bar and maintains 4dp gap at 320dp and 411dp`() {
        var hostWidth by mutableStateOf(320.dp)
        var reportedAdHeight by mutableStateOf(0.dp)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = true, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE,
                    LocalAdBannerHeightDp provides reportedAdHeight,
                    LocalBannerAdTestState provides BannerAdLoadState.LOADED,
                ) {
                    Box(
                        modifier = Modifier
                            .width(hostWidth)
                            .height(260.dp),
                    ) {
                        LiquidGlassAdBannerSlot(
                            adUnitId = "ca-app-pub-3940256099942544/9214589741",
                            refreshTick = 0,
                            adsEnabled = true,
                            isOnline = true,
                            onSlotHeightChanged = { reportedAdHeight = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                        FloatingGlassBottomBar(
                            items = listOf(
                                FloatingBarItem("h", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
                                FloatingBarItem("a", "Attendance", Icons.Rounded.Home, Icons.Outlined.Home, "nav_att"),
                                FloatingBarItem("f", "Fees", Icons.Rounded.Home, Icons.Outlined.Home, "nav_fees"),
                            ),
                            selectedIndex = 0,
                            onSelect = {},
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        // Verify 320dp alignment + 4dp gap + transparent >= 12dp top clearance + zero card wrapper
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_banner_card").assertDoesNotExist()
        val container320 = composeRule.onNodeWithTag("ad_banner_container").getBoundsInRoot()
        val bar320 = composeRule.onNodeWithTag("floating_bottom_bar").getBoundsInRoot()
        val frame320 = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()

        assertEquals(bar320.left, frame320.left)
        assertEquals(bar320.right, frame320.right)
        assertEquals(12.dp, frame320.left)
        assertTrue("Expected 4dp ad-to-bar gap at 320dp", (bar320.top - frame320.bottom) in 3.5.dp..4.5.dp)
        assertTrue(
            "Expected >= 12dp transparent top margin for Test Ad badge",
            (frame320.top - container320.top) >= BannerAdSlotMetrics.TOP_BADGE_CLEARANCE - 0.5.dp,
        )

        // Verify 411dp alignment + 4dp gap
        composeRule.runOnUiThread { hostWidth = 411.dp }
        composeRule.waitForIdle()
        val frame411 = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        val bar411 = composeRule.onNodeWithTag("floating_bottom_bar").getBoundsInRoot()

        assertEquals(bar411.left, frame411.left)
        assertEquals(bar411.right, frame411.right)
        assertEquals(16.dp, frame411.left)
        assertTrue("Expected 4dp ad-to-bar gap at 411dp", (bar411.top - frame411.bottom) in 3.5.dp..4.5.dp)
    }

    @Test
    fun `frameless ad collapses completely to 0dp when loading failed offline no-consent or disabled and matches adSize height when loaded`() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<Application>()
        var adsEnabled by mutableStateOf(true)
        var canRequestAds by mutableStateOf(true)
        var isOnline by mutableStateOf(true)
        var loadState by mutableStateOf(BannerAdLoadState.LOADING)
        var reportedHeight by mutableStateOf(999.dp)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides FLOATING_BOTTOM_BAR_CLEARANCE,
                    LocalBannerAdTestState provides loadState,
                ) {
                    Box(modifier = Modifier.width(380.dp).height(240.dp)) {
                        LiquidGlassAdBannerSlot(
                            adUnitId = "ca-app-pub-3940256099942544/9214589741",
                            refreshTick = 0,
                            adsEnabled = adsEnabled,
                            canRequestAds = canRequestAds,
                            isOnline = isOnline,
                            onSlotHeightChanged = { reportedHeight = it },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }

        // LOADING (not ready) -> collapses to 0dp, nothing drawn
        composeRule.waitForIdle()
        assertEquals(0.dp, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_container").assertDoesNotExist()
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()

        // LOADED -> exact creative height from adaptive AdSize, zero card wrapper
        val expectedCreativeHeight = resolveBannerCreativeHeightDp(
            computeAdaptiveBannerAdSize(context, 380).height,
        )
        composeRule.runOnUiThread { loadState = BannerAdLoadState.LOADED }
        composeRule.waitForIdle()
        val loadedFrame = composeRule.onNodeWithTag("ad_banner_frame").getBoundsInRoot()
        assertEquals(expectedCreativeHeight, loadedFrame.bottom - loadedFrame.top)
        assertEquals(expectedCreativeHeight, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_card").assertDoesNotExist()

        // FAILED -> collapses to 0dp
        composeRule.runOnUiThread { loadState = BannerAdLoadState.FAILED }
        composeRule.waitForIdle()
        assertEquals(0.dp, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()

        // OFFLINE -> collapses to 0dp
        composeRule.runOnUiThread {
            loadState = BannerAdLoadState.LOADED
            isOnline = false
        }
        composeRule.waitForIdle()
        assertEquals(0.dp, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()

        // NO CONSENT -> collapses to 0dp
        composeRule.runOnUiThread {
            isOnline = true
            canRequestAds = false
        }
        composeRule.waitForIdle()
        assertEquals(0.dp, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()

        // ADS DISABLED -> collapses to 0dp
        composeRule.runOnUiThread {
            canRequestAds = true
            adsEnabled = false
        }
        composeRule.waitForIdle()
        assertEquals(0.dp, reportedHeight)
        composeRule.onNodeWithTag("ad_banner_frame").assertDoesNotExist()
    }

    @Test
    fun `rememberScrollBottomPadding never double-counts host-reserved ad viewport height`() {
        var barClearance by mutableStateOf(FLOATING_BOTTOM_BAR_CLEARANCE)
        var adHeight by mutableStateOf(68.dp)
        var hostReserved by mutableStateOf(true)
        var resolvedPadding by mutableStateOf(0.dp)

        composeRule.setContent {
            SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides barClearance,
                    LocalAdBannerHeightDp provides adHeight,
                    LocalAdBottomReservedByHost provides hostReserved,
                ) {
                    resolvedPadding = rememberScrollBottomPadding()
                }
            }
        }

        // Shell already subtracts adHeight -> barClearance + 12.dp (82 + 12 = 94.dp)
        composeRule.waitForIdle()
        assertEquals(94.dp, resolvedPadding)

        // When host does NOT subtract adHeight -> includes adHeight + barClearance + 12.dp
        composeRule.runOnUiThread { hostReserved = false }
        composeRule.waitForIdle()
        assertEquals(162.dp, resolvedPadding)

        // Secondary screen with barClearance=0 and hostReserved=true -> 12.dp breathing gap
        composeRule.runOnUiThread {
            barClearance = 0.dp
            hostReserved = true
        }
        composeRule.waitForIdle()
        assertEquals(12.dp, resolvedPadding)

        // No ad and no bar -> 12.dp breathing gap
        composeRule.runOnUiThread {
            adHeight = 0.dp
            hostReserved = false
        }
        composeRule.waitForIdle()
        assertEquals(12.dp, resolvedPadding)
    }

    @Test
    fun `all 8 scrollable screens reach their final element with unified scroll bottom padding`() {
        val sample = runBlocking { FakeParentDataSource().children() }
        val first = sample.first()
        var screenIndex by mutableIntStateOf(0)

        composeRule.setContent {
            val isBottomBarTab = screenIndex <= 4
            SchoolParentTheme(darkTheme = false, isHindi = true, reduceMotion = true) {
                CompositionLocalProvider(
                    LocalFloatingBottomBarClearance provides if (isBottomBarTab) FLOATING_BOTTOM_BAR_CLEARANCE else 0.dp,
                    LocalAdBannerHeightDp provides 68.dp,
                    LocalAdBottomReservedByHost provides true,
                ) {
                    Box(modifier = Modifier.width(380.dp).fillMaxHeight()) {
                        when (screenIndex) {
                            0 -> HomeScreen(
                                children = sample,
                                selectedChildIndex = 0,
                                isHindi = true,
                                onSelectChild = {},
                                onOpenAttendance = {},
                                onOpenFees = {},
                                onOpenNotices = {},
                                onOpenResults = {},
                            )
                            1 -> AttendanceScreen(
                                summary = first.attendanceSummary,
                                canGoPrev = true,
                                canGoNext = false,
                                isHindi = true,
                                onPrevMonth = {},
                                onNextMonth = {},
                            )
                            2 -> FeesScreen(
                                feesSummary = first.feesSummary,
                                isHindi = true,
                                onReceiptViewCompleted = {},
                            )
                            3 -> ResultsScreen(
                                results = first.results,
                                isHindi = true,
                                onResultDetailClosed = {},
                            )
                            4 -> NoticesAndDiaryScreen(
                                notices = first.latestNotices,
                                diaryEntries = first.diaryEntries,
                                isHindi = true,
                                onOpenNoticeDetail = {},
                                onOpenDiaryDetail = {},
                            )
                            5 -> ProfileSettingsScreen(
                                user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                                children = sample,
                                language = AppLanguage.HINDI,
                                themeMode = ThemeMode.DARK,
                                isHindi = true,
                                onBack = {},
                                onLanguageChange = {},
                                onThemeChange = {},
                                onSignOut = {},
                                onOpenDeleteRequest = {},
                                onOpenPrivacyPolicy = {},
                                onOpenTerms = {},
                            )
                            6 -> NoticeDiaryDetailScreen(
                                payload = DetailPayload.Notice(first.latestNotices.first()),
                                isHindi = true,
                                onBack = {},
                            )
                            else -> InfoPlaceholderScreen(
                                type = InfoPlaceholderType.PRIVACY_POLICY,
                                onBack = {},
                            )
                        }
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("home_card_event"))
        composeRule.onNodeWithTag("home_card_event").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_list").performScrollToNode(hasTestTag("attendance_month_label"))
        composeRule.onNodeWithTag("attendance_month_label").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 2 }
        composeRule.waitForIdle()
        val lastReceiptId = first.feesSummary.receipts.last().receiptId
        composeRule.onNodeWithTag("fees_list").performScrollToNode(hasTestTag("receipt_card_$lastReceiptId"))
        composeRule.onNodeWithTag("receipt_card_$lastReceiptId").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 3 }
        composeRule.waitForIdle()
        val lastResultId = first.results.last().resultId
        composeRule.onNodeWithTag("results_list").performScrollToNode(hasTestTag("result_card_$lastResultId"))
        composeRule.onNodeWithTag("result_card_$lastResultId").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 4 }
        composeRule.waitForIdle()
        val lastNoticeId = first.latestNotices.last().id
        composeRule.onNodeWithTag("notices_list").performScrollToNode(hasTestTag("notice_card_$lastNoticeId"))
        composeRule.onNodeWithTag("notice_card_$lastNoticeId").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 5 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list").performScrollToNode(hasTestTag("sign_out_button"))
        composeRule.onNodeWithTag("sign_out_button").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 6 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("detail_content_card").assertIsDisplayed()

        composeRule.runOnUiThread { screenIndex = 7 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("placeholder_ack_button").performScrollTo().assertIsDisplayed()
    }
}
