package com.example.parent

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Looper
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.parent.debug.DebugCrashInitProvider
import com.example.parent.debug.DebugCrashRecoveryActivity
import com.example.parent.debug.DebugCrashStore
import com.example.parent.debug.DebugUncaughtExceptionHandler
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P26DebugCrashCaptureTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DebugCrashStore.clearCrashReport(context)
        DebugCrashInitProvider.resetLaunchGateForTest()
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DebugCrashStore.clearCrashReport(context)
        DebugCrashInitProvider.resetLaunchGateForTest()
    }

    @Test
    fun `DebugUncaughtExceptionHandler preserves previous handler and writes scrubbed technical crash file`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val originalDefault = Thread.getDefaultUncaughtExceptionHandler()
        var previousInvoked = false
        val sentinelPrevious = Thread.UncaughtExceptionHandler { _, _ ->
            previousInvoked = true
        }
        Thread.setDefaultUncaughtExceptionHandler(sentinelPrevious)

        try {
            DebugUncaughtExceptionHandler.install(context)
            val handler = Thread.getDefaultUncaughtExceptionHandler()
            assertTrue(handler is DebugUncaughtExceptionHandler)

            val fakeFailure = IllegalStateException(
                "Startup failed for parent@example.com at organisations/SCH123/childSummaries/c1 token ABCD~EFGH",
            )
            handler?.uncaughtException(Thread.currentThread(), fakeFailure)

            assertTrue("Previous UncaughtExceptionHandler must be preserved and called", previousInvoked)
            assertTrue("Crash file must be created in app-private storage", DebugCrashStore.hasCrashReport(context))

            val saved = DebugCrashStore.readCrashReport(context).orEmpty()
            assertTrue(saved.contains("Exception: java.lang.IllegalStateException"))
            assertTrue(saved.contains("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"))
            assertTrue(saved.contains("AppVersion: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"))
            assertTrue(saved.contains("StackTrace:"))
            assertFalse("Raw email must be scrubbed", saved.contains("parent@example.com"))
            assertFalse("Raw org path must be scrubbed", saved.contains("organisations/SCH123"))
            assertFalse("Raw link token must be scrubbed", saved.contains("ABCD~EFGH"))

            val crashFile = DebugCrashStore.resolveCrashFile(context)
            assertTrue(
                "Crash file must reside in app-private dir",
                crashFile.absolutePath.startsWith(context.filesDir.parentFile?.absolutePath ?: ""),
            )
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalDefault)
        }
    }

    @Test
    fun `Next launch detects crash file and routes to DebugCrashRecoveryActivity`() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val originalDefault = Thread.getDefaultUncaughtExceptionHandler()
        try {
            Robolectric.setupContentProvider(
                DebugCrashInitProvider::class.java,
                "${context.packageName}.debugcrashinit",
            )
            assertTrue(
                "DebugCrashInitProvider should install DebugUncaughtExceptionHandler at app startup",
                Thread.getDefaultUncaughtExceptionHandler() is DebugUncaughtExceptionHandler,
            )
            DebugCrashStore.writeCrashReport(
                context = context,
                throwable = IllegalArgumentException("Simulated debug startup error"),
                timestampMs = 1_797_500_000_000L,
            )
            DebugCrashInitProvider.resetLaunchGateForTest()

            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
                var nextIntent: Intent? = shadowOf(context).nextStartedActivity
                scenario.onActivity { activity ->
                    if (nextIntent == null) {
                        nextIntent = shadowOf(activity).nextStartedActivity
                    }
                }
                assertNotNull("Expected recovery screen to launch on next startup", nextIntent)
                assertEquals(
                    DebugCrashRecoveryActivity::class.java.name,
                    nextIntent?.component?.className,
                )
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalDefault)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "hi")
class P26DebugCrashRecoveryUiHindiTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @After
    fun cleanUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DebugCrashStore.clearCrashReport(context)
    }

    @Test
    fun `Hindi recovery screen displays title, at least 48dp Share and Delete buttons with TalkBack, and deletes crash file on Delete`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DebugCrashStore.writeCrashReport(
            context = context,
            throwable = RuntimeException("Sample debug crash trace"),
            timestampMs = 1_797_500_000_000L,
        )

        ActivityScenario.launch(DebugCrashRecoveryActivity::class.java).use { scenario ->
            composeRule.waitForIdle()

            composeRule.onNodeWithText("पिछली बार ऐप बंद हुआ था").assertIsDisplayed()
            composeRule.onNodeWithTag("debug_crash_summary_text").assertIsDisplayed()

            val shareNode = composeRule.onNodeWithTag("debug_crash_share_button")
            shareNode.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            assertFalse(
                shareNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
                    .isNullOrEmpty(),
            )

            val deleteNode = composeRule.onNodeWithTag("debug_crash_delete_button")
            deleteNode.assertIsDisplayed().assertHeightIsAtLeast(48.dp)
            assertFalse(
                deleteNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ContentDescription)
                    .isNullOrEmpty(),
            )

            shareNode.performClick()
            composeRule.waitForIdle()
            scenario.onActivity { activity ->
                val launchedShareIntent = shadowOf(activity).nextStartedActivity
                assertNotNull("Share button should open Android share chooser", launchedShareIntent)
                assertEquals(Intent.ACTION_CHOOSER, launchedShareIntent?.action)
            }

            deleteNode.performClick()
            composeRule.waitForIdle()
            assertFalse("Delete button must remove crash report file", DebugCrashStore.hasCrashReport(context))
            scenario.onActivity { activity ->
                assertTrue("Activity should finish after deleting crash report", activity.isFinishing)
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class P26DebugCrashRecoveryUiEnglishTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @After
    fun cleanUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DebugCrashStore.clearCrashReport(context)
    }

    @Test
    fun `English recovery screen displays English title and actions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        DebugCrashStore.writeCrashReport(
            context = context,
            throwable = RuntimeException("Sample debug crash trace"),
            timestampMs = 1_797_500_000_000L,
        )

        ActivityScenario.launch(DebugCrashRecoveryActivity::class.java).use {
            composeRule.waitForIdle()
            composeRule.onNodeWithText("The app closed unexpectedly last time").assertIsDisplayed()
            composeRule.onNodeWithText("Share").assertIsDisplayed()
            composeRule.onNodeWithText("Delete").assertIsDisplayed()
        }
    }
}
