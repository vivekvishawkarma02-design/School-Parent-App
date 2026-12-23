package com.example.parent

import android.app.Application
import android.content.Context
import android.content.res.Resources
import android.os.Looper
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class P26StartupAndDebugCrashTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).toList().forEach { app ->
            runCatching { app.delete() }
        }
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).toList().forEach { app ->
            runCatching { app.delete() }
        }
    }

    @Test
    fun `MainActivity launches cleanly on API 36 without FirebaseApp initialized and zero uncaught errors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(FirebaseApp.getApps(context).isEmpty())

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        val caughtErrors = CopyOnWriteArrayList<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            caughtErrors += throwable
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
                scenario.onActivity { activity ->
                    assertTrue(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                }
            }
            assertTrue("Expected zero uncaught exceptions during startup, got: $caughtErrors", caughtErrors.isEmpty())
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        }
    }

    @Test
    fun `Debug crash capture files are excluded from main and release source sets`() {
        val appDir = listOf(File("."), File("app")).first { File(it, "src/main/java").exists() }
        val mainDir = File(appDir, "src/main")
        val releaseDir = File(appDir, "src/release")
        val debugDir = File(appDir, "src/debug")

        assertTrue("app/src/debug must exist", debugDir.exists())
        val debugSymbols = listOf(
            "com.example.parent.debug",
            "DebugCrashStore",
            "DebugUncaughtExceptionHandler",
            "DebugCrashInitProvider",
            "DebugCrashRecoveryActivity",
        )
        val mainHits = mainDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .filter { f ->
                val text = f.readText()
                debugSymbols.any { sym -> text.contains(sym) }
            }
            .map { it.name }
            .toList()
        assertTrue("main source set must contain zero debug crash capture references: $mainHits", mainHits.isEmpty())

        if (releaseDir.exists()) {
            val releaseHits = releaseDir.walkTopDown()
                .filter { it.isFile }
                .filter { it.name.contains("DebugCrash", ignoreCase = true) }
                .map { it.name }
                .toList()
            assertTrue("release source set must contain zero debug crash capture files: $releaseHits", releaseHits.isEmpty())
        }

        val mainManifest = File(mainDir, "AndroidManifest.xml").readText()
        val perms = Regex("""<uses-permission[^>]*android:name="([^"]+)"""").findAll(mainManifest)
            .map { it.groupValues[1] }
            .toSet()
        assertEquals(3, perms.size)

        val debugManifest = File(debugDir, "AndroidManifest.xml").readText()
        assertFalse(
            "debug manifest must add zero extra permissions",
            debugManifest.contains("<uses-permission"),
        )
    }
}

class CrashlyticsPluginShimApplication : Application() {
    private val wrappedResources: Resources by lazy {
        val baseRes = super.getResources()
        @Suppress("DEPRECATION")
        object : Resources(baseRes.assets, baseRes.displayMetrics, baseRes.configuration) {
            @Suppress("DiscouragedApi")
            override fun getIdentifier(name: String?, defType: String?, defPackage: String?): Int {
                if (name == "com.google.firebase.crashlytics.mapping_file_id" ||
                    name == "com.crashlytics.android.build_id" ||
                    name == "com_google_firebase_crashlytics_mapping_file_id" ||
                    name == "com_crashlytics_build_id"
                ) {
                    return android.R.string.ok
                }
                return super.getIdentifier(name, defType, defPackage)
            }
        }
    }

    override fun getResources(): Resources {
        val superRes = super.getResources()
        return if (simulateCrashlyticsBuildId) wrappedResources else superRes
    }

    companion object {
        @Volatile
        var simulateCrashlyticsBuildId: Boolean = false
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = CrashlyticsPluginShimApplication::class)
class P26StartupWithFirebaseAppTest {

    @Before
    fun setUp() {
        CrashlyticsPluginShimApplication.simulateCrashlyticsBuildId = true
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).toList().forEach { app ->
            runCatching { app.delete() }
        }
    }

    @After
    fun tearDown() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        FirebaseApp.getApps(context).toList().forEach { app ->
            runCatching { app.delete() }
        }
        CrashlyticsPluginShimApplication.simulateCrashlyticsBuildId = false
    }

    @Test
    fun `MainActivity launches cleanly on API 36 with fake FirebaseApp initialized and zero uncaught errors`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val options = FirebaseOptions.Builder()
            .setApplicationId("1:000000000000:android:0000000000000000")
            .setApiKey("AIzaSyFakeTestKeyForRobolectricStartup0000")
            .setProjectId("fake-robolectric-parent-test")
            .build()
        FirebaseApp.initializeApp(context, options)
        assertTrue(FirebaseApp.getApps(context).isNotEmpty())

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        val caughtErrors = CopyOnWriteArrayList<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            caughtErrors += throwable
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3))
                scenario.onActivity { activity ->
                    assertTrue(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                }
            }
            assertTrue("Expected zero uncaught exceptions with FirebaseApp initialized, got: $caughtErrors", caughtErrors.isEmpty())
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(previousHandler)
        }
    }
}
