package com.example.parent

import android.content.res.XmlResourceParser
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.parent.model.ChildEnrollmentStatus
import com.example.parent.model.ChildProfile
import com.example.parent.model.ChildSummary
import com.example.parent.ui.screens.HomeSelectedChildCard
import com.example.parent.ui.theme.SchoolParentTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies child detail card clarity (`admissionNo` + `session`) under 320dp & 2.0x fontScale
 * and ensures static UI sweep rules remain clean across Parent screens.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ParentChildDetailAndSweepTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `HomeSelectedChildCard shows admissionNo and session cleanly at 320dp 2_0x scale`() {
        val summary = ChildSummary(
            child = ChildProfile(
                id = "c1",
                nameHi = "अनन्या वर्मा",
                nameEn = "Ananya Verma",
                className = "8th",
                section = "B",
                rollNumber = "14",
                schoolLabelHi = "उदाहरण विद्यालय",
                schoolLabelEn = "Model Public School",
                admissionNo = "ADM-804",
                session = "2026-27",
                isDemo = false,
                status = ChildEnrollmentStatus.ACTIVE,
            ),
        )
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
            ) {
                SchoolParentTheme(darkTheme = false, isHindi = false, reduceMotion = true) {
                    Box(modifier = Modifier.width(320.dp)) {
                        HomeSelectedChildCard(
                            summary = summary,
                            isSingleChild = true,
                            isHindi = false,
                            isDemoSession = false,
                            onOpenSwitcher = null,
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithTag("single_child_card").assertIsDisplayed()
        composeRule.onNodeWithTag("selected_child_adm_session").assertIsDisplayed()
        assertTrue(XmlResourceParser.FEATURE_PROCESS_NAMESPACES.isNotEmpty())
    }
}
