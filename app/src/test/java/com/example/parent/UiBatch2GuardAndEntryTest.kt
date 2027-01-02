package com.example.parent

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.data.SchoolOrgRecord
import com.example.parent.diagnostics.LinkCheckReport
import com.example.parent.model.AppLockGraceDelay
import com.example.parent.security.AppLockUiState
import com.example.parent.ui.screens.AddChildDialog
import com.example.parent.ui.screens.AppLockScreen
import com.example.parent.ui.screens.HomeFirstRunTipsCard
import com.example.parent.ui.screens.LinkCheckScreen
import com.example.parent.ui.screens.LinkChildFormCard
import com.example.parent.ui.screens.SchoolConfirmationDialog
import com.example.parent.ui.screens.SignInScreen
import com.example.parent.ui.screens.SplashScreen
import com.example.parent.ui.screens.TwoStepAddChildCard
import com.example.parent.ui.screens.TwoStepAddChildDialog
import com.example.parent.ui.state.AddChildFlowUiState
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class UiBatch2GuardAndEntryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun countVerticalScrollers(node: SemanticsNode): Int {
        val self = if (node.config.contains(SemanticsProperties.VerticalScrollAxisRange)) 1 else 0
        return self + node.children.sumOf { countVerticalScrollers(it) }
    }

    @Test
    fun `entry screens and first-run tips card render and respond cleanly`() {
        var mode by mutableStateOf(0)
        var dismissed = false
        var confirmed = false
        val report = LinkCheckReport(1_797_400_000_000L, "1.0", "db", 0, 5, emptyList())

        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, if (mode == 7) 1.5f else 1.0f)) {
                SchoolParentTheme(darkTheme = mode % 2 == 1, isHindi = mode == 6, reduceMotion = true) {
                    Box(modifier = Modifier.width(360.dp).height(800.dp)) {
                        when (mode) {
                            0 -> SplashScreen()
                            1 -> SignInScreen(false, true, null, {}, {})
                            2 -> TwoStepAddChildCard(AddChildFlowUiState(), false, {}, {}, {}, {}, {}, {}, {}, {}, {})
                            3 -> TwoStepAddChildDialog(AddChildFlowUiState(), false, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
                            4 -> SchoolConfirmationDialog(
                                SchoolOrgRecord("SCH1", "org1", "Sunrise School"),
                                onConfirm = { confirmed = true },
                                onSearchAgain = {},
                            )
                            5 -> LinkChildFormCard("ABC", {}, {}, false, null, 0)
                            6 -> AddChildDialog("ABC", {}, {}, {}, false, null, 0)
                            7 -> LinkCheckScreen("u1", false, true, true, null, { report }, {}, isDemoSession = false, modifier = Modifier.fillMaxSize())
                            8 -> AppLockScreen(
                                AppLockUiState(isEnabled = true, graceDelay = AppLockGraceDelay.SECONDS_30, isLocked = true, canRetryWithDeviceCredential = true),
                                {}, {}, {}, {},
                            )
                            else -> if (!dismissed) HomeFirstRunTipsCard(onDismiss = { dismissed = true })
                        }
                    }
                }
            }
        }

        val checks = listOf(
            0 to "splash_card",
            1 to "sign_in_hero_card",
            2 to "two_step_add_child_card",
            3 to "two_step_add_child_dialog",
            4 to "school_confirm_dialog",
            5 to "link_child_empty_screen",
            6 to "add_child_dialog",
            7 to "link_check_controls_card",
            8 to "app_lock_card",
            9 to "home_first_run_tips_card",
        )
        checks.forEach { (step, tag) ->
            composeRule.runOnUiThread { mode = step }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
            if (tag in setOf("two_step_add_child_dialog", "school_confirm_dialog", "add_child_dialog")) {
                val scrollers = countVerticalScrollers(composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode())
                assertTrue("Expected <= 1 vertical scroller in $tag, got $scrollers", scrollers <= 1)
            }
            if (step == 4) {
                composeRule.onNodeWithTag("school_confirm_yes_button").performClick()
                assertTrue(confirmed)
            }
            if (step == 9) {
                composeRule.onNodeWithTag("home_first_run_tips_dismiss_button").performClick()
                assertTrue(dismissed)
            }
        }
    }

    @Test
    fun `static sweep guards enforce UI-P2 visual, safety, Firestore, and manifest invariants`() {
        val appDir = listOf(File("."), File("app")).first { File(it, "src/main/java").exists() }
        val mainJava = File(appDir, "src/main/java")
        val uiDir = File(mainJava, "com/example/parent/ui")
        val screensDir = File(uiDir, "screens")
        val mainKt = mainJava.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        val uiNonThemeDesign = uiDir.walkTopDown().filter { f ->
            if (!f.isFile || f.extension != "kt") return@filter false
            val rel = f.relativeTo(uiDir).path.replace('\\', '/')
            !rel.startsWith("theme/") && !rel.startsWith("design/")
        }.toList()

        // Zero AlertDialog(, CircularProgressIndicator, noise/grain/shadow modifiers
        val forbiddenMain = listOf(
            "AlertDialog(" to Regex("""AlertDialog\("""),
            "CircularProgressIndicator" to Regex("""\bCircularProgressIndicator\b"""),
            ".shadow(" to Regex("""\.shadow\("""),
            "RenderEffect" to Regex("""\bRenderEffect\b"""),
            ".blur(" to Regex("""\.blur\("""),
            "RuntimeShader" to Regex("""\bRuntimeShader\b"""),
            "isDither" to Regex("""\bisDither\b"""),
            "Brush.radialGradient" to Regex("""Brush\.radialGradient"""),
        )
        forbiddenMain.forEach { (label, regex) ->
            val hits = mainKt.filter { regex.containsMatchIn(it.readText()) }.map { it.name }
            assertTrue("Forbidden $label found in: $hits", hits.isEmpty())
        }

        // Zero !! in ui/screens/*.kt
        val bangHits = screensDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.readText().contains("!!") }
            .map { it.name }
            .toList()
        assertTrue("Non-null assertion !! forbidden in ui/screens: $bangHits", bangHits.isEmpty())

        // Zero hardcoded colors, radii, fontSize, elevation, or legacy cards/chips outside theme/ & design/
        val sweepPatterns = listOf(
            "Color(0x...)" to Regex("""Color\(0x[0-9A-Fa-f]+\)"""),
            "Color.Black|White" to Regex("""\bColor\.(?:Black|White)\b"""),
            "RoundedCornerShape(N.dp)" to Regex("""RoundedCornerShape\([^)]*\d+\.dp"""),
            "cornerRadius = N.dp" to Regex("""cornerRadius\s*=\s*\d+(?:\.\d+)?\.dp"""),
            "fontSize = N.sp" to Regex("""fontSize\s*=\s*\d+(?:\.\d+)?\.sp"""),
            "elevation = N.dp" to Regex("""elevation\s*=\s*\d+(?:\.\d+)?\.dp"""),
            "LiquidGlassCard(" to Regex("""\bLiquidGlassCard\s*\("""),
            "OutlinedTextField(" to Regex("""\bOutlinedTextField\s*\("""),
            "StatusChip(" to Regex("""(?<!Design)\bStatusChip\s*\("""),
        )
        sweepPatterns.forEach { (label, regex) ->
            val hits = uiNonThemeDesign.filter { regex.containsMatchIn(it.readText()) }.map { it.name }
            assertTrue("Sweep failure ($label): $hits", hits.isEmpty())
        }

        // Zero double-language Devanagari + (ASCII) strings in strings.xml and ui/
        val doubleLang = Regex("""[\u0900-\u097F]+\s*\([A-Za-z][^)]*\)""")
        val resBad = listOf("src/main/res/values/strings.xml", "src/main/res/values-en/strings.xml").flatMap { rel ->
            File(appDir, rel).readLines().mapIndexedNotNull { i, line ->
                if (doubleLang.containsMatchIn(line)) "$rel:${i + 1}" else null
            }
        }
        assertTrue("Double-language strings in resources: $resBad", resBad.isEmpty())
        val uiBad = uiDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                val trimmed = line.trim()
                if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) return@mapIndexedNotNull null
                if (doubleLang.containsMatchIn(trimmed)) "${f.name}:${i + 1}" else null
            }.asSequence()
        }.toList()
        assertTrue("Double-language strings in ui/: $uiBad", uiBad.isEmpty())

        // Language toggle exclusively in ProfileSettingsScreen.kt
        val langFiles = mainKt.filter {
            val t = it.readText()
            t.contains("lang_hindi_chip") || t.contains("lang_english_chip")
        }.map { it.name }
        assertEquals(listOf("ProfileSettingsScreen.kt"), langFiles)

        // Zero *Phase* files in app/src
        val phaseFiles = File(appDir, "src").walkTopDown()
            .filter { it.isFile && it.name.contains("phase", ignoreCase = true) }
            .map { it.name }
            .toList()
        assertTrue("Phase-named files forbidden: $phaseFiles", phaseFiles.isEmpty())

        // File-size caps
        val designPath = File(uiDir, "design").canonicalPath
        mainKt.forEach { f ->
            val lines = f.readLines().size
            when {
                f.name == "ParentAppViewModel.kt" -> assertTrue("ParentAppViewModel.kt=$lines", lines <= 1500)
                f.canonicalPath.startsWith(designPath) -> assertTrue("${f.name}=$lines", lines < 400)
                else -> assertTrue("${f.name}=$lines", lines <= 1200)
            }
        }

        // Firestore call-site count unchanged (44 lines / 45 matches)
        val fsRegex = Regex("""collection\(|document\(|collectionGroup\(|addSnapshotListener""")
        var fsLines = 0
        var fsMatches = 0
        mainKt.forEach { f ->
            f.readLines().forEach { line ->
                val count = fsRegex.findAll(line).count()
                if (count > 0) {
                    fsLines += 1
                    fsMatches += count
                }
            }
        }
        assertEquals("Firestore matching lines must stay 44", 44, fsLines)
        assertEquals("Firestore total matches must stay 45", 45, fsMatches)

        // Manifest permissions strictly allow-listed
        val manifest = File(appDir, "src/main/AndroidManifest.xml").readText()
        val perms = Regex("""<uses-permission[^>]*android:name="([^"]+)"""").findAll(manifest)
            .map { it.groupValues[1] }
            .toSet()
        assertEquals(
            setOf(
                "android.permission.INTERNET",
                "android.permission.RECORD_AUDIO",
                "android.permission.ACCESS_NETWORK_STATE",
                "com.google.android.gms.permission.AD_ID",
            ),
            perms,
        )
    }
}
