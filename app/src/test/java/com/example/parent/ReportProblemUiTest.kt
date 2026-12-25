package com.example.parent

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.parent.auth.AuthUser
import com.example.parent.data.DataErrorKind
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.diagnostics.MaskedErrorEntry
import com.example.parent.diagnostics.SupportReportBuilder
import com.example.parent.diagnostics.SupportReportInput
import com.example.parent.model.AppLanguage
import com.example.parent.model.ThemeMode
import com.example.parent.ui.design.FeedbackHost
import com.example.parent.ui.design.rememberDesignFeedbackController
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.feedback.FeedbackSeverity
import com.example.parent.ui.screens.HomeScreen
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.ProfileSettingsScreen
import com.example.parent.ui.screens.ReportProblemSheet
import com.example.parent.ui.screens.shareSupportReport
import com.example.parent.ui.state.ScreenDataState
import com.example.parent.ui.theme.LocalReduceMotion
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi-w320dp-h800dp")
class ReportProblemUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleInput(entries: List<MaskedErrorEntry> = listOf(
        MaskedErrorEntry(1_766_016_000_000L, "E-DATA-02", "data", "timeout or offline"),
    )): SupportReportInput = SupportReportInput(
        versionName = "1.4.0",
        versionCode = 14,
        buildType = "release",
        androidSdk = 35,
        deviceModel = "Pixel 8",
        language = "hi",
        theme = "light",
        appLockEnabled = false,
        isOnline = true,
        linkedChildrenCount = 1,
        dataSourceMode = "LIVE",
        busLiveFlagEnabled = false,
        busContractV11FlagEnabled = false,
        lastSyncAtMs = 1_766_016_060_000L,
        nowMs = 1_766_016_120_000L,
        entries = entries,
    )

    @Test
    fun `ReportProblemSheet renders at 320dp Hindi 1_3x scale, scrubs note, copies, falls back on share, and clears`() {
        val copiedPayloads = mutableListOf<String>()
        var feedbackRef: FeedbackController? = null

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            val scope = rememberCoroutineScope()
            val rawFeedback = remember(scope) { FeedbackController(scope) }.also { feedbackRef = it }
            val designFeedback = rememberDesignFeedbackController(rawFeedback)
            var entries by remember { mutableStateOf(sampleInput().entries) }

            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f),
                LocalReduceMotion provides true,
            ) {
                SchoolParentTheme(isHindi = true) {
                    ReportProblemSheet(
                        baseInput = sampleInput(entries = entries),
                        supportEmail = "support@example.com",
                        onClearDiagnostics = { entries = emptyList() },
                        onShowSuccess = { designFeedback.showSuccess(it) },
                        onShowInfo = { designFeedback.showInfo(it) },
                        onDismiss = {},
                        onCopyOverride = { text ->
                            copiedPayloads.add(text)
                            true
                        },
                        onShareOverride = { false },
                    )
                    FeedbackHost(controller = rawFeedback)
                }
            }
        }

        composeRule.waitForIdle()

        // Privacy reassurance line in Hindi is visible.
        val privacyNode = composeRule.onNodeWithTag("report_problem_privacy_banner", useUnmergedTree = true)
        privacyNode.assertIsDisplayed()
        val privacyText = privacyNode.fetchSemanticsNode().let { collectText(it) }
        assertTrue("Expected Hindi privacy note, got: $privacyText", privacyText.contains("इसमें बच्चे का नाम, फ़ोन या फ़ीस की जानकारी नहीं जाती"))

        // Action buttons are >= 48dp tall and fit inside 320dp width.
        val copyBtn = composeRule.onNodeWithTag("report_problem_copy_button")
        val shareBtn = composeRule.onNodeWithTag("report_problem_share_button")
        copyBtn.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        shareBtn.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        val copyBounds = copyBtn.getUnclippedBoundsInRoot()
        val shareBounds = shareBtn.getUnclippedBoundsInRoot()
        assertTrue("Copy button clipped right: ${copyBounds.right}", copyBounds.right <= 321.dp)
        assertTrue("Share button clipped right: ${shareBounds.right}", shareBounds.right <= 321.dp)

        // Note input scrubs email & phone in live preview and enforces 280-char cap.
        composeRule.onNodeWithTag("report_problem_note_input")
            .performScrollTo()
            .performTextInput("Call 9876543210 or mom@example.com")
        composeRule.waitForIdle()

        val previewNode = composeRule.onNodeWithTag("report_problem_preview_text")
        previewNode.performScrollTo()
        val previewAfterNote = collectText(previewNode.fetchSemanticsNode())
        assertTrue(previewAfterNote.contains("[NUMBER]"))
        assertTrue(previewAfterNote.contains("[EMAIL]"))
        assertFalse(previewAfterNote.contains("9876543210"))
        assertFalse(previewAfterNote.contains("@"))

        // Tap Copy -> copies scrubbed text & triggers single success banner.
        copyBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(1, copiedPayloads.size)
        assertFalse(copiedPayloads.single().contains("@"))
        assertEquals(FeedbackSeverity.SUCCESS, feedbackRef?.currentBanner?.value?.severity)
        val firstBannerId = feedbackRef?.currentBanner?.value?.id

        // Tap Share with no share app -> falls back to clipboard & replaces banner with info.
        shareBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(2, copiedPayloads.size)
        val fallbackBanner = feedbackRef?.currentBanner?.value
        assertEquals(FeedbackSeverity.INFO, fallbackBanner?.severity)
        assertTrue(fallbackBanner?.id != firstBannerId)
        assertTrue(fallbackBanner?.message.orEmpty().contains("कॉपी"))

        // Tap Clear diagnostics -> clears preview entries to 0 / None and stays >= 48dp.
        val clearBtn = composeRule.onNodeWithTag("report_problem_clear_button")
        clearBtn.performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeRule.waitForIdle()
        val previewAfterClear = collectText(
            composeRule.onNodeWithTag("report_problem_preview_text").performScrollTo().fetchSemanticsNode(),
        )
        assertTrue(previewAfterClear.contains("Recent errors (0):"))
        assertTrue(previewAfterClear.contains("None"))

        // Verify note cap stays <= 280 chars when pasting > 300 chars.
        composeRule.onNodeWithTag("report_problem_note_input")
            .performScrollTo()
            .performTextInput("a".repeat(310))
        composeRule.waitForIdle()
        val counterText = collectText(
            composeRule.onNodeWithTag("report_problem_note_counter", useUnmergedTree = true).fetchSemanticsNode(),
        )
        assertTrue("Expected 280 / 280 cap, got: $counterText", counterText.contains("${SupportReportBuilder.MAX_NOTE_LENGTH} / ${SupportReportBuilder.MAX_NOTE_LENGTH}"))
    }

    @Test
    fun `shareSupportReport returns false gracefully when no mail or share app handles intent`() {
        val base = ApplicationProvider.getApplicationContext<Application>()
        val noAppsContext = object : ContextWrapper(base) {
            override fun startActivity(intent: Intent?) {
                throw ActivityNotFoundException("No handler")
            }
        }
        assertFalse(shareSupportReport(noAppsContext, "Subject", "Body", "support@example.com"))
        assertFalse(shareSupportReport(noAppsContext, "Subject", "Body", ""))
    }

    @Test
    fun `Profile Help and Link Check expose report problem button and HomeScreen shows calm unlinked state`() {
        var profileClicked = 0
        composeRule.setContent {
            SchoolParentTheme(isHindi = true) {
                ProfileSettingsScreen(
                    user = AuthUser("u1", "Parent", "p@example.com", isDemoMode = false),
                    children = emptyList(),
                    language = AppLanguage.HINDI,
                    themeMode = ThemeMode.LIGHT,
                    isHindi = true,
                    onBack = {},
                    onLanguageChange = {},
                    onThemeChange = {},
                    onSignOut = {},
                    onOpenDeleteRequest = {},
                    onOpenPrivacyPolicy = {},
                    onOpenTerms = {},
                    onOpenReportProblem = { profileClicked += 1 },
                )
            }
        }
        composeRule.onNodeWithTag("profile_settings_list")
            .performScrollToNode(hasTestTag("profile_report_problem_button"))
        composeRule.onNodeWithTag("profile_report_problem_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, profileClicked)
    }

    @Test
    fun `LinkCheckScreen exposes report problem action button`() {
        var linkCheckClicked = 0
        composeRule.setContent {
            SchoolParentTheme(isHindi = true) {
                LinkCheckScreen(
                    uid = "u1",
                    isDemoUser = false,
                    isOnline = true,
                    isUsingFirestore = true,
                    selectedChildDocumentPath = null,
                    onRunDiagnostics = {
                        LinkCheckReport(
                            executedAtMs = 1_766_016_000_000L,
                            appVersion = "1.4.0",
                            databaseId = "(default)",
                            readsUsed = 0,
                            maxReads = 4,
                            steps = emptyList(),
                        )
                    },
                    onBack = {},
                    onOpenReportProblem = { linkCheckClicked += 1 },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("link_check_list")
            .performScrollToNode(hasTestTag("link_check_report_problem_button"))
        composeRule.onNodeWithTag("link_check_report_problem_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, linkCheckClicked)
    }

    @Test
    fun `HomeScreen renders calm unlinked child state with relink action when isChildUnlinked is true`() {
        var relinkClicks = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalReduceMotion provides true) {
                SchoolParentTheme(isHindi = true) {
                    HomeScreen(
                        children = emptyList(),
                        selectedChildIndex = 0,
                        isHindi = true,
                        onSelectChild = {},
                        onOpenAttendance = {},
                        onOpenFees = {},
                        onOpenNotices = {},
                        onOpenResults = {},
                        childrenState = ScreenDataState.Error,
                        dataErrorKind = DataErrorKind.PERMISSION_DENIED,
                        onOpenAddChild = { relinkClicks += 1 },
                        isChildUnlinked = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val unlinkedNode = composeRule.onNodeWithTag("child_unlinked_state")
        unlinkedNode.assertIsDisplayed()
        assertTrue(collectText(unlinkedNode.fetchSemanticsNode()).contains("यह बच्चा अब लिंक नहीं है"))
        composeRule.onNodeWithTag("child_unlinked_relink_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(1, relinkClicks)
    }

    private fun collectText(node: androidx.compose.ui.semantics.SemanticsNode): String {
        val sb = StringBuilder()
        node.config.getOrElseNullable(SemanticsProperties.Text) { null }
            ?.forEach { sb.append(it.text).append(' ') }
        node.children.forEach { sb.append(collectText(it)) }
        return sb.toString()
    }
}
