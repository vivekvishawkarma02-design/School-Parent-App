package com.example.parent

import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.parent.data.LegalSupportConfig
import com.example.parent.data.PreferencesRepository
import com.example.parent.data.defaultDeviceLanguage
import com.example.parent.model.AppLanguage
import com.example.parent.ui.design.DesignFeedbackController
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.assertNotNestedDialogScroller
import com.example.parent.ui.design.extractInitials
import com.example.parent.ui.design.wcagContrastRatio
import com.example.parent.ui.feedback.FeedbackController
import com.example.parent.ui.feedback.FeedbackSeverity
import com.example.parent.ui.navigation.ParentRouteResolver
import com.example.parent.ui.navigation.ParentRouteTarget
import com.example.parent.ui.navigation.ParentTabBackStackController
import com.example.parent.ui.state.MainTab
import com.example.parent.ui.theme.SurfaceContainerLowDark
import com.example.parent.ui.theme.SurfaceContainerLowLight
import com.example.parent.ui.theme.SurfaceDark
import com.example.parent.ui.theme.SurfaceLight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiFoundationUnitTest {

    @Test
    fun `semantic token contrast ratios meet WCAG AA 4_5 to 1 in both light and dark themes`() {
        fun verifyPalette(
            label: String,
            palette: DesignTokens.SemanticPalette,
            surface: Color,
            surfaceLow: Color,
        ) {
            val containerPairs = listOf(
                "success" to palette.success,
                "warning" to palette.warning,
                "error" to palette.error,
                "info" to palette.info,
                "neutral" to palette.neutral,
            )
            containerPairs.forEach { (tone, colors) ->
                val ratio = wcagContrastRatio(colors.onContainerColor, colors.containerColor)
                assertTrue(
                    "$label $tone container contrast ${"%.2f".format(ratio)} must be >= 4.5",
                    ratio >= 4.5,
                )
            }
            val onSurfacePairs = listOf(
                "successOnSurface" to palette.successOnSurface,
                "warningOnSurface" to palette.warningOnSurface,
                "errorOnSurface" to palette.errorOnSurface,
                "infoOnSurface" to palette.infoOnSurface,
            )
            onSurfacePairs.forEach { (name, fg) ->
                val onSurf = wcagContrastRatio(fg, surface)
                val onLow = wcagContrastRatio(fg, surfaceLow)
                assertTrue(
                    "$label $name on surface ${"%.2f".format(onSurf)} must be >= 4.5",
                    onSurf >= 4.5,
                )
                assertTrue(
                    "$label $name on surfaceContainerLow ${"%.2f".format(onLow)} must be >= 4.5",
                    onLow >= 4.5,
                )
            }
        }

        verifyPalette("light", DesignTokens.Semantic.light, SurfaceLight, SurfaceContainerLowLight)
        verifyPalette("dark", DesignTokens.Semantic.dark, SurfaceDark, SurfaceContainerLowDark)
        assertEquals(DesignTokens.Brand.primaryLight, Color(0xFF095AB0))
        assertEquals(DesignTokens.Brand.primaryDark, Color(0xFF7CC4FF))
    }

    @Test
    fun `DesignFeedbackController enforces one-at-a-time replacement and standardized durations`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            var now = 1_000L
            val delegate = FeedbackController(scope = scope, timeProvider = { now })
            val controller = DesignFeedbackController(delegate)

            assertTrue(controller.showSuccess("Saved"))
            val first = controller.currentBanner.value
            assertNotNull(first)
            assertEquals("Saved", first?.message)
            assertEquals(FeedbackSeverity.SUCCESS, first?.severity)
            assertEquals(DesignTokens.Motion.SUCCESS_BANNER_DURATION_MS, first?.durationMs)

            now += 100L
            var retried = false
            assertTrue(controller.showError("Offline", retryLabel = "Retry") { retried = true })
            val second = controller.currentBanner.value
            assertEquals("Offline", second?.message)
            assertEquals(FeedbackSeverity.ERROR, second?.severity)
            assertEquals("Retry", second?.actionLabel)
            second?.onAction?.invoke()
            assertTrue(retried)

            now += 100L
            assertTrue(controller.showInfo("Switched"))
            val third = controller.currentBanner.value
            assertEquals("Switched", third?.message)
            assertEquals(FeedbackSeverity.INFO, third?.severity)
            assertEquals(DesignTokens.Motion.INFO_BANNER_DURATION_MS, third?.durationMs)

            now += 100L
            var undone = false
            assertTrue(controller.showUndo("Marked done", undoLabel = "Undo") { undone = true })
            val fourth = controller.currentBanner.value
            assertEquals("Marked done", fourth?.message)
            assertEquals("Undo", fourth?.actionLabel)
            assertEquals(DesignTokens.Motion.UNDO_BANNER_DURATION_MS, fourth?.durationMs)
            fourth?.onAction?.invoke()
            assertTrue(undone)

            controller.dismiss()
            assertNull(controller.currentBanner.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `ParentTabBackStackController returns to Home from non-Home tabs then null`() {
        val backStack = ParentTabBackStackController(MainTab.HOME)
        assertNull(backStack.handleBack())
        assertEquals(MainTab.HOME, backStack.currentTab)

        backStack.selectTab(MainTab.LEARNING)
        assertEquals(MainTab.HOME, backStack.handleBack())
        assertNull(backStack.handleBack())

        backStack.selectTab(MainTab.FEES)
        assertEquals(MainTab.HOME, backStack.handleBack())
        assertEquals(MainTab.HOME, backStack.currentTab)
    }

    @Test
    fun `ParentRouteResolver preserves legacy routes and falls back to Home`() {
        assertEquals(ParentRouteTarget.SubRoute("RESULTS", MainTab.LEARNING), ParentRouteResolver.resolve("RESULTS"))
        assertEquals(ParentRouteTarget.SubRoute("RESULTS", MainTab.LEARNING), ParentRouteResolver.resolve("results"))
        assertEquals(ParentRouteTarget.SubRoute("CURRICULUM", MainTab.LEARNING), ParentRouteResolver.resolve("SYLLABUS"))
        assertEquals(ParentRouteTarget.SubRoute("HOMEWORK", MainTab.LEARNING), ParentRouteResolver.resolve("DIARY"))
        assertEquals(ParentRouteTarget.SubRoute("BUS_TRACKING", MainTab.HOME), ParentRouteResolver.resolve("BUS"))
        assertEquals(ParentRouteTarget.SubRoute("PROFILE", MainTab.HOME), ParentRouteResolver.resolve("SETTINGS"))
        assertEquals(ParentRouteTarget.Tab(MainTab.LEARNING), ParentRouteResolver.resolve("padhai"))
        assertEquals(ParentRouteTarget.Tab(MainTab.HOME), ParentRouteResolver.resolve("unknown_route"))
        assertEquals(ParentRouteTarget.Tab(MainTab.HOME), ParentRouteResolver.resolve(null))
        assertEquals(MainTab.RESULTS, ParentRouteResolver.resolveSavedTab("RESULTS"))
        assertEquals(MainTab.LEARNING, ParentRouteResolver.resolveSavedTab("learning"))
        assertNull(ParentRouteResolver.resolveSavedTab("missing"))
    }

    @Test
    fun `LegalSupportConfig rejects placeholders while keeping real links and emails`() {
        assertEquals("", LegalSupportConfig.sanitizeLegalUrl("https://[YOUR_HOST_DOMAIN]/privacy"))
        assertEquals("", LegalSupportConfig.sanitizeLegalUrl("https://example.org/{placeholder}"))
        assertEquals("", LegalSupportConfig.sanitizeLegalUrl("https://PLACEHOLDER.example/terms"))
        assertEquals("", LegalSupportConfig.sanitizeLegalUrl("javascript:alert(1)"))
        assertEquals(
            "https://example.org/privacy",
            LegalSupportConfig.sanitizeLegalUrl("  https://example.org/privacy  "),
        )

        assertEquals("", LegalSupportConfig.sanitizeSupportEmail("support@[YOUR_HOST_DOMAIN]"))
        assertEquals("", LegalSupportConfig.sanitizeSupportEmail("{placeholder}@example.org"))
        assertEquals("", LegalSupportConfig.sanitizeSupportEmail("PLACEHOLDER"))
        assertEquals("", LegalSupportConfig.sanitizeSupportEmail("not-an-email"))
        assertEquals(
            "support@example.org",
            LegalSupportConfig.sanitizeSupportEmail("  support@example.org "),
        )
    }

    @Test
    fun `PreferencesRepository vibration defaults ON, toggles cleanly, and honors device language`() =
        runBlocking {
            assertEquals(AppLanguage.HINDI, defaultDeviceLanguage(Locale.forLanguageTag("hi-IN")))
            assertEquals(AppLanguage.ENGLISH, defaultDeviceLanguage(Locale.US))

            val tempFile = Files.createTempFile("prefs_ui_p1_", ".preferences_pb").toFile()
            val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            try {
                withTimeout(15_000L) {
                    val dataStore = PreferenceDataStoreFactory.create(
                        scope = ioScope,
                        produceFile = { tempFile },
                    )
                    val repo = PreferencesRepository(
                        dataStore = dataStore,
                        defaultLanguageProvider = { AppLanguage.ENGLISH },
                    )
                    assertTrue(repo.vibrationEnabledFlow.first())
                    repo.setVibrationEnabled(false)
                    assertFalse(repo.vibrationEnabledFlow.first())
                    repo.setVibrationEnabled(true)
                    assertTrue(repo.vibrationEnabledFlow.first())
                    assertEquals(AppLanguage.ENGLISH, repo.languageFlow.first())
                }
            } finally {
                ioScope.cancel()
                tempFile.delete()
            }
        }

    @Test
    fun `extractInitials handles English, Hindi, single word, and blank names`() {
        assertEquals("AS", extractInitials("Aarav Sharma"))
        assertEquals("A", extractInitials("Aarav"))
        assertEquals("आश", extractInitials("आरव शर्मा"))
        assertEquals("डेप", extractInitials("डेमो पब्लिक"))
        assertEquals("", extractInitials("   "))
    }

    @Test
    fun `assertNotNestedDialogScroller throws only when nested in debug`() {
        assertNotNestedDialogScroller(alreadyInsideScroller = false, inDebug = true)
        assertNotNestedDialogScroller(alreadyInsideScroller = true, inDebug = false)
        try {
            assertNotNestedDialogScroller(alreadyInsideScroller = true, inDebug = true)
            fail("Expected IllegalStateException for nested dialog scroller in debug")
        } catch (expected: IllegalStateException) {
            assertTrue(expected.message.orEmpty().contains("Nested vertical scroller"))
        }
    }
}
