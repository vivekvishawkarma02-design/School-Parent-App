package com.example.parent

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalizationAndArchitectureTest {

    @Test
    fun `app_name is School Parent and Hindi default strings load properly`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("hi"))
        }
        val hiContext = base.createConfigurationContext(config)
        assertEquals("School Parent", hiContext.getString(R.string.app_name))
        assertEquals("Google से साइन इन करें", hiContext.getString(R.string.sign_in_with_google))
    }

    @Test
    fun `english strings load properly when en locale is requested`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val config = Configuration(base.resources.configuration).apply {
            setLocale(Locale.ENGLISH)
        }
        val enContext = base.createConfigurationContext(config)
        assertEquals("School Parent", enContext.getString(R.string.app_name))
        assertEquals("Sign in with Google", enContext.getString(R.string.sign_in_with_google))
    }

    @Test
    fun `architecture rule no main kotlin file exceeds 2000 lines and no PhaseN naming exists`() {
        val mainJavaDir = locateMainSourceDir()
        assertTrue("Main source directory not found: $mainJavaDir", mainJavaDir.exists())

        val phaseRegex = Regex("Phase\\d+", RegexOption.IGNORE_CASE)
        val ktFiles = mainJavaDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("Expected Kotlin source files in $mainJavaDir", ktFiles.isNotEmpty())

        ktFiles.forEach { file ->
            val lines = file.readLines()
            assertTrue(
                "${file.name} has ${lines.size} lines (must be <= 2000)",
                lines.size <= 2000,
            )
            assertEquals(
                "Filename ${file.name} must not contain PhaseN",
                null,
                phaseRegex.find(file.name),
            )
            val typeDeclRegex = Regex("\\b(class|interface|object|enum class)\\s+([A-Za-z0-9_]+)")
            lines.forEach { line ->
                val match = typeDeclRegex.find(line)
                if (match != null) {
                    val typeName = match.groupValues[2]
                    assertEquals(
                        "Type $typeName in ${file.name} must not contain PhaseN",
                        null,
                        phaseRegex.find(typeName),
                    )
                }
            }
        }
    }

    @Test
    fun `architecture rule no direct Toast or Snackbar calls in main source`() {
        val mainJavaDir = locateMainSourceDir()
        assertTrue("Main source directory not found: $mainJavaDir", mainJavaDir.exists())

        val forbidden = listOf("Toast.", "SnackbarHost", "showSnackbar")
        val ktFiles = mainJavaDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        ktFiles.forEach { file ->
            val text = file.readText()
            forbidden.forEach { token ->
                assertTrue(
                    "${file.name} must use AppFeedbackHost/FeedbackController instead of $token",
                    !text.contains(token),
                )
            }
        }
    }

    @Test
    fun `architecture rule screens do not hardcode status-bar top padding and reuse shared header or insets`() {
        val mainJavaDir = locateMainSourceDir()
        val screensDir = File(mainJavaDir, "com/example/parent/ui/screens")
        assertTrue("Screens directory not found: $screensDir", screensDir.exists())

        val magicStatusBarPadding = Regex(
            """\.padding\([^)]*\btop\s*=\s*(2[4-9]|[3-9][0-9])\.dp""",
        )
        val screenFiles = screensDir.listFiles { f -> f.isFile && f.extension == "kt" }?.toList().orEmpty()
        assertTrue("Expected screen Kotlin files in $screensDir", screenFiles.isNotEmpty())

        screenFiles.forEach { file ->
            val text = file.readText()
            assertTrue(
                "${file.name} must not hardcode large top padding (>= 24.dp) to fake status bar height; use WindowInsets",
                !magicStatusBarPadding.containsMatchIn(text),
            )
            assertTrue(
                "${file.name} must not import hardcoded StatusBarHeight helpers",
                !text.contains("statusBarHeight", ignoreCase = true),
            )
        }

        val headerRequiredScreens = listOf(
            "HomeScreen.kt",
            "LearningHubScreen.kt",
            "AttendanceScreen.kt",
            "FeesScreen.kt",
            "ResultsScreen.kt",
            "NoticesAndDiaryScreen.kt",
            "HomeworkScreen.kt",
            "ProfileSettingsScreen.kt",
            "LinkCheckScreen.kt",
            "NoticeDiaryDetailScreen.kt",
            "LegalAndDeletionScreens.kt",
            "TimetableScreen.kt",
            "SchoolCalendarScreen.kt",
        )
        headerRequiredScreens.forEach { name ->
            val file = File(screensDir, name)
            assertTrue("Missing screen file $name", file.exists())
            assertTrue(
                "$name must reuse shared AppTopHeader composable",
                file.readText().contains("AppTopHeader("),
            )
        }

        val splashAndSignIn = File(screensDir, "SplashAndSignInScreen.kt").readText()
        assertTrue(
            "SplashAndSignInScreen must use safeDrawing WindowInsets (including displayCutout)",
            splashAndSignIn.contains("rememberSafeDrawingWindowInsets"),
        )

        val mainActivity = File(mainJavaDir, "com/example/parent/MainActivity.kt").readText()
        assertTrue(
            "MainActivity must configure SystemBarStyle.light and SystemBarStyle.dark dynamically",
            mainActivity.contains("SystemBarStyle.light") &&
                mainActivity.contains("SystemBarStyle.dark") &&
                mainActivity.contains("DisposableEffect(darkTheme)"),
        )

        val offlineDialog = File(screensDir, "OfflineBlockingDialog.kt").readText()
        assertTrue(
            "OfflineBlockingDialog must keep decorFitsSystemWindows = true",
            offlineDialog.contains("decorFitsSystemWindows = true"),
        )
    }

    @Test
    fun `architecture rule screens contain no hardcoded Black White or hex colors and glass provides LocalContentColor`() {
        val mainJavaDir = locateMainSourceDir()
        val screensDir = File(mainJavaDir, "com/example/parent/ui/screens")
        val screenFiles = screensDir.listFiles { f -> f.isFile && f.extension == "kt" }?.toList().orEmpty()
        assertTrue("Expected screen Kotlin files in $screensDir", screenFiles.isNotEmpty())

        val hardcodedColorRegex = Regex("""\bColor\.(Black|White)\b|\bColor\s*\(\s*0x[0-9A-Fa-f]+""")
        screenFiles.forEach { file ->
            val text = file.readText()
            assertTrue(
                "${file.name} must use MaterialTheme colorScheme roles instead of hard-coded Color.Black/Color.White/Color(0x...)",
                !hardcodedColorRegex.containsMatchIn(text),
            )
        }

        val liquidGlass = File(mainJavaDir, "com/example/parent/ui/theme/LiquidGlass.kt").readText()
        assertTrue(
            "LiquidGlass.kt must provide LocalContentColor inside LiquidGlassCard",
            liquidGlass.contains("LocalContentColor provides"),
        )
    }

    private fun locateMainSourceDir(): File {
        val candidates = listOf(
            File("src/main/java"),
            File("app/src/main/java"),
        )
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }
}
