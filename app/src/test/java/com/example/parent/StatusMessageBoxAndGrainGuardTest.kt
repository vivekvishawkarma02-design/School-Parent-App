package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.auth.AuthUser
import com.example.parent.data.FakeParentDataSource
import com.example.parent.model.AppLanguage
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ThemeMode
import com.example.parent.security.AppLockStatusKind
import com.example.parent.security.AppLockUiState
import com.example.parent.ui.feedback.AppFeedbackHost
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.feedback.FeedbackSeverity
import com.example.parent.ui.screens.AppLockScreen
import com.example.parent.ui.screens.AttendanceScreen
import com.example.parent.ui.screens.FeesScreen
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.InfoPlaceholderScreen
import com.example.parent.ui.screens.InfoPlaceholderType
import com.example.parent.ui.screens.NoticesAndDiaryScreen
import com.example.parent.ui.screens.OfflineCachedDataBanner
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ResultsScreen
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.state.SignInMessageType
import com.example.parent.ui.theme.SchoolParentTheme
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.resolveStatusToneColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi")
class StatusMessageBoxAndGrainGuardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun `all 5 StatusTone palettes pass WCAG AA contrast with fully opaque paired colors in light and dark`() {
        listOf(false, true).forEach { isDark ->
            StatusTone.entries.forEach { tone ->
                val colors = resolveStatusToneColors(tone = tone, isDark = isDark)
                assertEquals(1f, colors.containerColor.alpha, 0.001f)
                assertEquals(1f, colors.onContainerColor.alpha, 0.001f)
                assertEquals(1f, colors.borderColor.alpha, 0.001f)
                val ratio = contrastRatio(colors.onContainerColor, colors.containerColor)
                assertTrue(
                    "StatusTone.$tone (dark=$isDark) contrast was ${"%.2f".format(ratio)}:1 (expected >= 4.5:1)",
                    ratio >= 4.5,
                )
            }
        }
    }

    @Test
    fun `converted status boxes and chips render cleanly at 320dp and 1_3x font scale in dark theme`() {
        val baseChildren = runBlocking { FakeParentDataSource().children() }
        val leftChild = baseChildren.first().copy(
            child = baseChildren.first().child.copy(
                status = ChildEnrollmentStatus.LEFT,
                leftDateMs = 1_765_000_000_000L,
                readOnlyUntilMs = 1_796_000_000_000L,
                truncated = true,
            ),
        )
        val feedbackController = FeedbackController(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        )
        feedbackController.showBanner("परीक्षण सूचना", FeedbackSeverity.WARNING)

        var scene by mutableIntStateOf(0)

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f),
            ) {
                SchoolParentTheme(darkTheme = true, isHindi = true, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp).height(640.dp)) {
                        when (scene) {
                            0 -> Column(modifier = Modifier.fillMaxWidth()) {
                                OfflineCachedDataBanner()
                                HomeScreen(
                                    children = listOf(leftChild),
                                    selectedChildIndex = 0,
                                    isHindi = true,
                                    onSelectChild = {},
                                    onOpenAttendance = {},
                                    onOpenFees = {},
                                    onOpenNotices = {},
                                    onOpenResults = {},
                                    modifier = Modifier.height(520.dp),
                                )
                            }
                            1 -> FeesScreen(
                                feesSummary = leftChild.feesSummary,
                                isHindi = true,
                                onReceiptViewCompleted = {},
                            )
                            2 -> AttendanceScreen(
                                summary = leftChild.attendanceSummary,
                                canGoPrev = true,
                                canGoNext = false,
                                isHindi = true,
                                onPrevMonth = {},
                                onNextMonth = {},
                            )
                            3 -> ResultsScreen(
                                results = listOf(leftChild.results.first().copy(passed = true)),
                                isHindi = true,
                                onResultDetailClosed = {},
                            )
                            4 -> NoticesAndDiaryScreen(
                                notices = leftChild.latestNotices,
                                diaryEntries = leftChild.diaryEntries,
                                isHindi = true,
                                onOpenNoticeDetail = {},
                                onOpenDiaryDetail = {},
                            )
                            5 -> AppLockScreen(
                                lockState = AppLockUiState(
                                    isLocked = true,
                                    statusKind = AppLockStatusKind.LOCKOUT,
                                ),
                                onUnlockClick = {},
                                onDeviceCredentialClick = {},
                                onSignOutClick = {},
                                onAutoPrompt = {},
                            )
                            6 -> SignInScreen(
                                isSigningIn = false,
                                isFirebaseConfigured = false,
                                signInMessage = SignInMessageType.NO_INTERNET,
                                onGoogleSignInClick = {},
                                onEnterDemoClick = {},
                            )
                            7 -> ProfileSettingsScreen(
                                user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                                children = listOf(leftChild),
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
                                appLockEnrollmentHelpVisible = true,
                            )
                            else -> InfoPlaceholderScreen(
                                type = InfoPlaceholderType.PRIVACY_POLICY,
                                onBack = {},
                            )
                        }
                        AppFeedbackHost(controller = feedbackController)
                    }
                }
            }
        }

        // Scene 0: OfflineCachedDataBanner + ChildLeftStatusBanner + FeedbackBanner
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_cached_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("home_list").performScrollToNode(hasTestTag("child_left_banner"))
        composeRule.onNodeWithTag("child_left_banner").assertIsDisplayed()

        // Scene 1: Fees offline notice + Due/Paid StatusChips
        composeRule.runOnUiThread {
            feedbackController.clearAll()
            scene = 1
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fees_school_payment_notice").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("बकाया", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(composeRule.onAllNodesWithText("जमा", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())

        // Scene 2: Attendance paired status chips
        composeRule.runOnUiThread { scene = 2 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("attendance_list").assertIsDisplayed()

        // Scene 3: Results grade & passed StatusChips
        composeRule.runOnUiThread { scene = 3 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("results_list")
            .performScrollToNode(hasTestTag("result_card_${leftChild.results.first().resultId}"))
        composeRule.onNodeWithTag("result_passed_badge_${leftChild.results.first().resultId}", useUnmergedTree = true).assertIsDisplayed()

        // Scene 4: Notices important chip
        composeRule.runOnUiThread { scene = 4 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notices_list")
            .performScrollToNode(hasTestTag("notice_card_${leftChild.latestNotices.first().id}"))
        composeRule.onNodeWithTag("notice_card_${leftChild.latestNotices.first().id}").assertIsDisplayed()

        // Scene 5: AppLockStatusBanner
        composeRule.runOnUiThread { scene = 5 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("app_lock_status_banner").performScrollTo().assertIsDisplayed()

        // Scene 6: SignInStatusCard
        composeRule.runOnUiThread { scene = 6 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sign_in_status_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sign_in_retry_button").performScrollTo().assertIsDisplayed()

        // Scene 7: Profile app_lock_no_credential_banner
        composeRule.runOnUiThread { scene = 7 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("app_lock_no_credential_banner"))
        composeRule.onNodeWithTag("app_lock_no_credential_banner").assertIsDisplayed()

        // Scene 8: Legal draft banner
        composeRule.runOnUiThread { scene = 8 }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("legal_draft_notice").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `grain guard allows transparent-stop gradients only in TopStatusBarScrim and BottomClusterScrim and preserves P8 write rules`() {
        val mainDir = locateMainSourceDir()
        assertTrue(mainDir.exists())

        val allowedGradientFiles = setOf(
            "SystemInsetsHeader.kt",
            "FloatingGlassBottomBar.kt",
        )
        val gradientViolations = mutableListOf<String>()
        val writeViolations = mutableListOf<String>()

        val writePattern = Regex("""\.(set|add|delete|update)\(""")

        mainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                if (Regex("""\bBrush\.""").containsMatchIn(text) && file.name !in allowedGradientFiles) {
                    gradientViolations += file.name
                }
                if (text.contains("FirebaseFirestore") || text.contains("collection(")) {
                    text.lines().forEachIndexed { idx, line ->
                        if (writePattern.containsMatchIn(line)) {
                            // Only P8 self-link and self-unlink updates in ParentLinkCodeRepository.kt are permitted
                            val allowed = file.name == "ParentLinkCodeRepository.kt" && line.contains(".update(")
                            if (!allowed) {
                                writeViolations += "${file.name}:${idx + 1}: ${line.trim()}"
                            }
                        }
                    }
                }
            }

        assertTrue(
            "Gradients allowed strictly in TopStatusBarScrim & BottomClusterScrim: $gradientViolations",
            gradientViolations.isEmpty(),
        )
        assertTrue(
            "Unexpected Firestore write call detected outside P8 self-link/unlink: $writeViolations",
            writeViolations.isEmpty(),
        )
    }

    private fun locateMainSourceDir(): File {
        val candidates = listOf(
            File("src/main/java"),
            File("app/src/main/java"),
        )
        return candidates.firstOrNull { it.exists() } ?: File("src/main/java")
    }
}
